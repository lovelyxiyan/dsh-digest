package com.dsh.digest;

import android.app.Activity;

import de.robv.android.xposed.IXposedHookLoadPackage;
import de.robv.android.xposed.XC_MethodHook;
import de.robv.android.xposed.XposedBridge;
import de.robv.android.xposed.XposedHelpers;
import de.robv.android.xposed.callbacks.XC_LoadPackage;

public class HookInit implements IXposedHookLoadPackage {
    public void handleLoadPackage(XC_LoadPackage.LoadPackageParam lp) throws Throwable {
        if (lp == null || !"com.mi.health".equals(lp.packageName)) return;
        XposedBridge.log("dsh-digest: hooked " + lp.packageName);
        XposedHelpers.findAndHookMethod(Activity.class, "onResume", new XC_MethodHook() {
            protected void afterHookedMethod(MethodHookParam param) {
                try { Dumper.setActivity((Activity) param.thisObject); } catch (Throwable ignored) {}
            }
        });
        try {
            XposedHelpers.findAndHookMethod("android.app.Application", lp.classLoader, "onCreate", new XC_MethodHook() {
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        final android.content.Context c = (android.content.Context) param.thisObject;
                        DataProbe.setContext(c);
                        new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
                            public void run() { try { DataProbe.pull(lp.classLoader); } catch (Throwable ignored) {} }
                        }, 8000L);
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable t) { Trace.line("hook application fail " + t); }
        Dumper.start();
        DataProbe.start(lp.classLoader);

        // 记录它自己调仓库时的参数和返回值
        hookRepo(lp.classLoader, "com.xiaomi.fitness.repo.step.StepRepository");
        hookRepo(lp.classLoader, "com.xiaomi.fitness.repo.sleep.SleepRepository");
        hookRepo(lp.classLoader, "com.xiaomi.fitness.repo.heartrate.HeartRateRepository");
        hookRepo(lp.classLoader, "com.xiaomi.fitness.repo.spo2.Spo2Repository");
        try {
            XposedHelpers.findAndHookMethod("com.xiaomi.fitness.repo.home.HomeDataRepository", lp.classLoader,
                    "getRelativeHomeData", long.class, new XC_MethodHook() {
                        protected void afterHookedMethod(MethodHookParam param) {
                            try { Trace.line("home.getRelativeHomeData(" + param.args[0] + ") -> " + Trace.trim(param.getResult())); } catch (Throwable ignored) {}
                        }
                    });
        } catch (Throwable t) { Trace.line("hook home fail " + t); }

        XposedHelpers.findAndHookMethod(Activity.class, "onResume", new XC_MethodHook() {
            protected void afterHookedMethod(MethodHookParam param) {
                try { Probe.run(lp.classLoader, (Activity) param.thisObject); } catch (Throwable ignored) {}
                try {
                    final ClassLoader c = lp.classLoader;
                    new android.os.Handler(android.os.Looper.getMainLooper()).postDelayed(new Runnable() {
                        public void run() { try { DataProbe.pull(c); } catch (Throwable ignored) {} }
                    }, 5000L);
                } catch (Throwable ignored) {}
            }
        });
    }

    private static void hookRepo(ClassLoader cl, String cls) {
        try {
            XposedHelpers.findAndHookMethod(cls, cl, "getReport", String.class, long.class, new XC_MethodHook() {
                protected void afterHookedMethod(MethodHookParam param) {
                    try {
                        Trace.line(cls + ".getReport(" + param.args[0] + ", " + param.args[1] + ") -> " + Trace.trim(param.getResult()));
                    } catch (Throwable ignored) {}
                }
            });
        } catch (Throwable t) {
            Trace.line("hook " + cls + " fail " + t);
        }
    }

}
