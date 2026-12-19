package com.miyoushe.watch;

/** 当前请求使用的登录态：主客户端 / Venus 独立登录。 */
public final class Auth {
    private static volatile boolean venus;
    /** 后台签到线程绑定自己的登录态，避免用户回到主客户端后 onResume 把模式切走。 */
    private static final ThreadLocal<Boolean> BOUND = new ThreadLocal<>();
    /** 临时改用另一份 Cookie（签到工具账号失效时回落到主客户端账号）。 */
    private static final ThreadLocal<String> OVERRIDE = new ThreadLocal<>();

    private Auth() {}

    public static void bindVenus(boolean value) {
        BOUND.set(value);
    }

    public static void unbind() {
        BOUND.remove();
        OVERRIDE.remove();
    }

    /** 本次线程后续请求改用指定 Cookie；传空串解除。 */
    public static void bindCookie(String cookie) {
        if (cookie == null || cookie.trim().isEmpty()) OVERRIDE.remove();
        else OVERRIDE.set(cookie);
    }

    public static boolean hasCookieOverride() {
        return OVERRIDE.get() != null;
    }

    private static boolean venusMode() {
        Boolean b = BOUND.get();
        return b != null ? b : venus;
    }

    /** 进入主客户端页面时关闭；进入 Venus 相关页面时开启。 */
    public static void setVenus(boolean value) {
        venus = value;
    }

    public static boolean isVenus() {
        return venusMode();
    }

    public static boolean loggedIn() {
        return venusMode() ? VenusAuth.loggedIn() : Prefs.loggedIn();
    }

    public static String cookie() {
        String o = OVERRIDE.get();
        if (o != null) return o;
        return venusMode() ? VenusAuth.cookie() : Prefs.cookie();
    }

    /**
     * 社区写操作前的登录态体检。返回空串表示可以发请求；非空是给用户看的原因。
     * 扫码登录拿到的 Cookie 往往只有 stoken/mid，缺 ltoken、cookie_token 时
     * 社区接口会直接回 not login，这里先用 stoken 换票补齐再继续。
     */
    public static String bbsPreflight() {
        String raw = cookie();
        if (raw == null || raw.trim().isEmpty()) {
            return venusMode() ? "未登录：签到工具账号为空" : "未登录：请先登录米游社账号";
        }
        String ct = Http.firstNonEmpty(Http.getCookieValue(raw, "cookie_token"),
                Http.getCookieValue(raw, "cookie_token_v2"));
        String lt = Http.firstNonEmpty(Http.getCookieValue(raw, "ltoken"),
                Http.getCookieValue(raw, "ltoken_v2"));
        if (ct.isEmpty() || lt.isEmpty()) {
            if (Api.refreshCookieToken()) return "";
            if (ct.isEmpty() && lt.isEmpty()) return "登录失效：Cookie 缺 ltoken，请重新登录";
        }
        return "";
    }

    /** 服务端把登录失效放在各种 code / message 里，统一识别，避免界面出现 not login 原文。 */
    public static boolean isLoginError(int code, String message) {
        if (code == -100 || code == 10001 || code == 110) return true;
        if (message == null) return false;
        String m = message.toLowerCase();
        return m.contains("not login") || m.contains("login expired")
                || message.contains("登录失效") || message.contains("未登录");
    }

    public static void setRuntimeCookie(String cookie) {
        if (venusMode()) VenusAuth.setRuntimeCookie(cookie);
        else Prefs.setRuntimeCookie(cookie);
    }

    public static void saveAccount(String cookie, Model.User u) {
        if (venusMode()) VenusAuth.saveAccount(cookie, u);
        else Prefs.saveAccount(cookie, u);
    }

    public static void updateCookie(String cookie) {
        if (venusMode()) VenusAuth.updateCookie(cookie);
        else Prefs.updateCurrentCookie(cookie);
    }

    public static String uid() {
        if (!venusMode()) return Prefs.get("uid", "");
        return VenusAuth.uid();
    }

    public static String nickname() {
        if (!venusMode()) return Prefs.get("nickname", "");
        return VenusAuth.nickname();
    }
}
