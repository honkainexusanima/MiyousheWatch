package com.miyoushe.watch;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.ViewConfiguration;
import android.widget.TextView;

import java.util.WeakHashMap;

/**
 * 长按复制助手。
 *
 * 文字默认不可选择：滑动、卡片长按、链接点击都按原样工作；只有在本条文字上「长按不动」，
 * 才弹出「复制全文 / 选择文字」，避免 setTextIsSelectable 把滑动手势和长按手势吃掉。
 */
public final class CopyText {

    private static final int TAG_KEY = android.view.View.generateViewId();
    private static final WeakHashMap<TextView, Runnable> PENDING = new WeakHashMap<>();

    private CopyText() {}

    /** 给一个文本控件挂上长按复制；重复挂载直接忽略。 */
    public static void attach(final TextView tv) {
        if (tv == null || tv.getTag(TAG_KEY) != null) return;
        tv.setTag(TAG_KEY, Boolean.TRUE);
        // 让控件自己消费按下事件，父容器开始滑动时会收到 ACTION_CANCEL，
        // 这样滑动不会误触发复制，滑动本身也不受影响。
        tv.setClickable(true);
        final int slop = ViewConfiguration.get(tv.getContext()).getScaledTouchSlop();
        final float[] down = new float[2];
        tv.setOnTouchListener((v, e) -> {
            switch (e.getActionMasked()) {
                case MotionEvent.ACTION_DOWN:
                    down[0] = e.getRawX();
                    down[1] = e.getRawY();
                    cancel(tv);
                    Runnable task = () -> {
                        PENDING.remove(tv);
                        String text = plain(tv);
                        if (text.isEmpty()) return;
                        tv.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
                        choose(tv.getContext(), text);
                    };
                    PENDING.put(tv, task);
                    tv.postDelayed(task, ViewConfiguration.getLongPressTimeout());
                    break;
                case MotionEvent.ACTION_MOVE:
                    if (Math.abs(e.getRawX() - down[0]) > slop || Math.abs(e.getRawY() - down[1]) > slop) {
                        cancel(tv);
                    }
                    break;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    cancel(tv);
                    break;
            }
            // 交回控件自身处理：链接、点击、父容器滑动都不受影响。
            return v.onTouchEvent(e);
        });
    }

    private static void cancel(TextView tv) {
        Runnable r = PENDING.remove(tv);
        if (r != null) tv.removeCallbacks(r);
    }

    private static String plain(TextView tv) {
        CharSequence cs = tv.getText();
        return cs == null ? "" : cs.toString().trim();
    }

    private static void choose(final Context ctx, final String text) {
        Lang.builder(ctx)
                .setTitle("复制文字")
                .setItems(new String[]{"复制全文", "选择文字"}, (d, which) -> {
                    if (which == 0) copy(ctx, text);
                    else TextSelectActivity.open(ctx, text);
                })
                .setNegativeButton("取消", null)
                .show();
    }

    public static void copy(Context ctx, String text) {
        ClipboardManager cm = (ClipboardManager) ctx.getSystemService(Context.CLIPBOARD_SERVICE);
        if (cm != null) cm.setPrimaryClip(ClipData.newPlainText("米游社文字", text));
        Ui.toast(ctx, "已复制");
    }
}
