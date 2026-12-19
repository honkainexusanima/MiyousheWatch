package com.miyoushe.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.FileInputStream;

/** 字体：导入 TTF/OTF 并全局应用，可一键恢复系统字体。 */
public class FontActivity extends Activity {
    private static final int REQ_FONT = 1001;
    private TextView preview;
    private TextView current;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Auth.setVenus(false);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "字体", null, null));

        LinearLayout card = Ui.col(this);
        card.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        card.setBackground(Ui.round(Ui.CARD, 14, this));
        LinearLayout.LayoutParams clp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.setMargins(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), 0);
        root.addView(card, clp);

        current = Ui.text(this, "当前字体：" + FontManager.name(), 12, Ui.SUB);
        card.addView(current);

        preview = Ui.text(this, "米游社手表版\n原神 · 星穹铁道 · 绝区零\n1234567890 ABC abc", 20, Ui.TEXT);
        preview.setGravity(Gravity.CENTER);
        preview.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 10));
        card.addView(preview, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 2));
        TextView imp = action("导入 TTF / OTF", Ui.ACCENT);
        imp.setOnClickListener(v -> pickFont());
        bar.addView(imp, Ui.lp(0, Ui.dp(this, 40), 1));
        View gap = new View(this);
        bar.addView(gap, Ui.lp(Ui.dp(this, 8), 1));
        TextView reset = action("恢复系统字体", Ui.SUB);
        reset.setOnClickListener(v -> resetFont());
        bar.addView(reset, Ui.lp(0, Ui.dp(this, 40), 1));
        root.addView(bar);

        TextView online = action("在线字体库 · " + FontCatalog.ITEMS.length + " 款", Ui.ACCENT);
        online.setOnClickListener(v -> startActivity(new Intent(this, FontDownloadActivity.class)));
        LinearLayout.LayoutParams olp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38));
        olp.setMargins(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), 0);
        root.addView(online, olp);

        TextView tip = Ui.text(this, "字体文件不预置在安装包中，可在线选择豆包或 GitHub 源下载；导入后立即应用到正文、标题、按钮和输入框。部分系统弹窗由系统绘制，字体可能保持默认。", 9, Ui.SUB);
        tip.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 6));
        root.addView(tip);
        setContentView(root);

        if (FontManager.typeface() != null) preview.setTypeface(FontManager.typeface());
        FontManager.attach(this);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (current != null) current.setText("当前字体：" + FontManager.name());
    }

    private TextView action(String label, int color) {
        TextView t = Ui.text(this, label, 11, color);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 10, this));
        return t;
    }

    private void pickFont() {
        try {
            Intent i = new Intent(Intent.ACTION_GET_CONTENT);
            i.setType("*/*");
            i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{
                    "font/ttf", "font/otf", "application/x-font-ttf",
                    "application/x-font-otf", "application/octet-stream"
            });
            startActivityForResult(Intent.createChooser(i, "选择字体文件"), REQ_FONT);
        } catch (Throwable e) {
            Ui.toast(this, "无法打开文件选择器");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_FONT || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        String label = displayName(uri);
        current.setText("正在导入…");
        new Thread(() -> {
            String err = null;
            try {
                File dir = new File(getFilesDir(), "font");
                if (!dir.exists()) dir.mkdirs();
                File tmp = new File(dir, "import.tmp");
                File out = new File(dir, "custom.ttf");
                copy(uri, tmp);
                if (!isFont(tmp)) throw new RuntimeException("不是有效的 TTF/OTF 字体");
                Typeface tf = Typeface.createFromFile(tmp);
                if (tf == null) throw new RuntimeException("字体无法解析");
                if (out.exists()) out.delete();
                if (!tmp.renameTo(out)) throw new RuntimeException("保存字体失败");
                Prefs.set("font_path", out.getAbsolutePath());
                Prefs.set("font_name", label);
                FontManager.clearCache();
            } catch (Throwable e) {
                err = e.getMessage() == null ? "字体文件无效或格式不支持" : e.getMessage();
            }
            final String e2 = err;
            runOnUiThread(() -> {
                if (e2 != null) {
                    current.setText("当前字体：" + FontManager.name());
                    Ui.toast(FontActivity.this, "导入失败：" + e2);
                } else {
                    current.setText("当前字体：" + FontManager.name());
                    FontManager.attach(FontActivity.this);
                    if (FontManager.typeface() != null) preview.setTypeface(FontManager.typeface());
                    Ui.toast(FontActivity.this, "已应用，返回后全局生效");
                }
            });
        }).start();
    }

    private void copy(Uri uri, File out) throws Exception {
        InputStream in = null;
        FileOutputStream os = null;
        try {
            in = getContentResolver().openInputStream(uri);
            if (in == null) throw new RuntimeException("无法读取字体文件");
            os = new FileOutputStream(out);
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) os.write(buf, 0, n);
            os.flush();
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
            try { if (os != null) os.close(); } catch (Throwable ignored) {}
        }
    }

    private static boolean isFont(File f) {
        if (!f.isFile() || f.length() < 64 || f.length() > 40L * 1024 * 1024) return false;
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

    private String displayName(Uri uri) {
        Cursor c = null;
        try {
            c = getContentResolver().query(uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null);
            if (c != null && c.moveToFirst()) {
                String n = c.getString(0);
                if (n != null && !n.trim().isEmpty()) return n.trim();
            }
        } catch (Throwable ignored) {
        } finally {
            try { if (c != null) c.close(); } catch (Throwable ignored) {}
        }
        return "自定义字体";
    }

    private void resetFont() {
        if (FontManager.path().isEmpty()) {
            Ui.toast(this, "当前已是系统字体");
            return;
        }
        Lang.builder(this)
                .setTitle("恢复系统字体")
                .setMessage("删除已导入的字体，并恢复系统默认字体。")
                .setPositiveButton("恢复", (d, w) -> {
                    try {
                        File f = new File(FontManager.path());
                        if (f.isFile()) f.delete();
                    } catch (Throwable ignored) {}
                    Prefs.set("font_path", "");
                    Prefs.set("font_name", "");
                    FontManager.clearCache();
                    recreate();
                })
                .setNegativeButton("取消", null)
                .show();
    }
}
