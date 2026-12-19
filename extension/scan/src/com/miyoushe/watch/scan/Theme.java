package com.miyoushe.watch.scan;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 扩展包自带的小型主题，避免依赖主应用资源。 */
final class Theme {
    static final int BG = 0xFF0B0E13;
    static final int CARD = 0xFF161C24;
    static final int CARD2 = 0xFF1E2631;
    static final int LINE = 0xFF2B3644;
    static final int TEXT = 0xFFEFF3F6;
    static final int SUB = 0xFF9AA7B5;
    static final int ACCENT = 0xFF63D8EA;
    static final int GREEN = 0xFF66D69A;
    static final int RED = 0xFFFF7A7A;

    private Theme() {}

    /**
     * 界面缩放：这套尺寸是按 240×320 手表屏定的，放到手机或大屏手表上会显得很小。
     * 按屏幕最短边相对 240×320 的比例放大，手表上仍是 1.0，不改原观感。
     */
    static float scale(Context c) {
        android.util.DisplayMetrics m = c.getResources().getDisplayMetrics();
        float w = m.widthPixels / m.density;
        float h = m.heightPixels / m.density;
        float sw = Math.min(w, h);
        float sh = Math.max(w, h);
        float s = Math.min(sw / 240f, sh / 320f);
        if (s < 1f) s = 1f;
        if (s > 2.4f) s = 2.4f;
        if (m.density <= 0) s = 1f;
        return s;
    }

    static int dp(Context c, int v) {
        return (int) (v * scale(c) * c.getResources().getDisplayMetrics().density + 0.5f);
    }

    static float sp(Context c, float v) {
        return v * scale(c);
    }

    static GradientDrawable round(int color, float radiusDp, Context c) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(radiusDp * c.getResources().getDisplayMetrics().density);
        return g;
    }

    static GradientDrawable stroke(int fill, int line, float radiusDp, Context c) {
        GradientDrawable g = round(fill, radiusDp, c);
        g.setStroke(dp(c, 1), line);
        return g;
    }

    static TextView text(Context c, String s, float size, int color) {
        TextView t = new TextView(c);
        t.setText(s);
        t.setTextColor(color);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp(c, size));
        return t;
    }

    static TextView bold(Context c, String s, float size, int color) {
        TextView t = text(c, s, size, color);
        t.setTypeface(android.graphics.Typeface.DEFAULT_BOLD);
        return t;
    }

    static LinearLayout col(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    static LinearLayout row(Context c) {
        LinearLayout l = new LinearLayout(c);
        l.setOrientation(LinearLayout.HORIZONTAL);
        l.setGravity(Gravity.CENTER_VERTICAL);
        return l;
    }

    static LinearLayout topBar(Activity a, String title, String action, View.OnClickListener click) {
        return topBar(a, title, action, click, null, null);
    }

    static LinearLayout topBar(Activity a, String title, String action, View.OnClickListener click,
                               String action2, View.OnClickListener click2) {
        LinearLayout bar = row(a);
        bar.setPadding(dp(a, 10), dp(a, 6), dp(a, 10), dp(a, 6));
        bar.setBackgroundColor(BG);
        TextView t = bold(a, title, 12, TEXT);
        bar.addView(t, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        if (action != null) bar.addView(topAction(a, action, click));
        if (action2 != null) {
            View gap = new View(a);
            bar.addView(gap, new LinearLayout.LayoutParams(dp(a, 4), 1));
            bar.addView(topAction(a, action2, click2));
        }
        return bar;
    }

    private static TextView topAction(Activity a, String action, View.OnClickListener click) {
        TextView b = text(a, action, 10, ACCENT);
        b.setGravity(Gravity.CENTER);
        b.setPadding(dp(a, 8), dp(a, 4), dp(a, 8), dp(a, 4));
        b.setBackground(stroke(CARD2, LINE, 9, a));
        b.setOnClickListener(click);
        return b;
    }
}
