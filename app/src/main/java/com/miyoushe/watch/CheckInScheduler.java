package com.miyoushe.watch;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

import java.util.Calendar;

/** 每日签到闹钟：不精确重复，省电；重启/升级后自动恢复。 */
public final class CheckInScheduler {
    public static final String ACTION_ALARM = "com.miyoushe.watch.CHECKIN_ALARM";
    private static final int REQ = 7202;

    private CheckInScheduler() {}

    public static boolean enabled() {
        return Prefs.getBool(CheckInStore.K_ALARM_ENABLED, false);
    }

    public static void setEnabled(boolean on) {
        Prefs.setBool(CheckInStore.K_ALARM_ENABLED, on);
    }

    public static void schedule(Context c) {
        if (c == null) return;
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = pending(c);
        am.cancel(pi);
        if (!enabled()) return;
        Calendar next = Calendar.getInstance();
        next.set(Calendar.HOUR_OF_DAY, CheckInStore.hour());
        next.set(Calendar.MINUTE, CheckInStore.minute());
        next.set(Calendar.SECOND, 0);
        next.set(Calendar.MILLISECOND, 0);
        if (next.getTimeInMillis() <= System.currentTimeMillis()) {
            next.add(Calendar.DAY_OF_YEAR, 1);
        }
        if (Build.VERSION.SDK_INT >= 19) {
            am.setInexactRepeating(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(),
                    AlarmManager.INTERVAL_DAY, pi);
        } else {
            am.setRepeating(AlarmManager.RTC_WAKEUP, next.getTimeInMillis(),
                    AlarmManager.INTERVAL_DAY, pi);
        }
    }

    /** 应用启动、升级后兜底；不会重复注册。 */
    public static void ensure(Context c) {
        if (enabled()) schedule(c);
    }

    public static void cancel(Context c) {
        AlarmManager am = (AlarmManager) c.getSystemService(Context.ALARM_SERVICE);
        if (am != null) am.cancel(pending(c));
    }

    private static PendingIntent pending(Context c) {
        Intent i = new Intent(c, CheckInAlarmReceiver.class).setAction(ACTION_ALARM);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getBroadcast(c, REQ, i, flags);
    }
}
