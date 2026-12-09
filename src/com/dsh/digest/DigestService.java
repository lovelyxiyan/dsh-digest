package com.dsh.digest;

import android.app.Service;
import android.content.Intent;
import android.os.IBinder;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.os.PowerManager;

import org.json.JSONObject;

/** 跑一次完整的：采数据 -> 调模型 -> 发通知。 */
public class DigestService extends Service {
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

    /** 刚被闹钟叫醒时网络可能还没起来，等一会儿再发请求。 */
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
        try {
            Config s = Config.load(this);
            JSONObject data = Collector.collect(this);
            Logs.add("数据：" + data);
            waitForNetwork(30_000L);
            String text = null;
            for (int attempt = 1; attempt <= 3 && text == null; attempt++) {
                try {
                    text = ApiClient.generate(s, data);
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
                data.put("modelError", "网络没接上，重试三次都没成");
            }
            Notifier.show(this, text);
            if (Config.load(this).autoPop) Overlay.show(this, text);
            Config.sp(this).edit()
                    .putString("lastText", text)
                    .putLong("lastAt", System.currentTimeMillis())
                    .putString("lastData", data.toString())
                    .apply();
            Logs.add("完成");
        } catch (Throwable t) {
            Logs.add("整次失败：" + t);
            Notifier.show(this, "这次没跑成：" + t.getMessage() + "\n点开可以看日志。");
        } finally {
            Logs.dumpTo(this);
            if (lock != null && lock.isHeld()) {
                try { lock.release(); } catch (Throwable ignored) {}
            }
        }
    }
}
