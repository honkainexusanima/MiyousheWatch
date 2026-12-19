package com.miyoushe.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.net.Uri;
import android.widget.Toast;

import java.util.Locale;

/** 外部网页统一入口：站内页面直接打开，站外页面先询问是否交给浏览器。 */
public final class WebLinks {
    private WebLinks() {
    }

    public static boolean isHttp(String url) {
        if (url == null) return false;
        String lower = url.trim().toLowerCase(Locale.US);
        return lower.startsWith("http://") || lower.startsWith("https://");
    }

    /** miyoushe / mihoyo / hoyolab 及其子域名视为站内页面。 */
    public static boolean isInternal(String url) {
        if (!isHttp(url)) return false;
        String host;
        try {
            host = Uri.parse(url).getHost();
        } catch (Exception e) {
            return false;
        }
        if (host == null) return false;
        host = host.toLowerCase(Locale.US);
        return host.equals("miyoushe.com") || host.endsWith(".miyoushe.com")
                || host.equals("mihoyo.com") || host.endsWith(".mihoyo.com")
                || host.equals("hoyolab.com") || host.endsWith(".hoyolab.com");
    }

    public static boolean isExternal(String url) {
        return isHttp(url) && !isInternal(url);
    }

    /**
     * 站外链接弹窗确认；站内链接直接执行 inApp。
     * 用户点“浏览器打开”后交给系统浏览器，点“应用内打开”执行 inApp。
     */
    public static void confirm(Activity activity, String url, Runnable inApp) {
        confirm(activity, url, inApp, null);
    }

    public static void confirm(Activity activity, String url, Runnable inApp, Runnable afterBrowser) {
        if (activity == null || activity.isFinishing()) return;
        if (!isExternal(url)) {
            if (inApp != null) inApp.run();
            return;
        }
        String shown = url;
        if (shown.length() > 80) shown = shown.substring(0, 77) + "…";
        Lang.builder(activity)
                .setTitle("打开外部网页")
                .setMessage("该链接将离开米游社手表版：\n" + shown + "\n\n是否用浏览器打开？")
                .setPositiveButton("浏览器打开", (d, w) -> {
                    openBrowser(activity, url);
                    if (afterBrowser != null) afterBrowser.run();
                })
                .setNegativeButton("应用内打开", (d, w) -> {
                    if (inApp != null) inApp.run();
                })
                .setNeutralButton("取消", null)
                .show();
    }

    public static void openBrowser(Activity activity, String url) {
        if (activity == null || url == null) return;
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(i);
        } catch (Exception e) {
            Toast.makeText(activity, "未找到可用浏览器", Toast.LENGTH_SHORT).show();
        }
    }
}
