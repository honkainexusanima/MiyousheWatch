package com.miyoushe.watch.scan;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/** 扫码确认所需的两个米哈游接口：通行证网页登录码 / hk4e-sdk 游戏登录码。 */
final class QrApi {
    private static final String PASSPORT = "https://passport-api.mihoyo.com";
    private static final String GAME_SDK = "https://hk4e-sdk.mihoyo.com";

    static final class ApiException extends Exception {
        final int code;
        ApiException(int code, String msg) {
            super(msg);
            this.code = code;
        }
    }

    private final SessionClient.Session session;

    QrApi(SessionClient.Session s) {
        this.session = s;
    }

    void webScan(String ticket, String tokenTypes) throws Exception {
        webCall("/account/ma-cn-passport/app/scanQRLogin", ticket, tokenTypes);
    }

    void webConfirm(String ticket, String tokenTypes) throws Exception {
        webCall("/account/ma-cn-passport/app/confirmQRLogin", ticket, tokenTypes);
    }

    private void webCall(String path, String ticket, String tokenTypes) throws Exception {
        JSONObject body = new JSONObject();
        body.put("ticket", ticket);
        JSONArray types = new JSONArray();
        String raw = tokenTypes == null ? "" : tokenTypes.trim();
        if (raw.isEmpty()) raw = "1";
        for (String part : raw.split(",")) {
            try {
                types.put(Integer.parseInt(part.trim()));
            } catch (Exception ignored) {
            }
        }
        if (types.length() == 0) types.put(1);
        body.put("token_types", types);

        String text = body.toString();
        String t = String.valueOf(System.currentTimeMillis() / 1000);
        String r = rand(6);
        String ds = t + "," + r + "," + md5("salt=" + session.salt4x + "&t=" + t
                + "&r=" + r + "&b=" + text + "&q=");

        Map<String, String> h = new LinkedHashMap<>();
        h.put("Accept", "*/*");
        h.put("Accept-Language", "zh-cn");
        h.put("Content-Type", "application/json");
        h.put("User-Agent", "Mozilla/5.0 miHoYoBBS/" + session.appVersion + " Capture/2.2.0");
        h.put("x-rpc-client_type", "3");
        h.put("x-rpc-app_version", session.appVersion);
        h.put("x-rpc-sdk_version", session.appVersion);
        h.put("x-rpc-account_version", session.appVersion);
        h.put("x-rpc-app_id", session.appId);
        h.put("x-rpc-game_biz", "bbs_cn");
        h.put("x-rpc-device_id", session.deviceId);
        h.put("x-rpc-device_fp", session.deviceFp);
        h.put("x-rpc-device_name", "Watch");
        h.put("x-rpc-device_model", "Watch");
        h.put("Cookie", session.cookie);
        h.put("DS", ds);
        post(PASSPORT + path, text, h);
    }

    void gameScan(String ticket, String appId, String bizKey) throws Exception {
        gameCall("/hk4e_cn/combo/panda/qrcode/scan", ticket, appId, bizKey);
    }

    void gameConfirm(String ticket, String appId, String bizKey) throws Exception {
        gameCall("/hk4e_cn/combo/panda/qrcode/confirm", ticket, appId, bizKey);
    }

    private void gameCall(String path, String ticket, String appId, String bizKey) throws Exception {
        JSONObject body = new JSONObject();
        body.put("app_id", appId == null || appId.isEmpty() ? "4" : appId);
        body.put("device", session.deviceId);
        body.put("ticket", ticket);
        if (bizKey != null && !bizKey.isEmpty()) body.put("biz_key", bizKey);

        Map<String, String> h = new LinkedHashMap<>();
        h.put("Accept", "application/json");
        h.put("Content-Type", "application/json");
        h.put("User-Agent", session.ua);
        h.put("x-rpc-app_id", session.appId);
        h.put("x-rpc-client_type", "2");
        h.put("x-rpc-app_version", session.appVersion);
        h.put("x-rpc-device_id", session.deviceId);
        h.put("x-rpc-device_fp", session.deviceFp);
        h.put("x-rpc-device_name", "Watch");
        h.put("x-rpc-device_model", "Watch");
        h.put("x-rpc-game_biz", "bbs_cn");
        h.put("Cookie", session.cookie);
        post(GAME_SDK + path, body.toString(), h);
    }

    private static void post(String url, String body, Map<String, String> headers) throws Exception {
        HttpURLConnection conn = null;
        InputStream in = null;
        OutputStream out = null;
        ByteArrayOutputStream bo = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(15000);
            conn.setReadTimeout(30000);
            conn.setRequestMethod("POST");
            conn.setDoOutput(true);
            for (Map.Entry<String, String> e : headers.entrySet()) {
                conn.setRequestProperty(e.getKey(), e.getValue());
            }
            out = conn.getOutputStream();
            out.write(body.getBytes(StandardCharsets.UTF_8));
            out.flush();
            int code = conn.getResponseCode();
            in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            bo = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while (in != null && (n = in.read(buf)) > 0) bo.write(buf, 0, n);
            String text = new String(bo.toByteArray(), StandardCharsets.UTF_8);
            JSONObject root = new JSONObject(text);
            int retcode = root.optInt("retcode", -1);
            if (retcode != 0) {
                String msg = root.optString("message", "");
                throw new ApiException(retcode, msg);
            }
        } finally {
            try { if (out != null) out.close(); } catch (Exception ignored) {}
            try { if (in != null) in.close(); } catch (Exception ignored) {}
            if (conn != null) conn.disconnect();
        }
    }

    private static String rand(int n) {
        String chars = "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";
        Random r = new Random();
        StringBuilder sb = new StringBuilder(n);
        for (int i = 0; i < n; i++) sb.append(chars.charAt(r.nextInt(chars.length())));
        return sb.toString();
    }

    private static String md5(String s) throws Exception {
        MessageDigest d = MessageDigest.getInstance("MD5");
        byte[] bytes = d.digest(s.getBytes(StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) {
            sb.append(Character.forDigit((b >> 4) & 0xF, 16));
            sb.append(Character.forDigit(b & 0xF, 16));
        }
        return sb.toString();
    }
}
