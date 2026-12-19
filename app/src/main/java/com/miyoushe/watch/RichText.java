package com.miyoushe.watch;

import android.graphics.Color;
import android.text.Editable;
import android.text.Spannable;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 把 EditText 里的 Span 转成米游社 structured_content（Quill Delta）与 HTML。 */
public final class RichText {

    /** 发帖用：官方网页端的 structured_content 是 [{"insert":...}] 数组，不是 {"ops":...}。 */
    public static String toDeltaArray(Spannable text) {
        return toDeltaOps(text).toString();
    }

    /** 评论接口与发帖一致，同样要求 [{"insert":...}] 数组；{"ops":...} 会返回“内容错误”。 */
    public static String toDelta(Spannable text) {
        return toDeltaOps(text).toString();
    }

    private static JSONArray toDeltaOps(Spannable text) {
        JSONArray ops = new JSONArray();
        int len = text.length();
        int i = 0;
        while (i < len) {
            Map<String, Object> attr = attrsAt(text, i);
            if (i == len - 1 && text.charAt(i) == '\n') break;
            int j = i + 1;
            while (j < len && same(attr, attrsAt(text, j))) j++;
            String chunk = text.subSequence(i, j).toString();
            JSONObject op = new JSONObject();
            try {
                op.put("insert", chunk);
                if (!attr.isEmpty()) {
                    JSONObject a = new JSONObject();
                    for (Map.Entry<String, Object> e : attr.entrySet()) a.put(e.getKey(), e.getValue());
                    op.put("attributes", a);
                }
            } catch (Exception ignored) {
            }
            ops.put(op);
            i = j;
        }
        // Quill 对纯文本通常输出为单个 {"insert":"正文\n"}；把无格式的尾部换行并进上一段，避免服务端判成非规范 Delta。
        try {
            if (ops.length() > 0) {
                JSONObject prev = ops.optJSONObject(ops.length() - 1);
                if (prev != null && !prev.has("attributes")) {
                    prev.put("insert", prev.optString("insert", "") + "\n");
                    return ops;
                }
            }
            JSONObject tail = new JSONObject();
            tail.put("insert", "\n");
            ops.put(tail);
        } catch (Exception ignored) {
        }
        return ops;
    }

    public static String toHtml(Spannable text) {
        StringBuilder sb = new StringBuilder();
        int len = text.length();
        int i = 0;
        while (i < len) {
            Map<String, Object> attr = attrsAt(text, i);
            if (i == len - 1 && text.charAt(i) == '\n') break;
            int j = i + 1;
            while (j < len && same(attr, attrsAt(text, j))) j++;
            String chunk = text.subSequence(i, j).toString();
            chunk = escape(chunk).replace("\n", "<br/>");
            if (attr.containsKey("bold")) chunk = "<strong>" + chunk + "</strong>";
            if (attr.containsKey("italic")) chunk = "<em>" + chunk + "</em>";
            if (attr.containsKey("color")) chunk = "<span style=\"color:" + attr.get("color") + "\">" + chunk + "</span>";
            if (attr.containsKey("size")) {
                String px = "large".equals(attr.get("size")) ? "18px" : "13px";
                chunk = "<span style=\"font-size:" + px + "\">" + chunk + "</span>";
            }
            sb.append(chunk);
            i = j;
        }
        return "<p>" + sb + "</p>";
    }

    private static Map<String, Object> attrsAt(Spannable text, int pos) {
        Map<String, Object> map = new LinkedHashMap<>();
        Object[] spans = text.getSpans(pos, pos + 1, Object.class);
        for (Object span : spans) {
            if (span instanceof StyleSpan) {
                StyleSpan s = (StyleSpan) span;
                if (s.getStyle() == android.graphics.Typeface.BOLD) map.put("bold", true);
                if (s.getStyle() == android.graphics.Typeface.ITALIC) map.put("italic", true);
            } else if (span instanceof ForegroundColorSpan) {
                int c = ((ForegroundColorSpan) span).getForegroundColor();
                map.put("color", String.format("#%06X", 0xFFFFFF & c));
            } else if (span instanceof RelativeSizeSpan) {
                float scale = ((RelativeSizeSpan) span).getSizeChange();
                if (scale > 1.1f) map.put("size", "large");
                else if (scale < 0.9f) map.put("size", "small");
            }
        }
        return map;
    }

    private static boolean same(Map<String, Object> a, Map<String, Object> b) {
        if (a.size() != b.size()) return false;
        for (String k : a.keySet()) {
            if (!b.containsKey(k) || !a.get(k).equals(b.get(k))) return false;
        }
        return true;
    }

    public static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    public static int color(String hex) {
        try {
            return Color.parseColor(hex);
        } catch (Exception e) {
            return Ui.TEXT;
        }
    }

    public static List<String> palette() {
        List<String> list = new ArrayList<>();
        list.add("#FFFFFF");
        list.add("#F3C56B");
        list.add("#4EA1FF");
        list.add("#58D68D");
        list.add("#FF8FA3");
        return list;
    }
}
