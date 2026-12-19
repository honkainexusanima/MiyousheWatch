package com.miyoushe.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.LinkedHashMap;
import java.util.Map;

/** 登录：官方账号中心网页登录并自动抓取 Cookie，也支持手动粘贴 Cookie。 */
public class LoginActivity extends Activity {
    private WebView web;
    private TextView status;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean done;
    private String oldCookie = "";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        // 旧 Venus WebView 登录已废弃：Venus 不再复用网页登录，统一走 VenusLoginActivity 的原生协议组件。
        if (getIntent().getBooleanExtra("venus", false)) {
            startActivity(new Intent(this, VenusLoginActivity.class));
            finish();
            return;
        }
        // HoYoLab 没有国服通行证登录：国际服账号通过 Cookie 导入，避免把国服账号写进国际服线路。
        if (Community.enabled()) {
            startActivity(new Intent(this, CookieActivity.class));
            finish();
            return;
        }
        // 默认走原生登录，不加载网页；仅明确 web=true 时保留旧 WebView 兜底。
        if (!getIntent().getBooleanExtra("web", false)) {
            Intent nativeLogin = new Intent(this, VenusLoginActivity.class);
            nativeLogin.putExtra("venus", false);
            nativeLogin.putExtra("new_account", getIntent().getBooleanExtra("new_account", false));
            startActivity(nativeLogin);
            finish();
            return;
        }
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        Auth.setVenus(false);
        oldCookie = Auth.cookie();
        boolean append = getIntent().getBooleanExtra("new_account", false);
        root.addView(Widgets.topBar(this, append ? "添加账号" : "登录米游社",
                "关闭", v -> finish()));

        status = Ui.text(this, "请在下方官方页面登录；登录成功会自动保存 Cookie。", 10, Ui.SUB);
        status.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
        root.addView(status);

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setTextZoom(140);
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        s.setUserAgentString("Mozilla/5.0 (Linux; Android " + Build.VERSION.SDK_INT
                + "; " + (Build.MODEL == null ? "Watch" : Build.MODEL)
                + ") AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36");
        CookieManager.getInstance().setAcceptCookie(true);
        // Venus 与主客户端必须独立：登录页每次从干净 WebView 开始，避免把上一账号的 Cookie 带过去。
        if (android.os.Build.VERSION.SDK_INT >= 21) {
            CookieManager.getInstance().removeAllCookies(null);
            CookieManager.getInstance().flush();
        } else {
            CookieManager.getInstance().removeAllCookie();
        }
        if (Build.VERSION.SDK_INT >= 21) CookieManager.getInstance().setAcceptThirdPartyCookies(web, true);
        web.setWebChromeClient(new WebChromeClient());
        web.setWebViewClient(new WebViewClient() {
            @Override
            public void onPageFinished(WebView view, String url) {
                super.onPageFinished(view, url);
                handler.postDelayed(LoginActivity.this::checkCookie, 1200);
            }
        });
        root.addView(web, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 6));
        TextView scan = Ui.text(this, "扫码登录", 11, Ui.ACCENT);
        scan.setGravity(Gravity.CENTER);
        scan.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 9, this));
        scan.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        scan.setOnClickListener(v -> {
            Intent i = new Intent(this, QrLoginActivity.class);
            i.putExtra("venus", false);
            startActivity(i);
        });
        bar.addView(scan, Ui.lp(0, Ui.dp(this, 36), 1));
        TextView paste = Ui.text(this, "粘贴 Cookie", 11, Ui.ACCENT);
        paste.setGravity(Gravity.CENTER);
        paste.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 9, this));
        paste.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        paste.setOnClickListener(v -> manualCookie());
        LinearLayout.LayoutParams plp = Ui.lp(0, Ui.dp(this, 36), 1);
        plp.leftMargin = Ui.dp(this, 6);
        bar.addView(paste, plp);
        TextView help = Ui.text(this, "获取方法", 11, Ui.SUB);
        help.setGravity(Gravity.CENTER);
        help.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        help.setOnClickListener(v -> help());
        LinearLayout.LayoutParams hlp = Ui.lp(0, Ui.dp(this, 36), 1);
        hlp.leftMargin = Ui.dp(this, 6);
        bar.addView(help, hlp);
        root.addView(bar);
        setContentView(root);

        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
        web.loadUrl("https://user.miyoushe.com/");
        handler.postDelayed(this::checkCookie, 3000);
    }

    private void checkCookie() {
        if (done) return;
        String merged = collectCookies();
        if (isLoginCookie(merged)) {
            save(merged);
        } else {
            handler.postDelayed(this::checkCookie, 2000);
        }
    }

    private String collectCookies() {
        Map<String, String> map = new LinkedHashMap<>();
        String[] urls = {"https://user.miyoushe.com", "https://www.miyoushe.com", "https://bbs-api.miyoushe.com",
                "https://passport-api.miyoushe.com", "https://api-takumi.miyoushe.com"};
        for (String u : urls) {
            String c = CookieManager.getInstance().getCookie(u);
            if (c == null) continue;
            for (String part : c.split(";")) {
                int i = part.indexOf('=');
                if (i > 0) map.put(part.substring(0, i).trim(), part.substring(i + 1).trim());
            }
        }
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : map.entrySet()) {
            if (sb.length() > 0) sb.append("; ");
            sb.append(e.getKey()).append('=').append(e.getValue());
        }
        return sb.toString();
    }

    private boolean isLoginCookie(String raw) {
        return raw.contains("ltoken=") || raw.contains("cookie_token=") || raw.contains("ltoken_v2=");
    }

    private void save(String raw) {
        done = true;
        Auth.setRuntimeCookie(raw);
        status.setText("Cookie 已保存，正在读取账号…");
        status.setTextColor(Ui.GREEN);
        Ui.bg(() -> {
            Model.User u = null;
            try {
                u = Api.selfInfo();
            } catch (Exception ignored) {
            }
            if (u == null) u = new Model.User();
            if (u.uid.isEmpty()) {
                u.uid = Http.firstNonEmpty(Http.getCookieValue(raw, "account_id"),
                        Http.getCookieValue(raw, "ltuid"), Http.getCookieValue(raw, "stuid"),
                        Http.getCookieValue(raw, "account_id_v2"), Http.getCookieValue(raw, "ltuid_v2"));
            }
            if (u.nickname.isEmpty()) u.nickname = "账号 " + u.uid;
            final Model.User user = u;
            final boolean profileOk = !user.nickname.startsWith("账号 ");
            Ui.ui(() -> {
                Auth.saveAccount(raw, user);
                Ui.toast(this, profileOk ? ("登录成功：" + user.nickname)
                        : "账号已添加，资料稍后刷新");
                finish();
            });
        });
    }

    private void manualCookie() {
        EditText input = new EditText(this);
        input.setHint("ltoken=…; cookie_token=…; stuid=…; mid=…");
        Ui.textSize(input, 11);
        input.setMinLines(3);
        input.setGravity(Gravity.TOP);
        Lang.builder(this)
                .setTitle("粘贴 Cookie")
                .setMessage("从已登录的米游社网页复制整段 Cookie（至少包含 ltoken 或 cookie_token）。")
                .setView(input)
                .setPositiveButton("保存", (d, w) -> {
                    String raw = input.getText().toString().trim();
                    if (!isLoginCookie(raw)) {
                        Ui.toast(this, "Cookie 不完整：缺少 ltoken / cookie_token");
                        return;
                    }
                    save(raw);
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void help() {
        Lang.builder(this)
                .setTitle("如何获取 Cookie")
                .setMessage("方法一：在上方官方页面直接登录，本应用会自动抓取。\n\n"
                        + "方法二：在手机/电脑浏览器登录 www.miyoushe.com，按 F12 或开发者工具 → Network → 任意请求 → Request Headers 里的 Cookie，整段复制粘贴。\n\n"
                        + "Cookie 仅保存在本机，用于调用米游社接口。")
                .setPositiveButton("知道了", null)
                .show();
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        if (web != null) {
            web.stopLoading();
            web.destroy();
        }
        super.onDestroy();
    }
    @Override
    protected void onResume() {
        super.onResume();
        Auth.setVenus(false);
    }
}
