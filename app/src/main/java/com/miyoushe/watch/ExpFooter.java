package com.miyoushe.watch;

/**
 * 每日社区经验自动发帖/评论的统一落款。
 * 链接里把“删除链接中的文字”拆成 8 个单字逐格隔开 https:// 的每个字符，
 * 避免被风控识别成外链；手动删掉这 8 个字即为完整可用链接。
 */
public final class ExpFooter {

    /** 项目开源地址。 */
    public static final String REPO_URL = "https://github.com/honkainexusanima/MiyousheWatch";
    /**
     * 拉不到 update.json 时的兜底下载地址。
     * 用 GitHub latest 固定文件名，永远指向最新 Release 的 APK，不用每次发版改常量。
     * 发布工作流每次都额外上传一份不带版本号的 MiyousheWatch-armv7a.apk 供这里使用。
     */
    private static final String FALLBACK_DL =
            "https://github.com/honkainexusanima/MiyousheWatch/releases/latest/download/MiyousheWatch-armv7a.apk";
    /** 拆成单字逐个插进链接，把 https:// 每个字符都隔开。 */
    private static final String[] BREAK_CHARS = {"删", "除", "链", "接", "中", "的", "文", "字"};
    private static final String K_URL = "exp_footer_dl";
    private static final String K_TIME = "exp_footer_dl_at";
    private static final long TTL = 6 * 3600 * 1000L;

    private static volatile String cached;
    private static volatile boolean fetching;

    private ExpFooter() {}

    /** 帖子里用：正文后换行追加。 */
    public static String postLine() {
        return line("本帖");
    }

    /** 评论里用：正文后换行追加。 */
    public static String commentLine() {
        return line("本评论");
    }

    private static String line(String subject) {
        return subject + "由米游社手表版每日社区经验签到发出，项目开源地址：" + mask(REPO_URL)
                + " 最新下载直链：" + mask(latestDownload());
    }

    /**
     * https://github.com/honkainexusanima/MiyousheWatch ->
     * h删ttps://除github.链com/hon接kainex中usanima的/Miyous文heWatch字
     * 8 个单字均匀撒在整条链接上：第一个固定在首字母后，把 h 与 ttps 隔开，
     * 其余按长度等分落点，删掉这 8 个字即还原完整链接。
     */
    private static String mask(String url) {
        if (url == null || url.isEmpty()) return "";
        String u = url.trim();
        int n = BREAK_CHARS.length;
        int last = Math.max(u.length() - 1, 0);
        int[] after = new int[n];
        for (int i = 0; i < n; i++) {
            after[i] = i == 0 ? 0 : (i * last + (n - 1) / 2) / (n - 1);
        }
        StringBuilder sb = new StringBuilder(u.length() + n * 2);
        int k = 0;
        for (int i = 0; i < u.length(); i++) {
            sb.append(u.charAt(i));
            while (k < n && after[k] == i) {
                sb.append(BREAK_CHARS[k]);
                k++;
            }
        }
        while (k < n) {
            sb.append(BREAK_CHARS[k]);
            k++;
        }
        return sb.toString();
    }

    /** 取最新豆包加速下载地址：优先缓存，过期同步读 update.json，失败用兜底。 */
    public static String latestDownload() {
        if (cached != null && !cached.isEmpty()) return cached;
        String saved = Prefs.get(K_URL, "");
        if (!saved.isEmpty() && !stale()) {
            cached = saved;
            return saved;
        }
        String fresh = fetch();
        if (fresh != null && !fresh.isEmpty()) return fresh;
        if (!saved.isEmpty()) {
            cached = saved;
            return saved;
        }
        return FALLBACK_DL;
    }

    /** 后台预热，避免发帖时临时等网络。 */
    public static void prefetch() {
        if (fetching) return;
        if (cached != null && !cached.isEmpty() && !stale()) return;
        fetching = true;
        new Thread(() -> {
            try {
                latestDownload();
            } finally {
                fetching = false;
            }
        }, "exp-footer").start();
    }

    private static boolean stale() {
        long at;
        try {
            at = Long.parseLong(Prefs.get(K_TIME, "0"));
        } catch (Exception e) {
            at = 0;
        }
        return System.currentTimeMillis() - at > TTL;
    }

    private static String fetch() {
        try {
            UpdateChecker.Info info = UpdateChecker.loadSync();
            String url = info == null ? "" : info.apkUrlDoubao;
            if (url == null || url.isEmpty()) return null;
            Prefs.set(K_URL, url);
            Prefs.set(K_TIME, String.valueOf(System.currentTimeMillis()));
            cached = url;
            return url;
        } catch (Exception e) {
            return null;
        }
    }
}
