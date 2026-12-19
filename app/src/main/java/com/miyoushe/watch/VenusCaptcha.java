package com.miyoushe.watch;

import android.annotation.SuppressLint;
import android.app.Activity;
import android.app.Dialog;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.view.Window;
import android.webkit.JavascriptInterface;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 极验 v4 WebView 验证宿主：加载官方 gt4.js，成功后把 validate JSON 交回登录线程。
 * 不引入第三方 SDK；页面通过 loadDataWithBaseURL 挂在极验域名下，避免 file:// 的 null origin。
 */
public final class VenusCaptcha {
    private static final String BASE_URL = "https://static.geetest.com/";
    private static final String PAGE_ASSET = "geetest_v4.html";
    private static final String WEB_UA =
            "Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36";

    private VenusCaptcha() {}

    /** 在主线程弹出验证并阻塞等待；最多 5 分钟，关闭/失败返回 null。 */
    public static String solve(Activity activity, VenusLogin.AigisInfo info) throws InterruptedException {
        if (activity == null || info == null || activity.isFinishing() || activity.isDestroyed()) return null;
        final CountDownLatch latch = new CountDownLatch(1);
        final String[] result = new String[1];
        final Dialog[] holder = new Dialog[1];
        activity.runOnUiThread(() -> {
            Dialog d = new Host(activity, info, validate -> {
                result[0] = validate;
                latch.countDown();
            }).show();
            holder[0] = d;
            if (d == null) latch.countDown();
        });
        boolean done = latch.await(5, TimeUnit.MINUTES);
        if (!done) {
            activity.runOnUiThread(() -> {
                Dialog d = holder[0];
                if (d != null && d.isShowing()) d.dismiss();
            });
            return null;
        }
        return result[0];
    }

    private interface Callback {
        void onFinished(String validateJson);
    }

    public static final class Host {
        private final Activity activity;
        private final VenusLogin.AigisInfo info;
        private final Callback callback;
        private final AtomicBoolean finished = new AtomicBoolean(false);
        private Dialog dialog;
        private WebView webView;

        Host(Activity activity, VenusLogin.AigisInfo info, Callback callback) {
            this.activity = activity;
            this.info = info;
            this.callback = callback;
        }

        @SuppressLint("SetJavaScriptEnabled")
        Dialog show() {
            if (activity.isFinishing() || activity.isDestroyed()) return null;
            dialog = new Dialog(activity);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            dialog.setCanceledOnTouchOutside(false);
            dialog.setCancelable(true);

            webView = new WebView(activity);
            webView.setBackgroundColor(Color.TRANSPARENT);
            FrameLayout.LayoutParams wlp = new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
            webView.setLayoutParams(wlp);

            WebSettings settings = webView.getSettings();
            settings.setJavaScriptEnabled(true);
            settings.setDomStorageEnabled(true);
            settings.setUserAgentString(WEB_UA);
            try {
                settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            } catch (Throwable ignored) {
            }
            settings.setAllowFileAccess(false);
            settings.setAllowContentAccess(false);
            settings.setUseWideViewPort(true);
            settings.setLoadWithOverviewMode(true);

            FrameLayout root = new FrameLayout(activity);
            root.setBackgroundColor(0x99000000);
            root.setLayoutParams(new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            root.addView(webView);
            dialog.setContentView(root);

            webView.addJavascriptInterface(new Bridge(), "VenusBridge");
            webView.setWebViewClient(new WebViewClient() {
                @Override
                public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                    if (request.getUrl() == null) return true;
                    String host = request.getUrl().getHost();
                    return !(host != null && (host.endsWith(".geetest.com") || host.equals("geetest.com")));
                }

                @Override
                public void onReceivedError(WebView view, WebResourceRequest request,
                                            android.webkit.WebResourceError error) {
                    super.onReceivedError(view, request, error);
                    if (request.isForMainFrame()) conclude(null);
                }
            });
            dialog.setOnDismissListener(d -> conclude(null));

            String page = readPage();
            if (page == null) {
                conclude(null);
                return dialog;
            }
            try {
                dialog.show();
            } catch (RuntimeException e) {
                conclude(null);
                return dialog;
            }
            Window window = dialog.getWindow();
            if (window != null) {
                window.setBackgroundDrawable(new ColorDrawable(0x99000000));
                window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
                window.setGravity(Gravity.CENTER);
            }
            webView.loadDataWithBaseURL(BASE_URL, page, "text/html", "UTF-8", null);
            return dialog;
        }

        private String readPage() {
            try (Reader reader = new InputStreamReader(
                    activity.getAssets().open(PAGE_ASSET), StandardCharsets.UTF_8)) {
                StringBuilder sb = new StringBuilder(8192);
                char[] buf = new char[4096];
                int n;
                while ((n = reader.read(buf)) > 0) sb.append(buf, 0, n);
                return sb.toString();
            } catch (Exception e) {
                return null;
            }
        }

        private void conclude(String validateJson) {
            if (!finished.compareAndSet(false, true)) return;
            dialog.setOnDismissListener(null);
            try {
                if (dialog.isShowing()) dialog.dismiss();
            } catch (Exception ignored) {
            }
            try {
                webView.removeJavascriptInterface("VenusBridge");
                webView.stopLoading();
                webView.loadUrl("about:blank");
                webView.destroy();
            } catch (Exception ignored) {
            } finally {
                webView = null;
            }
            callback.onFinished(validateJson);
        }

        public final class Bridge {
            @JavascriptInterface
            public void onReady() {
                final String arg = org.json.JSONObject.quote("{\"captchaId\":"
                        + org.json.JSONObject.quote(info.captchaId) + ",\"riskType\":"
                        + org.json.JSONObject.quote(info.riskType) + ",\"sessionId\":"
                        + org.json.JSONObject.quote(info.sessionId) + "}");
                activity.runOnUiThread(() -> {
                    if (finished.get() || webView == null) return;
                    webView.evaluateJavascript("window.venusStart(" + arg + ");", null);
                });
            }

            @JavascriptInterface
            public void onSuccess(String validateJson) {
                activity.runOnUiThread(() -> conclude(validateJson));
            }

            @JavascriptInterface
            public void onClose(String reason) {
                activity.runOnUiThread(() -> conclude(null));
            }
        }
    }
}
