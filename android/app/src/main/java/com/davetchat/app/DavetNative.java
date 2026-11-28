package com.davetchat.app;

import android.content.Intent;
import android.net.Uri;
import android.webkit.JavascriptInterface;

/** index.html-এর JavaScript থেকে window.DavetNative নামে ডাকা যায়। */
public class DavetNative {
    private final MainActivity act;

    DavetNative(MainActivity a) { act = a; }

    /** ফোনের FCM টোকেন (না থাকলে খালি; পরে 'davet-fcm-token' ইভেন্টে আসবে) */
    @JavascriptInterface
    public String getFcmToken() {
        String t = AppState.token(act);
        if (t.isEmpty()) act.fetchToken();
        return t;
    }

    /** অ্যাপ বন্ধ থাকা অবস্থায় Notification থেকে এলে কী করতে হবে: {"action":"answer|decline|open-chat","callId":"..","chatId":".."} */
    @JavascriptInterface
    public String consumePendingAction() {
        AppState.pageReady = true;
        return AppState.consumePending(act);
    }

    /** ফোনে ইনস্টল করা অ্যাপের ভার্সন (যেমন 1.0.0) */
    @JavascriptInterface
    public String getVersion() {
        try { return act.getPackageManager().getPackageInfo(act.getPackageName(), 0).versionName; } catch (Exception e) { return "1.0.0"; }
    }

    /** লিংক ব্রাউজারে খোলে (অ্যাপ থেকে বের না করে অ্যাপের ভেতরের পেজ ঠিক রেখে) */
    @JavascriptInterface
    public void openUrl(final String u) {
        try {
            if (u == null || !u.startsWith("https://")) return;
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(u));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(i);
        } catch (Exception ignored) {}
    }

    @JavascriptInterface
    public void dismissCall(String id) { NotifHelper.cancelCall(act); }

    @JavascriptInterface
    public void moveToBack() {
        act.runOnUiThread(new Runnable() { @Override public void run() { act.moveTaskToBack(true); } });
    }

    @JavascriptInterface
    public boolean isForeground() { return AppState.foreground; }

    /** কল-সংক্রান্ত অনুমতিগুলো (Notification, লক-স্ক্রিন কল, ব্যাটারি) আবার দেখাতে */
    @JavascriptInterface
    public void openCallSettings() {
        act.runOnUiThread(new Runnable() { @Override public void run() { act.askPermissions(true); } });
    }
}
