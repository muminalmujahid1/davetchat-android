package com.davetchat.app;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.Handler;
import android.os.Looper;
import android.webkit.WebView;

import org.json.JSONException;
import org.json.JSONObject;

import java.lang.ref.WeakReference;

/** অ্যাপের সব অংশের (Activity, FCM সার্ভিস, Notification) মধ্যে ভাগ করা অবস্থা। */
final class AppState {
    /** MainActivity এখন সামনে (স্ক্রিনে) আছে কি না */
    static volatile boolean foreground = false;
    /** WebView-এর পেজ লোড হয়ে JS চালু কি না (পেজ নিজে consumePendingAction ডাকলে true হয়) */
    static volatile boolean pageReady = false;
    static volatile WeakReference<WebView> web = null;

    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final int[] PALETTE = {0xFFE5484D, 0xFF8E4EC6, 0xFF3E63DD, 0xFF0091FF, 0xFF12A594, 0xFF30A46C, 0xFFF76B15, 0xFFAB6400, 0xFFD6409F, 0xFF5C6C7A};

    private AppState() {}

    static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences("davet", Context.MODE_PRIVATE);
    }

    static String token(Context c) { return prefs(c).getString("fcm", ""); }

    static void setToken(Context c, String t) { prefs(c).edit().putString("fcm", t).apply(); }

    static void setPending(Context c, String action, String id) {
        prefs(c).edit().putString("pa", action).putString("pid", id == null ? "" : id).putLong("pt", System.currentTimeMillis()).apply();
    }

    /** JSON {"action":..,"callId":..} অথবা খালি স্ট্রিং; ৩০ সেকেন্ডের পুরনো হলে বাতিল */
    static String consumePending(Context c) {
        SharedPreferences p = prefs(c);
        String a = p.getString("pa", "");
        String id = p.getString("pid", "");
        long t = p.getLong("pt", 0);
        p.edit().remove("pa").remove("pid").remove("pt").apply();
        if (a.isEmpty() || System.currentTimeMillis() - t > 30000) return "";
        try {
            return new JSONObject().put("action", a).put("callId", id).put("chatId", id).toString();
        } catch (JSONException e) {
            return "";
        }
    }

    /** একই কলের জন্য দুবার Notification না দেখাতে */
    static boolean markActiveCall(Context c, String callId) {
        SharedPreferences p = prefs(c);
        if (callId.equals(p.getString("ac", "")) && System.currentTimeMillis() - p.getLong("at", 0) < 60000) return false;
        p.edit().putString("ac", callId).putLong("at", System.currentTimeMillis()).apply();
        return true;
    }

    /** WebView-এর ভেতরে JavaScript চালায় (মূল থ্রেডে)। পেজ না থাকলে কিছুই হয় না। */
    static void js(final String script) {
        MAIN.post(new Runnable() {
            @Override public void run() {
                WeakReference<WebView> r = web;
                WebView w = r == null ? null : r.get();
                if (w != null) {
                    try { w.evaluateJavascript(script, null); } catch (Exception ignored) {}
                }
            }
        });
    }

    /** অ্যাপের ভেতরের avatar এর মতোই একই রঙ বাছাই (ফোন নম্বর/নাম থেকে) */
    static int colorFor(String key) {
        int sum = 0;
        String k = key == null || key.isEmpty() ? "?" : key;
        for (int i = 0; i < k.length(); i++) sum += k.charAt(i);
        return PALETTE[sum % PALETTE.length];
    }
}
