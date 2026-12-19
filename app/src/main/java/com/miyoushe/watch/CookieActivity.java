package com.miyoushe.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.File;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;

/**
 * 登录 / 签到 Cookie 管理：主客户端与 Venus 独立账号分别导入、导出。
 * 导入采用“合并字段”，只带来 cookie_token 的签到 Cookie 不会覆盖已有 stoken。
 */
public class CookieActivity extends Activity {
    private static final int REQ_FILE = 101;
    private boolean venus;
    private TextView accountView;
    private TextView statusView;
    private LinearLayout actions;
    private TextView modeMain;
    private TextView modeVenus;
    private String importText = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        venus = getIntent().getBooleanExtra("venus", false);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "Cookie 管理", "关闭", v -> finish()));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 16));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout tabs = Ui.row(this);
        modeMain = tab("主客户端");
        modeVenus = tab("签到工具");
        tabs.addView(modeMain, Ui.lp(0, Ui.dp(this, 34), 1));
        LinearLayout.LayoutParams vlp = Ui.lp(0, Ui.dp(this, 34), 1);
        vlp.leftMargin = Ui.dp(this, 6);
        tabs.addView(modeVenus, vlp);
        content.addView(tabs);

        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.round(Ui.CARD, 12, this));
        card.setPadding(Ui.dp(this, 10), Ui.dp(this, 9), Ui.dp(this, 10), Ui.dp(this, 9));
        LinearLayout.LayoutParams clp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(this, 8);
        card.setLayoutParams(clp);
        accountView = Ui.bold(this, "", 13, Ui.TEXT);
        card.addView(accountView);
        statusView = Ui.text(this, "", 10, Ui.SUB);
        statusView.setPadding(0, Ui.dp(this, 4), 0, 0);
        statusView.setTextIsSelectable(true);
        card.addView(statusView);
        content.addView(card);

        content.addView(Widgets.section(this, "导出", null, null));
        actions = Ui.col(this);
        content.addView(actions);

        content.addView(Widgets.section(this, "导入", null, null));
        content.addView(button("粘贴 Cookie 导入", "从剪贴板读取，按字段合并", v -> pasteImport()));
        content.addView(button("从文件导入", "选择 txt / 文本文件", v -> chooseFile()));
        content.addView(Widgets.hint(this, Community.enabled()
                ? "当前线路 HoYoLab：请导入国际服 Cookie，至少包含 ltoken_v2、ltuid_v2；国服 Cookie 不能用于国际服。"
                : "Cookie 等同账号凭证，导出文件请勿发给他人。签到 Cookie 只含 cookie_token 等字段时，会保留当前登录 stoken。", null, null));

        setContentView(root);
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
        render();
    }

    private TextView tab(String text) {
        TextView t = Ui.text(this, text, 12, Ui.TEXT);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        return t;
    }

    private View button(String title, String sub, View.OnClickListener l) {
        LinearLayout row = Ui.col(this);
        row.setBackground(Ui.round(Ui.CARD, 11, this));
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 7), Ui.dp(this, 10), Ui.dp(this, 7));
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 6);
        row.setLayoutParams(lp);
        row.addView(Ui.bold(this, title, 12, Ui.TEXT));
        TextView s = Ui.text(this, sub, 9, Ui.SUB);
        s.setPadding(0, Ui.dp(this, 2), 0, 0);
        row.addView(s);
        row.setOnClickListener(l);
        return row;
    }

    private void render() {
        Auth.setVenus(venus);
        modeMain.setBackground(Ui.round(venus ? Ui.CARD2 : Ui.ACCENT, 9, this));
        modeMain.setTextColor(venus ? Ui.SUB : Color.WHITE);
        modeVenus.setBackground(Ui.round(venus ? Ui.ACCENT : Ui.CARD2, 9, this));
        modeVenus.setTextColor(venus ? Color.WHITE : Ui.SUB);
        modeMain.setOnClickListener(v -> {
            venus = false;
            render();
        });
        modeVenus.setOnClickListener(v -> {
            venus = true;
            render();
        });

        String cookie = Auth.cookie();
        String uid = Auth.uid();
        String nick = Auth.nickname();
        if (cookie.isEmpty()) {
            accountView.setText(venus ? "签到工具未登录" : "主客户端未登录");
            statusView.setText("还没有 Cookie。可直接粘贴导入，或先登录一次。");
        } else {
            accountView.setText((venus ? "签到工具 · " : "主客户端 · ")
                    + (nick.isEmpty() ? "已保存登录态" : nick) + (uid.isEmpty() ? "" : "（UID " + uid + "）"));
            statusView.setText(fieldsSummary(cookie));
        }
        actions.removeAllViews();
        actions.addView(button("复制完整 Cookie", "含 stoken / ltoken / cookie_token", v -> copyCookie(false)));
        actions.addView(button("复制签到字段", "仅 cookie_token、ltoken、stuid、mid", v -> copyCookie(true)));
        actions.addView(button("导出到文件", "保存到本地 saved 目录", v -> exportFile()));
    }

    private String fieldsSummary(String cookie) {
        int n = 0;
        StringBuilder sb = new StringBuilder();
        String[] keys = {"stoken", "ltoken", "cookie_token", "mid", "stuid", "ltuid"};
        for (String k : keys) {
            String v = Http.getCookieValue(cookie, k);
            if (!v.isEmpty()) {
                n++;
                if (sb.length() > 0) sb.append(" · ");
                sb.append(k).append(" ✓");
            }
        }
        return (n == 0 ? "字段无法识别" : sb.toString()) + "\n长度 " + cookie.length() + " 字符";
    }

    private void copyCookie(boolean signOnly) {
        Auth.setVenus(venus);
        String cookie = Auth.cookie();
        if (cookie.isEmpty()) {
            Ui.toast(this, "当前没有可导出的 Cookie");
            return;
        }
        if (signOnly) cookie = signFields(cookie);
        if (cookie.isEmpty()) {
            Ui.toast(this, "当前 Cookie 没有 cookie_token / ltoken 等签到字段");
            return;
        }
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("米游社 Cookie", cookie));
            Ui.toast(this, signOnly ? "签到字段已复制" : "完整 Cookie 已复制");
        } catch (Exception e) {
            Ui.toast(this, "复制失败：" + e.getMessage());
        }
    }

    private void exportFile() {
        Auth.setVenus(venus);
        String cookie = Auth.cookie();
        if (cookie.isEmpty()) {
            Ui.toast(this, "当前没有可导出的 Cookie");
            return;
        }
        Ui.bg(() -> {
            try {
                String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
                File f = Saver.writeText(this, "cookie_" + (venus ? "checkin_" : "main_") + stamp + ".txt",
                        "# 米游社 Cookie · " + (venus ? "签到工具" : "主客户端") + "\n"
                                + "# 导出时间 " + stamp + "\n"
                                + "# 请勿发给他人\n" + cookie + "\n");
                Ui.ui(() -> Ui.toast(this, "已导出：" + f.getAbsolutePath()));
            } catch (Exception e) {
                Ui.ui(() -> Ui.toast(this, "导出失败：" + e.getMessage()));
            }
        });
    }

    private void pasteImport() {
        String text = "";
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm.hasPrimaryClip() && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0) {
                text = String.valueOf(cm.getPrimaryClip().getItemAt(0).coerceToText(this));
            }
        } catch (Exception ignored) {
        }
        showImport(text);
    }

    private void showImport(String initial) {
        EditText input = new EditText(this);
        input.setText(initial == null ? "" : initial);
        input.setHint("粘贴完整 Cookie，或只粘贴 cookie_token=... 的签到字段");
        Ui.textSize(input, 11);
        input.setMinLines(5);
        input.setGravity(Gravity.TOP | Gravity.START);
        ScrollView sv = new ScrollView(this);
        sv.addView(input);
        AlertDialog d = Lang.builder(this)
                .setTitle(venus ? "导入签到工具 Cookie" : "导入主账号 Cookie")
                .setView(sv)
                .setPositiveButton("导入", null)
                .setNegativeButton("取消", null)
                .create();
        d.setOnShowListener(x -> d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            importText = input.getText().toString().trim();
            if (importText.isEmpty()) {
                Ui.toast(this, "Cookie 不能为空");
                return;
            }
            d.dismiss();
            doImport(importText);
        }));
        d.show();
    }

    private void chooseFile() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("text/plain");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(i, "选择 Cookie 文本"), REQ_FILE);
        } catch (Exception e) {
            Ui.toast(this, "没有可用的文件选择器");
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != REQ_FILE || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        Ui.bg(() -> {
            try {
                InputStream in = getContentResolver().openInputStream(uri);
                BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
                StringBuilder sb = new StringBuilder();
                String line;
                while ((line = r.readLine()) != null && sb.length() < 20000) {
                    if (line.startsWith("#")) continue;
                    sb.append(line).append(' ');
                }
                r.close();
                in.close();
                final String text = sb.toString().trim();
                Ui.ui(() -> {
                    if (text.isEmpty()) Ui.toast(this, "文件为空");
                    else showImport(text);
                });
            } catch (Exception e) {
                Ui.ui(() -> Ui.toast(this, "读取文件失败：" + e.getMessage()));
            }
        });
    }

    private void doImport(String raw) {
        Auth.setVenus(venus);
        String old = Auth.cookie();
        final String oldUid = Auth.uid();
        final String oldNick = Auth.nickname();
        Ui.bg(() -> {
            try {
                String merged = mergeCookies(old, raw);
                if (merged.isEmpty()) throw new Exception("没有解析到 cookie 字段");
                Auth.setRuntimeCookie(merged);
                Api.refreshCookieToken();
                String finalCookie = Auth.cookie();
                String stoken = Http.getCookieValue(finalCookie, "stoken");
                if (stoken.isEmpty() && !oldUid.isEmpty()) {
                    // 只带 cookie_token 的签到 Cookie：保留原账号资料，不回源校验。
                    Model.User keep = new Model.User();
                    keep.uid = oldUid;
                    keep.nickname = oldNick.isEmpty() ? "米游社用户" : oldNick;
                    Auth.saveAccount(finalCookie, keep);
                    Ui.ui(() -> {
                        Ui.toast(this, "签到 Cookie 已合并，保留原登录");
                        render();
                    });
                    return;
                }
                Model.User u = Api.selfInfo();
                if (u.uid.isEmpty()) throw new Exception("Cookie 校验失败，未取到 UID");
                Auth.saveAccount(finalCookie, u);
                Ui.ui(() -> {
                    Ui.toast(this, "导入成功：" + u.nickname + (u.uid.isEmpty() ? "" : "（UID " + u.uid + "）"));
                    render();
                });
            } catch (Exception e) {
                Auth.setRuntimeCookie(old);
                Ui.ui(() -> {
                    Ui.toast(this, "导入失败：" + e.getMessage());
                    render();
                });
            }
        });
    }

    /** 导入字段优先，未出现的字段保留旧值；支持完整 Cookie 与签到 Cookie。 */
    private String mergeCookies(String old, String raw) {
        Map<String, String> map = new LinkedHashMap<>();
        parse(old, map);
        parse(raw, map);
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : map.entrySet()) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }

    private void parse(String text, Map<String, String> out) {
        if (text == null) return;
        String s = text.replace("Cookie:", " ").replace("\r", " ").replace("\n", ";");
        for (String part : s.split(";")) {
            int i = part.indexOf('=');
            if (i <= 0) continue;
            String k = part.substring(0, i).trim();
            String v = part.substring(i + 1).trim();
            if (k.matches("[A-Za-z0-9_\\-]+") && !v.isEmpty()) out.put(k, v);
        }
    }

    private String signFields(String cookie) {
        Map<String, String> map = new LinkedHashMap<>();
        parse(cookie, map);
        Map<String, String> sign = new LinkedHashMap<>();
        String[] keys = {"cookie_token", "cookie_token_v2", "ltoken", "ltoken_v2",
                "ltuid", "ltuid_v2", "stuid", "mid", "account_id"};
        for (String k : keys) {
            String v = map.get(k);
            if (v != null && !v.isEmpty()) sign.put(k, v);
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : sign.entrySet()) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }
}
