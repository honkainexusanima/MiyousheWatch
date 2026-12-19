package com.miyoushe.watch;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 话题详情：简介、数据与话题下帖子。 */
public class TopicActivity extends Activity {
    private String topicId;
    private String topicName;
    private LinearLayout content;
    private LinearLayout listBox;
    private Model.Topic topic;
    private String lastId = "";
    private boolean last = true;
    private boolean loading;
    private TextView more;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        topicId = getIntent().getStringExtra("topic_id");
        topicName = getIntent().getStringExtra("name");

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, topicName == null ? "话题" : "#" + topicName, "返回", v -> finish()));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 16));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
        content.addView(Widgets.loading(this, "读取话题…"));
        load();
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    private void load() {
        if (loading) return;
        loading = true;
        String id = topicId;
        Ui.bg(() -> {
            try {
                Model.Topic t = Api.topicInfo(id);
                Ui.ui(() -> {
                    loading = false;
                    topic = t;
                    renderHeader();
                    loadPosts(true);
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    loading = false;
                    content.removeAllViews();
                    content.addView(Widgets.hint(this, "话题读取失败：" + e.getMessage(), "重试", v -> load()));
                });
            }
        });
    }

    private void renderHeader() {
        content.removeAllViews();
        if (!topic.cover.isEmpty()) {
            ImageView cover = new ImageView(this);
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cover.setBackgroundColor(Ui.CARD2);
            int w = Ui.screenWidth(this) - Ui.dp(this, 20);
            int h = Math.max(Ui.dp(this, 90), (int) (w * 9f / 16f));
            content.addView(cover, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, h));
            ImageLoader.load(topic.cover, cover, w);
        }
        TextView name = Ui.bold(this, "#" + topic.name, 18, Ui.TEXT);
        name.setPadding(0, Ui.dp(this, 8), 0, 0);
        content.addView(name);
        if (!topic.desc.isEmpty()) {
            TextView desc = Ui.text(this, topic.desc, 11, Ui.SUB);
            desc.setPadding(0, Ui.dp(this, 5), 0, 0);
            content.addView(desc);
        }
        content.addView(Ui.text(this, "浏览 " + topic.viewNum + "   ·   讨论 " + topic.discussNum
                + (topic.postNum > 0 ? "   ·   帖子 " + topic.postNum : ""), 9, Ui.ACCENT));
        content.addView(Widgets.section(this, "话题帖子", null, null));
        listBox = Ui.col(this);
        content.addView(listBox);
        listBox.addView(Widgets.loading(this, "读取帖子…"));
    }

    private void loadPosts(boolean reset) {
        if (loading) return;
        loading = true;
        if (reset) {
            lastId = "";
            last = true;
        }
        final String after = lastId;
        String id = topicId;
        Ui.bg(() -> {
            try {
                Model.Page<Model.Post> page = Api.topicPosts(id, after);
                Ui.ui(() -> {
                    loading = false;
                    if (reset || listBox.getChildCount() == 0) listBox.removeAllViews();
                    if (more != null && more.getParent() == listBox) listBox.removeView(more);
                    lastId = page.lastId;
                    last = page.last || page.lastId.isEmpty();
                    if (reset && page.list.isEmpty()) {
                        listBox.addView(Widgets.hint(this, "这个话题还没有帖子", "去发帖", v -> {
                            Intent i = new Intent(this, WebActivity.class);
                            i.putExtra("url", Http.web() + "/ys/topicDetail/" + topicId);
                            i.putExtra("title", "参与话题");
                            startActivity(i);
                        }));
                        return;
                    }
                    for (Model.Post p : page.list) {
                        listBox.addView(Widgets.postCard(this, p, v -> openPost(p.id)));
                    }
                    if (!last) {
                        more = Ui.text(this, "加载更多帖子", 11, Ui.ACCENT);
                        more.setGravity(android.view.Gravity.CENTER);
                        more.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
                        more.setOnClickListener(v -> loadPosts(false));
                        listBox.addView(more);
                    }
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    loading = false;
                    if (reset) {
                        listBox.removeAllViews();
                        listBox.addView(Widgets.hint(this, "帖子读取失败：" + e.getMessage(), "重试", v -> loadPosts(true)));
                    }
                });
            }
        });
    }

    private void openPost(String id) {
        Intent i = new Intent(this, PostDetailActivity.class);
        i.putExtra("post_id", id);
        startActivity(i);
    }
}
