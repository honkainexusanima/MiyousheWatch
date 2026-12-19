package com.miyoushe.watch;

import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.List;

/** 发现：搜索入口、社区工具、推荐话题。 */
public class DiscoverTab extends BaseTab {
    private LinearLayout topicBox;
    private boolean loading;
    private boolean loaded;

    public DiscoverTab(MainActivity a) {
        super(a);
    }

    @Override
    protected void onCreate() {
        ScrollView scroll = new ScrollView(act);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.col(act);
        content.setPadding(Ui.dp(act, 10), 0, Ui.dp(act, 10), Ui.dp(act, 16));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        content.addView(venusEntry());
        content.addView(gameCenterEntry());
        content.addView(Widgets.section(act, "社区工具", null, null));
        LinearLayout grid = Ui.col(act);
        grid.addView(toolRow(
                tool("我的角色", "详情 / 活动 / 战绩 / 成就", v -> {
                    if (Prefs.loggedIn()) act.openRoles(); else act.openLogin();
                }),
                tool("我的收藏", "收藏的帖子", v -> openSelf(5))));
        grid.addView(toolRow(
                tool("我的合集", "我创建的合集", v -> openSelf(2)),
                tool("官方社区", "网页版全部功能", v -> act.openWeb(Http.web() + "/ys/", Community.label() + " 网页版"))));
        grid.addView(toolRow(
                tool("观测枢", "官方攻略百科", v -> act.openWeb("https://baike.mihoyo.com/ys/strategy/", "观测枢")),
                tool("米游铺", "官方周边商城", v -> act.openWeb("https://www.mihoyogift.com/ys", "米游铺"))));
        content.addView(grid);

        content.addView(Widgets.section(act, "推荐话题", "搜索话题", v -> act.openSearch("topic")));
        topicBox = Ui.col(act);
        content.addView(topicBox);
        topicBox.addView(Widgets.loading(act, "读取推荐话题…"));
        loadTopics();
    }

    /** 工具入口的小图标：沿用 34dp 描边底，只把字母换成矢量图标。 */
    private ImageView toolIcon(int resId) {
        ImageView icon = new ImageView(act);
        icon.setImageResource(resId);
        icon.setColorFilter(Ui.ACCENT);
        icon.setScaleType(ImageView.ScaleType.CENTER);
        int p = Ui.dp(act, 7);
        icon.setPadding(p, p, p, p);
        icon.setBackground(Ui.stroke(Ui.CARD2, Ui.ACCENT, 9, act));
        return icon;
    }

    private View gameCenterEntry() {
        LinearLayout card = Ui.row(act);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(Ui.round(Ui.CARD, 13, act));
        card.setPadding(Ui.dp(act, 10), Ui.dp(act, 8), Ui.dp(act, 10), Ui.dp(act, 8));
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(act, 56));
        lp.bottomMargin = Ui.dp(act, 2);
        card.setLayoutParams(lp);
        card.addView(toolIcon(R.drawable.ic_gamepad), Ui.lp(Ui.dp(act, 34), Ui.dp(act, 34)));
        LinearLayout text = Ui.col(act);
        LinearLayout.LayoutParams tlp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        tlp.leftMargin = Ui.dp(act, 8);
        text.addView(Ui.bold(act, "游戏中心", 13, Ui.TEXT));
        TextView sub = Ui.text(act, "一键预约 · 下载 · 复制 · 二维码", 9, Ui.SUB);
        sub.setPadding(0, Ui.dp(act, 2), 0, 0);
        text.addView(sub);
        card.addView(text, tlp);
        card.addView(Ui.text(act, "›", 15, Ui.SUB));
        card.setOnClickListener(v -> act.startActivity(
                new android.content.Intent(act, GameCenterActivity.class)));
        return card;
    }

    private View venusEntry() {
        LinearLayout card = Ui.row(act);
        card.setGravity(Gravity.CENTER_VERTICAL);
        card.setBackground(Ui.round(Ui.CARD, 13, act));
        card.setPadding(Ui.dp(act, 10), Ui.dp(act, 8), Ui.dp(act, 10), Ui.dp(act, 8));
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(act, 56));
        lp.topMargin = Ui.dp(act, 8);
        lp.bottomMargin = Ui.dp(act, 2);
        card.setLayoutParams(lp);
        card.addView(toolIcon(R.drawable.ic_checkin), Ui.lp(Ui.dp(act, 34), Ui.dp(act, 34)));
        LinearLayout text = Ui.col(act);
        LinearLayout.LayoutParams tlp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        tlp.leftMargin = Ui.dp(act, 8);
        text.addView(Ui.bold(act, "签到工具", 13, Ui.TEXT));
        TextView sub = Ui.text(act, "签到 · 抽卡链接 · 云游戏", 9, Ui.SUB);
        sub.setPadding(0, Ui.dp(act, 2), 0, 0);
        text.addView(sub);
        card.addView(text, tlp);
        card.addView(Ui.text(act, "›", 15, Ui.SUB));
        card.setOnClickListener(v -> act.openVenus());
        return card;
    }

    private void openSelf(int tab) {
        if (!Prefs.loggedIn()) {
            Ui.toast(act, "登录后查看");
            act.openLogin();
            return;
        }
        act.openUserTab(Prefs.get("uid", ""), Prefs.get("nickname", "我"), tab);
    }

    private View tool(String title, String sub, View.OnClickListener l) {
        LinearLayout box = Ui.col(act);
        box.setBackground(Ui.round(Ui.CARD, 12, act));
        box.setPadding(Ui.dp(act, 9), Ui.dp(act, 7), Ui.dp(act, 9), Ui.dp(act, 7));
        TextView t = Ui.bold(act, title, 12, Ui.TEXT);
        t.setMaxLines(1);
        box.addView(t);
        TextView s = Ui.text(act, sub, 9, Ui.SUB);
        s.setMaxLines(2);
        s.setPadding(0, Ui.dp(act, 3), 0, 0);
        box.addView(s);
        box.setOnClickListener(l);
        return box;
    }

    private View toolRow(View left, View right) {
        LinearLayout row = Ui.row(act);
        LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(act, 52), 1);
        lp.bottomMargin = Ui.dp(act, 7);
        row.addView(left, lp);
        LinearLayout.LayoutParams rlp = Ui.lp(0, Ui.dp(act, 52), 1);
        rlp.leftMargin = Ui.dp(act, 7);
        rlp.bottomMargin = Ui.dp(act, 7);
        row.addView(right, rlp);
        return row;
    }

    private void loadTopics() {
        if (loading) return;
        loading = true;
        Ui.bg(() -> {
            try {
                List<Model.Topic> topics = Api.recommendedTopics(2);
                Ui.ui(() -> {
                    loading = false;
                    loaded = true;
                    topicBox.removeAllViews();
                    if (topics.isEmpty()) {
                        topicBox.addView(Widgets.hint(act, "暂无推荐话题", "刷新", v -> loadTopics()));
                        return;
                    }
                    int n = Math.min(6, topics.size());
                    for (int i = 0; i < n; i++) {
                        Model.Topic t = topics.get(i);
                        topicBox.addView(Widgets.topicCard(act, t, v -> act.openTopic(t.id, t.name)));
                    }
                    TextView all = Ui.text(act, "查看更多话题 ›", 11, Ui.ACCENT);
                    all.setGravity(Gravity.CENTER);
                    all.setPadding(0, Ui.dp(act, 6), 0, Ui.dp(act, 8));
                    all.setOnClickListener(v -> act.openSearch("topic"));
                    topicBox.addView(all);
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    loading = false;
                    topicBox.removeAllViews();
                    topicBox.addView(Widgets.hint(act, "话题读取失败：" + e.getMessage(), "重试", v -> loadTopics()));
                });
            }
        });
    }

    @Override
    public void onShow() {
        if (!loaded && !loading) loadTopics();
    }
}
