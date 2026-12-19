package com.miyoushe.watch;

import android.app.Activity;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/** 在线字体：字体不预置于 APK，用户选择豆包或 GitHub 源后下载并立即应用。 */
public class FontDownloadActivity extends Activity {

    private TextView current;
    private TextView deleteFont;
    private TextView status;
    private TextView compactChip;
    private TextView fullChip;
    private TextView variantNote;
    private boolean compact = true;
    private volatile boolean busy;
    private volatile boolean alive = true;
    private final List<Card> cards = new ArrayList<>();

    private static final class Card {
        final FontCatalog.Item item;
        final TextView size;
        final TextView sub;

        Card(FontCatalog.Item item, TextView size, TextView sub) {
            this.item = item;
            this.size = size;
            this.sub = sub;
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Auth.setVenus(false);

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "在线字体", "←", v -> finish()));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 18));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        TextView title = Ui.bold(this, "在线字体库", 15, Ui.TEXT);
        content.addView(title);

        TextView desc = Ui.text(this, "字体文件不预置在安装包中，按需下载；下载完成立即应用为全局字体。"
                + "豆包源与 GitHub 源内容相同，可任选一个。每款字体提供压缩版和完整版。", 9, Ui.SUB);
        desc.setLineSpacing(0, 1.18f);
        desc.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 6));
        content.addView(desc);

        current = Ui.text(this, "当前字体：" + FontManager.name(), 10, Ui.ACCENT);
        content.addView(current);

        deleteFont = Ui.text(this, "删除已下载字体", 9, Ui.RED);
        deleteFont.setGravity(Gravity.RIGHT);
        deleteFont.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 2));
        deleteFont.setVisibility(FontManager.path().isEmpty() ? View.GONE : View.VISIBLE);
        deleteFont.setOnClickListener(v -> confirmDeleteFont());
        content.addView(deleteFont);

        status = Ui.text(this, "选择字体后开始下载", 9, Ui.SUB);
        status.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 6));
        content.addView(status);

        LinearLayout variantRow = Ui.row(this);
        TextView variantLabel = Ui.text(this, "字体版本", 9, Ui.SUB);
        variantRow.addView(variantLabel, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        compactChip = Ui.chip(this, "压缩版");
        Ui.textSize(compactChip, 10);
        compactChip.setOnClickListener(v -> selectVariant(true));
        variantRow.addView(compactChip, Ui.lp(0, Ui.dp(this, 30), 1));
        View variantGap = new View(this);
        variantRow.addView(variantGap, Ui.lp(Ui.dp(this, 5), 1));
        fullChip = Ui.chip(this, "完整版");
        Ui.textSize(fullChip, 10);
        fullChip.setOnClickListener(v -> selectVariant(false));
        variantRow.addView(fullChip, Ui.lp(0, Ui.dp(this, 30), 1));
        content.addView(variantRow);

        variantNote = Ui.text(this, "当前：压缩版 · GB2312 常用字，体积更小", 8, Ui.SUB);
        variantNote.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 5));
        content.addView(variantNote);
        updateVariantChips();

        for (FontCatalog.Item item : FontCatalog.ITEMS) {
            content.addView(fontCard(item));
        }

        TextView tip = Ui.text(this, "压缩版采用 GB2312 常用字，体积更小；完整版包含字体全部字符，兼容生僻字。"
                + "下载会校验文件大小和 SHA-256；下载失败不会覆盖当前字体。", 9, Ui.SUB);
        tip.setPadding(0, Ui.dp(this, 10), 0, 0);
        content.addView(tip);

        setContentView(root);
        FontManager.attach(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (current != null) current.setText("当前字体：" + FontManager.name());
        if (deleteFont != null) deleteFont.setVisibility(FontManager.path().isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void confirmDeleteFont() {
        if (FontManager.path().isEmpty()) {
            Ui.toast(this, "当前已是系统字体");
            return;
        }
        Lang.builder(this)
                .setTitle("删除字体")
                .setMessage("删除后立即恢复系统默认字体。")
                .setPositiveButton("删除", (d, w) -> deleteFontNow())
                .setNegativeButton("取消", null)
                .show();
    }

    private void deleteFontNow() {
        try {
            File f = new File(FontManager.path());
            if (f.isFile() && !f.delete()) throw new RuntimeException("文件无法删除");
        } catch (Throwable e) {
            Ui.toast(this, "删除失败：" + (e.getMessage() == null ? e.toString() : e.getMessage()));
            return;
        }
        Prefs.set("font_path", "");
        Prefs.set("font_name", "");
        FontManager.clearCache();
        Ui.toast(this, "已删除，恢复系统字体");
        recreate();
    }

    @Override
    protected void onDestroy() {
        alive = false;
        super.onDestroy();
    }

    private void selectVariant(boolean useCompact) {
        if (busy) {
            Ui.toast(this, "正在下载字体，完成后再切换版本");
            return;
        }
        compact = useCompact;
        updateVariantChips();
        for (Card card : cards) {
            card.size.setText(FontCatalog.sizeLabel(compact ? card.item.compactSize : card.item.size));
            card.sub.setText(compact ? "TTF · 压缩版 · 下载后自动应用"
                    : "TTF · 完整版 · 下载后自动应用");
        }
        status.setText(compact ? "已选择压缩版，点豆包或 GitHub 源下载"
                : "已选择完整版，点豆包或 GitHub 源下载");
    }

    private void updateVariantChips() {
        if (compactChip != null) Ui.selectChip(compactChip, compact, this);
        if (fullChip != null) Ui.selectChip(fullChip, !compact, this);
        if (variantNote != null) {
            variantNote.setText(compact
                    ? "当前：压缩版 · GB2312 常用字，体积更小"
                    : "当前：完整版 · 全字库，兼容生僻字");
        }
    }

    private View fontCard(final FontCatalog.Item item) {
        LinearLayout card = Ui.col(this);
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        card.setBackground(Ui.round(Ui.CARD, 11, this));

        LinearLayout.LayoutParams clp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 6);
        card.setLayoutParams(clp);

        LinearLayout head = Ui.row(this);
        TextView name = Ui.bold(this, item.name, 12, Ui.TEXT);
        head.addView(name, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView size = Ui.text(this,
                FontCatalog.sizeLabel(compact ? item.compactSize : item.size), 9, Ui.SUB);
        head.addView(size);
        card.addView(head);

        TextView sub = Ui.text(this, compact ? "TTF · 压缩版 · 下载后自动应用"
                : "TTF · 完整版 · 下载后自动应用", 8, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 5));
        card.addView(sub);
        cards.add(new Card(item, size, sub));

        LinearLayout sources = Ui.row(this);
        TextView doubao = sourceButton("豆包源", Ui.ACCENT);
        doubao.setOnClickListener(v -> startDownload(item, false));
        sources.addView(doubao, Ui.lp(0, Ui.dp(this, 32), 1));

        View gap = new View(this);
        sources.addView(gap, Ui.lp(Ui.dp(this, 6), 1));

        TextView github = sourceButton("GitHub 源", Ui.TEXT);
        github.setOnClickListener(v -> startDownload(item, true));
        sources.addView(github, Ui.lp(0, Ui.dp(this, 32), 1));
        card.addView(sources);
        return card;
    }

    private TextView sourceButton(String label, int color) {
        TextView t = Ui.text(this, label, 10, color);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 9, this));
        return t;
    }

    private void startDownload(final FontCatalog.Item item, final boolean github) {
        if (busy) {
            Ui.toast(this, "已有字体正在下载，请稍候");
            return;
        }
        busy = true;
        final boolean useCompact = compact;
        final String variant = useCompact ? "压缩版" : "完整版";
        final String source = github ? "GitHub" : "豆包";
        final String url = github
                ? (useCompact ? item.compactGithubUrl : item.githubUrl)
                : (useCompact ? item.compactDoubaoUrl : item.doubaoUrl);
        final long expectedSize = useCompact ? item.compactSize : item.size;
        final String expectedSha = useCompact ? item.compactSha256 : item.sha256;
        final String appliedName = item.name + "（" + variant + "）";
        setStatus("正在从" + source + "下载 " + item.name + " " + variant + "…");

        new Thread(() -> {
            Throwable error = null;
            File dir = new File(getFilesDir(), "font");
            File tmp = new File(dir, "download.tmp");
            File out = new File(dir, "custom.ttf");
            try {
                if (!dir.exists() && !dir.mkdirs()) throw new RuntimeException("无法创建字体目录");
                if (tmp.exists() && !tmp.delete()) throw new RuntimeException("无法清理旧临时文件");
                downloadTo(url, tmp, item, expectedSize, expectedSha);
                if (!isFont(tmp)) throw new RuntimeException("下载文件不是有效 TTF/OTF");
                Typeface tf = Typeface.createFromFile(tmp);
                if (tf == null) throw new RuntimeException("字体无法解析");
                if (out.exists() && !out.delete()) throw new RuntimeException("无法替换旧字体");
                if (!tmp.renameTo(out)) throw new RuntimeException("保存字体失败");
                Prefs.set("font_path", out.getAbsolutePath());
                Prefs.set("font_name", appliedName);
                FontManager.clearCache();
            } catch (Throwable e) {
                error = e;
                try { if (tmp.isFile()) tmp.delete(); } catch (Throwable ignored) {}
            }

            final Throwable failed = error;
            runOnUiThread(() -> {
                busy = false;
                if (!alive) return;
                if (failed != null) {
                    String msg = failed.getMessage();
                    if (msg == null || msg.trim().isEmpty()) msg = failed.toString();
                    status.setText("下载失败：" + msg);
                    Ui.toast(FontDownloadActivity.this, "下载失败：" + msg);
                    return;
                }
                current.setText("当前字体：" + FontManager.name());
                if (deleteFont != null) deleteFont.setVisibility(View.VISIBLE);
                status.setText("已应用：" + appliedName);
                FontManager.attach(FontDownloadActivity.this);
                Ui.toast(FontDownloadActivity.this, "已下载并应用：" + appliedName);
            });
        }, "font-download").start();
    }

    private void downloadTo(String url, File out, FontCatalog.Item item,
                            long expectedSize, String expectedSha) throws Exception {
        HttpURLConnection conn = null;
        InputStream in = null;
        FileOutputStream os = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", "MiyousheWatch/2.1.46");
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
                    final int pct = expectedSize <= 0 ? 0
                            : (int) Math.min(99, total * 100 / expectedSize);
                    setStatus("正在下载 " + item.name + " " + pct + "%");
                }
            }
            os.flush();
            if (total != expectedSize) {
                throw new RuntimeException("文件大小不符：收到 " + total + "，应为 " + expectedSize);
            }
            String actual = hex(digest.digest());
            if (!actual.equalsIgnoreCase(expectedSha)) {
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

    private static String hex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }

    private static boolean isFont(File f) {
        if (f == null || !f.isFile() || f.length() < 64 || f.length() > 40L * 1024L * 1024L) return false;
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            byte[] h = new byte[4];
            if (in.read(h) != 4) return false;
            String s = new String(h, "ISO-8859-1");
            return "OTTO".equals(s) || "ttcf".equals(s) || "true".equals(s) || "typ1".equals(s)
                    || (h[0] == 0 && h[1] == 1 && h[2] == 0 && h[3] == 0);
        } catch (Throwable e) {
            return false;
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
        }
    }
}
