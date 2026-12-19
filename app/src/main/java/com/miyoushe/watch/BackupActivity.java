package com.miyoushe.watch;

import android.app.Activity;
import android.app.AlarmManager;
import android.app.AlertDialog;
import android.app.PendingIntent;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.util.Base64;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 应用数据迁移：账号、Cookie、签到方案、主题/缩放、字体和自定义图标全量打包。 */
public class BackupActivity extends Activity {
    private static final int REQ_EXPORT = 4101;
    private static final int REQ_IMPORT = 4102;
    private static final String FORMAT = "miyoushe-watch-backup";
    private static final String PREFS_NAME = "mys_watch";

    private TextView status;
    private TextView detail;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Auth.setVenus(false);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "应用数据迁移", "返回", v -> finish()));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(true);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 16));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        content.addView(Widgets.section(this, "换机迁移", null, null));
        TextView intro = Ui.text(this, "把账号、登录 Cookie、签到方案、多账号列表、主题、界面缩放、字体、自定义图标、常用版块等全部设置打包成一个文件；在新设备导入后自动恢复并重启。", 10, Ui.SUB);
        intro.setLineSpacing(0, 1.2f);
        content.addView(intro);

        status = Ui.bold(this, "尚未选择操作", 12, Ui.TEXT);
        status.setPadding(0, Ui.dp(this, 10), 0, Ui.dp(this, 3));
        content.addView(status);

        detail = Ui.text(this, "备份包含登录凭证，请只保存在自己的设备上，不要公开分享。", 9, Ui.GOLD);
        detail.setLineSpacing(0, 1.15f);
        content.addView(detail);

        View export = Widgets.bigButton(this, "导出全部数据", Ui.ACCENT, v -> startExport());
        LinearLayout.LayoutParams elp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
        elp.topMargin = Ui.dp(this, 10);
        content.addView(export, elp);

        View importBtn = Widgets.bigButton(this, "一键导入并重启", Ui.GREEN, v -> startImport());
        LinearLayout.LayoutParams ilp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
        ilp.topMargin = Ui.dp(this, 8);
        content.addView(importBtn, ilp);

        content.addView(Widgets.section(this, "说明", null, null));
        TextView tips = Ui.text(this,
                "1. 旧设备点“导出全部数据”，保存备份文件。\n"
                        + "2. 把文件传到新设备（数据线、网盘、聊天工具均可）。\n"
                        + "3. 新设备点“一键导入并重启”，选择该文件。\n\n"
                        + "导入会覆盖本机现有账号与设置；图片缓存、已保存的帖子/视频不包含在备份内。",
                9, Ui.SUB);
        tips.setLineSpacing(0, 1.2f);
        content.addView(tips);
        setContentView(root);
    }

    private void startExport() {
        try {
            Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("application/json");
            String name = "miyoushe-watch-backup-"
                    + new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date()) + ".json";
            i.putExtra(Intent.EXTRA_TITLE, name);
            startActivityForResult(i, REQ_EXPORT);
        } catch (Throwable e) {
            setStatus("无法打开保存窗口", "当前系统没有文件选择器，可换用带文件管理器的设备");
        }
    }

    private void startImport() {
        Lang.builder(this)
                .setTitle("导入应用数据")
                .setMessage("将覆盖本机全部账号、Cookie 和设置，导入完成后应用会自动重启。继续？")
                .setPositiveButton("选择备份文件", (d, w) -> openImportPicker())
                .setNegativeButton("取消", null)
                .show();
    }

    private void openImportPicker() {
        try {
            Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            i.addCategory(Intent.CATEGORY_OPENABLE);
            i.setType("*/*");
            i.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain", "application/octet-stream"});
            startActivityForResult(i, REQ_IMPORT);
        } catch (Throwable e) {
            setStatus("无法打开文件选择器", "请确认系统文件管理器可用");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        if (req == REQ_EXPORT) exportTo(uri);
        else if (req == REQ_IMPORT) importFrom(uri);
    }

    private void exportTo(Uri uri) {
        setStatus("正在打包…", "账号、Cookie、全部设置和应用内字体/图标");
        new Thread(() -> {
            try {
                JSONObject root = buildBackup();
                OutputStream os = null;
                try {
                    os = getContentResolver().openOutputStream(uri, "wt");
                    if (os == null) throw new RuntimeException("无法写入所选文件");
                    os.write(root.toString().getBytes("UTF-8"));
                    os.flush();
                } finally {
                    try { if (os != null) os.close(); } catch (Throwable ignored) {}
                }
                final int keys = root.optJSONObject("prefs").length();
                runOnUiThread(() -> setStatus("导出完成",
                        "已写入 " + keys + " 项设置，账号 Cookie 和个性化配置都在文件中"));
            } catch (Throwable e) {
                runOnUiThread(() -> setStatus("导出失败", safe(e)));
            }
        }).start();
    }

    private JSONObject buildBackup() throws Exception {
        JSONObject root = new JSONObject();
        root.put("format", FORMAT);
        root.put("version", 1);
        root.put("versionCode", 36);
        root.put("createdAt", System.currentTimeMillis());

        JSONObject prefs = new JSONObject();
        Map<String, ?> all = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).getAll();
        for (Map.Entry<String, ?> e : all.entrySet()) {
            JSONObject v = encodeValue(e.getValue());
            if (v != null) prefs.put(e.getKey(), v);
        }
        root.put("prefs", prefs);

        JSONObject files = new JSONObject();
        addFile(files, "custom_icon.png", new File(getFilesDir(), "custom_icon.png"));
        addFile(files, "font/custom.ttf", new File(getFilesDir(), "font/custom.ttf"));
        root.put("files", files);
        return root;
    }

    private static JSONObject encodeValue(Object value) throws Exception {
        if (value == null) return null;
        JSONObject o = new JSONObject();
        if (value instanceof String) {
            o.put("type", "string");
            o.put("value", value);
        } else if (value instanceof Integer) {
            o.put("type", "int");
            o.put("value", ((Integer) value).intValue());
        } else if (value instanceof Long) {
            o.put("type", "long");
            o.put("value", ((Long) value).longValue());
        } else if (value instanceof Float) {
            o.put("type", "float");
            o.put("value", ((Float) value).doubleValue());
        } else if (value instanceof Boolean) {
            o.put("type", "bool");
            o.put("value", ((Boolean) value).booleanValue());
        } else if (value instanceof Set) {
            JSONArray arr = new JSONArray();
            for (Object item : (Set<?>) value) {
                if (item != null) arr.put(String.valueOf(item));
            }
            o.put("type", "string_set");
            o.put("value", arr);
        } else {
            return null;
        }
        return o;
    }

    private static void addFile(JSONObject files, String name, File f) throws Exception {
        if (!f.isFile() || f.length() <= 0) return;
        // 字体可能很大，超过 20MB 时跳过，避免手表内存不足。
        if (f.length() > 20L * 1024 * 1024) return;
        byte[] bytes = new byte[(int) f.length()];
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            int off = 0;
            while (off < bytes.length) {
                int n = in.read(bytes, off, bytes.length - off);
                if (n <= 0) break;
                off += n;
            }
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
        }
        files.put(name, Base64.encodeToString(bytes, Base64.NO_WRAP));
    }

    private void importFrom(Uri uri) {
        setStatus("正在读取备份…", "请勿退出当前页面");
        new Thread(() -> {
            try {
                String json = readText(uri);
                JSONObject root = new JSONObject(json);
                if (!FORMAT.equals(root.optString("format"))) {
                    throw new RuntimeException("不是米游社手表版备份文件");
                }
                JSONObject prefs = root.optJSONObject("prefs");
                if (prefs == null) throw new RuntimeException("备份里没有设置数据");
                JSONObject files = root.optJSONObject("files");

                restoreFiles(files);
                restorePrefs(prefs);

                runOnUiThread(() -> {
                    setStatus("导入完成", "正在重启应用…");
                    detail.setText("账号、Cookie 与全部设置已恢复");
                    restartSoon();
                });
            } catch (Throwable e) {
                runOnUiThread(() -> setStatus("导入失败", safe(e)));
            }
        }).start();
    }

    private static String readText(Uri uri) throws Exception {
        InputStream in = null;
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try {
            in = App.get().getContentResolver().openInputStream(uri);
            if (in == null) throw new RuntimeException("无法读取所选文件");
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
        }
        return new String(out.toByteArray(), "UTF-8");
    }

    private void restoreFiles(JSONObject files) throws Exception {
        File icon = new File(getFilesDir(), "custom_icon.png");
        File font = new File(getFilesDir(), "font/custom.ttf");
        if (icon.exists()) icon.delete();
        if (font.exists()) font.delete();

        if (files != null) {
            writeFile(files, "custom_icon.png", icon);
            writeFile(files, "font/custom.ttf", font);
        }
    }

    private static void writeFile(JSONObject files, String name, File target) throws Exception {
        String b64 = files.optString(name, "");
        if (b64.isEmpty()) return;
        File dir = target.getParentFile();
        if (dir != null && !dir.exists()) dir.mkdirs();
        byte[] bytes = Base64.decode(b64, Base64.DEFAULT);
        FileOutputStream os = null;
        try {
            os = new FileOutputStream(target);
            os.write(bytes);
            os.flush();
        } finally {
            try { if (os != null) os.close(); } catch (Throwable ignored) {}
        }
    }

    private void restorePrefs(JSONObject prefs) throws Exception {
        android.content.SharedPreferences.Editor ed = getSharedPreferences(PREFS_NAME, MODE_PRIVATE).edit();
        ed.clear();
        for (java.util.Iterator<String> it = prefs.keys(); it.hasNext(); ) {
            String key = it.next();
            JSONObject item = prefs.optJSONObject(key);
            if (item == null) continue;
            String type = item.optString("type");
            if ("string".equals(type)) {
                ed.putString(key, item.optString("value", ""));
            } else if ("int".equals(type)) {
                ed.putInt(key, item.optInt("value"));
            } else if ("long".equals(type)) {
                ed.putLong(key, item.optLong("value"));
            } else if ("float".equals(type)) {
                ed.putFloat(key, (float) item.optDouble("value"));
            } else if ("bool".equals(type)) {
                ed.putBoolean(key, item.optBoolean("value"));
            } else if ("string_set".equals(type)) {
                JSONArray arr = item.optJSONArray("value");
                Set<String> set = new HashSet<>();
                if (arr != null) for (int i = 0; i < arr.length(); i++) set.add(arr.optString(i));
                ed.putStringSet(key, set);
            }
        }

        // 备份里的绝对路径可能来自另一台设备，按本机私有目录重写。
        String iconPath = new File(getFilesDir(), "custom_icon.png").getAbsolutePath();
        if (new File(iconPath).isFile()) ed.putString("custom_icon_path", iconPath);
        else ed.remove("custom_icon_path");
        String fontPath = new File(getFilesDir(), "font/custom.ttf").getAbsolutePath();
        if (new File(fontPath).isFile()) ed.putString("font_path", fontPath);
        else {
            ed.remove("font_path");
            ed.remove("font_name");
        }
        if (!ed.commit()) throw new RuntimeException("写入设置失败");
    }

    private void restartSoon() {
        Ui.applyTheme(this);
        Ui.applyMetrics(this);
        FontManager.clearCache();
        IconSwitcher.ensure(this);
        WidgetProvider.refresh(this);
        Auth.setVenus(false);
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        PendingIntent pi = PendingIntent.getActivity(this, 4103, i, flags);
        AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
        if (am != null) {
            // 先让系统拿着重启 Intent，再杀进程，确保新进程重新读取刚导入的账号和主题。
            am.set(AlarmManager.ELAPSED_REALTIME, SystemClock.elapsedRealtime() + 900, pi);
        }
        finishAffinity();
        android.os.Process.killProcess(android.os.Process.myPid());
    }

    private void setStatus(String title, String sub) {
        runOnUiThread(() -> {
            status.setText(title);
            detail.setText(sub);
        });
    }

    private static String safe(Throwable e) {
        String m = e.getMessage();
        if (m == null || m.isEmpty()) m = e.getClass().getSimpleName();
        return m.length() > 120 ? m.substring(0, 120) : m;
    }
}
