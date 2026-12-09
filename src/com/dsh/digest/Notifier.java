package com.dsh.digest;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public final class Notifier {
    public static final String CH_RUN = "run";
    public static final String CH_DIGEST = "digest";

    public static void channels(Context c) {
        if (Build.VERSION.SDK_INT < 26) return;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        NotificationChannel run = new NotificationChannel(CH_RUN, "总结进行中", NotificationManager.IMPORTANCE_LOW);
        nm.createNotificationChannel(run);
        NotificationChannel dg = new NotificationChannel(CH_DIGEST, "每日总结", NotificationManager.IMPORTANCE_DEFAULT);
        dg.setShowBadge(true);
        nm.createNotificationChannel(dg);
    }

    public static Notification progress(Context c) {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, CH_RUN) : new Notification.Builder(c);
        b.setSmallIcon(android.R.drawable.stat_notify_sync)
                .setContentTitle("正在写今天的总结")
                .setContentText("读数据、想一句话，马上好")
                .setOngoing(true);
        return b.build();
    }

    public static void show(Context c, String text) {
        channels(c);
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        Intent open = new Intent(c, DigestService.class);
        open.putExtra("mode", "overlay");
        open.putExtra("text", text);
        int flags = Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE : PendingIntent.FLAG_UPDATE_CURRENT;
        PendingIntent pi = PendingIntent.getService(c, 0, open, flags);
        String title = "今日总结 · " + new SimpleDateFormat("M月d日", Locale.CHINA).format(new Date());
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, CH_DIGEST) : new Notification.Builder(c);
        b.setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(pi)
                .setAutoCancel(true);
        nm.notify(2, b.build());
    }
}
