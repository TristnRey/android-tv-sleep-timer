package com.tvsleeptimer;

import android.accessibilityservice.AccessibilityService;
import android.provider.Settings;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;

public class SleepTimerAccessibilityService extends AccessibilityService {
    private static final String TAG = "SleepTimer";
    public static volatile boolean pendingSleep = false;

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        Log.i(TAG, "SleepTimerAccessibilityService connected, pendingSleep=" + pendingSleep);
        if (pendingSleep) {
            pendingSleep = false;
            boolean ok = performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN);
            Log.i(TAG, "GLOBAL_ACTION_LOCK_SCREEN result=" + ok);
        }
        disableAccessibility();
    }

    private void disableAccessibility() {
        try {
            Settings.Secure.putString(
                    getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                    ""
            );
            Settings.Secure.putInt(
                    getContentResolver(),
                    Settings.Secure.ACCESSIBILITY_ENABLED,
                    0
            );
        } catch (Exception e) {
            Log.e(TAG, "Failed to clear accessibility settings", e);
        }
        disableSelf();
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        // Unused: service only runs momentarily to lock/sleep the screen.
    }

    @Override
    public void onInterrupt() {
        // Unused.
    }
}
