package com.davetchat.app;

import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;

import org.json.JSONObject;

import java.util.Map;

/** Cloudflare Worker থেকে আসা FCM পুশ ধরে: কল, কল-বাতিল, কল-শেষ, নতুন মেসেজ। */
public class DavetFirebaseService extends FirebaseMessagingService {

    @Override
    public void onNewToken(String token) {
        AppState.setToken(this, token);
        AppState.js("window.dispatchEvent(new CustomEvent('davet-fcm-token',{detail:" + JSONObject.quote(token) + "}))");
    }

    private static String g(Map<String, String> d, String k) {
        String v = d.get(k);
        return v == null ? "" : v;
    }

    @Override
    public void onMessageReceived(RemoteMessage m) {
        Map<String, String> d = m.getData();
        String type = g(d, "type");
        String callId = g(d, "callId");
        String name = g(d, "fromName").isEmpty() ? "অজানা" : g(d, "fromName");
        String phone = g(d, "fromPhone");

        if ("call".equals(type)) {
            if (AppState.foreground) return;   // অ্যাপ সামনে খোলা: অ্যাপের নিজের কল স্ক্রিনই দেখাবে
            long ts = 0;
            try { ts = Long.parseLong(g(d, "ts")); } catch (Exception ignored) {}
            if (ts > 0 && System.currentTimeMillis() - ts > 60000) return;   // পুরনো কল
            if (callId.isEmpty() || !AppState.markActiveCall(this, callId)) return;   // একই কলে ডুপ্লিকেট নয়
            NotifHelper.showIncomingCall(this, callId, name, phone, "video".equals(g(d, "callType")));
        } else if ("call-cancel".equals(type)) {
            NotifHelper.cancelCall(this);
            if (!AppState.foreground) NotifHelper.showMissedCall(this, name, phone);
        } else if ("call-end".equals(type)) {
            NotifHelper.cancelCall(this);
        } else if ("msg".equals(type)) {
            if (AppState.foreground) return;   // অ্যাপ সামনে খোলা
            String chatId = g(d, "chatId");
            if (chatId.isEmpty()) return;
            NotifHelper.showMessage(this, chatId, g(d, "title").isEmpty() ? "DavetChat" : g(d, "title"), g(d, "body"),
                    g(d, "avatarName"), g(d, "avatarKey"));
        }
    }
}
