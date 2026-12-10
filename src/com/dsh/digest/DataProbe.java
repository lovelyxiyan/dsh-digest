package com.dsh.digest;

import android.content.Context;
import android.content.Intent;

import org.json.JSONObject;

import java.lang.reflect.Method;
import java.util.Calendar;

/** 直接问小米运动健康的仓库要数：步数、睡眠、心率、血氧，不看界面。 */
public final class DataProbe {
    private static final String TOKEN = "dsh-digest-17";
    private static volatile boolean started = false;
    private static volatile Context appContext = null;

    static void setContext(Context c) {
        if (c != null) appContext = c.getApplicationContext();
    }

    static void start(final ClassLoader cl) {
        if (started) return;
        started = true;
        new Thread(new Runnable() {
            public void run() {
                while (true) {
                    try { pull(cl); } catch (Throwable ignored) {}
                    try { Thread.sleep(10 * 60 * 1000L); } catch (Throwable ignored) {}
                }
            }
        }, "dsh-data").start();
    }

    private static long midnightSec() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis() / 1000L;
    }

    static void pull(ClassLoader cl) {
        Context a = appContext;
        if (a == null) a = Dumper.currentActivity();
        if (a == null) return;
        long day = midnightSec();
        try {
            Object mgr = manager(cl);
            if (mgr == null) return;
            Object step = report(cl, mgr, "IStepRepository", day);
            Object sleep = report(cl, mgr, "ISleepRepository", day);
            Object hr = report(cl, mgr, "IHeartRateRepository", day);
            Object spo2 = report(cl, mgr, "ISpo2Repository", day);
            if (step == null && sleep == null) return;

            JSONObject out = new JSONObject();
            out.put("day", day);
            int steps = num(step, "getSteps");
            if (steps > 0) out.put("steps", steps);
            int cal = num(step, "getCalories");
            if (cal > 0) out.put("calorie", cal);
            int sleepMin = num(sleep, "getTotalDuration");
            if (sleepMin > 0) out.put("sleepMin", sleepMin);
            int hrAvg = num(sleep, "getAvgHr");
            if (hrAvg > 0) out.put("hr", hrAvg);
            int spo2Avg = num(sleep, "getAvgSpo2");
            if (spo2Avg > 0) out.put("spo2", spo2Avg);
            int score = num(sleep, "getScore");
            if (score > 0) out.put("sleepScore", score);
            long[] se = sleepSpan(sleep);
            if (se != null) {
                out.put("sleepStart", se[0]);
                out.put("sleepEnd", se[1]);
            }

            Intent i = new Intent("com.dsh.digest.HEALTH");
            i.setPackage("com.dsh.digest");
            i.putExtra("t", TOKEN);
            i.putExtra("reports", out.toString());
            i.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
            a.sendBroadcast(i);
            Trace.line("PULL " + out);
        } catch (Throwable t) {
            Trace.line("PULL fail " + t);
        }
    }

    private static Object manager(ClassLoader cl) throws Throwable {
        Class<?> outer = Class.forName("com.xiaomi.fitness.repo.RepositoryManager", true, cl);
        Object companion = outer.getField("Companion").get(null);
        return companion.getClass().getMethod("getInstance").invoke(companion);
    }

    private static Object report(ClassLoader cl, Object mgr, String iface, long daySec) {
        try {
            Class<?> i = Class.forName("com.xiaomi.fit.fitness.export.api.repository." + iface, false, cl);
            Object repo = mgr.getClass().getMethod("getRepository", Class.class).invoke(mgr, i);
            if (repo == null) return null;
            Method getReport = repo.getClass().getMethod("getReport", String.class, long.class);
            return getReport.invoke(repo, null, daySec);
        } catch (Throwable t) {
            return null;
        }
    }

    /** 从睡眠报告里掏入睡和起床时刻（秒）；掏不到就返回 null。 */
    private static long[] sleepSpan(Object sleep) {
        if (sleep == null) return null;
        try {
            Method listM = sleep.getClass().getMethod("getSegmentList");
            Object list = listM.invoke(sleep);
            if (!(list instanceof java.util.List)) return null;
            java.util.List<?> segs = (java.util.List<?>) list;
            if (segs.isEmpty()) return null;
            Object seg = segs.get(0);
            Long s1 = asLong(seg, "getStartTime");
            Long s2 = asLong(seg, "getEndTime");
            if (s1 == null) s1 = asLong(seg, "getStart");
            if (s2 == null) s2 = asLong(seg, "getEnd");
            if (s1 == null || s2 == null) return null;
            long a = s1 > 10_000_000_000L ? s1 / 1000 : s1;
            long b = s2 > 10_000_000_000L ? s2 / 1000 : s2;
            return new long[]{a, b};
        } catch (Throwable t) {
            return null;
        }
    }

    private static Long asLong(Object o, String getter) {
        try {
            Method m = o.getClass().getMethod(getter);
            Object v = m.invoke(o);
            if (v instanceof Number) return ((Number) v).longValue();
        } catch (Throwable ignored) {}
        return null;
    }

    private static int num(Object o, String getter) {
        if (o == null) return 0;
        try {
            Method m = o.getClass().getMethod(getter);
            Object v = m.invoke(o);
            if (v instanceof Number) return ((Number) v).intValue();
            return Integer.parseInt(String.valueOf(v));
        } catch (Throwable t) {
            return 0;
        }
    }
}
