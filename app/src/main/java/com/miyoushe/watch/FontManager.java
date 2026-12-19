package com.miyoushe.watch;

import android.app.Activity;
import android.content.Context;
import android.graphics.Typeface;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.webkit.WebView;
import android.widget.TextView;

import java.io.File;
import java.util.Map;
import java.util.WeakHashMap;

/** 自定义 TTF/OTF 字体：导入到应用私有目录，并在所有 Activity 的文本控件上生效。 */
public final class FontManager {
    private static final Object HOOK = new Object();
    private static Typeface cached;
    private static String cachedPath = "";
    private static boolean applying;
    private static final Map<TextView, String> APPLIED = new WeakHashMap<>();

    private FontManager() {}

    public static String path() { return Prefs.get("font_path", ""); }

    public static String name() {
        String n = Prefs.get("font_name", "");
        return n.isEmpty() ? "系统默认" : n;
    }

    /** 当前生效字体；没有导入或文件丢失时返回 null。 */
    public static Typeface typeface() {
        String p = path();
        if (p.isEmpty()) return null;
        if (cached != null && p.equals(cachedPath)) return cached;
        try {
            File f = new File(p);
            if (!f.isFile()) return null;
            cached = Typeface.createFromFile(f);
            cachedPath = p;
            return cached;
        } catch (Throwable e) {
            return null;
        }
    }

    public static void clearCache() {
        cached = null;
        cachedPath = "";
        // 导入的新字体仍写回同一个 custom.ttf，路径不变；必须清空已应用记录，
        // 否则现有 TextView 会因 key 相同被跳过，看起来“导入成功但没生效”。
        APPLIED.clear();
    }

    /** 给单个 TextView 套用当前字体，保留原有粗体/斜体样式。 */
    public static void apply(TextView tv) {
        if (tv == null) return;
        Typeface tf = typeface();
        if (tf == null) return;
        Typeface old = tv.getTypeface();
        int style = old == null ? Typeface.NORMAL : old.getStyle();
        String key = path() + "#" + style;
        if (key.equals(APPLIED.get(tv))) return;
        APPLIED.put(tv, key);
        tv.setTypeface(tf, style);
    }

    /** 递归套用到整个视图树；跳过 WebView，避免破坏网页渲染。 */
    public static void apply(View root) {
        if (root == null || applying) return;
        applying = true;
        try { walk(root); } catch (Throwable ignored) {} finally { applying = false; }
    }

    private static void walk(View v) {
        if (v == null) return;
        if (v instanceof WebView) return;
        if (v instanceof TextView) apply((TextView) v);
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) walk(g.getChildAt(i));
        }
    }

    /** Activity 显示时套用，并监听后续异步添加的控件。 */
    public static void attach(Activity a) {
        if (a == null) return;
        View decor = a.getWindow() == null ? null : a.getWindow().getDecorView();
        if (decor == null) return;
        apply(decor);
        if (HOOK.equals(decor.getTag())) return;
        decor.setTag(HOOK);
        decor.getViewTreeObserver().addOnGlobalLayoutListener(new ViewTreeObserver.OnGlobalLayoutListener() {
            @Override public void onGlobalLayout() { apply(decor); }
        });
    }

    public static void attach(Context c) {
        if (c instanceof Activity) attach((Activity) c);
    }
}
