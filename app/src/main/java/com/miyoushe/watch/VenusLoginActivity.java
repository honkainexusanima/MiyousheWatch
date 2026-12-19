package com.miyoushe.watch;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Venus 独立登录页，统一承接签到、抽卡链接、云游戏。
 * 采用 Venus 源码的四种登录方式：扫码 / 账号密码 / 短信验证码 / Cookie。
 */
public class VenusLoginActivity extends Activity {
    private LinearLayout tabs;
    private LinearLayout pane;
    private TextView status;
    private int mode;
    private boolean busy;
    private boolean venus = true;
    private boolean qrPending;
    private String qrBeforeUid = "";
    private String smsAction = "";
    private String[] labels = {"扫码", "密码", "短信", "Cookie"};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN,
                android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
        venus = getIntent().getBooleanExtra("venus", true);
        Auth.setVenus(venus);

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, venus ? "签到工具登录" : "米游社原生登录", "关闭", v -> finish()));

        tabs = Ui.row(this);
        tabs.setPadding(Ui.dp(this, 8), 0, Ui.dp(this, 8), Ui.dp(this, 4));
        for (int i = 0; i < labels.length; i++) {
            final int idx = i;
            TextView t = Ui.text(this, labels[i], 11, Ui.SUB);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
            t.setOnClickListener(v -> {
                mode = idx;
                paintTabs();
                render();
            });
            tabs.addView(t, Ui.lp(0, Ui.dp(this, 30), 1));
        }
        root.addView(tabs);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        pane = Ui.col(this);
        pane.setPadding(Ui.dp(this, 10), Ui.dp(this, 2), Ui.dp(this, 10), Ui.dp(this, 10));
        scroll.addView(pane);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
        paintTabs();
        render();
    }

    private void paintTabs() {
        for (int i = 0; i < tabs.getChildCount(); i++) {
            TextView t = (TextView) tabs.getChildAt(i);
            Ui.selectChip(t, i == mode, this);
        }
    }

    private void render() {
        pane.removeAllViews();
        status = null;
        if (mode == 0) renderQr();
        else if (mode == 1) renderPassword();
        else if (mode == 2) renderSms();
        else renderCookie();
    }

    private void renderQr() {
        pane.addView(Ui.bold(this, venus ? "扫码登录签到工具" : "扫码登录主账号", 14, Ui.TEXT));
        pane.addView(note(venus
                ? "扫码只登录签到工具，不影响主客户端账号。\n本地生成二维码，不加载网页。"
                : "本地生成官方二维码，不加载网页；手机米游社扫码确认即可登录。"));
        boolean logged = venus ? VenusAuth.loggedIn() : Prefs.loggedIn();
        if (logged) {
            String nick = venus ? VenusAuth.nickname() : Prefs.get("nickname", "");
            String uid = venus ? VenusAuth.uid() : Prefs.get("uid", "");
            pane.addView(card((venus ? "当前签到工具：" : "当前主账号：") + safe(nick) + "  UID " + safe(uid)));
            pane.addView(action("重新扫码登录", v -> openQr()));
        } else {
            pane.addView(action("生成官方二维码", v -> openQr()));
        }
        status = note("二维码由官方账号中心提供，支持换码与复制链接。");
    }

    private String currentUid() {
        return venus ? (VenusAuth.uid() == null ? "" : VenusAuth.uid()) : Prefs.get("uid", "");
    }

    private boolean loggedNow() {
        return venus ? VenusAuth.loggedIn() : Prefs.loggedIn();
    }

    private void openQr() {
        qrPending = true;
        qrBeforeUid = currentUid();
        Intent i = new Intent(this, QrLoginActivity.class);
        i.putExtra("venus", venus);
        startActivity(i);
    }

    private void renderPassword() {
        final EditText account = field("账号：手机号或邮箱", InputType.TYPE_CLASS_TEXT);
        final EditText password = field("密码", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        pane.addView(note(venus ? "签到工具账号密码登录；密码仅用于本次请求，不保存。"
                : "原生账号密码登录，不加载网页；首次可能需要极验验证。"));
        pane.addView(account);
        pane.addView(password);
        pane.addView(action(venus ? "登录签到工具" : "登录米游社", v -> {
            if (busy) return;
            String a = account.getText().toString().trim();
            String p = password.getText().toString();
            if (a.isEmpty() || p.isEmpty()) { Ui.toast(this, "请填写账号和密码"); return; }
            busy = true;
            showStatus("正在登录…");
            Ui.bg(() -> {
                try {
                    VenusLogin.password(VenusLoginActivity.this, a, p, venus);
                    Ui.ui(() -> {
                        busy = false;
                        Ui.toast(this, venus ? "签到工具登录成功" : "米游社登录成功");
                        finish();
                    });
                } catch (Exception e) {
                    Ui.ui(() -> {
                        busy = false;
                        showStatus(friendly(e));
                    });
                }
            });
        }));
        status = note("如提示需要人机验证，会弹出极验；也可改用扫码或 Cookie。");
    }

    private void renderSms() {
        final EditText phone = field("手机号（+86）", InputType.TYPE_CLASS_PHONE);
        final EditText code = field("短信验证码", InputType.TYPE_CLASS_NUMBER);
        pane.addView(note(venus ? "签到工具短信登录；验证码由官方通道下发。"
                : "原生短信登录，不加载网页；验证码由官方通道下发。"));
        pane.addView(phone);
        pane.addView(code);

        LinearLayout row = Ui.row(this);
        TextView send = action("发送验证码", v -> {
            if (busy) return;
            String p = phone.getText().toString().trim();
            if (p.length() < 6) { Ui.toast(this, "手机号不完整"); return; }
            busy = true;
            showStatus("正在发送…");
            Ui.bg(() -> {
                try {
                    VenusLogin.SmsCaptcha c = VenusLogin.sendSms(p);
                    smsAction = c.actionType;
                    Ui.ui(() -> {
                        busy = false;
                        showStatus("验证码已发送，倒计时 " + Math.max(0, c.countdown) + " 秒");
                    });
                } catch (Exception e) {
                    Ui.ui(() -> { busy = false; showStatus(friendly(e)); });
                }
            });
        });
        TextView login = action(venus ? "登录签到工具" : "登录米游社", v -> {
            if (busy) return;
            String p = phone.getText().toString().trim();
            String c = code.getText().toString().trim();
            if (p.isEmpty() || c.isEmpty()) { Ui.toast(this, "请填写手机号和验证码"); return; }
            if (smsAction.isEmpty()) { Ui.toast(this, "请先发送验证码"); return; }
            busy = true;
            showStatus("正在登录…");
            Ui.bg(() -> {
                try {
                    VenusLogin.sms(p, c, smsAction, venus);
                    Ui.ui(() -> {
                        busy = false;
                        Ui.toast(this, venus ? "签到工具登录成功" : "米游社登录成功");
                        finish();
                    });
                } catch (Exception e) {
                    Ui.ui(() -> { busy = false; showStatus(friendly(e)); });
                }
            });
        });
        LinearLayout.LayoutParams slp = Ui.lp(0, Ui.dp(this, 36), 1);
        slp.rightMargin = Ui.dp(this, 5);
        row.addView(send, slp);
        row.addView(login, Ui.lp(0, Ui.dp(this, 36), 1));
        pane.addView(row);
        status = note("发送失败或需要人机验证时，请改用扫码。");
    }

    private void renderCookie() {
        pane.addView(Ui.bold(this, "Cookie 登录 / 导入", 14, Ui.TEXT));
        pane.addView(note("从电脑浏览器复制米游社 Cookie，或从 Saver 目录导入 txt。\n支持完整 Cookie、签到字段、主客户端与签到工具互相导入。"));
        pane.addView(action("打开 Cookie 管理", v -> {
            Intent i = new Intent(this, CookieActivity.class);
            i.putExtra("venus", venus);
            startActivity(i);
        }));
        pane.addView(note("导入完成后返回本页，登录态会自动刷新。"));
        if (!venus) {
            pane.addView(note("兼容旧设备：仍可打开官方网页登录，但需要 WebView。"));
            pane.addView(action("官方网页登录（兜底）", v -> {
                Intent i = new Intent(this, LoginActivity.class);
                i.putExtra("web", true);
                startActivity(i);
            }));
        }
    }

    private EditText field(String hint, int inputType) {
        EditText e = new EditText(this);
        e.setHint(hint);
        e.setHintTextColor(Ui.SUB);
        e.setTextColor(Ui.TEXT);
        Ui.textSize(e, 12);
        e.setSingleLine(true);
        e.setInputType(inputType);
        e.setPadding(Ui.dp(this, 10), Ui.dp(this, 2), Ui.dp(this, 10), Ui.dp(this, 2));
        e.setBackground(Ui.stroke(Ui.CARD, Ui.LINE, 10, this));
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40));
        lp.topMargin = Ui.dp(this, 7);
        e.setLayoutParams(lp);
        return e;
    }

    private TextView action(String label, View.OnClickListener l) {
        TextView t = Ui.text(this, label, 12, Color.WHITE);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.round(Ui.ACCENT, 10, this));
        t.setOnClickListener(l);
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38));
        lp.topMargin = Ui.dp(this, 9);
        t.setLayoutParams(lp);
        return t;
    }

    private TextView note(String s) {
        TextView t = Ui.text(this, s, 10, Ui.SUB);
        t.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        return t;
    }

    private TextView card(String s) {
        TextView t = Ui.text(this, s, 11, Ui.TEXT);
        t.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        t.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 10, this));
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.topMargin = Ui.dp(this, 5);
        t.setLayoutParams(lp);
        return t;
    }

    private void showStatus(String s) {
        if (status == null) return;
        status.setText(s);
        status.setTextColor(s.contains("失败") || s.contains("需要") ? Ui.RED : Ui.SUB);
    }

    private static String friendly(Exception e) {
        String m = e.getMessage();
        return m == null || m.isEmpty() ? "登录失败，请稍后重试" : m;
    }

    private static String safe(String s) {
        return s == null || s.isEmpty() ? "未命名" : s;
    }

    @Override
    protected void onResume() {
        super.onResume();
        String now = currentUid();
        // 已登录时重新扫码但直接返回：UID 未变化，不能把登录页直接 finish。
        if (qrPending && loggedNow() && !qrBeforeUid.equals(now)) {
            qrPending = false;
            Ui.toast(this, venus ? "签到工具登录成功" : "米游社登录成功");
            finish();
        }
    }
}
