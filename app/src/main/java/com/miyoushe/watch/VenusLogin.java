package com.miyoushe.watch;

import android.app.Activity;
import android.util.Base64;

import org.json.JSONArray;
import org.json.JSONObject;

import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.spec.X509EncodedKeySpec;
import java.util.HashMap;
import java.util.Map;

import javax.crypto.Cipher;

/**
 * Venus 源码登录组件（国服）：账号密码 / 短信验证码 / 扫码 / Cookie。
 * 密码与短信均使用账号 SDK RSA 公钥，登录后统一换 LToken + CookieToken 并写入 Venus 独立登录态。
 */
public final class VenusLogin {
    private static final String RSA_KEY =
            "MIGfMA0GCSqGSIb3DQEBAQUAA4GNADCBiQKBgQDDvekdPMHN3AYhm/vktJT+YJr7"
                    + "cI5DcsNKqdsx5DZX0gDuWFuIjzdwButrIYPNmRJ1G8ybDIF7oDW2eEpm5sMbL9zs"
                    + "9ExXCdvqrn51qELbqj0XxtMTIpaCHFSI50PfPpTFV9Xt/hmyVwokoOXFlAEgCn+Q"
                    + "CgGs52bFoYMtyi+xEQIDAQAB";
    private static final String PASSWORD_PATH = "/account/ma-cn-passport/app/loginByPassword";
    private static final String SMS_CREATE_PATH = "/account/ma-cn-verifier/verifier/createLoginCaptcha";
    private static final String SMS_LOGIN_PATH = "/account/ma-cn-passport/app/loginByMobileCaptcha";

    private VenusLogin() {}

    public static final class Result {
        public String stoken;
        public String mid;
        public String aid;
    }

    public static final class SmsCaptcha {
        public String actionType;
        public int countdown;
    }

    /** 极验 v4 任务：session_id + captchaId + 验证形式。 */
    public static final class AigisInfo {
        public String sessionId = "";
        public String captchaId = "";
        public String riskType = "";
        public boolean useV4;
    }

    /** 账号密码登录，阻塞调用；-3101 时自动弹极验并在通过后重提。 */
    public static Result password(Activity activity, String account, String password) throws Exception {
        return password(activity, account, password, true);
    }

    /** 账号密码登录；venus=false 时保存为主客户端账号。 */
    public static Result password(Activity activity, String account, String password, boolean venus) throws Exception {
        String body = "{\"account\":" + JSONObject.quote(rsa(account))
                + ",\"password\":" + JSONObject.quote(rsa(password)) + "}";
        Map<String, String> responseHeaders = new HashMap<>();
        JSONObject root = Http.postPassportPassword(body, "", responseHeaders);
        int code = root.optInt("retcode", -1);
        String aigisHeader = responseHeaders.get("x-rpc-aigis");
        if (code == -3101 || (aigisHeader != null && !aigisHeader.isEmpty())) {
            AigisInfo info = parseAigis(aigisHeader);
            if (info == null || !info.useV4 || info.captchaId.isEmpty() || info.sessionId.isEmpty()) {
                throw new RuntimeException("登录需要人机验证，但未解析到极验参数；请改用扫码或 Cookie 登录");
            }
            String validate = VenusCaptcha.solve(activity, info);
            if (validate == null || validate.isEmpty()) {
                throw new RuntimeException("极验未完成或已关闭，请重试");
            }
            String aigis = info.sessionId + ";" + Base64.encodeToString(
                    validate.getBytes(StandardCharsets.UTF_8), Base64.NO_WRAP);
            root = Http.postPassportPassword(body, aigis, null);
        }
        check(root, "账号密码登录");
        Result r = parse(root);
        save(r, venus);
        return r;
    }

    /** 解析 x-rpc-aigis：外层数组，data 是嵌套 JSON 字符串。 */
    private static AigisInfo parseAigis(String header) {
        if (header == null || header.isEmpty()) return null;
        try {
            JSONObject outer;
            String t = header.trim();
            if (t.startsWith("[")) {
                JSONArray arr = new JSONArray(t);
                outer = arr.optJSONObject(0);
            } else {
                outer = new JSONObject(t);
            }
            if (outer == null) return null;
            AigisInfo info = new AigisInfo();
            info.sessionId = outer.optString("session_id", "");
            JSONObject data = new JSONObject(outer.optString("data", "{}"));
            info.captchaId = data.optString("gt", "");
            info.riskType = data.optString("risk_type", "");
            info.useV4 = data.optBoolean("use_v4", false);
            return info;
        } catch (Exception e) {
            return null;
        }
    }

    /** 发送短信验证码，阻塞调用。 */
    public static SmsCaptcha sendSms(String phone) throws Exception {
        String body = "{\"area_code\":" + JSONObject.quote(rsa("+86"))
                + ",\"mobile\":" + JSONObject.quote(rsa(phone)) + "}";
        JSONObject root = Http.postPassportSms(SMS_CREATE_PATH, body, "");
        check(root, "短信验证码发送");
        JSONObject data = root.optJSONObject("data");
        if (data == null) throw new RuntimeException("短信接口无 data");
        SmsCaptcha c = new SmsCaptcha();
        c.actionType = data.optString("action_type", "");
        c.countdown = data.optInt("countdown", 60);
        if (c.actionType.isEmpty()) throw new RuntimeException("短信接口缺少 action_type");
        return c;
    }

    /** 短信验证码登录，阻塞调用。 */
    public static Result sms(String phone, String code, String actionType) throws Exception {
        return sms(phone, code, actionType, true);
    }

    /** 短信验证码登录；venus=false 时保存为主客户端账号。 */
    public static Result sms(String phone, String code, String actionType, boolean venus) throws Exception {
        String body = "{\"area_code\":" + JSONObject.quote(rsa("+86"))
                + ",\"mobile\":" + JSONObject.quote(rsa(phone))
                + ",\"action_type\":" + JSONObject.quote(actionType)
                + ",\"captcha\":" + JSONObject.quote(code) + "}";
        JSONObject root = Http.postPassportSms(SMS_LOGIN_PATH, body, "");
        check(root, "短信验证码登录");
        Result r = parse(root);
        save(r, venus);
        return r;
    }

    private static void check(JSONObject root, String what) {
        int code = root.optInt("retcode", -1);
        if (code == 0) return;
        String msg = root.optString("message", "");
        if (code == -3101) throw new RuntimeException(what + "需要人机验证，请改用扫码或 Cookie 登录");
        throw new RuntimeException(what + "失败：" + code + (msg.isEmpty() ? "" : " " + msg));
    }

    private static Result parse(JSONObject root) {
        JSONObject data = root.optJSONObject("data");
        if (data == null) throw new RuntimeException("登录响应无 data");
        JSONObject token = data.optJSONObject("token");
        String stoken = token == null ? "" : token.optString("token", "");
        JSONObject user = data.optJSONObject("user_info");
        String mid = user == null ? "" : user.optString("mid", "");
        String aid = user == null ? "" : user.optString("aid", "");
        if (stoken.isEmpty()) throw new RuntimeException("登录响应无 stoken");
        if (mid.isEmpty()) throw new RuntimeException("登录响应无 mid");
        Result r = new Result();
        r.stoken = stoken;
        r.mid = mid;
        r.aid = aid.isEmpty() ? mid : aid;
        return r;
    }

    /** 统一收尾：换 LToken / CookieToken，校验资料后按登录域保存。 */
    private static void save(Result r, boolean venus) throws Exception {
        String ltoken = Http.exchangeToken(r.stoken, r.mid, 2);
        String cookieToken = Http.exchangeToken(r.stoken, r.mid, 4);
        StringBuilder c = new StringBuilder();
        append(c, "stoken", r.stoken);
        append(c, "ltoken", ltoken);
        append(c, "ltoken_v2", ltoken);
        append(c, "mid", r.mid);
        append(c, "stuid", r.aid);
        append(c, "ltuid", r.aid);
        append(c, "account_id", r.aid);
        append(c, "ltuid_v2", r.aid);
        append(c, "account_id_v2", r.aid);
        append(c, "cookie_token", cookieToken);
        append(c, "cookie_token_v2", cookieToken);
        Auth.setVenus(venus);
        Auth.setRuntimeCookie(c.toString());
        Model.User u = Api.selfInfo();
        if (venus) VenusAuth.saveAccount(Auth.cookie(), u);
        else Auth.saveAccount(Auth.cookie(), u);
    }

    private static void append(StringBuilder sb, String key, String value) {
        if (value == null || value.isEmpty()) return;
        if (sb.length() > 0) sb.append(';');
        sb.append(key).append('=').append(value);
    }

    private static String rsa(String plain) throws Exception {
        PublicKey key = KeyFactory.getInstance("RSA").generatePublic(
                new X509EncodedKeySpec(Base64.decode(RSA_KEY, Base64.DEFAULT)));
        Cipher cipher = Cipher.getInstance("RSA/ECB/PKCS1Padding");
        cipher.init(Cipher.ENCRYPT_MODE, key);
        return Base64.encodeToString(cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8)), Base64.NO_WRAP);
    }
}
