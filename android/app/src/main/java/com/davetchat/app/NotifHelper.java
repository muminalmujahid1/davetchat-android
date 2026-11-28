package com.davetchat.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.Person;

/** সব Notification ও Channel এখানে। */
final class NotifHelper {
    static final String CH_CALLS = "calls_v2";
    static final String CH_MSGS = "messages_v1";
    static final String CH_MISSED = "missed_v1";
    static final String CH_KEEP = "keepalive_v1";
    static final String CALL_TAG = "call";
    static final int CALL_ID = 2001;
    static final int KEEP_ID = 1001;
    static final String ACTION_FINISH_CALL = "com.davetchat.app.FINISH_CALL";
    private static final long[] RING_VIBE = {0, 800, 600, 800, 600, 800, 600};

    private NotifHelper() {}

    static NotificationManager nm(Context c) {
        return (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    static void ensureChannels(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager m = nm(c);

        Uri ring = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
        AudioAttributes ringAttr = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
        NotificationChannel calls = new NotificationChannel(CH_CALLS, "ইনকামিং কল", NotificationManager.IMPORTANCE_HIGH);
        calls.setDescription("কল এলে রিংটোনসহ Popup ও লক-স্ক্রিন কল");
        calls.setSound(ring, ringAttr);
        calls.enableVibration(true);
        calls.setVibrationPattern(RING_VIBE);
        calls.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
        m.createNotificationChannel(calls);

        NotificationChannel msgs = new NotificationChannel(CH_MSGS, "মেসেজ", NotificationManager.IMPORTANCE_HIGH);
        msgs.setDescription("নতুন চ্যাট মেসেজ");
        msgs.enableVibration(true);
        m.createNotificationChannel(msgs);

        NotificationChannel missed = new NotificationChannel(CH_MISSED, "মিসড কল", NotificationManager.IMPORTANCE_DEFAULT);
        m.createNotificationChannel(missed);

        NotificationChannel keep = new NotificationChannel(CH_KEEP, "ব্যাকগ্রাউন্ডে চালু", NotificationManager.IMPORTANCE_MIN);
        keep.setDescription("অন্য অ্যাপে থাকলেও আপনাকে অ্যাক্টিভ দেখাতে");
        keep.setShowBadge(false);
        m.createNotificationChannel(keep);
    }

    static int flags() {
        return PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
    }

    /** মূল অ্যাপ খোলার Intent (কল ধরা/কাটা/চ্যাট খোলার তথ্যসহ) */
    static Intent mainIntent(Context c, String action, String callId, String chatId) {
        Intent i = new Intent(c, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        if (action != null) i.putExtra("davet_action", action);
        if (callId != null) i.putExtra("davet_call_id", callId);
        if (chatId != null) i.putExtra("davet_chat", chatId);
        return i;
    }

    static Bitmap avatar(String name, String key) {
        int s = 128;
        Bitmap b = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888);
        Canvas cv = new Canvas(b);
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setColor(AppState.colorFor(key != null ? key : name));
        cv.drawCircle(s / 2f, s / 2f, s / 2f, p);
        p.setColor(0xFFFFFFFF);
        p.setTextAlign(Paint.Align.CENTER);
        p.setTypeface(Typeface.DEFAULT_BOLD);
        p.setTextSize(s * 0.5f);
        String ch = (name == null || name.isEmpty()) ? "?" : name.substring(0, name.offsetByCodePoints(0, 1));
        cv.drawText(ch, s / 2f, s / 2f - (p.descent() + p.ascent()) / 2f, p);
        return b;
    }

    /** ইনকামিং কল: আনলক থাকলে Heads-up Popup, লক থাকলে স্ক্রিন জ্বলে পূর্ণ-স্ক্রিন কল (IncomingCallActivity) */
    static void showIncomingCall(Context c, String callId, String name, String phone, boolean video) {
        ensureChannels(c);
        Intent full = new Intent(c, IncomingCallActivity.class);
        full.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        full.putExtra("callId", callId).putExtra("name", name).putExtra("phone", phone).putExtra("video", video);
        PendingIntent fullPi = PendingIntent.getActivity(c, 11, full, flags());

        Intent ans = new Intent(c, CallActionActivity.class).putExtra("act", "answer").putExtra("callId", callId);
        ans.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        Intent dec = new Intent(c, CallActionActivity.class).putExtra("act", "decline").putExtra("callId", callId);
        dec.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent ansPi = PendingIntent.getActivity(c, 12, ans, flags());
        PendingIntent decPi = PendingIntent.getActivity(c, 13, dec, flags());

        Person caller = new Person.Builder().setName(name).setImportant(true).build();
        NotificationCompat.Builder b = new NotificationCompat.Builder(c, CH_CALLS)
                .setSmallIcon(android.R.drawable.sym_call_incoming)
                .setContentTitle(name)
                .setContentText(video ? "ভিডিও কল আসছে…" : "অডিও কল আসছে…")
                .setLargeIcon(avatar(name, phone))
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setOngoing(true)
                .setAutoCancel(false)
                .setTimeoutAfter(45000)
                .setContentIntent(fullPi)
                .setFullScreenIntent(fullPi, true)
                .setStyle(NotificationCompat.CallStyle.forIncomingCall(caller, decPi, ansPi));
        if (Build.VERSION.SDK_INT < 26) {
            b.setSound(RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE), android.media.AudioManager.STREAM_RING);
            b.setVibrate(RING_VIBE);
        }
        Notification n = b.build();
        n.flags |= Notification.FLAG_INSISTENT;   // কল না ধরা/কাটা পর্যন্ত রিংটোন ও ভাইব্রেশন চলতে থাকবে
        nm(c).notify(CALL_TAG, CALL_ID, n);
    }

    static void cancelCall(Context c) {
        nm(c).cancel(CALL_TAG, CALL_ID);
        c.sendBroadcast(new Intent(ACTION_FINISH_CALL).setPackage(c.getPackageName()));
    }

    static void showMissedCall(Context c, String name, String phone) {
        ensureChannels(c);
        PendingIntent pi = PendingIntent.getActivity(c, 14, mainIntent(c, null, null, null), flags());
        Notification n = new NotificationCompat.Builder(c, CH_MISSED)
                .setSmallIcon(android.R.drawable.sym_call_missed)
                .setContentTitle("মিসড কল")
                .setContentText(name + " আপনাকে কল করেছিলেন")
                .setLargeIcon(avatar(name, phone))
                .setAutoCancel(true)
                .setContentIntent(pi).build();
        nm(c).notify("missed", 2002, n);
    }

    static void showMessage(Context c, String chatId, String title, String body, String avatarName, String avatarKey) {
        ensureChannels(c);
        PendingIntent pi = PendingIntent.getActivity(c, Math.abs(chatId.hashCode()), mainIntent(c, null, null, chatId), flags());
        Notification n = new NotificationCompat.Builder(c, CH_MSGS)
                .setSmallIcon(android.R.drawable.sym_action_chat)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setLargeIcon(avatar(avatarName, avatarKey))
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(Notification.DEFAULT_ALL)
                .setOnlyAlertOnce(false)
                .setAutoCancel(true)
                .setContentIntent(pi).build();
        nm(c).notify("chat_" + chatId, 3000, n);
    }
}
