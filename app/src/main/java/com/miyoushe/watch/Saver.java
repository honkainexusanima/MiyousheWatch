package com.miyoushe.watch;

import android.content.ContentValues;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.MediaStore;

import org.json.JSONObject;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 本地保存：帖子文字、评论、图片、视频。优先外置应用目录，失败回退内部目录。 */
public final class Saver {
    private Saver() {}

    public static File dir(Context c) {
        File base = null;
        try {
            base = c.getExternalFilesDir("saved");
        } catch (Exception ignored) {
        }
        if (base == null) base = new File(c.getFilesDir(), "saved");
        if (!base.exists()) base.mkdirs();
        return base;
    }

    /** 保存任意 UTF-8 文本（Cookie、队列日志等）。 */
    public static File writeText(Context c, String name, String text) throws IOException {
        String safeName = safe(name);
        if (safeName.length() > 70) safeName = safeName.substring(0, 70);
        File f = new File(dir(c), safeName.endsWith(".txt") ? safeName : safeName + ".txt");
        FileOutputStream out = new FileOutputStream(f);
        try {
            out.write((text == null ? "" : text).getBytes("UTF-8"));
        } finally {
            out.close();
        }
        return f;
    }

    /** 保存帖子正文和评论为 txt；includeMedia 时顺带下载图片和视频。返回文字文件。 */
    public static File savePost(Context c, Model.Post p, List<Model.Notice> replies, boolean includeMedia)
            throws IOException {
        File d = dir(c);
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        String base = safe(p.id + "_" + (p.title.isEmpty() ? "post" : p.title));
        if (base.length() > 60) base = base.substring(0, 60);
        File txt = new File(d, base + "_" + stamp + ".txt");
        StringBuilder sb = new StringBuilder();
        sb.append("标题：").append(p.title).append('\n');
        sb.append("作者：").append(p.author).append("（UID ").append(p.authorUid).append("）\n");
        sb.append("版块：").append(p.forum).append('\n');
        sb.append("时间：").append(p.time).append('\n');
        sb.append("链接：").append(Http.web()).append(Community.postPath()).append(p.id).append('\n');
        sb.append("点赞 ").append(p.likeNum).append(" · 评论 ").append(p.replyNum).append('\n');
        sb.append("--------------------------------\n");
        sb.append(plain(p.content)).append('\n');
        List<String> media = new ArrayList<>();
        for (String u : p.images) addUrl(media, u);
        if (p.content != null && p.content.trim().startsWith("{")) {
            try {
                JSONObject cj = new JSONObject(p.content.trim());
                org.json.JSONArray imgs = cj.optJSONArray("imgs");
                if (imgs != null) {
                    for (int i = 0; i < imgs.length(); i++) addUrl(media, imgs.optString(i, ""));
                }
            } catch (Exception ignored) {
            }
        }
        JSONObject raw = p.raw;
        if (raw != null) {
            String cover = raw.optString("cover", "");
            if (!cover.isEmpty()) addUrl(media, cover);
            String video = raw.optString("video", "");
            if (!video.isEmpty()) addUrl(media, video);
        }
        if (p.videoUrl != null && !p.videoUrl.isEmpty()) addUrl(media, p.videoUrl);
        if (!media.isEmpty()) {
            sb.append("\n图片/视频链接：\n");
            for (String u : media) sb.append(u).append('\n');
        }
        if (replies != null && !replies.isEmpty()) {
            sb.append("\n================ 评论 ================\n");
            for (Model.Notice n : replies) {
                sb.append(n.user.isEmpty() ? "匿名" : n.user).append("  ").append(n.time).append('\n');
                sb.append(plain(n.content)).append('\n');
                for (String u : n.images) sb.append("[图片] ").append(abs(u)).append('\n');
                sb.append("--------------------------------\n");
            }
        }
        write(txt, sb.toString());
        if (includeMedia) {
            int i = 1;
            for (String u : media) {
                try {
                    download(c, u, base + "_" + i++);
                } catch (Exception ignored) {
                }
            }
            for (Model.Notice n : replies == null ? new ArrayList<Model.Notice>() : replies) {
                for (String u : n.images) {
                    try {
                        download(c, u, base + "_c" + i++);
                    } catch (Exception ignored) {
                    }
                }
            }
        }
        return txt;
    }

    /** 保存单条评论（文字 + 图片）。 */
    public static File saveComment(Context c, Model.Notice n) throws IOException {
        File d = dir(c);
        String stamp = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        String base = safe("comment_" + n.id + "_" + n.user);
        if (base.length() > 50) base = base.substring(0, 50);
        File txt = new File(d, base + "_" + stamp + ".txt");
        StringBuilder sb = new StringBuilder();
        sb.append("评论者：").append(n.user).append("（UID ").append(n.uid).append("）\n");
        sb.append("时间：").append(n.time).append('\n');
        sb.append("帖子：").append(n.postTitle).append('\n');
        sb.append("--------------------------------\n");
        sb.append(plain(n.content)).append('\n');
        for (String u : n.images) sb.append("[图片] ").append(abs(u)).append('\n');
        write(txt, sb.toString());
        int i = 1;
        for (String u : n.images) {
            try {
                download(c, u, base + "_" + i++);
            } catch (Exception ignored) {
            }
        }
        return txt;
    }

    /** 下载单个资源；返回落盘文件。 */
    public static File download(Context c, String url, String name) throws IOException {
        return downloadTo(c, url, name, dir(c));
    }

    /** 视频保存路径：0=应用外部 Movies，1=应用内部，2=系统下载/MiyousheWatch。返回可读落盘路径。 */
    public static String saveVideo(Context c, String url, int mode) throws IOException {
        String u = abs(url);
        if (u.isEmpty()) throw new IOException("空链接");
        String name = "video_" + new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        File target;
        if (mode == 1) {
            target = new File(c.getFilesDir(), "videos");
        } else if (mode == 2 && Build.VERSION.SDK_INT >= 29) {
            return copyVideoToDownloads(c, u, name);
        } else {
            File m = c.getExternalFilesDir(Environment.DIRECTORY_MOVIES);
            target = m == null ? new File(c.getFilesDir(), "videos") : new File(m, "MiyousheWatch");
        }
        File f = downloadTo(c, u, name, target);
        return f.getAbsolutePath();
    }

    private static String copyVideoToDownloads(Context c, String u, String name) throws IOException {
        File tmpDir = new File(c.getCacheDir(), "video_tmp");
        File tmp = downloadTo(c, u, name, tmpDir, false);
        String ext = ext(u);
        String display = safe(name) + ext;
        ContentValues v = new ContentValues();
        v.put(MediaStore.MediaColumns.DISPLAY_NAME, display);
        v.put(MediaStore.MediaColumns.MIME_TYPE, mimeOf(ext));
        v.put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/MiyousheWatch");
        v.put(MediaStore.MediaColumns.IS_PENDING, 1);
        Uri uri = null;
        try {
            uri = c.getContentResolver().insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, v);
            if (uri == null) throw new IOException("无法创建下载文件");
            java.io.InputStream in = new java.io.BufferedInputStream(new java.io.FileInputStream(tmp));
            java.io.OutputStream out = c.getContentResolver().openOutputStream(uri);
            if (out == null) throw new IOException("无法写入下载文件");
            try {
                byte[] buf = new byte[8192];
                int len;
                while ((len = in.read(buf)) > 0) out.write(buf, 0, len);
                out.flush();
            } finally {
                try { out.close(); } catch (Exception ignored) {}
                try { in.close(); } catch (Exception ignored) {}
            }
            ContentValues done = new ContentValues();
            done.put(MediaStore.MediaColumns.IS_PENDING, 0);
            c.getContentResolver().update(uri, done, null, null);
            return "Download/MiyousheWatch/" + display;
        } catch (Exception e) {
            if (uri != null) try { c.getContentResolver().delete(uri, null, null); } catch (Exception ignored) {}
            if (e instanceof IOException) throw (IOException) e;
            throw new IOException("写入系统下载失败：" + e.getMessage(), e);
        } finally {
            try { tmp.delete(); } catch (Exception ignored) {}
        }
    }

    private static String mimeOf(String ext) {
        if (".mp4".equals(ext)) return "video/mp4";
        if (".webm".equals(ext)) return "video/webm";
        if (".m3u8".equals(ext)) return "application/vnd.apple.mpegurl";
        return "video/*";
    }

    public static File downloadTo(Context c, String url, String name, File d) throws IOException {
        return downloadTo(c, url, name, d, true);
    }

    private static File downloadTo(Context c, String url, String name, File d, boolean track) throws IOException {
        String u = abs(url);
        if (u.isEmpty()) throw new IOException("空链接");
        if (!d.exists()) d.mkdirs();
        String ext = ext(u);
        String safeName = safe(name);
        if (safeName.length() > 70) safeName = safeName.substring(0, 70);
        File out = new File(d, safeName + ext);
        int n = 1;
        while (out.exists()) out = new File(d, safeName + "_" + (n++) + ext);
        String displayName = safeName + ext;
        DownloadStore.Item task = track ? DownloadStore.begin(displayName, out.getAbsolutePath()) : null;
        DownloadNotifier.begin(c, displayName);
        HttpURLConnection conn = null;
        InputStream in = null;
        BufferedOutputStream bos = null;
        boolean success = false;
        try {
            conn = (HttpURLConnection) new URL(u).openConnection();
            conn.setConnectTimeout(12000);
            conn.setReadTimeout(30000);
            conn.setRequestProperty("User-Agent", Http.ua());
            conn.setRequestProperty("Referer", Http.web() + "/");
            conn.connect();
            int code = conn.getResponseCode();
            if (code < 200 || code >= 300) throw new IOException("HTTP " + code);
            int total = conn.getContentLength();
            in = new BufferedInputStream(conn.getInputStream());
            bos = new BufferedOutputStream(new FileOutputStream(out));
            byte[] buf = new byte[8192];
            int len;
            long bytes = 0;
            while ((len = in.read(buf)) > 0) {
                bos.write(buf, 0, len);
                bytes += len;
                DownloadStore.progress(task, bytes, total);
                DownloadNotifier.progress(c, displayName, bytes, total);
            }
            bos.flush();
            success = true;
            return out;
        } catch (IOException e) {
            DownloadStore.failed(task, e.getMessage());
            DownloadNotifier.failed(c, displayName, e.getMessage());
            throw e;
        } finally {
            try { if (bos != null) bos.close(); } catch (Exception ignored) {}
            try { if (in != null) in.close(); } catch (Exception ignored) {}
            if (conn != null) conn.disconnect();
            if (success) {
                DownloadStore.done(task, out.getAbsolutePath());
                DownloadNotifier.done(c, displayName);
            }
        }
    }

    public static List<File> list(Context c) {
        List<File> out = new ArrayList<>();
        File[] fs = dir(c).listFiles();
        if (fs != null) {
            for (File f : fs) if (f.isFile()) out.add(f);
        }
        out.sort((a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        return out;
    }

    public static void delete(File f) {
        try { if (f != null) f.delete(); } catch (Exception ignored) {}
    }

    public static String humanSize(long n) {
        if (n < 1024) return n + " B";
        if (n < 1024 * 1024) return String.format(Locale.US, "%.1f KB", n / 1024.0);
        return String.format(Locale.US, "%.1f MB", n / 1024.0 / 1024.0);
    }

    private static void write(File f, String s) throws IOException {
        FileOutputStream fos = new FileOutputStream(f);
        try {
            fos.write(s.getBytes("UTF-8"));
        } finally {
            try { fos.close(); } catch (Exception ignored) {}
        }
    }

    private static void addUrl(List<String> list, String u) {
        String a = abs(u);
        if (!a.isEmpty() && !list.contains(a)) list.add(a);
    }

    private static String abs(String u) {
        if (u == null) return "";
        String s = u.trim();
        if (s.startsWith("//")) s = "https:" + s;
        return s;
    }

    private static String ext(String u) {
        String path = u;
        int q = path.indexOf('?');
        if (q >= 0) path = path.substring(0, q);
        int dot = path.lastIndexOf('.');
        if (dot >= 0 && dot > path.lastIndexOf('/')) {
            String e = path.substring(dot).toLowerCase(Locale.US);
            if (e.matches("\\.[a-z0-9]{2,5}")) return e;
        }
        return ".bin";
    }

    private static String safe(String s) {
        if (s == null) return "file";
        return s.replaceAll("[\\\\/:*?\"<>|\\r\\n\\t]", "_").trim();
    }

    /** 去掉正文 HTML 标签，保留纯文本。 */
    public static String plain(String html) {
        if (html == null) return "";
        String s = html.replaceAll("(?is)<(script|style)[^>]*>.*?</\\1>", "");
        s = s.replaceAll("(?i)<br\\s*/?>", "\n").replaceAll("(?i)</p>", "\n");
        s = s.replaceAll("(?is)<[^>]+>", "");
        return s.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").trim();
    }
}
