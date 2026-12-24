package com.miyoushe.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/**
 * 浏览器/其他应用打开米哈游登录码链接时，从「其他应用打开」选本软件进入：
 * 解析链接里的票据与游戏信息，先在已登录账号中选择要用于确认的账号，
 * 再标记扫描、确认登录。全程只在后台线程临时绑定所选账号 Cookie，不切换主账号。
 */
public class QrConfirmActivity extends Activity {
    private TextView status;
    private String ticket = "";
    private String appId = "";
    private String appName = "";
    private String bizKey = "";
    private String tokenTypes = "";
    private boolean web;
    private boolean busy;
    private Prefs.Account chosen;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Auth.setVenus(false);
        setContentView(buildUi());
        parseIntent();
        if (ticket.isEmpty()) {
            invalid("链接里没有找到登录票据，请确认打开的是米哈游登录二维码链接。");
            return;
        }
        pickAccount();
    }

    private LinearLayout buildUi() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "登录确认", "关闭", v -> finish()));
        status = Ui.text(this, "正在解析登录码…", 10, Ui.SUB);
        status.setGravity(Gravity.CENTER);
        status.setPadding(Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10), Ui.dp(this, 10));
        root.addView(status);
        return root;
    }

    private void parseIntent() {
        Intent i = getIntent();
        Uri uri = i.getData();
        String text = "";
        if (uri != null) text = uri.toString();
        if (text.isEmpty()) text = i.getStringExtra(Intent.EXTRA_TEXT);
        if (text == null) text = "";
        text = text.trim();

        Uri u = null;
        try { u = Uri.parse(text); } catch (Throwable ignored) {}
        if (u != null) {
            ticket = safe(u.getQueryParameter("ticket"));
            if (ticket.isEmpty()) ticket = safe(u.getQueryParameter("tk"));
            appId = safe(u.getQueryParameter("app_id"));
            appName = safe(u.getQueryParameter("app_name"));
            bizKey = safe(u.getQueryParameter("biz_key"));
            tokenTypes = safe(u.getQueryParameter("token_types"));
        }
        web = isWebLoginUrl(text);
        if (ticket.isEmpty() && text.matches("[0-9a-fA-F]{16,40}")) {
            ticket = text;
            if (appId.isEmpty()) appId = "4";
        }
        if (appName.isEmpty()) appName = gameName(appId);
    }

    private void pickAccount() {
        List<Prefs.Account> accounts = Prefs.accounts();
        // 账号列表为空时，退化为当前登录态单独候选
        if (accounts.isEmpty()) {
            Prefs.Account cur = new Prefs.Account();
            cur.cookie = Prefs.cookie();
            cur.uid = Prefs.get("uid", "");
            cur.nickname = Prefs.get("nickname", "");
            if (cur.cookie.isEmpty()) {
                invalid("尚未登录米游社账号，请先在主应用登录后再确认。");
                return;
            }
            confirmChosen(cur);
            return;
        }
        final String activeUid = Prefs.get("uid", "");
        String[] labels = new String[accounts.size()];
        for (int k = 0; k < accounts.size(); k++) {
            Prefs.Account a = accounts.get(k);
            labels[k] = a.label() + (a.uid.equals(activeUid) ? "（当前）" : "");
        }
        status.setText("请选择用于确认登录的账号");
        new AlertDialog.Builder(this)
                .setTitle("选择登录账号")
                .setItems(labels, (d, which) -> confirmChosen(accounts.get(which)))
                .setOnCancelListener(d -> finish())
                .show();
    }

    private void confirmChosen(Prefs.Account acc) {
        chosen = acc;
        if (acc.cookie == null || acc.cookie.trim().isEmpty()) {
            invalid("所选账号登录态为空，请回主应用重新登录。");
            return;
        }
        String target = web ? "米游社网页" : appName;
        new AlertDialog.Builder(this)
                .setTitle("确认登录")
                .setMessage("将使用「" + acc.label() + "」登录" + target
                        + "。请确认二维码来自你正在登录的那台设备。")
                .setPositiveButton("确认登录", (x, w) -> scanWith(acc))
                .setNegativeButton("取消", (x, w) -> finish())
                .setCancelable(false)
                .show();
    }

    private void scanWith(Prefs.Account acc) {
        if (busy) return;
        busy = true;
        status.setText("已识别登录码，正在标记扫描…");
        Ui.bg(() -> {
            try {
                Auth.bindCookie(acc.cookie);
                if (web) Api.webQrScan(ticket, tokenTypes);
                else Api.gameQrScan(ticket, appId, bizKey);
                Auth.unbind();
                Ui.ui(() -> { busy = false; doConfirm(acc); });
            } catch (Throwable e) {
                Auth.unbind();
                Ui.ui(() -> { busy = false; showError(e); });
            }
        });
    }

    private void doConfirm(Prefs.Account acc) {
        if (busy) return;
        busy = true;
        status.setText("正在确认登录…");
        Ui.bg(() -> {
            try {
                Auth.bindCookie(acc.cookie);
                if (web) Api.webQrConfirm(ticket, tokenTypes);
                else Api.gameQrConfirm(ticket, appId, bizKey);
                Auth.unbind();
                Ui.ui(() -> {
                    busy = false;
                    String who = acc.label();
                    String target = web ? "米游社网页" : appName;
                    new AlertDialog.Builder(this)
                            .setTitle("已允许登录")
                            .setMessage("已使用「" + who + "」允许" + target + "登录，对方设备正在进入。")
                            .setPositiveButton("完成", (x, w) -> finish())
                            .setCancelable(false)
                            .show();
                });
            } catch (Throwable e) {
                Auth.unbind();
                Ui.ui(() -> { busy = false; showError(e); });
            }
        });
    }

    private void showError(Throwable e) {
        status.setText("未完成");
        String msg = err(e);
        new AlertDialog.Builder(this)
                .setTitle("无法确认")
                .setMessage(msg)
                .setPositiveButton("关闭", (x, w) -> finish())
                .setNegativeButton("重新打开", (x, w) -> recreate())
                .show();
    }

    private void invalid(String msg) {
        status.setText("无法识别登录码");
        new AlertDialog.Builder(this)
                .setTitle("无法识别")
                .setMessage(msg)
                .setPositiveButton("关闭", (x, w) -> finish())
                .setCancelable(false)
                .show();
    }

    private static boolean isWebLoginUrl(String text) {
        if (text == null) return false;
        if (text.contains("login-platform/mobile.html") || text.contains("#/login/qr")) return true;
        try {
            Uri u = Uri.parse(text);
            String host = u.getHost();
            String path = u.getPath();
            return host != null && host.endsWith("user.mihoyo.com")
                    && path != null && path.contains("login-platform");
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String gameName(String id) {
        if ("1".equals(id)) return "崩坏3";
        if ("2".equals(id)) return "未定事件簿";
        if ("4".equals(id)) return "原神";
        if ("7".equals(id)) return "崩坏学园2";
        if ("8".equals(id)) return "崩坏：星穹铁道";
        if ("12".equals(id)) return "绝区零";
        return "游戏";
    }

    private static String safe(String s) { return s == null ? "" : s; }

    private static String err(Throwable e) {
        if (e instanceof Api.ApiException) {
            int c = ((Api.ApiException) e).code;
            if (c == -106) return "二维码已过期，请在另一台设备上刷新后重试。";
            if (c == -107) return "二维码已被使用，请在另一台设备上重新生成。";
            if (c == -102) return "确认失败：账号状态异常或二维码已失效，请重试。";
            if (c == -3501) return "网页登录码已过期，请在电脑上刷新后重试。";
            if (c == -3505) return "网页登录已取消，请在电脑上重新生成二维码。";
            if (c == -3001 || c == -3005) return "网页登录码参数无效，请重新扫描。";
            if (c == -100) return "所选账号登录状态已失效，请回主应用重新登录后再确认。";
            String m = e.getMessage();
            return m == null || m.isEmpty() ? ("失败码 " + c) : m;
        }
        return "网络异常，请检查网络后重试。";
    }
}
