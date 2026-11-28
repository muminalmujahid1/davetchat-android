package com.davetchat.app;

import android.app.Notification;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;

/**
 * অ্যাপ অন্য অ্যাপের পেছনে চলে গেলেও চালু রাখে, যাতে আপনাকে "অ্যাক্টিভ" দেখায়।
 * (স্ক্রিনে একটা ছোট নিঃশব্দ Notification থাকবে — Android নিয়ম অনুযায়ী এটা বাধ্যতামূলক।)
 */
public class KeepAliveService extends Service {
    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        NotifHelper.ensureChannels(this);
        PendingIntent pi = PendingIntent.getActivity(this, 15, NotifHelper.mainIntent(this, null, null, null), NotifHelper.flags());
        Notification n = new NotificationCompat.Builder(this, NotifHelper.CH_KEEP)
                .setSmallIcon(android.R.drawable.stat_notify_chat)
                .setContentTitle("DavetChat চালু আছে")
                .setContentText("কল ও মেসেজ পেতে অ্যাপটি ব্যাকগ্রাউন্ডে সংযুক্ত")
                .setPriority(NotificationCompat.PRIORITY_MIN)
                .setOngoing(true)
                .setShowWhen(false)
                .setContentIntent(pi).build();
        try {
            if (Build.VERSION.SDK_INT >= 34) {
                ServiceCompat.startForeground(this, NotifHelper.KEEP_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
            } else {
                startForeground(NotifHelper.KEEP_ID, n);
            }
        } catch (Exception e) {
            stopSelf();
        }
        return START_NOT_STICKY;   // সিস্টেম ব্যাকগ্রাউন্ড থেকে নিজে চালু করলে ক্র্যাশ হতে পারে, তাই নয়
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
