package com.tvsleeptimer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

public class SleepTimerService extends Service {
    private static final String TAG = "SleepTimer";
    private static final String CHANNEL_ID = "sleep_timer_bg";
    private static final int NOTIFICATION_ID = 1;

    public static final String ACTION_TCL_TKEY = "tcl.sys.intent.action.TKey";
    public static final String ACTION_TRIGGER = "com.tvsleeptimer.TRIGGER";
    public static final String ACTION_TEST_WARNING = "com.tvsleeptimer.TEST_WARNING";
    public static final String ACTION_CANCEL = "com.tvsleeptimer.CANCEL";

    private static final String ACCESSIBILITY_SERVICE_COMPONENT =
            "com.tvsleeptimer/.SleepTimerAccessibilityService";

    private static final int[] STEPS_MINUTES = {15, 30, 45, 60, 90, 0};
    private static final long WARNING_WINDOW_MS = 30_000L;
    private static final long TKEY_DEBOUNCE_MS = 250L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable hideOverlayRunnable = new HideOverlayRunnable(this);
    private final Runnable tickRunnable = new TickRunnable(this);
    private final BroadcastReceiver controlReceiver = new ControlReceiver(this);

    private WindowManager windowManager;
    private OverlayContainer overlayView;
    private GradientDrawable overlayBg;
    private TextView titleView;
    private TextView subtitleView;
    private boolean overlayVisible = false;
    private boolean overlayFocusable = false;
    private boolean overlayWarningStyle = false;

    private int currentStepIndex = 0;
    private long targetElapsedMs = 0L;
    private boolean inWarning = false;
    private long lastTKeyElapsedMs = 0L;
    private boolean receiverRegistered = false;

    private static final class OverlayContainer extends LinearLayout {
        private final SleepTimerService service;

        OverlayContainer(Context context, SleepTimerService service) {
            super(context);
            this.service = service;
        }

        @Override
        public boolean dispatchKeyEvent(KeyEvent event) {
            if (service.inWarning && event.getKeyCode() == KeyEvent.KEYCODE_BACK) {
                if (event.getAction() == KeyEvent.ACTION_DOWN) {
                    return true;
                }
                if (event.getAction() == KeyEvent.ACTION_UP) {
                    service.cancelFromWarningBack();
                    return true;
                }
            }
            return super.dispatchKeyEvent(event);
        }
    }

    private static final class HideOverlayRunnable implements Runnable {
        private final SleepTimerService service;

        HideOverlayRunnable(SleepTimerService service) {
            this.service = service;
        }

        @Override
        public void run() {
            service.hideOverlay();
        }
    }

    private static final class TickRunnable implements Runnable {
        private final SleepTimerService service;

        TickRunnable(SleepTimerService service) {
            this.service = service;
        }

        @Override
        public void run() {
            if (service.targetElapsedMs == 0L) {
                return;
            }
            long remainingMs = service.targetElapsedMs - SystemClock.elapsedRealtime();
            if (remainingMs <= 0L) {
                service.triggerSleep();
                return;
            }
            if (remainingMs <= WARNING_WINDOW_MS) {
                service.inWarning = true;
                int secs = (int) Math.ceil(remainingMs / 1000.0);
                service.showOverlay(
                        "Apagando en " + secs + " s",
                        "[Bot\u00F3n] +15 min   |   [Atr\u00E1s] Cancelar",
                        0L,
                        true
                );
            }
            service.handler.postDelayed(this, 1000L);
        }
    }

    private static final class ControlReceiver extends BroadcastReceiver {
        private final SleepTimerService service;

        ControlReceiver(SleepTimerService service) {
            this.service = service;
        }

        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || intent.getAction() == null) {
                return;
            }
            String action = intent.getAction();
            if (ACTION_TCL_TKEY.equals(action) || ACTION_TRIGGER.equals(action)) {
                service.onTKeyBroadcast();
            } else if (Intent.ACTION_SCREEN_ON.equals(action)) {
                service.ensureAccessibilityDisabled();
            } else if (Intent.ACTION_SCREEN_OFF.equals(action)) {
                if (service.targetElapsedMs > 0L) {
                    Log.i(TAG, "Screen turned off - clearing active timer");
                    service.clearTimerState();
                    service.hideOverlay();
                }
            } else if (ACTION_TEST_WARNING.equals(action)) {
                Log.i(TAG, "Received TEST_WARNING broadcast");
                service.startTestWarning();
            } else if (ACTION_CANCEL.equals(action)) {
                Log.i(TAG, "Received CANCEL broadcast");
                service.cancelFromAction();
            }
        }
    }

    @Override
    public void onCreate() {
        super.onCreate();
        startForegroundNotification();
        ensureAccessibilityDisabled();

        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        initOverlay();

        if (!receiverRegistered) {
            IntentFilter filter = new IntentFilter();
            filter.addAction(ACTION_TCL_TKEY);
            filter.addAction(ACTION_TRIGGER);
            filter.addAction(Intent.ACTION_SCREEN_ON);
            filter.addAction(Intent.ACTION_SCREEN_OFF);
            filter.addAction(ACTION_TEST_WARNING);
            filter.addAction(ACTION_CANCEL);
            registerReceiver(controlReceiver, filter);
            receiverRegistered = true;
        }

        Log.i(TAG, "SleepTimerService started. Listening for " + ACTION_TCL_TKEY);
        showOverlay(
                "Sleep Timer listo",
                "Apret\u00E1 el bot\u00F3n para programar apagado",
                4000L,
                false
        );
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null && intent.getAction() != null) {
            String action = intent.getAction();
            if (ACTION_TRIGGER.equals(action)) {
                onTKeyBroadcast();
            } else if (ACTION_TEST_WARNING.equals(action)) {
                startTestWarning();
            } else if (ACTION_CANCEL.equals(action)) {
                cancelFromAction();
            }
        }
        return START_STICKY;
    }

    private void startTestWarning() {
        startCountdownMs(35_000L, 0);
        showOverlay(
                "Prueba de aviso",
                "El aviso de 30 s aparecer\u00E1 en 5 s",
                3500L,
                false
        );
    }

    private void cancelFromAction() {
        clearTimerState();
        showOverlay(
                "Temporizador cancelado",
                "Apagado autom\u00E1tico desactivado",
                3000L,
                false
        );
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        clearTimerState();
        hideOverlay();
        if (receiverRegistered) {
            try {
                unregisterReceiver(controlReceiver);
            } catch (Exception ignored) {
            }
            receiverRegistered = false;
        }
        super.onDestroy();
    }

    private void startForegroundNotification() {
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "Sleep Timer",
                    NotificationManager.IMPORTANCE_MIN
            );
            channel.setShowBadge(false);
            nm.createNotificationChannel(channel);
        }

        Notification notification = new Notification.Builder(this, CHANNEL_ID)
                .setContentTitle("Sleep Timer")
                .setContentText("Activo en segundo plano")
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setOngoing(true)
                .build();

        startForeground(NOTIFICATION_ID, notification);
    }

    private void ensureAccessibilityDisabled() {
        if (SleepTimerAccessibilityService.pendingSleep) {
            return;
        }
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
            Log.e(TAG, "Failed to disable accessibility", e);
        }
    }

    private void triggerSleep() {
        Log.i(TAG, "Timer expired - enabling Accessibility momentarily to lock/sleep");
        clearTimerState();
        hideOverlay();
        SleepTimerAccessibilityService.pendingSleep = true;
        try {
            Settings.Secure.putString(
                    getContentResolver(),
                    Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
                    ACCESSIBILITY_SERVICE_COMPONENT
            );
            Settings.Secure.putInt(
                    getContentResolver(),
                    Settings.Secure.ACCESSIBILITY_ENABLED,
                    1
            );
        } catch (Exception e) {
            SleepTimerAccessibilityService.pendingSleep = false;
            Log.e(TAG, "Failed to enable accessibility for sleep", e);
        }
    }

    private void initOverlay() {
        overlayView = new OverlayContainer(this, this);
        overlayView.setOrientation(LinearLayout.VERTICAL);

        overlayBg = new GradientDrawable();
        overlayBg.setCornerRadius(24f);
        overlayView.setBackground(overlayBg);
        overlayView.setPadding(30, 20, 30, 20);
        applyOverlayStyle(false);

        titleView = new TextView(this);
        titleView.setTextColor(Color.WHITE);
        titleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        titleView.setTypeface(Typeface.DEFAULT_BOLD);
        overlayView.addView(titleView);

        subtitleView = new TextView(this);
        subtitleView.setTextColor(Color.parseColor("#D9FFFFFF"));
        subtitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        LinearLayout.LayoutParams subParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        subParams.topMargin = 6;
        overlayView.addView(subtitleView, subParams);
    }

    private void applyOverlayStyle(boolean warningStyle) {
        if (warningStyle) {
            overlayBg.setColor(Color.parseColor("#F21A1010"));
            overlayBg.setStroke(4, Color.parseColor("#FFFF3B30"));
        } else {
            overlayBg.setColor(Color.parseColor("#EB141414"));
            overlayBg.setStroke(2, Color.parseColor("#44FFFFFF"));
        }
        overlayWarningStyle = warningStyle;
    }

    private WindowManager.LayoutParams createOverlayParams(boolean focusable) {
        int flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN;
        if (focusable) {
            flags |= WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL;
        } else {
            flags |= WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                    | WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE;
        }
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                flags,
                PixelFormat.TRANSLUCENT
        );
        params.gravity = Gravity.TOP | Gravity.END;
        params.x = 48;
        params.y = 48;
        return params;
    }

    private void showOverlay(String title, String subtitle, long autoHideMs, boolean warningStyle) {
        handler.removeCallbacks(hideOverlayRunnable);
        if (overlayView == null || windowManager == null) {
            return;
        }

        if (warningStyle != overlayWarningStyle) {
            applyOverlayStyle(warningStyle);
        }

        titleView.setText(title);
        subtitleView.setText(subtitle);

        boolean wantFocusable = warningStyle;
        if (!overlayVisible) {
            overlayView.setFocusable(wantFocusable);
            overlayView.setFocusableInTouchMode(wantFocusable);
            try {
                windowManager.addView(overlayView, createOverlayParams(wantFocusable));
                overlayVisible = true;
                overlayFocusable = wantFocusable;
                if (wantFocusable) {
                    overlayView.requestFocus();
                }
            } catch (Exception e) {
                Log.e(TAG, "Failed to add overlay view", e);
                return;
            }
        } else if (wantFocusable != overlayFocusable) {
            overlayView.setFocusable(wantFocusable);
            overlayView.setFocusableInTouchMode(wantFocusable);
            try {
                windowManager.updateViewLayout(overlayView, createOverlayParams(wantFocusable));
                overlayFocusable = wantFocusable;
                if (wantFocusable) {
                    overlayView.requestFocus();
                }
            } catch (Exception e) {
                Log.e(TAG, "Failed to update overlay layout", e);
            }
        }

        if (autoHideMs > 0L) {
            handler.postDelayed(hideOverlayRunnable, autoHideMs);
        }
    }

    private void hideOverlay() {
        handler.removeCallbacks(hideOverlayRunnable);
        if (overlayVisible && overlayView != null && windowManager != null) {
            try {
                windowManager.removeView(overlayView);
            } catch (Exception e) {
                Log.e(TAG, "Failed to remove overlay view", e);
            }
            overlayVisible = false;
            overlayFocusable = false;
        }
    }

    private void onTKeyBroadcast() {
        long now = SystemClock.elapsedRealtime();
        if (now - lastTKeyElapsedMs < TKEY_DEBOUNCE_MS) {
            Log.d(TAG, "Ignoring debounced TKey broadcast");
            return;
        }
        lastTKeyElapsedMs = now;
        handleTriggerPress();
    }

    private void startCountdownMs(long durationMs, int stepIndex) {
        handler.removeCallbacks(tickRunnable);
        currentStepIndex = stepIndex;
        targetElapsedMs = SystemClock.elapsedRealtime() + durationMs;
        inWarning = false;
        handler.postDelayed(tickRunnable, 1000L);
    }

    private void clearTimerState() {
        handler.removeCallbacks(tickRunnable);
        targetElapsedMs = 0L;
        inWarning = false;
        currentStepIndex = 0;
    }

    private void cancelFromWarningBack() {
        Log.i(TAG, "Timer canceled via BACK during warning");
        clearTimerState();
        showOverlay(
                "Temporizador cancelado",
                "Apagado autom\u00E1tico desactivado",
                3000L,
                false
        );
    }

    private void handleTriggerPress() {
        long now = SystemClock.elapsedRealtime();

        if (inWarning && targetElapsedMs > 0L) {
            startCountdownMs(15 * 60_000L, 0);
            showOverlay(
                    "+15 min agregados",
                    "Se apagar\u00E1 en 15 min",
                    3500L,
                    false
            );
            return;
        }

        if (targetElapsedMs == 0L) {
            int mins = STEPS_MINUTES[0];
            startCountdownMs(mins * 60_000L, 0);
            showOverlay(
                    "Apagado en " + mins + " min",
                    "Apret\u00E1 de nuevo para cambiar",
                    3500L,
                    false
            );
            return;
        }

        if (overlayVisible) {
            int nextIndex = (currentStepIndex + 1) % STEPS_MINUTES.length;
            int mins = STEPS_MINUTES[nextIndex];
            if (mins == 0) {
                clearTimerState();
                showOverlay(
                        "Temporizador cancelado",
                        "Apagado autom\u00E1tico desactivado",
                        3000L,
                        false
                );
            } else {
                startCountdownMs(mins * 60_000L, nextIndex);
                showOverlay(
                        "Apagado en " + mins + " min",
                        "Apret\u00E1 de nuevo para cambiar",
                        3500L,
                        false
                );
            }
            return;
        }

        long remMs = Math.max(0L, targetElapsedMs - now);
        int remMins = (int) Math.max(1L, Math.ceil(remMs / 60_000.0));
        showOverlay(
                "Quedan " + remMins + " min",
                "Apret\u00E1 de nuevo para cambiar",
                4000L,
                false
        );
    }
}
