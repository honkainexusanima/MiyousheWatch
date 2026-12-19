package com.miyoushe.watch;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

/** 米游社官方表情包缓存：把评论里的 _(表情名) 映射成图片地址。 */
public final class EmoteStore {
    private static volatile Map<String, String> map;
    private static volatile boolean loading;

    private EmoteStore() {
    }

    public static String get(String name) {
        Map<String, String> m = map;
        return m == null ? null : m.get(name);
    }

    public static boolean loaded() {
        return map != null;
    }

    /** 只拉一次；拉到后回调，页面可重绘评论。 */
    public static void ensure(final Runnable ready) {
        if (map != null) {
            if (ready != null) ready.run();
            return;
        }
        if (loading) return;
        loading = true;
        Ui.bg(() -> {
            Map<String, String> result = load();
            Ui.ui(() -> {
                map = result;
                loading = false;
                if (ready != null) ready.run();
            });
        });
    }

    private static Map<String, String> load() {
        Map<String, String> out = new HashMap<>();
        try {
            Map<String, String> q = new HashMap<>();
            q.put("gid", "2");
            Http.Resp r = Http.parse(Http.get(Http.bbs(), "/misc/api/emoticon_set", q).toString());
            if (r.data == null) return out;
            JSONArray packs = r.data.optJSONArray("list");
            if (packs == null) return out;
            for (int i = 0; i < packs.length(); i++) {
                JSONObject pack = packs.optJSONObject(i);
                if (pack == null) continue;
                JSONArray items = pack.optJSONArray("list");
                if (items == null) continue;
                for (int k = 0; k < items.length(); k++) {
                    JSONObject e = items.optJSONObject(k);
                    if (e == null) continue;
                    String name = e.optString("name", "");
                    String icon = e.optString("icon", "");
                    if (!name.isEmpty() && !icon.isEmpty()) out.put(name, icon);
                }
            }
        } catch (Exception ignored) {
        }
        return out;
    }
}
