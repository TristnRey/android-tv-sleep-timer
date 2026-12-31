package com.tvsleeptimer;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.util.Log;

public class BootReceiver extends BroadcastReceiver {
    private static final String TAG = "SleepTimer";

    @Override
    public void onReceive(Context context, Intent intent) {
        if (intent == null || intent.getAction() == null) {
            return;
        }
        Log.i(TAG, "BootReceiver received: " + intent.getAction());
        Intent serviceIntent = new Intent(context, SleepTimerService.class);
        context.startForegroundService(serviceIntent);
    }
}
