package com.miyoushe.watch;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 文字选择页：长按文字后选「选择文字」进入这里再精确选择 / 复制。
 *
 * 单独一页做选择，列表页的文字就能保持不可选择，滑动和长按手势互不影响。
 */
public class TextSelectActivity extends Activity {

    private static final String EXTRA_TEXT = "text";

    public static void open(Context ctx, String text) {
        if (text == null || text.trim().isEmpty()) return;
        if (text.length() > 200000) text = text.substring(0, 200000);
        Intent i = new Intent(ctx, TextSelectActivity.class);
        i.putExtra(EXTRA_TEXT, text);
        if (!(ctx instanceof Activity)) i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        ctx.startActivity(i);
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        String raw = getIntent() == null ? "" : getIntent().getStringExtra(EXTRA_TEXT);
        final String text = raw == null ? "" : raw;

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "选择文字", "复制", v -> {
            CopyText.copy(this, text);
            finish();
        }));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        TextView tv = Ui.text(this, text, 12, Ui.TEXT);
        tv.setTextIsSelectable(true);
        tv.setLineSpacing(Ui.dp(this, 3), 1.3f);
        tv.setPadding(Ui.dp(this, 12), Ui.dp(this, 10), Ui.dp(this, 12), Ui.dp(this, 24));
        scroll.addView(tv);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        if (android.os.Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }
}
