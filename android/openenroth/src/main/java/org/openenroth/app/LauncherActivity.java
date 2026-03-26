package org.openenroth.app;

import android.Manifest;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.provider.Settings;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.CompoundButton;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.cardview.widget.CardView;

import org.openenroth.game.OpenEnroth;
import org.openenroth.game.R;

public class LauncherActivity extends AppCompatActivity {

    private static final String PREFS_NAME = "OpenEnrothPrefs";
    private static final String PREF_GAME_DATA_PATH = "game_data_path";
    private static final int REQUEST_STORAGE_PERMISSION = 1002;
    private TextView labelGamePath;

    private static final int REQUEST_PICK_DIRECTORY = 1001;

    // Graphics prefs
    private static final String PREF_RESOLUTION_SCALE = "resolution_scale";
    private static final String PREF_FPS_CAP          = "fps_cap";
    private static final String PREF_VSYNC            = "vsync";

    // Controls prefs
    private static final String PREF_DPAD_ENABLED     = "dpad_enabled";
    private static final String PREF_DPAD_SIZE         = "dpad_size";
    private static final String PREF_DPAD_OPACITY      = "dpad_opacity";
    private static final String PREF_CONTROLLER_REMAP  = "controller_remap";

    private SharedPreferences prefs;

    // Graphics UI
    private SeekBar  seekResolution;
    private TextView labelResolution;
    private SeekBar  seekFps;
    private TextView labelFps;
    private Switch   switchVsync;

    // Controls UI
    private Switch   switchDpad;
    private SeekBar  seekDpadSize;
    private TextView labelDpadSize;
    private SeekBar  seekDpadOpacity;
    private TextView labelDpadOpacity;
    private Switch   switchControllerRemap;

    // Panel tracking
    private View panelGraphics;
    private View panelControls;
    private View btnTabGraphics;
    private View btnTabControls;
    private boolean showingGraphics = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        checkStoragePermission();
        // Full screen, no title
        requestWindowFeature(Window.FEATURE_NO_TITLE);
        getWindow().setFlags(
            WindowManager.LayoutParams.FLAG_FULLSCREEN,
            WindowManager.LayoutParams.FLAG_FULLSCREEN
        );

        setContentView(R.layout.activity_launcher);

        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        bindViews();
        loadPrefs();
        setupListeners();
    }

    private void checkStoragePermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            // Android 11+ — MANAGE_EXTERNAL_STORAGE needs a settings redirect
            if (!Environment.isExternalStorageManager()) {
                new AlertDialog.Builder(this)
                        .setTitle("Storage permission required")
                        .setMessage("Please grant 'All files access' so the game can read your MM7 data files.")
                        .setPositiveButton("Open Settings", (dialog, which) -> {
                            Intent intent = new Intent(
                                    Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                    Uri.parse("package:" + getPackageName())
                            );
                            startActivityForResult(intent, REQUEST_STORAGE_PERMISSION);
                        })
                        .setNegativeButton("Cancel", null)
                        .show();
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            // Android 6-10 — standard runtime permission dialog works fine
            if (checkSelfPermission(Manifest.permission.READ_EXTERNAL_STORAGE)
                    != PackageManager.PERMISSION_GRANTED) {
                requestPermissions(
                        new String[]{Manifest.permission.READ_EXTERNAL_STORAGE},
                        REQUEST_STORAGE_PERMISSION
                );
            }
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] results) {
        super.onRequestPermissionsResult(requestCode, permissions, results);
        if (requestCode == REQUEST_STORAGE_PERMISSION) {
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) {
                // Permission granted, good to go
            } else {
                // Warn the user the path won't be accessible
                new AlertDialog.Builder(this)
                        .setTitle("Storage permission required")
                        .setMessage("Without storage access the game cannot read data files from external storage.")
                        .setPositiveButton("OK", null)
                        .show();
            }
        }
    }

    private void bindViews() {
        // Panels
        panelGraphics  = findViewById(R.id.panel_graphics);
        panelControls  = findViewById(R.id.panel_controls);
        btnTabGraphics = findViewById(R.id.tab_graphics);
        btnTabControls = findViewById(R.id.tab_controls);

        labelGamePath = findViewById(R.id.label_game_path);
        findViewById(R.id.btn_browse).setOnClickListener(v -> openDirectoryPicker());

        // Graphics
        seekResolution  = findViewById(R.id.seek_resolution);
        labelResolution = findViewById(R.id.label_resolution);
        seekFps         = findViewById(R.id.seek_fps);
        labelFps        = findViewById(R.id.label_fps);
        switchVsync     = findViewById(R.id.switch_vsync);

        // Controls
        switchDpad           = findViewById(R.id.switch_dpad);
        seekDpadSize         = findViewById(R.id.seek_dpad_size);
        labelDpadSize        = findViewById(R.id.label_dpad_size);
        seekDpadOpacity      = findViewById(R.id.seek_dpad_opacity);
        labelDpadOpacity     = findViewById(R.id.label_dpad_opacity);
        switchControllerRemap = findViewById(R.id.switch_controller_remap);

        btnTabGraphics.setSelected(true);
        btnTabControls.setSelected(false);

        // Start button
        findViewById(R.id.btn_start).setOnClickListener(v -> launchGame());
    }


    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_STORAGE_PERMISSION) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                if (!Environment.isExternalStorageManager()) {
                    // User didn't grant it — show warning
                    Toast.makeText(this,
                            "Storage access denied — game files will not be readable.",
                            Toast.LENGTH_LONG).show();
                }
                // else: granted, nothing to do
            }
        }
        if (requestCode == REQUEST_PICK_DIRECTORY && resultCode == RESULT_OK && data != null) {
            Uri uri = data.getData();

            // Persist permission across reboots
            getContentResolver().takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
            );

            // Convert to real path string
            String path = getRealPath(uri);
            prefs.edit().putString(PREF_GAME_DATA_PATH, path).apply();
            labelGamePath.setText(path);
        }
    }

    private String getRealPath(Uri uri) {
        // For document tree URIs, extract the actual filesystem path
        String docId = DocumentsContract.getTreeDocumentId(uri);
        String[] parts = docId.split(":");
        if (parts.length >= 2) {
            return Environment.getExternalStorageDirectory() + "/" + parts[1];
        }
        return uri.getPath();
    }

    private void openDirectoryPicker() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        startActivityForResult(intent, REQUEST_PICK_DIRECTORY);
    }

    private void loadPrefs() {
        // Graphics
        int resScale = prefs.getInt(PREF_RESOLUTION_SCALE, 100);
        seekResolution.setProgress(resScale);
        labelResolution.setText(resScale + "%");

        int fps = prefs.getInt(PREF_FPS_CAP, 60);
        // Map fps to seekbar: steps of 30 -> 0=30, 1=60, 2=90, 3=120, 4=unlimited
        int fpsStep = fpsToStep(fps);
        seekFps.setMax(4);
        seekFps.setProgress(fpsStep);
        labelFps.setText(fpsLabel(fps));

        switchVsync.setChecked(prefs.getBoolean(PREF_VSYNC, true));

        // Controls
        switchDpad.setChecked(prefs.getBoolean(PREF_DPAD_ENABLED, true));

        int dpadSize = prefs.getInt(PREF_DPAD_SIZE, 50);
        seekDpadSize.setProgress(dpadSize);
        labelDpadSize.setText(dpadSize + "%");

        int dpadOpacity = prefs.getInt(PREF_DPAD_OPACITY, 70);
        seekDpadOpacity.setProgress(dpadOpacity);
        labelDpadOpacity.setText(dpadOpacity + "%");

        switchControllerRemap.setChecked(prefs.getBoolean(PREF_CONTROLLER_REMAP, true));

        updateDpadSectionEnabled(switchDpad.isChecked());
    }

    private void setupListeners() {
        // Tab switching
        btnTabGraphics.setOnClickListener(v -> showTab(true));
        btnTabControls.setOnClickListener(v -> showTab(false));

        // Graphics
        seekResolution.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                // Snap to useful values: 50, 75, 100
                int snapped = p < 63 ? 50 : p < 88 ? 75 : 100;
                if (p != snapped) { s.setProgress(snapped); return; }
                labelResolution.setText(snapped + "%");
                prefs.edit().putInt(PREF_RESOLUTION_SCALE, snapped).apply();
            }
        });

        seekFps.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                int fps = stepToFps(p);
                labelFps.setText(fpsLabel(fps));
                prefs.edit().putInt(PREF_FPS_CAP, fps).apply();
            }
        });

        switchVsync.setOnCheckedChangeListener((b, checked) ->
            prefs.edit().putBoolean(PREF_VSYNC, checked).apply());

        // Controls
        switchDpad.setOnCheckedChangeListener((b, checked) -> {
            prefs.edit().putBoolean(PREF_DPAD_ENABLED, checked).apply();
            updateDpadSectionEnabled(checked);
        });

        seekDpadSize.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                labelDpadSize.setText(p + "%");
                prefs.edit().putInt(PREF_DPAD_SIZE, p).apply();
            }
        });

        seekDpadOpacity.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override public void onProgressChanged(SeekBar s, int p, boolean u) {
                labelDpadOpacity.setText(p + "%");
                prefs.edit().putInt(PREF_DPAD_OPACITY, p).apply();
            }
        });

        switchControllerRemap.setOnCheckedChangeListener((b, checked) ->
            prefs.edit().putBoolean(PREF_CONTROLLER_REMAP, checked).apply());
    }

    private void showTab(boolean graphics) {
        showingGraphics = graphics;
        panelGraphics.setVisibility(graphics ? View.VISIBLE : View.GONE);
        panelControls.setVisibility(graphics ? View.GONE   : View.VISIBLE);
        btnTabGraphics.setSelected(graphics);
        btnTabControls.setSelected(!graphics);
    }

    private void updateDpadSectionEnabled(boolean enabled) {
        seekDpadSize.setEnabled(enabled);
        seekDpadOpacity.setEnabled(enabled);
        labelDpadSize.setAlpha(enabled ? 1f : 0.4f);
        labelDpadOpacity.setAlpha(enabled ? 1f : 0.4f);
    }

    private void launchGame() {
        String gamePath = prefs.getString(PREF_GAME_DATA_PATH, "");
        if (gamePath.isEmpty()) {
            // Warn the user before launching with no path set
            new AlertDialog.Builder(this)
                    .setTitle("Game data path not set")
                    .setMessage("Please select the folder containing your MM7 game files.")
                    .setPositiveButton("OK", null)
                    .show();
            return;
        }
        Intent intent = new Intent(this, OpenEnroth.class);
        // Pass prefs to the game activity via extras so it can configure itself
        intent.putExtra(PREF_RESOLUTION_SCALE, prefs.getInt(PREF_RESOLUTION_SCALE, 100));
        intent.putExtra(PREF_FPS_CAP,          prefs.getInt(PREF_FPS_CAP, 60));
        intent.putExtra(PREF_VSYNC,            prefs.getBoolean(PREF_VSYNC, true));
        intent.putExtra(PREF_DPAD_ENABLED,     prefs.getBoolean(PREF_DPAD_ENABLED, true));
        intent.putExtra(PREF_DPAD_SIZE,        prefs.getInt(PREF_DPAD_SIZE, 50));
        intent.putExtra(PREF_DPAD_OPACITY,     prefs.getInt(PREF_DPAD_OPACITY, 70));
        intent.putExtra(PREF_CONTROLLER_REMAP, prefs.getBoolean(PREF_CONTROLLER_REMAP, true));
        intent.putExtra(PREF_GAME_DATA_PATH, gamePath);
        startActivity(intent);
    }

    // --- FPS helpers ---
    private static final int[] FPS_STEPS = {30, 60, 90, 120, 0}; // 0 = unlimited

    private int fpsToStep(int fps) {
        for (int i = 0; i < FPS_STEPS.length; i++) {
            if (FPS_STEPS[i] == fps) return i;
        }
        return 1; // default 60
    }

    private int stepToFps(int step) {
        return (step >= 0 && step < FPS_STEPS.length) ? FPS_STEPS[step] : 60;
    }

    private String fpsLabel(int fps) {
        return fps == 0 ? "Unlimited" : fps + " FPS";
    }

    // --- Convenience base class ---
    private abstract static class SimpleSeekListener implements SeekBar.OnSeekBarChangeListener {
        @Override public void onStartTrackingTouch(SeekBar s) {}
        @Override public void onStopTrackingTouch(SeekBar s)  {}
    }
}
