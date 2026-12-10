package com.dsh.digest;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 接住小米运动健康进程里 hook 发过来的页面文字。 */
public class HealthReceiver extends BroadcastReceiver {
    private static final String TOKEN = "dsh-digest-17";

    @Override
    public void onReceive(Context context, Intent intent) {
        try {
            if (!"com.dsh.digest.HEALTH".equals(intent.getAction())) return;
            Bundle b = intent.getExtras();
            if (b == null || !TOKEN.equals(b.getString("t"))) return;
            String reports = b.getString("reports");
            if (reports != null) {
                JSONObject o = new JSONObject(reports);
                JSONObject h = new JSONObject();
                for (String k : new String[]{"steps", "calorie", "sleepMin", "hr", "spo2", "sleepScore", "sleepStart", "sleepEnd"}) {
                    if (o.has(k)) h.put(k, o.get(k));
                }
                h.put("day", Health.dayKey());
                h.put("at", System.currentTimeMillis());
                h.put("source", "repo");
                Health.store(context, h);
                return;
            }
            JSONArray arr = new JSONArray(b.getString("lines", "[]"));
            List<String> lines = new ArrayList<>();
            for (int i = 0; i < arr.length(); i++) lines.add(arr.optString(i));
            JSONObject parsed = Health.parse(lines);
            if (parsed != null) Health.store(context, parsed);
        } catch (Throwable t) {
            Logs.add("收健康数据出错：" + t);
        }
    }
}
