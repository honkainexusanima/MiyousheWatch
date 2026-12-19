package com.miyoushe.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 统一表盘 UI：深/浅主题、小屏缩放、通用跳转。 */
public final class Ui {
    public static int BG = 0xFF0A0E13;
    public static int CARD = 0xFF151C24;
    public static int CARD2 = 0xFF1C2530;
    public static int TEXT = 0xFFE8EEF6;
    public static int SUB = 0xFF8D9AAA;
    public static int ACCENT = 0xFF4EA1FF;
    public static int GOLD = 0xFFF3C56B;
    public static int LINE = 0xFF26313D;
    public static int RED = 0xFFFF6B6B;
    public static int GREEN = 0xFF58D68D;
    private static boolean light;
    private static float scale = 1f;
    private static float textScale = 1f;
    private static boolean metricsReady;
    public static final float SCALE_MIN = 0.60f;
    public static final float SCALE_MAX = 2.00f;

    public static final Handler MAIN = new Handler(Looper.getMainLooper());
    private static final ExecutorService POOL = Executors.newFixedThreadPool(2);

    public static int dp(Context c, float v) {
        if (!metricsReady) applyMetrics(c);
        return Math.max(1, (int) (TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v,
                c.getResources().getDisplayMetrics()) * scale));
    }

    public static int sp(Context c, float v) {
        if (!metricsReady) applyMetrics(c);
        return Math.max(1, (int) (TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, v,
                c.getResources().getDisplayMetrics()) * scale));
    }

    public static boolean isLight() {
        if (!metricsReady) return Prefs.getBool("light_theme", false);
        return light;
    }

    public static void applyTheme(Context c) {
        light = Prefs.getBool("light_theme", false);
        if (light) {
            BG = 0xFFF2F5F8;
            CARD = 0xFFFFFFFF;
            CARD2 = 0xFFE8EEF4;
            TEXT = 0xFF16202A;
            SUB = 0xFF637083;
            ACCENT = 0xFF0A6CD6;
            GOLD = 0xFFA86B12;
            LINE = 0xFFD3DDE7;
            RED = 0xFFD64545;
            GREEN = 0xFF1F8F52;
        } else {
            BG = 0xFF0A0E13;
            CARD = 0xFF151C24;
            CARD2 = 0xFF1C2530;
            TEXT = 0xFFE8EEF6;
            SUB = 0xFF8D9AAA;
            ACCENT = 0xFF4EA1FF;
            GOLD = 0xFFF3C56B;
            LINE = 0xFF26313D;
            RED = 0xFFFF6B6B;
            GREEN = 0xFF58D68D;
        }
    }

    public static void applyMetrics(Context c) {
        applyTheme(c);
        float auto = autoScale(c);
        float ui = auto;
        String uiRaw = Prefs.get("ui_scale_v2", "");
        if (!uiRaw.isEmpty()) {
            try {
                float v = Float.parseFloat(uiRaw);
                if (v > 0) ui = v;
            } catch (Exception ignored) {
                ui = auto;
            }
        } else {
            // 兼容旧版的“自动/紧凑/标准/大字体”四个选项。
            int pref = Prefs.getInt("ui_scale", -1);
            if (pref == 0) ui = 0.82f;
            else if (pref == 1) ui = 1f;
            else if (pref == 2) ui = 1.08f;
        }
        float font = 1f;
        String fontRaw = Prefs.get("font_scale_v2", "");
        if (!fontRaw.isEmpty()) {
            try {
                font = Float.parseFloat(fontRaw);
            } catch (Exception ignored) {
                font = 1f;
            }
        }
        scale = clampScale(ui);
        textScale = clampScale(font);
        metricsReady = true;
    }

    /** 自动适配只作为默认值；用户手动调过的值不再被小屏强制压回去。 */
    private static float autoScale(Context c) {
        float wdp = c.getResources().getDisplayMetrics().widthPixels
                / c.getResources().getDisplayMetrics().density;
        float hdp = c.getResources().getDisplayMetrics().heightPixels
                / c.getResources().getDisplayMetrics().density;
        float s = wdp < 300 ? 0.80f : (wdp < 340 ? 0.86f : (wdp < 380 ? 0.93f : 1f));
        if (wdp <= 250 || hdp <= 330) s = Math.min(s, 0.76f);
        return s;
    }

    public static float getAutoScale(Context c) {
        return autoScale(c);
    }

    public static float clampScale(float v) {
        if (Float.isNaN(v) || v <= 0) return 1f;
        return Math.max(SCALE_MIN, Math.min(SCALE_MAX, v));
    }

    public static float getUiScale(Context c) {
        if (!metricsReady) applyMetrics(c);
        return scale;
    }

    public static float getFontScale(Context c) {
        if (!metricsReady) applyMetrics(c);
        return textScale;
    }

    public static void setDisplayScale(Context c, float ui, float font) {
        Prefs.set("ui_scale_v2", String.valueOf(clampScale(ui)));
        Prefs.set("font_scale_v2", String.valueOf(clampScale(font)));
        // 清掉旧版档位，避免下次启动又被旧值覆盖。
        Prefs.setInt("ui_scale", -1);
        metricsReady = false;
        applyMetrics(c);
    }

    public static String displaySummary() {
        int ui = Math.round(scale * 100);
        int font = Math.round(textScale * 100);
        return "界面 " + ui + "% · 字体 " + font + "%";
    }

    public static String scaleLabel() {
        return "当前：" + displaySummary();
    }

    public static void openUser(Context c, String uid, String name) {
        if (uid == null || uid.isEmpty()) return;
        Intent i = new Intent(c, UserActivity.class);
        i.putExtra("uid", uid);
        i.putExtra("name", name == null ? "" : name);
        if (!(c instanceof android.app.Activity)) i.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        c.startActivity(i);
    }

    public static GradientDrawable round(int color, float radiusDp, Context c) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(c, radiusDp));
        return d;
    }

    public static GradientDrawable stroke(int fill, int strokeColor, float radiusDp, Context c) {
        GradientDrawable d = round(fill, radiusDp, c);
        d.setStroke(dp(c, 1), strokeColor);
        return d;
    }

    public static TextView text(Context c, String s, float size, int color) {
        TextView t = new LangTextView(c);
        t.setText(s);
        t.setTextSize(size * textScale);
        t.setTextColor(color);
        t.setLineSpacing(0, 1.15f);
        FontManager.apply(t);
        return t;
    }

    /** 直接 setTextSize 的输入框/编辑框也跟随字体缩放。 */
    public static void textSize(TextView t, float size) {
        if (t == null) return;
        t.setTextSize(size * textScale);
    }

    public static TextView bold(Context c, String s, float size, int color) {
        TextView t = text(c, s, size, color);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        FontManager.apply(t);
        return t;
    }

    public static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    public static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    public static LinearLayout.LayoutParams lp(int w, int h) {
        return new LinearLayout.LayoutParams(w, h);
    }

    public static LinearLayout.LayoutParams lp(int w, int h, float weight) {
        return new LinearLayout.LayoutParams(w, h, weight);
    }

    public static Button button(Context c, String label) {
        Button b = new LangButton(c);
        b.setText(label);
        b.setTextSize(12 * textScale);
        b.setTextColor(TEXT);
        b.setAllCaps(false);
        b.setPadding(dp(c, 10), dp(c, 6), dp(c, 10), dp(c, 6));
        b.setMinHeight(0);
        b.setMinWidth(0);
        b.setBackground(stroke(CARD2, LINE, 10, c));
        FontManager.apply(b);
        return b;
    }

    public static TextView chip(Context c, String label) {
        TextView t = text(c, label, 12, SUB);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(c, 10), dp(c, 5), dp(c, 10), dp(c, 5));
        t.setBackground(stroke(CARD, LINE, 9, c));
        return t;
    }

    public static void selectChip(TextView t, boolean selected, Context c) {
        if (selected) {
            t.setTextColor(Color.WHITE);
            t.setBackground(round(ACCENT, 9, c));
        } else {
            t.setTextColor(SUB);
            t.setBackground(stroke(CARD, LINE, 9, c));
        }
    }

    public static View divider(Context c) {
        View v = new View(c);
        v.setBackgroundColor(LINE);
        v.setLayoutParams(lp(LinearLayout.LayoutParams.MATCH_PARENT, dp(c, 1)));
        return v;
    }

    public static void toast(Context c, String s) {
        if (c == null) return;
        Toast.makeText(c.getApplicationContext(), Lang.tr(s), Toast.LENGTH_SHORT).show();
    }

    public static void bg(Runnable r) {
        POOL.execute(() -> {
            try {
                r.run();
            } catch (Throwable ignored) {
            }
        });
    }

    public static void ui(Runnable r) {
        MAIN.post(r);
    }

    public static int screenWidth(Context c) {
        return c.getResources().getDisplayMetrics().widthPixels;
    }

    public static String ellipsis(String s, int n) {
        if (s == null) return "";
        s = s.replace('\n', ' ');
        return s.length() > n ? s.substring(0, n) + "…" : s;
    }

    public static void finish(Activity a, String msg) {
        if (msg != null && !msg.isEmpty()) toast(a, msg);
        a.finish();
    }
}
