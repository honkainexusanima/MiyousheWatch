package com.miyoushe.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.qrcode.QRCodeWriter;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

/** 游戏中心：米哈游全量游戏、预约、安装包下载、复制链接与二维码。 */
public class GameCenterActivity extends Activity {
    private static final int FILTER_ALL = 0;
    private static final int FILTER_RESERVE = 1;
    private static final int FILTER_ONLINE = 2;

    private final List<Model.Game> games = new ArrayList<>();
    private LinearLayout listBox;
    private LinearLayout filterRow;
    private TextView summary;
    private boolean loading;
    private int filter = FILTER_ALL;
    private DownloadManager downloadManager;
    private long downloadId = -1;
    private String downloadName = "";

    private final BroadcastReceiver downloadReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || !DownloadManager.ACTION_DOWNLOAD_COMPLETE.equals(intent.getAction())) return;
            long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
            if (id != downloadId) return;
            installDownloaded(id);
        }
    };

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        downloadManager = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "游戏中心", "刷新", v -> load()));

        LinearLayout head = Ui.col(this);
        head.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 4));
        summary = Ui.text(this, "正在读取米哈游游戏…", 9, Ui.SUB);
        head.addView(summary);

        filterRow = Ui.row(this);
        filterRow.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 3));
        head.addView(filterRow);

        head.addView(Widgets.section(this, "全部游戏", "一键预约全部", v -> reserveAll()));
        root.addView(head);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        listBox = Ui.col(this);
        listBox.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 16));
        scroll.addView(listBox);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }

        IntentFilter f = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(downloadReceiver, f, Context.RECEIVER_EXPORTED);
        } else {
            registerReceiver(downloadReceiver, f);
        }
        load();
    }

    private void load() {
        if (loading) return;
        loading = true;
        listBox.removeAllViews();
        listBox.addView(Widgets.loading(this, "读取游戏列表…"));
        summary.setText("正在读取米哈游游戏…");
        Ui.bg(() -> {
            try {
                List<Model.Game> data = Api.games();
                Ui.ui(() -> {
                    loading = false;
                    games.clear();
                    games.addAll(data);
                    render();
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    loading = false;
                    games.clear();
                    listBox.removeAllViews();
                    listBox.addView(Widgets.hint(this, "游戏列表读取失败：" + shortMsg(e), "重试", v -> load()));
                });
            }
        });
    }

    private void render() {
        int reserveCount = 0;
        for (Model.Game g : games) if (canReserve(g)) reserveCount++;
        summary.setText(games.isEmpty()
                ? "暂无游戏数据"
                : "共 " + games.size() + " 款 · " + reserveCount + " 款可预约");

        filterRow.removeAllViews();
        addFilter("全部 " + games.size(), FILTER_ALL);
        addFilter("可预约 " + reserveCount, FILTER_RESERVE);
        addFilter("已上线 " + (games.size() - reserveCount), FILTER_ONLINE);

        listBox.removeAllViews();
        int shown = 0;
        for (Model.Game g : games) {
            boolean wantReserve = filter == FILTER_RESERVE && canReserve(g);
            boolean wantOnline = filter == FILTER_ONLINE && !canReserve(g);
            if (filter != FILTER_ALL && !wantReserve && !wantOnline) continue;
            listBox.addView(gameCard(g));
            shown++;
        }
        if (shown == 0) {
            listBox.addView(Widgets.hint(this, filter == FILTER_RESERVE ? "当前没有可预约游戏" : "没有匹配的游戏",
                    "查看全部", v -> {
                        filter = FILTER_ALL;
                        render();
                    }));
        }
    }

    private void addFilter(String label, int value) {
        TextView chip = Ui.chip(this, label);
        Ui.textSize(chip, 9);
        chip.setPadding(Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5), Ui.dp(this, 5));
        Ui.selectChip(chip, filter == value, this);
        LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(this, 32), 1);
        lp.rightMargin = value == FILTER_ONLINE ? 0 : Ui.dp(this, 5);
        chip.setLayoutParams(lp);
        chip.setOnClickListener(v -> {
            filter = value;
            render();
        });
        filterRow.addView(chip);
    }

    private View gameCard(Model.Game g) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.round(Ui.CARD, 13, this));
        card.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        LinearLayout.LayoutParams clp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = Ui.dp(this, 8);
        card.setLayoutParams(clp);

        LinearLayout top = Ui.row(this);
        ImageView icon = new ImageView(this);
        icon.setScaleType(ImageView.ScaleType.CENTER_CROP);
        icon.setBackground(Ui.round(Ui.CARD2, 10, this));
        top.addView(icon, Ui.lp(Ui.dp(this, 38), Ui.dp(this, 38)));
        ImageLoader.load(g.icon, icon, Ui.dp(this, 38));

        LinearLayout info = Ui.col(this);
        LinearLayout.LayoutParams ilp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        ilp.leftMargin = Ui.dp(this, 8);
        TextView name = Ui.bold(this, g.name, 13, Ui.TEXT);
        name.setMaxLines(1);
        name.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(name);
        String size = formatSize(g.pkgSize);
        TextView status = Ui.text(this, statusText(g) + (size.isEmpty() ? "" : " · " + size), 9,
                canReserve(g) ? Ui.ACCENT : Ui.SUB);
        status.setPadding(0, Ui.dp(this, 2), 0, 0);
        info.addView(status);
        top.addView(info, ilp);

        TextView tag = Ui.text(this, g.status.equals("Processing") ? "预约" : "下载", 9, Ui.SUB);
        tag.setGravity(Gravity.CENTER);
        tag.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 7, this));
        tag.setPadding(Ui.dp(this, 5), Ui.dp(this, 2), Ui.dp(this, 5), Ui.dp(this, 2));
        top.addView(tag);
        card.addView(top);

        if (!g.desc.isEmpty()) {
            TextView desc = Ui.text(this, g.desc, 10, Ui.SUB);
            desc.setMaxLines(2);
            desc.setEllipsize(TextUtils.TruncateAt.END);
            desc.setPadding(0, Ui.dp(this, 5), 0, 0);
            card.addView(desc);
        }

        LinearLayout actions = Ui.row(this);
        actions.setPadding(0, Ui.dp(this, 7), 0, 0);
        addAction(actions, canReserve(g) ? (g.reserved ? "已预约" : "预约") : "已上线",
                canReserve(g) && !g.reserved, Ui.ACCENT, v -> reserve(g));
        addAction(actions, "下载", !g.pkgUrl.isEmpty(), Ui.CARD2, v -> download(g));
        addAction(actions, "复制", true, Ui.CARD2, v -> copyLink(g));
        addAction(actions, "二维码", true, Ui.CARD2, v -> showQr(g));
        card.addView(actions);
        return card;
    }

    private void addAction(LinearLayout row, String label, boolean enabled, int fill, View.OnClickListener click) {
        TextView b = Ui.text(this, label, 9, enabled ? Ui.TEXT : Ui.SUB);
        b.setGravity(Gravity.CENTER);
        b.setSingleLine(true);
        b.setEllipsize(TextUtils.TruncateAt.END);
        b.setPadding(Ui.dp(this, 2), 0, Ui.dp(this, 2), 0);
        b.setBackground(enabled ? Ui.round(fill == Ui.ACCENT ? Ui.ACCENT : Ui.CARD2, 8, this)
                : Ui.stroke(Ui.CARD2, Ui.LINE, 8, this));
        b.setAlpha(enabled ? 1f : 0.5f);
        if (fill == Ui.ACCENT && enabled) b.setTextColor(Color.WHITE);
        LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(this, 28), 1);
        lp.rightMargin = Ui.dp(this, 4);
        b.setLayoutParams(lp);
        if (enabled && click != null) b.setOnClickListener(click);
        row.addView(b);
    }

    private boolean canReserve(Model.Game g) {
        return "Processing".equals(g.status) && !g.reserved;
    }

    private String statusText(Model.Game g) {
        if (g.status.equals("Processing")) return g.reserved ? "已预约" : "可预约";
        if (g.status.equals("Waiting")) return "待上线";
        if (g.status.equals("ReceptionFinished")) return "预约结束";
        if (g.status.equals("Finished")) return "已结束";
        if (g.status.equals("Online") || g.status.equals("Beta")) return "已上线";
        return g.status.isEmpty() ? "已上线" : g.status;
    }

    private void reserve(Model.Game g) {
        if (!canReserve(g)) {
            Ui.toast(this, g.reserved ? "已经预约过了" : "该游戏当前不可预约");
            return;
        }
        if (!Prefs.loggedIn()) {
            Ui.toast(this, "请先登录米游社账号");
            startActivity(new Intent(this, LoginActivity.class));
            return;
        }
        startReserve(g, Prefs.get("game_phone", ""), true);
    }

    /** 先不带手机号试一次；服务端要求手机号时再弹输入框，避免每次预约都先打扰用户。 */
    private void startReserve(Model.Game g, String phone, boolean promptPhone) {
        Ui.toast(this, "正在预约 " + g.name + "…");
        Ui.bg(() -> {
            try {
                Api.reserveGame(g, phone);
                if (!phone.isEmpty()) Prefs.set("game_phone", phone.trim());
                Ui.ui(() -> {
                    Ui.toast(GameCenterActivity.this, "预约成功：" + g.name);
                    render();
                });
            } catch (Api.ApiException e) {
                String msg = shortMsg(e);
                Ui.ui(() -> {
                    if (promptPhone && (msg.contains("手机") || msg.contains("电话") || msg.toLowerCase().contains("phone"))) {
                        askPhone(g, msg);
                    } else {
                        Ui.toast(GameCenterActivity.this, "预约失败：" + msg);
                    }
                });
            } catch (Exception e) {
                Ui.ui(() -> Ui.toast(GameCenterActivity.this, "预约失败：" + shortMsg(e)));
            }
        });
    }

    private void askPhone(Model.Game g, String reason) {
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), 0);
        TextView tip = Ui.text(this, reason.isEmpty() ? "该预约需要手机号" : reason, 9, Ui.SUB);
        box.addView(tip);
        EditText input = new EditText(this);
        input.setHint("手机号");
        input.setText(Prefs.get("game_phone", ""));
        input.setInputType(InputType.TYPE_CLASS_PHONE);
        Ui.textSize(input, 11);
        input.setSingleLine(true);
        box.addView(input, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 42)));
        AlertDialog d = Lang.builder(this)
                .setTitle("预约 " + g.name)
                .setView(box)
                .setPositiveButton("提交", null)
                .setNegativeButton("取消", null)
                .create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String phone = input.getText() == null ? "" : input.getText().toString().trim();
            if (phone.length() < 6) {
                Ui.toast(this, "请输入有效手机号");
                return;
            }
            d.dismiss();
            startReserve(g, phone, false);
        }));
        d.show();
    }

    private void reserveAll() {
        List<Model.Game> targets = new ArrayList<>();
        for (Model.Game g : games) if (canReserve(g)) targets.add(g);
        if (targets.isEmpty()) {
            Ui.toast(this, "没有可预约的游戏");
            return;
        }
        if (!Prefs.loggedIn()) {
            Ui.toast(this, "请先登录米游社账号");
            startActivity(new Intent(this, LoginActivity.class));
            return;
        }
        Ui.toast(this, "开始预约 " + targets.size() + " 款游戏…");
        Ui.bg(() -> {
            int ok = 0;
            String lastError = "";
            for (int i = 0; i < targets.size(); i++) {
                try {
                    Api.reserveGame(targets.get(i), Prefs.get("game_phone", ""));
                    ok++;
                } catch (Exception e) {
                    lastError = shortMsg(e);
                }
                if (i < targets.size() - 1) {
                    try { Thread.sleep(900); } catch (InterruptedException ignored) {}
                }
            }
            final int done = ok;
            final String error = lastError;
            Ui.ui(() -> {
                String msg = "预约完成：成功 " + done + " / " + targets.size();
                if (done < targets.size() && !error.isEmpty()) msg += "，最后错误：" + error;
                Ui.toast(GameCenterActivity.this, msg);
                render();
            });
        });
    }

    private void download(Model.Game g) {
        if (g.pkgUrl.isEmpty()) {
            Ui.toast(this, "暂无安装包，已复制游戏页链接");
            copyText(g.shareUrl, "游戏链接");
            return;
        }
        if (downloadId >= 0) {
            Ui.toast(this, "已有下载任务：" + downloadName);
            return;
        }
        DownloadNotifier.withPermission(this, () -> startDownload(g));
    }

    private void startDownload(Model.Game g) {
        try {
            String file = safeFile(g.pkgFile);
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(g.pkgUrl));
            req.setTitle(g.name + " 安装包");
            req.setDescription("米游社游戏中心下载");
            req.setMimeType("application/vnd.android.package-archive");
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            req.setDestinationInExternalFilesDir(this, Environment.DIRECTORY_DOWNLOADS, file);
            downloadId = downloadManager.enqueue(req);
            downloadName = g.name;
            Ui.toast(this, "开始下载 " + g.name + (g.pkgSize > 0 ? "（" + formatSize(g.pkgSize) + "）" : ""));
        } catch (Exception e) {
            Ui.toast(this, "下载失败：" + shortMsg(e));
        }
    }

    private void installDownloaded(long id) {
        try {
            DownloadManager.Query q = new DownloadManager.Query();
            q.setFilterById(id);
            android.database.Cursor c = downloadManager.query(q);
            if (c != null && c.moveToFirst()) {
                int status = c.getInt(c.getColumnIndex(DownloadManager.COLUMN_STATUS));
                c.close();
                if (status != DownloadManager.STATUS_SUCCESSFUL) {
                    Ui.toast(this, "下载未完成或失败");
                    downloadId = -1;
                    return;
                }
            }
            Uri uri = downloadManager.getUriForDownloadedFile(id);
            if (uri == null) {
                Ui.toast(this, "下载完成，但找不到文件");
                downloadId = -1;
                return;
            }
            downloadId = -1;
            if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                Ui.toast(this, "请允许安装未知应用后，再点一次下载");
                try {
                    startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:" + getPackageName())));
                } catch (Exception ignored) {}
                return;
            }
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(uri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (Exception e) {
            downloadId = -1;
            Ui.toast(this, "下载完成，请到文件管理器安装：" + shortMsg(e));
        }
    }

    private void copyLink(Model.Game g) {
        String link = g.pkgUrl.isEmpty() ? g.shareUrl : g.pkgUrl;
        copyText(link, g.name + (g.pkgUrl.isEmpty() ? " 游戏页" : " 下载链接"));
    }

    private void copyText(String text, String label) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText(label, text));
            Ui.toast(this, "已复制" + label.replace("链接", "") + "链接");
        } catch (Exception e) {
            Ui.toast(this, "复制失败");
        }
    }

    private void showQr(Model.Game g) {
        try {
            int size = Math.min(Ui.dp(this, 196), Ui.screenWidth(this) - Ui.dp(this, 42));
            Bitmap bm = qr(g.shareUrl, Math.max(120, size));
            LinearLayout box = Ui.col(this);
            box.setGravity(Gravity.CENTER_HORIZONTAL);
            box.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), 0);
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setBackgroundColor(Color.WHITE);
            iv.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
            iv.setImageBitmap(bm);
            box.addView(iv, Ui.lp(size, size));
            TextView link = Ui.text(this, g.shareUrl, 8, Ui.SUB);
            link.setGravity(Gravity.CENTER);
            link.setMaxLines(2);
            link.setPadding(0, Ui.dp(this, 4), 0, 0);
            box.addView(link);
            Lang.builder(this)
                    .setTitle(g.name + " · 扫码打开")
                    .setView(box)
                    .setPositiveButton("关闭", null)
                    .show();
        } catch (Exception e) {
            Ui.toast(this, "二维码生成失败：" + shortMsg(e));
        }
    }

    private Bitmap qr(String text, int size) throws Exception {
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        hints.put(EncodeHintType.MARGIN, 1);
        com.google.zxing.common.BitMatrix m = new QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints);
        int w = m.getWidth();
        int h = m.getHeight();
        int[] pixels = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) pixels[y * w + x] = m.get(x, y) ? 0xFF111111 : Color.WHITE;
        }
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        bm.setPixels(pixels, 0, w, 0, 0, w, h);
        return bm;
    }

    private static String formatSize(long bytes) {
        if (bytes <= 0) return "";
        if (bytes >= 1024L * 1024L * 1024L) return String.format("%.1fG", bytes / 1024.0 / 1024.0 / 1024.0);
        if (bytes >= 1024L * 1024L) return String.format("%.0fM", bytes / 1024.0 / 1024.0);
        return String.format("%.0fK", bytes / 1024.0);
    }

    private static String safeFile(String name) {
        String s = name == null || name.trim().isEmpty() ? "game.apk" : name.trim();
        s = s.replaceAll("[^A-Za-z0-9._\\-\\u4e00-\\u9fa5]", "_");
        return s.toLowerCase().endsWith(".apk") ? s : s + ".apk";
    }

    private static String shortMsg(Throwable e) {
        if (e == null) return "未知错误";
        String m = e.getMessage();
        return m == null || m.isEmpty() ? e.getClass().getSimpleName() : m;
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        DownloadNotifier.onPermissionResult(this, requestCode, grantResults);
    }

    @Override
    protected void onDestroy() {
        try { unregisterReceiver(downloadReceiver); } catch (Exception ignored) {}
        super.onDestroy();
    }
}
