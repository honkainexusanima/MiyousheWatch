package com.miyoushe.watch;

import android.app.Activity;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;

/** 通过 GitHub 上的公开 update.json 检查版本；清单只放版本号、GitHub Release 直链和新功能说明。 */
public final class UpdateChecker {

    /** GitHub Contents API 不走 raw CDN，读到的 update.json 更新更及时。 */
    private static final String API_URL =
            "https://api.github.com/repos/honkainexusanima/MiyousheWatch-update/contents/update.json?ref=main";
    /** API 限流或网络异常时回退到 raw 直链。 */
    private static final String RAW_URL =
            "https://raw.githubusercontent.com/honkainexusanima/MiyousheWatch-update/main/update.json";

    private UpdateChecker() {}

    public interface Callback {
        void onResult(Info info, String error);
    }

    public static final class Info {
        public int versionCode;
        public String versionName = "";
        public String apkUrl = "";
        public String apkUrlGithub = "";
        public String apkUrlDoubao = "";
        public String notes = "";
        public long size;
        public String sha256 = "";
    }

    public static void check(Activity act, Callback cb) {
        new Thread(() -> {
            Info info = null;
            String error = null;
            try {
                info = loadSync();
            } catch (Exception e) {
                error = e.getMessage() == null ? e.toString() : e.getMessage();
            }
            final Info fi = info;
            final String fe = error;
            Ui.ui(() -> cb.onResult(fi, fe));
        }, "update-check").start();
    }

    /** 同步读取 update.json；自动发帖落款取最新下载直链时使用，必须在后台线程调用。 */
    public static Info loadSync() throws Exception {
        String body = null;
        Exception firstError = null;
        try {
            // raw+json 让 Contents API 直接返回文件原文，不用解析 base64。
            body = fetch(API_URL, "application/vnd.github.raw+json", 8000);
        } catch (Exception e) {
            firstError = e;
        }
        if (body == null || !body.trim().startsWith("{")) {
            try {
                body = fetch(RAW_URL + "?t=" + System.currentTimeMillis(), "application/json", 8000);
            } catch (Exception e) {
                if (firstError != null) throw firstError;
                throw e;
            }
        }

        JSONObject o = new JSONObject(body);
        Info info = new Info();
        info.versionCode = o.optInt("versionCode", 0);
        info.versionName = o.optString("versionName", "");
        String legacy = o.optString("apkUrl", "");
        info.apkUrlGithub = o.optString("apkUrlGithub", legacy);
        info.apkUrlDoubao = o.optString("apkUrlDoubao", legacy);
        info.apkUrl = info.apkUrlGithub;
        info.notes = o.optString("notes", "");
        info.size = o.optLong("size", 0);
        info.sha256 = o.optString("sha256", "");
        if (info.versionCode <= 0 || info.versionName.isEmpty()
                || (info.apkUrlGithub.isEmpty() && info.apkUrlDoubao.isEmpty())) {
            throw new IOException("update.json 字段不完整");
        }
        return info;
    }

    private static String fetch(String url, String accept, int timeout) throws Exception {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(timeout);
            conn.setReadTimeout(timeout);
            conn.setRequestMethod("GET");
            conn.setRequestProperty("Accept", accept);
            conn.setRequestProperty("User-Agent", "MiyousheWatch-Update");
            conn.setRequestProperty("X-GitHub-Api-Version", "2022-11-28");
            int code = conn.getResponseCode();
            if (code != 200) throw new IOException("GitHub HTTP " + code);
            InputStream in = conn.getInputStream();
            BufferedReader br = new BufferedReader(new InputStreamReader(in, "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            while ((line = br.readLine()) != null) sb.append(line).append('\n');
            br.close();
            return sb.toString();
        } finally {
            if (conn != null) conn.disconnect();
        }
    }
}
