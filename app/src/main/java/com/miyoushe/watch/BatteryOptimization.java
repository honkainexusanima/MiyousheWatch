package com.miyoushe.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

/** 定时签到辅助入口：引导用户在系统里关闭本应用的电池优化。 */
public final class BatteryOptimization {
    private BatteryOptimization() {}

    public static boolean isIgnoring(Context c) {
        if (Build.VERSION.SDK_INT < 23 || c == null) return true;
        PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(c.getPackageName());
    }

    public static String status(Context c) {
        if (Build.VERSION.SDK_INT < 23) return "系统版本无需关闭";
        return isIgnoring(c) ? "已关闭 · 定时签到更稳定" : "仍受限制 · 点此关闭";
    }

    public static void open(Activity a) {
        if (a == null) return;
        if (Build.VERSION.SDK_INT < 23) {
            Ui.toast(a, "当前系统无需关闭电池优化");
            return;
        }
        try {
            Intent i = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            i.setData(Uri.parse("package:" + a.getPackageName()));
            a.startActivity(i);
        } catch (Exception e) {
            try {
                a.startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception ignored) {
                Ui.toast(a, "无法打开电池优化设置，请到系统设置中手动关闭");
            }
        }
    }
}
