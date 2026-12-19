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

import java.util.List;

/** 稍后读清单：本地保存帖子摘要，点开重新加载。 */
public class ReadLaterActivity extends Activity {
    private LinearLayout listBox;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "稍后读", "清空", v -> confirmClear()));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 14));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        TextView tip = Ui.text(this, "最多 60 条，只记录标题、作者和封面；点卡片打开，点右侧「移除」删除。", 9, Ui.SUB);
        tip.setPadding(0, 0, 0, Ui.dp(this, 6));
        content.addView(tip);

        listBox = Ui.col(this);
        content.addView(listBox);
        render();
        setContentView(root);
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    private void render() {
        listBox.removeAllViews();
        List<ReadLater.Entry> items = ReadLater.list();
        if (items.isEmpty()) {
            listBox.addView(Widgets.hint(this, "还没有稍后读。在帖子「更多操作」里添加。", "去首页",
                    v -> startActivity(new Intent(this, MainActivity.class))));
            return;
        }
        for (ReadLater.Entry e : items) {
            LinearLayout card = Ui.row(this);
            card.setBackground(Ui.round(Ui.CARD, 11, this));
            card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 6), Ui.dp(this, 7));
            card.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams clp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.topMargin = Ui.dp(this, 7);
            listBox.addView(card, clp);

            ImageView cover = new ImageView(this);
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cover.setBackground(Ui.round(Ui.CARD2, 8, this));
            card.addView(cover, Ui.lp(Ui.dp(this, 48), Ui.dp(this, 48)));
            ImageLoader.load(e.cover, cover, Ui.dp(this, 48));

            LinearLayout info = Ui.col(this);
            LinearLayout.LayoutParams ilp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            ilp.leftMargin = Ui.dp(this, 7);
            TextView title = Ui.bold(this, e.title.isEmpty() ? "无标题帖子" : e.title, 10, Ui.TEXT);
            title.setMaxLines(2);
            info.addView(title);
            TextView sub = Ui.text(this, (e.author.isEmpty() ? "米游社用户" : e.author)
                    + (e.time.isEmpty() ? "" : " · " + e.time), 8, Ui.SUB);
            sub.setPadding(0, Ui.dp(this, 2), 0, 0);
            info.addView(sub);
            card.addView(info, ilp);

            TextView remove = Ui.text(this, "移除", 9, Ui.RED);
            remove.setGravity(Gravity.CENTER);
            remove.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
            remove.setOnClickListener(v -> {
                ReadLater.remove(e.id);
                render();
                Ui.toast(this, "已移除");
            });
            card.addView(remove);

            card.setOnClickListener(v -> {
                Intent i = new Intent(this, PostDetailActivity.class);
                i.putExtra("post_id", e.id);
                startActivity(i);
            });
        }
    }

    private void confirmClear() {
        Lang.builder(this).setTitle("清空稍后读")
                .setMessage("只删除本机清单，不影响帖子。")
                .setPositiveButton("清空", (d, w) -> {
                    ReadLater.clear();
                    render();
                    Ui.toast(this, "已清空稍后读");
                })
                .setNegativeButton("取消", null).show();
    }
}
