package com.dsh.digest;

import android.app.Activity;
import android.content.Intent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import org.json.JSONArray;

import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.List;

/** 跑在小米运动健康进程里：把健康首页的文字按视图顺序读出来，广播给自己的 App。 */
public final class Dumper {
    private static final String TOKEN = "dsh-digest-17";
    private static WeakReference<Activity> current = new WeakReference<Activity>(null);
    private static String lastBody = "";
    private static volatile boolean scanning = false;
    private static long lastScanAt = 0;

    static Activity currentActivity() { return current.get(); }

    static void setActivity(Activity a) {
        if (a != null) current = new WeakReference<Activity>(a);
    }

    static void start() {
        Thread t = new Thread(new Runnable() {
            public void run() {
                while (true) {
                    try {
                        dump();
                        Thread.sleep(4000);
                    } catch (Throwable ignored) {
                        try { Thread.sleep(10000); } catch (Throwable ignored2) {}
                    }
                }
            }
        }, "dsh-digest-dump");
        t.setDaemon(true);
        t.start();
    }

    private static void dump() {
        final Activity a = current.get();
        if (a == null || a.isFinishing()) return;
        View root;
        try {
            root = a.getWindow().getDecorView();
        } catch (Throwable t) {
            return;
        }
        if (root == null) return;
        List<String> lines = new ArrayList<>();
        walk(root, lines, 0);
        if (lines.isEmpty()) return;
        boolean hasSteps = false;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).contains("步数")) { hasSteps = true; break; }
        }
        if (!hasSteps) return;
        maybeAutoScan(a, lines);
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.size(); i++) sb.append(lines.get(i)).append('\n');
        String body = sb.toString();
        if (body.equals(lastBody)) return;
        lastBody = body;
        try {
            JSONArray arr = new JSONArray();
            for (int i = 0; i < lines.size(); i++) arr.put(lines.get(i));
            Intent i = new Intent("com.dsh.digest.HEALTH");
            i.setPackage("com.dsh.digest");
            i.putExtra("t", TOKEN);
            i.putExtra("lines", arr.toString());
            i.addFlags(Intent.FLAG_INCLUDE_STOPPED_PACKAGES);
            a.sendBroadcast(i);
        } catch (Throwable ignored) {}
    }

    /** 首屏只有步数时，自己往下滚一屏看睡眠/心率，读完再滚回去。 */
    private static void maybeAutoScan(final Activity a, List<String> lines) {
        if (scanning || System.currentTimeMillis() - lastScanAt < 60_000L) return;
        boolean hasSleep = false;
        for (int i = 0; i < lines.size(); i++) if (lines.get(i).contains("睡眠")) { hasSleep = true; break; }
        if (hasSleep) return;
        scanning = true;
        lastScanAt = System.currentTimeMillis();
        try {
            a.runOnUiThread(new Runnable() {
                public void run() {
                    try {
                        View root = a.getWindow().getDecorView();
                        final View sc = findScrollable(root, 0);
                        if (sc == null) { scanning = false; return; }
                        final int step = Math.max(300, sc.getHeight() - 220);
                        sc.scrollBy(0, step);
                        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
                            public void run() {
                                try { sc.scrollBy(0, -step); } catch (Throwable ignored) {}
                                scanning = false;
                            }
                        }, 3000L);
                    } catch (Throwable t) {
                        scanning = false;
                    }
                }
            });
        } catch (Throwable t) {
            scanning = false;
        }
    }

    private static View findScrollable(View v, int depth) {
        if (v == null || depth > 20) return null;
        try {
            String cls = v.getClass().getName();
            if (cls.contains("RecyclerView") || cls.contains("ScrollView") || cls.contains("NestedScroll")) {
                if (v.canScrollVertically(1)) return v;
            }
            if (v instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) v;
                for (int i = 0; i < g.getChildCount(); i++) {
                    View r = findScrollable(g.getChildAt(i), depth + 1);
                    if (r != null) return r;
                }
            }
        } catch (Throwable ignored) {}
        return null;
    }

    private static void walk(View v, List<String> out, int depth) {
        if (v == null || depth > 24 || out.size() > 160) return;
        try {
            if (v.getVisibility() != View.VISIBLE) return;
            if (v instanceof TextView) {
                CharSequence cs = ((TextView) v).getText();
                if (cs != null && cs.length() > 0 && cs.length() < 200) out.add(cs.toString());
            }
            if (v instanceof ViewGroup) {
                ViewGroup g = (ViewGroup) v;
                int n = g.getChildCount();
                for (int i = 0; i < n; i++) walk(g.getChildAt(i), out, depth + 1);
            }
        } catch (Throwable ignored) {}
    }
}
