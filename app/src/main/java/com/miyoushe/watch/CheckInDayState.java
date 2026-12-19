package com.miyoushe.watch;

import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

/**
 * 签到方案的当日执行记录。
 * 每完成一项就写入，退出重进仍能显示；跨天后自动清空，重新从“待执行”开始。
 */
public final class CheckInDayState {
    private static final String K_DATE = "checkin_day_state_date";
    private static final String K_DATA = "checkin_day_state_data";

    private CheckInDayState() {}

    public static String today() {
        return new SimpleDateFormat("yyyyMMdd", Locale.US).format(new Date());
    }

    /** 跨天时清空旧记录，只在当天有效。 */
    public static void ensureToday() {
        if (!today().equals(Prefs.get(K_DATE, ""))) {
            Prefs.set(K_DATA, "");
            Prefs.set(K_DATE, today());
        }
    }

    private static JSONObject load() {
        ensureToday();
        JSONObject o = null;
        try {
            o = new JSONObject(Prefs.get(K_DATA, ""));
        } catch (Exception ignored) {
        }
        return o == null ? new JSONObject() : o;
    }

    /** 该项今天的执行结果，没有记录返回空串。 */
    public static String status(String id) {
        return load().optString(id, "");
    }

    public static void put(String id, String status) {
        if (id == null || id.isEmpty() || status == null || status.isEmpty()) return;
        JSONObject o = load();
        try {
            o.put(id, status);
        } catch (Exception ignored) {
        }
        Prefs.set(K_DATE, today());
        Prefs.set(K_DATA, o.toString());
    }

    public static void clear() {
        Prefs.set(K_DATE, today());
        Prefs.set(K_DATA, "");
    }
}
