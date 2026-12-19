package com.miyoushe.watch;

import android.Manifest;
import android.app.Activity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.SystemClock;

import java.util.Map;
import java.util.WeakHashMap;

/** 下载进度通知：下载图片 / 视频时在通知栏显示实时进度。 */
public final class DownloadNotifier {
    private static final String CHANNEL = "downloads";
    private static final int NOTIFY_ID = 0x0D0D;
    private static final int REQ_PERMISSION = 7101;
    private static final Map<Activity, Runnable> PENDING = new WeakHashMap<>();
    private static long lastUpdate;

    private DownloadNotifier() {}

    /** Android 13+ 先申请通知权限；用户拒绝也继续下载，只是不显示通知。 */
    public static void withPermission(Activity a, Runnable task) {
        if (a == null || task == null) return;
        if (Build.VERSION.SDK_INT < 33
                || a.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
            task.run();
            return;
        }
        PENDING.put(a, task);
        a.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_PERMISSION);
    }

    /** Activity 销毁时清掉未返回的权限回调，避免静态表继续持有页面。 */
    public static void clear(Activity a) {
        if (a != null) PENDING.remove(a);
    }

    /** 在 Activity 的 onRequestPermissionsResult 里调用；返回 true 表示已处理。 */
    public static boolean onPermissionResult(Activity a, int requestCode, int[] grantResults) {
        if (requestCode != REQ_PERMISSION) return false;
        Runnable r = PENDING.remove(a);
        if (grantResults.length == 0 || grantResults[0] != PackageManager.PERMISSION_GRANTED) {
            Ui.toast(a, "未开启通知权限，下载继续，但通知栏不显示进度");
        }
        if (r != null) r.run();
        return true;
    }

    public static void begin(Context c, String name) {
        lastUpdate = 0;
        post(c, name, 0, 0, true);
    }

    public static void progress(Context c, String name, long bytes, long total) {
        long now = SystemClock.elapsedRealtime();
        if (now - lastUpdate < 250 && (total <= 0 || bytes < total)) return;
        lastUpdate = now;
        post(c, name, bytes, total, false);
    }

    public static void done(Context c, String name) {
        NotificationManager nm = manager(c);
        if (nm == null) return;
        try {
            Notification n = builder(c, name, 0, 0, false)
                    .setContentTitle("下载完成")
                    .setContentText(shortName(name))
                    .setOngoing(false)
                    .setAutoCancel(true)
                    .build();
            nm.notify(NOTIFY_ID, n);
        } catch (Throwable ignored) {
        }
    }

    public static void failed(Context c, String name, String reason) {
        NotificationManager nm = manager(c);
        if (nm == null) return;
        try {
            Notification n = builder(c, name, 0, 0, false)
                    .setContentTitle("下载失败")
                    .setContentText(reason == null || reason.isEmpty() ? shortName(name) : reason)
                    .setOngoing(false)
                    .setAutoCancel(true)
                    .build();
            nm.notify(NOTIFY_ID, n);
        } catch (Throwable ignored) {
        }
    }

    private static void post(Context c, String name, long bytes, long total, boolean indeterminate) {
        NotificationManager nm = manager(c);
        if (nm == null) return;
        try {
            int percent = total > 0 ? (int) Math.min(100, bytes * 100 / total) : 0;
            String text = shortName(name);
            if (total > 0) text = text + "  " + percent + "%";
            Notification n = builder(c, name, bytes, total,
                    indeterminate || total <= 0).setContentTitle("正在下载")
                    .setContentText(text)
                    .setOngoing(true)
                    .setOnlyAlertOnce(true)
                    .build();
            nm.notify(NOTIFY_ID, n);
        } catch (Throwable ignored) {
        }
    }

    private static Notification.Builder builder(Context c, String name, long bytes, long total, boolean indeterminate) {
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, CHANNEL) : new Notification.Builder(c);
        b.setSmallIcon(android.R.drawable.stat_sys_download)
                .setContentTitle("正在下载")
                .setContentText(shortName(name))
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setProgress(100, total > 0 ? (int) Math.min(100, bytes * 100 / total) : 0, indeterminate);
        Intent i = new Intent(c, MainActivity.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        b.setContentIntent(PendingIntent.getActivity(c, 0, i, flags));
        return b;
    }

    private static NotificationManager manager(Context c) {
        if (c == null) return null;
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return null;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(CHANNEL, "下载进度",
                    NotificationManager.IMPORTANCE_LOW);
            ch.setShowBadge(false);
            nm.createNotificationChannel(ch);
        }
        return nm;
    }

    private static String shortName(String name) {
        if (name == null) return "文件";
        return name.length() > 30 ? name.substring(0, 30) + "…" : name;
    }
}
