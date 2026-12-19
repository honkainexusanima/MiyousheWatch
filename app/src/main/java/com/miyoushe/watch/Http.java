package com.miyoushe.watch;

import android.content.Context;
import android.os.Build;
import android.provider.Settings;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import java.util.zip.GZIPInputStream;
import java.util.zip.InflaterInputStream;

/**
 * 米游社请求层。国服 App 通道：x-rpc-client_type=2，DS 为 DS1（k2() salt）。
 * 签到接口单独使用 salt6x() + body 签名。
 */
public final class Http {
    // 国服默认值。国际服由 HoYoLab 扩展包通过 Community 提供，运行时按当前线路取值。
    public static final String CN_BBS = "https://bbs-api.miyoushe.com";
    public static final String CN_BBS_STATIC = "https://bbs-api-static.miyoushe.com";
    public static final String CN_TAKUMI = "https://api-takumi.miyoushe.com";
    public static final String CN_GAME = "https://api-takumi.mihoyo.com";
    public static final String CN_HK4E_SDK = "https://hk4e-sdk.mihoyo.com";
    public static final String CN_RECORD = "https://api-takumi-record.mihoyo.com";
    public static final String CN_UPLOAD = "https://upload-bbs.miyoushe.com";
    public static final String CN_WEB = "https://www.miyoushe.com";
    public static final String CN_USER_WEB = "https://user.miyoushe.com/";
    public static final String CN_ACT = "https://act.mihoyo.com";
    public static final String CN_WEBSTATIC = "https://webstatic.mihoyo.com";
    public static final String CN_COOKIE_DOMAIN = ".miyoushe.com";
    public static final String CN_APP_VERSION = "2.119.2";
    public static final String CN_K2 = "24cf11fb14a84f0683e7cadf7c788ba2";
    public static final String CN_LK2 = "8fb73233f73e200aa1f818b5705d4442";
    public static final String CN_SALT_6X = "t0qEgfub6cvueAPgR5m9aQWWVciEer7v";
    public static final String CN_SALT_PASSPORT = "JwYDpKvLj6MrMqqYU6jTKF17KNO2PXoS";
    public static final String CN_SALT_4X = "xV8v4Qu54lUKrEYFZkJhB8cuOh9Asafs";
    public static final String CN_APP_ID = "bll8iq97cem8";
    public static final String CN_PACKAGE = "com.mihoyo.hyperion";
    public static final String CN_UA_PREFIX = "miHoYoBBS";
    public static final String CN_ORIGIN = "https://app.mihoyo.com";

    /** 签到工具固定走国服，不受社区线路影响。 */
    public static String bbs() { return Auth.isVenus() ? CN_BBS : Community.bbs(); }
    public static String bbsStatic() { return Auth.isVenus() ? CN_BBS_STATIC : Community.bbsStatic(); }
    public static String takumi() { return Auth.isVenus() ? CN_TAKUMI : Community.takumi(); }
    public static String game() { return Auth.isVenus() ? CN_GAME : Community.game(); }
    public static String binding() { return Auth.isVenus() ? CN_GAME : Community.binding(); }
    public static String record() { return Auth.isVenus() ? CN_RECORD : Community.record(); }
    public static String upload() { return Auth.isVenus() ? CN_UPLOAD : Community.upload(); }
    public static String web() { return Auth.isVenus() ? CN_WEB : Community.web(); }
    public static String userWeb() { return Auth.isVenus() ? CN_USER_WEB : Community.userWeb(); }
    public static String act() { return Auth.isVenus() ? CN_ACT : Community.act(); }
    public static String webstatic() { return Auth.isVenus() ? CN_WEBSTATIC : Community.webstatic(); }
    public static String cookieDomain() { return Auth.isVenus() ? CN_COOKIE_DOMAIN : Community.cookieDomain(); }
    public static String appVersion() { return Auth.isVenus() ? CN_APP_VERSION : Community.appVersion(); }
    public static String appId() { return Auth.isVenus() ? CN_APP_ID : Community.appId(); }
    public static String packageName() { return Auth.isVenus() ? CN_PACKAGE : Community.packageName(); }
    public static String uaPrefix() { return Auth.isVenus() ? CN_UA_PREFIX : Community.uaPrefix(); }
    public static String origin() { return Auth.isVenus() ? CN_ORIGIN : Community.origin(); }
    public static String salt6x() { return Auth.isVenus() ? CN_SALT_6X : Community.salt6x(); }
    public static String salt4x() { return Auth.isVenus() ? CN_SALT_4X : Community.salt4x(); }
    public static String k2() { return Auth.isVenus() ? CN_K2 : Community.k2(); }
    public static String lk2() { return Auth.isVenus() ? CN_LK2 : Community.lk2(); }

    private static final Random RND = new Random();
    private static String deviceId;

    /** 接口返回包装，保留 retcode/message，便于页面按业务码提示。 */
    public static final class Resp {
        public int code;
        public String msg;
        public JSONObject data;
        public JSONObject root;
        public String raw;

        public boolean ok() { return code == 0; }
    }

    public static void init(Context c) {
        if (deviceId == null) {
            String saved = Prefs.get("device_id", "");
            if (!saved.isEmpty()) {
                deviceId = saved;
            } else {
                String androidId = "";
                try {
                    androidId = Settings.Secure.getString(c.getContentResolver(), Settings.Secure.ANDROID_ID);
                } catch (Throwable ignored) {
                }
                if (androidId == null || androidId.isEmpty()) androidId = UUID.randomUUID().toString();
                deviceId = UUID.nameUUIDFromBytes(androidId.getBytes(StandardCharsets.UTF_8)).toString();
                Prefs.set("device_id", deviceId);
            }
        }
    }

    public static String fp() {
        String v = Prefs.get("device_fp", "");
        if (v.isEmpty()) {
            v = md5(UUID.randomUUID().toString());
            Prefs.set("device_fp", v);
        }
        return v;
    }

    /** 启动后预热主站 DNS/TLS，首次列表少一次冷连接握手；失败静默。 */
    public static void warmUp() {
        Thread t = new Thread(() -> {
            try { Thread.sleep(350); } catch (InterruptedException ignored) { return; }
            String[] hosts = {bbsStatic(), bbs()};
            for (String base : hosts) {
                HttpURLConnection c = null;
                try {
                    c = (HttpURLConnection) new URL(base + "/").openConnection();
                    c.setRequestMethod("HEAD");
                    c.setConnectTimeout(5000);
                    c.setReadTimeout(5000);
                    c.setRequestProperty("User-Agent", ua());
                    c.getResponseCode();
                    InputStream es = c.getErrorStream();
                    if (es != null) es.close();
                } catch (Throwable ignored) {
                }
            }
        }, "http-warmup");
        t.setDaemon(true);
        t.start();
    }

    public static String deviceId() { return deviceId == null ? "" : deviceId; }

    public static String ua() {
        String model = Build.MODEL == null ? "Watch" : Build.MODEL.replaceAll("[^A-Za-z0-9._\\- ]", "");
        return "Mozilla/5.0 (Linux; Android " + Build.VERSION.SDK_INT + "; " + model
                + ") AppleWebKit/537.36 (KHTML, like Gecko) Version/4.0 Chrome/103.0.5060.129 "
                + "Mobile Safari/537.36 " + uaPrefix() + "/" + appVersion();
    }

    public static Map<String, String> headers(String ds) {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("Accept", "application/json; utf-8");
        h.put("Accept-Language", "zh-CN,zh;q=0.9");
        h.put("Origin", origin());
        h.put("Referer", origin());
        h.put("User-Agent", ua());
        h.put("X-Requested-With", packageName());
        h.put("x-rpc-app_version", appVersion());
        h.put("x-rpc-client_type", "2");
        h.put("x-rpc-device_id", deviceId());
        h.put("x-rpc-device_fp", fp());
        h.put("x-rpc-device_fp", fp());
        h.put("x-rpc-sys_version", String.valueOf(Build.VERSION.SDK_INT));
        h.put("x-rpc-channel", Build.MANUFACTURER == null ? "unknown" : Build.MANUFACTURER);
        h.put("x-rpc-verify_key", appId());
        h.put("x-rpc-device_name", Build.DEVICE == null ? "Watch" : Build.DEVICE);
        h.put("x-rpc-device_model", Build.MODEL == null ? "Watch" : Build.MODEL);
        if (ds != null) h.put("DS", ds);
        String cookie = Auth.cookie();
        if (!cookie.isEmpty()) h.put("Cookie", cookie);
        return h;
    }

    public static String query(Map<String, String> params) {
        if (params == null || params.isEmpty()) return "";
        StringBuilder sb = new StringBuilder();
        for (Map.Entry<String, String> e : params.entrySet()) {
            if (sb.length() > 0) sb.append('&');
            sb.append(encode(e.getKey())).append('=').append(encode(e.getValue()));
        }
        return sb.toString();
    }

    public static String encode(String v) {
        try {
            return URLEncoder.encode(v == null ? "" : v, "UTF-8");
        } catch (Exception e) {
            return "";
        }
    }

    public static JSONObject get(String base, String path, Map<String, String> params) throws IOException {
        String qs = query(params);
        String url = base + path + (qs.isEmpty() ? "" : ("?" + qs));
        return execute(url, null, "GET", ds1(k2()));
    }

    public static JSONObject post(String base, String path, JSONObject body) throws IOException {
        return execute(base + path, body == null ? "{}" : body.toString(), "POST", ds1(k2()));
    }

    /** 游戏签到类接口：client_type=5、lk2() 签名、网页 Origin，原神/绝区零带 x-rpc-signgame。 */
    public static JSONObject getWithGameHeaders(String base, String path, Map<String, String> params,
                                                String signGame) throws IOException {
        return getWithGameHeaders(base, path, params, signGame, null);
    }

    public static JSONObject getWithGameHeaders(String base, String path, Map<String, String> params,
                                                String signGame, Map<String, String> extra) throws IOException {
        String qs = query(params);
        Map<String, String> h = gameHeaders(signGame);
        if (extra != null) h.putAll(extra);
        return executeWithHeaders(base + path + (qs.isEmpty() ? "" : "?" + qs), null, "GET", h);
    }

    public static JSONObject postWithGameHeaders(String base, String path, JSONObject body,
                                                 String signGame) throws IOException {
        return postWithGameHeaders(base, path, body, signGame, null);
    }

    public static JSONObject postWithGameHeaders(String base, String path, JSONObject body,
                                                 String signGame, Map<String, String> extra) throws IOException {
        Map<String, String> h = gameHeaders(signGame);
        if (extra != null) h.putAll(extra);
        return executeWithHeaders(base + path, body == null ? "{}" : body.toString(), "POST", h);
    }

    private static Map<String, String> gameHeaders(String signGame) {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("Accept", "application/json, text/plain, */*");
        h.put("Content-Type", "application/json;charset=UTF-8");
        h.put("Origin", webstatic());
        h.put("Referer", act() + "/");
        h.put("User-Agent", ua());
        h.put("x-rpc-app_version", appVersion());
        h.put("x-rpc-client_type", "5");
        h.put("x-rpc-device_id", deviceId());
        h.put("x-rpc-device_fp", fp());
        h.put("x-rpc-device_name", Build.MODEL == null ? "Watch" : Build.MODEL);
        h.put("x-rpc-device_model", Build.MODEL == null ? "Watch" : Build.MODEL);
        h.put("x-rpc-sys_version", String.valueOf(Build.VERSION.SDK_INT));
        h.put("x-rpc-channel", Build.MANUFACTURER == null ? "unknown" : Build.MANUFACTURER);
        h.put("X-Requested-With", packageName());
        h.put("DS", ds1(lk2()));
        if (signGame != null) h.put("x-rpc-signgame", signGame);
        String cookie = gameCookie();
        if (!cookie.isEmpty()) h.put("Cookie", cookie);
        return h;
    }

    /** 米游社签到使用的 DS：salt6x() + 实际发送的 body。 */
    public static JSONObject postSignIn(String base, String path, JSONObject body) throws IOException {
        String raw = body.toString();
        String t = String.valueOf(System.currentTimeMillis() / 1000);
        String r = rand(6);
        String ds = t + "," + r + "," + md5("salt=" + salt6x() + "&t=" + t + "&r=" + r + "&b=" + raw + "&q=");
        return execute(base + path, raw, "POST", ds);
    }

    /** 普通社区 POST，可附带极验 x-rpc-* 头。 */
    public static JSONObject postBbs(String path, String body, Map<String, String> extra) throws IOException {
        Map<String, String> h = headers(ds1(k2()));
        if (extra != null) h.putAll(extra);
        return executeWithHeaders(bbs() + path, body == null ? "{}" : body, "POST", h);
    }

    /** 社区签到专用头：Origin/Referer 走活动页，带 verify_key 与设备名，DS 使用 salt6x() + body。 */
    public static JSONObject postBbsSign(String path, String body) throws IOException {
        return postBbsSign(path, body, null);
    }

    public static JSONObject postBbsSign(String path, String body, Map<String, String> extra) throws IOException {
        String t = String.valueOf(System.currentTimeMillis() / 1000);
        String r = rand(6);
        String ds = t + "," + r + "," + md5("salt=" + salt6x() + "&t=" + t + "&r=" + r + "&b=" + body + "&q=");
        Map<String, String> h = headers(ds);
        h.remove("X-Requested-With");
        h.put("Origin", act());
        h.put("Referer", act());
        h.put("x-rpc-verify_key", appId());
        h.put("x-rpc-device_name", Build.DEVICE == null ? "Watch" : Build.DEVICE);
        h.put("x-rpc-device_model", Build.MODEL == null ? "Watch" : Build.MODEL);
        if (extra != null) h.putAll(extra);
        return executeWithHeaders(bbs() + path, body, "POST", h);
    }

    /** 用 stoken 取账号游戏角色（抽卡链接用），Cookie 只带 stoken/mid。 */
    public static JSONObject gameRolesByStoken() throws IOException {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("Accept", "application/json; utf-8");
        h.put("User-Agent", ua());
        h.put("x-rpc-app_version", appVersion());
        h.put("x-rpc-client_type", "2");
        h.put("x-rpc-device_id", deviceId());
        h.put("x-rpc-device_fp", fp());
        h.put("x-rpc-verify_key", appId());
        h.put("Cookie", stokenCookie());
        h.put("DS", ds1(k2()));
        return executeWithHeaders(takumi() + "/binding/api/getUserGameRolesByStoken",
                null, "GET", h);
    }

    /** 申请抽卡 authkey：client_type=5，DS=lk2()，Cookie 只带 stoken/mid。 */
    public static JSONObject genAuthKey(JSONObject body) throws IOException {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("Accept", "application/json; utf-8");
        h.put("Content-Type", "application/json; charset=utf-8");
        h.put("Connection", "Keep-Alive");
        h.put("User-Agent", ua());
        h.put("x-rpc-app_version", appVersion());
        h.put("x-rpc-client_type", "5");
        h.put("Cookie", stokenCookie());
        h.put("DS", ds1(lk2()));
        return executeWithHeaders(takumi() + "/binding/api/genAuthKey",
                body == null ? "{}" : body.toString(), "POST", h);
    }

    /** 游戏签到专用 Cookie：只带 cookie_token/ltoken/stuid，避免把 stoken 形态混入游戏接口。 */
    public static String gameCookie() {
        String raw = Auth.cookie();
        String ct = firstNonEmpty(getCookieValue(raw, "cookie_token"), getCookieValue(raw, "cookie_token_v2"));
        String lt = firstNonEmpty(getCookieValue(raw, "ltoken"), getCookieValue(raw, "ltoken_v2"));
        String uid = firstNonEmpty(getCookieValue(raw, "ltuid"), getCookieValue(raw, "account_id"),
                getCookieValue(raw, "stuid"));
        StringBuilder sb = new StringBuilder();
        appendCookie(sb, "cookie_token", ct);
        appendCookie(sb, "cookie_token_v2", ct);
        appendCookie(sb, "ltoken", lt);
        appendCookie(sb, "ltoken_v2", lt);
        appendCookie(sb, "ltuid", uid);
        appendCookie(sb, "ltuid_v2", uid);
        appendCookie(sb, "account_id", uid);
        appendCookie(sb, "account_id_v2", uid);
        return sb.length() == 0 ? Auth.cookie() : sb.toString();
    }

    private static void appendCookie(StringBuilder sb, String k, String v) {
        if (v == null || v.isEmpty()) return;
        if (sb.length() > 0) sb.append("; ");
        sb.append(k).append('=').append(v);
    }

    public static String stokenCookie() {
        String raw = Auth.cookie();
        String stoken = firstNonEmpty(getCookieValue(raw, "stoken"), getCookieValue(raw, "stoken_v2"));
        String ltoken = firstNonEmpty(getCookieValue(raw, "ltoken"), getCookieValue(raw, "ltoken_v2"));
        String mid = getCookieValue(raw, "mid");
        String tokenKey = stoken.isEmpty() ? "ltoken" : "stoken";
        String token = stoken.isEmpty() ? ltoken : stoken;
        return tokenKey + "=" + token + (mid.isEmpty() ? "" : ";mid=" + mid) + ";";
    }

    /** 社区任务/签到状态：GET，SALT k2()，Origin/Referer 走活动页。 */
    public static JSONObject getBbs(String path) throws IOException {
        return getBbs(path, null);
    }

    public static JSONObject getBbs(String path, Map<String, String> extra) throws IOException {
        String ds = ds1(k2());
        Map<String, String> h = headers(ds);
        h.remove("X-Requested-With");
        h.put("Origin", act());
        h.put("Referer", act());
        h.put("x-rpc-verify_key", appId());
        if (extra != null) h.putAll(extra);
        return executeWithHeaders(bbs() + path, null, "GET", h);
    }

    /** 通行证 V2 换票：用 stoken 换 cookie_token / ltoken；body 必须与实际发送逐字节一致。 */
    public static JSONObject postPassport(String path, String body) throws IOException {
        return postPassportJson("https://passport-api.mihoyo.com" + path, body,
                "2.44.0", "2.44.0", null, null);
    }

    /**
     * 账号密码登录：与 Venus 最新 HeaderManager.get_password_headers 对齐。
     * sdk/account 用 ACCOUNT_SDK_VERSION=2.42.0，首次极验头为空串；DS 仍用 passport salt + 完整 body。
     */
    public static JSONObject postPassportPassword(String body) throws IOException {
        return postPassportPassword(body, "", null);
    }

    /** 账号密码登录，返回响应头里的 x-rpc-aigis（用于极验二次提交）。 */
    public static JSONObject postPassportPassword(String body, String aigis,
                                                   java.util.Map<String, String> responseHeaders) throws IOException {
        return postPassportJson("https://passport-api.mihoyo.com/account/ma-cn-passport/app/loginByPassword",
                body, "2.42.0", "2.42.0", aigis, responseHeaders);
    }

    /** 通行证请求公共头：账号 SDK 版本、可选 aigis、passport DS。 */
    private static JSONObject postPassportJson(String url, String body, String sdkVersion,
                                               String accountVersion, String aigis,
                                               java.util.Map<String, String> responseHeaders) throws IOException {
        String t = String.valueOf(System.currentTimeMillis() / 1000);
        String r = rand(6);
        String ds = t + "," + r + "," + md5("salt=" + CN_SALT_PASSPORT + "&t=" + t + "&r=" + r
                + "&b=" + body + "&q=");
        Map<String, String> h = new LinkedHashMap<>();
        h.put("Accept", "application/json");
        h.put("Content-Type", "application/json");
        h.put("User-Agent", ua());
        h.put("x-rpc-app_id", appId());
        h.put("x-rpc-client_type", "2");
        h.put("x-rpc-app_version", appVersion());
        h.put("x-rpc-game_biz", "bbs_cn");
        h.put("x-rpc-sys_version", Build.VERSION.RELEASE);
        h.put("x-rpc-sdk_version", sdkVersion);
        h.put("x-rpc-account_version", accountVersion);
        h.put("x-rpc-device_id", deviceId());
        h.put("x-rpc-device_fp", fp());
        h.put("x-rpc-device_name", headerSafe(Build.DEVICE == null ? "Watch" : Build.DEVICE));
        h.put("x-rpc-device_model", headerSafe(Build.MODEL == null ? "Watch" : Build.MODEL));
        h.put("x-rpc-lifecycle_id", UUID.randomUUID().toString());
        if (aigis != null) h.put("x-rpc-aigis", aigis);
        h.put("DS", ds);
        return executeWithHeaders(url, body, "POST", h, responseHeaders);
    }

    /** Header 值不能含空格等字符，与 Venus sanitizeHeaderValue 一致。 */
    private static String headerSafe(String value) {
        return value == null ? "" : value.replaceAll("[^A-Za-z0-9._\\-+]", "+");
    }

    /**
     * 短信验证码登录：createLoginCaptcha / loginByMobileCaptcha 不校验 DS（与 Venus 源码一致）。
     */
    public static JSONObject postPassportSms(String path, String body, String aigis) throws IOException {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("Accept", "application/json");
        h.put("Content-Type", "application/json");
        h.put("User-Agent", ua());
        h.put("Referer", "https://user.miyoushe.com/");
        h.put("x-rpc-app_id", appId());
        h.put("x-rpc-client_type", "2");
        h.put("x-rpc-app_version", appVersion());
        h.put("x-rpc-device_id", deviceId());
        h.put("x-rpc-device_fp", fp());
        h.put("x-rpc-device_name", Build.DEVICE == null ? "Watch" : Build.DEVICE);
        h.put("x-rpc-device_model", Build.MODEL == null ? "Watch" : Build.MODEL);
        h.put("x-rpc-sys_version", Build.VERSION.RELEASE);
        h.put("x-rpc-game_biz", "bbs_cn");
        h.put("x-rpc-aigis", aigis != null ? aigis : "");
        return executeWithHeaders("https://passport-api.mihoyo.com" + path, body, "POST", h);
    }

    /** SToken 换 LToken / CookieToken；target=2 为 LToken，4 为 CookieToken。 */
    public static String exchangeToken(String stoken, String mid, int target) throws IOException {
        String body = "{\"dst_token_type\":" + target
                + ",\"src_token\":{\"token\":" + JSONObject.quote(stoken)
                + ",\"token_type\":1},\"mid\":" + JSONObject.quote(mid) + "}";
        JSONObject root = postPassport("/account/ma-cn-session/app/exchange", body);
        int code = root.optInt("retcode", -1);
        if (code != 0) throw new IOException("换票失败：" + code + " " + root.optString("message", ""));
        JSONObject data = root.optJSONObject("data");
        String token = "";
        JSONObject tok = data == null ? null : data.optJSONObject("token");
        if (tok != null) token = tok.optString("token", "");
        if (token.isEmpty() && data != null) token = firstNonEmpty(data.optString("ltoken", ""),
                data.optString("cookie_token", ""));
        if (token.isEmpty()) throw new IOException("换票响应缺少 token");
        return token;
    }

    /**
     * 通行证扫码登录：client_type=3，DS 用 X4 salt + body。
     * createQRLogin / queryQRLoginStatus 都要求请求体与 DS 完全一致。
     */
    public static JSONObject postPassportQr(String path, String body) throws IOException {
        return postPassportQr(path, body, false);
    }

    /** 已登录账号扫网页登录码：同一套 passport 头，额外带 Cookie。 */
    public static JSONObject postPassportQrAuth(String path, String body) throws IOException {
        return postPassportQr(path, body, true);
    }

    private static JSONObject postPassportQr(String path, String body, boolean withCookie) throws IOException {
        String t = String.valueOf(System.currentTimeMillis() / 1000);
        String r = rand(6);
        String ds = t + "," + r + "," + md5("salt=" + salt4x() + "&t=" + t + "&r=" + r
                + "&b=" + body + "&q=");
        Map<String, String> h = new LinkedHashMap<>();
        h.put("Accept", "*/*");
        h.put("Accept-Language", "zh-cn");
        h.put("Content-Type", "application/json");
        h.put("User-Agent", "Mozilla/5.0 miHoYoBBS/" + appVersion() + " Capture/2.2.0");
        h.put("x-rpc-client_type", "3");
        h.put("x-rpc-app_version", appVersion());
        h.put("x-rpc-sdk_version", appVersion());
        h.put("x-rpc-account_version", appVersion());
        h.put("x-rpc-app_id", appId());
        h.put("x-rpc-game_biz", "bbs_cn");
        h.put("x-rpc-device_id", deviceId());
        h.put("x-rpc-device_fp", fp());
        h.put("x-rpc-device_name", Build.DEVICE == null ? "Watch" : Build.DEVICE);
        h.put("x-rpc-device_model", Build.MODEL == null ? "Watch" : Build.MODEL);
        if (withCookie) {
            String cookie = Auth.cookie();
            if (!cookie.isEmpty()) h.put("Cookie", cookie);
        }
        h.put("DS", ds);
        return executeWithHeaders("https://passport-api.mihoyo.com" + path, body, "POST", h);
    }

    /** 游戏登录二维码扫描/确认：hk4e-sdk 的 panda 接口，使用当前账号 Cookie。 */
    public static JSONObject postGameQr(String path, JSONObject body) throws IOException {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("Accept", "application/json");
        h.put("Content-Type", "application/json");
        h.put("User-Agent", ua());
        h.put("x-rpc-app_id", appId());
        h.put("x-rpc-client_type", "2");
        h.put("x-rpc-app_version", appVersion());
        h.put("x-rpc-device_id", deviceId());
        h.put("x-rpc-device_fp", fp());
        h.put("x-rpc-device_name", Build.DEVICE == null ? "Watch" : Build.DEVICE);
        h.put("x-rpc-device_model", Build.MODEL == null ? "Watch" : Build.MODEL);
        h.put("x-rpc-game_biz", "bbs_cn");
        String cookie = Auth.cookie();
        if (!cookie.isEmpty()) h.put("Cookie", cookie);
        return executeWithHeaders(CN_HK4E_SDK + path, body == null ? "{}" : body.toString(), "POST", h);
    }

    /** 游戏记录卡片：client_type=2，k2() DS1，需要 SToken；与战绩页的 V2 签名不同。 */
    public static JSONObject cardRecordGet(String path, Map<String, String> params) throws IOException {
        String qs = query(params);
        Map<String, String> h = headers(ds1(k2()));
        return executeWithHeaders(record() + path
                + (qs.isEmpty() ? "" : "?" + qs), null, "GET", h);
    }

    /** 战绩/角色记录接口：client_type=5，DS2（salt4x() + query + body）。 */
    public static JSONObject recordGet(String path, Map<String, String> params) throws IOException {
        String qs = query(params);
        String t = String.valueOf(System.currentTimeMillis() / 1000);
        String r = rand(6);
        String ds = t + "," + r + "," + md5("salt=" + salt4x() + "&t=" + t + "&r=" + r + "&b=&q=" + qs);
        Map<String, String> h = new LinkedHashMap<>();
        h.put("Accept", "application/json");
        h.put("Origin", webstatic());
        h.put("Referer", webstatic() + "/");
        h.put("User-Agent", ua());
        h.put("X-Requested-With", packageName());
        h.put("x-rpc-app_version", appVersion());
        h.put("x-rpc-client_type", "5");
        h.put("x-rpc-device_id", deviceId());
        h.put("x-rpc-device_fp", fp());
        h.put("x-rpc-device_name", Build.DEVICE == null ? "Watch" : Build.DEVICE);
        h.put("x-rpc-device_model", Build.MODEL == null ? "Watch" : Build.MODEL);
        h.put("x-rpc-sys_version", String.valueOf(Build.VERSION.SDK_INT));
        String page = path.contains("hkrpg") ? "v5.3.2-gr-cn_#/sr"
                : (path.contains("zzz") ? "v5.3.2-gr-cn_#/zzz" : "v5.3.2-gr-cn_#/ys");
        h.put("x-rpc-page", page);
        h.put("x-rpc-tool_version", "v5.3.2-gr-cn");
        h.put("sec-fetch-site", "same-site");
        h.put("sec-fetch-mode", "cors");
        h.put("sec-fetch-dest", "empty");
        h.put("DS", ds);
        if (!Auth.cookie().isEmpty()) h.put("Cookie", Auth.cookie());
        return executeWithHeaders(record() + path
                + (qs.isEmpty() ? "" : "?" + qs), null, "GET", h);
    }

    /** 云游戏钱包查询：只认 x-rpc-combo_token，不签名、不带米游社 Cookie。 */
    public static JSONObject cloudWallet(String game, String token) throws IOException {
        String url = "zzz".equals(game)
                ? "https://cg-nap-api.mihoyo.com/nap_cn/cg/wallet/wallet/get"
                : "https://api-cloudgame.mihoyo.com/hk4e_cg_cn/wallet/wallet/get";
        Map<String, String> h = new LinkedHashMap<>();
        h.put("Accept", "*/*");
        h.put("Accept-Encoding", "gzip, deflate");
        h.put("x-rpc-combo_token", token);
        h.put("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Chrome/99.0.4844.84 Safari/537.36");
        if (!"zzz".equals(game)) h.put("Referer", "https://app.mihoyo.com");
        return executeWithHeaders(url, null, "GET", h);
    }

    /** 带自定义头的 GET（云游戏钱包等无 Cookie 请求）。 */
    public static JSONObject getWithHeaders(String url, Map<String, String> h) throws IOException {
        return executeWithHeaders(url, null, "GET", h);
    }

    public static Resp parse(String text) {
        Resp resp = new Resp();
        resp.raw = text;
        try {
            JSONObject root = new JSONObject(text);
            resp.root = root;
            resp.code = root.optInt("retcode", -1);
            resp.msg = root.optString("message", "");
            JSONObject data = root.optJSONObject("data");
            resp.data = data;
        } catch (Exception e) {
            resp.code = -1;
            resp.msg = "返回格式异常";
        }
        return resp;
    }

    private static JSONObject execute(String url, String body, String method, String ds) throws IOException {
        return executeWithHeaders(url, body, method, headers(ds));
    }

    private static JSONObject executeWithHeaders(String url, String body, String method,
                                                 Map<String, String> hs) throws IOException {
        return executeWithHeaders(url, body, method, hs, null);
    }

    private static JSONObject executeWithHeaders(String url, String body, String method,
                                                 Map<String, String> hs,
                                                 Map<String, String> responseHeaders) throws IOException {
        // GET 幂等，网络抖动时自动重试一次；POST 不重试，避免重复写入。
        int attempts = "GET".equals(method) ? 2 : 1;
        IOException last = null;
        for (int i = 0; i < attempts; i++) {
            if (responseHeaders != null) responseHeaders.clear();
            try {
                return executeOnce(url, body, method, hs, responseHeaders);
            } catch (IOException e) {
                last = e;
                if (i + 1 < attempts) {
                    try { Thread.sleep(120); } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        throw e;
                    }
                }
            }
        }
        throw last == null ? new IOException("请求失败") : last;
    }

    private static JSONObject executeOnce(String url, String body, String method,
                                          Map<String, String> hs,
                                          Map<String, String> responseHeaders) throws IOException {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            // 连接复用优先级最高：不再 disconnect，读完流即归还连接池，避免每次重新 DNS/TLS 握手。
            conn.setConnectTimeout(9000);
            conn.setReadTimeout(18000);
            conn.setRequestMethod(method);
            conn.setInstanceFollowRedirects(true);
            boolean hasEncoding = false;
            for (Map.Entry<String, String> e : hs.entrySet()) {
                if ("Accept-Encoding".equalsIgnoreCase(e.getKey())) hasEncoding = true;
                conn.setRequestProperty(e.getKey(), e.getValue());
            }
            if (!hasEncoding) conn.setRequestProperty("Accept-Encoding", "gzip");
            if (body != null && "POST".equals(method)) {
                conn.setDoOutput(true);
                conn.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
                conn.setFixedLengthStreamingMode(bytes.length);
                OutputStream os = conn.getOutputStream();
                os.write(bytes);
                os.flush();
                os.close();
            }
            int status = conn.getResponseCode();
            if (responseHeaders != null) {
                String aigis = conn.getHeaderField("x-rpc-aigis");
                if (aigis != null) responseHeaders.put("x-rpc-aigis", aigis);
                responseHeaders.put("_http_status", String.valueOf(status));
            }
            InputStream is = status >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String text = read(is, conn.getContentEncoding());
            JSONObject obj;
            try {
                obj = new JSONObject(text);
                obj.put("_http_status", status);
            } catch (Exception e) {
                JSONObject err = new JSONObject();
                try {
                    err.put("retcode", status);
                    err.put("message", "HTTP " + status + (text.length() > 80 ? "" : " " + text));
                } catch (Exception ignored) {
                }
                obj = err;
            }
            return obj;
        } catch (IOException e) {
            // 异常连接不归还连接池，直接丢弃，避免半开连接影响后续请求。
            if (conn != null) conn.disconnect();
            throw e;
        }
    }

    private static String read(InputStream is, String encoding) throws IOException {
        if (is == null) return "";
        InputStream in = is;
        String enc = encoding == null ? "" : encoding.toLowerCase();
        if (enc.contains("gzip")) in = new GZIPInputStream(is);
        else if (enc.contains("deflate")) in = new InflaterInputStream(is);
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[4096];
        int n;
        while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
        in.close();
        return new String(bos.toByteArray(), StandardCharsets.UTF_8);
    }

    public static String ds1(String salt) {
        String t = String.valueOf(System.currentTimeMillis() / 1000);
        String r = rand(6);
        return t + "," + r + "," + md5("salt=" + salt + "&t=" + t + "&r=" + r);
    }

    public static String rand(int n) {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append(chars.charAt(RND.nextInt(chars.length())));
        return sb.toString();
    }

    public static String md5(String s) {
        try {
            MessageDigest md = MessageDigest.getInstance("MD5");
            byte[] d = md.digest(s.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : d) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            return "";
        }
    }

    /** 将 Cookie 字符串拆成键值，供 WebView 注入。 */
    public static Map<String, String> parseCookie(String raw) {
        Map<String, String> map = new LinkedHashMap<>();
        if (raw == null) return map;
        for (String part : raw.split(";")) {
            int i = part.indexOf('=');
            if (i > 0) map.put(part.substring(0, i).trim(), part.substring(i + 1).trim());
        }
        return map;
    }

    public static String firstNonEmpty(String... values) {
        for (String v : values) if (v != null && !v.isEmpty()) return v;
        return "";
    }

    public static String getCookieValue(String raw, String key) {
        Map<String, String> m = parseCookie(raw);
        String v = m.get(key);
        return v == null ? "" : v;
    }
}
