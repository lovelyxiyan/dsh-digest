package com.dsh.digest;

import java.io.File;
import java.io.FileOutputStream;

/** 把小米运动健康自己调用数据仓库时的参数和结果记下来。 */
public final class Trace {
    private static final File OUT = new File("/data/data/com.mi.health/files/dsh-probe.txt");

    public static void line(String s) {
        try {
            FileOutputStream fos = new FileOutputStream(OUT, true);
            fos.write((s + "\n").getBytes("UTF-8"));
            fos.close();
        } catch (Throwable ignored) {}
    }

    public static String trim(Object o) {
        if (o == null) return "null";
        String s = String.valueOf(o);
        return s.length() > 400 ? s.substring(0, 400) + "…" : s;
    }
}
