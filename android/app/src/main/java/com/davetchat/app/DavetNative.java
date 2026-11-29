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

    /** ফোনের নিজস্ব শেয়ার মেনু (WhatsApp, Facebook, Messenger… ফোনে যা আছে সব) – শুধু লেখা/লিংক */
    @JavascriptInterface
    public void share(final String title, final String text, final String url) {
        act.runOnUiThread(new Runnable() { @Override public void run() {
            try {
                String body = (text == null ? "" : text) + ((url == null || url.isEmpty()) ? "" : "\n" + url);
                Intent i = new Intent(Intent.ACTION_SEND);
                i.setType("text/plain");
                i.putExtra(Intent.EXTRA_SUBJECT, title == null ? "" : title);
                i.putExtra(Intent.EXTRA_TEXT, body);
                Intent c = Intent.createChooser(i, title == null ? "শেয়ার করুন" : title);
                c.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                act.startActivity(c);
            } catch (Exception ignored) {}
        } });
    }

    /** QR-এর ছবি (PNG, base64) শেয়ার – সাথে লেখা/লিংকও যায় */
    @JavascriptInterface
    public boolean shareImage(final String pngBase64, final String title, final String text) {
        try {
            byte[] bytes = android.util.Base64.decode(pngBase64, android.util.Base64.DEFAULT);
            java.io.File dir = new java.io.File(act.getCacheDir(), "share");
            if (!dir.exists()) dir.mkdirs();
            final java.io.File f = new java.io.File(dir, "davetchat-qr.png");
            java.io.FileOutputStream o = new java.io.FileOutputStream(f);
            o.write(bytes); o.close();
            final Uri uri = androidx.core.content.FileProvider.getUriForFile(act, act.getPackageName() + ".fileprovider", f);
            act.runOnUiThread(new Runnable() { @Override public void run() {
                try {
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType("image/png");
                    i.putExtra(Intent.EXTRA_STREAM, uri);
                    if (text != null && !text.isEmpty()) i.putExtra(Intent.EXTRA_TEXT, text);
                    i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    Intent c = Intent.createChooser(i, title == null ? "শেয়ার করুন" : title);
                    c.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    act.startActivity(c);
                } catch (Exception ignored) {}
            } });
            return true;
        } catch (Exception e) { return false; }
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
