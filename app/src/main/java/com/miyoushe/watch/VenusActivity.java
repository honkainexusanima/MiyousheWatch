package com.miyoushe.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 签到工具独立入口：独立登录 + 签到 / 抽卡 / 云游戏。 */
public class VenusActivity extends Activity {
    private LinearLayout content;
    private boolean wasLogged;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        Auth.setVenus(true);
        wasLogged = VenusAuth.loggedIn();
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "签到工具", null, null));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 14));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        render();
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    private void render() {
        content.removeAllViews();
        content.addView(accountCard());
        content.addView(Widgets.section(this, "功能", null, null));

        LinearLayout group = Ui.col(this);
        group.setBackground(Ui.round(Ui.CARD, 12, this));
        group.addView(action("签到", "9 社区 + 7 游戏，勾选后一键执行", v -> open(VenusTaskActivity.class)));
        group.addView(Ui.divider(this));
        group.addView(action("抽卡记录", "用 stoken 自动生成原神 / 绝区零链接", v -> open(GachaActivity.class)));
        group.addView(Ui.divider(this));
        group.addView(action("云游戏签到", "云原神 / 云绝区零钱包免费时长", v -> open(CloudSignActivity.class)));
        group.addView(Ui.divider(this));
        group.addView(action("Cookie 导入 / 导出", "备份签到工具账号的登录 / 签到 Cookie", v -> {
            Intent i = new Intent(this, CookieActivity.class);
            i.putExtra("venus", true);
            startActivity(i);
        }));
        content.addView(group);
    }

    private View accountCard() {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.round(Ui.CARD, 14, this));
        card.setPadding(Ui.dp(this, 10), Ui.dp(this, 9), Ui.dp(this, 10), Ui.dp(this, 9));
        if (!VenusAuth.loggedIn()) {
            card.addView(Ui.bold(this, "签到工具独立登录", 14, Ui.TEXT));
            TextView sub = Ui.text(this, "与主客户端账号互不影响；签到、抽卡、云游戏共用此登录态", 9, Ui.SUB);
            sub.setPadding(0, Ui.dp(this, 3), 0, 0);
            card.addView(sub);
            TextView login = Ui.text(this, "登录米游社", 11, Ui.ACCENT);
            login.setGravity(Gravity.CENTER);
            login.setBackground(Ui.stroke(Ui.CARD2, Ui.ACCENT, 9, this));
            login.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 36));
            lp.topMargin = Ui.dp(this, 8);
            card.addView(login, lp);
            login.setOnClickListener(v -> login());
            card.setOnClickListener(v -> login());
            return card;
        }

        Prefs.Account account = VenusAuth.current();
        LinearLayout row = Ui.row(this);
        ImageView av = Widgets.avatar(this, account == null ? "" : account.avatar, 36);
        row.addView(av, Ui.lp(Ui.dp(this, 36), Ui.dp(this, 36)));
        LinearLayout info = Ui.col(this);
        LinearLayout.LayoutParams ilp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        ilp.leftMargin = Ui.dp(this, 8);
        info.addView(Ui.bold(this, account == null ? VenusAuth.nickname() : account.label(), 13, Ui.TEXT));
        String uid = account == null ? VenusAuth.uid() : account.uid;
        info.addView(Ui.text(this, uid.isEmpty() ? "签到工具账号" : "UID " + uid, 9, Ui.SUB));
        row.addView(info, ilp);
        row.addView(Ui.text(this, "›", 15, Ui.SUB));
        card.addView(row);
        card.setOnClickListener(v -> accountDialog());
        return card;
    }

    private View action(String title, String sub, View.OnClickListener l) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        LinearLayout text = Ui.col(this);
        text.addView(Ui.bold(this, title, 12, Ui.TEXT));
        TextView s = Ui.text(this, sub, 9, Ui.SUB);
        s.setMaxLines(1);
        s.setPadding(0, Ui.dp(this, 2), 0, 0);
        text.addView(s);
        row.addView(text, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        row.addView(Ui.text(this, "›", 15, Ui.SUB));
        row.setOnClickListener(l);
        return row;
    }

    private void open(Class<?> target) {
        if (!VenusAuth.loggedIn()) {
            Ui.toast(this, "请先登录签到工具账号");
            login();
            return;
        }
        Intent i = new Intent(this, target);
        i.putExtra("venus", true);
        startActivity(i);
    }

    private void login() {
        startActivity(new Intent(this, VenusLoginActivity.class));
    }

    private void accountDialog() {
        java.util.List<Prefs.Account> list = VenusAuth.accounts();
        int idx = VenusAuth.activeIndex();
        String[] labels = new String[list.size() + 2];
        for (int i = 0; i < list.size(); i++) {
            labels[i] = (i == idx ? "✓ " : "   ") + list.get(i).label()
                    + (list.get(i).uid.isEmpty() ? "" : "  UID " + list.get(i).uid);
        }
        labels[list.size()] = "＋ 添加新账号";
        labels[list.size() + 1] = "退出签到工具登录";
        Lang.builder(this)
                .setTitle("签到工具账号")
                .setItems(labels, (d, which) -> {
                    if (which == list.size()) {
                        startActivity(new Intent(this, VenusLoginActivity.class));
                    } else if (which == list.size() + 1) {
                        VenusAuth.logout();
                        recreate();
                    } else if (which != idx) {
                        VenusAuth.switchTo(which);
                        Ui.toast(this, "已切换：" + list.get(which).label());
                        recreate();
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Auth.setVenus(true);
        if (VenusAuth.loggedIn() != wasLogged) {
            recreate();
            return;
        }
        if (content != null) render();
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }
}
