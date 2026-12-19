package com.miyoushe.watch;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.PowerManager;

/** 每日闹钟入口：后台跑签到方案，结果写入通知；需要极验时提示用户打开签到页。 */
public class CheckInAlarmReceiver extends BroadcastReceiver {
    private static final String CHANNEL = "checkin";
    private static final int NOTIFY_ID = 0x0C1A;

    @Override
    public void onReceive(Context c, Intent intent) {
        String action = intent == null ? null : intent.getAction();
        if (Intent.ACTION_BOOT_COMPLETED.equals(action)
                || Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            Prefs.init(c);
            CheckInScheduler.schedule(c);
            return;
        }
        if (!CheckInScheduler.ACTION_ALARM.equals(action)) return;

        final PendingResult pending = goAsync();
        final Context app = c.getApplicationContext();
        PowerManager pm = (PowerManager) app.getSystemService(Context.POWER_SERVICE);
        final PowerManager.WakeLock wake = pm == null ? null
                : pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "MiyousheWatch:checkin");
        new Thread(() -> {
            if (wake != null) wake.acquire(5 * 60 * 1000L);
            CheckInRunner.Result result = null;
            try {
                Prefs.init(app);
                result = CheckInRunner.run();
            } catch (Throwable e) {
                result = new CheckInRunner.Result();
                result.summary = "签到异常：" + (e.getMessage() == null ? e.toString() : e.getMessage());
                result.failed = 1;
            } finally {
                if (result != null) {
                    CheckInHistory.add(result.summary, result.success, result.failed,
                            result.needVerify ? 1 : 0);
                }
                notify(app, result);
                if (wake != null && wake.isHeld()) wake.release();
                pending.finish();
            }
        }, "checkin-alarm").start();
    }

    private static void notify(Context c, CheckInRunner.Result r) {
        try {
            NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(CHANNEL, "每日签到",
                        NotificationManager.IMPORTANCE_DEFAULT);
                ch.setShowBadge(true);
                nm.createNotificationChannel(ch);
            }
            String title;
            String text;
            if (r == null) {
                title = "签到失败";
                text = "后台签到没有返回结果";
            } else if (r.loginRequired) {
                title = "签到需要登录";
                text = "签到工具账号未登录，请打开签到方案";
            } else if (r.needVerify) {
                title = "签到需要极验";
                text = "打开签到方案，完成一次验证后重试";
            } else if (r.failed > 0) {
                title = "签到完成 · " + r.success + " 成功 / " + r.failed + " 失败";
                text = r.summary;
            } else {
                title = "每日签到完成";
                text = r.summary;
            }
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(c, CHANNEL) : new Notification.Builder(c);
            Intent open = new Intent(c, CheckInPlanActivity.class);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
            b.setSmallIcon(android.R.drawable.stat_notify_sync)
                    .setContentTitle(title)
                    .setContentText(text == null || text.isEmpty() ? "查看签到结果" : text)
                    .setStyle(new Notification.BigTextStyle().bigText(text == null ? "" : text))
                    .setAutoCancel(true)
                    .setContentIntent(PendingIntent.getActivity(c, 0, open, flags));
            nm.notify(NOTIFY_ID, b.build());
        } catch (Throwable ignored) {
        }
    }
}
