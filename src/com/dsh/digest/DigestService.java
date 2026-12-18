package com.dsh.digest;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.Build;
import android.os.IBinder;
import android.os.PowerManager;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** 跑一次完整的：采数据 -> 调模型 -> 发通知。 */
public class DigestService extends Service {
    private static final int RETRY_MIN = 15;
    private static final int MAX_RETRY = 2;

    @Override
    public IBinder onBind(Intent intent) { return null; }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        try {
            Notifier.channels(this);
            startForeground(1, Notifier.progress(this));
        } catch (Throwable ignored) {}
        final String mode = intent == null ? "" : intent.getStringExtra("mode");
        if ("overlay".equals(mode)) {
            final String text = intent.getStringExtra("text");
            Overlay.show(this, text);
            new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
                public void run() {
                    try { stopForeground(true); } catch (Throwable ignored) {}
                    stopSelf();
                }
            }, 3000L);
            return START_NOT_STICKY;
        }
        final String source = intent == null ? "alarm" : intent.getStringExtra("source");
        new Thread(new Runnable() {
            public void run() {
                runOnce(source);
                try { stopForeground(true); } catch (Throwable ignored) {}
                stopSelf();
            }
        }, "digest-run").start();
        return START_NOT_STICKY;
    }

    private void waitForNetwork(long maxMs) {
        ConnectivityManager cm = (ConnectivityManager) getSystemService(CONNECTIVITY_SERVICE);
        if (cm == null) return;
        long end = System.currentTimeMillis() + maxMs;
        while (System.currentTimeMillis() < end) {
            try {
                NetworkInfo ni = cm.getActiveNetworkInfo();
                if (ni != null && ni.isConnected()) return;
                Thread.sleep(2000L);
            } catch (Throwable t) {
                return;
            }
        }
        Logs.add("等了 30 秒网络也没起来，先试一次");
    }

    private void runOnce(String source) {
        Logs.clear();
        Logs.add("开始（" + source + "）");
        PowerManager pm = (PowerManager) getSystemService(POWER_SERVICE);
        PowerManager.WakeLock lock = pm == null ? null
                : pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "dsh:digest");
        if (lock != null) {
            try { lock.acquire(10 * 60 * 1000L); } catch (Throwable ignored) {}
        }
        boolean ok = false;
        try {
            Config s = Config.load(this);
            JSONObject data = Collector.collect(this);
            Logs.add("数据：" + data);

            String extra = buildExtra(data);

            waitForNetwork(30_000L);
            String text = null;
            for (int attempt = 1; attempt <= 3 && text == null; attempt++) {
                try {
                    text = ApiClient.generate(s, data, extra, Config.sp(this).getString("lastText", ""));
                    Logs.add("模型返回 " + text.length() + " 字（第 " + attempt + " 次）");
                } catch (Throwable e) {
                    Logs.add("模型失败(第 " + attempt + " 次)：" + e.getMessage());
                    if (attempt < 3) {
                        try { Thread.sleep(attempt == 1 ? 5000L : 15000L); } catch (InterruptedException ignored) {}
                    }
                }
            }

            if (text == null) {
                text = ApiClient.fallback(data);
                Logs.add("四次都没成，改发短通知并排补跑");
                Notifier.show(this, "这次没接上，15 分钟后再试一次。\n" + text);
                scheduleRetry();
            } else {
                ok = true;
                Notifier.show(this, text);
                if (s.autoPop) Overlay.show(this, text);
                saveHistory(data);
                Config.sp(this).edit().putInt("retryCount", 0).apply();
                Logs.add("完成");
            }

            Config.sp(this).edit()
                    .putString("lastText", text)
                    .putLong("lastAt", System.currentTimeMillis())
                    .putString("lastData", data.toString())
                    .apply();
        } catch (Throwable t) {
            Logs.add("整次失败：" + t);
            Notifier.show(this, "这次没跑成：" + t.getMessage() + "\n点开可以看日志。");
            scheduleRetry();
        } finally {
            Logs.dumpTo(this);
            if (lock != null && lock.isHeld()) {
                try { lock.release(); } catch (Throwable ignored) {}
            }
        }
        if (!ok) Logs.add("这次没成功");
    }

    /** 15 分钟后再来一次，最多补两次。 */
    private void scheduleRetry() {
        int n = Config.sp(this).getInt("retryCount", 0);
        if (n >= MAX_RETRY) {
            Logs.add("已经补过 " + n + " 次，今天不补了");
            return;
        }
        Config.sp(this).edit().putInt("retryCount", n + 1).apply();
        AlarmManager am = (AlarmManager) getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        Intent i = new Intent(this, AlarmReceiver.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getBroadcast(this, 2, i, flags);
        long at = System.currentTimeMillis() + RETRY_MIN * 60_000L;
        try {
            if (Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
            else am.setExact(AlarmManager.RTC_WAKEUP, at, pi);
            Logs.add("排了补跑：15 分钟后");
        } catch (Throwable t) {
            am.set(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    /** 昨天、近七天、上周、数据新鲜度，都翻成人话塞给模型。 */
    private String buildExtra(JSONObject data) {
        StringBuilder sb = new StringBuilder();
        try {
            JSONObject h = data.optJSONObject("health");
            long at = h == null ? 0 : h.optLong("at", 0);
            if (at > 0) {
                long ageMin = (System.currentTimeMillis() - at) / 60000L;
                if (ageMin > 180) {
                    String t = new SimpleDateFormat("HH:mm", Locale.US).format(new Date(at));
                    sb.append("注意：身体数据停在 ").append(t).append("，之后没有更新，别说成整天的数据；\n");
                    Logs.add("数据偏旧，停在 " + t);
                }
            }
        } catch (Throwable ignored) {}

        try {
            JSONObject h = data.optJSONObject("health");
            if (h != null && h.has("sleepStart") && h.has("sleepEnd")) {
                String a = new SimpleDateFormat("HH:mm", Locale.US).format(new Date(h.optLong("sleepStart") * 1000L));
                String b = new SimpleDateFormat("HH:mm", Locale.US).format(new Date(h.optLong("sleepEnd") * 1000L));
                sb.append("昨晚 ").append(a).append(" 入睡，").append(b).append(" 起床；\n");
            }
        } catch (Throwable ignored) {}

        JSONArray hist = loadHistory();
        JSONObject yest = findDay(hist, -1);
        if (yest != null) {
            sb.append("昨天：").append(yest.optInt("steps")).append(" 步，睡 ")
              .append(hm(yest.optInt("sleepMin"))).append("，屏幕 ")
              .append(hm(yest.optInt("screenMin"))).append("；\n");
        }
        JSONObject week = sumDays(hist, -7, -1);
        if (week != null && week.optInt("n") >= 3) {
            int n = week.optInt("n");
            sb.append("近 ").append(n).append(" 天：日均 ").append(week.optInt("steps") / n).append(" 步，日均睡 ")
              .append(hm(week.optInt("sleepMin") / n)).append("，日均屏幕 ")
              .append(hm(week.optInt("screenMin") / n)).append("；\n");
        }
        JSONObject prev = sumDays(hist, -14, -8);
        if (prev != null && prev.optInt("n") >= 3 && week != null && week.optInt("n") >= 3) {
            int pn = prev.optInt("n");
            sb.append("再往前那周：日均 ").append(prev.optInt("steps") / pn).append(" 步，日均睡 ")
              .append(hm(prev.optInt("sleepMin") / pn)).append("；\n");
        }
        return sb.toString();
    }

    private String hm(int min) {
        if (min <= 0) return "0 分";
        return min >= 60 ? (min / 60) + " 小时 " + (min % 60) + " 分" : min + " 分";
    }

    private String dayKey(int offset) {
        Calendar c = Calendar.getInstance();
        c.add(Calendar.DAY_OF_YEAR, offset);
        return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(c.getTime());
    }

    private JSONArray loadHistory() {
        try {
            return new JSONArray(Config.historyJson(this));
        } catch (Throwable t) {
            return new JSONArray();
        }
    }

    private JSONObject findDay(JSONArray hist, int offset) {
        String key = dayKey(offset);
        for (int i = 0; i < hist.length(); i++) {
            JSONObject o = hist.optJSONObject(i);
            if (o != null && key.equals(o.optString("day"))) return o;
        }
        return null;
    }

    private JSONObject sumDays(JSONArray hist, int from, int to) {
        try {
            JSONObject out = new JSONObject();
            int n = 0, steps = 0, sleep = 0, screen = 0;
            for (int i = 0; i < hist.length(); i++) {
                JSONObject o = hist.optJSONObject(i);
                if (o == null) continue;
                String day = o.optString("day");
                boolean inRange = false;
                for (int k = from; k <= to; k++) {
                    if (dayKey(k).equals(day)) { inRange = true; break; }
                }
                if (!inRange) continue;
                n++;
                steps += o.optInt("steps");
                sleep += o.optInt("sleepMin");
                screen += o.optInt("screenMin");
            }
            if (n == 0) return null;
            out.put("n", n);
            out.put("steps", steps);
            out.put("sleepMin", sleep);
            out.put("screenMin", screen);
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    private void saveHistory(JSONObject data) {
        try {
            JSONObject h = data.optJSONObject("health");
            JSONObject u = data.optJSONObject("usage");
            JSONObject rec = new JSONObject();
            rec.put("day", Health.dayKey());
            if (h != null) {
                if (h.has("steps") && h.optInt("steps") > 0) rec.put("steps", h.optInt("steps"));
                if (h.has("sleepMin") && h.optInt("sleepMin") > 0) rec.put("sleepMin", h.optInt("sleepMin"));
                if (h.has("hr") && h.optInt("hr") > 0) rec.put("hr", h.optInt("hr"));
                if (h.has("spo2") && h.optInt("spo2") > 0) rec.put("spo2", h.optInt("spo2"));
            }
            if (u != null) rec.put("screenMin", u.optInt("screenMin"));
            JSONArray hist = loadHistory();
            JSONArray out = new JSONArray();
            out.put(rec);
            for (int i = 0; i < hist.length() && out.length() < 30; i++) {
                JSONObject o = hist.optJSONObject(i);
                if (o == null) continue;
                if (Health.dayKey().equals(o.optString("day"))) continue;
                out.put(o);
            }
            Config.setHistoryJson(this, out.toString());
        } catch (Throwable t) {
            Logs.add("存历史失败：" + t);
        }
    }
}
