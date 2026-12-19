package com.miyoushe.watch;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.List;

/** 在线语言：语言包不预置，选择豆包或 GitHub 源下载，校验后立即切换。 */
public class LanguageDownloadActivity extends Activity {

    private TextView current;
    private TextView status;
    private volatile boolean busy;
    private volatile boolean alive = true;
    private final List<Card> cards = new ArrayList<>();

    private static final class Card {
        final LanguageCatalog.Item item;
        final TextView state;
        final TextView size;
        final TextView delete;

        Card(LanguageCatalog.Item item, TextView state, TextView size, TextView delete) {
            this.item = item;
            this.state = state;
            this.size = size;
            this.delete = delete;
        }
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Auth.setVenus(false);

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "在线语言", "←", v -> finish()));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 18));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        content.addView(Ui.bold(this, "在线语言包", 15, Ui.TEXT));
        TextView desc = Ui.text(this, "语言包不预置在安装包中，按需下载；下载完成立即切换为界面语言。"
                + "豆包源与 GitHub 源内容相同，可任选一个。", 9, Ui.SUB);
        desc.setLineSpacing(0, 1.18f);
        desc.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 6));
        content.addView(desc);

        current = Ui.text(this, "当前语言：" + Lang.name(), 10, Ui.ACCENT);
        content.addView(current);

        status = Ui.text(this, "选择语言包后开始下载", 9, Ui.SUB);
        status.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 6));
        content.addView(status);

        for (LanguageCatalog.Item item : LanguageCatalog.ITEMS) content.addView(languageCard(item));

        TextView tip = Ui.text(this, "语言包为 JSON 文本，切换语言不会清理账号、Cookie、字体或其他设置。"
                + "下载会校验文件大小和 SHA-256；下载失败不会覆盖当前语言。", 9, Ui.SUB);
        tip.setPadding(0, Ui.dp(this, 10), 0, 0);
        content.addView(tip);

        setContentView(root);
    }

    @Override
    protected void onDestroy() {
        alive = false;
        super.onDestroy();
    }

    private View languageCard(final LanguageCatalog.Item item) {
        LinearLayout card = Ui.col(this);
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        card.setBackground(Ui.round(Ui.CARD, 11, this));
        LinearLayout.LayoutParams clp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 6);
        card.setLayoutParams(clp);

        LinearLayout head = Ui.row(this);
        head.addView(Ui.bold(this, item.name, 13, Ui.TEXT), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView size = Ui.text(this, LanguageCatalog.sizeLabel(item.size), 9, Ui.SUB);
        head.addView(size);
        card.addView(head);

        boolean same = item.code.equals(Lang.code());
        TextView state = Ui.text(this, same ? "当前使用 · 可重新下载更新" : "JSON 语言包 · 下载后立即切换",
                8, same ? Ui.GREEN : Ui.SUB);
        state.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 5));
        card.addView(state);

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

        TextView del = Ui.text(this, "删除语言包", 9, Ui.RED);
        del.setGravity(Gravity.CENTER);
        del.setBackground(Ui.stroke(Ui.CARD2, Ui.RED, 9, this));
        del.setVisibility(downloaded(item) ? View.VISIBLE : View.GONE);
        del.setOnClickListener(v -> confirmDelete(item));
        LinearLayout.LayoutParams dlp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 30));
        dlp.topMargin = Ui.dp(this, 5);
        card.addView(del, dlp);
        cards.add(new Card(item, state, size, del));
        return card;
    }

    private boolean downloaded(LanguageCatalog.Item item) {
        return new File(new File(getFilesDir(), "lang"), item.code + ".json").isFile();
    }

    private void refreshCards() {
        if (current != null) current.setText("当前语言：" + Lang.name());
        if (cards.isEmpty()) return;
        for (Card card : cards) {
            boolean same = card.item.code.equals(Lang.code());
            card.state.setText(same ? "当前使用 · 可重新下载更新" : "JSON 语言包 · 下载后立即切换");
            card.state.setTextColor(same ? Ui.GREEN : Ui.SUB);
            card.delete.setVisibility(downloaded(card.item) ? View.VISIBLE : View.GONE);
        }
    }

    private void confirmDelete(final LanguageCatalog.Item item) {
        if (busy) {
            Ui.toast(this, "已有语言包正在下载，请稍候");
            return;
        }
        final boolean current = item.code.equals(Lang.code());
        Lang.builder(this)
                .setTitle("删除语言包")
                .setMessage(current ? "当前正在使用，删除后切回简体中文并重启。"
                        : "删除后释放手表存储。")
                .setPositiveButton("删除", (d, w) -> deletePack(item, current))
                .setNegativeButton("取消", null)
                .show();
    }

    private void deletePack(LanguageCatalog.Item item, boolean current) {
        File f = new File(new File(getFilesDir(), "lang"), item.code + ".json");
        if (f.isFile() && !f.delete()) {
            Ui.toast(this, "删除失败：文件无法删除");
            return;
        }
        if (current) {
            Lang.use(this, "zh", "简体中文");
            Lang.restartApp(this);
            return;
        }
        refreshCards();
        Ui.toast(this, "已删除语言包");
    }

    private TextView sourceButton(String label, int color) {
        TextView t = Ui.text(this, label, 10, color);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 9, this));
        return t;
    }

    private void startDownload(final LanguageCatalog.Item item, final boolean github) {
        if (busy) {
            Ui.toast(this, "已有语言包正在下载，请稍候");
            return;
        }
        if (item.size <= 0 || item.sha256.isEmpty() || (github ? item.githubUrl : item.doubaoUrl).isEmpty()) {
            Ui.toast(this, "语言包地址尚未配置");
            return;
        }
        busy = true;
        final String source = github ? "GitHub" : "豆包";
        final String url = github ? item.githubUrl : item.doubaoUrl;
        final String expectedSha = item.sha256;
        setStatus(Lang.tr("正在下载") + " " + item.name + " · " + Lang.tr(source));

        new Thread(() -> {
            Throwable error = null;
            File dir = new File(getFilesDir(), "lang");
            File tmp = new File(dir, "download.tmp");
            File out = new File(dir, item.code + ".json");
            try {
                if (!dir.exists() && !dir.mkdirs()) throw new RuntimeException("无法创建语言目录");
                if (tmp.exists() && !tmp.delete()) throw new RuntimeException("无法清理旧临时文件");
                downloadTo(url, tmp, item, expectedSha);
                JSONObject root = new JSONObject(read(tmp));
                if (!item.code.equals(root.optString("code", ""))) {
                    throw new RuntimeException("语言包编码不符");
                }
                JSONObject strings = root.optJSONObject("strings");
                if (strings == null || strings.length() == 0) throw new RuntimeException("语言包内容为空");
                if (out.exists() && !out.delete()) throw new RuntimeException("无法替换旧语言包");
                if (!tmp.renameTo(out)) throw new RuntimeException("保存语言包失败");
                Prefs.set("lang_code", item.code);
                Prefs.set("lang_name", item.name);
                Lang.use(LanguageDownloadActivity.this, item.code, item.name);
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
                    Ui.toast(LanguageDownloadActivity.this, "下载失败：" + msg);
                    return;
                }
                refreshCards();
                status.setText("已下载并切换：" + item.name);
                Ui.toast(LanguageDownloadActivity.this, "已下载并切换：" + item.name);
                Lang.restartApp(LanguageDownloadActivity.this);
            });
        }, "language-download").start();
    }

    private void downloadTo(String url, File out, LanguageCatalog.Item item, String expectedSha) throws Exception {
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
            if (code != HttpURLConnection.HTTP_OK) throw new RuntimeException("服务器返回 HTTP " + code);
            in = conn.getInputStream();
            os = new FileOutputStream(out);
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[8192];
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
                    final int pct = item.size <= 0 ? 0 : (int) Math.min(99, total * 100 / item.size);
                    setStatus("正在下载 " + item.name + " " + pct + "%");
                }
            }
            os.flush();
            if (total != item.size) {
                throw new RuntimeException("文件大小不符：收到 " + total + "，应为 " + item.size);
            }
            String actual = hex(digest.digest());
            if (!actual.equalsIgnoreCase(expectedSha)) throw new RuntimeException("SHA-256 校验失败");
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

    private static String read(File f) throws Exception {
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int off = 0;
            while (off < buf.length) {
                int n = in.read(buf, off, buf.length - off);
                if (n <= 0) break;
                off += n;
            }
            return new String(buf, 0, off, "UTF-8");
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
        }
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
