package com.miyoushe.desktop;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.util.Properties;

/** 桌面端本地存储：单账号，Properties 存到用户目录。 */
public final class Prefs {
    private static final Properties P = new Properties();
    private static File file;

    private Prefs() {}

    public static void init() {
        String home = System.getProperty("user.home");
        File dir = new File(home, ".miyoushe-watch");
        if (!dir.exists()) dir.mkdirs();
        file = new File(dir, "prefs.properties");
        if (file.exists()) {
            try (FileInputStream in = new FileInputStream(file)) { P.load(in); } catch (Exception ignored) { }
        }
    }

    public static String get(String k, String def) {
        String v = P.getProperty(k);
        return v == null ? def : v;
    }

    public static void set(String k, String v) {
        if (v == null) P.remove(k); else P.setProperty(k, v);
        save();
    }

    public static boolean getBool(String k, boolean def) {
        return "true".equals(get(k, def ? "true" : "false"));
    }

    public static void setBool(String k, boolean v) { set(k, v ? "true" : "false"); }

    public static int getInt(String k, int def) {
        try { return Integer.parseInt(get(k, String.valueOf(def))); } catch (Exception e) { return def; }
    }

    public static void setInt(String k, int v) { set(k, String.valueOf(v)); }

    private static synchronized void save() {
        if (file == null) return;
        try (FileOutputStream out = new FileOutputStream(file)) { P.store(out, "MiyousheWatch desktop"); } catch (Exception ignored) { }
    }
}
