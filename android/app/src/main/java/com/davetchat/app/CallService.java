package com.davetchat.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;

/**
 * কল চলার সময় চালু থাকে। Android নিয়ম: অ্যাপ অন্য অ্যাপের পেছনে গেলে "microphone" ধরনের
 * Foreground Service না থাকলে মাইক বন্ধ হয়ে যায় (ফলে অন্যজন কথা শুনতে পায় না)।
 * কল শেষ হলে index.html থেকে DavetNative.setCallActive(false) ডাকলে এটা বন্ধ হয়।
 */
public class CallService extends Service {
    static final String EXTRA_NAME = "name";
    private static final String CH_CALL_ACTIVE = "call_active_v1";
    private static final int CALL_ACTIVE_ID = 1002;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String name = intent == null ? null : intent.getStringExtra(EXTRA_NAME);
        if (name == null || name.isEmpty()) name = "DavetChat";

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
            NotificationChannel ch = new NotificationChannel(CH_CALL_ACTIVE, "চলমান কল", NotificationManager.IMPORTANCE_LOW);
            ch.setDescription("কল চলার সময় মাইক চালু রাখতে");
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }

        PendingIntent pi = PendingIntent.getActivity(this, 16, NotifHelper.mainIntent(this, null, null, null), NotifHelper.flags());
        Notification n = new NotificationCompat.Builder(this, CH_CALL_ACTIVE)
                .setSmallIcon(android.R.drawable.stat_sys_phone_call)
                .setContentTitle("DavetChat কল চলছে")
                .setContentText(name)
                .setCategory(NotificationCompat.CATEGORY_CALL)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(true)
                .setShowWhen(true)
                .setContentIntent(pi).build();
        try {
            ServiceCompat.startForeground(this, CALL_ACTIVE_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        } catch (Exception e) {
            stopSelf();
        }
        return START_NOT_STICKY;
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
