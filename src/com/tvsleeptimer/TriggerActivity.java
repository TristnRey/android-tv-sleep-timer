package com.tvsleeptimer;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

public class TriggerActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        Intent svc = new Intent(this, SleepTimerService.class);
        svc.setAction(SleepTimerService.ACTION_TRIGGER);
        startForegroundService(svc);
        finish();
        overridePendingTransition(0, 0);
    }
}
