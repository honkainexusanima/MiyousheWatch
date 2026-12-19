package com.miyoushe.desktop;

/** 桌面端登录态：单账号 Cookie。 */
public final class Auth {
    private Auth() {}

    public static String cookie() {
        String c = Prefs.get("cookie", "");
        if (!c.isEmpty()) return c;
        String ltuid = Prefs.get("ltuid", "");
        String ltoken = Prefs.get("ltoken", "");
        if (ltuid.isEmpty() || ltoken.isEmpty()) return "";
        return "ltuid=" + ltuid + "; ltoken=" + ltoken + ";";
    }

    public static boolean logged() { return !cookie().isEmpty(); }

    public static String uid() { return Prefs.get("uid", ""); }

    public static void updateCookie(String raw) {
        if (raw == null) return;
        for (String part : raw.split(";")) {
            String[] kv = part.trim().split("=", 2);
            if (kv.length != 2) continue;
            String k = kv[0].trim(), v = kv[1].trim();
            if ("ltuid".equals(k) || "ltuid_v2".equals(k) || "account_id".equals(k)) {
                if (!v.isEmpty()) Prefs.set("uid", v);
            }
        }
        Prefs.set("cookie", raw);
    }

    public static void logout() { Prefs.set("cookie", ""); }
}
