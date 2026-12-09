package com.dsh.digest;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            Config s = Config.load(context);
            if (s.enabled) Scheduler.scheduleNext(context);
            Logs.add("开机/更新后重新排程 " + s.time);
        } catch (Throwable t) {
            Logs.add("排程失败：" + t);
        }
    }
}
