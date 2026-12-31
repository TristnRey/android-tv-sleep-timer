package com.tvsleeptimer;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.StateListDrawable;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {

    private static final class ActionClickListener implements View.OnClickListener {
        private final MainActivity activity;
        private final String action;

        ActionClickListener(MainActivity activity, String action) {
            this.activity = activity;
            this.action = action;
        }

        @Override
        public void onClick(View v) {
            Intent svc = new Intent(activity, SleepTimerService.class);
            svc.setAction(action);
            activity.startForegroundService(svc);
            activity.finish();
        }
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        startForegroundService(new Intent(this, SleepTimerService.class));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setBackgroundColor(Color.parseColor("#121212"));
        root.setPadding(64, 48, 64, 48);

        TextView title = new TextView(this);
        title.setText("Sleep Timer");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 32);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView hint = new TextView(this);
        hint.setText("Servicio activo. Apret\u00E1 el bot\u00F3n del control para programar el apagado.");
        hint.setTextColor(Color.parseColor("#CCCCCC"));
        hint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hintParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        hintParams.topMargin = 16;
        hintParams.bottomMargin = 32;
        root.addView(hint, hintParams);

        Button btnTrigger = createButton("Activar / Ciclar temporizador", SleepTimerService.ACTION_TRIGGER);
        root.addView(btnTrigger, createButtonParams());

        Button btnTest = createButton("Probar aviso de 30 segundos", SleepTimerService.ACTION_TEST_WARNING);
        root.addView(btnTest, createButtonParams());

        Button btnCancel = createButton("Cancelar temporizador", SleepTimerService.ACTION_CANCEL);
        root.addView(btnCancel, createButtonParams());

        TextView footer = new TextView(this);
        footer.setText("Apret\u00E1 Atr\u00E1s para salir.");
        footer.setTextColor(Color.parseColor("#88FFFFFF"));
        footer.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        footer.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams footerParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        footerParams.topMargin = 28;
        root.addView(footer, footerParams);

        setContentView(root);
        btnTrigger.requestFocus();
    }

    private Button createButton(String label, String action) {
        Button btn = new Button(this);
        btn.setText(label);
        btn.setAllCaps(false);
        btn.setTextColor(Color.WHITE);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        btn.setFocusable(true);
        btn.setFocusableInTouchMode(false);
        btn.setPadding(36, 18, 36, 18);
        btn.setBackground(createButtonBackground());
        btn.setOnClickListener(new ActionClickListener(this, action));
        return btn;
    }

    private LinearLayout.LayoutParams createButtonParams() {
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                440,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.topMargin = 12;
        return params;
    }

    private StateListDrawable createButtonBackground() {
        GradientDrawable focused = new GradientDrawable();
        focused.setColor(Color.parseColor("#2B5B84"));
        focused.setCornerRadius(16f);
        focused.setStroke(3, Color.WHITE);

        GradientDrawable pressed = new GradientDrawable();
        pressed.setColor(Color.parseColor("#1E4260"));
        pressed.setCornerRadius(16f);
        pressed.setStroke(3, Color.WHITE);

        GradientDrawable normal = new GradientDrawable();
        normal.setColor(Color.parseColor("#262626"));
        normal.setCornerRadius(16f);
        normal.setStroke(2, Color.parseColor("#44FFFFFF"));

        StateListDrawable states = new StateListDrawable();
        states.addState(new int[]{android.R.attr.state_pressed}, pressed);
        states.addState(new int[]{android.R.attr.state_focused}, focused);
        states.addState(new int[]{}, normal);
        return states;
    }
}
