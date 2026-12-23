package com.miyoushe.watch;

import android.Manifest;
import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.text.SpannableString;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 统一签到方案：Venus 社区版块 + Venus 游戏 + 社区经验自动项。
 * 勾选结果保存到 Prefs，可修改；一键执行时签到遇到 1034 复用内置极验窗口。
 */
public class CheckInPlanActivity extends Activity {
    private static final int T_FORUM = 1;
    private static final int T_GAME = 2;
    private static final int T_EXP_SIGN = 3;
    private static final int T_EXP_POST = 4;
    private static final int T_EXP_COMMENT = 5;
    private static final int T_EXP_LIKE = 6;
    private static final int T_CLOUD = 7;
    private static final int REQ_NOTIFY = 7201;

    private final List<Item> items = new ArrayList<>();
    private LinearLayout listBox;
    private TextView summary;
    private TextView runBtn;
    private TextView retryBtn;
    private TextView remainBtn;
    private TextView log;
    private TextView alarmState;
    private TextView alarmToggle;
    private TextView batteryState;
    private TextView screenToggle;
    private boolean running;
    private boolean geetestShowing;
    private boolean geetestRetried;
    /** 0=全部选中项，1=只跑失败项，2=只跑今天还没跑过的项。 */
    private int runMode;
    private static final int MODE_ALL = 0;
    private static final int MODE_RETRY = 1;
    private static final int MODE_REMAIN = 2;
    private final Set<String> targetIds = new HashSet<>();
    /** 本轮开始前的状态快照，用来读「部分 x/y」里已完成的数量（排队中会覆盖当前状态）。 */
    private final java.util.Map<String, String> startStatus = new java.util.HashMap<>();
    /** -1=未探测，0=主账号，1=签到工具账号，2=两个登录态都失效。 */
    private int expMode = -1;
    private volatile Map<String, String> geetestHeaders;
    private Dialog geetestDialog;

    /** 自动策略：限流等待 20 分钟；失败自动重试最多 2 轮，间隔 30 秒。 */
    private static final long RATELIMIT_WAIT_MS = 20L * 60_000;
    private static final long AUTO_RETRY_DELAY_MS = 30_000;
    private static final int AUTO_RETRY_MAX = 2;
    private int policyRound;
    private TextView waitToggle;
    private TextView retryToggle;

    private String community = "星布谷地";
    private String lastPostId = "";
    private int forumId = 950;
    private int gid = 10;

    private static final class Item {
        String id;
        String title;
        int type;
        VenusDaily.Forum forum;
        VenusDaily.Game game;
        String cloudGame = "";
        boolean selected;
        TextView check;
        TextView statusView;
        String status = "待执行";
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Auth.setVenus(true);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        resolveCommunity();

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "签到方案", "保存", v -> savePlan(true)));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 12));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        content.addView(Widgets.section(this, "今日方案", null, null));
        summary = Ui.text(this, "", 10, Ui.SUB);
        summary.setPadding(0, 0, 0, Ui.dp(this, 5));
        content.addView(summary);

        LinearLayout tools = Ui.row(this);
        TextView all = Ui.text(this, "全选", 10, Ui.ACCENT);
        all.setPadding(0, 0, Ui.dp(this, 10), Ui.dp(this, 4));
        all.setOnClickListener(v -> selectAll(true));
        tools.addView(all);
        TextView none = Ui.text(this, "清空", 10, Ui.SUB);
        none.setPadding(0, 0, 0, Ui.dp(this, 4));
        none.setOnClickListener(v -> selectAll(false));
        tools.addView(none);
        content.addView(tools);

        content.addView(Widgets.section(this, "定时签到", null, null));
        LinearLayout alarmCard = Ui.col(this);
        alarmCard.setBackground(Ui.round(Ui.CARD, 10, this));
        alarmCard.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        LinearLayout.LayoutParams alp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        alp.bottomMargin = Ui.dp(this, 4);
        alarmCard.setLayoutParams(alp);
        LinearLayout alarmTop = Ui.row(this);
        alarmTop.setGravity(Gravity.CENTER_VERTICAL);
        TextView alarmTitle = Ui.bold(this, "每日自动签到", 11, Ui.TEXT);
        alarmTop.addView(alarmTitle, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        alarmToggle = Ui.text(this, "", 10, Ui.SUB);
        alarmTop.addView(alarmToggle);
        alarmCard.addView(alarmTop);
        alarmState = Ui.text(this, "", 10, Ui.SUB);
        alarmState.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        alarmCard.addView(alarmState);
        TextView alarmNote = Ui.text(this, "定时任务只做签到。", 9, Ui.SUB);
        alarmCard.addView(alarmNote);
        batteryState = Ui.text(this, "", 9, Ui.SUB);
        batteryState.setPadding(0, Ui.dp(this, 4), 0, 0);
        batteryState.setOnClickListener(v -> BatteryOptimization.open(this));
        alarmCard.addView(batteryState);
        alarmTop.setOnClickListener(v -> toggleAlarm());
        alarmState.setOnClickListener(v -> pickTime());
        content.addView(alarmCard);

        LinearLayout screenCard = Ui.row(this);
        screenCard.setGravity(Gravity.CENTER_VERTICAL);
        screenCard.setBackground(Ui.round(Ui.CARD, 10, this));
        screenCard.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        LinearLayout screenText = Ui.col(this);
        screenText.addView(Ui.bold(this, "屏幕常亮", 11, Ui.TEXT));
        TextView screenNote = Ui.text(this, "执行签到时不自动熄屏，避免半路锁屏", 9, Ui.SUB);
        screenText.addView(screenNote);
        screenCard.addView(screenText, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        screenToggle = Ui.text(this, "", 10, Ui.SUB);
        screenToggle.setGravity(Gravity.CENTER);
        screenCard.addView(screenToggle);
        screenCard.setOnClickListener(v -> toggleScreenOn());
        LinearLayout.LayoutParams scp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        scp.bottomMargin = Ui.dp(this, 4);
        content.addView(screenCard, scp);

        LinearLayout waitCard = Ui.row(this);
        waitCard.setGravity(Gravity.CENTER_VERTICAL);
        waitCard.setBackground(Ui.round(Ui.CARD, 10, this));
        waitCard.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        LinearLayout waitText = Ui.col(this);
        waitText.addView(Ui.bold(this, "限流自动等待", 11, Ui.TEXT));
        TextView waitNote = Ui.text(this, "遇到“操作频繁/限流”时等待 20 分钟再继续", 9, Ui.SUB);
        waitText.addView(waitNote);
        waitCard.addView(waitText, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        waitToggle = Ui.text(this, "", 10, Ui.SUB);
        waitToggle.setGravity(Gravity.CENTER);
        waitCard.addView(waitToggle);
        waitCard.setOnClickListener(v -> toggleWait());
        LinearLayout.LayoutParams wcp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        wcp.bottomMargin = Ui.dp(this, 4);
        content.addView(waitCard, wcp);

        LinearLayout retryCard = Ui.row(this);
        retryCard.setGravity(Gravity.CENTER_VERTICAL);
        retryCard.setBackground(Ui.round(Ui.CARD, 10, this));
        retryCard.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        LinearLayout retryText = Ui.col(this);
        retryText.addView(Ui.bold(this, "失败自动重试", 11, Ui.TEXT));
        TextView retryNote = Ui.text(this, "失败项最多自动重试 2 轮，间隔 30 秒", 9, Ui.SUB);
        retryText.addView(retryNote);
        retryCard.addView(retryText, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        retryToggle = Ui.text(this, "", 10, Ui.SUB);
        retryToggle.setGravity(Gravity.CENTER);
        retryCard.addView(retryToggle);
        retryCard.setOnClickListener(v -> toggleRetry());
        LinearLayout.LayoutParams rcp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rcp.bottomMargin = Ui.dp(this, 4);
        content.addView(retryCard, rcp);
        content.addView(Widgets.section(this, "签到记录", "查看", v ->
                startActivity(new Intent(this, CheckInHistoryActivity.class))));

        listBox = Ui.col(this);
        content.addView(listBox);

        runBtn = (TextView) Widgets.bigButton(this, "一键执行", Ui.ACCENT, v -> runPlan());
        LinearLayout.LayoutParams rlp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
        rlp.topMargin = Ui.dp(this, 8);
        content.addView(runBtn, rlp);

        retryBtn = (TextView) Widgets.bigButton(this, "", Ui.GOLD, v -> runRetry());
        retryBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams tlp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38));
        tlp.topMargin = Ui.dp(this, 6);
        content.addView(retryBtn, tlp);

        remainBtn = (TextView) Widgets.bigButton(this, "", Ui.ACCENT, v -> runRemain());
        remainBtn.setVisibility(View.GONE);
        LinearLayout.LayoutParams mlp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38));
        mlp.topMargin = Ui.dp(this, 6);
        content.addView(remainBtn, mlp);

        log = Ui.text(this, "勾选项目后保存方案；签到遇到极验会自动弹窗。", 10, Ui.SUB);
        log.setPadding(0, Ui.dp(this, 6), 0, 0);
        log.setTextIsSelectable(true);
        content.addView(log);

        buildItems();
        loadPlan();
        buildRows();
        applyTodayState();
        refreshAlarm();
        refreshScreenOn();
        refreshPolicyToggles();
        ExpFooter.prefetch();
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }


    @Override
    protected void onResume() {
        super.onResume();
        CaptchaExt.reload(this);
        refreshAlarm();
        refreshScreenOn();
        refreshPolicyToggles();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIFY) {
            Ui.toast(this, grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED
                    ? "通知权限已开启" : "通知权限未开启，定时签到仍会执行");
        }
    }

    /** 屏幕常亮开关：开则本次停留期间不熄屏，关则恢复系统默认。 */
    private void refreshScreenOn() {
        boolean on = CheckInStore.screenOn();
        if (screenToggle != null) {
            screenToggle.setText(on ? "已开启" : "点击开启");
            screenToggle.setTextColor(on ? Ui.GREEN : Ui.SUB);
        }
        applyScreenOn(on);
    }

    private void applyScreenOn(boolean on) {
        if (on) {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        }
    }

    private void toggleScreenOn() {
        boolean on = !CheckInStore.screenOn();
        CheckInStore.setScreenOn(on);
        refreshScreenOn();
        Ui.toast(this, on ? "已保持屏幕常亮" : "已恢复自动熄屏");
    }

    private void refreshPolicyToggles() {
        boolean w = CheckInStore.autoWaitRatelimit();
        if (waitToggle != null) {
            waitToggle.setText(w ? "已开启" : "点击开启");
            waitToggle.setTextColor(w ? Ui.GREEN : Ui.SUB);
        }
        boolean r = CheckInStore.autoRetryFailed();
        if (retryToggle != null) {
            retryToggle.setText(r ? "已开启" : "点击开启");
            retryToggle.setTextColor(r ? Ui.GREEN : Ui.SUB);
        }
    }

    private void toggleWait() {
        boolean on = !CheckInStore.autoWaitRatelimit();
        CheckInStore.setAutoWaitRatelimit(on);
        refreshPolicyToggles();
        Ui.toast(this, on ? "已开启限流自动等待 20 分钟" : "已关闭限流自动等待");
    }

    private void toggleRetry() {
        boolean on = !CheckInStore.autoRetryFailed();
        CheckInStore.setAutoRetryFailed(on);
        refreshPolicyToggles();
        Ui.toast(this, on ? "已开启失败自动重试（2 轮）" : "已关闭失败自动重试");
    }

    private void refreshAlarm() {
        boolean on = CheckInScheduler.enabled();
        if (alarmToggle != null) {
            alarmToggle.setText(on ? "已开启" : "点击开启");
            alarmToggle.setTextColor(on ? Ui.GREEN : Ui.SUB);
        }
        if (alarmState != null) {
            alarmState.setText(on
                    ? "每天 " + CheckInStore.timeText() + " · 到点后台执行"
                    : "未开启 · 点这里设置时间");
            alarmState.setTextColor(on ? Ui.TEXT : Ui.SUB);
        }
        if (batteryState != null) {
            boolean ignoring = BatteryOptimization.isIgnoring(this);
            batteryState.setText(Build.VERSION.SDK_INT < 23
                    ? "电池优化：系统版本无需关闭"
                    : "电池优化：" + (ignoring ? "已关闭 · 后台更稳定" : "仍受限 · 点此关闭"));
            batteryState.setTextColor(ignoring ? Ui.GREEN : Ui.GOLD);
        }
    }

    private void toggleAlarm() {
        boolean on = !CheckInScheduler.enabled();
        if (on) savePlan(false);
        CheckInScheduler.setEnabled(on);
        CheckInScheduler.schedule(this);
        refreshAlarm();
        if (on) askNotifyPermission();
        Ui.toast(this, on ? "已开启每天 " + CheckInStore.timeText() + " 自动签到"
                : "已关闭自动签到");
    }

    private void pickTime() {
        final int[] hour = {CheckInStore.hour()};
        final int[] minute = {CheckInStore.minute()};
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout panel = Ui.col(this);
        panel.setBackground(Ui.round(Ui.CARD, 14, this));
        panel.setPadding(Ui.dp(this, 10), Ui.dp(this, 9), Ui.dp(this, 10), Ui.dp(this, 9));
        panel.addView(Ui.bold(this, "每日签到时间", 13, Ui.TEXT));
        TextView sub = Ui.text(this, "到点后自动执行勾选的签到项目", 9, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 7));
        panel.addView(sub);
        addStepper(panel, "小时", hour, 0, 23, 1);
        addStepper(panel, "分钟", minute, 0, 59, 5);
        LinearLayout buttons = Ui.row(this);
        buttons.setPadding(0, Ui.dp(this, 7), 0, 0);
        TextView cancel = Ui.text(this, "取消", 11, Ui.SUB);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 8, this));
        cancel.setOnClickListener(v -> dialog.dismiss());
        buttons.addView(cancel, Ui.lp(0, Ui.dp(this, 34), 1));
        TextView save = Ui.text(this, "保存", 11, Ui.GREEN);
        save.setGravity(Gravity.CENTER);
        save.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 8, this));
        save.setOnClickListener(v -> {
            Prefs.setInt(CheckInStore.K_ALARM_HOUR, hour[0]);
            Prefs.setInt(CheckInStore.K_ALARM_MINUTE, minute[0]);
            if (!CheckInScheduler.enabled()) CheckInScheduler.setEnabled(true);
            CheckInScheduler.schedule(this);
            refreshAlarm();
            askNotifyPermission();
            dialog.dismiss();
            Ui.toast(this, "已设置每天 " + CheckInStore.timeText() + " 自动签到");
        });
        LinearLayout.LayoutParams slp = Ui.lp(0, Ui.dp(this, 34), 1);
        slp.leftMargin = Ui.dp(this, 6);
        buttons.addView(save, slp);
        panel.addView(buttons);
        dialog.setContentView(panel);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(Ui.dp(this, 210), WindowManager.LayoutParams.WRAP_CONTENT);
        }
    }

    private void addStepper(LinearLayout parent, String label, int[] value, int min, int max, int step) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
        TextView name = Ui.text(this, label, 11, Ui.SUB);
        row.addView(name, Ui.lp(Ui.dp(this, 42), Ui.dp(this, 30)));
        TextView minus = Ui.text(this, "−", 16, Ui.ACCENT);
        minus.setGravity(Gravity.CENTER);
        minus.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 8, this));
        row.addView(minus, Ui.lp(Ui.dp(this, 38), Ui.dp(this, 30)));
        final TextView number = Ui.text(this, CheckInStore.two(value[0]), 14, Ui.TEXT);
        number.setGravity(Gravity.CENTER);
        row.addView(number, Ui.lp(0, Ui.dp(this, 30), 1));
        TextView plus = Ui.text(this, "+", 16, Ui.ACCENT);
        plus.setGravity(Gravity.CENTER);
        plus.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 8, this));
        row.addView(plus, Ui.lp(Ui.dp(this, 38), Ui.dp(this, 30)));
        minus.setOnClickListener(v -> {
            value[0] = value[0] - step;
            if (value[0] < min) value[0] = max - ((max - min) % step);
            number.setText(CheckInStore.two(value[0]));
        });
        plus.setOnClickListener(v -> {
            value[0] = value[0] + step;
            if (value[0] > max) value[0] = min;
            number.setText(CheckInStore.two(value[0]));
        });
        parent.addView(row);
    }

    private void askNotifyPermission() {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFY);
        }
    }

    private void resolveCommunity() {
        String saved = Prefs.get("community_exp", "星布谷地");
        for (int i = 0; i < CommunityExpActivity.COMMUNITIES.length; i++) {
            if (CommunityExpActivity.COMMUNITIES[i].equals(saved)) {
                community = saved;
                forumId = CommunityExpActivity.FORUM_IDS[i];
                gid = CommunityExpActivity.GIDS[i];
                return;
            }
        }
        community = CommunityExpActivity.COMMUNITIES[CommunityExpActivity.COMMUNITIES.length - 1];
        forumId = CommunityExpActivity.FORUM_IDS[CommunityExpActivity.FORUM_IDS.length - 1];
        gid = CommunityExpActivity.GIDS[CommunityExpActivity.GIDS.length - 1];
    }

    private void buildItems() {
        items.clear();
        for (VenusDaily.Forum f : VenusDaily.FORUMS) {
            Item it = new Item();
            it.id = "f" + f.gid;
            it.title = "社区 · " + f.label;
            it.type = T_FORUM;
            it.forum = f;
            items.add(it);
        }
        for (VenusDaily.Game g : VenusDaily.GAMES) {
            Item it = new Item();
            it.id = "g" + g.name;
            it.title = "游戏 · " + g.name;
            it.type = T_GAME;
            it.game = g;
            items.add(it);
        }
        addCloud(CheckInStore.CLOUD_GENSHIN, "云原神");
        addCloud(CheckInStore.CLOUD_ZZZ, "云绝区零");
        for (VenusDaily.Forum f : VenusDaily.FORUMS) {
            addExp(f, "sign", "打卡", T_EXP_SIGN);
            addExp(f, "post", "发主帖 ×2", T_EXP_POST);
            addExp(f, "comment", "发评论 ×3", T_EXP_COMMENT);
            addExp(f, "like", "点赞 ×10", T_EXP_LIKE);
        }
    }

    private void addCloud(String id, String name) {
        Item it = new Item();
        it.id = id;
        it.title = "云游戏 · " + name;
        it.type = T_CLOUD;
        it.cloudGame = id.equals(CheckInStore.CLOUD_ZZZ) ? "zzz" : "genshin";
        items.add(it);
    }

    private void addExp(VenusDaily.Forum f, String key, String title, int type) {
        Item it = new Item();
        it.id = "e" + f.gid + "_" + key;
        it.title = "社区经验 · " + f.label + " · " + title;
        it.type = type;
        it.forum = f;
        items.add(it);
    }

    private void loadPlan() {
        String saved = Prefs.get(CheckInStore.PLAN_KEY, null);
        Set<String> ids = new HashSet<>();
        if (saved != null && !saved.isEmpty()) {
            for (String x : saved.split(",")) if (!x.trim().isEmpty()) ids.add(x.trim());
        }
        boolean defaultAll = saved == null;
        // 兼容旧方案 e_sign / e_post / e_comment / e_like：迁移为各社区同名任务。
        for (String legacy : new String[]{"sign", "post", "comment", "like"}) {
            if (ids.contains("e_" + legacy)) {
                for (VenusDaily.Forum f : VenusDaily.FORUMS) ids.add("e" + f.gid + "_" + legacy);
            }
        }
        // 2.1.21 新增星布谷地游戏签到：旧方案首次打开时默认勾上，之后遵循用户保存。
        if (!Prefs.getBool("checkin_planet_migrated_v1", false)) {
            if (saved != null && !saved.isEmpty()) ids.add("g星布谷地");
            Prefs.setBool("checkin_planet_migrated_v1", true);
        }
        // 2.1.54 新增云游戏：旧方案若已勾选全部游戏，自动补上两项云游戏。
        if (!Prefs.getBool("checkin_cloud_migrated_v1", false)) {
            if (saved != null && !saved.isEmpty()) {
                boolean allGames = true;
                for (VenusDaily.Game g : VenusDaily.GAMES) {
                    if (!ids.contains("g" + g.name)) {
                        allGames = false;
                        break;
                    }
                }
                if (allGames) {
                    ids.add(CheckInStore.CLOUD_GENSHIN);
                    ids.add(CheckInStore.CLOUD_ZZZ);
                }
            }
            Prefs.setBool("checkin_cloud_migrated_v1", true);
        }
        for (Item it : items) it.selected = defaultAll || ids.contains(it.id);
    }

    private void buildRows() {
        listBox.removeAllViews();
        addGroup("社区签到", T_FORUM);
        addGroup("游戏签到", T_GAME);
        addCloudGroup();
        for (VenusDaily.Forum f : VenusDaily.FORUMS) addExpGroup(f);
        updateSummary();
    }

    private void addGroup(String title, int type) {
        listBox.addView(Widgets.section(this, title, null, null));
        for (Item it : items) if (it.type == type) addRow(it);
    }

    private void addCloudGroup() {
        listBox.addView(Widgets.section(this, "云游戏签到", "Token 管理", v ->
                startActivity(new Intent(this, CloudSignActivity.class))));
        for (Item it : items) if (it.type == T_CLOUD) addRow(it);
    }

    private void addExpGroup(VenusDaily.Forum f) {
        listBox.addView(Widgets.section(this, "社区经验 · " + f.label, null, null));
        for (Item it : items) {
            if (it.type >= T_EXP_SIGN && it.forum == f) addRow(it);
        }
    }

    private void addRow(Item it) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.round(it.selected ? Ui.CARD : Ui.CARD2, 10, this));
        row.setPadding(Ui.dp(this, 8), Ui.dp(this, 5), Ui.dp(this, 8), Ui.dp(this, 5));
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 4);
        row.setLayoutParams(lp);

        TextView check = Ui.text(this, it.selected ? "✓" : "○", 14,
                it.selected ? Ui.ACCENT : Ui.SUB);
        check.setGravity(Gravity.CENTER);
        check.setOnClickListener(v -> toggle(it));
        it.check = check;
        row.addView(check, Ui.lp(Ui.dp(this, 22), Ui.dp(this, 26)));

        TextView titleView = Ui.text(this, it.title, 11, it.selected ? Ui.TEXT : Ui.SUB);
        titleView.setSingleLine(true);
        row.addView(titleView, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        it.status = it.selected ? restoredStatus(it) : "未选";
        TextView st = Ui.text(this, it.status, 9, it.selected ? Ui.ACCENT : Ui.SUB);
        st.setGravity(Gravity.CENTER);
        it.statusView = st;
        row.addView(st, Ui.lp(Ui.dp(this, 56), LinearLayout.LayoutParams.WRAP_CONTENT));
        row.setOnClickListener(v -> toggle(it));
        listBox.addView(row);
    }

    private void toggle(Item it) {
        if (running) {
            Ui.toast(this, "执行中不能修改方案");
            return;
        }
        it.selected = !it.selected;
        it.check.setText(it.selected ? "✓" : "○");
        it.check.setTextColor(it.selected ? Ui.ACCENT : Ui.SUB);
        it.status = it.selected ? restoredStatus(it) : "未选";
        if (it.statusView != null) {
            it.statusView.setText(it.status);
            it.statusView.setTextColor(it.selected ? resultColor(it.status) : Ui.SUB);
        }
        updateSummary();
    }

    private void selectAll(boolean on) {
        if (running) return;
        for (Item it : items) {
            it.selected = on;
            if (it.check != null) {
                it.check.setText(on ? "✓" : "○");
                it.check.setTextColor(on ? Ui.ACCENT : Ui.SUB);
            }
            it.status = on ? restoredStatus(it) : "未选";
            if (it.statusView != null) {
                it.statusView.setText(it.status);
                it.statusView.setTextColor(on ? resultColor(it.status) : Ui.SUB);
            }
        }
        updateSummary();
    }

    private void updateSummary() {
        int n = 0;
        for (Item it : items) if (it.selected) n++;
        int ok = 0, bad = 0;
        for (Item it : items) {
            if (!it.selected) continue;
            if (isRetryable(it)) bad++;
            else if (isDone(it)) ok++;
        }
        String text = "已选 " + n + " / " + items.size() + " 项 · 方案可修改，点右上角保存";
        if (ok + bad > 0) text += " · 今日已完成 " + ok + (bad > 0 ? " · 未完成 " + bad : "");
        if (summary != null) summary.setText(text);
        if (runBtn != null) runBtn.setText("一键执行（" + n + "）");
        refreshActionButtons();
    }

    private void savePlan(boolean toast) {
        StringBuilder sb = new StringBuilder();
        for (Item it : items) {
            if (!it.selected) continue;
            if (sb.length() > 0) sb.append(',');
            sb.append(it.id);
        }
        Prefs.set(CheckInStore.PLAN_KEY, sb.toString());
        if (toast) Ui.toast(this, "方案已保存");
    }

    /** 把今天已执行的结果回填到列表，退出重进也能看到。 */
    private void applyTodayState() {
        CheckInDayState.ensureToday();
        for (Item it : items) {
            if (!it.selected) continue;
            String saved = CheckInDayState.status(it.id);
            if (saved.isEmpty()) continue;
            it.status = saved;
            if (it.statusView != null) {
                it.statusView.setText(saved);
                it.statusView.setTextColor(resultColor(saved));
            }
        }
        updateSummary();
    }

    private void runPlan() {
        startRun(MODE_ALL);
    }

    private void runRetry() {
        if (running) return;
        if (countFailed() == 0) {
            refreshActionButtons();
            Ui.toast(this, "当前没有未完成的任务");
            return;
        }
        startRun(MODE_RETRY);
    }

    private void runRemain() {
        if (running) return;
        if (countRemain() == 0) {
            refreshActionButtons();
            Ui.toast(this, "今天的任务都已执行");
            return;
        }
        startRun(MODE_REMAIN);
    }

    private void startRun(int mode) {
        if (running) return;
        if (!VenusAuth.loggedIn()) {
            Ui.toast(this, "请先登录签到工具账号");
            startActivity(new android.content.Intent(this, VenusLoginActivity.class));
            return;
        }
        CheckInDayState.ensureToday();
        targetIds.clear();
        startStatus.clear();
        int n = 0;
        for (Item it : items) {
            if (!it.selected) continue;
            boolean take = mode == MODE_ALL
                    || (mode == MODE_RETRY && isRetryable(it))
                    || (mode == MODE_REMAIN && isRemain(it));
            if (!take) continue;
            targetIds.add(it.id);
            n++;
        }
        if (n == 0) {
            Ui.toast(this, mode == MODE_RETRY ? "当前没有未完成的任务"
                    : mode == MODE_REMAIN ? "今天的任务都已执行" : "请先勾选签到项目");
            refreshActionButtons();
            return;
        }
        runMode = mode;
        if (mode == MODE_ALL) savePlan(false);
        running = true;
        geetestRetried = false;
        policyRound = 0;
        expMode = -1;
        runBtn.setTextColor(Ui.SUB);
        runBtn.setText("执行中…");
        retryBtn.setVisibility(View.GONE);
        remainBtn.setVisibility(View.GONE);
        log.setText("");
        for (Item it : items) {
            if (mode != MODE_ALL && !targetIds.contains(it.id)) continue;
            if (it.selected && it.status != null) startStatus.put(it.id, it.status);
            setStatus(it, it.selected ? "排队中" : "未选", Ui.SUB);
        }
        append(mode == MODE_RETRY ? "开始重试 " + n + " 项未完成任务"
                : mode == MODE_REMAIN ? "开始执行剩余 " + n + " 项任务"
                : "开始执行 " + n + " 项");
        Ui.bg(this::executeAll);
    }

    private boolean targeted(Item it) {
        return it.selected && (runMode == MODE_ALL || targetIds.contains(it.id));
    }

    /** 今天的记录里有失败，或只完成了一部分（部分 1/2 这类），都算未完成、可重试。 */
    private boolean isRetryable(Item it) {
        if (!it.selected || it.status == null) return false;
        String s = it.status;
        if (isPartial(s)) return true;
        if (VenusDaily.isBad(s)) return true;
        return s.contains("失败") || s.startsWith("未配置") || s.equals("无可用帖子");
    }

    /** 「部分 1/2」这种跑了一半的状态。 */
    private static boolean isPartial(String s) {
        return s != null && s.startsWith("部分 ");
    }

    /** 从「部分 x/y」里取出已经完成的次数，用来只补做剩下的。 */
    private static int partialDone(String s, int total) {
        if (!isPartial(s)) return 0;
        try {
            String body = s.substring(3).trim();
            int slash = body.indexOf('/');
            if (slash > 0) body = body.substring(0, slash);
            int n = Integer.parseInt(body.trim());
            return Math.max(0, Math.min(n, total));
        } catch (Exception e) {
            return 0;
        }
    }

    /** 今天已经跑出结果（成功或失败都算），用来区分“剩余”。 */
    private boolean isDone(Item it) {
        String s = it.status == null ? "" : it.status;
        if (s.isEmpty() || s.equals("未选") || s.equals("待执行") || s.equals("排队中")
                || s.equals("执行中") || s.contains("极验")) return false;
        return true;
    }

    /** 勾选但今天还没有任何结果的任务。 */
    private boolean isRemain(Item it) {
        return it.selected && !isDone(it);
    }

    private int countFailed() {
        int n = 0;
        for (Item it : items) if (isRetryable(it)) n++;
        return n;
    }

    private int countRemain() {
        int n = 0;
        for (Item it : items) if (isRemain(it)) n++;
        return n;
    }

    private void refreshActionButtons() {
        if (retryBtn == null || remainBtn == null) return;
        int bad = running ? 0 : countFailed();
        if (bad > 0) {
            retryBtn.setText("重试未完成 " + bad + " 项");
            retryBtn.setVisibility(View.VISIBLE);
        } else {
            retryBtn.setVisibility(View.GONE);
        }
        int remain = running ? 0 : countRemain();
        int ok = 0;
        for (Item it : items) if (it.selected && isDone(it) && !isRetryable(it)) ok++;
        // 还没执行过任何一项时不显示，避免和“一键执行”重复。
        if (remain > 0 && ok + bad > 0) {
            remainBtn.setText("一键执行剩余任务 " + remain + " 项");
            remainBtn.setVisibility(View.VISIBLE);
        } else {
            remainBtn.setVisibility(View.GONE);
        }
    }

    /** 先签到，遇到极验中断；验证成功后从头重跑（已完成的项会返回已签/完成）。 */
    private void executeAll() {
        int verify = runSignTasks();
        if (verify > 0 && !geetestRetried) {
            Ui.ui(() -> {
                running = false;
                runBtn.setTextColor(Ui.ACCENT);
                updateSummary();
                append("有 " + verify + " 项需要极验，正在打开验证窗口…");
                showGeetest(() -> {
                    geetestRetried = true;
                    running = true;
                    runBtn.setTextColor(Ui.SUB);
                    runBtn.setText("执行中…");
                    Ui.bg(this::executeAll);
                });
            });
            return;
        }
        if (verify > 0) append("仍有 " + verify + " 项需极验，可稍后点右上保存方案再重试");
        runExpTasks();
        Ui.ui(() -> {
            running = false;
            runBtn.setTextColor(Ui.ACCENT);
            updateSummary();
            saveCheckInHistory();
            append((runMode == MODE_RETRY ? "重试完成"
                    : runMode == MODE_REMAIN ? "剩余任务执行完成" : "执行完成")
                    + " · 结果已写入签到记录");
            schedulePolicyPass();
        });
    }

    /** 限流 / 操作频繁：不纳入普通重试，由自动等待策略单独处理。 */
    private static boolean isRatelimit(String s) {
        return s != null && (s.startsWith("限流") || s.contains("操作频繁")
                || s.contains("过于频繁") || s.contains("频繁"));
    }

    /** 可自动重试的失败项：排除登录失效、未绑定角色、限流、需极验。 */
    private static boolean retryableFail(String s) {
        if (s == null || s.isEmpty()) return false;
        if (VenusDaily.needsVerify(s)) return false;
        if (s.contains("登录失效") || s.contains("未绑定角色")) return false;
        if (isRatelimit(s)) return false;
        if (isPartial(s)) return true;
        return VenusDaily.isBad(s) || s.contains("失败");
    }

    /** 首轮结束后按开关决定：限流先等 20 分钟，其余失败项隔 30 秒重试。 */
    private void schedulePolicyPass() {
        if (isFinishing()) return;
        Ui.bg(() -> {
            try { Thread.sleep(1_500); } catch (InterruptedException ignored) { return; }
            if (isFinishing()) return;
            policyPass();
        });
    }

    private void policyPass() {
        if (isFinishing()) return;
        List<Item> ratelimit = new ArrayList<>();
        List<Item> fails = new ArrayList<>();
        for (Item it : items) {
            if (!targeted(it)) continue;
            String s = it.status == null ? "" : it.status;
            if (isRatelimit(s)) ratelimit.add(it);
            else if (retryableFail(s)) fails.add(it);
        }
        if (!ratelimit.isEmpty() && CheckInStore.autoWaitRatelimit()) {
            if (sleepWithNotice("检测到「操作频繁/限流」，20 分钟后自动继续（" + ratelimit.size() + " 项）",
                    RATELIMIT_WAIT_MS)) {
                resumeItems(ratelimit, "限流后自动续跑");
            }
            return;
        }
        if (!fails.isEmpty() && CheckInStore.autoRetryFailed() && policyRound < AUTO_RETRY_MAX) {
            policyRound++;
            if (sleepWithNotice("失败 " + fails.size() + " 项，30 秒后自动重试（第 "
                    + policyRound + "/" + AUTO_RETRY_MAX + " 次）", AUTO_RETRY_DELAY_MS)) {
                resumeItems(fails, "失败自动重试");
            }
            return;
        }
        policyRound = 0;
    }

    private boolean sleepWithNotice(String msg, long ms) {
        append(msg);
        long waited = 0;
        while (waited < ms) {
            if (isFinishing()) return false;
            long slice = Math.min(10_000, ms - waited);
            try { Thread.sleep(slice); } catch (InterruptedException e) { return false; }
            waited += slice;
        }
        return !isFinishing();
    }

    private void resumeItems(List<Item> list, String label) {
        targetIds.clear();
        startStatus.clear();
        for (Item it : list) targetIds.add(it.id);
        runMode = MODE_RETRY;
        Ui.ui(() -> {
            if (isFinishing()) return;
            running = true;
            runBtn.setTextColor(Ui.SUB);
            runBtn.setText("执行中…");
            for (Item it : items) {
                if (it.selected && it.status != null) startStatus.put(it.id, it.status);
                if (targetIds.contains(it.id)) setStatus(it, "排队中", Ui.SUB);
            }
            append("开始" + label + " " + list.size() + " 项");
            Ui.bg(this::executeAll);
        });
    }

    private void saveCheckInHistory() {
        int ok = 0, fail = 0, part = 0, verify = 0;
        for (Item it : items) {
            if (!targeted(it)) continue;
            String s = it.status == null ? "" : it.status;
            if (s.contains("极验") || s.equals("需验证")) {
                verify++;
            } else if (isPartial(s)) {
                part++;
            } else if (VenusDaily.isBad(s) || s.startsWith("未配置")) {
                fail++;
            } else if (!s.equals("未选") && !s.equals("待执行") && !s.equals("排队中")) {
                ok++;
            }
        }
        String logText = log == null ? "" : log.getText().toString();
        CheckInHistory.add(logText, ok, fail, part, verify);
    }

    private int runSignTasks() {
        boolean hasBbs = false;
        Set<Integer> selectedGids = new HashSet<>();
        for (Item it : items) {
            if (!targeted(it)) continue;
            if (it.type == T_FORUM) {
                hasBbs = true;
                selectedGids.add(it.forum.gid);
            }
            if (it.type == T_EXP_SIGN) hasBbs = true;
        }
        Boolean bbsDone = null;
        String bbsProblem = null;
        if (hasBbs) {
            String pre = Auth.bbsPreflight();
            if (!pre.isEmpty()) {
                bbsProblem = pre;
            } else {
                try {
                    bbsDone = VenusDaily.bbsState(geetestHeaders).completed;
                } catch (Api.ApiException e) {
                    if (e.code == 1034) bbsProblem = "需极验";
                    else if (Auth.isLoginError(e.code, e.getMessage())) bbsProblem = "登录失效：请重新登录";
                    else bbsProblem = "失败：" + shortMsg(e.getMessage());
                } catch (Exception e) {
                    if (Auth.isLoginError(-1, e.getMessage())) bbsProblem = "登录失效：请重新登录";
                    else bbsProblem = "失败：" + shortMsg(e.getMessage());
                }
            }
        }

        // 1034 不能等所有社区/游戏都跑完再弹：立刻中止本轮，交给 executeAll 打开极验。
        if (bbsProblem != null && VenusDaily.needsVerify(bbsProblem)) {
            int waiting = 0;
            for (Item it : items) {
                if (!targeted(it) || (it.type != T_FORUM && it.type != T_EXP_SIGN)) continue;
                setStatus(it, "等待极验", Ui.GOLD);
                waiting++;
            }
            append("社区签到需要极验，立即打开验证窗口");
            return Math.max(1, waiting);
        }

        int verify = 0;
        Set<Integer> doneForumGids = new HashSet<>();
        for (Item it : items) {
            if (!targeted(it) || it.type != T_FORUM) continue;
            String result;
            if (bbsProblem != null) result = bbsProblem;
            else result = VenusDaily.signForum(it.forum, bbsDone != null && bbsDone, geetestHeaders);
            doneForumGids.add(it.forum.gid);
            setStatus(it, result, resultColor(result));
            append(it.title + "：" + result);
            if (VenusDaily.needsVerify(result)) {
                append("检测到极验，立即打开验证窗口");
                return verify + 1;
            }
            // 已签 / 今日已完成无需等待；只有真正签到成功才短暂间隔，避免连续请求触发限流。
            if ("成功".equals(result)) sleep(350);
        }
        for (Item it : items) {
            if (!targeted(it) || it.type != T_EXP_SIGN) continue;
            int g = it.forum == null ? gid : it.forum.gid;
            if (doneForumGids.contains(g)) {
                setStatus(it, "已由社区签到覆盖", Ui.SUB);
                append(it.title + "：已由社区签到覆盖");
                continue;
            }
            String result;
            try {
                VenusDaily.Forum f = it.forum != null ? it.forum : forumOfGid(g);
                if (f == null) result = "失败：未找到社区";
                else if (bbsProblem != null) result = bbsProblem;
                else result = VenusDaily.signForum(f, bbsDone != null && bbsDone, geetestHeaders);
            } catch (Exception e) {
                result = "失败：" + shortMsg(e.getMessage());
            }
            setStatus(it, result, resultColor(result));
            append(it.title + "：" + result);
            if (VenusDaily.needsVerify(result)) {
                append("检测到极验，立即打开验证窗口");
                return verify + 1;
            }
            // 已签 / 今日已完成无需等待；只有真正签到成功才短暂间隔，避免连续请求触发限流。
            if ("成功".equals(result)) sleep(350);
        }
        for (Item it : items) {
            if (!targeted(it) || it.type != T_GAME) continue;
            String result = VenusDaily.signGame(it.game, geetestHeaders);
            setStatus(it, result, resultColor(result));
            append(it.title + "：" + result);
            if (VenusDaily.needsVerify(result)) {
                append("检测到极验，立即打开验证窗口");
                return verify + 1;
            }
            if (result.startsWith("成功")) sleep(350);
        }
        for (Item it : items) {
            if (!targeted(it) || it.type != T_CLOUD) continue;
            String result = cloudResult(it.cloudGame);
            setStatus(it, result, resultColor(result));
            append(it.title + "：" + result);
        }
        return verify;
    }

    private String cloudResult(String game) {
        String token = Prefs.get("zzz".equals(game) ? "cloud_token_zzz" : "cloud_token_genshin", "");
        if (token == null || token.length() < 32 || token.contains(" ")
                || "undefined".equalsIgnoreCase(token) || "null".equalsIgnoreCase(token)) {
            return "未配置 Token";
        }
        try {
            Api.CloudResult c = Api.cloudSign(game, token);
            if (c.sendFreeTime > 0) return "成功 +" + c.sendFreeTime + " 分钟";
            if (c.freeTime >= 600) return "余额充足";
            if (c.freeTime >= 0) return "已签/未发放";
            return "钱包已响应";
        } catch (Exception e) {
            return "失败：" + shortMsg(e.getMessage());
        }
    }

    private void runExpTasks() {
        if (expMode < 0) expMode = resolveExpAccount();
        if (expMode == 2) {
            append("社区经验：主账号与签到工具账号的登录态都已失效，已跳过");
            return;
        }
        for (VenusDaily.Forum f : VenusDaily.FORUMS) {
            Item post = find("e" + f.gid + "_post");
            Item comment = find("e" + f.gid + "_comment");
            Item like = find("e" + f.gid + "_like");
            boolean postOn = post != null && targeted(post);
            boolean commentOn = comment != null && targeted(comment);
            boolean likeOn = like != null && targeted(like);
            if (!postOn && !commentOn && !likeOn) continue;
            community = f.label;
            gid = f.gid;
            forumId = forumIdForGid(f.gid);
            lastPostId = "";
            append("—— " + community + " 社区经验 ——");
            if (postOn) doPosts(post);
            if (commentOn) doComments(comment);
            if (likeOn) doLikes(like);
            sleep(3000);
        }
    }

    private int forumIdForGid(int gid) {
        for (int i = 0; i < CommunityExpActivity.GIDS.length; i++) {
            if (CommunityExpActivity.GIDS[i] == gid) return CommunityExpActivity.FORUM_IDS[i];
        }
        return gid;
    }

    private Item find(String id) {
        for (Item it : items) if (id.equals(it.id)) return it;
        return null;
    }

    private VenusDaily.Forum forumOfGid(int gid) {
        for (VenusDaily.Forum f : VenusDaily.FORUMS) if (f.gid == gid) return f;
        return null;
    }

    private void doPosts(Item it) {
        if (!targeted(it)) return;
        int ok = partialDone(startStatus.get(it.id), 2);
        setStatus(it, "执行中", Ui.GOLD);
        if (ok > 0) append("今天已发 " + ok + "/2 篇，只补发剩余 " + (2 - ok) + " 篇");
        String[] titles = {community + "日常闲聊 · 今天的一点记录", community + "打卡 · 路过留个脚印"};
        String[] bodies = {
                "今天也来" + community + "逛逛，随手记录一下。大家今天都在做什么？",
                "在" + community + "打卡，愿今天顺顺利利，也祝大家玩得开心。"};
        for (int i = ok; i < 2; i++) {
            String title = titles[i] + " " + (System.currentTimeMillis() % 10000);
            String body = bodies[i] + "\n" + ExpFooter.postLine();
            append("发主帖 " + (i + 1) + "/2：" + title);
            bindExpAccount();
            try {
                JSONObject post = new JSONObject();
                post.put("postId", "");
                post.put("forumId", String.valueOf(forumId));
                post.put("gameId", String.valueOf(gid));
                post.put("subject", title);
                SpannableString text = new SpannableString(body);
                post.put("structuredContent", RichText.toDeltaArray(text));
                post.put("cover", "");
                post.put("topicIdList", new JSONArray());
                post.put("isOriginal", 0);
                post.put("isProfit", false);
                post.put("userAIContentChoice", "USER_AI_CONTENT_CHOICE_NOT_AI");
                post.put("content", RichText.toHtml(text));
                post.put("viewType", 1);
                Http.Resp r = Api.publish(post);
                if (r.code == 1034) {
                    append("  需要极验，正在打开验证窗口…");
                    Map<String, String> verify = BbsVerify.solveBlocking(this);
                    if (verify != null) {
                        append("  极验通过，重试发帖");
                        r = Api.publish(post, verify);
                    }
                }
                if (r.ok()) {
                    ok++;
                    String pid = r.data == null ? "" : r.data.optString("post_id", "");
                    if (!pid.isEmpty()) {
                        lastPostId = pid;
                        append("  成功 · " + pid);
                        sleep(3000);
                        Http.Resp del = Api.deletePost(pid);
                        if (del.ok()) {
                            lastPostId = "";
                            append("  已删除");
                        } else {
                            append("  删除失败：" + del.msg + "（" + del.code + "）");
                        }
                    } else {
                        append("  成功");
                    }
                } else {
                    append("  失败：" + r.msg + "（" + r.code + "）");
                    if (r.code == -100) break;
                }
            } catch (Exception e) {
                append("  异常：" + e.getMessage());
            } finally {
                Auth.unbind();
            }
            // 两篇连发会触发“操作频繁”；第一篇成功/删除后留足间隔再发第二篇。
            sleep(i == 0 ? 15000 : 1000);
        }
        setStatus(it, ok >= 2 ? "已完成" : (ok > 0 ? "部分 " + ok + "/2" : "失败"),
                ok >= 2 ? Ui.ACCENT : Ui.GOLD);
    }

    private void doComments(Item it) {
        if (!targeted(it)) return;
        int sent = partialDone(startStatus.get(it.id), 3);
        setStatus(it, "执行中", Ui.GOLD);
        bindExpAccount();
        String postId = pickPost();
        if (postId.isEmpty()) {
            Auth.unbind();
            setStatus(it, "无可用帖子", Ui.GOLD);
            append("发评论：没有找到可评论的帖子");
            return;
        }
        String[] texts = {
                "路过支持一下，写得不错～",
                community + "打卡，今天也来逛逛，留个脚印。",
                "顶一下，祝" + community + "越来越好，大家开心。"};
        int ok = sent;
        if (sent > 0) append("今天已发 " + sent + "/3 条评论，只补发剩余 " + (3 - sent) + " 条");
        for (int i = sent; i < 3; i++) {
            append("发评论 " + (i + 1) + "/3");
            boolean done = false;
            for (String target : pickTargets(postId)) {
                try {
                    String t = texts[i] + "\n" + ExpFooter.commentLine();
                    Http.Resp r = Api.reply(target, t, RichText.toDelta(new SpannableString(t)));
                    if (r.ok()) {
                        ok++;
                        done = true;
                        String rid = r.data == null ? "" : r.data.optString("reply_id", "");
                        append("  成功 · " + target);
                        if (!rid.isEmpty()) {
                            sleep(800);
                            Http.Resp del = Api.deleteReply(target, rid);
                            if (del.ok()) append("  已删除");
                            else append("  删除失败：" + del.msg + "（" + del.code + "）");
                        }
                        break;
                    }
                    append("  失败：" + r.msg + "（" + r.code + "）");
                    if (r.code == -100) break;
                    if (r.code != -10001 && r.code != 1034) break;
                } catch (Exception e) {
                    append("  异常：" + e.getMessage());
                }
            }
            if (!done) append("  本条未成功");
            sleep(2500);
        }
        Auth.unbind();
        setStatus(it, ok >= 3 ? "已完成" : (ok > 0 ? "部分 " + ok + "/3" : "失败"),
                ok >= 3 ? Ui.ACCENT : Ui.GOLD);
    }

    private void doLikes(Item it) {
        if (!targeted(it)) return;
        int ok = partialDone(startStatus.get(it.id), 10);
        setStatus(it, "执行中", Ui.GOLD);
        if (ok > 0) append("今天已赞 " + ok + "/10，只补剩余 " + (10 - ok) + " 个");
        bindExpAccount();
        try {
            Model.Page<Model.Post> page = Api.forumPosts(forumId, 0, "");
            int n = Math.min(page.list.size(), 20);
            for (int i = 0; i < n && ok < 10; i++) {
                Model.Post p = page.list.get(i);
                if (p.id.isEmpty()) continue;
                // 已经赞过的（含今天早些时候已赞的那部分）跳过，避免重复计数
                if (p.liked) continue;
                try {
                    Http.Resp r = Api.upvote(p.id, true);
                    if (r.ok()) {
                        ok++;
                        append("点赞 " + ok + "/10 · " + Ui.ellipsis(p.title, 18));
                    } else if (r.code != -100) {
                        append("  点赞失败：" + r.msg + "（" + r.code + "）");
                    } else {
                        break;
                    }
                } catch (Exception e) {
                    append("  点赞异常：" + e.getMessage());
                }
                sleep(1200);
            }
        } catch (Exception e) {
            append("点赞列表读取失败：" + e.getMessage());
        } finally {
            Auth.unbind();
        }
        setStatus(it, ok >= 10 ? "已完成" : (ok > 0 ? "部分 " + ok + "/10" : "失败"),
                ok >= 10 ? Ui.ACCENT : Ui.GOLD);
    }

    /** 社区经验写操作优先用主账号；主账号失效时回退签到工具账号。 */
    private void bindExpAccount() {
        if (expMode < 0) expMode = resolveExpAccount();
        Auth.bindVenus(expMode == 1);
    }

    /**
     * 用只读的社区任务状态接口探测登录态。仅判断 Cookie 非空不够：
     * 过期的主账号 Cookie 会让写操作直接返回 -100 / not login。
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

    private String pickPost() {
        List<String> ids = pickTargets("");
        return ids.isEmpty() ? "" : ids.get(0);
    }

    private List<String> pickTargets(String first) {
        List<String> ids = new ArrayList<>();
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

    private boolean isPlainPost(Model.Post p) {
        if (p.raw == null) return true;
        if (p.raw.optBoolean("is_top", false)) return false;
        JSONObject st = p.raw.optJSONObject("post_status");
        if (st != null) {
            if (st.optBoolean("is_top", false) || st.optBoolean("is_official", false)) return false;
            if (st.optInt("post_status", 0) != 0) return false;
        }
        return true;
    }

    private static int resultColor(String result) {
        if (VenusDaily.needsVerify(result)) return Ui.GOLD;
        if (result != null && result.startsWith("未配置")) return Ui.GOLD;
        if (VenusDaily.isBad(result)) return Ui.RED;
        return Ui.ACCENT;
    }

    /** 今天的最终结果才写盘；排队、执行中、等极验都是中间态。 */
    private static boolean isFinalStatus(String s) {
        if (s == null || s.isEmpty()) return false;
        if (s.equals("未选") || s.equals("待执行") || s.equals("排队中") || s.equals("执行中")) return false;
        return !s.contains("极验");
    }

    /** 重新勾选时回填今天已经跑出的结果，没记录就回到待执行。 */
    private String restoredStatus(Item it) {
        String saved = CheckInDayState.status(it.id);
        return isFinalStatus(saved) ? saved : "待执行";
    }

    private void setStatus(Item it, String text, int color) {
        it.status = text;
        // 每完成一项就落盘，退出重进还能看到今天的结果；跨天由 CheckInDayState 清空。
        if (it.selected && isFinalStatus(text)) CheckInDayState.put(it.id, text);
        Ui.ui(() -> {
            if (it.statusView != null) {
                it.statusView.setText(text);
                it.statusView.setTextColor(color);
            }
        });
    }

    private void append(String s) {
        Ui.ui(() -> {
            if (log == null) return;
            log.setText(log.getText() + "\n" + s);
        });
    }

    private void showGeetest(Runnable after) {
        if (geetestShowing) return;
        geetestShowing = true;
        append("正在获取极验参数…");
        Ui.bg(() -> {
            String gt = null, challenge = null, fail = null;
            boolean newCaptcha = true;
            try {
                Auth.bindVenus(true);
                Http.Resp r = Api.geetestChallenge();
                if (r.code != 0 || r.data == null) {
                    fail = "极验参数失败：" + shortMsg(r.msg);
                } else {
                    gt = r.data.optString("gt", "");
                    challenge = r.data.optString("challenge", "");
                    newCaptcha = r.data.optInt("new_captcha", 1) != 0;
                    if (gt.isEmpty() || challenge.isEmpty()) fail = "极验参数为空";
                }
            } catch (Exception e) {
                fail = "极验参数异常：" + shortMsg(e.getMessage());
            } finally {
                Auth.unbind();
            }
            final String fgt = gt, fch = challenge, ff = fail;
            final boolean fnew = newCaptcha;
            Ui.ui(() -> {
                if (ff != null) {
                    geetestShowing = false;
                    append(ff);
                    Ui.toast(this, ff);
                    return;
                }
                // 优先交给可选验证扩展包自动求解；未安装 / 未配置 / 求解失败再回退内置手动窗口。
                append("正在尝试验证扩展…");
                Ui.bg(() -> {
                    String solved = CaptchaExt.solveBlocking(this, fgt, fch, fnew);
                    if (solved != null) {
                        geetestShowing = false;
                        append("验证扩展已通过");
                        finishGeetest(fch, solved, after);
                        return;
                    }
                    Ui.ui(() -> {
                        if (isFinishing()) return;
                        geetestDialog = GeetestDialog.show(this, fgt, fch, fnew, validateJson -> {
                            geetestShowing = false;
                            geetestDialog = null;
                            if (validateJson == null) {
                                append("已取消极验验证");
                                return;
                            }
                            finishGeetest(fch, validateJson, after);
                        });
                        if (geetestDialog == null) {
                            geetestShowing = false;
                            Ui.toast(this, "无法打开验证窗口");
                        } else {
                            append("已打开极验窗口");
                        }
                    });
                });
            });
        });
    }

    private void finishGeetest(String api1Challenge, String validateJson, Runnable after) {
        Ui.bg(() -> {
            String validate, challenge = api1Challenge, fail = null;
            Map<String, String> headers = null;
            try {
                JSONObject v = new JSONObject(validateJson);
                validate = v.optString("geetest_validate", "");
                challenge = v.optString("geetest_challenge", api1Challenge);
                if (validate.isEmpty() || challenge.isEmpty()) fail = "验证结果不完整";
                if (fail == null) {
                    Auth.bindVenus(true);
                    Http.Resp r = Api.geetestVerify(challenge, validate);
                    String newChallenge = r.data == null ? "" : r.data.optString("challenge", "");
                    if (r.code != 0 || newChallenge.isEmpty()) fail = "极验校验失败：" + shortMsg(r.msg);
                    else {
                        headers = new HashMap<>();
                        headers.put("x-rpc-challenge", newChallenge);
                        headers.put("x-rpc-validate", validate);
                        headers.put("x-rpc-seccode", validate + "|jordan");
                    }
                }
            } catch (Exception e) {
                fail = "极验校验异常：" + shortMsg(e.getMessage());
            } finally {
                Auth.unbind();
            }
            final String ff = fail;
            final Map<String, String> fh = headers;
            Ui.ui(() -> {
                if (ff != null) {
                    append(ff);
                    Ui.toast(this, ff);
                    return;
                }
                geetestHeaders = fh;
                append("极验通过");
                after.run();
            });
        });
    }

    @Override
    protected void onDestroy() {
        if (geetestDialog != null) {
            try { geetestDialog.dismiss(); } catch (Exception ignored) {}
            geetestDialog = null;
        }
        super.onDestroy();
    }

    private static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException ignored) {}
    }

    private static String shortMsg(String s) {
        if (s == null || s.isEmpty()) return "接口错误";
        return s.length() > 32 ? s.substring(0, 32) : s;
    }
}
