package com.dsh.digest;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** 每天到点叫一次。 */
public final class Scheduler {
    public static void scheduleNext(Context c) {
        Config s = Config.load(c);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        Intent i = new Intent(c, AlarmReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getBroadcast(c, 1, i, flags);

        Calendar cal = Calendar.getInstance();
        String[] hm = s.time.split(":");
        cal.set(Calendar.HOUR_OF_DAY, Integer.parseInt(hm[0]));
        cal.set(Calendar.MINUTE, Integer.parseInt(hm[1]));
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (cal.getTimeInMillis() <= System.currentTimeMillis()) {
            cal.add(Calendar.DAY_OF_YEAR, 1);
        }
        long at = cal.getTimeInMillis();
        try {
            if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            else am.setExact(AlarmManager.RTC_WAKEUP, at, pi);
            Logs.add("下次 " + new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date(at)));
        } catch (Throwable t) {
            am.set(AlarmManager.RTC_WAKEUP, at, pi);
            Logs.add("精确闹钟失败，用普通闹钟：" + t);
        }
    }

    /** 每天定时把小米运动健康拉起来同步一次；关掉时会取消。 */
    public static void scheduleWake(Context c) {
        Config s = Config.load(c);
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        Intent i = new Intent(c, WakeReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getBroadcast(c, 3, i, flags);
        if (!s.wakeHealth) {
            am.cancel(pi);
            return;
        }
        Calendar cal = Calendar.getInstance();
        String[] hm = s.wakeTime.split(":");
        cal.set(Calendar.HOUR_OF_DAY, Integer.parseInt(hm[0]));
        cal.set(Calendar.MINUTE, Integer.parseInt(hm[1]));
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        if (cal.getTimeInMillis() <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR, 1);
        long at = cal.getTimeInMillis();
        try {
            if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            else am.setExact(AlarmManager.RTC_WAKEUP, at, pi);
            Logs.add("下次唤起 " + new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date(at)));
        } catch (Throwable t) {
            am.set(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    public static String nextText(Context c) {
        try {
            Calendar cal = Calendar.getInstance();
            String[] hm = Config.load(c).time.split(":");
            cal.set(Calendar.HOUR_OF_DAY, Integer.parseInt(hm[0]));
            cal.set(Calendar.MINUTE, Integer.parseInt(hm[1]));
            cal.set(Calendar.SECOND, 0);
            if (cal.getTimeInMillis() <= System.currentTimeMillis()) cal.add(Calendar.DAY_OF_YEAR, 1);
            return new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date(cal.getTimeInMillis()));
        } catch (Throwable t) {
            return "—";
        }
    }
}
