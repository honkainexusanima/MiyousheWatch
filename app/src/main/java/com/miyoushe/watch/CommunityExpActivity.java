package com.miyoushe.watch;

import android.app.Activity;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableString;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.Map;

/**
 * 社区频道经验：按截图清单展示 7 类任务，支持切换国服各游戏社区。
 * 可自动完成「打卡 / 发主帖 / 发评论 / 点赞」；
 * 「被点赞 / 被回复 / 被收藏」依赖其他用户，工具不代刷，只保留清单与提示。
 */
public class CommunityExpActivity extends Activity {
    /** 国服社区：名称 / 主版块 forum_id / 游戏 gid，与 Venus 最新源码 MiHoYoBBSConstants.bbs_list 一致。 */
    public static final String[] COMMUNITIES = {
            "崩坏3", "原神", "崩坏2", "未定事件簿", "大别野", "星铁", "绝区零", "崩坏因缘精灵", "星布谷地"};
    public static final int[] FORUM_IDS = {1, 26, 30, 37, 34, 52, 57, 948, 950};
    public static final int[] GIDS = {1, 2, 3, 4, 5, 6, 8, 9, 10};

    private int forumId = 950;
    private int gid = 10;
    private String community = "星布谷地";
    private TextView headTitle;
    private TextView headSub;
    private LinearLayout communityContainer;
    private final Map<Integer, Integer> levelMap = new HashMap<>();
    private boolean levelsRequested;

    private LinearLayout taskBox;
    private TextView status;
    private TextView log;
    /** 两篇主帖之间的间隔：实测服务端发帖冷却 60~90 秒，15 秒必然 1028。 */
    private static final long POST_GAP = 75000L;
    /** 遇到 1028 / -100 后的重试等待。 */
    private static final long POST_RETRY_WAIT = 60000L;
    private volatile boolean running;
    private volatile boolean stopped;
    /** -1=未探测，0=主账号，1=签到工具账号，2=两个登录态都失效。 */
    private int expMode = -1;
    private String lastPostId = "";
    private final TextView[] statusViews = new TextView[7];

    private static final String[] NAMES = {"打卡", "发主帖", "发评论", "点赞", "被点赞", "被回复", "被收藏"};
    private static final String[] EXP = {"+5", "+6", "+3", "+1", "+2", "+4", "+2"};
    private static final int[] MAX = {1, 2, 3, 10, 10, 10, 10};
    private static final boolean[] AUTO = {true, true, true, true, false, false, false};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        // 社区经验始终使用主客户端账号；避免从 Venus 页面返回时继承 Venus 登录态。
        Auth.setVenus(false);
        ExpFooter.prefetch();
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "社区经验", "停止", v -> stop()));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 16));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        content.addView(Widgets.section(this, "选择社区", null, null));
        communityContainer = Ui.col(this);
        content.addView(communityContainer);
        buildCommunityChips();

        LinearLayout head = Ui.col(this);
        head.setBackground(Ui.round(Ui.CARD, 12, this));
        head.setPadding(Ui.dp(this, 10), Ui.dp(this, 9), Ui.dp(this, 10), Ui.dp(this, 9));
        headTitle = Ui.bold(this, community + " · 频道等级", 14, Ui.TEXT);
        head.addView(headTitle);
        headSub = Ui.text(this, "今日获得经验按通用清单执行；每日次数以服务端为准", 9, Ui.SUB);
        headSub.setPadding(0, Ui.dp(this, 3), 0, 0);
        head.addView(headSub);
        content.addView(head);
        updateHead();
        loadLevels();

        content.addView(Widgets.section(this, "今日任务", null, null));
        taskBox = Ui.col(this);
        content.addView(taskBox);
        buildRows();

        View run = Widgets.bigButton(this, "一键执行可自动项（4 类）", Ui.ACCENT, v -> runAuto());
        LinearLayout.LayoutParams rlp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
        rlp.topMargin = Ui.dp(this, 8);
        content.addView(run, rlp);

        status = Ui.text(this, "未开始", 10, Ui.SUB);
        status.setPadding(0, Ui.dp(this, 6), 0, 0);
        content.addView(status);
        log = Ui.text(this, "", 10, Ui.TEXT);
        log.setTextIsSelectable(true);
        log.setPadding(0, Ui.dp(this, 4), 0, 0);
        content.addView(log);
        content.addView(Widgets.hint(this,
                "被点赞 / 被回复 / 被收藏需要其他用户操作，单账号无法自行制造，本工具不会伪造。"
                        + "\n\n发主帖会真实发到「" + community + "」主版块，请遵守版规。", null, null));

        setContentView(root);
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    private void buildCommunityChips() {
        if (communityContainer == null) return;
        String saved = Prefs.get("community_exp", "星布谷地");
        for (int i = 0; i < COMMUNITIES.length; i++) {
            if (COMMUNITIES[i].equals(saved)) {
                community = saved;
                forumId = FORUM_IDS[i];
                gid = GIDS[i];
                break;
            }
        }
        communityContainer.removeAllViews();
        LinearLayout line = null;
        for (int i = 0; i < COMMUNITIES.length; i++) {
            if (i % 3 == 0) {
                line = Ui.row(this);
                communityContainer.addView(line);
            }
            final int idx = i;
            boolean selected = COMMUNITIES[i].equals(community);
            TextView chip = Ui.text(this, COMMUNITIES[i], 10, selected ? Color.WHITE : Ui.TEXT);
            chip.setGravity(Gravity.CENTER);
            chip.setSingleLine(true);
            chip.setBackground(selected ? Ui.round(Ui.ACCENT, 8, this)
                    : Ui.stroke(Ui.CARD2, Ui.LINE, 8, this));
            chip.setOnClickListener(v -> selectCommunity(idx));
            LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(this, 28), 1);
            lp.rightMargin = Ui.dp(this, 4);
            lp.bottomMargin = Ui.dp(this, 4);
            line.addView(chip, lp);
        }
        updateHead();
    }

    private void updateHead() {
        if (headTitle == null) return;
        int lv = levelMap.get(gid) == null ? 0 : levelMap.get(gid);
        String suffix = (!Prefs.loggedIn() && !VenusAuth.loggedIn())
                ? " · 未登录" : (lv > 0 ? " · Lv" + lv : " · 读取中…");
        headTitle.setText(community + " · 频道等级" + suffix);
    }

    private void loadLevels() {
        if (levelsRequested || (!Prefs.loggedIn() && !VenusAuth.loggedIn())) return;
        levelsRequested = true;
        Ui.bg(() -> {
            Auth.bindVenus(!Prefs.loggedIn());
            try {
                Model.User me = Api.selfInfo();
                levelMap.putAll(me.gameLevels);
            } catch (Exception ignored) {
            } finally {
                Auth.unbind();
            }
            Ui.ui(this::updateHead);
        });
    }

    private void selectCommunity(int idx) {
        if (running) {
            Ui.toast(this, "执行中不能切换社区");
            return;
        }
        community = COMMUNITIES[idx];
        forumId = FORUM_IDS[idx];
        gid = GIDS[idx];
        Prefs.set("community_exp", community);
        updateHead();
        buildCommunityChips();
        for (int i = 0; i < statusViews.length; i++) {
            setTask(i, AUTO[i] ? "待执行" : "需他人互动", AUTO[i] ? Ui.ACCENT : Color.parseColor("#FFB74D"));
        }
        setStatus("已切换：" + community, Ui.ACCENT);
        log.setText("");
    }

    private void buildRows() {
        taskBox.removeAllViews();
        for (int i = 0; i < NAMES.length; i++) {
            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setBackground(Ui.round(Ui.CARD, 11, this));
            row.setPadding(Ui.dp(this, 9), Ui.dp(this, 7), Ui.dp(this, 9), Ui.dp(this, 7));
            LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(this, 5);
            row.setLayoutParams(lp);

            LinearLayout left = Ui.col(this);
            left.addView(Ui.bold(this, NAMES[i], 13, Ui.TEXT));
            TextView meta = Ui.text(this, "经验值" + EXP[i] + " · 每日 " + MAX[i] + " 次", 9,
                    AUTO[i] ? Ui.SUB : Color.parseColor("#FFB74D"));
            meta.setPadding(0, Ui.dp(this, 2), 0, 0);
            left.addView(meta);
            row.addView(left, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

            TextView st = Ui.text(this, AUTO[i] ? "待执行" : "需他人互动", 10,
                    AUTO[i] ? Ui.ACCENT : Color.parseColor("#FFB74D"));
            st.setGravity(Gravity.CENTER);
            statusViews[i] = st;
            row.addView(st, Ui.lp(Ui.dp(this, 78), LinearLayout.LayoutParams.WRAP_CONTENT));
            taskBox.addView(row);
        }
    }

    private void setTask(int i, String text, int color) {
        Ui.ui(() -> {
            statusViews[i].setText(text);
            statusViews[i].setTextColor(color);
        });
    }

    private void setStatus(String text, int color) {
        Ui.ui(() -> {
            status.setText(text);
            status.setTextColor(color);
        });
    }

    private void appendLog(String text) {
        Ui.ui(() -> log.append((log.length() == 0 ? "" : "\n") + text));
    }

    private void stop() {
        stopped = true;
        running = false;
        setStatus("已停止", Color.parseColor("#FFB74D"));
    }

    private void runAuto() {
        if (running) {
            Ui.toast(this, "正在执行");
            return;
        }
        if (!Prefs.loggedIn() && !VenusAuth.loggedIn()) {
            Ui.toast(this, "请先登录米游社");
            return;
        }
        running = true;
        stopped = false;
        expMode = -1;
        log.setText("");
        for (int i = 0; i < 4; i++) setTask(i, "待执行", Ui.ACCENT);
        setStatus("正在检查登录态…", Ui.ACCENT);
        Ui.bg(() -> {
            expMode = resolveExpAccount();
            if (expMode == 2) {
                Ui.ui(() -> {
                    running = false;
                    setStatus("登录已失效，请重新登录", Color.parseColor("#FF8A80"));
                    Ui.toast(this, "主账号与签到工具账号的登录态都已失效");
                    startActivity(new android.content.Intent(this, LoginActivity.class));
                });
                return;
            }
            Ui.ui(() -> setStatus("执行中：打卡 → 发主帖 → 发评论 → 点赞", Ui.ACCENT));
            executeAll();
        });
    }

    /**
     * 仅判断 Cookie 非空不够：过期 Cookie 会被服务端返回 -100 / not login。
     * 用只读的社区任务状态接口探测，主账号失效时回退签到工具账号。
     */
    private int resolveExpAccount() {
        if (Prefs.loggedIn() && probeExpAccount(false)) return 0;
        if (VenusAuth.loggedIn() && probeExpAccount(true)) return 1;
        return 2;
    }

    private boolean probeExpAccount(boolean venus) {
        Auth.bindVenus(venus);
        try {
            Api.bbsTasks();
            return true;
        } catch (Exception e) {
            return false;
        } finally {
            Auth.unbind();
        }
    }

    private void executeAll() {
        Auth.bindVenus(expMode == 1);
        try {
            doSign();
            sleep(1200);
            doPosts();
            sleep(1200);
            doComments();
            sleep(1200);
            doLikes();
            if (!stopped) setStatus("可自动项执行完成", Ui.ACCENT);
        } catch (Exception e) {
            appendLog("执行异常：" + e.getMessage());
            setStatus("执行异常：" + e.getMessage(), Color.parseColor("#FF8A80"));
        } finally {
            Auth.unbind();
            running = false;
        }
    }

    private void doSign() {
        if (stopped) return;
        setTask(0, "执行中", Ui.ACCENT);
        appendLog("打卡：" + community + "签到");
        try {
            Http.Resp r = Api.bbsSign(gid);
            if (r.code == 0) {
                setTask(0, "已完成", Ui.ACCENT);
                appendLog("  打卡成功");
            } else if (r.code == -5003) {
                setTask(0, "今日已签", Ui.SUB);
                appendLog("  今日已签到");
            } else if (r.code == 1034) {
                setTask(0, "需极验", Color.parseColor("#FFB74D"));
                appendLog("  需要官方人机验证");
            } else {
                setTask(0, "失败", Color.parseColor("#FF8A80"));
                appendLog("  失败：" + r.msg + "（" + r.code + "）");
            }
        } catch (Exception e) {
            setTask(0, "失败", Color.parseColor("#FF8A80"));
            appendLog("  异常：" + e.getMessage());
        }
    }

    private void doPosts() {
        if (stopped) return;
        setTask(1, "执行中", Ui.ACCENT);
        int ok = 0;
        String[] titles = {community + "日常闲聊 · 今天的一点记录", community + "打卡 · 路过留个脚印"};
        String[] bodies = {
                "今天也来" + community + "逛逛，随手记录一下。大家今天都在做什么？",
                "在" + community + "打卡，愿今天顺顺利利，也祝大家玩得开心。"};
        java.util.List<String> published = new java.util.ArrayList<>();
        for (int i = 0; i < 2 && !stopped; i++) {
            String title = titles[i] + " " + (System.currentTimeMillis() % 10000);
            String body = bodies[i] + "\n" + ExpFooter.postLine();
            appendLog("发主帖 " + (i + 1) + "/2：" + title);
            try {
                JSONObject post = new JSONObject();
                post.put("postId", "");
                post.put("forumId", String.valueOf(forumId));
                post.put("gameId", String.valueOf(gid));
                post.put("subject", title);
                SpannableString text = new SpannableString(body);
                post.put("structuredContent", RichText.toDeltaArray(text));
                post.put("cover", "");
                post.put("topicIdList", new org.json.JSONArray());
                post.put("isOriginal", 0);
                post.put("isProfit", false);
                post.put("userAIContentChoice", "USER_AI_CONTENT_CHOICE_NOT_AI");
                post.put("content", RichText.toHtml(text));
                post.put("viewType", 1);
                Http.Resp r = null;
                // 服务端发帖冷却实测约 60~90 秒：遇到 1028（操作太频繁）/-100 不算失败，等待后重试。
                for (int attempt = 0; attempt < 3 && !stopped; attempt++) {
                    if (attempt > 0) {
                        appendLog("  冷却中，等待 " + (POST_RETRY_WAIT / 1000) + " 秒后重试（第 " + (attempt + 1) + " 次）");
                        sleep(POST_RETRY_WAIT);
                        if (stopped) break;
                    }
                    r = Api.publish(post);
                    if (r.code == 1034) {
                        appendLog("  需要极验，正在打开验证窗口…");
                        java.util.Map<String, String> verify = BbsVerify.solveBlocking(this);
                        if (verify != null) {
                            appendLog("  极验通过，重试发帖");
                            r = Api.publish(post, verify);
                        }
                    }
                    if (r.code != 1028 && r.code != -100) break;
                }
                if (r != null && r.ok()) {
                    ok++;
                    String pid = r.data == null ? "" : r.data.optString("post_id", "");
                    if (!pid.isEmpty()) {
                        lastPostId = pid;
                        published.add(pid);
                        appendLog("  成功 · " + pid);
                    } else {
                        appendLog("  成功");
                    }
                } else {
                    appendLog("  失败：" + (r == null ? "无响应" : r.msg + "（" + r.code + "）"));
                }
            } catch (Exception e) {
                appendLog("  异常：" + e.getMessage());
            }
            if (i == 0 && ok > 0 && !stopped) {
                appendLog("  等待 " + (POST_GAP / 1000) + " 秒再发第二篇（发帖冷却）");
                sleep(POST_GAP);
            }
        }
        // 两篇都发完再统一删除：先删第一篇会白白占掉一次写操作，也让用户看到“只发出一篇”。
        for (String pid : published) {
            if (stopped) break;
            Http.Resp del = null;
            try {
                sleep(2000);
                del = Api.deletePost(pid);
            } catch (Exception ignored) {
            }
            if (del != null && del.ok()) {
                appendLog("  已删除 " + pid);
            } else {
                appendLog("  删除失败" + (del == null ? "" : "：" + del.msg + "（" + del.code + "）"));
            }
        }
        if (published.size() > 0 && !stopped) lastPostId = "";
        setTask(1, ok >= 2 ? "已完成" : (ok > 0 ? "部分 " + ok + "/2" : "失败"),
                ok >= 2 ? Ui.ACCENT : Color.parseColor("#FFB74D"));
    }

    private void doComments() {
        if (stopped) return;
        setTask(2, "执行中", Ui.ACCENT);
        String postId = pickPost();
        if (postId.isEmpty()) {
            setTask(2, "无可用帖子", Color.parseColor("#FFB74D"));
            appendLog("发评论：没有找到可评论的帖子");
            return;
        }
        String[] texts = {
                "路过支持一下，写得不错～",
                community + "打卡，今天也来逛逛，留个脚印。",
                "顶一下，祝" + community + "越来越好，大家开心。"};
        int ok = 0;
        for (int i = 0; i < 3 && !stopped; i++) {
            appendLog("发评论 " + (i + 1) + "/3");
            boolean done = false;
            for (String target : pickTargets(postId)) {
                try {
                    String t = texts[i] + "\n" + ExpFooter.commentLine();
                    Http.Resp r = Api.reply(target, t, RichText.toDelta(new SpannableString(t)));
                    if (r.ok()) {
                        ok++;
                        done = true;
                        String rid = r.data == null ? "" : r.data.optString("reply_id", "");
                        appendLog("  成功 · " + target);
                        if (!rid.isEmpty()) {
                            sleep(800);
                            Http.Resp del = Api.deleteReply(target, rid);
                            if (del.ok()) appendLog("  已删除");
                            else appendLog("  删除失败：" + del.msg + "（" + del.code + "）");
                        }
                        break;
                    }
                    appendLog("  失败：" + r.msg + "（" + r.code + "）");
                    if (r.code == -100) break;
                    if (r.code != -10001 && r.code != 1034) break;
                } catch (Exception e) {
                    appendLog("  异常：" + e.getMessage());
                }
            }
            if (!done) appendLog("  本条未成功");
            sleep(2500);
        }
        setTask(2, ok >= 3 ? "已完成" : (ok > 0 ? "部分 " + ok + "/3" : "失败"),
                ok >= 3 ? Ui.ACCENT : Color.parseColor("#FFB74D"));
    }

    private void doLikes() {
        if (stopped) return;
        setTask(3, "执行中", Ui.ACCENT);
        int ok = 0;
        try {
            Model.Page<Model.Post> page = Api.forumPosts(forumId, 0, "");
            int n = Math.min(page.list.size(), 20);
            for (int i = 0; i < n && ok < 10 && !stopped; i++) {
                Model.Post p = page.list.get(i);
                if (p.id.isEmpty()) continue;
                try {
                    Http.Resp r = Api.upvote(p.id, true);
                    if (r.ok()) {
                        ok++;
                        appendLog("点赞 " + ok + "/10 · " + Ui.ellipsis(p.title, 18));
                    } else if (r.code != -100) {
                        appendLog("  点赞失败：" + r.msg + "（" + r.code + "）");
                    } else {
                        break;
                    }
                } catch (Exception e) {
                    appendLog("  点赞异常：" + e.getMessage());
                }
                sleep(1200);
            }
        } catch (Exception e) {
            appendLog("点赞列表读取失败：" + e.getMessage());
        }
        setTask(3, ok >= 10 ? "已完成" : (ok > 0 ? "部分 " + ok + "/10" : "失败"),
                ok >= 10 ? Ui.ACCENT : Color.parseColor("#FFB74D"));
    }

    private String pickPost() {
        java.util.List<String> ids = pickTargets("");
        return ids.isEmpty() ? "" : ids.get(0);
    }

    /** 优先评论自己刚发的帖子，其次自己的帖子，最后才用版块普通帖；跳过置顶/公告。 */
    private java.util.List<String> pickTargets(String first) {
        java.util.List<String> ids = new java.util.ArrayList<>();
        if (first != null && !first.isEmpty()) ids.add(first);
        if (!lastPostId.isEmpty() && !ids.contains(lastPostId)) ids.add(lastPostId);
        try {
            Model.Page<Model.Post> mine = Api.userPosts(Auth.uid(), "");
            for (Model.Post p : mine.list) {
                if (p.id.isEmpty() || ids.contains(p.id)) continue;
                if (!isPlainPost(p)) continue;
                ids.add(p.id);
                if (ids.size() >= 5) return ids;
            }
        } catch (Exception ignored) {
        }
        try {
            Model.Page<Model.Post> page = Api.forumPosts(forumId, 0, "");
            for (Model.Post p : page.list) {
                if (p.id.isEmpty() || ids.contains(p.id)) continue;
                if (!isPlainPost(p)) continue;
                ids.add(p.id);
                if (ids.size() >= 5) break;
            }
        } catch (Exception ignored) {
        }
        return ids;
    }

    /** 列表里的 post_status 是嵌套对象；跳过置顶、官方公告和非正常状态帖。 */
    private boolean isPlainPost(Model.Post p) {
        if (p.raw == null) return true;
        if (p.raw.optBoolean("is_top", false)) return false;
        org.json.JSONObject st = p.raw.optJSONObject("post_status");
        if (st != null) {
            if (st.optBoolean("is_top", false) || st.optBoolean("is_official", false)) return false;
            if (st.optInt("post_status", 0) != 0) return false;
        }
        return true;
    }

    private void sleep(long ms) {
        if (stopped) return;
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }
}
