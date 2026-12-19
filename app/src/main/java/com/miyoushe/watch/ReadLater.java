package com.miyoushe.watch;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 稍后读：只存帖子摘要，不保存正文，最多 60 条。 */
public final class ReadLater {
    private static final String KEY = "read_later_v1";
    private static final int MAX = 60;

    public static final class Entry {
        public String id = "";
        public String title = "";
        public String author = "";
        public String cover = "";
        public String time = "";
        public long savedAt;
    }

    private ReadLater() {}

    public static boolean contains(String id) {
        if (id == null || id.isEmpty()) return false;
        for (Entry e : list()) if (id.equals(e.id)) return true;
        return false;
    }

    public static void add(Model.Post p) {
        if (p == null || p.id == null || p.id.isEmpty()) return;
        remove(p.id);
        Entry e = new Entry();
        e.id = p.id;
        e.title = p.title == null ? "" : p.title;
        e.author = p.author == null ? "" : p.author;
        e.cover = p.cover == null ? "" : p.cover;
        e.time = p.time == null ? "" : p.time;
        e.savedAt = System.currentTimeMillis();
        JSONArray out = new JSONArray();
        out.put(toJson(e));
        try {
            JSONArray old = new JSONArray(Prefs.get(KEY, "[]"));
            for (int i = 0; i < old.length() && out.length() < MAX; i++) {
                JSONObject o = old.optJSONObject(i);
                if (o == null || p.id.equals(o.optString("id", ""))) continue;
                out.put(o);
            }
        } catch (Exception ignored) {
        }
        Prefs.set(KEY, out.toString());
    }

    public static void remove(String id) {
        if (id == null || id.isEmpty()) return;
        JSONArray out = new JSONArray();
        try {
            JSONArray old = new JSONArray(Prefs.get(KEY, "[]"));
            for (int i = 0; i < old.length(); i++) {
                JSONObject o = old.optJSONObject(i);
                if (o == null || id.equals(o.optString("id", ""))) continue;
                out.put(o);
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
                if (o == null) continue;
                Entry e = fromJson(o);
                if (!e.id.isEmpty()) out.add(e);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public static void clear() {
        Prefs.set(KEY, "[]");
    }

    private static JSONObject toJson(Entry e) {
        JSONObject o = new JSONObject();
        try {
            o.put("id", e.id);
            o.put("title", e.title);
            o.put("author", e.author);
            o.put("cover", e.cover);
            o.put("time", e.time);
            o.put("savedAt", e.savedAt);
        } catch (Exception ignored) {
        }
        return o;
    }

    private static Entry fromJson(JSONObject o) {
        Entry e = new Entry();
        e.id = o.optString("id", "");
        e.title = o.optString("title", "");
        e.author = o.optString("author", "");
        e.cover = o.optString("cover", "");
        e.time = o.optString("time", "");
        e.savedAt = o.optLong("savedAt", 0);
        return e;
    }
}
