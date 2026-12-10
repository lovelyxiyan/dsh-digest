package com.dsh.digest;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import java.util.Calendar;

/** 每天到点把小米运动健康拉起来，让它把手环数据同步一遍。 */
public class WakeReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            Intent launch = context.getPackageManager().getLaunchIntentForPackage("com.mi.health");
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                context.startActivity(launch);
                Logs.add("唤起小米运动健康同步 " + new java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).format(new java.util.Date()));
            } else {
                Logs.add("找不到小米运动健康，唤起失败");
            }
        } catch (Throwable t) {
            Logs.add("唤起小米运动健康失败：" + t);
        }
        Scheduler.scheduleWake(context);
    }
}
