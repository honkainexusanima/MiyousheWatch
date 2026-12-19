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

/** 最近浏览的帖子，本地记录，点击可直接重新打开。 */
public class HistoryActivity extends Activity {
    private LinearLayout listBox;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "浏览历史", "清空", v -> confirmClear()));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 14));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        TextView tip = Ui.text(this, "最近看过的帖子，最多 40 条；只记录标题、作者和封面，不保存正文。", 9, Ui.SUB);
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
        List<PostHistory.Entry> items = PostHistory.list();
        if (items.isEmpty()) {
            listBox.addView(Widgets.hint(this, "还没有浏览记录。", "去首页看看",
                    v -> startActivity(new Intent(this, MainActivity.class))));
            return;
        }
        for (PostHistory.Entry e : items) {
            LinearLayout card = Ui.row(this);
            card.setBackground(Ui.round(Ui.CARD, 11, this));
            card.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
            card.setGravity(Gravity.CENTER_VERTICAL);
            LinearLayout.LayoutParams clp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.topMargin = Ui.dp(this, 7);
            listBox.addView(card, clp);

            ImageView cover = new ImageView(this);
            cover.setScaleType(ImageView.ScaleType.CENTER_CROP);
            cover.setBackground(Ui.round(Ui.CARD2, 8, this));
            card.addView(cover, Ui.lp(Ui.dp(this, 52), Ui.dp(this, 52)));
            ImageLoader.load(e.cover, cover, Ui.dp(this, 52));

            LinearLayout info = Ui.col(this);
            LinearLayout.LayoutParams ilp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            ilp.leftMargin = Ui.dp(this, 8);
            TextView title = Ui.bold(this, e.title.isEmpty() ? "无标题帖子" : e.title, 11, Ui.TEXT);
            title.setMaxLines(2);
            info.addView(title);
            TextView sub = Ui.text(this, (e.author.isEmpty() ? "米游社用户" : e.author)
                    + (e.time.isEmpty() ? "" : " · " + e.time), 9, Ui.SUB);
            sub.setPadding(0, Ui.dp(this, 2), 0, 0);
            info.addView(sub);
            card.addView(info, ilp);

            card.setOnClickListener(v -> {
                Intent i = new Intent(this, PostDetailActivity.class);
                i.putExtra("post_id", e.id);
                startActivity(i);
            });
        }
    }

    private void confirmClear() {
        Lang.builder(this)
                .setTitle("清空浏览历史")
                .setMessage("只删除本机记录，不影响账号帖子。")
                .setPositiveButton("清空", (d, w) -> {
                    PostHistory.clear();
                    render();
                    Ui.toast(this, "已清空浏览历史");
                })
                .setNegativeButton("取消", null)
                .show();
    }
}
