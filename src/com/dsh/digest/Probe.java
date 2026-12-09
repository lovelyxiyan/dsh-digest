package com.dsh.digest;

import android.app.Activity;

import java.io.File;
import java.io.FileOutputStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Calendar;

/** 在小爱健康进程里直接问它自己的数据仓库要数，不走界面。 */
public final class Probe {
    private static final File OUT = new File("/data/data/com.mi.health/files/dsh-probe.txt");
    private static volatile boolean done = false;

    static void run(final ClassLoader cl, final Activity a) {
        if (done) return;
        done = true;
        new Thread(new Runnable() {
            public void run() {
                StringBuilder sb = new StringBuilder();
                long day = midnight();
                sb.append("day=").append(day).append('\n');
                try {
                    StringBuilder log = new StringBuilder();
                    Object repoMgr = repositoryManager(cl, log);
                    sb.append(log);
                    sb.append("manager=").append(repoMgr == null ? "null" : repoMgr.getClass().getName()).append('\n');
                    sb.append("steps=").append(query(cl, repoMgr, "IStepRepository", day, "getSteps")).append('\n');
                    sb.append("sleep=").append(query(cl, repoMgr, "ISleepRepository", day, null)).append('\n');
                    sb.append("spo2=").append(query(cl, repoMgr, "ISpo2Repository", day, null)).append('\n');
                    sb.append("hr=").append(query(cl, repoMgr, "IHeartRateRepository", day, null)).append('\n');
                } catch (Throwable t) {
                    sb.append("ERR ").append(t).append('\n');
                }
                write(sb.toString());
                if (a != null) {
                    try {
                        android.content.Intent i = new android.content.Intent("com.dsh.digest.HEALTH");
                        i.setPackage("com.dsh.digest");
                        i.putExtra("t", "dsh-digest-17");
                        i.putExtra("lines", "[\"probe\"]");
                        a.sendBroadcast(i);
                    } catch (Throwable ignored) {}
                }
            }
        }, "dsh-probe").start();
    }

    private static long midnight() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTimeInMillis();
    }

    private static Object repositoryManager(ClassLoader cl, StringBuilder log) throws Throwable {
        Class<?> outer = Class.forName("com.xiaomi.fitness.repo.RepositoryManager", true, cl);
        try {
            Object companion = outer.getField("Companion").get(null);
            Object mgr = companion.getClass().getMethod("getInstance").invoke(companion);
            log.append("via companion\n");
            return mgr;
        } catch (Throwable t) {
            log.append("companion fail: ").append(t).append('\n');
        }
        try {
            Field f = outer.getDeclaredField("instance$delegate");
            f.setAccessible(true);
            Object lazy = f.get(null);
            Object mgr = lazy.getClass().getMethod("getValue").invoke(lazy);
            log.append("via lazy\n");
            return mgr;
        } catch (Throwable t) {
            log.append("lazy fail: ").append(t).append('\n');
        }
        Object mgr = outer.getConstructor().newInstance();
        log.append("via ctor\n");
        return mgr;
    }

    private static String query(ClassLoader cl, Object mgr, String iface, long day, String pick) {
        try {
            Class<?> i = Class.forName("com.xiaomi.fit.fitness.export.api.repository." + iface, false, cl);
            Method getRepository = mgr.getClass().getMethod("getRepository", Class.class);
            Object repo = getRepository.invoke(mgr, i);
            if (repo == null) return "repo=null";
            Method getReport = repo.getClass().getMethod("getReport", String.class, long.class);
            Object report = null;
            for (String sid : new String[]{"", null, "2745929391", "d2137359201"}) {
                try {
                    report = getReport.invoke(repo, sid, day);
                    if (report != null) break;
                } catch (Throwable ignored) {}
            }
            if (report == null) return "report=null";
            if (pick != null) {
                Method m = report.getClass().getMethod(pick);
                return String.valueOf(m.invoke(report)) + "  (" + report.getClass().getSimpleName() + ")";
            }
            return report.toString();
        } catch (Throwable t) {
            return "ERR " + t;
        }
    }

    private static void write(String s) {
        try {
            FileOutputStream fos = new FileOutputStream(OUT, false);
            fos.write(s.getBytes("UTF-8"));
            fos.close();
        } catch (Throwable ignored) {}
    }
}
