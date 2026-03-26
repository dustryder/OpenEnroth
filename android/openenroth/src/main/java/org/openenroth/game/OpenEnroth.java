package org.openenroth.game;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;

import org.libsdl.app.SDLActivity;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class OpenEnroth extends SDLActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Intent intent = getIntent();
        boolean dpadEnabled     = intent.getBooleanExtra("dpad_enabled", true);
        int     dpadSize        = intent.getIntExtra("dpad_size", 50);
        int     dpadOpacity     = intent.getIntExtra("dpad_opacity", 70);
        boolean controllerRemap = intent.getBooleanExtra("controller_remap", true);
        String gamePath = getIntent().getStringExtra("game_data_path");
        if (gamePath != null && !gamePath.isEmpty()) {
            // Set as environment variable so the C++ main() can read it
            // via getenv("OE_MM7_PATH")
            SDLActivity.nativeSetenv("OE_MM7_PATH", gamePath);
        }

        if (dpadEnabled) {
            // setupDpad(dpadSize, dpadOpacity);
        }
        if (controllerRemap) {
            // controller remapping is handled in dispatchKeyEvent
        }
    }

    private static final Map<Integer, Integer> DPAD_REMAP = new HashMap<>() {{
        put(KeyEvent.KEYCODE_DPAD_UP,    KeyEvent.KEYCODE_DPAD_UP);
        put(KeyEvent.KEYCODE_DPAD_DOWN,  KeyEvent.KEYCODE_DPAD_DOWN);
        put(KeyEvent.KEYCODE_DPAD_LEFT,  KeyEvent.KEYCODE_DPAD_LEFT);
        put(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_RIGHT);
        put(KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_A);
        put(KeyEvent.KEYCODE_BUTTON_R2, KeyEvent.KEYCODE_S);
        put(KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ENTER);
        put(KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_SPACE);
    }};

    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent event) {
        if ((event.getSource() & InputDevice.SOURCE_JOYSTICK) != 0) {
            float hatX = event.getAxisValue(MotionEvent.AXIS_HAT_X);
            float hatY = event.getAxisValue(MotionEvent.AXIS_HAT_Y);

            handleHatAxis(MotionEvent.AXIS_HAT_X, hatX);
            handleHatAxis(MotionEvent.AXIS_HAT_Y, hatY);

            return true;
        }
        return super.dispatchGenericMotionEvent(event);
    }
    // Track currently pressed hat keys to know when to send key-up
    private final Set<Integer> activeHatKeys = new HashSet<>();

    private void pressKey(int keyCode) {
        if (!activeHatKeys.contains(keyCode)) {
            activeHatKeys.add(keyCode);
            SDLActivity.onNativeKeyDown(keyCode);
        }
    }

    private void releaseKey(int keyCode) {
        if (activeHatKeys.contains(keyCode)) {
            activeHatKeys.remove(keyCode);
            SDLActivity.onNativeKeyUp(keyCode);
        }
    }
    private void handleHatAxis(int axis, float value) {
        int negKey, posKey;
        if (axis == MotionEvent.AXIS_HAT_X) {
            negKey = KeyEvent.KEYCODE_DPAD_LEFT;
            posKey = KeyEvent.KEYCODE_DPAD_RIGHT;
        } else {
            negKey = KeyEvent.KEYCODE_DPAD_UP;
            posKey = KeyEvent.KEYCODE_DPAD_DOWN;
        }

        if (value < -0.5f) {
            pressKey(negKey);
            releaseKey(posKey);
        } else if (value > 0.5f) {
            pressKey(posKey);
            releaseKey(negKey);
        } else {
            // Centred — release both
            releaseKey(negKey);
            releaseKey(posKey);
        }
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() == KeyEvent.ACTION_DOWN) {
            Log.d("OE_INPUT", "KeyEvent - keyCode: " + event.getKeyCode()
                    + " (" + KeyEvent.keyCodeToString(event.getKeyCode()) + ")");
        }

        Integer remapped = DPAD_REMAP.get(event.getKeyCode());
        if (remapped != null) {
            if (event.getAction() == KeyEvent.ACTION_DOWN) {
                SDLActivity.onNativeKeyDown(remapped);
            } else if (event.getAction() == KeyEvent.ACTION_UP) {
                SDLActivity.onNativeKeyUp(remapped);
            }
            return true;
        }
        return super.dispatchKeyEvent(event);
    }
}
