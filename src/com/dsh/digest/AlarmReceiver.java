package com.dsh.digest;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        Intent svc = new Intent(context, DigestService.class);
        svc.putExtra("source", "定时");
        try {
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(svc);
            else context.startService(svc);
            Logs.add("闹钟触发");
        } catch (Throwable t) {
            Logs.add("启动失败：" + t);
        }
        Scheduler.scheduleNext(context);
    }
}
