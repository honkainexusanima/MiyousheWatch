package com.miyoushe.watch;

import android.app.Activity;
import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

/**
 * 可选人机验证扩展包接入层。
 *
 * <p>主应用默认内置手动 GT3 验证窗口；安装并启用验证扩展包后，签到 / 发帖遇到 1034
 * 会优先把 gt/challenge 交给扩展配置的求解器（solver_url），拿到 validate 后再换回
 * 签到所需的 x-rpc-* 凭证。扩展缺失、求解失败或未配置求解地址时，自动回退内置手动窗口。
 *
 * <p>扩展包通过签名级 ContentProvider 暴露配置，任意第三方应用无法伪造“已装验证扩展”。
 */
public final class CaptchaExt {
    public static final String EXT_PACKAGE = "com.miyoushe.watch.captcha";
    public static final String EXT_AUTHORITY = "com.miyoushe.watch.captcha.config";

    private static boolean installed;
    private static Bundle config;
    private static String versionName = "";

    private CaptchaExt() {}

    public static void init(Context c) {
        reload(c);
    }

    public static void reload(Context c) {
        installed = false;
        versionName = "";
        config = null;
        PackageManager pm = c.getPackageManager();
        try {
            PackageInfo pi = pm.getPackageInfo(EXT_PACKAGE, 0);
            installed = true;
            versionName = pi.versionName == null ? "" : pi.versionName;
        } catch (Exception ignored) {
        }
        if (installed) {
            try {
                config = c.getContentResolver().call(
                        Uri.parse("content://" + EXT_AUTHORITY), "config", null, null);
            } catch (Throwable ignored) {
                installed = false;
            }
        }
    }

    public static boolean installed() {
        return installed;
    }

    public static String versionName() {
        return versionName;
    }

    /** 扩展是否声明允许自动求解（签到、发帖 1034 时优先走扩展）。 */
    public static boolean autoSolve() {
        return installed && "1".equals(value("auto_solve", ""));
    }

    /** 远程求解器地址；为空表示扩展只占位、暂不接管。 */
    public static String solverUrl() {
        return value("solver_url", "");
    }

    public static String solverKey() {
        return value("solver_key", "");
    }

    public static String label() {
        return installed ? "验证扩展 " + versionName : "可选验证扩展 · 未安装";
    }

    private static String value(String key, String def) {
        if (!installed || config == null) return def;
        String v = config.getString(key);
        return v == null || v.isEmpty() ? def : v;
    }

    /**
     * 调用扩展配置的求解器。必须在后台线程调用。
     * 成功返回 validate JSON（geetest_challenge / geetest_validate / geetest_seccode），
     * 未安装、未启用、未配置地址或求解失败均返回 null，由调用方回退手动窗口。
     */
    public static String solveBlocking(Activity activity, String gt, String challenge, boolean newCaptcha) {
        if (!installed() || !autoSolve()) return null;
        String url = solverUrl();
        if (url.isEmpty() || gt == null || gt.isEmpty() || challenge == null || challenge.isEmpty()) {
            return null;
        }
        final String fUrl = url;
        final String fKey = solverKey();
        final JSONObject payload = new JSONObject();
        try {
            payload.put("gt", gt);
            payload.put("challenge", challenge);
            payload.put("new_captcha", newCaptcha ? 1 : 0);
            if (!fKey.isEmpty()) payload.put("key", fKey);
        } catch (Exception ignored) {
            return null;
        }

        final CountDownLatch done = new CountDownLatch(1);
        final AtomicReference<String> result = new AtomicReference<>();
        new Thread(() -> {
            HttpURLConnection conn = null;
            try {
                conn = (HttpURLConnection) new URL(fUrl).openConnection();
                conn.setRequestMethod("POST");
                conn.setConnectTimeout(8000);
                conn.setReadTimeout(20000);
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json");
                byte[] body = payload.toString().getBytes(StandardCharsets.UTF_8);
                try (OutputStream os = conn.getOutputStream()) {
                    os.write(body);
                }
                int code = conn.getResponseCode();
                if (code != 200) return;
                StringBuilder sb = new StringBuilder();
                try (BufferedReader br = new BufferedReader(new InputStreamReader(
                        conn.getInputStream(), StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = br.readLine()) != null) sb.append(line);
                }
                JSONObject r = new JSONObject(sb.toString());
                String validate = r.optString("validate", r.optString("geetest_validate", ""));
                String ch = r.optString("challenge", r.optString("geetest_challenge", challenge));
                if (validate.isEmpty() || ch.isEmpty()) return;
                JSONObject out = new JSONObject();
                out.put("geetest_validate", validate);
                out.put("geetest_challenge", ch);
                out.put("geetest_seccode", validate + "|jordan");
                result.set(out.toString());
            } catch (Exception ignored) {
            } finally {
                if (conn != null) conn.disconnect();
                done.countDown();
            }
        }, "captcha-ext-solver").start();
        try {
            done.await(25, TimeUnit.SECONDS);
        } catch (InterruptedException ignored) {
        }
        return result.get();
    }
}
