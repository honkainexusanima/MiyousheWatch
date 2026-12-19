package com.miyoushe.watch;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

/** 首页：推荐 / 关注 / 视频 / 官方。点击卡片进入帖子详情。 */
public class HomeTab extends BaseTab {
    private ScrollView scroll;
    private LinearLayout feed;
    private LinearLayout gameRow;
    private LinearLayout modeRow;
    private TextView[] modes = new TextView[4];
    private int mode = 0;
    private int gid = 2;
    private boolean loading;
    private List<Model.Post> feedCache;
    private int cacheMode = -1;
    private int cacheGid = -1;
    private boolean hideRead;
    private boolean ignoreFilters;
    private String lastBlockRaw = "";

    private static final int[] GIDS = {2, 6, 8, 1, 5, 10, 9, 4, 3};
    private static final String[] GNAMES = {"原神", "星铁", "绝区零", "崩坏3", "大别野", "星布谷地", "因缘精灵", "未定", "崩坏2"};

    public HomeTab(MainActivity a) {
        super(a);
    }

    @Override
    protected void onCreate() {
        hideRead = Prefs.getBool("hide_read", false);
        lastBlockRaw = BlockWords.raw();
        modeRow = Ui.row(act);
        modeRow.setPadding(Ui.dp(act, 10), 0, Ui.dp(act, 10), Ui.dp(act, 4));
        String[] labels = {"推荐", "关注", "视频", "官方"};
        for (int i = 0; i < labels.length; i++) {
            TextView t = Ui.text(act, labels[i], 12, Ui.SUB);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(act, 6), 0, Ui.dp(act, 6));
            final int idx = i;
            t.setOnClickListener(v -> setMode(idx));
            modeRow.addView(t, Ui.lp(0, Ui.dp(act, 34), 1));
            modes[i] = t;
        }
        root.addView(modeRow);

        gameRow = Widgets.chipRow(act);
        root.addView(gameRow);
        for (int i = 0; i < GIDS.length; i++) {
            final int g = GIDS[i];
            Widgets.addChip(Widgets.chipContainer(gameRow), act, GNAMES[i], g == gid, v -> {
                gid = g;
                refreshChips();
                if (mode != 1) load();
            });
        }
        updateMode();

        scroll = new ScrollView(act);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        feed = Ui.col(act);
        feed.setPadding(Ui.dp(act, 10), Ui.dp(act, 2), Ui.dp(act, 10), Ui.dp(act, 14));
        scroll.addView(feed);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        load();
    }

    private void setMode(int m) {
        if (mode == m) return;
        mode = m;
        updateMode();
        load();
    }

    private void updateMode() {
        for (int i = 0; i < modes.length; i++) {
            Ui.selectChip(modes[i], i == mode, act);
            modes[i].setBackground(i == mode ? Ui.round(Ui.ACCENT, 9, act) : Ui.round(Ui.CARD, 9, act));
        }
        gameRow.setVisibility(mode == 1 ? View.GONE : View.VISIBLE);
    }

    private void refreshChips() {
        LinearLayout row = Widgets.chipContainer(gameRow);
        row.removeAllViews();
        for (int i = 0; i < GIDS.length; i++) {
            final int g = GIDS[i];
            Widgets.addChip(row, act, GNAMES[i], g == gid, v -> {
                gid = g;
                refreshChips();
                if (mode != 1) load();
            });
        }
    }

    public void refreshNow() { load(); }

    private void load() {
        if (loading) return;
        ignoreFilters = false;
        loading = true;
        final int m = mode;
        final int g = gid;
        final boolean hasCache = m != 1 && feedCache != null && cacheMode == m && cacheGid == g;
        if (hasCache) {
            render(feedCache);
        } else {
            feed.removeAllViews();
            feed.addView(Widgets.loading(act, "正在读取社区…"));
        }
        Ui.bg(() -> {
            try {
                List<Model.Post> posts;
                if (m == 1) {
                    posts = loadFollow();
                } else if (m == 2) {
                    posts = loadVideos();
                } else if (m == 3) {
                    posts = loadOfficial(g);
                } else {
                    posts = loadRecommended(g);
                }
                Ui.ui(() -> {
                    loading = false;
                    if (m != 1) {
                        feedCache = posts;
                        cacheMode = m;
                        cacheGid = g;
                    }
                    render(posts);
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    loading = false;
                    String msg = e.getMessage() == null ? "网络异常" : e.getMessage();
                    if (hasCache) {
                        Ui.toast(act, "刷新失败，先显示上次内容：" + msg);
                    } else {
                        feed.removeAllViews();
                        feed.addView(Widgets.hint(act, "加载失败：" + msg, "重试", v -> load()));
                    }
                });
            }
        });
    }

    private List<Model.Post> loadRecommended(int g) throws Exception {
        List<Model.Post> posts = Api.homeRecommended(g);
        if (posts.isEmpty()) posts = Api.homeOfficial(g);
        if (posts.isEmpty()) {
            posts = Api.forumPosts(defaultForum(g), 1, "").list;
        }
        return posts;
    }

    /** 官方：公告 / 活动 / 资讯，走 homeOfficial 接口。 */
    private List<Model.Post> loadOfficial(int g) throws Exception {
        List<Model.Post> posts = Api.homeOfficial(g);
        if (posts.isEmpty()) posts = Api.homeRecommended(g);
        return posts;
    }

    private List<Model.Post> loadVideos() throws Exception {
        final int[] gs = {2, 6, 8, 1, 9, 10};
        List<Callable<List<Model.Post>>> jobs = new ArrayList<>();
        for (final int g : gs) {
            jobs.add(() -> {
                List<Model.Post> one = new ArrayList<>();
                for (Model.Post p : Api.homeRecommended(g)) {
                    if (p.viewType == 5 || !p.videoUrl.isEmpty()) one.add(p);
                }
                return one;
            });
        }
        List<Model.Post> out = new ArrayList<>();
        for (List<Model.Post> one : parallel(jobs)) out.addAll(one);
        if (out.isEmpty()) {
            jobs.clear();
            for (final int g : gs) {
                jobs.add(() -> {
                    List<Model.Post> one = new ArrayList<>();
                    for (Model.Post p : Api.forumPosts(defaultForum(g), 1, "").list) {
                        if (p.viewType == 5) one.add(p);
                    }
                    return one;
                });
            }
            for (List<Model.Post> one : parallel(jobs)) out.addAll(one);
        }
        return out;
    }

    /** 多个互不依赖的 GET 并发跑，避免 6～12 个社区串行叠加出十几秒等待。 */
    private static <T> List<List<T>> parallel(List<Callable<List<T>>> jobs) {
        List<List<T>> out = new ArrayList<>();
        if (jobs.isEmpty()) return out;
        ExecutorService pool = Executors.newFixedThreadPool(Math.min(2, jobs.size()));
        List<Future<List<T>>> futures = new ArrayList<>();
        for (Callable<List<T>> job : jobs) futures.add(pool.submit(job));
        for (Future<List<T>> f : futures) {
            try {
                List<T> one = f.get(22, TimeUnit.SECONDS);
                if (one != null) out.add(one);
            } catch (Exception ignored) {
                f.cancel(true);
            }
        }
        pool.shutdownNow();
        return out;
    }

    private List<Model.Post> loadFollow() throws Exception {
        if (!Prefs.loggedIn()) throw new Api.ApiException(-100, "请先登录米游社账号");
        String uid = Prefs.get("uid", "");
        if (uid.isEmpty()) {
            Model.User me = Api.selfInfo();
            uid = me.uid;
            Prefs.set("uid", uid);
        }
        List<Model.User> users = Api.following(uid, 50);
        List<Model.Post> all = new ArrayList<>();
        int limit = Math.min(12, users.size());
        List<Callable<List<Model.Post>>> jobs = new ArrayList<>();
        for (int i = 0; i < limit; i++) {
            final String followUid = users.get(i).uid;
            jobs.add(() -> Api.userPosts(followUid, "").list);
        }
        for (List<Model.Post> one : parallel(jobs)) all.addAll(one);
        Collections.sort(all, (a, b) -> Long.compare(b.createdAt, a.createdAt));
        if (all.size() > 40) all = all.subList(0, 40);
        return all;
    }

    private int defaultForum(int g) {
        switch (g) {
            case 2: return 26;
            case 6: return 52;
            case 8: return 57;
            case 1: return 17;
            case 5: return 34;
            case 9: return 947;
            case 10: return 949;
            case 4: return 37;
            case 3: return 30;
            default: return 26;
        }
    }

    private void render(List<Model.Post> posts) {
        feed.removeAllViews();
        List<Model.Post> shown = new ArrayList<>();
        int readCount = 0;
        int wordCount = 0;
        if (posts != null) {
            for (Model.Post p : posts) {
                if (p == null) continue;
                if (!ignoreFilters && hideRead && PostHistory.contains(p.id)) {
                    readCount++;
                    continue;
                }
                if (!ignoreFilters && BlockWords.matches(p)) {
                    wordCount++;
                    continue;
                }
                shown.add(p);
            }
        }
        int filteredCount = readCount + wordCount;
        if (shown.isEmpty() && posts != null && !posts.isEmpty() && filteredCount > 0) {
            String reason = "已过滤 " + filteredCount + " 条"
                    + (readCount > 0 ? " · 浏览过 " + readCount : "")
                    + (wordCount > 0 ? " · 屏蔽词 " + wordCount : "");
            final int fRead = readCount;
            final int fWord = wordCount;
            String action = fWord > 0 && fRead == 0 && !hideRead
                    ? "清除屏蔽词" : "本次显示全部";
            feed.addView(Widgets.hint(act, reason, action, v -> {
                if (fWord > 0 && fRead == 0 && !hideRead) {
                    BlockWords.clear();
                    lastBlockRaw = "";
                    Ui.toast(act, "已清空屏蔽词");
                } else {
                    ignoreFilters = true;
                    Ui.toast(act, "本次显示全部，筛选设置仍保留");
                }
                render(posts);
            }));
            return;
        }
        if (shown.isEmpty()) {
            String text = mode == 1 ? "关注的人暂时没有新动态" : (mode == 2 ? "这段时间没有视频帖" : "暂无内容");
            feed.addView(Widgets.hint(act, text, mode == 1 && !Prefs.loggedIn() ? "去登录" : "刷新",
                    v -> {
                        if (mode == 1 && !Prefs.loggedIn()) act.openLogin();
                        else load();
                    }));
            return;
        }
        for (Model.Post p : shown) {
            feed.addView(Widgets.postCard(act, p, v -> act.openPost(p.id)));
        }
        if (!ignoreFilters && filteredCount > 0) {
            TextView filtered = Ui.text(act, "已过滤 " + filteredCount + " 条"
                    + (readCount > 0 ? " · 浏览过 " + readCount : "")
                    + (wordCount > 0 ? " · 屏蔽词 " + wordCount : "") + " · 显示全部", 9, Ui.SUB);
            filtered.setGravity(Gravity.CENTER);
            filtered.setPadding(0, Ui.dp(act, 8), 0, 0);
            filtered.setOnClickListener(v -> {
                ignoreFilters = true;
                Ui.toast(act, "本次显示全部，筛选设置仍保留");
                render(posts);
            });
            feed.addView(filtered);
        }
        TextView end = Ui.text(act, mode == 1 ? "已展示关注的最新动态" : "已经到底啦 · 点右上角刷新", 10, Ui.SUB);
        end.setGravity(Gravity.CENTER);
        end.setPadding(0, Ui.dp(act, 6), 0, Ui.dp(act, 10));
        feed.addView(end);
    }

    @Override
    public void onShow() {
        if (scroll == null) return;
        boolean pref = Prefs.getBool("hide_read", false);
        String blockRaw = BlockWords.raw();
        if (pref != hideRead || !blockRaw.equals(lastBlockRaw)) {
            hideRead = pref;
            lastBlockRaw = blockRaw;
            ignoreFilters = false;
            if (feedCache != null && cacheMode == mode && cacheGid == gid) render(feedCache);
            else load();
            return;
        }
        // 登录状态变化时，关注页需要重新拉取
        if (mode == 1 && Prefs.loggedIn() && feed.getChildCount() <= 1) load();
    }
}
