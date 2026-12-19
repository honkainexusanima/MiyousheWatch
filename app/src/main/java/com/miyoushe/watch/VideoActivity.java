package com.miyoushe.watch;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageManager;
import android.graphics.SurfaceTexture;
import android.media.MediaPlayer;
import android.media.PlaybackParams;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.TextureView;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

/** 视频全屏页：单指平移/长按缩放、滑杆无级缩放与倍速、横竖屏、保存。 */
public class VideoActivity extends Activity {
    private FrameLayout frame;
    private TextureView texture;
    private Surface surface;
    private MediaPlayer player;
    private TextView playBtn;
    private TextView speedBtn;
    private String url = "";
    private String title = "视频";
    private float speed = 1f;
    private float zoom = 1f;
    private boolean landscape;
    private boolean prepared;
    private int pendingSaveMode = -1;
    private boolean zoomGesture;
    private float lastX;
    private float lastY;
    private float downX;
    private float downY;
    private int touchSlop;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private GestureDetector gestures;

    private final Runnable zoomLongPress = () -> {
        zoomGesture = true;
        texture.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        url = getIntent().getStringExtra("url");
        if (url == null) url = "";
        String t = getIntent().getStringExtra("title");
        if (t != null && !t.isEmpty()) title = t;
        try {
            speed = Math.max(0.25f, Math.min(3f, Float.parseFloat(Prefs.get("video_speed", "1"))));
        } catch (Exception ignored) {
            speed = 1f;
        }
        touchSlop = ViewConfiguration.get(this).getScaledTouchSlop();
        gestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onSingleTapConfirmed(MotionEvent e) {
                togglePlay();
                return true;
            }

            @Override
            public boolean onDoubleTap(MotionEvent e) {
                applyZoom(zoom > 1.15f ? 1f : 2f);
                return true;
            }
        });

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(0xFF000000);
        root.addView(Widgets.topBar(this, title, "返回", v -> finish()));

        frame = new FrameLayout(this);
        frame.setBackgroundColor(0xFF000000);
        frame.setClipChildren(true);
        texture = new TextureView(this);
        texture.setOpaque(false);
        texture.setSurfaceTextureListener(new TextureView.SurfaceTextureListener() {
            @Override
            public void onSurfaceTextureAvailable(SurfaceTexture st, int w, int h) {
                open(st);
            }

            @Override
            public void onSurfaceTextureSizeChanged(SurfaceTexture st, int w, int h) {
                applyZoom(zoom);
            }

            @Override
            public boolean onSurfaceTextureDestroyed(SurfaceTexture st) {
                release();
                if (surface != null) {
                    surface.release();
                    surface = null;
                }
                return true;
            }

            @Override
            public void onSurfaceTextureUpdated(SurfaceTexture st) {
            }
        });
        texture.setOnTouchListener((v, e) -> onVideoTouch(e));
        frame.addView(texture, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        root.addView(frame, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout controls = Ui.row(this);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        controls.setBackgroundColor(0xEE10151D);
        controls.setPadding(Ui.dp(this, 6), Ui.dp(this, 5), Ui.dp(this, 6), Ui.dp(this, 5));

        playBtn = button("暂停");
        playBtn.setOnClickListener(v -> togglePlay());
        controls.addView(playBtn, Ui.lp(0, Ui.dp(this, 34), 1));

        speedBtn = button(speedLabel());
        speedBtn.setOnClickListener(v -> adjustDialog());
        controls.addView(speedBtn, Ui.lp(0, Ui.dp(this, 34), 1));

        TextView adjust = button("缩放/调速");
        adjust.setOnClickListener(v -> adjustDialog());
        controls.addView(adjust, Ui.lp(0, Ui.dp(this, 34), 1.4f));

        TextView rotate = button(landscape ? "竖屏" : "横屏");
        rotate.setOnClickListener(v -> {
            landscape = !landscape;
            setRequestedOrientation(landscape
                    ? ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE
                    : ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            rotate.setText(landscape ? "竖屏" : "横屏");
        });
        controls.addView(rotate, Ui.lp(0, Ui.dp(this, 34), 0.9f));

        TextView save = button("保存");
        save.setOnClickListener(v -> chooseSave());
        controls.addView(save, Ui.lp(0, Ui.dp(this, 34), 0.9f));
        root.addView(controls, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 46)));

        TextView path = Ui.text(this, "下载链接（点此复制）：" + (url.isEmpty() ? "无" : url), 8, Ui.SUB);
        path.setTextIsSelectable(true);
        path.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), Ui.dp(this, 8), Ui.dp(this, 3));
        path.setOnClickListener(v -> copyLink());
        root.addView(path);

        TextView hint = Ui.text(this, "单指拖动平移 · 长按上下滑缩放 · 双击放大 · 点画面暂停", 8, Ui.SUB);
        hint.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), Ui.dp(this, 4));
        root.addView(hint);
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 19) immersive();
        applyZoom(zoom);
        speedBtn.setText(speedLabel());
    }

    private void open(SurfaceTexture st) {
        if (url.isEmpty()) {
            Ui.toast(this, "视频链接为空");
            return;
        }
        release();
        if (surface != null) surface.release();
        surface = new Surface(st);
        player = new MediaPlayer();
        try {
            player.setDataSource(url);
            player.setSurface(surface);
            player.setOnPreparedListener(mp -> {
                prepared = true;
                applySpeed(speed);
                mp.start();
                playBtn.setText("暂停");
            });
            player.setOnCompletionListener(mp -> playBtn.setText("播放"));
            player.setOnErrorListener((mp, what, extra) -> {
                Ui.toast(this, "视频播放失败：" + what + "/" + extra);
                playBtn.setText("播放");
                return true;
            });
            player.prepareAsync();
        } catch (Exception e) {
            Ui.toast(this, "视频加载失败：" + e.getMessage());
        }
    }

    private TextView button(String text) {
        TextView t = Ui.text(this, text, 9, Ui.ACCENT);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 7, this));
        t.setSingleLine(true);
        return t;
    }

    private void togglePlay() {
        if (player == null || !prepared) return;
        try {
            if (player.isPlaying()) {
                player.pause();
                playBtn.setText("播放");
            } else {
                player.start();
                playBtn.setText("暂停");
            }
        } catch (Exception ignored) {
        }
    }

    private String speedLabel() {
        return String.format(java.util.Locale.US, "%.2f×", speed).replace(".00", ".0");
    }

    private void adjustDialog() {
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 14), Ui.dp(this, 6), Ui.dp(this, 14), Ui.dp(this, 4));
        TextView tip = Ui.text(this, "滑杆按 1% 连续变化；长按画面后上下拖动也能缩放。", 10, Ui.SUB);
        box.addView(tip);

        TextView zoomLabel = Ui.bold(this, "画面缩放 " + Math.round(zoom * 100) + "%", 11, Ui.TEXT);
        zoomLabel.setPadding(0, Ui.dp(this, 10), 0, 0);
        box.addView(zoomLabel);
        SeekBar zoomBar = slider((int) Math.round((zoom - 1f) * 100f), 300);
        box.addView(zoomBar, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 34)));
        zoomBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                float f = 1f + progress / 100f;
                zoomLabel.setText("画面缩放 " + Math.round(f * 100) + "%");
                if (fromUser) applyZoom(f);
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        TextView speedLabel = Ui.bold(this, "播放速度 " + formatSpeed(speed), 11, Ui.TEXT);
        speedLabel.setPadding(0, Ui.dp(this, 8), 0, 0);
        box.addView(speedLabel);
        SeekBar speedBar = slider((int) Math.round((speed - 0.25f) * 100f), 275);
        box.addView(speedBar, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 34)));
        if (Build.VERSION.SDK_INT < 23) {
            speedBar.setEnabled(false);
            speedLabel.setText("播放速度：系统低于 Android 6，不支持倍速");
        } else {
            speedBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override
                public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                    float f = 0.25f + progress / 100f;
                    speedLabel.setText("播放速度 " + formatSpeed(f));
                    if (fromUser) applySpeed(f);
                }

                @Override public void onStartTrackingTouch(SeekBar seekBar) {}
                @Override public void onStopTrackingTouch(SeekBar seekBar) {}
            });
        }

        TextView reset = Ui.text(this, "重置：缩放 100% · 速度 1.0×", 9, Ui.ACCENT);
        reset.setGravity(Gravity.CENTER);
        reset.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 2));
        reset.setOnClickListener(v -> {
            zoomBar.setProgress(0);
            speedBar.setProgress(75);
            applyZoom(1f);
            applySpeed(1f);
        });
        box.addView(reset);

        Lang.builder(this)
                .setTitle("视频缩放 / 倍速")
                .setView(box)
                .setPositiveButton("完成", null)
                .show();
    }

    private SeekBar slider(int progress, int max) {
        SeekBar bar = new SeekBar(this);
        bar.setMax(max);
        bar.setProgress(Math.max(0, Math.min(max, progress)));
        if (Build.VERSION.SDK_INT >= 21) {
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
            bar.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
        }
        return bar;
    }

    private String formatSpeed(float f) {
        return String.format(java.util.Locale.US, "%.2f×", f);
    }

    private void applyZoom(float factor) {
        zoom = Math.max(1f, Math.min(4f, factor));
        if (texture == null) return;
        texture.setPivotX(texture.getWidth() / 2f);
        texture.setPivotY(texture.getHeight() / 2f);
        texture.setScaleX(zoom);
        texture.setScaleY(zoom);
        clampPan();
    }

    private void clampPan() {
        if (texture == null) return;
        float maxX = Math.max(0, (zoom - 1f) * texture.getWidth() / 2f);
        float maxY = Math.max(0, (zoom - 1f) * texture.getHeight() / 2f);
        texture.setTranslationX(Math.max(-maxX, Math.min(maxX, texture.getTranslationX())));
        texture.setTranslationY(Math.max(-maxY, Math.min(maxY, texture.getTranslationY())));
    }

    private boolean onVideoTouch(MotionEvent e) {
        gestures.onTouchEvent(e);
        if (e.getPointerCount() > 1) {
            handler.removeCallbacks(zoomLongPress);
            zoomGesture = false;
            return true;
        }
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                lastX = downX = e.getX();
                lastY = downY = e.getY();
                zoomGesture = false;
                handler.postDelayed(zoomLongPress, ViewConfiguration.getLongPressTimeout() + 80);
                return true;
            case MotionEvent.ACTION_MOVE:
                if (!zoomGesture && (Math.abs(e.getX() - downX) > touchSlop
                        || Math.abs(e.getY() - downY) > touchSlop)) {
                    handler.removeCallbacks(zoomLongPress);
                }
                if (zoomGesture) {
                    float dy = lastY - e.getY();
                    applyZoom(zoom + dy / Math.max(1f, texture.getHeight()) * 1.5f);
                } else if (zoom > 1.01f) {
                    texture.setTranslationX(texture.getTranslationX() + e.getX() - lastX);
                    texture.setTranslationY(texture.getTranslationY() + e.getY() - lastY);
                    clampPan();
                }
                lastX = e.getX();
                lastY = e.getY();
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                handler.removeCallbacks(zoomLongPress);
                zoomGesture = false;
                return true;
        }
        return true;
    }

    private void applySpeed(float value) {
        speed = Math.max(0.25f, Math.min(3f, value));
        if (speedBtn != null) speedBtn.setText(speedLabel());
        Prefs.set("video_speed", String.valueOf(speed));
        if (Build.VERSION.SDK_INT < 23) return;
        if (player == null || !prepared) return;
        try {
            PlaybackParams p = player.getPlaybackParams();
            p.setSpeed(speed);
            player.setPlaybackParams(p);
        } catch (Exception e) {
            Ui.toast(this, "倍速切换失败：" + e.getMessage());
        }
    }

    private void copyLink() {
        if (url.isEmpty()) {
            Ui.toast(this, "没有可复制的链接");
            return;
        }
        ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        cm.setPrimaryClip(ClipData.newPlainText("视频链接", url));
        Ui.toast(this, "下载链接已复制");
    }

    private void chooseSave() {
        if (url.isEmpty()) {
            Ui.toast(this, "没有可保存的视频");
            return;
        }
        if (url.startsWith("/") || url.startsWith("file:")) {
            Ui.toast(this, "这是本地视频，已在本地保存");
            return;
        }
        String[] items = {
                "应用外部视频目录（推荐）",
                "应用内部目录",
                "系统下载 / MiyousheWatch"
        };
        Lang.builder(this).setTitle("视频保存到")
                .setItems(items, (d, which) -> save(which))
                .setNegativeButton("取消", null).show();
    }

    private void save(final int mode) {
        if (mode == 2 && Build.VERSION.SDK_INT >= 23 && Build.VERSION.SDK_INT <= 28
                && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            pendingSaveMode = mode;
            requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 9);
            return;
        }
        doSave(mode);
    }

    private void doSave(final int mode) {
        DownloadNotifier.withPermission(this, () -> {
            Ui.toast(this, "正在下载视频…");
            Ui.bg(() -> {
                try {
                    String path = Saver.saveVideo(this, url, mode);
                    Ui.ui(() -> Ui.toast(this, "已保存：" + path));
                } catch (Exception e) {
                    Ui.ui(() -> Ui.toast(this, "保存失败：" + e.getMessage()));
                }
            });
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (DownloadNotifier.onPermissionResult(this, requestCode, grantResults)) return;
        if (requestCode == 9) {
            int mode = pendingSaveMode;
            pendingSaveMode = -1;
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                doSave(mode);
            } else {
                Ui.toast(this, "未授予存储权限，无法写入系统下载目录");
            }
        }
    }

    private void release() {
        if (player != null) {
            try { player.stop(); } catch (Exception ignored) {}
            try { player.release(); } catch (Exception ignored) {}
            player = null;
            prepared = false;
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (player != null) {
            try { if (player.isPlaying()) player.pause(); } catch (Exception ignored) {}
            playBtn.setText("播放");
        }
    }

    @Override
    protected void onDestroy() {
        release();
        if (surface != null) {
            surface.release();
            surface = null;
        }
        super.onDestroy();
    }

    private void immersive() {
        getWindow().getDecorView().setSystemUiVisibility(
                View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
    }

    @Override
    public void onBackPressed() {
        if (landscape) {
            landscape = false;
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT);
            return;
        }
        super.onBackPressed();
    }
}
