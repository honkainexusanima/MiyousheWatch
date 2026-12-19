package com.miyoushe.watch;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.lang.ref.WeakReference;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** 极简图片加载：内存 + 有配额的磁盘缓存，按目标宽度降采样，适合小内存手表。 */
public final class ImageLoader {
    private static final int LOW_LIMIT = 1536 * 1024;
    private static final int NORMAL_LIMIT = 3 * 1024 * 1024;
    private static final int LOW_MAX_PX = 400;
    private static final int NORMAL_MAX_PX = 640;
    private static final long MAX_AGE_MS = 7L * 24L * 60L * 60L * 1000L;

    private static volatile LruCache<String, Bitmap> MEM = newCache(LOW_LIMIT);
    private static volatile int limit = LOW_LIMIT;
    private static volatile boolean lowMemory = true;
    private static final AtomicInteger DISK_WRITES = new AtomicInteger();
    private static long netCheckedAt;
    private static boolean netWifi;

    /** 图片解码并发压到 2，少一层线程栈和同时解码的峰值。 */
    private static final ExecutorService POOL = Executors.newFixedThreadPool(2);

    /** 同一张图正在下载时，后来的 ImageView 只登记等待，不重复发请求、不重复解码。 */
    private static final Map<String, List<WeakReference<ImageView>>> WAIT = new HashMap<>();

    private ImageLoader() {}

    private static LruCache<String, Bitmap> newCache(final int maxBytes) {
        return new LruCache<String, Bitmap>(maxBytes) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount();
            }
        };
    }

    /** 根据“省内存模式”重设缓存上限；切换后旧缓存立即丢弃，正在显示的图片不受影响。 */
    public static void configure() {
        lowMemory = Prefs.getBool("low_mem_mode", true);
        int next = lowMemory ? LOW_LIMIT : NORMAL_LIMIT;
        if (next != limit || MEM == null) {
            MEM = newCache(next);
            limit = next;
        }
        // 启动时后台回收过期/超额的磁盘图片，避免缓存无限增长，也不阻塞首屏。
        if (App.get() != null) {
            Thread t = new Thread(ImageLoader::trimDisk, "img-disk-trim");
            t.setDaemon(true);
            t.start();
        }
    }

    public static boolean isLowMemory() {
        return lowMemory;
    }

    public static int cacheLimitBytes() {
        return limit;
    }

    public static int diskLimitMb() {
        int mb = Prefs.getInt("img_disk_mb", lowMemory ? 24 : 48);
        return Math.max(8, Math.min(128, mb));
    }

    public static long diskLimitBytes() {
        return diskLimitMb() * 1024L * 1024L;
    }

    /** 设置页展示：图片内存 / 磁盘占用、Java 堆占用。 */
    public static String stats() {
        Runtime rt = Runtime.getRuntime();
        long heapUsed = rt.totalMemory() - rt.freeMemory();
        long heapMax = rt.maxMemory();
        return "图片内存 " + mb(MEM.size()) + " / " + mb(limit)
                + " · 磁盘 " + mb(diskBytes()) + " / " + diskLimitMb() + "MB"
                + "\nJava 堆 " + mb(heapUsed) + " / " + mb(heapMax);
    }

    public static void release() {
        MEM.evictAll();
    }

    private static String mb(long bytes) {
        return String.format(Locale.US, "%.1fMB", bytes / 1048576f);
    }

    private static File cacheFile(String url, int target) {
        return new File(App.get().getCacheDir(), "img_" + Http.md5(url) + "_" + target);
    }

    public static void load(String url, ImageView iv, int targetPx) {
        if (iv == null) return;
        if (url == null || url.isEmpty()) {
            iv.setImageDrawable(null);
            return;
        }
        if (url.startsWith("//")) url = "https:" + url;
        // 无图省流只跳过列表/正文大图，头像、图标等小图仍保留。
        if (Prefs.getBool("no_image", false) && targetPx > 96) {
            iv.setImageDrawable(null);
            return;
        }
        int cap = lowMemory ? LOW_MAX_PX : NORMAL_MAX_PX;
        final int px = Math.max(1, Math.min(targetPx, cap));
        final String key = url + "#" + px;
        Bitmap cached = MEM.get(key);
        if (cached != null && !cached.isRecycled()) {
            iv.setImageBitmap(cached);
            return;
        }
        // 仅 Wi-Fi 看大图：移动网络下只允许命中已有磁盘缓存，不再发起新下载。
        if (targetPx > 96 && Prefs.getBool("wifi_only_images", false) && !isWifi()) {
            if (!cacheFile(url, px).isFile()) {
                iv.setImageDrawable(null);
                return;
            }
        }

        final String u = url;
        List<WeakReference<ImageView>> targets;
        synchronized (WAIT) {
            targets = WAIT.get(key);
            if (targets != null) {
                targets.add(new WeakReference<>(iv));
                iv.setImageDrawable(null);
                iv.setTag(key);
                return;
            }
            targets = new ArrayList<>();
            targets.add(new WeakReference<>(iv));
            WAIT.put(key, targets);
        }
        final List<WeakReference<ImageView>> waiters = targets;
        iv.setImageDrawable(null);
        iv.setTag(key);
        POOL.execute(() -> {
            final Bitmap bmp = loadBitmap(u, px);
            synchronized (WAIT) {
                WAIT.remove(key);
            }
            if (bmp == null) return;
            MEM.put(key, bmp);
            Ui.ui(() -> {
                for (WeakReference<ImageView> ref : waiters) {
                    ImageView view = ref.get();
                    if (view != null && key.equals(view.getTag())) view.setImageBitmap(bmp);
                }
            });
        });
    }

    /** 系统内存紧张或应用退到后台时释放图片缓存，图片下次按需重载。 */
    public static void trim(int level) {
        // ComponentCallbacks2：5=运行中偏低，10=偏低，15=临界，20=退到后台。
        if (level >= 10) MEM.evictAll();
        else if (level >= 5) MEM.trimToSize(Math.min(limit, 1024 * 1024));
    }

    /** 磁盘图片总占用，按文件名 img_ 统计，不碰用户保存的图片/视频。 */
    public static long diskBytes() {
        File[] files = imageFiles();
        if (files == null) return 0;
        long total = 0;
        for (File f : files) total += f.length();
        return total;
    }

    public static int diskCount() {
        File[] files = imageFiles();
        return files == null ? 0 : files.length;
    }

    private static File[] imageFiles() {
        File dir = App.get().getCacheDir();
        return dir == null ? null : dir.listFiles((d, n) -> n.startsWith("img_"));
    }

    /**
     * 清理 7 天前的图片，再按最后修改时间从旧到新删到配额以内。
     * 返回释放的字节数；正在显示的图在内存里，不受影响。
     */
    public static long trimDisk() {
        File[] files = imageFiles();
        if (files == null || files.length == 0) return 0;
        long now = System.currentTimeMillis();
        long total = 0;
        List<File> list = new ArrayList<>();
        for (File f : files) {
            if (!f.isFile()) continue;
            total += f.length();
            list.add(f);
        }
        long freed = 0;
        for (File f : list) {
            if (now - f.lastModified() > MAX_AGE_MS) {
                long len = f.length();
                if (f.delete()) {
                    total -= len;
                    freed += len;
                }
            }
        }
        Collections.sort(list, (a, b) -> Long.compare(a.lastModified(), b.lastModified()));
        long max = diskLimitBytes();
        for (File f : list) {
            if (total <= max) break;
            if (!f.isFile()) continue;
            long len = f.length();
            if (f.delete()) {
                total -= len;
                freed += len;
            }
        }
        return freed;
    }

    /** 清空全部图片磁盘缓存，返回释放字节数。 */
    public static long clearDisk() {
        File[] files = imageFiles();
        if (files == null) return 0;
        long freed = 0;
        for (File f : files) {
            long len = f.length();
            if (f.delete()) freed += len;
        }
        return freed;
    }

    /** 删除下载/转码遗留的临时文件，配合一键优化。 */
    public static long clearTemp() {
        File dir = App.get().getCacheDir();
        File[] files = dir == null ? null : dir.listFiles((d, n) -> n.startsWith("img-"));
        if (files == null) return 0;
        long freed = 0;
        long now = System.currentTimeMillis();
        for (File f : files) {
            // 只删 5 分钟前的临时文件，避免打断正在下载的图片。
            if (now - f.lastModified() < 5L * 60L * 1000L) continue;
            long len = f.length();
            if (f.delete()) freed += len;
        }
        return freed;
    }

    private static Bitmap loadBitmap(String url, int target) {
        File raw = null;
        File jpg = null;
        try {
            String local = url.startsWith("file://") ? url.substring(7) : url;
            File localFile = new File(local);
            if (localFile.isFile()) {
                return decodeFile(localFile, target);
            }

            File cache = cacheFile(url, target);
            if (cache.isFile()) {
                Bitmap b = decodeFile(cache, target);
                if (b != null) return b;
                cache.delete();
            }

            raw = File.createTempFile("img-", ".raw", App.get().getCacheDir());
            downloadTo(url, raw);
            if (raw.length() <= 0) return null;

            Bitmap b = decodeFile(raw, target);
            if (b == null) return null;

            jpg = File.createTempFile("img-", ".jpg", App.get().getCacheDir());
            FileOutputStream fos = new FileOutputStream(jpg);
            try {
                b.compress(Bitmap.CompressFormat.JPEG, 82, fos);
                fos.flush();
            } finally {
                fos.close();
            }
            if (cache.exists()) cache.delete();
            jpg.renameTo(cache);
            // 每写 20 张检查一次配额，避免频繁遍历目录。
            if ((DISK_WRITES.incrementAndGet() & 19) == 0) trimDisk();
            return b;
        } catch (Throwable t) {
            return null;
        } finally {
            if (raw != null) raw.delete();
            if (jpg != null) jpg.delete();
        }
    }

    /** 先读尺寸再按目标宽度采样，避免把原图整张解到内存。 */
    private static Bitmap decodeFile(File file, int target) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
        int sample = 1;
        int w = bounds.outWidth <= 0 ? target : bounds.outWidth;
        int max = Math.max(target, target * 3 / 2);
        while (w / sample > max && sample < 8) sample *= 2;

        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        o.inPreferredConfig = Bitmap.Config.RGB_565;
        return BitmapFactory.decodeFile(file.getAbsolutePath(), o);
    }

    /** 下载落临时文件，避免把整张压缩图片再放进一个 byte[]。 */
    private static void downloadTo(String url, File out) throws IOException {
        HttpURLConnection conn = null;
        InputStream is = null;
        FileOutputStream fos = null;
        try {
            conn = (HttpURLConnection) new URL(url).openConnection();
            conn.setConnectTimeout(9000);
            conn.setReadTimeout(18000);
            conn.setInstanceFollowRedirects(true);
            conn.setRequestProperty("User-Agent", Http.ua());
            conn.setRequestProperty("Referer", "https://app.mihoyo.com");
            conn.setRequestProperty("Accept-Encoding", "identity");
            is = conn.getInputStream();
            fos = new FileOutputStream(out);
            byte[] buf = new byte[8192];
            int n;
            while ((n = is.read(buf)) > 0) fos.write(buf, 0, n);
            fos.flush();
        } finally {
            if (fos != null) try { fos.close(); } catch (IOException ignored) {}
            if (is != null) try { is.close(); } catch (IOException ignored) {}
            if (conn != null) conn.disconnect();
        }
    }

    /** 30 秒缓存一次网络类型，避免列表滚动时反复查询 ConnectivityManager。 */
    private static boolean isWifi() {
        long now = System.currentTimeMillis();
        if (now - netCheckedAt < 30000) return netWifi;
        netCheckedAt = now;
        try {
            ConnectivityManager cm = (ConnectivityManager) App.get()
                    .getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo ni = cm == null ? null : cm.getActiveNetworkInfo();
            netWifi = ni != null && ni.isConnected()
                    && (ni.getType() == ConnectivityManager.TYPE_WIFI
                    || ni.getType() == ConnectivityManager.TYPE_ETHERNET);
        } catch (Throwable t) {
            netWifi = false;
        }
        return netWifi;
    }
}
