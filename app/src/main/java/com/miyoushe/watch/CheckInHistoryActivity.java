package com.miyoushe.watch;

import android.app.Activity;
import android.app.Dialog;
import android.content.ClipData;
import android.content.Intent;
import android.content.ClipboardManager;
import android.content.Context;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 签到记录：手动方案、签到工具和定时任务的结果都会留在这里。 */
public class CheckInHistoryActivity extends Activity {
    private LinearLayout listBox;
    private TextView count;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "签到记录", "清空", v -> confirmClear()));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 14));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout headRow = Ui.row(this);
        headRow.setGravity(Gravity.CENTER_VERTICAL);
        headRow.setPadding(0, 0, 0, Ui.dp(this, 6));
        count = Ui.text(this, "", 9, Ui.SUB);
        headRow.addView(count, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView export = Ui.text(this, "导出全部", 9, Ui.ACCENT);
        export.setPadding(Ui.dp(this, 6), Ui.dp(this, 3), Ui.dp(this, 2), Ui.dp(this, 3));
        export.setOnClickListener(v -> shareAll());
        headRow.addView(export);
        content.addView(headRow);
        listBox = Ui.col(this);
        content.addView(listBox);
        render();
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    private void render() {
        listBox.removeAllViews();
        List<CheckInHistory.Entry> items = CheckInHistory.list();
        count.setText(items.isEmpty() ? "还没有签到记录" : "最近 " + items.size() + " 次 · 仅保存在本机");
        if (items.isEmpty()) {
            listBox.addView(Widgets.hint(this, "执行一次签到方案或定时签到后，这里会留下结果。", "去签到方案",
                    v -> startActivity(new android.content.Intent(this, CheckInPlanActivity.class))));
            return;
        }
        SimpleDateFormat fmt = new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA);
        for (CheckInHistory.Entry e : items) {
            LinearLayout card = Ui.col(this);
            card.setBackground(Ui.round(Ui.CARD, 11, this));
            card.setPadding(Ui.dp(this, 9), Ui.dp(this, 7), Ui.dp(this, 9), Ui.dp(this, 7));
            LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 6);
            listBox.addView(card, lp);

            LinearLayout head = Ui.row(this);
            head.setGravity(Gravity.CENTER_VERTICAL);
            TextView time = Ui.bold(this, fmt.format(new Date(e.time)), 11, Ui.TEXT);
            head.addView(time, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            TextView stats = Ui.text(this, "成功 " + e.success + " · 失败 " + e.failed
                    + (e.verify > 0 ? " · 极验 " + e.verify : ""), 9,
                    e.failed > 0 ? Ui.GOLD : Ui.GREEN);
            head.addView(stats);
            card.addView(head);

            TextView preview = Ui.text(this, firstLines(e.summary, 3), 9, Ui.SUB);
            preview.setPadding(0, Ui.dp(this, 3), 0, 0);
            preview.setMaxLines(4);
            card.addView(preview);
            card.setOnClickListener(v -> showDetail(e));
        }
    }

    private void showDetail(CheckInHistory.Entry e) {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout panel = Ui.col(this);
        panel.setBackground(Ui.round(Ui.CARD, 14, this));
        panel.setPadding(Ui.dp(this, 10), Ui.dp(this, 9), Ui.dp(this, 10), Ui.dp(this, 8));
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        panel.addView(Ui.bold(this, "签到记录 · " + fmt.format(new Date(e.time)), 11, Ui.TEXT));
        TextView sub = Ui.text(this, "成功 " + e.success + " · 失败 " + e.failed
                + (e.verify > 0 ? " · 极验 " + e.verify : ""), 9, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 5));
        panel.addView(sub);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        TextView body = Ui.text(this, e.summary.isEmpty() ? "无详细内容" : e.summary, 9, Ui.TEXT);
        body.setLineSpacing(0, 1.3f);
        scroll.addView(body);
        panel.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 190)));

        LinearLayout actions = Ui.row(this);
        actions.setPadding(0, Ui.dp(this, 7), 0, 0);
        TextView copy = Ui.text(this, "复制", 10, Ui.SUB);
        copy.setGravity(Gravity.CENTER);
        copy.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 8, this));
        copy.setOnClickListener(v -> {
            copyAll(fmt.format(new Date(e.time)) + "\n" + e.summary);
            Ui.toast(this, "签到记录已复制");
        });
        actions.addView(copy, Ui.lp(0, Ui.dp(this, 34), 1));
        TextView close = Ui.text(this, "关闭", 10, Ui.ACCENT);
        close.setGravity(Gravity.CENTER);
        close.setBackground(Ui.stroke(Ui.CARD2, Ui.ACCENT, 8, this));
        close.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams clp = Ui.lp(0, Ui.dp(this, 34), 1);
        clp.leftMargin = Ui.dp(this, 6);
        actions.addView(close, clp);
        panel.addView(actions);
        dialog.setContentView(panel);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(Ui.dp(this, 224), WindowManager.LayoutParams.WRAP_CONTENT);
        }
    }

    private void shareAll() {
        String text = CheckInHistory.exportText();
        if (text.isEmpty()) {
            Ui.toast(this, "还没有签到记录");
            return;
        }
        try {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_SUBJECT, "米游社手表版签到记录");
            send.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(send, "导出签到记录"));
        } catch (Exception e) {
            copyAll(text);
            Ui.toast(this, "没有可用的分享应用，已复制到剪贴板");
        }
    }

    private void copyAll(String text) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("签到记录", text));
        } catch (Exception ignored) {
        }
    }

    private void confirmClear() {
        Lang.builder(this).setTitle("清空签到记录")
                .setMessage("只删除本机记录，不影响签到结果。")
                .setPositiveButton("清空", (d, w) -> {
                    CheckInHistory.clear();
                    render();
                    Ui.toast(this, "已清空签到记录");
                })
                .setNegativeButton("取消", null).show();
    }

    private static String firstLines(String s, int n) {
        if (s == null || s.isEmpty()) return "无详细内容";
        String[] lines = s.split("\n");
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < lines.length && i < n; i++) {
            if (sb.length() > 0) sb.append('\n');
            sb.append(lines[i]);
        }
        if (lines.length > n) sb.append("\n…");
        return sb.toString();
    }
}
