package com.miyoushe.watch;

import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

import javax.crypto.Cipher;
import javax.crypto.spec.IvParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * 极验 GT3 协议客户端（从 Venus 的 GeetestV3Solver 移植）。
 *
 * <p>签到接口下发 GT3 的 gt/challenge 后，本类直接走极验服务端协议取图、提交答案，
 * 完全不依赖 Android WebView——这是 240×320 手表上 WebView 66 渲染不出验证面板时的
 * 可靠路径。加密链：载荷 → AES-128-CBC → RSA 加密 key → 自定义 6bit 字符表编码。
 *
 * <p>本类只负责协议；图片由调用方显示，答案由用户点选或由其他识别器提供。
 */
final class GeetestV3Client {
    static final class Pic {
        final String picType;
        final byte[] bytes;

        Pic(String picType, byte[] bytes) {
            this.picType = picType;
            this.bytes = bytes;
        }
    }

    private static final String RSA_PUBLIC_KEY =
            "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQDB45NNFhRGWzMFPn9I7k7IexS5"
                    + "XviJR3E9Je7L/350x5d9AtwdlFH3ndXRwQwprLaptNb7fQoCebZxnhdyVl8Jr2J3"
                    + "FZGSIa75GJnK4IwNaG10iyCjYDviMYymvCtZcGWSqSGdC/Bcn2UCOiHSMwgHJSrg"
                    + "Bm1Zzu+l8nSOqAurgQIDAQAB";
    private static final String AES_IV = "0000000000000000";
    private static final String ENCODE_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789()";
    private static final String PATH_CHARS = "()*,-./0123456789:?@ABCDEFGHIJKLMNOPQRSTUVWXYZ_abcdefghijklmnopqrstuvwxyz~";
    private static final String FINGERPRINT_PLACEHOLDER =
            "-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!-1!!";
    private static final String UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36";

    private static final String GETTYPE = "https://api.geetest.com/gettype.php";
    private static final String GET = "https://api.geetest.com/get.php";
    private static final String AJAX = "https://api.geetest.com/ajax.php";
    private static final String API_SERVER = "https://api.geevisit.com";

    private final String gt;
    private final String challenge;
    private final Random rng = new Random();
    private String aesKey;
    private String encKey;
    private List<Double> c;
    private String s;
    private String picPath;
    private String picHost;
    private long startedAt;

    GeetestV3Client(String gt, String challenge) {
        this.gt = gt;
        this.challenge = challenge;
    }

    /** 取图阶段：gettype → get.php 换 c/s → fullpage → get.php 取图 → 下载图片。 */
    Pic open() throws Exception {
        startedAt = System.currentTimeMillis();
        JSONObject typeData = getType();
        initKeys();
        getCS(typeData);
        sleep(400L + rng.nextInt(200));
        ajaxFullpage();
        JSONObject picInfo = getPic();
        String picType = picInfo.optString("pic_type", "unknown");
        if ("icon".equals(picType) && picPath.contains("80/2023-12-04T12/icon")) picType = "icon1";
        byte[] bytes = downloadPic(picPath);
        return new Pic(picType, bytes);
    }

    /** 提交答案；成功返回 validate，失败返回 null。 */
    String submit(List<String> points, long minTotalMs) throws Exception {
        long elapsed = System.currentTimeMillis() - startedAt;
        if (elapsed < minTotalMs) sleep(minTotalMs - elapsed);
        return verify(points);
    }

    private JSONObject getType() throws Exception {
        Map<String, String> params = single("gt", gt);
        params.put("callback", callback());
        String resp = get(GETTYPE, headers(), params);
        JSONObject data = parseJsonp(resp);
        if (data == null) throw new IllegalStateException("gettype returned no data");
        return data;
    }

    private void getCS(JSONObject typeData) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("gt", gt);
        payload.put("challenge", challenge);
        payload.put("offline", false);
        payload.put("new_captcha", true);
        payload.put("product", "embed");
        payload.put("width", "300px");
        payload.put("https", true);
        payload.put("protocol", "https://");
        if (typeData != null) {
            Iterator<String> it = typeData.keys();
            while (it.hasNext()) {
                String key = it.next();
                payload.put(key, typeData.opt(key));
            }
        }
        payload.put("cc", 16);
        payload.put("ww", true);
        payload.put("i", FINGERPRINT_PLACEHOLDER);

        Map<String, String> params = single("gt", gt);
        params.put("challenge", challenge);
        params.put("lang", "zh-cn");
        params.put("pt", "0");
        params.put("client_type", "web");
        params.put("callback", callback());
        params.put("w", encode(aesEncrypt(payload.toString())) + encKey);
        String resp = get(GET, headers(), params);
        JSONObject data = parseJsonp(resp);
        if (data == null || !data.has("c") || !data.has("s"))
            throw new IllegalStateException("get.php returned no c/s");
        c = new ArrayList<>();
        JSONArray ca = data.optJSONArray("c");
        if (ca != null) for (int i = 0; i < ca.length(); i++) c.add(ca.optDouble(i));
        s = data.optString("s", "");
    }

    private void ajaxFullpage() throws Exception {
        String tt = transform(encodeMousePath(syntheticShortPath(), c, s), c, s);
        JSONObject payload = new JSONObject();
        payload.put("lang", "zh-cn");
        payload.put("type", "fullpage");
        payload.put("tt", tt);
        payload.put("light", "DIV_0");
        payload.put("s", "c7c3e21112fe4f741921cb3e4ff9f7cb");
        payload.put("h", "321f9af1e098233dbd03f250fd2b5e21");
        payload.put("hh", "39bd9cad9e425c3a8f51610fd506e3b3");
        payload.put("hi", "09eb21b3ae9542a9bc1e8b63b3d9a467");
        payload.put("vip_order", -1);
        payload.put("ct", -1);
        payload.put("ep", ajaxEp());
        payload.put("passtime", 1600);
        payload.put("rp", md5(gt + challenge + s));
        payload.put("captcha_token", "2064329542");
        payload.put("tsfq", "xovrayel");

        Map<String, String> params = single("gt", gt);
        params.put("challenge", challenge);
        params.put("lang", "zh-cn");
        params.put("pt", "0");
        params.put("client_type", "web");
        params.put("callback", callback());
        params.put("w", encode(aesEncrypt(payload.toString())));
        get(AJAX, headers(), params);
    }

    private JSONObject getPic() throws Exception {
        Map<String, String> params = single("is_next", "true");
        params.put("type", "click");
        params.put("gt", gt);
        params.put("challenge", challenge);
        params.put("lang", "zh-cn");
        params.put("https", "true");
        params.put("protocol", "https://");
        params.put("offline", "false");
        params.put("product", "float");
        params.put("api_server", "api.geevisit.com");
        params.put("isPC", "true");
        params.put("autoReset", "true");
        params.put("width", "100%");
        params.put("callback", callback());
        String resp = get(API_SERVER + "/get.php", headers(), params);
        JSONObject data = parseJsonp(resp);
        if (data == null || !data.has("pic")) throw new IllegalStateException("get.php(pic) returned no pic");
        picPath = data.optString("pic", "");
        if (data.has("resource_servers")) {
            JSONArray servers = data.optJSONArray("resource_servers");
            if (servers != null && servers.length() > 0) {
                String host = servers.optString(0, "");
                picHost = host.endsWith("/") ? host.substring(0, host.length() - 1) : host;
            }
        }
        return data;
    }

    private byte[] downloadPic(String path) throws Exception {
        if (path == null || path.isEmpty()) throw new IllegalStateException("pic path empty");
        String host = picHost != null && !picHost.isEmpty() ? picHost : "static.geetest.com";
        String url = "https://" + host + (path.startsWith("/") ? path : "/" + path);
        HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
        conn.setRequestMethod("GET");
        conn.setRequestProperty("User-Agent", UA);
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        try {
            if (conn.getResponseCode() != 200) throw new IllegalStateException("pic http " + conn.getResponseCode());
            return readAll(conn.getInputStream());
        } finally {
            conn.disconnect();
        }
    }

    private String verify(List<String> points) throws Exception {
        String a = join(points);
        String tt = encodeMousePath(syntheticAnswerPath(), c, s);
        long passtime = 1600;

        JSONObject ep = new JSONObject();
        JSONArray ca = new JSONArray();
        long[][] caPairs = {{524, 209, 0, 1819}, {558, 299, 0, 428}, {563, 95, 0, 952}, {670, 407, 3, 892}};
        for (long[] p : caPairs) {
            JSONObject o = new JSONObject();
            o.put("x", p[0]);
            o.put("y", p[1]);
            o.put("t", p[2]);
            o.put("dt", p[3]);
            ca.put(o);
        }
        ep.put("ca", ca);
        ep.put("v", "3.1.0");
        ep.put("$_FB", false);
        ep.put("me", true);
        ep.put("tm", verifyTm());

        JSONObject payload = new JSONObject();
        payload.put("lang", "zh-cn");
        payload.put("passtime", passtime);
        payload.put("a", a);
        payload.put("pic", picPath);
        payload.put("tt", tt);
        payload.put("ep", ep);
        payload.put("h9s9", "1816378497");
        payload.put("rp", md5(gt + challenge + passtime));

        Map<String, String> params = single("gt", gt);
        params.put("challenge", challenge);
        params.put("lang", "zh-cn");
        params.put("pt", "0");
        params.put("client_type", "web");
        params.put("w", encode(aesEncrypt(payload.toString())) + encKey);
        String resp = get(API_SERVER + "/ajax.php", headers(), params);
        JSONObject data = parseJsonp(resp);
        if (data != null && data.has("validate")) return data.optString("validate", "");
        return null;
    }

    // ==================== 加密与编码 ====================

    private void initKeys() throws Exception {
        StringBuilder kb = new StringBuilder();
        for (int i = 0; i < 4; i++) {
            int v = (int) ((1.0 + rng.nextDouble()) * 65536);
            String hex = Integer.toHexString(v);
            kb.append(hex, 1, hex.length());
        }
        aesKey = kb.toString();

        KeyFactory kf = KeyFactory.getInstance("RSA");
        PublicKey pub = kf.generatePublic(new X509EncodedKeySpec(Base64.decode(RSA_PUBLIC_KEY, Base64.DEFAULT)));
        Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
        cipher.init(Cipher.ENCRYPT_MODE, pub);
        encKey = toHex(cipher.doFinal(aesKey.getBytes(StandardCharsets.UTF_8)));
    }

    private byte[] aesEncrypt(String content) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/CBC/PKCS5Padding");
        cipher.init(Cipher.ENCRYPT_MODE,
                new SecretKeySpec(aesKey.getBytes(StandardCharsets.UTF_8), "AES"),
                new IvParameterSpec(AES_IV.getBytes(StandardCharsets.UTF_8)));
        return cipher.doFinal(content.getBytes(StandardCharsets.UTF_8));
    }

    private static String md5(String text) throws Exception {
        byte[] digest = MessageDigest.getInstance("MD5").digest(text.getBytes(StandardCharsets.UTF_8));
        return toHex(digest);
    }

    private static String toHex(byte[] bytes) {
        StringBuilder sb = new StringBuilder(bytes.length * 2);
        for (byte b : bytes) sb.append(String.format(Locale.US, "%02x", b));
        return sb.toString();
    }

    private static String encode(byte[] input) {
        StringBuilder out = new StringBuilder();
        String padding = "";
        for (int i = 0; i < input.length; i += 3) {
            int chunkLen = Math.min(3, input.length - i);
            int b0 = input[i] & 0xFF;
            int b1 = chunkLen >= 2 ? input[i + 1] & 0xFF : 0;
            int b2 = chunkLen == 3 ? input[i + 2] & 0xFF : 0;
            int value = (b0 << 16) + (b1 << 8) + b2;
            out.append(encodeChar(transformValue(value, 7274496)));
            out.append(encodeChar(transformValue(value, 9483264)));
            if (chunkLen >= 2) out.append(encodeChar(transformValue(value, 19220)));
            if (chunkLen == 3) out.append(encodeChar(transformValue(value, 235)));
            padding = chunkLen == 3 ? "" : chunkLen == 2 ? "." : "..";
        }
        return out + padding;
    }

    private static int transformValue(int value, int bitMask) {
        int result = 0;
        for (int r = 23; r >= 0; r--) {
            if (((bitMask >> r) & 1) != 0) result = (result << 1) + ((value >> r) & 1);
        }
        return result;
    }

    private static char encodeChar(int index) {
        return index >= 0 && index < ENCODE_CHARS.length() ? ENCODE_CHARS.charAt(index) : '.';
    }

    // ==================== 轨迹编码 ====================

    private static String encodeMousePath(List<Object[]> path, List<Double> c, String s) {
        return postprocessFixed(process(preprocess(path)), c, s);
    }

    private static List<Object[]> preprocess(List<Object[]> path) {
        if (path == null || path.isEmpty()) return new ArrayList<>();
        String source = null;
        for (Object[] e : path) {
            if (e != null && e.length > 4 && e[4] != null) {
                source = String.valueOf(e[4]);
                break;
            }
        }
        List<Object[]> filtered = path;
        if (source != null && !source.isEmpty()) {
            String prefix = null;
            for (String cand : new String[]{"mouse", "touch", "pointer", "MSPointer"}) {
                if (source.startsWith(cand)) prefix = cand;
            }
            if (prefix != null) {
                filtered = new ArrayList<>();
                for (Object[] e : path) {
                    String type = String.valueOf(e[0]);
                    if (type.equals("move") || type.equals("down") || type.equals("up")) {
                        String v = e.length > 4 && e[4] != null ? String.valueOf(e[4]) : "";
                        if (!v.startsWith(prefix)) continue;
                    }
                    filtered.add(e);
                }
            }
        }
        long prevX = 0, prevY = 0, prevTs = 0;
        List<Object[]> out = new ArrayList<>();
        int count = filtered.size();
        int start = count < 300 ? 0 : count - 300;
        for (int i = start; i < count; i++) {
            Object[] e = filtered.get(i);
            String h = String.valueOf(e[0]);
            if (h.equals("down") || h.equals("move") || h.equals("up") || h.equals("scroll")) {
                long x = ((Number) e[1]).longValue();
                long y = ((Number) e[2]).longValue();
                long ts = ((Number) e[3]).longValue();
                long dt = prevTs != 0 ? clampShort(ts - prevTs) : 0;
                out.add(new Object[]{h, new long[]{clampShort(x - prevX), clampShort(y - prevY)}, dt});
                prevX = x;
                prevY = y;
                prevTs = ts;
            } else if (h.equals("blur") || h.equals("focus") || h.equals("unload")) {
                long v = ((Number) e[1]).longValue();
                out.add(new Object[]{h, clampShort(prevTs != 0 ? clampShort(v - prevTs) : 0)});
                prevTs = v;
            }
        }
        return out;
    }

    private static long clampShort(long v) {
        if (v > 32767) return 32767;
        if (v < -32767) return -32767;
        return v;
    }

    private static String process(List<Object[]> pp) {
        List<String> names = new ArrayList<>();
        List<Long> pos = new ArrayList<>();
        List<Long> rx = new ArrayList<>(), ry = new ArrayList<>();
        for (Object[] e : pp) {
            names.add(String.valueOf(e[0]));
            if (e.length == 2) pos.add(((Number) e[1]).longValue());
            else pos.add(((Number) e[2]).longValue());
            if (e.length == 3) {
                long[] d = (long[]) e[1];
                rx.add(d[0]);
                ry.add(d[1]);
            }
        }
        String bits = d(names) + g(pos, false) + g(rx, true) + g(ry, true);
        if (bits.length() % 6 != 0) bits += pad(0, 6 - bits.length() % 6);
        return u(bits);
    }

    private static String d(List<String> names) {
        List<Integer> t = new ArrayList<>();
        int n = names.size(), r = 0;
        while (r < n) {
            String name = names.get(r);
            int s = 0;
            while (true) {
                if (s >= 16) break;
                int o = r + s + 1;
                if (o >= n) break;
                if (!names.get(o).equals(name)) break;
                s++;
            }
            r += 1 + s;
            int code = codeOf(name);
            if (s != 0) {
                t.add(code | 8);
                t.add(s - 1);
            } else {
                t.add(code);
            }
        }
        StringBuilder out = new StringBuilder(pad(n | 32768, 16));
        for (int v : t) out.append(pad(v, 4));
        return out.toString();
    }

    private static int codeOf(String name) {
        switch (name) {
            case "move": return 0;
            case "down": return 1;
            case "up": return 2;
            case "scroll": return 3;
            case "focus": return 4;
            case "blur": return 5;
            case "unload": return 6;
            default: return 7;
        }
    }

    private static String g(List<Long> input, boolean signed) {
        List<Long> e = new ArrayList<>();
        int n = input.size(), r = 0;
        while (r < n) {
            int s = 1;
            long o = input.get(r);
            long abs = Math.abs(o);
            while (true) {
                if (n <= r + s) break;
                if (input.get(r + s) != o) break;
                if (abs >= 127 || s >= 127) break;
                s++;
            }
            if (s > 1) e.add((o < 0 ? 49152 : 32768) | ((long) s << 7) | abs);
            else e.add(o);
            r += s;
        }
        StringBuilder sBits = new StringBuilder(), oBits = new StringBuilder();
        for (long v : e) {
            int bits = (int) Math.ceil(Math.log(Math.abs(v) + 1) / Math.log(16));
            if (bits == 0) bits = 1;
            sBits.append(pad(bits - 1, 2));
            oBits.append(pad(Math.abs(v), bits * 4));
        }
        StringBuilder signs = new StringBuilder();
        if (signed) {
            for (long v : e) {
                if (v != 0 && (v >> 15) != 1) signs.append(v < 0 ? '1' : '0');
            }
        }
        return pad(e.size() | 32768, 16) + sBits + oBits + signs;
    }

    private static String pad(long e, int t) {
        String n = Long.toBinaryString(e);
        StringBuilder r = new StringBuilder();
        int i = n.length() + 1;
        while (i <= t) {
            i++;
            r.append('0');
        }
        return r + n;
    }

    private static String u(String e) {
        StringBuilder t = new StringBuilder();
        int n = e.length() / 6;
        for (int r = 0; r < n; r++) {
            t.append(PATH_CHARS.charAt(Integer.parseInt(e.substring(6 * r, 6 * (r + 1)), 2)));
        }
        return t.toString();
    }

    private static String postprocessFixed(String e, List<Double> c, String s) {
        if (c == null || c.size() < 5 || s == null || s.isEmpty()) return e;
        double a0 = c.get(0), a2 = c.get(2), a4 = c.get(4);
        StringBuilder out = new StringBuilder(e);
        int i = 0;
        while (i + 2 <= s.length()) {
            String hex = s.substring(i, i + 2);
            i += 2;
            int v = Integer.parseInt(hex, 16);
            int at = (int) ((a0 * v * v + a2 * v + a4) % e.length());
            out.insert(at, (char) v);
        }
        return out.toString();
    }

    private static String transform(String e, List<Double> c, String s) {
        if (c == null || c.size() < 5 || s == null || s.isEmpty()) return e;
        double a0 = c.get(0), a2 = c.get(2), a4 = c.get(4);
        StringBuilder out = new StringBuilder(e);
        int i = 0;
        while (i + 2 <= s.length()) {
            String hex = s.substring(i, i + 2);
            i += 2;
            int v = Integer.parseInt(hex, 16);
            int at = (int) ((a0 * v * v + a2 * v + a4) % out.length());
            out.insert(at, (char) v);
        }
        return out.toString();
    }

    // ==================== 合成轨迹与指纹 ====================

    private static List<Object[]> syntheticShortPath() {
        long base = System.currentTimeMillis();
        List<Object[]> path = new ArrayList<>();
        path.add(move(385, 313, base, "pointermove"));
        path.add(move(385, 315, base + 2, "pointermove"));
        path.add(move(386, 315, base + 10, "pointermove"));
        path.add(move(387, 315, base + 18, "pointermove"));
        path.add(move(387, 316, base + 24, "pointermove"));
        path.add(move(388, 316, base + 40, "pointermove"));
        path.add(move(388, 317, base + 54, "pointermove"));
        path.add(move(388, 317, base + 422, "pointerdown"));
        path.add(new Object[]{"focus", base + 423});
        path.add(move(388, 317, base + 468, "pointerup"));
        return path;
    }

    private static List<Object[]> syntheticAnswerPath() {
        long base = System.currentTimeMillis();
        List<Object[]> path = new ArrayList<>();
        int x = 40, y = 620;
        for (int i = 0; i < 40; i++) {
            x += 6 + (i % 5);
            y += i % 2 == 0 ? -3 : 2;
            path.add(move(x, y, base + i * 12, "pointermove"));
        }
        path.add(move(x + 2, y, base + 500, "pointerdown"));
        for (int i = 0; i < 6; i++) path.add(move(x + 2 + i, y + 1, base + 510 + i * 15, "pointermove"));
        path.add(move(x + 8, y + 1, base + 610, "pointerup"));
        return path;
    }

    private static Object[] move(int x, int y, long ts, String source) {
        return new Object[]{"move", x, y, ts, source};
    }

    private static JSONObject ajaxEp() throws Exception {
        long now = System.currentTimeMillis();
        JSONObject ep = new JSONObject();
        ep.put("v", "9.2.0-guwyxh");
        ep.put("te", false);
        ep.put("me", true);
        ep.put("ven", "Google Inc. (Intel)");
        ep.put("ren", "ANGLE (Intel, Intel(R) Iris(R) Xe Graphics (0x0000A7A0) Direct3D11 vs_5_0 ps_5_0, D3D11)");
        JSONArray fp = new JSONArray();
        fp.put("scroll");
        fp.put(0);
        fp.put(1602);
        fp.put(now - 300000);
        fp.put(JSONObject.NULL);
        ep.put("fp", fp);
        JSONArray lp = new JSONArray();
        lp.put("up");
        lp.put(386);
        lp.put(217);
        lp.put(now - 200000);
        lp.put("pointerup");
        ep.put("lp", lp);
        JSONObject em = new JSONObject();
        em.put("ph", 0);
        em.put("cp", 0);
        em.put("ek", "11");
        em.put("wd", 1);
        em.put("nt", 0);
        em.put("si", 0);
        em.put("sc", 0);
        ep.put("em", em);
        ep.put("tm", tmFrom(now, 0, 238, 251, 0, 0, 1, 1, 1, 6, 112, 19, 112, 234, 236, 258, 948, 948, 950, 3067, 3067, 3069));
        ep.put("dnf", "dnf");
        ep.put("by", 0);
        return ep;
    }

    private static JSONObject verifyTm() throws Exception {
        long now = System.currentTimeMillis();
        return tmFrom(now, 0, 202, 210, 0, 0, 1, 1, 1, 10, 20, 0, 10, 198, 200, 215, 346, 346, 348, 1665, 1665, 1666);
    }

    private static JSONObject tmFrom(long base, int... deltas) throws Exception {
        String[] keys = {"a", "b", "c", "d", "e", "f", "g", "h", "i", "j", "k",
                "l", "m", "n", "o", "p", "q", "r", "s", "t", "u"};
        JSONObject tm = new JSONObject();
        for (int i = 0; i < keys.length; i++) {
            long v = (i == 3 || i == 4 || i == 10) ? 0 : base + deltas[i];
            tm.put(keys[i], v);
        }
        return tm;
    }

    // ==================== HTTP 与工具 ====================

    private static String get(String url, Map<String, String> headers, Map<String, String> params) throws Exception {
        String full = buildUrl(url, params);
        HttpURLConnection conn = (HttpURLConnection) new URL(full).openConnection();
        conn.setRequestMethod("GET");
        conn.setConnectTimeout(15000);
        conn.setReadTimeout(20000);
        conn.setRequestProperty("Accept-Encoding", "identity");
        if (headers != null) for (Map.Entry<String, String> e : headers.entrySet())
            conn.setRequestProperty(e.getKey(), e.getValue());
        try {
            int code = conn.getResponseCode();
            InputStream in = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
            String body = new String(readAll(in), StandardCharsets.UTF_8);
            if (code >= 400) throw new IllegalStateException("http " + code + ": " + body);
            return body;
        } finally {
            conn.disconnect();
        }
    }

    private static byte[] readAll(InputStream in) throws Exception {
        if (in == null) return new byte[0];
        ByteArrayOutputStream out = new ByteArrayOutputStream(8192);
        byte[] buf = new byte[8192];
        int n;
        while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        in.close();
        return out.toByteArray();
    }

    private static String buildUrl(String base, Map<String, String> params) throws Exception {
        if (params == null || params.isEmpty()) return base;
        StringBuilder sb = new StringBuilder(base);
        sb.append(base.contains("?") ? '&' : '?');
        boolean first = true;
        for (Map.Entry<String, String> e : params.entrySet()) {
            if (!first) sb.append('&');
            first = false;
            sb.append(URLEncoder.encode(e.getKey(), "UTF-8")).append('=')
                    .append(URLEncoder.encode(e.getValue() == null ? "" : e.getValue(), "UTF-8"));
        }
        return sb.toString();
    }

    private static Map<String, String> headers() {
        Map<String, String> h = new LinkedHashMap<>();
        h.put("User-Agent", UA);
        h.put("Referer", "https://webstatic.mihoyo.com/");
        return h;
    }

    private static Map<String, String> single(String k, String v) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put(k, v);
        return m;
    }

    private static String join(List<String> points) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < points.size(); i++) {
            if (i > 0) sb.append(',');
            sb.append(points.get(i));
        }
        return sb.toString();
    }

    private static String callback() {
        return "geetest_" + System.currentTimeMillis();
    }

    private static JSONObject parseJsonp(String resp) throws Exception {
        if (resp == null) return null;
        int start = resp.indexOf('(');
        int end = resp.lastIndexOf(')');
        String body = start >= 0 && end > start ? resp.substring(start + 1, end) : resp;
        JSONObject obj = new JSONObject(body);
        Object data = obj.opt("data");
        return data instanceof JSONObject ? (JSONObject) data : obj;
    }

    private static void sleep(long ms) throws InterruptedException {
        if (ms > 0) Thread.sleep(ms);
    }

    static String describe(Throwable t) {
        return t == null ? "unknown" : (t.getMessage() != null ? t.getMessage() : t.getClass().getSimpleName());
    }
}
