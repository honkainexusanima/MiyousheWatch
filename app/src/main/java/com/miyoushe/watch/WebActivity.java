package com.miyoushe.watch;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.ValueCallback;
import android.webkit.WebViewClient;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.Map;

/** 通用网页容器：注入登录 Cookie，用于账号中心、官方发帖、图片/视频上传。 */
public class WebActivity extends Activity {
    private static final int REQ_FILE = 2001;
    private WebView web;
    private ValueCallback<Uri[]> fileCallback;
    private String captureGame;
    private String lastCaptured;
    private String allowInAppUrl;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        String url = getIntent().getStringExtra("url");
        String title = getIntent().getStringExtra("title");
        boolean confirmed = getIntent().getBooleanExtra("confirmed", false);
        captureGame = getIntent().getStringExtra("capture_cloud");
        if ("genshin".equals(captureGame)) title = "登录云原神抓 Token";
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, title == null ? "网页" : title, "返回", v -> finish()));

        web = new WebView(this);
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setTextZoom((int) Math.round(120 * Ui.getFontScale(this)));
        s.setSupportZoom(true);
        s.setBuiltInZoomControls(true);
        s.setDisplayZoomControls(false);
        if (captureGame != null) {
            s.setUserAgentString("Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36");
            s.setMediaPlaybackRequiresUserGesture(false);
        } else {
            s.setUserAgentString("Mozilla/5.0 (Linux; Android " + Build.VERSION.SDK_INT
                    + "; " + (Build.MODEL == null ? "Watch" : Build.MODEL)
                    + ") AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36");
        }
        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        if (Build.VERSION.SDK_INT >= 21) cm.setAcceptThirdPartyCookies(web, true);
        injectCookies(cm);
        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                             FileChooserParams params) {
                if (fileCallback != null) fileCallback.onReceiveValue(null);
                fileCallback = callback;
                try {
                    Intent i = params.createIntent();
                    startActivityForResult(i, REQ_FILE);
                    return true;
                } catch (Exception e) {
                    fileCallback = null;
                    Ui.toast(WebActivity.this, "无法打开文件选择器");
                    return false;
                }
            }
        });
        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (request == null || request.getUrl() == null) return false;
                return handleExternalNavigation(view, request.getUrl().toString());
            }

            @Override
            public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return handleExternalNavigation(view, url);
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                if (captureGame != null) captureToken(request);
                return super.shouldInterceptRequest(view, request);
            }
        });
        root.addView(web, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        TextView tip = Ui.text(this, captureGame != null
                ? "请登录云原神，进入游戏后会自动保存签到 Token"
                : "网页模式：可完成本地图片/视频发帖、昵称头像修改等官方操作", 9, Ui.SUB);
        tip.setPadding(Ui.dp(this, 10), Ui.dp(this, 3), Ui.dp(this, 10), Ui.dp(this, 4));
        root.addView(tip);
        setContentView(root);

        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
        final String target = url == null ? Http.web() + "/ys/" : url;
        if (confirmed) {
            web.loadUrl(target);
        } else {
            WebLinks.confirm(this, target, () -> web.loadUrl(target), this::finish);
        }
    }

    /** 网页内继续跳转到站外域名时，先询问浏览器打开还是留在应用内。 */
    private boolean handleExternalNavigation(WebView view, String url) {
        if (!WebLinks.isExternal(url)) return false;
        if (url.equals(allowInAppUrl)) {
            allowInAppUrl = null;
            return false;
        }
        WebLinks.confirm(this, url, () -> {
            allowInAppUrl = url;
            view.loadUrl(url);
        });
        return true;
    }

    private void injectCookies(CookieManager cm) {
        Map<String, String> cookies = Http.parseCookie(Auth.cookie());
        String domain = Http.cookieDomain();
        for (Map.Entry<String, String> e : cookies.entrySet()) {
            cm.setCookie(Http.web(), e.getKey() + "=" + e.getValue() + "; path=/; domain=" + domain);
            cm.setCookie(Http.userWeb(), e.getKey() + "=" + e.getValue() + "; path=/; domain=" + domain);
            cm.setCookie(Http.bbs(), e.getKey() + "=" + e.getValue() + "; path=/; domain=" + domain);
            cm.setCookie("https://ys.mihoyo.com", e.getKey() + "=" + e.getValue() + "; path=/; domain=.mihoyo.com");
            cm.setCookie("https://user.mihoyo.com", e.getKey() + "=" + e.getValue() + "; path=/; domain=.mihoyo.com");
            cm.setCookie("https://passport-api.mihoyo.com", e.getKey() + "=" + e.getValue() + "; path=/; domain=.mihoyo.com");
        }
        if (Build.VERSION.SDK_INT >= 21) cm.flush();
    }

    /** 从云游戏钱包请求头抓 x-rpc-combo_token；WebView 的请求头键名大小写不稳定。 */
    private void captureToken(WebResourceRequest request) {
        try {
            String host = request.getUrl() == null ? null : request.getUrl().getHost();
            if (host == null) return;
            String game = null;
            if (host.contains("cg-nap-api")) game = "zzz";
            else if (host.contains("api-cloudgame")) game = "genshin";
            if (game == null) return;
            String token = null;
            for (Map.Entry<String, String> e : request.getRequestHeaders().entrySet()) {
                if (e.getKey() != null && e.getKey().equalsIgnoreCase("x-rpc-combo_token")) {
                    token = e.getValue();
                    break;
                }
            }
            if (token == null || token.length() < 32 || token.contains(" ")
                    || "undefined".equalsIgnoreCase(token) || "null".equalsIgnoreCase(token)) return;
            if (token.equals(lastCaptured)) return;
            lastCaptured = token;
            String key = "zzz".equals(game) ? "cloud_token_zzz" : "cloud_token_genshin";
            Prefs.set(key, token);
            final String g = game;
            Ui.ui(() -> {
                Ui.toast(this, ("zzz".equals(g) ? "云绝区零" : "云原神") + " Token 已保存");
                setResult(RESULT_OK);
            });
        } catch (Exception ignored) {
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_FILE && fileCallback != null) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null) {
                if (data.getClipData() != null) {
                    int n = data.getClipData().getItemCount();
                    result = new Uri[n];
                    for (int i = 0; i < n; i++) result[i] = data.getClipData().getItemAt(i).getUri();
                } else if (data.getData() != null) {
                    result = new Uri[]{data.getData()};
                }
            }
            fileCallback.onReceiveValue(result);
            fileCallback = null;
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.stopLoading();
            web.destroy();
        }
        super.onDestroy();
    }
}
