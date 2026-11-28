package com.davetchat.app;

import android.Manifest;
import android.app.AlertDialog;
import android.app.NotificationManager;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.WindowManager;
import android.webkit.ValueCallback;
import android.webkit.WebView;
import androidx.activity.OnBackPressedCallback;

import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.getcapacitor.BridgeActivity;
import com.google.firebase.messaging.FirebaseMessaging;

import org.json.JSONObject;

import java.lang.ref.WeakReference;

public class MainActivity extends BridgeActivity {
    private boolean askedThisLaunch = false;

    /** পেজ লোডের শুরুতেই window.DavetNative বসাই, যাতে index.html শুরু থেকেই পায় */
    @Override
    protected void load() {
        super.load();
        try {
            WebView w = getBridge().getWebView();
            w.addJavascriptInterface(new DavetNative(this), "DavetNative");
            AppState.web = new WeakReference<>(w);
        } catch (Exception ignored) {}
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        NotifHelper.ensureChannels(this);
        // Back: আগে অ্যাপের ভেতরে পিছনে যাই (চ্যাট → লিস্ট); কিছু খোলা না থাকলে অ্যাপ ব্যাকগ্রাউন্ডে (বন্ধ নয়)
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                try {
                    WebView w = getBridge().getWebView();
                    w.evaluateJavascript("(function(){try{return window.__davetBack?String(window.__davetBack()):'false'}catch(e){return 'false'}})()", new ValueCallback<String>() {
                        @Override public void onReceiveValue(String v) {
                            if (v == null || !v.contains("true")) moveTaskToBack(true);
                        }
                    });
                } catch (Exception e) { moveTaskToBack(true); }
            }
        });
        handleIntent(getIntent());
        fetchToken();
        startKeepAlive();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleIntent(intent);
    }

    private void handleIntent(Intent i) {
        if (i == null) return;
        String act = i.getStringExtra("davet_action");
        String callId = i.getStringExtra("davet_call_id");
        String chat = i.getStringExtra("davet_chat");
        i.removeExtra("davet_action");
        i.removeExtra("davet_call_id");
        i.removeExtra("davet_chat");
        if (act != null) {
            if ("answer".equals(act)) allowOverLockScreen(true);   // লক থাকলেও কল স্ক্রিন লক-স্ক্রিনের ওপরে দেখাতে
            NotifHelper.cancelCall(this);
            // পেজ চালু থাকলে CallActions আগেই JS-কে জানিয়েছে; বন্ধ থাকলে পেজ খোলার সময় এটা পড়বে
            if (!AppState.pageReady) AppState.setPending(this, act, callId);
            else if ("decline".equals(act)) AppState.js("window.__davetCallAction&&window.__davetCallAction('decline'," + JSONObject.quote(callId == null ? "" : callId) + ")");
        } else if (chat != null) {
            if (AppState.pageReady) AppState.js("window.__davetOpenChat&&window.__davetOpenChat(" + JSONObject.quote(chat) + ")");
            else AppState.setPending(this, "open-chat", chat);
        }
    }

    private void allowOverLockScreen(boolean on) {
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(on);
            setTurnScreenOn(on);
        } else if (on) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED | WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
    }

    void fetchToken() {
        try {
            FirebaseMessaging.getInstance().getToken().addOnSuccessListener(new com.google.android.gms.tasks.OnSuccessListener<String>() {
                @Override public void onSuccess(String t) {
                    if (t == null || t.isEmpty()) return;
                    AppState.setToken(MainActivity.this, t);
                    AppState.js("window.dispatchEvent(new CustomEvent('davet-fcm-token',{detail:" + JSONObject.quote(t) + "}))");
                }
            });
        } catch (Exception ignored) {}
    }

    private void startKeepAlive() {
        try {
            ContextCompat.startForegroundService(this, new Intent(this, KeepAliveService.class));
        } catch (Exception ignored) {}
    }

    @Override
    public void onResume() {
        super.onResume();
        AppState.foreground = true;
        askPermissions(false);
    }

    @Override
    public void onPause() {
        AppState.foreground = false;
        super.onPause();
    }

    @Override
    public void onStop() {
        super.onStop();
        allowOverLockScreen(false);   // কল শেষ/অ্যাপ পেছনে গেলে লক-স্ক্রিনের ওপরে দেখানো বন্ধ
    }

    @Override
    public void onDestroy() {
        AppState.foreground = false;
        AppState.pageReady = false;
        AppState.web = null;
        if (isFinishing()) stopService(new Intent(this, KeepAliveService.class));   // ব্যবহারকারী অ্যাপ বন্ধ করলে ব্যাকগ্রাউন্ড সংযোগও বন্ধ
        super.onDestroy();
    }

    /* ---------- অনুমতি: একবারে একটা করে, বাংলায় বুঝিয়ে ---------- */
    void askPermissions(boolean force) {
        if (askedThisLaunch && !force) return;
        SharedPreferences p = AppState.prefs(this);
        // ১) Notification (Android 13+)
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            if (force || p.getInt("n_ask", 0) < 3) {
                p.edit().putInt("n_ask", p.getInt("n_ask", 0) + 1).apply();
                ActivityCompat.requestPermissions(this, new String[]{Manifest.permission.POST_NOTIFICATIONS}, 7001);
            }
            return;
        }
        // ২) লক-স্ক্রিনে পূর্ণ-স্ক্রিন কল (Android 14+)
        if (Build.VERSION.SDK_INT >= 34) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            if (!nm.canUseFullScreenIntent() && (force || p.getInt("f_ask", 0) < 3)) {
                askedThisLaunch = true;
                p.edit().putInt("f_ask", p.getInt("f_ask", 0) + 1).apply();
                dialog("লক-স্ক্রিনে কল দেখাতে",
                        "ফোন লক থাকলে কল এলে স্ক্রিন জ্বলে পূর্ণ-স্ক্রিনে দেখাতে \"পূর্ণ-স্ক্রিন Notification\" অনুমতি চালু করুন।",
                        new Runnable() { @Override public void run() {
                            try {
                                startActivity(new Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:" + getPackageName())));
                            } catch (Exception e) { openAppSettings(); }
                        } });
                return;
            }
        }
        // ৩) ব্যাটারি অপটিমাইজেশন থেকে ছাড়
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (Build.VERSION.SDK_INT >= 23 && pm != null && !pm.isIgnoringBatteryOptimizations(getPackageName()) && (force || p.getInt("b_ask", 0) < 3)) {
            askedThisLaunch = true;
            p.edit().putInt("b_ask", p.getInt("b_ask", 0) + 1).apply();
            dialog("কল ঠিকমতো পেতে",
                    "অ্যাপ ব্যাকগ্রাউন্ডে থাকলেও কল ও মেসেজ পেতে এবং অ্যাক্টিভ থাকতে ব্যাটারি সীমাবদ্ধতা থেকে DavetChat-কে ছাড় দিন।",
                    new Runnable() { @Override public void run() {
                        try {
                            startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:" + getPackageName())));
                        } catch (Exception e) { openAppSettings(); }
                    } });
        }
    }

    private void openAppSettings() {
        try { startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + getPackageName()))); } catch (Exception ignored) {}
    }

    private void dialog(String title, String msg, final Runnable ok) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(msg).setCancelable(true)
                .setPositiveButton("চালু করুন", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) { ok.run(); }
                })
                .setNegativeButton("পরে", null).show();
    }
}
