package com.miyoushe.watch;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Bundle;

/**
 * 社区线路。主应用默认米游社国服；安装 HoYoLab 扩展包后，
 * 由扩展包的签名级 ContentProvider 提供国际服域名、DS salt 与 UA，
 * 不需要把 HoYoLab 常量硬编码进主 APK。
 */
public final class Community {
    public static final String EXT_PACKAGE = "com.miyoushe.watch.hoyolab";
    public static final String EXT_AUTHORITY = "com.miyoushe.watch.hoyolab.config";
    private static final Uri EXT_URI = Uri.parse("content://" + EXT_AUTHORITY);

    private static boolean installed;
    private static boolean enabled;
    private static Bundle config;
    private static String versionName = "";

    private Community() {}

    public static void init(Context c) {
        reload(c);
    }

    /** 扩展包安装/卸载或从设置页返回时刷新，避免使用启动时的旧状态。 */
    public static void reload(Context c) {
        installed = false;
        versionName = "";
        PackageManager pm = c.getPackageManager();
        try {
            PackageInfo pi = pm.getPackageInfo(EXT_PACKAGE, 0);
            installed = true;
            versionName = pi.versionName == null ? "" : pi.versionName;
        } catch (Exception ignored) {
        }
        config = null;
        if (installed) {
            try {
                config = c.getContentResolver().call(EXT_URI, "config", null, null);
            } catch (Throwable ignored) {
                // 扩展包损坏或签名不一致时，按未安装处理，主应用继续走米游社。
                installed = false;
            }
        }
        enabled = installed && Prefs.getBool("community_hoyolab", false);
        if (!installed && Prefs.getBool("community_hoyolab", false)) {
            Prefs.setBool("community_hoyolab", false);
        }
    }

    public static boolean installed() {
        return installed;
    }

    public static boolean enabled() {
        return enabled;
    }

    public static String versionName() {
        return versionName;
    }

    /** 返回 true 表示切换成功；未安装扩展时拒绝切换到 HoYoLab。 */
    public static boolean setEnabled(Context c, boolean on) {
        if (on) {
            if (!installed) reload(c);
            if (!installed) return false;
        }
        Prefs.setBool("community_hoyolab", on);
        enabled = on && installed;
        return true;
    }

    public static String label() {
        return enabled ? "HoYoLab" : "米游社";
    }

    /** 国服 game_biz 到国际服 game_biz 的固定映射。 */
    public static String gameBiz(String cnBiz) {
        if (!enabled || cnBiz == null) return cnBiz;
        return cnBiz.endsWith("_cn") ? cnBiz.substring(0, cnBiz.length() - 3) + "_global" : cnBiz;
    }

    public static String postPath() {
        return enabled ? "/article/" : "/ys/article/";
    }

    public static String collectionPath() {
        return enabled ? "/collection/" : "/ys/collection/";
    }

    public static String composePath() {
        return enabled ? "/newArticle/" : "/ys/newArticle/";
    }

    public static String statusLabel() {
        if (!installed) return "可选扩展包 · 未安装";
        if (enabled) return "当前：HoYoLab · 扩展 " + versionName;
        return "已安装扩展 · 当前米游社";
    }

    private static String value(String key, String def) {
        if (!enabled || config == null) return def;
        String v = config.getString(key);
        return v == null || v.isEmpty() ? def : v;
    }

    public static String bbs() { return value("bbs", Http.CN_BBS); }
    public static String bbsStatic() { return value("bbs_static", Http.CN_BBS_STATIC); }
    public static String takumi() { return value("takumi", Http.CN_TAKUMI); }
    public static String game() { return value("game", Http.CN_GAME); }
    public static String binding() { return value("binding", Http.CN_GAME); }
    public static String record() { return value("record", Http.CN_RECORD); }
    public static String upload() { return value("upload", Http.CN_UPLOAD); }
    public static String web() { return value("web", Http.CN_WEB); }
    public static String userWeb() { return value("user_web", Http.CN_USER_WEB); }
    public static String act() { return value("act", Http.CN_ACT); }
    public static String webstatic() { return value("webstatic", Http.CN_WEBSTATIC); }
    public static String cookieDomain() { return value("cookie_domain", Http.CN_COOKIE_DOMAIN); }

    public static String appVersion() { return value("app_version", Http.CN_APP_VERSION); }
    public static String appId() { return value("app_id", Http.CN_APP_ID); }
    public static String packageName() { return value("package", Http.CN_PACKAGE); }
    public static String uaPrefix() { return value("ua_prefix", Http.CN_UA_PREFIX); }
    public static String origin() { return value("origin", Http.CN_ORIGIN); }
    public static String salt6x() { return value("salt_6x", Http.CN_SALT_6X); }
    public static String salt4x() { return value("salt_4x", Http.CN_SALT_4X); }
    public static String k2() { return value("k2", Http.CN_K2); }
    public static String lk2() { return value("lk2", Http.CN_LK2); }
}
