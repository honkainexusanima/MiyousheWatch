package com.miyoushe.watch;

import android.content.Context;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 崩溃记录：把最近一次的未捕获异常写进应用私有目录，便于反馈时连同环境信息一起提供。
 * 只保留一条（最后一次），不联网、不上传，最多 12KB。
 */
public final class CrashLog {

    private static final String FILE = "last-crash.txt";
    private static final int MAX = 12 * 1024;

    private CrashLog() {}

    public static void install(final Context ctx) {
        final Thread.UncaughtExceptionHandler prev = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((t, e) -> {
            try {
                save(ctx, t, e);
            } catch (Throwable ignored) {
            }
            if (prev != null) prev.uncaughtException(t, e);
        });
    }

    private static void save(Context ctx, Thread t, Throwable e) throws Exception {
        ByteArrayOutputStream bo = new ByteArrayOutputStream();
        PrintWriter pw = new PrintWriter(bo);
        pw.println("时间 " + new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.CHINA).format(new Date()));
        pw.println("版本 " + versionName(ctx) + "（" + versionCode(ctx) + "）");
        pw.println("系统 Android " + android.os.Build.VERSION.RELEASE + " / API " + android.os.Build.VERSION.SDK_INT);
        pw.println("设备 " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL);
        pw.println("线程 " + (t == null ? "?" : t.getName()));
        e.printStackTrace(pw);
        pw.flush();
        byte[] data = bo.toByteArray();
        if (data.length > MAX) {
            byte[] cut = new byte[MAX];
            System.arraycopy(data, 0, cut, 0, MAX);
            data = cut;
        }
        try (FileOutputStream out = new FileOutputStream(new File(ctx.getFilesDir(), FILE))) {
            out.write(data);
        }
    }

    /** 是否有崩溃记录。 */
    public static boolean has(Context ctx) {
        try {
            File f = new File(ctx.getFilesDir(), FILE);
            return f.exists() && f.length() > 0;
        } catch (Throwable e) {
            return false;
        }
    }

    /** 读取崩溃记录，没有时返回空串。 */
    public static String read(Context ctx) {
        try {
            File f = new File(ctx.getFilesDir(), FILE);
            if (!f.exists()) return "";
            byte[] buf = new byte[(int) Math.min(f.length(), MAX)];
            try (FileInputStream in = new FileInputStream(f)) {
                int off = 0;
                while (off < buf.length) {
                    int n = in.read(buf, off, buf.length - off);
                    if (n <= 0) break;
                    off += n;
                }
                return new String(buf, 0, off, "UTF-8");
            }
        } catch (Throwable e) {
            return "";
        }
    }

    /** 一行摘要：时间 + 异常类型与信息。 */
    public static String summary(Context ctx) {
        String all = read(ctx);
        if (all.isEmpty()) return "";
        String time = "";
        String head = "";
        for (String line : all.split("\n")) {
            if (line.startsWith("时间 ")) time = line.substring(3).trim();
            else if (head.isEmpty() && !line.startsWith("版本 ") && !line.startsWith("系统 ")
                    && !line.startsWith("设备 ") && !line.startsWith("线程 ") && !line.trim().isEmpty()) {
                head = line.trim();
            }
            if (!time.isEmpty() && !head.isEmpty()) break;
        }
        String s = (time.isEmpty() ? "" : time + " ") + head;
        return s.length() > 90 ? s.substring(0, 90) + "…" : s;
    }

    private static String versionName(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionName;
        } catch (Throwable e) {
            return "?";
        }
    }

    private static int versionCode(Context c) {
        try {
            return c.getPackageManager().getPackageInfo(c.getPackageName(), 0).versionCode;
        } catch (Throwable e) {
            return 0;
        }
    }
}
