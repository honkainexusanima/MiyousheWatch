package com.miyoushe.watch;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** 图片全屏查看：滑杆、长按拖动、双击都能无级缩放，单指拖动平移。 */
public class ImageZoomActivity extends Activity {
    private ZoomImageView image;
    private SeekBar zoomBar;
    private TextView zoomLabel;
    private String url = "";
    private boolean syncing;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        url = getIntent().getStringExtra("url");
        if (url == null) url = "";
        if (url.startsWith("//")) url = "https:" + url;

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(0xFF000000);
        root.addView(Widgets.topBar(this, "查看图片", "保存", v -> save()));

        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(0xFF000000);
        image = new ZoomImageView(this);
        frame.addView(image, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(frame, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout panel = Ui.col(this);
        panel.setBackgroundColor(0xEE10151D);
        panel.setPadding(Ui.dp(this, 10), Ui.dp(this, 5), Ui.dp(this, 10), Ui.dp(this, 5));

        LinearLayout head = Ui.row(this);
        zoomLabel = Ui.bold(this, "缩放 100%", 10, Ui.TEXT);
        head.addView(zoomLabel, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView hint = Ui.text(this, "长按上下滑 / 双击 / 双指", 8, Ui.SUB);
        head.addView(hint);
        panel.addView(head);

        zoomBar = new SeekBar(this);
        zoomBar.setMax(500);
        zoomBar.setProgress(0);
        if (Build.VERSION.SDK_INT >= 21) {
            zoomBar.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
            zoomBar.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
        }
        panel.addView(zoomBar, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 30)));
        zoomBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                if (syncing || !fromUser) return;
                float factor = 1f + progress / 100f;
                image.setZoomFactor(factor);
                updateLabel(factor);
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        TextView tip = Ui.text(this, "单指拖动平移；长按后上下拖动可连续缩放", 8, Ui.SUB);
        tip.setGravity(Gravity.CENTER);
        panel.addView(tip);
        root.addView(panel);

        image.setOnZoomListener(factor -> {
            updateLabel(factor);
            syncing = true;
            zoomBar.setProgress(Math.max(0, Math.min(500, Math.round((factor - 1f) * 100f))));
            syncing = false;
        });
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 19) immersive();

        int target = Math.max(Ui.screenWidth(this), getResources().getDisplayMetrics().heightPixels);
        target = Math.min(1800, target * 2);
        ImageLoader.load(url, image, target);
    }

    private void updateLabel(float factor) {
        if (zoomLabel != null) zoomLabel.setText("缩放 " + Math.round(factor * 100) + "%");
    }

    private void save() {
        if (url.isEmpty()) {
            Ui.toast(this, "图片地址为空");
            return;
        }
        if (url.startsWith("/") || url.startsWith("file:")) {
            Ui.toast(this, "这是本地图片，已在本地保存");
            return;
        }
        DownloadNotifier.withPermission(this, () -> {
            Ui.toast(this, "正在保存图片…");
            Ui.bg(() -> {
                try {
                    java.io.File f = Saver.download(this, url, "img_" + System.currentTimeMillis());
                    Ui.ui(() -> Ui.toast(this, "已保存：" + f.getAbsolutePath()));
                } catch (Exception e) {
                    Ui.ui(() -> Ui.toast(this, "保存失败：" + e.getMessage()));
                }
            });
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        DownloadNotifier.onPermissionResult(this, requestCode, grantResults);
    }

    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }
}
