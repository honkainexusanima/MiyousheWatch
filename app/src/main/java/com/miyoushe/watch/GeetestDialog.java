package com.miyoushe.watch;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 极验 GT3 验证窗口（原生实现，不依赖 WebView）。
 *
 * <p>签到接口只给 gt/challenge。旧实现把极验官方 WebView 页面塞进 240×320 手表，
 * 在系统 WebView 66 上只能看到「请完成验证」；这里改为直接走极验 GT3 协议：
 * 后台取图 → 原生显示九宫格 → 用户点选 → 协议提交 → 返回 validate。
 * 这样验证面板的尺寸完全由我们控制，不再受 WebView 渲染能力影响。
 */
public final class GeetestDialog {
    public interface Callback {
        /** validate JSON（geetest_challenge / geetest_validate / geetest_seccode）；取消或失败为 null。 */
        void onFinished(String validateJson);
    }

    public static Dialog show(Activity a, String gt, String challenge, boolean newCaptcha, Callback callback) {
        if (a == null || a.isFinishing() || (Build.VERSION.SDK_INT >= 17 && a.isDestroyed())) return null;
        if (gt == null || gt.isEmpty() || challenge == null || challenge.isEmpty()) return null;
        return new GeetestDialog(a, gt, challenge, callback).present();
    }

    private final Activity activity;
    private final String gt;
    private final String challenge;
    private final Callback callback;
    private final AtomicBoolean done = new AtomicBoolean(false);
    private Dialog dialog;
    private TextView status;
    private TextView submit;
    private ImageView imageView;
    private SelectionView selection;
    private GeetestV3Client client;
    private String picType = "nine";
    private int attempts;

    private GeetestDialog(Activity activity, String gt, String challenge, Callback callback) {
        this.activity = activity;
        this.gt = gt;
        this.challenge = challenge;
        this.callback = callback;
    }

    private Dialog present() {
        dialog = new Dialog(activity);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        dialog.setCanceledOnTouchOutside(false);
        dialog.setCancelable(true);

        FrameLayout root = new FrameLayout(activity);
        root.setBackgroundColor(0xCC000000);

        LinearLayout card = Ui.col(activity);
        card.setPadding(Ui.dp(activity, 8), Ui.dp(activity, 6), Ui.dp(activity, 8), Ui.dp(activity, 6));
        card.setBackground(Ui.round(Ui.CARD, 14, activity));
        // 窗口铺满可用区域：验证图能开多大开多大，小屏上不再只剩一条缝
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        cardLp.setMargins(Ui.dp(activity, 4), Ui.dp(activity, 4), Ui.dp(activity, 4), Ui.dp(activity, 4));
        cardLp.gravity = Gravity.CENTER;
        root.addView(card, cardLp);

        LinearLayout titleRow = Ui.row(activity);
        TextView title = Ui.bold(activity, "极验验证", 12, Ui.TEXT);
        titleRow.addView(title, new LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1));
        TextView close = Ui.text(activity, "关闭", 10, Ui.SUB);
        close.setGravity(Gravity.CENTER);
        close.setPadding(Ui.dp(activity, 8), 0, Ui.dp(activity, 4), 0);
        close.setOnClickListener(v -> finish(null));
        titleRow.addView(close, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, Ui.dp(activity, 24)));
        card.addView(titleRow);

        // 图按可用宽度铺满（内容过高时下面的滚动容器兜底），手机上封顶 300dp
        int screenW = activity.getResources().getDisplayMetrics().widthPixels;
        int imgW = Math.min(screenW - Ui.dp(activity, 24), Ui.dp(activity, 300));
        if (imgW < Ui.dp(activity, 150)) imgW = Math.min(Ui.dp(activity, 150), screenW - Ui.dp(activity, 24));
        int imgH = Math.round(imgW * 384f / 344f);
        int frameH = imgW + Math.round(imgW * 40f / 344f);

        ScrollView scroll = new ScrollView(activity);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout body = Ui.col(activity);
        body.setGravity(Gravity.CENTER_HORIZONTAL);
        scroll.addView(body);

        status = Ui.text(activity, "正在获取验证图片…", 10, Ui.SUB);
        status.setPadding(0, Ui.dp(activity, 2), 0, Ui.dp(activity, 4));
        body.addView(status);

        FrameLayout frame = new FrameLayout(activity);
        ImageView image = new ImageView(activity);
        imageView = image;
        image.setScaleType(ImageView.ScaleType.FIT_XY);
        image.setBackgroundColor(0xFF20262E);
        frame.addView(image, new FrameLayout.LayoutParams(imgW, imgH));

        selection = new SelectionView(activity);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(imgW, imgW);
        frame.addView(selection, slp);
        selection.setOnChange(() -> {
            int n = selection.count();
            TextView selected = (TextView) selection.getTag();
            if (selected != null) selected.setText("已选 " + n + " 格");
            submit.setEnabled(n > 0);
        });
        body.addView(frame, new LinearLayout.LayoutParams(imgW, frameH));

        TextView selected = Ui.text(activity, "点击与提示相同的格子", 10, Ui.SUB);
        selected.setPadding(0, Ui.dp(activity, 3), 0, Ui.dp(activity, 3));
        selection.setTag(selected);
        body.addView(selected);
        card.addView(scroll, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout actions = Ui.row(activity);
        actions.setGravity(Gravity.CENTER);
        TextView cancel = Ui.text(activity, "取消", 12, Ui.SUB);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 9, activity));
        cancel.setOnClickListener(v -> finish(null));
        LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(0, Ui.dp(activity, 34), 1);
        clp.setMargins(0, 0, Ui.dp(activity, 4), 0);
        actions.addView(cancel, clp);

        submit = Ui.text(activity, "提交", 12, Ui.TEXT);
        submit.setGravity(Gravity.CENTER);
        submit.setBackground(Ui.round(Ui.ACCENT, 9, activity));
        submit.setEnabled(false);
        submit.setOnClickListener(v -> submit());
        LinearLayout.LayoutParams slp2 = new LinearLayout.LayoutParams(0, Ui.dp(activity, 34), 1);
        slp2.setMargins(Ui.dp(activity, 4), 0, 0, 0);
        actions.addView(submit, slp2);
        card.addView(actions);

        dialog.setContentView(root);
        dialog.setOnDismissListener(d -> {
            if (!done.get()) finish(null);
        });
        try {
            dialog.show();
        } catch (RuntimeException e) {
            finish(null);
            return dialog;
        }
        Window w = dialog.getWindow();
        if (w != null) {
            w.setBackgroundDrawable(new ColorDrawable(0x00000000));
            w.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }

        client = new GeetestV3Client(gt, challenge);
        image.setTag(image);
        load(image);
        return dialog;
    }

    private void load(ImageView imageView) {
        new Thread(() -> {
            try {
                GeetestV3Client.Pic pic = client.open();
                BitmapFactory.Options opt = new BitmapFactory.Options();
                opt.inPreferredConfig = Bitmap.Config.RGB_565;
                Bitmap bmp = BitmapFactory.decodeByteArray(pic.bytes, 0, pic.bytes.length, opt);
                if (bmp == null) throw new IllegalException("图片解码失败");
                activity.runOnUiThread(() -> {
                    if (done.get()) return;
                    picType = pic.picType;
                    imageView.setImageBitmap(bmp);
                    status.setText("nine".equals(picType) || "icon".equals(picType) || "icon1".equals(picType)
                            ? "点击与提示相同的格子" : "验证类型 " + picType + "，请点选");
                    status.setTextColor(Ui.SUB);
                });
            } catch (Throwable t) {
                activity.runOnUiThread(() -> {
                    if (done.get()) return;
                    status.setText("验证图片获取失败：" + GeetestV3Client.describe(t));
                    status.setTextColor(Ui.RED);
                });
            }
        }, "geetest-v3").start();
    }

    private void submit() {
        if (done.get() || submit == null || !submit.isEnabled()) return;
        List<String> points = selection.points(picType);
        if (points.isEmpty()) {
            status.setText("请先选择格子");
            status.setTextColor(Ui.GOLD);
            return;
        }
        attempts++;
        submit.setEnabled(false);
        selection.setActive(false);
        status.setText("正在提交验证…");
        status.setTextColor(Ui.SUB);
        final List<String> answer = new ArrayList<>(points);
        new Thread(() -> {
            String validate = null;
            String error = null;
            try {
                validate = client.submit(answer, 2500);
            } catch (Throwable t) {
                error = GeetestV3Client.describe(t);
            }
            final String v = validate;
            final String e = error;
            activity.runOnUiThread(() -> {
                if (done.get()) return;
                if (v != null && !v.isEmpty()) {
                    finish(v);
                    return;
                }
                if (e != null) {
                    status.setText("提交失败：" + e);
                    status.setTextColor(Ui.RED);
                } else {
                    status.setText("答案不对，请关闭后重试");
                    status.setTextColor(Ui.GOLD);
                    submit.setEnabled(false);
                    selection.setActive(false);
                    return;
                }
                selection.clear();
                selection.setActive(true);
                submit.setEnabled(false);
            });
        }, "geetest-submit").start();
    }

    private void finish(String validate) {
        if (!done.compareAndSet(false, true)) return;
        String json = null;
        if (validate != null && !validate.isEmpty()) {
            try {
                JSONObject o = new JSONObject();
                o.put("geetest_challenge", challenge);
                o.put("geetest_validate", validate);
                o.put("geetest_seccode", validate + "|jordan");
                json = o.toString();
            } catch (Exception ignored) {
            }
        }
        dialog.setOnDismissListener(null);
        try { if (dialog.isShowing()) dialog.dismiss(); } catch (Exception ignored) { }
        if (imageView != null) imageView.setImageDrawable(null);
        if (callback != null) callback.onFinished(json);
    }

    /** 三等分九宫格，支持多选；坐标按极验要求由调用方格式化。 */
    private static final class SelectionView extends View {
        private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint edge = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final boolean[] selected = new boolean[9];
        private Runnable onChange;
        private boolean enabled = true;

        SelectionView(Activity a) {
            super(a);
            line.setColor(0x77FFFFFF);
            line.setStrokeWidth(dp(a, 1));
            fill.setColor(0x554EA1FF);
            edge.setColor(0xCC4EA1FF);
            edge.setStrokeWidth(dp(a, 2));
        }

        void setOnChange(Runnable r) {
            onChange = r;
        }

        void setActive(boolean enabled) {
            this.enabled = enabled;
            invalidate();
        }

        int count() {
            int n = 0;
            for (boolean b : selected) if (b) n++;
            return n;
        }

        void clear() {
            for (int i = 0; i < selected.length; i++) selected[i] = false;
            invalidate();
            if (onChange != null) onChange.run();
        }

        List<String> points(String picType) {
            List<String> out = new ArrayList<>();
            for (int i = 0; i < 9; i++) {
                if (!selected[i]) continue;
                int col = i % 3, row = i / 3;
                if ("icon".equals(picType) || "icon1".equals(picType)) {
                    int x = (int) ((col + 0.5f) * 10000 / 3);
                    int y = (int) ((row + 0.5f) * 10000 / 3);
                    out.add(x + "_" + y);
                } else {
                    out.add((col + 1) + "_" + (row + 1));
                }
            }
            return out;
        }

        @Override
        public boolean onTouchEvent(MotionEvent e) {
            if (!enabled) return true;
            if (e.getAction() == MotionEvent.ACTION_DOWN) {
                int cell = cellAt(e.getX(), e.getY());
                if (cell >= 0) {
                    selected[cell] = !selected[cell];
                    if (count() > 6) selected[cell] = false;
                    invalidate();
                    if (onChange != null) onChange.run();
                }
            }
            return true;
        }

        private int cellAt(float x, float y) {
            if (x < 0 || y < 0 || x >= getWidth() || y >= getWidth()) return -1;
            int col = (int) (x * 3 / getWidth());
            int row = (int) (y * 3 / getWidth());
            if (col > 2) col = 2;
            if (row > 2) row = 2;
            return row * 3 + col;
        }

        @Override
        protected void onDraw(Canvas c) {
            super.onDraw(c);
            int w = getWidth();
            if (w <= 0) return;
            float cell = w / 3f;
            for (int i = 0; i < 9; i++) {
                if (!selected[i]) continue;
                int col = i % 3, row = i / 3;
                c.drawRect(col * cell, row * cell, (col + 1) * cell, (row + 1) * cell, fill);
                c.drawRect(col * cell + 1, row * cell + 1, (col + 1) * cell - 1, (row + 1) * cell - 1, edge);
            }
            for (int i = 1; i < 3; i++) {
                c.drawLine(i * cell, 0, i * cell, w, line);
                c.drawLine(0, i * cell, w, i * cell, line);
            }
            c.drawRect(0, 0, w, w, line);
        }

        private static int dp(Activity a, float v) {
            return Ui.dp(a, v);
        }
    }

    private static final class IllegalException extends RuntimeException {
        IllegalException(String message) {
            super(message);
        }
    }
}
