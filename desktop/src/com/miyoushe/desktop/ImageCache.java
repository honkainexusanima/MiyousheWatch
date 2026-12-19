package com.miyoushe.desktop;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 图片异步下载 + 圆角缩放缓存。 */
public final class ImageCache {
    private static final Map<String, ImageIcon> CACHE = new ConcurrentHashMap<>();
    private static final Map<String, List<java.util.function.Consumer<ImageIcon>>> WAITING = new ConcurrentHashMap<>();

    private ImageCache() {}

    public static ImageIcon cached(String url) {
        return url == null || url.isEmpty() ? null : CACHE.get(url);
    }

    public static void load(String url, int w, int h, java.util.function.Consumer<ImageIcon> cb) {
        if (url == null || url.isEmpty()) return;
        ImageIcon hit = CACHE.get(url);
        if (hit != null) { cb.accept(hit); return; }
        String key = url + "@" + w + "x" + h;
        List<java.util.function.Consumer<ImageIcon>> waiters = new ArrayList<>(4);
        boolean first;
        List<java.util.function.Consumer<ImageIcon>> cur = WAITING.get(key);
        synchronized (WAITING) {
            if (cur == null) { cur = new ArrayList<>(4); WAITING.put(key, cur); first = true; }
            else first = false;
            boolean dup = false;
            for (java.util.function.Consumer<ImageIcon> c : cur) if (c == cb) dup = true;
            if (!dup) cur.add(cb);
            waiters = cur;
        }
        if (!first) return;
        final List<java.util.function.Consumer<ImageIcon>> targets = waiters;
        new Thread(() -> {
            ImageIcon icon = null;
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(10000);
                c.setRequestProperty("User-Agent", Http.ua());
                c.setRequestProperty("Referer", Http.origin() + "/");
                BufferedImage img = decode(c, w, h);
                if (img != null) {
                    icon = new ImageIcon(scale(img, w, h));
                    CACHE.put(url, icon);
                }
            } catch (Exception ex) {
                ex.printStackTrace();
            } finally {
                WAITING.remove(key);
            }
            final ImageIcon ic = icon;
            if (ic == null) return;
            List<java.util.function.Consumer<ImageIcon>> snap;
            synchronized (WAITING) { snap = new ArrayList<>(targets); }
            SwingUtilities.invokeLater(() -> { for (java.util.function.Consumer<ImageIcon> t : snap) t.accept(ic); });
        }, "img").start();
    }

    /** 大图先按比例降采样解码，避免 3000×3000 全量解码拖慢列表。 */
    private static BufferedImage decode(HttpURLConnection c, int w, int h) throws Exception {
        javax.imageio.ImageIO.setUseCache(false);
        try (javax.imageio.stream.ImageInputStream in = ImageIO.createImageInputStream(c.getInputStream())) {
            java.util.Iterator<javax.imageio.ImageReader> it = ImageIO.getImageReaders(in);
            if (!it.hasNext()) return ImageIO.read(c.getInputStream());
            javax.imageio.ImageReader reader = it.next();
            reader.setInput(in, true, true);
            int sw = reader.getWidth(0), sh = reader.getHeight(0);
            int sub = Math.max(1, Math.min(sw / Math.max(1, w), sh / Math.max(1, h)));
            javax.imageio.ImageReadParam param = reader.getDefaultReadParam();
            param.setSourceSubsampling(sub, sub, 0, 0);
            return reader.read(0, param);
        }
    }

    private static BufferedImage scale(BufferedImage src, int w, int h) {
        double r = Math.max((double) w / src.getWidth(), (double) h / src.getHeight());
        int tw = Math.max(1, (int) (src.getWidth() * r));
        int th = Math.max(1, (int) (src.getHeight() * r));
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.drawImage(src, (w - tw) / 2, (h - th) / 2, tw, th, null);
        g.dispose();
        return out;
    }
}
