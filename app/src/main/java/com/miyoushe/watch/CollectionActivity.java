package com.miyoushe.watch;

import android.app.Activity;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 合集详情：封面、简介与合集内帖子。 */
public class CollectionActivity extends Activity {
    private String collectionId;
    private String collectionName;
    private LinearLayout content;
    private LinearLayout listBox;
    private Model.Collection collection;
    private String lastId = "";
    private boolean last = true;
    private boolean loading;
    private TextView more;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        collectionId = getIntent().getStringExtra("collection_id");
        collectionName = getIntent().getStringExtra("name");

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, collectionName == null ? "合集" : collectionName, "返回", v -> finish()));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 16));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
        content.addView(Widgets.loading(this, "读取合集…"));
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
        String id = collectionId;
        Ui.bg(() -> {
            Model.Collection c = null;
            String err = null;
            try {
                c = Api.collectionInfo(id);
            } catch (Exception e) {
                err = e.getMessage();
            }
            final Model.Collection found = c;
            final String error = err;
            Ui.ui(() -> {
                loading = false;
                collection = found;
                content.removeAllViews();
                renderHeader(error);
                loadPosts(true);
            });
        });
    }

    private void renderHeader(String err) {
        if (collection != null && !collection.cover.isEmpty()) {
            ImageView cover = new ImageView(this);
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cover.setBackgroundColor(Ui.CARD2);
            int w = Ui.screenWidth(this) - Ui.dp(this, 20);
            int h = Math.max(Ui.dp(this, 80), (int) (w * 9f / 16f));
            content.addView(cover, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, h));
            ImageLoader.load(collection.cover, cover, w);
        }
        TextView name = Ui.bold(this, collection == null
                ? (collectionName == null ? "合集" : collectionName)
                : (collection.name.isEmpty() ? "合集" : collection.name), 17, Ui.TEXT);
        name.setPadding(0, Ui.dp(this, 8), 0, 0);
        content.addView(name);
        if (collection != null && !collection.desc.isEmpty()) {
            TextView desc = Ui.text(this, collection.desc, 11, Ui.SUB);
            desc.setPadding(0, Ui.dp(this, 5), 0, 0);
            content.addView(desc);
        }
        if (collection != null) {
            content.addView(Ui.text(this, "帖子 " + collection.postNum + "   ·   浏览 " + collection.viewNum, 9, Ui.ACCENT));
        } else if (err != null) {
            content.addView(Ui.text(this, "合集资料读取失败：" + err, 9, Ui.SUB));
            content.addView(Widgets.hint(this, "合集接口对游客有限制，可在网页中查看完整内容", "网页打开", v -> {
                Intent i = new Intent(this, WebActivity.class);
                i.putExtra("url", Http.web() + Community.collectionPath() + collectionId);
                i.putExtra("title", "合集");
                startActivity(i);
            }));
        }
        content.addView(Widgets.section(this, "合集帖子", null, null));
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
        String id = collectionId;
        Ui.bg(() -> {
            try {
                Model.Page<Model.Post> page = Api.collectionPosts(id, after);
                Ui.ui(() -> {
                    loading = false;
                    if (reset) listBox.removeAllViews();
                    if (more != null && more.getParent() == listBox) listBox.removeView(more);
                    lastId = page.lastId;
                    last = page.last || page.lastId.isEmpty();
                    if (reset && page.list.isEmpty()) {
                        listBox.addView(Widgets.hint(this, "这个合集还没有帖子", null, null));
                        return;
                    }
                    for (Model.Post p : page.list) {
                        listBox.addView(Widgets.postCard(this, p, v -> {
                            Intent i = new Intent(this, PostDetailActivity.class);
                            i.putExtra("post_id", p.id);
                            startActivity(i);
                        }));
                    }
                    if (!last) {
                        more = Ui.text(this, "加载更多帖子", 11, Ui.ACCENT);
                        more.setGravity(Gravity.CENTER);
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
}
