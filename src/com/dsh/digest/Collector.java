package com.dsh.digest;

import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 采集：今天的各 App 前台时长 + hook 送来的身体数据。 */
public final class Collector {

    private static class Row {
        final String pkg;
        final long ms;
        Row(String pkg, long ms) { this.pkg = pkg; this.ms = ms; }
    }

    private static String label(Context c, String pkg) {
        try {
            PackageManager pm = c.getPackageManager();
            ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
            String s = String.valueOf(pm.getApplicationLabel(ai));
            return s.length() > 0 ? s : pkg;
        } catch (Throwable t) {
            String[] parts = pkg.split("\\.");
            return parts.length > 0 ? parts[parts.length - 1] : pkg;
        }
    }

    /** 用事件流自己配对「谁在前台」，比 queryAndAggregateUsageStats 准。 */
    private static Map<String, Long> foregroundToday(Context c, long start, long end) {
        Map<String, Long> acc = new HashMap<>();
        UsageStatsManager usm = (UsageStatsManager) c.getSystemService(Context.USAGE_STATS_SERVICE);
        UsageEvents events = usm.queryEvents(start, end);
        if (events == null) return acc;
        UsageEvents.Event e = new UsageEvents.Event();
        String cur = null;
        long curStart = 0;
        while (events.hasNextEvent()) {
            events.getNextEvent(e);
            int type = e.getEventType();
            if (type == UsageEvents.Event.ACTIVITY_RESUMED) {
                String pkg = e.getPackageName();
                if (pkg == null) continue;
                long at = e.getTimeStamp();
                if (cur != null) add(acc, cur, at - curStart);
                cur = pkg;
                curStart = at;
            } else if (type == UsageEvents.Event.SCREEN_NON_INTERACTIVE
                    || type == UsageEvents.Event.KEYGUARD_SHOWN) {
                if (cur != null) {
                    add(acc, cur, e.getTimeStamp() - curStart);
                    cur = null;
                }
            }
        }
        if (cur != null) add(acc, cur, end - curStart);
        return acc;
    }

    private static void add(Map<String, Long> acc, String pkg, long ms) {
        long d = Math.max(0L, Math.min(ms, 6 * 3600_000L)); // 单段最多算 6 小时，防事件缺失
        Long old = acc.get(pkg);
        acc.put(pkg, (old == null ? 0L : old) + d);
    }

    public static JSONObject collect(Context c) {
        JSONObject out = new JSONObject();
        try {
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, 0);
            cal.set(Calendar.MINUTE, 0);
            cal.set(Calendar.SECOND, 0);
            cal.set(Calendar.MILLISECOND, 0);
            long start = cal.getTimeInMillis();
            long end = System.currentTimeMillis();

            Map<String, Long> acc = foregroundToday(c, start, end);
            List<Row> rows = new ArrayList<>();
            long total = 0;
            for (Map.Entry<String, Long> en : acc.entrySet()) {
                long ms = en.getValue();
                total += ms;
                if (ms >= 60_000L) rows.add(new Row(en.getKey(), ms));
            }
            Collections.sort(rows, new Comparator<Row>() {
                public int compare(Row a, Row b) { return Long.compare(b.ms, a.ms); }
            });

            JSONArray apps = new JSONArray();
            StringBuilder raw = new StringBuilder();
            int put = 0;
            for (int i = 0; i < rows.size() && put < 6; i++) {
                Row r = rows.get(i);
                int min = (int) (r.ms / 60000L);
                if (raw.length() < 260) raw.append(r.pkg).append('=').append(min).append("  ");
                JSONObject a = new JSONObject();
                a.put("name", label(c, r.pkg));
                a.put("pkg", r.pkg);
                a.put("min", min);
                apps.put(a);
                put++;
            }
            JSONObject usage = new JSONObject();
            usage.put("screenMin", (int) (total / 60000L));
            usage.put("apps", apps);
            usage.put("ok", rows.size() > 0);
            out.put("usage", usage);
            Logs.add("使用时长：" + (total / 60000L) + " 分钟，" + rows.size() + " 个 App");
            Logs.add("原始用量：" + raw);
        } catch (Throwable t) {
            Logs.add("读使用时长失败：" + t);
            try {
                JSONObject usage = new JSONObject();
                usage.put("ok", false);
                out.put("usage", usage);
            } catch (Throwable ignored) {}
        }
        JSONObject health = Health.today(c);
        try {
            out.put("health", health == null ? new JSONObject() : health);
            out.put("at", System.currentTimeMillis());
        } catch (Throwable ignored) {}
        return out;
    }
}
