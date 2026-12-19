package com.miyoushe.watch;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.PorterDuffColorFilter;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.text.SpannableString;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.text.Spanned;
import android.text.style.ImageSpan;
import android.widget.ImageView;
import android.widget.TextView;

/**
 * 图标统一取自米游社资源包（icons.zip），全部放在 res/drawable-nodpi 里，
 * 这里只做「按 dp 尺寸缩放 + 可选着色」两件事，保证 240×320 小屏下粗细一致。
 */
public final class Icons {
    private Icons() {
    }

    /**
     * res/drawable-nodpi 里的原始 PNG 是 26px 起步，直接贴到 TextView 上会被当成 26px 处理，
     * 于是出现图标压字、被按钮圆角裁切、撑高行距。这里包一层，把 intrinsic 尺寸改成目标 dp，
     * compound drawable 与 ImageSpan 量尺寸时就一致了。
     */
    static class Fitted extends Drawable {
        final Drawable src;
        final int size;
        final int w;
        final int h;

        Fitted(Drawable src, int size) {
            this.src = src;
            this.size = size;
            // 横条图标（如 ⋯ 的 26×8）不能硬拉成正方形，按长边等比缩放才不会变形。
            int sw = Math.max(1, src.getIntrinsicWidth());
            int sh = Math.max(1, src.getIntrinsicHeight());
            int max = Math.max(sw, sh);
            w = Math.max(1, Math.round(size * (float) sw / max));
            h = Math.max(1, Math.round(size * (float) sh / max));
            src.setBounds(0, 0, w, h);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            src.setBounds(b.left, b.top, b.left + w, b.top + h);
            src.draw(canvas);
        }

        @Override
        public int getIntrinsicWidth() {
            return w;
        }

        @Override
        public int getIntrinsicHeight() {
            return h;
        }

        @Override
        public void setAlpha(int alpha) {
            src.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter cf) {
            src.setColorFilter(cf);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    /**
     * ImageSpan 会先把画布平移到图标位置，再让 Drawable 自己按 bounds 画；
     * 内联这层必须永远画在原点，否则会被偏移两次、直接画到屏幕外。
     */
    static class Origin extends Fitted {
        Origin(Drawable src, int size) {
            super(src, size);
        }

        @Override
        public void draw(Canvas canvas) {
            Rect b = getBounds();
            src.setBounds(0, 0, b.width(), b.height());
            src.draw(canvas);
        }
    }

    /** 取图并压到 sizeDp 见方，供 compound drawable / ImageView 用；tint 传 0 保留原色。 */
    public static Drawable drawable(Context c, int res, int sizeDp, int tint) {
        return new Fitted(tinted(c, res, tint), Ui.dp(c, sizeDp));
    }

    private static Drawable tinted(Context c, int res, int tint) {
        Drawable src = c.getResources().getDrawable(res).mutate();
        if (tint != 0) src.setColorFilter(new PorterDuffColorFilter(tint, PorterDuff.Mode.SRC_IN));
        return src;
    }

    public static ImageView view(Context c, int res, int sizeDp, int tint) {
        ImageView v = new ImageView(c);
        v.setImageDrawable(drawable(c, res, sizeDp, tint));
        v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        return v;
    }

    /**
     * 图标跟着文字一起排：TextView 的 compound drawable 永远贴着控件左右边缘，
     * 放在居中/等宽按钮里会被圆角裁掉、也和文字脱开，所以居中按钮统一用 ImageSpan 内联。
     */
    public static CharSequence inline(TextView tv, CharSequence text, int res, int sizeDp, int tint) {
        Context c = tv.getContext();
        int iconPx = Ui.dp(c, sizeDp);
        // ImageSpan 不改变占位宽度，先按空格宽度补够图标宽度，否则图标会压在文字上。
        float space = tv.getPaint().measureText(" ");
        int slots = Math.max(1, (int) Math.ceil((iconPx + Ui.dp(c, 2)) / Math.max(space, 1f)));
        StringBuilder pad = new StringBuilder(slots);
        for (int i = 0; i < slots; i++) pad.append(' ');
        SpannableString ss = new SpannableString(pad.toString() + text);
        ss.setSpan(new ImageSpan(new Origin(tinted(c, res, tint), iconPx), ImageSpan.ALIGN_CENTER),
                0, slots, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return ss;
    }

    /**
     * 居中按钮：ImageView + TextView 横排。ImageSpan 在部分 ROM 上量不准、compound drawable
     * 又永远贴控件边缘，只有这种实打实的组合布局在 240×320 上位置最稳。
     */
    public static class IconText extends LinearLayout {
        private final ImageView icon;
        private final TextView label;

        public IconText(Context c, String text, int textSp, int color) {
            super(c);
            setOrientation(HORIZONTAL);
            setGravity(Gravity.CENTER);
            icon = new ImageView(c);
            icon.setVisibility(GONE);
            icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
            addView(icon, new LinearLayout.LayoutParams(0, 0));
            label = new TextView(c);
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, textSp);
            label.setTextColor(color);
            label.setText(text);
            label.setIncludeFontPadding(false);
            addView(label, new LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT));
        }

        public void setIcon(int res, int sizeDp, int tint) {
            Context c = getContext();
            int px = Ui.dp(c, sizeDp);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(px, px);
            lp.rightMargin = Ui.dp(c, 4);
            lp.gravity = Gravity.CENTER_VERTICAL;
            icon.setLayoutParams(lp);
            icon.setImageDrawable(Icons.drawable(c, res, sizeDp, tint));
            icon.setVisibility(View.VISIBLE);
        }

        public void setText(CharSequence text) {
            label.setText(text);
        }

        public void setTextSize(int sp) {
            label.setTextSize(TypedValue.COMPLEX_UNIT_SP, sp);
        }

        public void setTextColor(int color) {
            label.setTextColor(color);
        }

        public TextView label() {
            return label;
        }
    }

    /** 按钮左侧带图标，文字不动（仅用于左对齐、自适应宽度的小按钮）。 */
    public static void left(TextView tv, int res, int sizeDp, int tint) {
        Context c = tv.getContext();
        tv.setCompoundDrawables(drawable(c, res, sizeDp, tint), null, null, null);
        tv.setCompoundDrawablePadding(Ui.dp(c, 2));
    }
}
