package com.miyoushe.watch;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;

/**
 * 扫码登录扩展包入口：未安装时按 HoYoLab 扩展包同样的规则下载，
 * 校验包名/大小/SHA-256 后交给系统安装器；已安装时直接进入扩展。
 */
public class ScanExtActivity extends Activity {
    // 构建扩展包后填入实际 CDN 地址、大小和 SHA-256。
    private static final String EXT_APK_URL = "https://aka.doubaocdn.com/s/eimL7gZnul";
    private static final String EXT_APK_NAME = "MiyousheWatch-Scan-ext-1.3.apk";
    private static final long EXT_APK_SIZE = 57841L;
    private static final String EXT_APK_SHA256 =
            "6733ceb09671c486023ef730199134112bab92a0ffa39c6eb6745fa4b6daf5a8";
    private static final String EXT_PACKAGE = "com.miyoushe.watch.scan";
    private static final long EXT_VERSION_CODE = 4L;
    private static final String EXT_ACTIVITY = "com.miyoushe.watch.scan.ScanEntryActivity";
    private static final String APK_MIME = "application/vnd.android.package-archive";

    private LinearLayout body;
    private TextView status;
    private volatile boolean busy;
    private volatile boolean alive = true;
    private boolean pendingOpen;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "扫码登录扩展", "关闭", v -> finish()));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        body = Ui.col(this);
        body.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 14));
        scroll.addView(body);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
        render();
        if (installed() && signaturesMatch() && openExtension()) {
            finish();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (installed() && signaturesMatch()) {
            if (pendingOpen) {
                pendingOpen = false;
                if (openExtension()) {
                    finish();
                    return;
                }
            }
        }
        render();
    }

    @Override
    protected void onDestroy() {
        alive = false;
        super.onDestroy();
    }

    private File apkFile() {
        return new File(new File(getFilesDir(), "ext"), EXT_APK_NAME);
    }

    private boolean installed() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(EXT_PACKAGE, 0);
            return pi.versionCode >= EXT_VERSION_CODE;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean packagePresent() {
        try {
            getPackageManager().getPackageInfo(EXT_PACKAGE, 0);
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private boolean signaturesMatch() {
        try {
            return getPackageManager().checkSignatures(getPackageName(), EXT_PACKAGE)
                    == PackageManager.SIGNATURE_MATCH;
        } catch (Exception e) {
            return false;
        }
    }

    private void render() {
        if (body == null) return;
        body.removeAllViews();

        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.round(Ui.CARD, 14, this));
        card.setPadding(Ui.dp(this, 10), Ui.dp(this, 9), Ui.dp(this, 10), Ui.dp(this, 9));
        card.addView(Ui.bold(this, "扫一扫登录其他设备", 14, Ui.TEXT));
        TextView line = Ui.text(this, "扫描游戏登录码或米游社网页登录码，确认后让其他设备使用当前账号登录。",
                9, Ui.SUB);
        line.setLineSpacing(0, 1.3f);
        line.setPadding(0, Ui.dp(this, 4), 0, 0);
        card.addView(line);
        TextView api = Ui.text(this, "支持其他应用外接调用；首次调用按应用授权，可在扫码页“授权”中管理。",
                8, Ui.SUB);
        api.setLineSpacing(0, 1.25f);
        api.setPadding(0, Ui.dp(this, 3), 0, 0);
        card.addView(api);
        body.addView(card);

        status = Ui.text(this, "", 9, Ui.SUB);
        status.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        body.addView(status);

        if (installed() && signaturesMatch()) {
            body.addView(Widgets.section(this, "扩展已安装", null, null));
            action("打开扫码登录", "摄像头 / 相册二维码 / 手动输入", Ui.ACCENT, v -> {
                if (openExtension()) finish();
            });
            action("卸载扫码扩展", "卸载后主应用不再包含扫码入口", Ui.RED,
                    v -> startActivity(new Intent(Intent.ACTION_DELETE,
                            Uri.parse("package:" + EXT_PACKAGE))));
            status.setText("扩展包已安装，可直接打开。");
        } else {
            body.addView(Widgets.section(this, "安装扩展包", null, null));
            body.addView(extensionCard());
            status.setText(packagePresent()
                    ? (signaturesMatch()
                        ? "扩展版本过旧，请下载 1.1 覆盖安装。"
                        : "扩展包签名与主应用不一致，请卸载后重新安装。")
                    : "扫码功能不在主安装包内，按需下载扩展后使用。");
        }

        body.addView(Widgets.hint(this,
                "下载时校验包名、文件大小和 SHA-256；校验失败不会覆盖已有安装包。\n"
                        + "扩展包与主应用使用同一签名证书，只能读取当前主账号的会话 Cookie，不读取 stoken。\n"
                        + "外部应用调用时先按包名授权，且每次登录仍需你在扫码页确认。",
                null, null));
    }

    private View extensionCard() {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.round(Ui.CARD, 11, this));
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        LinearLayout.LayoutParams clp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 6);
        card.setLayoutParams(clp);

        LinearLayout head = Ui.row(this);
        head.addView(Ui.bold(this, "扫码登录扩展 1.1", 12, Ui.TEXT),
                Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        head.addView(Ui.text(this, "APK · " + sizeLabel(EXT_APK_SIZE), 9, Ui.SUB));
        card.addView(head);

        TextView sub = Ui.text(this, "按需下载 · 下载后校验大小与 SHA-256", 8, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 4));
        card.addView(sub);

        File f = apkFile();
        boolean downloaded = f.isFile() && f.length() == EXT_APK_SIZE;
        TextView state = Ui.text(this, downloaded
                ? "安装包已下载 · " + sizeLabel(f.length())
                : "安装包未下载", 8, downloaded ? Ui.GREEN : Ui.SUB);
        state.setPadding(0, 0, 0, Ui.dp(this, 4));
        card.addView(state);

        TextView source = Ui.text(this, "豆包源", 10, Ui.ACCENT);
        source.setGravity(Gravity.CENTER);
        source.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 9, this));
        source.setOnClickListener(v -> startDownload());
        card.addView(source, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 32)));

        if (downloaded) {
            actionIn(card, "安装已下载扩展包", "使用系统安装器安装", Ui.GREEN,
                    v -> installApk(apkFile()));
            actionIn(card, "删除已下载安装包", "只删除 APK，不影响已安装的扩展", Ui.RED,
                    v -> deletePack());
        }
        return card;
    }

    private void action(String label, String desc, int color, View.OnClickListener click) {
        actionIn(body, label, desc, color, click);
    }

    private TextView actionIn(LinearLayout parent, String label, String desc, int color,
                              View.OnClickListener click) {
        LinearLayout row = Ui.col(this);
        row.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 10, this));
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 7);
        row.setLayoutParams(lp);
        TextView t = Ui.bold(this, label, 12, color);
        row.addView(t);
        TextView d = Ui.text(this, desc, 9, Ui.SUB);
        d.setPadding(0, Ui.dp(this, 2), 0, 0);
        row.addView(d);
        row.setOnClickListener(click);
        parent.addView(row);
        return t;
    }

    private void startDownload() {
        if (busy) {
            Ui.toast(this, "扩展包正在下载，请稍候");
            return;
        }
        if (EXT_APK_URL == null || EXT_APK_URL.isEmpty() || EXT_APK_SIZE <= 0) {
            Ui.toast(this, "扩展包地址尚未配置");
            return;
        }
        busy = true;
        status.setText("正在从豆包源下载扫码扩展…");

        new Thread(() -> {
            Throwable error = null;
            File dir = new File(getFilesDir(), "ext");
            File tmp = new File(dir, "scan-download.tmp");
            File out = new File(dir, EXT_APK_NAME);
            try {
                if (!dir.exists() && !dir.mkdirs()) throw new RuntimeException("无法创建扩展包目录");
                if (tmp.exists() && !tmp.delete()) throw new RuntimeException("无法清理旧临时文件");
                downloadTo(EXT_APK_URL, tmp);
                PackageInfo pi = getPackageManager().getPackageArchiveInfo(tmp.getAbsolutePath(), 0);
                if (pi == null || !EXT_PACKAGE.equals(pi.packageName)) {
                    throw new RuntimeException("安装包包名不符");
                }
                if (out.exists() && !out.delete()) throw new RuntimeException("无法替换旧安装包");
                if (!tmp.renameTo(out)) throw new RuntimeException("保存扩展包失败");
            } catch (Throwable e) {
                error = e;
                try {
                    if (tmp.isFile()) tmp.delete();
                } catch (Throwable ignored) {
                }
            }

            final Throwable failed = error;
            runOnUiThread(() -> {
                busy = false;
                if (!alive) return;
                if (failed != null) {
                    String msg = failed.getMessage();
                    if (msg == null || msg.trim().isEmpty()) msg = failed.toString();
                    status.setText("下载失败：" + msg);
                    Ui.toast(ScanExtActivity.this, "下载失败：" + msg);
                    return;
                }
                pendingOpen = true;
                status.setText("下载完成，正在打开系统安装器");
                Ui.toast(ScanExtActivity.this, "扩展包下载完成");
                installApk(apkFile());
            });
        }, "scan-ext-download").start();
    }

    private void downloadTo(String url, File out) throws Exception {
        HttpURLConnection conn = null;
        InputStream in = null;
        FileOutputStream os = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "MiyousheWatch/" + currentVersionName());
            int code = conn.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) throw new RuntimeException("服务器返回 HTTP " + code);
            in = conn.getInputStream();
            os = new FileOutputStream(out);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[16384];
            long total = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                os.write(buf, 0, n);
                digest.update(buf, 0, n);
                total += n;
            }
            os.flush();
            if (total != EXT_APK_SIZE) {
                throw new RuntimeException("文件大小不符：收到 " + total + "，应为 " + EXT_APK_SIZE);
            }
            String actual = hex(digest.digest());
            if (!actual.equalsIgnoreCase(EXT_APK_SHA256)) {
                throw new RuntimeException("SHA-256 校验失败");
            }
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
            try { if (os != null) os.close(); } catch (Throwable ignored) {}
            if (conn != null) conn.disconnect();
        }
    }

    private String currentVersionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "2.1.69";
        }
    }

    private void installApk(File f) {
        if (!f.isFile()) {
            Ui.toast(this, "安装包不存在，请先下载");
            return;
        }
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            Ui.toast(this, "请允许安装未知应用后，再点一次安装");
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName())));
            } catch (Exception ignored) {
            }
            return;
        }
        try {
            Uri uri = Build.VERSION.SDK_INT >= 24 ? ExtFileProvider.uriFor(f) : Uri.fromFile(f);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, APK_MIME);
            if (Build.VERSION.SDK_INT >= 24) {
                i.setClipData(ClipData.newRawUri("扫码登录扩展包", uri));
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            Ui.toast(this, "打开安装器失败：" + (e.getMessage() == null ? e.toString() : e.getMessage()));
        }
    }

    private void deletePack() {
        File f = apkFile();
        if (!f.isFile() || f.delete()) {
            Ui.toast(this, "已删除安装包");
            render();
            return;
        }
        Ui.toast(this, "删除失败：文件无法删除");
    }

    private boolean openExtension() {
        if (!signaturesMatch()) {
            Ui.toast(this, "扩展包签名不一致，请卸载后重装");
            return false;
        }
        try {
            Intent i = new Intent();
            i.setClassName(EXT_PACKAGE, EXT_ACTIVITY);
            i.putExtra("host_package", getPackageName());
            startActivity(i);
            return true;
        } catch (Exception e) {
            Ui.toast(this, "无法打开扫码扩展：" + (e.getMessage() == null ? e.toString() : e.getMessage()));
            return false;
        }
    }

    private static String sizeLabel(long bytes) {
        if (bytes >= 1024L * 1024L) {
            return String.format(java.util.Locale.CHINA, "%.1f MB", bytes / 1048576.0);
        }
        return String.format(java.util.Locale.CHINA, "%.1f KB", bytes / 1024.0);
    }

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
