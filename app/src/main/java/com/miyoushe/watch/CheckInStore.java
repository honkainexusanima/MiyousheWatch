package com.miyoushe.watch;

import java.util.HashSet;
import java.util.Set;

/** 签到方案与定时签到共用配置；定时任务只读这里的勾选结果。 */
public final class CheckInStore {
    public static final String PLAN_KEY = "checkin_plan_v1";
    public static final String K_ALARM_ENABLED = "checkin_alarm_enabled";
    public static final String K_ALARM_HOUR = "checkin_alarm_hour";
    public static final String K_ALARM_MINUTE = "checkin_alarm_minute";
    public static final String K_SCREEN_ON = "checkin_screen_on";
    public static final String K_AUTO_WAIT = "checkin_auto_wait_ratelimit";
    public static final String K_AUTO_RETRY = "checkin_auto_retry_failed";
    public static final String CLOUD_GENSHIN = "cgenshin";
    public static final String CLOUD_ZZZ = "czzz";

    private CheckInStore() {}

    /** 签到页是否保持屏幕常亮，避免执行中途熄屏锁屏。 */
    public static boolean screenOn() {
        return Prefs.getBool(K_SCREEN_ON, false);
    }

    public static void setScreenOn(boolean on) {
        Prefs.setBool(K_SCREEN_ON, on);
    }

    /** 遇到限流/操作频繁时，是否自动等待 20 分钟再继续。 */
    public static boolean autoWaitRatelimit() {
        return Prefs.getBool(K_AUTO_WAIT, false);
    }

    public static void setAutoWaitRatelimit(boolean on) {
        Prefs.setBool(K_AUTO_WAIT, on);
    }

    /** 失败任务是否自动重试（最多 2 轮，间隔 30 秒）。 */
    public static boolean autoRetryFailed() {
        return Prefs.getBool(K_AUTO_RETRY, false);
    }

    public static void setAutoRetryFailed(boolean on) {
        Prefs.setBool(K_AUTO_RETRY, on);
    }

    public static Set<String> selectedIds() {
        Set<String> ids = new HashSet<>();
        String saved = Prefs.get(PLAN_KEY, "");
        if (saved == null) return ids;
        for (String x : saved.split(",")) {
            String t = x.trim();
            if (!t.isEmpty()) ids.add(t);
        }
        return ids;
    }

    public static int hour() {
        return clamp(Prefs.getInt(K_ALARM_HOUR, 8), 0, 23);
    }

    public static int minute() {
        return clamp(Prefs.getInt(K_ALARM_MINUTE, 0), 0, 59);
    }

    public static String timeText() {
        return two(hour()) + ":" + two(minute());
    }

    public static String two(int v) {
        return v < 10 ? "0" + v : String.valueOf(v);
    }

    public static int clamp(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }
}
