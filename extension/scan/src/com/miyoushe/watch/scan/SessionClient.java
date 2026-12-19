package com.miyoushe.watch.scan;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;

/** 从主应用的 signature 级 Provider 读取当前账号会话。 */
final class SessionClient {
    static final String AUTHORITY = "com.miyoushe.watch.session";

    static final class Session {
        String cookie = "";
        String uid = "";
        String nickname = "";
        String appVersion = "";
        String appId = "";
        String packageName = "";
        String deviceId = "";
        String deviceFp = "";
        String salt4x = "";
        String ua = "";

        boolean loggedIn() {
            return cookie != null && !cookie.trim().isEmpty();
        }
    }

    private SessionClient() {}

    static Session load(Context c) {
        Session s = new Session();
        Cursor cur = null;
        try {
            cur = c.getContentResolver().query(
                    Uri.parse("content://" + AUTHORITY + "/session"), null, null, null, null);
            if (cur == null || !cur.moveToFirst()) {
                throw new IllegalStateException("主应用未提供会话");
            }
            s.cookie = value(cur, "cookie");
            s.uid = value(cur, "uid");
            s.nickname = value(cur, "nickname");
            s.appVersion = value(cur, "app_version");
            s.appId = value(cur, "app_id");
            s.packageName = value(cur, "package_name");
            s.deviceId = value(cur, "device_id");
            s.deviceFp = value(cur, "device_fp");
            s.salt4x = value(cur, "salt4x");
            s.ua = value(cur, "ua");
        } finally {
            if (cur != null) cur.close();
        }
        return s;
    }

    private static String value(Cursor c, String name) {
        int i = c.getColumnIndex(name);
        if (i < 0 || c.isNull(i)) return "";
        String s = c.getString(i);
        return s == null ? "" : s;
    }
}
