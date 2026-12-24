package com.miyoushe.watch.scan;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.hardware.Camera;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.BinaryBitmap;
import com.google.zxing.DecodeHintType;
import com.google.zxing.PlanarYUVLuminanceSource;
import com.google.zxing.RGBLuminanceSource;
import com.google.zxing.Result;
import com.google.zxing.common.GlobalHistogramBinarizer;
import com.google.zxing.common.HybridBinarizer;
import com.google.zxing.qrcode.QRCodeReader;

import org.json.JSONObject;

import java.io.InputStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** 扫码登录扩展包入口页。 */
public class ScanLoginActivity extends Activity implements SurfaceHolder.Callback {
    private static final int REQ_CAMERA = 901;
    private static final int REQ_IMAGE = 902;

    private SurfaceView preview;
    private TextView status;
    private Camera camera;
    private Camera.Size size;
    private int cameraId = -1;
    private volatile boolean decoding;
    private volatile boolean found;
    private volatile boolean paused;
    private ExecutorService worker;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private SessionClient.Session session;
    private QrApi api;
    private boolean external;
    private String mode = "";
    private String sourcePackage = "";
    private volatile long decodeStarted;
    private boolean torch;
    private boolean cycleFocus;
    private TextView torchBtn;
    private final Runnable focusTick = new Runnable() {
        @Override
        public void run() {
            if (camera == null || found || paused || !cycleFocus) return;
            try { camera.autoFocus(null); } catch (Throwable ignored) {}
            ui.postDelayed(this, 1200);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        external = getIntent().getBooleanExtra("external", false);
        mode = getIntent().getStringExtra(ScanApiContract.EXTRA_MODE);
        if (mode == null) mode = "";
        sourcePackage = getIntent().getStringExtra("source_package");
        if (external) setResult(RESULT_CANCELED, errorData("cancelled", "扫码已取消"));
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        worker = Executors.newSingleThreadExecutor();
        try {
            session = SessionClient.load(this);
            api = new QrApi(session);
        } catch (Throwable e) {
            session = null;
            api = null;
        }

        LinearLayout root = Theme.col(this);
        root.setBackgroundColor(Color.BLACK);
        root.addView(Theme.topBar(this, "扫码登录",
                "授权", v -> startActivity(new Intent(this, ScanAuthManagerActivity.class)),
                "相册", v -> pickImage()));

        FrameLayout stage = new FrameLayout(this);
        preview = new SurfaceView(this);
        preview.getHolder().addCallback(this);
        stage.addView(preview, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        stage.addView(new FinderView(this), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        status = Theme.text(this, "对准游戏或米游社网页登录二维码", 10, Color.WHITE);
        status.setGravity(Gravity.CENTER);
        status.setPadding(Theme.dp(this, 6), Theme.dp(this, 5),
                Theme.dp(this, 6), Theme.dp(this, 5));
        status.setBackgroundColor(0x99000000);
        FrameLayout.LayoutParams slp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP);
        slp.setMargins(Theme.dp(this, 8), Theme.dp(this, 8), Theme.dp(this, 8), 0);
        stage.addView(status, slp);

        torchBtn = Theme.text(this, "补光", 9, Color.WHITE);
        torchBtn.setGravity(Gravity.CENTER);
        torchBtn.setPadding(Theme.dp(this, 8), Theme.dp(this, 4),
                Theme.dp(this, 8), Theme.dp(this, 4));
        torchBtn.setBackground(Theme.round(0x99000000, 8, this));
        torchBtn.setOnClickListener(v -> toggleTorch());
        FrameLayout.LayoutParams tlp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END);
        tlp.setMargins(0, 0, Theme.dp(this, 8), Theme.dp(this, 8));
        stage.addView(torchBtn, tlp);

        root.addView(stage, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        TextView tip = Theme.text(this, "支持游戏登录码和米游社网页登录码 · 太远或太暗时点「补光」", 9, Theme.SUB);
        tip.setGravity(Gravity.CENTER);
        tip.setPadding(Theme.dp(this, 6), Theme.dp(this, 2), Theme.dp(this, 6), Theme.dp(this, 2));
        root.addView(tip);

        LinearLayout bar = Theme.row(this);
        bar.setPadding(Theme.dp(this, 6), Theme.dp(this, 2), Theme.dp(this, 6), Theme.dp(this, 6));
        bar.addView(action("手动输入", v -> inputLink()),
                new LinearLayout.LayoutParams(0, Theme.dp(this, 34), 1));
        View gap = new View(this);
        bar.addView(gap, new LinearLayout.LayoutParams(Theme.dp(this, 6), 1));
        bar.addView(action("关闭", v -> finish()),
                new LinearLayout.LayoutParams(0, Theme.dp(this, 34), 1));
        root.addView(bar);
        setContentView(root);

        if (session == null) {
            status.setText("无法读取主应用会话，请先打开主应用");
        }
        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CAMERA}, REQ_CAMERA);
        }
    }

    private TextView action(String label, View.OnClickListener l) {
        TextView t = Theme.text(this, label, 10, Theme.ACCENT);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Theme.stroke(Theme.CARD2, Theme.LINE, 9, this));
        t.setOnClickListener(l);
        return t;
    }

    private void pickImage() {
        try {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("image/*");
            startActivityForResult(Intent.createChooser(i, "选择二维码截图"), REQ_IMAGE);
        } catch (Throwable e) {
            toast("无法打开相册");
        }
    }

    private void inputLink() {
        EditText et = new EditText(this);
        et.setHint("粘贴二维码里的链接或 ticket");
        et.setTextSize(12);
        et.setSingleLine(false);
        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle("输入二维码内容")
                .setView(et)
                .setPositiveButton("识别", null)
                .setNegativeButton("取消", null)
                .create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String s = et.getText() == null ? "" : et.getText().toString().trim();
            if (s.isEmpty()) {
                toast("内容为空");
                return;
            }
            d.dismiss();
            handleQr(s);
        }));
        d.show();
    }

    @Override
    public void onRequestPermissionsResult(int req, String[] p, int[] g) {
        super.onRequestPermissionsResult(req, p, g);
        if (req == REQ_CAMERA) {
            if (g.length > 0 && g[0] == PackageManager.PERMISSION_GRANTED) {
                openCamera(preview.getHolder());
            } else {
                status.setText("未授予相机权限，请从相册导入或手动输入");
            }
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_IMAGE || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        status.setText("正在识别截图…");
        worker.execute(() -> {
            String text = decodeImage(uri);
            ui.post(() -> {
                if (text == null) {
                    status.setText("截图里没有识别到二维码");
                    toast("未识别到二维码，请换一张清晰截图");
                } else {
                    handleQr(text);
                }
            });
        });
    }

    private String decodeImage(Uri uri) {
        InputStream in = null;
        try {
            BitmapFactory.Options o = new BitmapFactory.Options();
            o.inJustDecodeBounds = true;
            in = getContentResolver().openInputStream(uri);
            BitmapFactory.decodeStream(in, null, o);
            close(in);
            int scale = 1;
            int max = Math.max(o.outWidth, o.outHeight);
            while (max / scale > 1600) scale *= 2;
            BitmapFactory.Options o2 = new BitmapFactory.Options();
            o2.inSampleSize = scale;
            in = getContentResolver().openInputStream(uri);
            Bitmap bmp = BitmapFactory.decodeStream(in, null, o2);
            close(in);
            if (bmp == null) return null;
            String text = decodeBitmap(bmp);
            if (text != null) return text;
            // 截图里二维码很小时，模块只有一两个像素，放大后再解一遍
            if (Math.min(bmp.getWidth(), bmp.getHeight()) < 420) {
                Bitmap big = Bitmap.createScaledBitmap(bmp,
                        bmp.getWidth() * 2, bmp.getHeight() * 2, true);
                bmp.recycle();
                if (big != null) {
                    text = decodeBitmap(big);
                    big.recycle();
                    return text;
                }
            }
            return null;
        } catch (Throwable e) {
            return null;
        } finally {
            close(in);
        }
    }

    private static String decodeBitmap(Bitmap bmp) {
        try {
            int w = bmp.getWidth(), h = bmp.getHeight();
            int[] px = new int[w * h];
            bmp.getPixels(px, 0, w, 0, 0, w, h);
            RGBLuminanceSource src = new RGBLuminanceSource(w, h, px);
            Result r = decodeSource(src);
            return r == null ? null : r.getText();
        } catch (Throwable e) {
            return null;
        }
    }

    /** 同一亮度源依次用两种二值化器解码：Hybrid 适合常规明暗图，GlobalHistogram 适合高对比/发灰截图。 */
    private static Result decodeSource(com.google.zxing.LuminanceSource src) {
        QRCodeReader reader = new QRCodeReader();
        try {
            Result r = reader.decode(new BinaryBitmap(new HybridBinarizer(src)), hints());
            if (r != null) return r;
        } catch (Throwable ignored) {
        }
        try {
            return new QRCodeReader().decode(
                    new BinaryBitmap(new GlobalHistogramBinarizer(src)), hints());
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static void close(InputStream in) {
        try { if (in != null) in.close(); } catch (Throwable ignored) {}
    }

    private static Map<DecodeHintType, Object> hints() {
        Map<DecodeHintType, Object> h = new EnumMap<>(DecodeHintType.class);
        List<BarcodeFormat> fm = new ArrayList<>();
        fm.add(BarcodeFormat.QR_CODE);
        h.put(DecodeHintType.POSSIBLE_FORMATS, fm);
        h.put(DecodeHintType.TRY_HARDER, Boolean.TRUE);
        h.put(DecodeHintType.CHARACTER_SET, "UTF-8");
        return h;
    }

    // ---------------- 摄像头 ----------------

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        openCamera(holder);
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        if (camera != null) {
            try { camera.stopPreview(); } catch (Throwable ignored) {}
            startPreview(holder);
        }
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        releaseCamera();
    }

    private void openCamera(SurfaceHolder holder) {
        if (camera != null || found || paused) return;
        if (Build.VERSION.SDK_INT >= 23
                && checkSelfPermission(Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        cameraId = -1;
        for (int i = 0; i < Camera.getNumberOfCameras(); i++) {
            Camera.CameraInfo info = new Camera.CameraInfo();
            Camera.getCameraInfo(i, info);
            if (info.facing == Camera.CameraInfo.CAMERA_FACING_BACK) { cameraId = i; break; }
        }
        if (cameraId < 0 && Camera.getNumberOfCameras() > 0) cameraId = 0;
        if (cameraId < 0) {
            status.setText("本机没有可用摄像头，请从相册导入");
            return;
        }
        try {
            camera = Camera.open(cameraId);
            Camera.Parameters p = camera.getParameters();
            p.setPreviewFormat(android.graphics.ImageFormat.NV21);
            size = chooseSize(p.getSupportedPreviewSizes());
            if (size != null) {
                try { p.setPreviewSize(size.width, size.height); } catch (Throwable ignored) {}
            }
            applyFocus(p);
            try { camera.setParameters(p); } catch (Throwable ignored) {}
            if (size == null) size = camera.getParameters().getPreviewSize();
            camera.setDisplayOrientation(displayOrientation(cameraId));
            camera.setPreviewDisplay(holder);
            startPreview(holder);
        } catch (Throwable e) {
            releaseCamera();
            status.setText("相机打开失败，请从相册导入");
        }
    }

    /**
     * 对焦策略：优先连续自动对焦；设备只支持单次对焦时改成 AUTO/MACRO 并定时触发，
     * 否则对着一米外的屏幕永远是糊的，二维码自然扫不上。
     */
    private void applyFocus(Camera.Parameters p) {
        List<String> focus = p.getSupportedFocusModes();
        if (focus == null) return;
        cycleFocus = false;
        try {
            if (focus.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE)) {
                p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_PICTURE);
            } else if (focus.contains(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO)) {
                p.setFocusMode(Camera.Parameters.FOCUS_MODE_CONTINUOUS_VIDEO);
            } else if (focus.contains(Camera.Parameters.FOCUS_MODE_AUTO)) {
                p.setFocusMode(Camera.Parameters.FOCUS_MODE_AUTO);
                cycleFocus = true;
            } else if (focus.contains(Camera.Parameters.FOCUS_MODE_MACRO)) {
                p.setFocusMode(Camera.Parameters.FOCUS_MODE_MACRO);
                cycleFocus = true;
            }
        } catch (Throwable ignored) {
        }
    }

    private void startPreview(SurfaceHolder holder) {
        if (camera == null || size == null) return;
        try {
            camera.setPreviewCallbackWithBuffer((data, cam) -> {
                if (data == null) return;
                // 解码线程若卡死（异常未复位），这里兜底解，避免整个扫码流程停摆
                if (decoding && System.currentTimeMillis() - decodeStarted > 4000) decoding = false;
                if (!decoding && !found && !paused) {
                    decoding = true;
                    decodeStarted = System.currentTimeMillis();
                    final byte[] copy = new byte[data.length];
                    System.arraycopy(data, 0, copy, 0, data.length);
                    final int w = size.width, h = size.height;
                    try {
                        worker.execute(() -> {
                            String text = null;
                            try {
                                text = decodeFrame(copy, w, h);
                            } catch (Throwable ignored) {
                            } finally {
                                decoding = false;
                            }
                            if (text != null && !found) {
                                found = true;
                                final String t = text;
                                ui.post(() -> {
                                    releaseCamera();
                                    handleQr(t);
                                });
                            }
                        });
                    } catch (Throwable e) {
                        decoding = false;
                    }
                }
                try { cam.addCallbackBuffer(data); } catch (Throwable ignored) {}
            });
            int bufSize = size.width * size.height * 3 / 2;
            camera.addCallbackBuffer(new byte[bufSize]);
            camera.addCallbackBuffer(new byte[bufSize]);
            camera.startPreview();
            if (cycleFocus) {
                ui.removeCallbacks(focusTick);
                ui.postDelayed(focusTick, 600);
            }
            status.setText("对准游戏或米游社网页登录二维码");
        } catch (Throwable e) {
            status.setText("预览启动失败，请从相册导入");
        }
    }

    /**
     * 整帧扫不出就依次扫中央方形区域：手表/手机摄像头视野很宽，
     * 二维码只占中间一小块时，整帧缩到 640×480 后模块只剩两三个像素，必然识别不了。
     * 档位从大到小覆盖贴脸到远摄；每档两种二值化器各试一次。
     */
    private String decodeFrame(byte[] data, int w, int h) {
        int[] percents = {0, 84, 66, 50, 36};
        for (int pct : percents) {
            try {
                PlanarYUVLuminanceSource src;
                if (pct == 0) {
                    src = new PlanarYUVLuminanceSource(data, w, h, 0, 0, w, h, false);
                } else {
                    int side = Math.min(w, h) * pct / 100;
                    if (side < 64) continue;
                    int left = (w - side) / 2;
                    int top = (h - side) / 2;
                    src = new PlanarYUVLuminanceSource(data, w, h, left, top, side, side, false);
                }
                Result r = decodeSource(src);
                if (r != null && r.getText() != null) return r.getText();
            } catch (Throwable ignored) {
            }
        }
        return null;
    }

    /** 手电补光：对着暗处的电脑屏幕或反光屏时，开灯往往一下就能扫上。 */
    private void toggleTorch() {
        if (camera == null) {
            toast("相机还没准备好");
            return;
        }
        try {
            Camera.Parameters p = camera.getParameters();
            List<String> modes = p.getSupportedFlashModes();
            if (modes == null || !modes.contains(Camera.Parameters.FLASH_MODE_TORCH)) {
                toast("该设备不支持补光");
                return;
            }
            torch = !torch;
            p.setFlashMode(torch ? Camera.Parameters.FLASH_MODE_TORCH
                    : Camera.Parameters.FLASH_MODE_OFF);
            camera.setParameters(p);
            if (torchBtn != null) torchBtn.setText(torch ? "关灯" : "补光");
            toast(torch ? "已开启补光" : "已关闭补光");
        } catch (Throwable e) {
            toast("补光切换失败");
        }
    }

    private Camera.Size chooseSize(List<Camera.Size> sizes) {
        if (sizes == null || sizes.isEmpty()) return null;
        Camera.Size best = null;
        long bestScore = Long.MAX_VALUE;
        for (Camera.Size s : sizes) {
            int big = Math.max(s.width, s.height);
            int small = Math.min(s.width, s.height);
            if (small < 360) continue;                 // 太低的分辨率贴脸也解不出来
            float ratio = (float) big / Math.max(1, small);
            if (ratio > 1.85f) continue;               // 跳过畸形的预览比例
            long area = (long) s.width * s.height;
            long score = Math.abs(area - 1280L * 720L); // 目标 720p，像素够又不至于太慢
            if (score < bestScore) {
                bestScore = score;
                best = s;
            }
        }
        if (best == null) {
            for (Camera.Size s : sizes) {
                if (best == null || (long) s.width * s.height > (long) best.width * best.height) best = s;
            }
        }
        return best;
    }

    private int displayOrientation(int id) {
        Camera.CameraInfo info = new Camera.CameraInfo();
        Camera.getCameraInfo(id, info);
        int rotation = getWindowManager().getDefaultDisplay().getRotation();
        int degrees = 0;
        if (rotation == android.view.Surface.ROTATION_90) degrees = 90;
        else if (rotation == android.view.Surface.ROTATION_180) degrees = 180;
        else if (rotation == android.view.Surface.ROTATION_270) degrees = 270;
        int result;
        if (info.facing == Camera.CameraInfo.CAMERA_FACING_FRONT) {
            result = (info.orientation + degrees) % 360;
            result = (360 - result) % 360;
        } else {
            result = (info.orientation - degrees + 360) % 360;
        }
        return result;
    }

    private void releaseCamera() {
        cycleFocus = false;
        ui.removeCallbacks(focusTick);
        if (camera == null) return;
        try { camera.setPreviewCallbackWithBuffer(null); } catch (Throwable ignored) {}
        try { camera.stopPreview(); } catch (Throwable ignored) {}
        try { camera.release(); } catch (Throwable ignored) {}
        camera = null;
        decoding = false;
        if (torch) {
            torch = false;
            if (torchBtn != null) torchBtn.setText("补光");
        }
    }

    // ---------------- 二维码处理 ----------------

    private void handleQr(String raw) {
        if (raw == null) return;
        String text = raw.trim();
        if (text.isEmpty()) return;
        if (external && "raw".equals(mode)) {
            Intent d = new Intent();
            d.putExtra(ScanApiContract.EXTRA_RESULT_TYPE, "raw");
            d.putExtra(ScanApiContract.EXTRA_TEXT, text);
            d.putExtra(ScanApiContract.EXTRA_MESSAGE, "已解码");
            setResult(RESULT_OK, d);
            finish();
            return;
        }
        String ticket = "";
        String tk = "";
        String appId = "";
        String appName = "";
        String bizKey = "";
        String tokenTypes = "";
        boolean webLink = false;
        try {
            if (text.startsWith("{")) {
                JSONObject o = new JSONObject(text);
                ticket = o.optString("ticket", o.optString("tk", ""));
                appId = o.optString("app_id", "");
                appName = o.optString("app_name", "");
                bizKey = o.optString("biz_key", "");
                tokenTypes = o.optString("token_types", "");
            } else {
                Uri u = Uri.parse(text);
                ticket = safe(u.getQueryParameter("ticket"));
                tk = safe(u.getQueryParameter("tk"));
                appId = safe(u.getQueryParameter("app_id"));
                appName = safe(u.getQueryParameter("app_name"));
                bizKey = safe(u.getQueryParameter("biz_key"));
                tokenTypes = safe(u.getQueryParameter("token_types"));
                webLink = isWebLoginUrl(text);
            }
        } catch (Throwable ignored) {}
        if ("game".equals(mode) && (webLink || isWebLoginUrl(text))) {
            unknown("调用方只接受游戏登录码。");
            return;
        }
        if ("web".equals(mode) && !(webLink || isWebLoginUrl(text))) {
            unknown("调用方只接受米游社网页登录码。");
            return;
        }
        if (ticket.isEmpty()) ticket = tk;
        if (ticket.isEmpty() && text.matches("[0-9a-fA-F]{16,40}")) {
            ticket = text;
            if (appId.isEmpty()) appId = "4";
        }

        if (ticket.isEmpty()) {
            unknown("没有找到登录票据，请确认扫描的是米哈游游戏登录二维码。");
            return;
        }
        if (webLink || isWebLoginUrl(text)) {
            confirmWeb(ticket, tokenTypes, text);
            return;
        }
        if (!appId.isEmpty() && appName.isEmpty()) appName = gameName(appId);
        if (appName.isEmpty()) appName = "游戏";
        if (!isGameQr(text, appId, appName)) {
            unknown("没有识别出游戏登录码或米游社网页登录码。");
            return;
        }
        confirmGame(ticket, appId.isEmpty() ? "4" : appId, bizKey, appName);
    }

    private static boolean isWebLoginUrl(String text) {
        if (text == null) return false;
        if (text.contains("login-platform/mobile.html") || text.contains("#/login/qr")) return true;
        try {
            Uri u = Uri.parse(text);
            String host = u.getHost();
            String path = u.getPath();
            return host != null && host.endsWith("user.mihoyo.com")
                    && path != null && path.contains("login-platform");
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void confirmWeb(String ticket, String tokenTypes, String rawUrl) {
        if (session == null || !session.loggedIn()) {
            needLogin();
            return;
        }
        status.setText("已识别网页登录码，正在标记扫描…");
        worker.execute(() -> {
            try {
                api.webScan(ticket, tokenTypes);
                ui.post(() -> askWebConfirm(ticket, tokenTypes));
            } catch (Throwable e) {
                String msg = err(e);
                ui.post(() -> unknown(msg));
            }
        });
    }

    private void askWebConfirm(String ticket, String tokenTypes) {
        status.setText("已扫描网页登录码，请确认");
        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle("确认网页登录")
                .setMessage("确认后，电脑上的米游社网页将使用当前账号登录。请确认二维码来自你正在登录的网页。")
                .setPositiveButton("确认登录", (x, w) -> doWebConfirm(ticket, tokenTypes))
                .setNegativeButton("取消", (x, w) -> finish())
                .create();
        d.setCanceledOnTouchOutside(false);
        d.show();
    }

    private void doWebConfirm(String ticket, String tokenTypes) {
        status.setText("正在确认网页登录…");
        worker.execute(() -> {
            try {
                api.webConfirm(ticket, tokenTypes);
                ui.post(() -> finishSuccess("web", "米游社网页",
                        "已允许网页登录", "电脑上的米游社网页正在使用当前账号登录。"));
            } catch (Throwable e) {
                String msg = err(e);
                ui.post(() -> unknown(msg));
            }
        });
    }

    private static boolean isGameQr(String text, String appId, String appName) {
        return text.contains("qr_code_in_game") || (!appId.isEmpty() && !appName.isEmpty());
    }

    private static String safe(String s) { return s == null ? "" : s; }

    private static String gameName(String id) {
        if ("1".equals(id)) return "崩坏3";
        if ("2".equals(id)) return "未定事件簿";
        if ("4".equals(id)) return "原神";
        if ("7".equals(id)) return "崩坏学园2";
        if ("8".equals(id)) return "崩坏：星穹铁道";
        if ("12".equals(id)) return "绝区零";
        return "游戏";
    }

    private void confirmGame(String ticket, String appId, String bizKey, String appName) {
        if (session == null || !session.loggedIn()) {
            needLogin();
            return;
        }
        status.setText("已识别「" + appName + "」，正在标记扫描…");
        worker.execute(() -> {
            try {
                api.gameScan(ticket, appId, bizKey);
                ui.post(() -> askConfirm(ticket, appId, bizKey, appName));
            } catch (Throwable e) {
                String msg = err(e);
                ui.post(() -> unknown(msg));
            }
        });
    }

    private void askConfirm(String ticket, String appId, String bizKey, String appName) {
        status.setText("已扫描，请确认登录");
        AlertDialog d = new AlertDialog.Builder(this)
                .setTitle("登录「" + appName + "」")
                .setMessage("确认后，其他设备将使用当前账号进入游戏。请确认二维码来自你正在登录的那台设备。")
                .setPositiveButton("确认登录", (x, w) -> doConfirm(ticket, appId, bizKey, appName))
                .setNegativeButton("取消", (x, w) -> finish())
                .create();
        d.setCanceledOnTouchOutside(false);
        d.show();
    }

    private void doConfirm(String ticket, String appId, String bizKey, String appName) {
        status.setText("正在确认登录…");
        worker.execute(() -> {
            try {
                api.gameConfirm(ticket, appId, bizKey);
                ui.post(() -> finishSuccess("game", appName,
                        "已允许登录", "其他设备正在使用当前账号进入「" + appName + "」。"));
            } catch (Throwable e) {
                String msg = err(e);
                ui.post(() -> unknown(msg));
            }
        });
    }

    private void needLogin() {
        if (external) {
            failExternal("main_not_logged_in", "请先在主应用登录米游社账号");
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle("需要先登录")
                .setMessage("扫一扫确认其他设备登录时，必须先在主应用登录米游社账号。")
                .setPositiveButton("知道了", (x, w) -> finish())
                .setCancelable(false)
                .show();
    }

    private void unknown(String msg) {
        String text = msg == null || msg.isEmpty() ? "二维码无效或已过期。" : msg;
        if (external) {
            failExternal("invalid_qr", text);
            return;
        }
        status.setText("未完成");
        new AlertDialog.Builder(this)
                .setTitle("无法确认")
                .setMessage(text)
                .setPositiveButton("重新扫描", (x, w) -> recreate())
                .setNegativeButton("关闭", (x, w) -> finish())
                .show();
    }

    private void finishSuccess(String type, String name, String title, String message) {
        if (external) {
            Intent d = new Intent();
            d.putExtra(ScanApiContract.EXTRA_RESULT_TYPE, type);
            d.putExtra(ScanApiContract.EXTRA_APP_NAME, name);
            d.putExtra(ScanApiContract.EXTRA_MESSAGE, message);
            setResult(RESULT_OK, d);
            finish();
            return;
        }
        status.setText(type.equals("web") ? "已确认，网页正在登录" : "已确认，「" + name + "」正在登录");
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message)
                .setPositiveButton("完成", (x, w) -> finish())
                .setCancelable(false)
                .show();
    }

    private void failExternal(String code, String message) {
        setResult(RESULT_CANCELED, errorData(code, message));
        finish();
    }

    private Intent errorData(String code, String message) {
        Intent d = new Intent();
        d.putExtra(ScanApiContract.EXTRA_ERROR, code);
        d.putExtra(ScanApiContract.EXTRA_MESSAGE, message);
        return d;
    }

    private static String err(Throwable e) {
        if (e instanceof QrApi.ApiException) {
            int c = ((QrApi.ApiException) e).code;
            if (c == -106) return "二维码已过期，请在另一台设备上刷新后重试。";
            if (c == -107) return "二维码已被使用，请在另一台设备上重新生成。";
            if (c == -102) return "确认失败：账号状态异常或二维码已失效，请重试。";
            if (c == -3501) return "网页登录码已过期，请在电脑上刷新后重试。";
            if (c == -3505) return "网页登录已取消，请在电脑上重新生成二维码。";
            if (c == -3001 || c == -3005) return "网页登录码参数无效，请重新扫描。";
            if (c == -100) return "当前账号登录状态已失效，请回主应用重新登录后再扫。";
            String m = e.getMessage();
            return m == null || m.isEmpty() ? ("失败码 " + c) : m;
        }
        return "网络异常，请检查网络后重试。";
    }

    private void toast(String s) {
        android.widget.Toast.makeText(this, s, android.widget.Toast.LENGTH_SHORT).show();
    }

    @Override
    public void onBackPressed() {
        if (external) setResult(RESULT_CANCELED, errorData("cancelled", "扫码已取消"));
        super.onBackPressed();
    }

    @Override
    protected void onPause() {
        super.onPause();
        paused = true;
        releaseCamera();
    }

    @Override
    protected void onResume() {
        super.onResume();
        paused = false;
        if (preview != null && preview.getHolder().getSurface() != null
                && preview.getHolder().getSurface().isValid()) {
            openCamera(preview.getHolder());
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        releaseCamera();
        if (worker != null) worker.shutdownNow();
    }

    /** 半透明遮罩 + 中央取景框，适配 240×320。 */
    private static final class FinderView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint corner = new Paint(Paint.ANTI_ALIAS_FLAG);

        FinderView(Activity a) {
            super(a);
            paint.setColor(0x70000000);
            corner.setColor(0xFF63D8EA);
            corner.setStrokeWidth(Theme.dp(a, 2));
            corner.setStyle(Paint.Style.STROKE);
            corner.setStrokeCap(Paint.Cap.ROUND);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float w = getWidth(), h = getHeight();
            float side = Math.min(w * 0.62f, h * 0.52f);
            float left = (w - side) / 2f;
            float top = (h - side) / 2f;
            float right = left + side;
            float bottom = top + side;
            canvas.drawRect(0, 0, w, top, paint);
            canvas.drawRect(0, bottom, w, h, paint);
            canvas.drawRect(0, top, left, bottom, paint);
            canvas.drawRect(right, top, w, bottom, paint);
            float len = side * 0.22f;
            float r = Theme.dp(getContext(), 3);
            RectF r0 = new RectF(left, top, left + len, top + len);
            RectF r1 = new RectF(right - len, top, right, top + len);
            RectF r2 = new RectF(left, bottom - len, left + len, bottom);
            RectF r3 = new RectF(right - len, bottom - len, right, bottom);
            canvas.drawArc(r0, 90, 90, false, corner);
            canvas.drawArc(r1, 0, 90, false, corner);
            canvas.drawArc(r2, 180, 90, false, corner);
            canvas.drawArc(r3, 270, 90, false, corner);
        }
    }
}
