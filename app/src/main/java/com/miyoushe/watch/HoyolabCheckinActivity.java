package com.miyoushe.watch;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** HoYoLab 国际服每日签到，独立于国服 Venus 签到。 */
public class HoyolabCheckinActivity extends Activity {
    private static final int RED = 0xFFFF6B6B;

    private final List<Item> items = new ArrayList<>();
    private LinearLayout listBox;
    private TextView runBtn;
    private TextView lastResult;
    private TextView log;
    private volatile boolean running;

    private static final class Item {
        HoyolabDaily.Game game;
        TextView statusView;
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Auth.setVenus(false);
        Community.reload(this);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "HoYoLab 签到", "关闭", v -> finish()));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 12));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        content.addView(Widgets.section(this, "国际服每日签到", null, null));
        TextView tip = Ui.text(this, "原神、星穹铁道、绝区零逐个签到；使用当前 HoYoLab Cookie，不改国服 Venus 签到。",
                10, Ui.SUB);
        tip.setLineSpacing(0, 1.3f);
        tip.setPadding(0, 0, 0, Ui.dp(this, 8));
        content.addView(tip);
        lastResult = Ui.text(this, "上次签到：" + Prefs.get("hoyolab_last_result", "暂无记录"),
                9, Ui.SUB);
        lastResult.setPadding(0, 0, 0, Ui.dp(this, 6));
        content.addView(lastResult);

        if (!Community.enabled()) {
            content.addView(Widgets.hint(this, "尚未切换到 HoYoLab 线路。",
                    "返回 HoYoLab 设置", v -> finish()));
        }

        runBtn = (TextView) Widgets.bigButton(this, "一键签到", Ui.ACCENT, v -> runAll());
        LinearLayout.LayoutParams rlp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
        rlp.topMargin = Ui.dp(this, 2);
        content.addView(runBtn, rlp);

        listBox = Ui.col(this);
        content.addView(listBox);
        buildCards();

        log = Ui.text(this, "点击一键签到；遇到“需验证”可点游戏右侧“网页”完成验证后重试。", 9, Ui.SUB);
        log.setPadding(0, Ui.dp(this, 8), 0, 0);
        log.setTextIsSelectable(true);
        content.addView(log);

        TextView copy = Ui.text(this, "复制签到结果", 9, Ui.ACCENT);
        copy.setPadding(0, Ui.dp(this, 6), 0, 0);
        copy.setOnClickListener(v -> {
            android.content.ClipboardManager cm = (android.content.ClipboardManager)
                    getSystemService(android.content.Context.CLIPBOARD_SERVICE);
            if (cm != null) {
                cm.setPrimaryClip(android.content.ClipData.newPlainText("HoYoLab 签到结果",
                        log.getText().toString()));
                Ui.toast(this, "已复制签到结果");
            }
        });
        content.addView(copy);

        setContentView(root);
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    private void buildCards() {
        for (HoyolabDaily.Game game : HoyolabDaily.GAMES) {
            Item it = new Item();
            it.game = game;

            LinearLayout card = Ui.col(this);
            card.setBackground(Ui.round(Ui.CARD, 11, this));
            card.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
            LinearLayout.LayoutParams clp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.topMargin = Ui.dp(this, 7);
            listBox.addView(card, clp);

            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            TextView name = Ui.bold(this, game.name, 13, Ui.TEXT);
            row.addView(name, Ui.lp(0, Ui.dp(this, 28), 1));

            TextView page = Ui.text(this, "网页", 10, Ui.ACCENT);
            page.setPadding(Ui.dp(this, 8), Ui.dp(this, 5), 0, Ui.dp(this, 5));
            page.setOnClickListener(v -> WebLinks.openBrowser(this, game.page));
            row.addView(page);
            card.addView(row);

            it.statusView = Ui.text(this, "待签到", 10, Ui.SUB);
            it.statusView.setPadding(0, Ui.dp(this, 2), 0, 0);
            card.addView(it.statusView);
            items.add(it);
        }
    }

    private void runAll() {
        if (running) return;
        if (!Community.enabled()) {
            Ui.toast(this, "请先在 HoYoLab 设置页切换到国际服");
            return;
        }
        String cookie = Prefs.cookie();
        if (cookie == null || Http.getCookieValue(cookie, "ltoken_v2").isEmpty()) {
            Ui.toast(this, "请先登录 HoYoLab 账号");
            startActivity(new android.content.Intent(this, CookieActivity.class));
            return;
        }

        running = true;
        runBtn.setText("签到中…");
        runBtn.setEnabled(false);
        log.setText("开始签到");
        for (Item it : items) setStatus(it, "等待", Ui.SUB);

        new Thread(() -> {
            int success = 0;
            int already = 0;
            int failed = 0;
            for (Item it : items) {
                if (isFinishing()) break;
                setStatus(it, "签到中", Ui.ACCENT);
                String result = HoyolabDaily.sign(it.game);
                setStatus(it, result, statusColor(result));
                append(it.game.name + "：" + result);
                if ("成功".equals(result)) success++;
                else if ("已签".equals(result)) already++;
                else failed++;
                sleep(1200);
            }
            String summary = "完成：成功 " + success + "，已签 " + already + "，未完成 " + failed;
            String stamp = new java.text.SimpleDateFormat("MM-dd HH:mm", java.util.Locale.CHINA)
                    .format(new java.util.Date());
            String record = summary + " · " + stamp;
            Prefs.set("hoyolab_last_result", record);
            runOnUiThread(() -> {
                running = false;
                if (isFinishing()) return;
                runBtn.setText("一键签到");
                runBtn.setEnabled(true);
                if (lastResult != null) lastResult.setText("上次签到：" + record);
                append(summary);
            });
        }).start();
    }

    private void setStatus(Item it, String text, int color) {
        runOnUiThread(() -> {
            if (it.statusView == null) return;
            it.statusView.setText(text);
            it.statusView.setTextColor(color);
        });
    }

    private void append(String line) {
        runOnUiThread(() -> {
            if (log == null) return;
            String old = log.getText().toString();
            log.setText(old.isEmpty() ? line : old + "\n" + line);
        });
    }

    private static int statusColor(String status) {
        if ("成功".equals(status) || "已签".equals(status)) return Ui.ACCENT;
        if (HoyolabDaily.needsVerify(status)) return RED;
        if (HoyolabDaily.isBad(status)) return RED;
        return Ui.SUB;
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
