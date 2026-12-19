package com.miyoushe.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.DialogInterface;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;

/** 多语言：简体中文内置，其他界面语言以 JSON 语言包按需下载。 */
public final class Lang {
    private static String code = "zh";
    private static String name = "简体中文";
    private static Map<String, String> exact = Collections.emptyMap();
    private static final List<Rule> rules = new ArrayList<>();
    private static final Comparator<Rule> RULE_ORDER = (a, b) -> b.prefix.length() - a.prefix.length();

    private static final class Rule {
        final String prefix;
        final String value;
        Rule(String prefix, String value) { this.prefix = prefix; this.value = value; }
    }

    public static synchronized void init(Context c) {
        code = Prefs.get("lang_code", "zh");
        name = Prefs.get("lang_name", "简体中文");
        if (!"zh".equals(code) && !new File(new File(c.getFilesDir(), "lang"), code + ".json").isFile()) {
            code = "zh";
            name = "简体中文";
            Prefs.set("lang_code", code);
            Prefs.set("lang_name", name);
        }
        load(c);
    }

    public static synchronized void use(Context c, String newCode, String newName) {
        code = newCode == null || newCode.isEmpty() ? "zh" : newCode;
        name = newName == null || newName.isEmpty() ? "简体中文" : newName;
        Prefs.set("lang_code", code);
        Prefs.set("lang_name", name);
        load(c);
    }

    private static synchronized void load(Context c) {
        exact = Collections.emptyMap();
        rules.clear();
        if ("zh".equals(code)) return;
        File file = new File(new File(c.getFilesDir(), "lang"), code + ".json");
        if (!file.isFile()) return;
        try {
            JSONObject root = new JSONObject(read(file));
            JSONObject strings = root.optJSONObject("strings");
            if (strings == null) return;
            Map<String, String> map = new HashMap<>();
            Iterator<String> it = strings.keys();
            while (it.hasNext()) {
                String key = it.next();
                String value = strings.optString(key, "");
                if (key.isEmpty() || value.isEmpty()) continue;
                if (key.endsWith("*")) {
                    String prefix = key.substring(0, key.length() - 1);
                    if (!prefix.isEmpty()) rules.add(new Rule(prefix, value));
                } else {
                    map.put(key, value);
                }
            }
            exact = map;
            Collections.sort(rules, RULE_ORDER);
        } catch (Throwable ignored) {
            exact = Collections.emptyMap();
            rules.clear();
        }
    }

    public static boolean installed(Context c) {
        return "zh".equals(code) || new File(new File(c.getFilesDir(), "lang"), code + ".json").isFile();
    }

    /** 切换语言后回到主界面并重建所有页签。 */
    public static void restartApp(Activity a) {
        Intent i = new Intent(a, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        i.putExtra("restart_language", true);
        a.startActivity(i);
        a.finish();
    }

    public static String code() { return code; }
    public static String name() { return name; }

    /** 先查完整文案，再按“前缀*”规则替换动态状态文本。 */
    public static String tr(String s) {
        if (s == null || s.isEmpty() || "zh".equals(code) || exact.isEmpty()) return s;
        String hit = exact.get(s);
        if (hit != null) return hit;
        for (Rule rule : rules) {
            if (s.startsWith(rule.prefix)) {
                String tail = s.substring(rule.prefix.length());
                String tailHit = exact.get(tail);
                return rule.value + (tailHit == null ? tail : tailHit);
            }
        }
        return s;
    }

    public static CharSequence tr(CharSequence s) {
        if (s == null) return null;
        if (!(s instanceof String)) return s;
        return tr(s.toString());
    }

    /** 统一让 AlertDialog 的标题、正文、按钮和列表也走语言包。 */
    public static AlertDialog.Builder builder(Context c) {
        return new TransBuilder(c);
    }

    private static final class TransBuilder extends AlertDialog.Builder {
        TransBuilder(Context c) { super(c); }

        @Override public AlertDialog.Builder setTitle(CharSequence title) {
            return super.setTitle(Lang.tr(title));
        }
        @Override public AlertDialog.Builder setMessage(CharSequence message) {
            return super.setMessage(Lang.tr(message));
        }
        @Override public AlertDialog.Builder setPositiveButton(CharSequence text, DialogInterface.OnClickListener l) {
            return super.setPositiveButton(Lang.tr(text), l);
        }
        @Override public AlertDialog.Builder setNegativeButton(CharSequence text, DialogInterface.OnClickListener l) {
            return super.setNegativeButton(Lang.tr(text), l);
        }
        @Override public AlertDialog.Builder setNeutralButton(CharSequence text, DialogInterface.OnClickListener l) {
            return super.setNeutralButton(Lang.tr(text), l);
        }
        @Override public AlertDialog.Builder setItems(CharSequence[] items, DialogInterface.OnClickListener l) {
            CharSequence[] out = new CharSequence[items == null ? 0 : items.length];
            for (int i = 0; i < out.length; i++) out[i] = Lang.tr(items[i]);
            return super.setItems(out, l);
        }
        @Override public AlertDialog.Builder setSingleChoiceItems(CharSequence[] items, int checked,
                                                                  DialogInterface.OnClickListener l) {
            CharSequence[] out = new CharSequence[items == null ? 0 : items.length];
            for (int i = 0; i < out.length; i++) out[i] = Lang.tr(items[i]);
            return super.setSingleChoiceItems(out, checked, l);
        }
        @Override public AlertDialog.Builder setMultiChoiceItems(CharSequence[] items, boolean[] checked,
                                                                 DialogInterface.OnMultiChoiceClickListener l) {
            CharSequence[] out = new CharSequence[items == null ? 0 : items.length];
            for (int i = 0; i < out.length; i++) out[i] = Lang.tr(items[i]);
            return super.setMultiChoiceItems(out, checked, l);
        }
    }

    private static String read(File f) throws Exception {
        FileInputStream in = null;
        ByteArrayOutputStream out = null;
        try {
            in = new FileInputStream(f);
            out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return out.toString("UTF-8");
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
            try { if (out != null) out.close(); } catch (Throwable ignored) {}
        }
    }

    private Lang() {}
}
