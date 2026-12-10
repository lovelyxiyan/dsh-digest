package com.dsh.digest;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.PowerManager;

import java.util.Calendar;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            Config s = Config.load(context);
            if (!s.enabled) return;
            Scheduler.scheduleNext(context);
            Scheduler.scheduleWake(context);
            Logs.add("开机/更新后重新排程 " + s.time);

            long lastAt = Config.sp(context).getLong("lastAt", 0);
            if (!isToday(lastAt) && pastTodayTime(s.time)) {
                Logs.add("今天还没生成且已过点，开机补一次");
                Intent svc = new Intent(context, DigestService.class);
                svc.putExtra("source", "开机补");
                if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(svc);
                else context.startService(svc);
            }
        } catch (Throwable t) {
            Logs.add("排程失败：" + t);
        }
    }

    private boolean isToday(long ms) {
        if (ms <= 0) return false;
        Calendar a = Calendar.getInstance();
        Calendar b = Calendar.getInstance();
        a.setTimeInMillis(ms);
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR)
                && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR);
    }

    private boolean pastTodayTime(String hhmm) {
        try {
            String[] hm = hhmm.split(":");
            Calendar now = Calendar.getInstance();
            int nowMin = now.get(Calendar.HOUR_OF_DAY) * 60 + now.get(Calendar.MINUTE);
            return nowMin >= Integer.parseInt(hm[0]) * 60 + Integer.parseInt(hm[1]);
        } catch (Throwable t) {
            return false;
        }
    }
}
