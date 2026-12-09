package com.dsh.digest;

import android.content.Context;

import java.io.File;
import java.io.FileOutputStream;
import java.io.RandomAccessFile;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 一把小日志：内存里留最近 400 行，同时写进应用私有文件，导出时全给出去。 */
public final class Logs {
    private static final List<String> MEMORY = new ArrayList<>();
    private static final int MAX = 400;

    public static synchronized void add(String line) {
        String t = new SimpleDateFormat("MM-dd HH:mm:ss", Locale.US).format(new Date());
        String row = t + "  " + line;
        MEMORY.add(row);
        while (MEMORY.size() > MAX) MEMORY.remove(0);
    }

    private static final long MAX_LOG = 64 * 1024L;
    private static final long KEEP_LOG = 32 * 1024L;

    /** 日志文件大小，给界面显示用。 */
    public static long size(Context ctx) {
        try {
            return new File(ctx.getFilesDir(), "digest.log").length();
        } catch (Throwable t) {
            return 0;
        }
    }

    /** 超过 64 KB 就把前面丢掉，只留最后 32 KB，不会无限长。 */
    private static void rotate(File f) {
        try {
            if (f.length() <= MAX_LOG) return;
            RandomAccessFile raf = new RandomAccessFile(f, "rw");
            long keep = Math.min(KEEP_LOG, raf.length());
            byte[] buf = new byte[(int) keep];
            raf.seek(raf.length() - keep);
            raf.readFully(buf);
            raf.setLength(0);
            raf.write(buf);
            raf.close();
        } catch (Throwable ignored) {}
    }

    public static synchronized void dumpTo(Context ctx) {
        try {
            File f = new File(ctx.getFilesDir(), "digest.log");
            rotate(f);
            FileOutputStream fos = new FileOutputStream(f, true);
            fos.write(("\n=== " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(new Date()) + " ===\n"
                    + text() + "\n").getBytes("UTF-8"));
            fos.close();
        } catch (Throwable ignored) {}
    }

    public static synchronized String text() {
        StringBuilder sb = new StringBuilder();
        for (String s : MEMORY) sb.append(s).append('\n');
        return sb.toString();
    }

    public static synchronized void clear() {
        MEMORY.clear();
    }
}
