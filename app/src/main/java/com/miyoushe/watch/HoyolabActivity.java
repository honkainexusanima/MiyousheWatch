package com.miyoushe.watch;

import android.app.Activity;
import android.content.ClipData;
import android.content.Intent;
import android.content.pm.PackageInfo;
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
 * HoYoLab 可选扩展包：按字体下载规则处理——按需下载、显示进度、
 * 校验大小和 SHA-256，下载失败不覆盖已下载包；安装时通过本应用
 * 的 FileProvider 把 APK 交给系统安装器。
 */
public class HoyolabActivity extends Activity {
    private static final String EXT_APK_URL = "https://aka.doubaocdn.com/s/D3ctMLZ3TW";
    private static final String EXT_APK_NAME = "MiyousheWatch-HoYoLab-ext-1.0.apk";
    private static final long EXT_APK_SIZE = 12784L;
    private static final String EXT_APK_SHA256 =
            "0ac0adf3358b4e3582980e97f46fbc1f180ce9f66bb3a7fc581ec060b554a411";
    private static final String APK_MIME = "application/vnd.android.package-archive";

    private LinearLayout body;
    private TextView status;
    private TextView downloadState;
    private volatile boolean busy;
    private volatile boolean alive = true;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Auth.setVenus(false);
        Community.reload(this);

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "HoYoLab 国际服", "关闭", v -> finish()));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        body = Ui.col(this);
        body.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 16));
        scroll.addView(body);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
        render();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Community.reload(this);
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

    private void render() {
        if (body == null) return;
        body.removeAllViews();

        body.addView(currentCard());

        status = Ui.text(this, "选择源后开始下载扩展包", 9, Ui.SUB);
        status.setPadding(Ui.dp(this, 2), Ui.dp(this, 4), Ui.dp(this, 2), Ui.dp(this, 4));
        body.addView(status);

        if (!Community.installed()) {
            body.addView(Widgets.section(this, "安装扩展包", null, null));
            body.addView(extensionCard());
        } else {
            body.addView(Widgets.section(this, "线路操作", null, null));
            if (Community.enabled()) {
                action("HoYoLab 每日签到", "原神 / 星穹铁道 / 绝区零国际服签到", Ui.ACCENT,
                        v -> startActivity(new Intent(this, HoyolabCheckinActivity.class)));
            }
            action(Community.enabled() ? "切回米游社国服" : "切换到 HoYoLab",
                    Community.enabled() ? "恢复国服接口与 Cookie" : "使用国际服接口与 HoYoLab 账号",
                    Ui.ACCENT, v -> toggle());
            action("导入 HoYoLab Cookie", "ltoken_v2 / ltuid_v2 / ltmid_v2", Ui.SUB,
                    v -> startActivity(new Intent(this, CookieActivity.class)));
            action("打开 HoYoLab 网页", "浏览器或应用内打开国际服社区", Ui.SUB,
                    v -> startActivity(new Intent(this, WebActivity.class)
                            .putExtra("url", Http.web() + "/ys/")
                            .putExtra("title", "HoYoLab")));

            body.addView(Widgets.section(this, "扩展包管理", null, null));
            body.addView(extensionCard());
            action("卸载 HoYoLab 扩展包", "卸载后主应用自动回到米游社国服", Ui.RED,
                    v -> uninstallExtension());
        }

        body.addView(Widgets.section(this, "说明", null, null));
        body.addView(Widgets.hint(this,
                "1. 扩展包按需下载，校验大小与 SHA-256；失败不会覆盖已有安装包。\n"
                        + "2. HoYoLab 使用国际服 Cookie；切换只改社区域名与签名，HoYoLab 签到独立走国际服接口。\n"
                        + "3. 卸载扩展后自动回到米游社国服，不会丢失国服账号。",
                null, null));
    }

    private View currentCard() {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.round(Ui.CARD, 14, this));
        card.setPadding(Ui.dp(this, 10), Ui.dp(this, 9), Ui.dp(this, 10), Ui.dp(this, 9));

        TextView title = Ui.bold(this,
                Community.enabled() ? "当前线路：HoYoLab" : "当前线路：米游社国服", 14,
                Community.enabled() ? Ui.ACCENT : Ui.TEXT);
        card.addView(title);
        TextView line = Ui.text(this, statusText(), 10, Ui.SUB);
        line.setLineSpacing(0, 1.3f);
        line.setPadding(0, Ui.dp(this, 5), 0, 0);
        card.addView(line);
        return card;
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
        head.addView(Ui.bold(this, "HoYoLab 扩展包 1.0", 12, Ui.TEXT),
                Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        head.addView(Ui.text(this, "APK · " + sizeLabel(EXT_APK_SIZE), 9, Ui.SUB));
        card.addView(head);

        TextView sub = Ui.text(this, Community.installed()
                ? "已安装 · v" + Community.versionName() + " · 可重新下载覆盖安装"
                : "按需下载 · 下载后校验大小与 SHA-256", 8, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 4));
        card.addView(sub);

        File f = apkFile();
        boolean downloaded = f.isFile() && f.length() == EXT_APK_SIZE;
        downloadState = Ui.text(this, downloaded
                ? "安装包已下载 · " + sizeLabel(f.length())
                : "安装包未下载", 8, downloaded ? Ui.GREEN : Ui.SUB);
        downloadState.setPadding(0, 0, 0, Ui.dp(this, 4));
        card.addView(downloadState);

        LinearLayout sources = Ui.row(this);
        TextView doubao = sourceButton("豆包源", Ui.ACCENT);
        doubao.setOnClickListener(v -> startDownload());
        sources.addView(doubao, Ui.lp(0, Ui.dp(this, 32), 1));
        card.addView(sources);

        if (downloaded) {
            if (!Community.installed()) {
                actionIn(card, "安装已下载扩展包", "使用系统安装器安装", Ui.GREEN,
                        v -> installApk(apkFile()));
            }
            actionIn(card, "删除已下载安装包", "只删除 APK，不影响已安装的扩展", Ui.RED,
                    v -> confirmDeletePack());
        }
        return card;
    }

    private TextView sourceButton(String label, int color) {
        TextView t = Ui.text(this, label, 10, color);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 9, this));
        return t;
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

    private String statusText() {
        if (!Community.installed()) {
            return "扩展包未安装。\n主应用保持米游社国服，不加载 HoYoLab 的任何域名或签名。";
        }
        return "扩展包已安装" + (Community.versionName().isEmpty() ? "" : " · v" + Community.versionName())
                + "\n切换后首页、论坛、帖子、搜索与个人主页使用 HoYoLab 接口；国服账号数据保留在本机。";
    }

    private void startDownload() {
        if (busy) {
            Ui.toast(this, "扩展包正在下载，请稍候");
            return;
        }
        busy = true;
        status.setText("正在从豆包源下载 HoYoLab 扩展包…");

        new Thread(() -> {
            Throwable error = null;
            File dir = new File(getFilesDir(), "ext");
            File tmp = new File(dir, "download.tmp");
            File out = new File(dir, EXT_APK_NAME);
            try {
                if (!dir.exists() && !dir.mkdirs()) throw new RuntimeException("无法创建扩展包目录");
                if (tmp.exists() && !tmp.delete()) throw new RuntimeException("无法清理旧临时文件");
                downloadTo(EXT_APK_URL, tmp);
                PackageInfo pi = getPackageManager().getPackageArchiveInfo(tmp.getAbsolutePath(), 0);
                if (pi == null || !Community.EXT_PACKAGE.equals(pi.packageName)) {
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
                    Ui.toast(HoyolabActivity.this, "下载失败：" + msg);
                    return;
                }
                if (downloadState != null) {
                    downloadState.setText("安装包已下载 · " + sizeLabel(EXT_APK_SIZE));
                    downloadState.setTextColor(Ui.GREEN);
                }
                status.setText("下载完成，正在打开系统安装器");
                Ui.toast(HoyolabActivity.this, "扩展包下载完成");
                installApk(apkFile());
            });
        }, "hoyolab-ext-download").start();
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
            conn.setRequestProperty("User-Agent", "MiyousheWatch/2.1.48");
            int code = conn.getResponseCode();
            if (code != HttpURLConnection.HTTP_OK) {
                throw new RuntimeException("服务器返回 HTTP " + code);
            }
            in = conn.getInputStream();
            os = new FileOutputStream(out);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[16384];
            long total = 0;
            long lastUi = 0;
            int n;
            while ((n = in.read(buf)) > 0) {
                os.write(buf, 0, n);
                digest.update(buf, 0, n);
                total += n;
                long now = System.currentTimeMillis();
                if (now - lastUi >= 300) {
                    lastUi = now;
                    final int pct = EXT_APK_SIZE <= 0 ? 0
                            : (int) Math.min(99, total * 100 / EXT_APK_SIZE);
                    setStatus("正在下载 HoYoLab 扩展包 " + pct + "%");
                }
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

    private void setStatus(final String text) {
        runOnUiThread(() -> {
            if (alive && status != null) status.setText(text);
        });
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
                i.setClipData(ClipData.newRawUri("HoYoLab 扩展包", uri));
                i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            }
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            Ui.toast(this, "打开安装器失败：" + (e.getMessage() == null ? e.toString() : e.getMessage()));
        }
    }

    private void confirmDeletePack() {
        if (busy) {
            Ui.toast(this, "扩展包正在下载，请稍候");
            return;
        }
        Lang.builder(this)
                .setTitle("删除安装包")
                .setMessage("只删除本机下载的扩展 APK，不影响已经安装的 HoYoLab 扩展。")
                .setPositiveButton("删除", (d, w) -> deletePack())
                .setNegativeButton("取消", null)
                .show();
    }

    private void deletePack() {
        File f = apkFile();
        if (!f.isFile() || f.delete()) {
            if (downloadState != null) {
                downloadState.setText("安装包未下载");
                downloadState.setTextColor(Ui.SUB);
            }
            Ui.toast(this, "已删除安装包");
            render();
            return;
        }
        Ui.toast(this, "删除失败：文件无法删除");
    }

    private void toggle() {
        boolean target = !Community.enabled();
        if (!Community.setEnabled(this, target)) {
            Ui.toast(this, "扩展包未安装或签名不一致");
            return;
        }
        Ui.toast(this, target ? "已切换到 HoYoLab，请导入国际服 Cookie" : "已切回米游社国服");
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
        finish();
    }

    private void uninstallExtension() {
        try {
            startActivity(new Intent(Intent.ACTION_DELETE,
                    Uri.parse("package:" + Community.EXT_PACKAGE)));
        } catch (Exception e) {
            Ui.toast(this, "无法打开卸载页面：" + (e.getMessage() == null ? e.toString() : e.getMessage()));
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
