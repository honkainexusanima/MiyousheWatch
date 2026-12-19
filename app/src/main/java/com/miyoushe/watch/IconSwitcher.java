package com.miyoushe.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.pm.PackageManager;

/** 应用图标切换：默认图标 + 5 个游戏图标，各自对应一个 activity-alias，同一时间只启用一个。 */
public final class IconSwitcher {
    private IconSwitcher() {}

    private static final String[] KEYS = {"default", "ys", "sr", "zzz", "hna", "planet"};
    private static final String[] NAMES = {"默认", "原神", "星穹铁道", "绝区零", "崩坏因缘精灵", "星布谷地"};
    private static final String[] ALIASES = {
            ".IconYs", ".IconYsGame", ".IconSr", ".IconZzz", ".IconHna", ".IconPlanet"
    };

    public static String key() {
        String saved = Prefs.get("app_icon", "default");
        for (String k : KEYS) if (k.equals(saved)) return k;
        return "default";
    }

    public static String label() {
        String k = key();
        for (int i = 0; i < KEYS.length; i++) if (KEYS[i].equals(k)) return NAMES[i];
        return NAMES[0];
    }

    public static int iconRes() {
        switch (key()) {
            case "ys": return R.drawable.ic_ys;
            case "sr": return R.drawable.ic_sr;
            case "zzz": return R.drawable.ic_zzz;
            case "hna": return R.drawable.ic_hna;
            case "planet": return R.drawable.ic_planet;
            default: return R.drawable.ic_default;
        }
    }

    /** 启动时校准：升级后如果桌面残留多个入口，只保留当前选择。 */
    public static void ensure(Context c) {
        apply(c.getPackageManager(), c.getPackageName(), key(), false);
    }

    public static void showDialog(final Activity a) {
        String current = key();
        String[] items = new String[NAMES.length + 1];
        for (int i = 0; i < NAMES.length; i++) {
            items[i] = (KEYS[i].equals(current) ? "✓ " : "   ") + NAMES[i];
        }
        items[NAMES.length] = "   自定义（导入图片 + 文字）";
        Lang.builder(a).setTitle("应用图标")
                .setItems(items, (d, which) -> {
                    if (which >= NAMES.length) {
                        a.startActivity(new android.content.Intent(a, CustomIconActivity.class));
                        return;
                    }
                    apply(a, KEYS[which]);
                    Ui.toast(a, "已切换为「" + NAMES[which] + "」图标，返回桌面查看");
                    a.recreate();
                })
                .setNegativeButton("取消", null).show();
    }

    private static void apply(Activity a, String key) {
        apply(a.getPackageManager(), a.getPackageName(), key, true);
    }

    private static void apply(PackageManager pm, String pkg, String key, boolean save) {
        // 先启用目标，再关闭其它，避免中途没有可用启动入口。
        for (int i = 0; i < ALIASES.length; i++) {
            ComponentName cn = new ComponentName(pkg, pkg + ALIASES[i]);
            int state = KEYS[i].equals(key)
                    ? PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    : PackageManager.COMPONENT_ENABLED_STATE_DISABLED;
            try {
                pm.setComponentEnabledSetting(cn, state, PackageManager.DONT_KILL_APP);
            } catch (Exception ignored) {
            }
        }
        if (save) Prefs.set("app_icon", key);
    }
}
