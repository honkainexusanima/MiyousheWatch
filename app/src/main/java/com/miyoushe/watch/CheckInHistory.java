package com.miyoushe.watch;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 本机签到记录，最多保留最近 30 次；不上传服务器。 */
public final class CheckInHistory {
    private static final String KEY = "checkin_history_v1";
    private static final int MAX = 30;

    public static final class Entry {
        public long time;
        public String summary = "";
        public int success;
        public int failed;
        public int partial;
        public int verify;
    }

    private CheckInHistory() {}

    public static void add(String summary, int success, int failed, int verify) {
        add(summary, success, failed, 0, verify);
    }

    public static void add(String summary, int success, int failed, int partial, int verify) {
        Entry e = new Entry();
        e.time = System.currentTimeMillis();
        e.summary = shorten(summary);
        e.success = success;
        e.failed = failed;
        e.partial = partial;
        e.verify = verify;
        JSONArray out = new JSONArray();
        out.put(toJson(e));
        try {
            JSONArray old = new JSONArray(Prefs.get(KEY, "[]"));
            for (int i = 0; i < old.length() && out.length() < MAX; i++) {
                JSONObject o = old.optJSONObject(i);
                if (o != null) out.put(o);
            }
        } catch (Exception ignored) {
        }
        Prefs.set(KEY, out.toString());
    }

    public static List<Entry> list() {
        List<Entry> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(Prefs.get(KEY, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o != null) out.add(fromJson(o));
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public static void clear() {
        Prefs.set(KEY, "[]");
    }

    /** 导出全部记录为纯文本，供分享或存档。 */
    public static String exportText() {
        List<Entry> items = list();
        if (items.isEmpty()) return "";
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        StringBuilder sb = new StringBuilder();
        sb.append("米游社手表版 · 签到记录（最近 ").append(items.size()).append(" 次）\n\n");
        for (Entry e : items) {
            sb.append(fmt.format(new Date(e.time))).append("\n")
                    .append("成功 ").append(e.success).append(" · 失败 ").append(e.failed);
            if (e.partial > 0) sb.append(" · 部分 ").append(e.partial);
            if (e.verify > 0) sb.append(" · 极验 ").append(e.verify);
            sb.append('\n');
            if (e.summary.isEmpty()) sb.append("无详细内容");
            else sb.append(e.summary);
            sb.append("\n\n");
        }
        return sb.toString().trim();
    }

    private static String shorten(String s) {
        if (s == null) return "";
        String t = s.trim();
        if (t.length() > 1600) t = t.substring(0, 1600) + "…";
        return t;
    }

    private static JSONObject toJson(Entry e) {
        JSONObject o = new JSONObject();
        try {
            o.put("time", e.time);
            o.put("summary", e.summary);
            o.put("success", e.success);
            o.put("failed", e.failed);
            o.put("partial", e.partial);
            o.put("verify", e.verify);
        } catch (Exception ignored) {
        }
        return o;
    }

    private static Entry fromJson(JSONObject o) {
        Entry e = new Entry();
        e.time = o.optLong("time", 0);
        e.summary = o.optString("summary", "");
        e.success = o.optInt("success", 0);
        e.failed = o.optInt("failed", 0);
        e.partial = o.optInt("partial", 0);
        e.verify = o.optInt("verify", 0);
        return e;
    }
}
