package com.davetchat.app;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

/** ফোন লক থাকলে স্ক্রিন জ্বালিয়ে এই পূর্ণ-স্ক্রিন ইনকামিং কল দেখায়। */
public class IncomingCallActivity extends Activity {
    private String callId = "";
    private final Handler h = new Handler(Looper.getMainLooper());
    private final BroadcastReceiver finishRx = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { finish(); }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED
                    | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
                    | WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD);
        }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);

        Intent it = getIntent();
        callId = it.getStringExtra("callId") == null ? "" : it.getStringExtra("callId");
        String name = it.getStringExtra("name") == null ? "অজানা" : it.getStringExtra("name");
        String phone = it.getStringExtra("phone");
        boolean video = it.getBooleanExtra("video", false);
        buildUi(name, phone, video);

        ContextCompat.registerReceiver(this, finishRx, new IntentFilter(NotifHelper.ACTION_FINISH_CALL), ContextCompat.RECEIVER_NOT_EXPORTED);
        h.postDelayed(new Runnable() { @Override public void run() { finish(); } }, 50000);
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    private TextView circle(String label, int color, String caption, View.OnClickListener l, LinearLayout parent) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView t = new TextView(this);
        t.setText(label);
        t.setTextSize(30);
        t.setTextColor(Color.WHITE);
        t.setGravity(Gravity.CENTER);
        GradientDrawable g = new GradientDrawable();
        g.setShape(GradientDrawable.OVAL);
        g.setColor(color);
        t.setBackground(g);
        t.setOnClickListener(l);
        box.addView(t, new LinearLayout.LayoutParams(dp(76), dp(76)));
        TextView c = new TextView(this);
        c.setText(caption);
        c.setTextColor(0xCCFFFFFF);
        c.setTextSize(15);
        c.setGravity(Gravity.CENTER);
        c.setPadding(0, dp(8), 0, 0);
        box.addView(c);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        parent.addView(box, lp);
        return t;
    }

    private void buildUi(String name, String phone, boolean video) {
        int accent = AppState.colorFor(phone != null ? phone : name);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{accent, 0xFF0A0914});
        root.setBackground(bg);
        root.setPadding(dp(24), dp(80), dp(24), dp(56));

        TextView lbl = new TextView(this);
        lbl.setText(video ? "DavetChat ভিডিও কল" : "DavetChat অডিও কল");
        lbl.setTextColor(0xCCFFFFFF);
        lbl.setTextSize(15);
        root.addView(lbl);

        TextView av = new TextView(this);
        String ch = name.isEmpty() ? "?" : name.substring(0, name.offsetByCodePoints(0, 1));
        av.setText(ch);
        av.setTextColor(Color.WHITE);
        av.setTextSize(56);
        av.setGravity(Gravity.CENTER);
        GradientDrawable ag = new GradientDrawable();
        ag.setShape(GradientDrawable.OVAL);
        ag.setColor(accent);
        ag.setStroke(dp(3), 0x55FFFFFF);
        av.setBackground(ag);
        LinearLayout.LayoutParams alp = new LinearLayout.LayoutParams(dp(140), dp(140));
        alp.topMargin = dp(48);
        root.addView(av, alp);

        TextView nm = new TextView(this);
        nm.setText(name);
        nm.setTextColor(Color.WHITE);
        nm.setTextSize(30);
        nm.setGravity(Gravity.CENTER);
        nm.setPadding(0, dp(28), 0, 0);
        root.addView(nm);

        TextView st = new TextView(this);
        st.setText(video ? "ভিডিও কল আসছে…" : "অডিও কল আসছে…");
        st.setTextColor(0xDDFFFFFF);
        st.setTextSize(17);
        st.setGravity(Gravity.CENTER);
        st.setPadding(0, dp(10), 0, 0);
        root.addView(st);

        View spacer = new View(this);
        root.addView(spacer, new LinearLayout.LayoutParams(1, 0, 1f));

        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        circle("✕", 0xFFE5303A, "কাটুন", new View.OnClickListener() {
            @Override public void onClick(View v) { CallActions.decline(IncomingCallActivity.this, callId); finish(); }
        }, row);
        circle(video ? "🎥" : "📞", 0xFF17A84F, "ধরুন", new View.OnClickListener() {
            @Override public void onClick(View v) { CallActions.answer(IncomingCallActivity.this, callId); finish(); }
        }, row);
        root.addView(row, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        setContentView(root);
    }

    @Override public void onBackPressed() { /* কল চলাকালীন Back চাপলে কিছু হবে না */ }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        h.removeCallbacksAndMessages(null);
        try { unregisterReceiver(finishRx); } catch (Exception ignored) {}
    }
}
