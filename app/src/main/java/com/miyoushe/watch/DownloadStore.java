package com.miyoushe.watch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 进程内下载任务表：图片、视频、帖子附件下载都会登记，供「本地缓存与下载」页实时查看。 */
public final class DownloadStore {
    public static final int RUNNING = 0;
    public static final int DONE = 1;
    public static final int FAILED = 2;

    public static final class Item {
        public final long id;
        public final String name;
        public volatile String path;
        public final long createdAt;
        public volatile long bytes;
        public volatile long total;
        public volatile int state = RUNNING;
        public volatile String error = "";

        Item(long id, String name, String path) {
            this.id = id;
            this.name = name == null ? "文件" : name;
            this.path = path == null ? "" : path;
            this.createdAt = System.currentTimeMillis();
        }

        public int percent() {
            if (total <= 0) return 0;
            return (int) Math.max(0, Math.min(100, bytes * 100 / total));
        }

        public String sizeText() {
            if (state == RUNNING && total > 0) {
                return Saver.humanSize(bytes) + " / " + Saver.humanSize(total);
            }
            if (total > 0) return Saver.humanSize(total);
            return Saver.humanSize(bytes);
        }
    }

    private static final List<Item> ITEMS = Collections.synchronizedList(new ArrayList<Item>());
    private static long nextId = 1;

    private DownloadStore() {}

    public static Item begin(String name, String path) {
        synchronized (ITEMS) {
            Item it = new Item(nextId++, name, path);
            ITEMS.add(0, it);
            while (ITEMS.size() > 80) ITEMS.remove(ITEMS.size() - 1);
            return it;
        }
    }

    public static void progress(Item it, long bytes, long total) {
        if (it == null || it.state != RUNNING) return;
        it.bytes = Math.max(0, bytes);
        if (total > 0) it.total = total;
    }

    public static void done(Item it, String path) {
        if (it == null) return;
        it.state = DONE;
        if (it.total <= 0) it.total = it.bytes;
        if (path != null) it.path = path;
        it.error = "";
    }

    public static void failed(Item it, String error) {
        if (it == null) return;
        it.state = FAILED;
        it.error = error == null ? "下载失败" : error;
    }

    public static List<Item> recent() {
        synchronized (ITEMS) {
            return new ArrayList<>(ITEMS);
        }
    }

    public static int runningCount() {
        synchronized (ITEMS) {
            int n = 0;
            for (Item it : ITEMS) if (it.state == RUNNING) n++;
            return n;
        }
    }

    public static void clearFinished() {
        synchronized (ITEMS) {
            for (int i = ITEMS.size() - 1; i >= 0; i--) {
                if (ITEMS.get(i).state != RUNNING) ITEMS.remove(i);
            }
        }
    }
}
