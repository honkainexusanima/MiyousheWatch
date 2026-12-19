package com.miyoushe.watch;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** 首页屏蔽词，只匹配标题和正文，一行一个。 */
public final class BlockWords {
    private static final String KEY = "block_words_v1";
    private static final int MAX = 50;

    private BlockWords() {}

    public static String raw() {
        return Prefs.get(KEY, "");
    }

    public static List<String> list() {
        List<String> out = new ArrayList<>();
        String raw = raw();
        if (raw.isEmpty()) return out;
        for (String line : raw.split("[\n,，;；]")) {
            String w = line.trim();
            if (w.isEmpty()) continue;
            boolean exists = false;
            for (String old : out) {
                if (old.equalsIgnoreCase(w)) { exists = true; break; }
            }
            if (!exists && out.size() < MAX) out.add(w);
        }
        return out;
    }

    public static int count() {
        return list().size();
    }

    public static void save(String text) {
        List<String> words = new ArrayList<>();
        if (text != null) {
            for (String line : text.split("[\n,，;；]")) {
                String w = line.trim();
                if (w.length() > 30) w = w.substring(0, 30);
                if (w.isEmpty()) continue;
                boolean exists = false;
                for (String old : words) {
                    if (old.equalsIgnoreCase(w)) { exists = true; break; }
                }
                if (!exists && words.size() < MAX) words.add(w);
            }
        }
        StringBuilder sb = new StringBuilder();
        for (String w : words) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(w);
        }
        Prefs.set(KEY, sb.toString());
    }

    public static void clear() {
        Prefs.set(KEY, "");
    }

    public static boolean matches(Model.Post p) {
        if (p == null) return false;
        List<String> words = list();
        if (words.isEmpty()) return false;
        String hay = ((p.title == null ? "" : p.title) + " " + (p.content == null ? "" : p.content))
                .toLowerCase(Locale.ROOT);
        for (String w : words) {
            if (hay.contains(w.toLowerCase(Locale.ROOT))) return true;
        }
        return false;
    }
}
