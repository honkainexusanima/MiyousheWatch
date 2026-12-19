package com.miyoushe.watch;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 语言：简体中文内置，其他语言包在线下载并立即切换。 */
public class LanguageActivity extends Activity {

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        Auth.setVenus(false);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "语言", "←", v -> finish()));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 18));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        content.addView(Ui.bold(this, "界面语言", 15, Ui.TEXT));
        TextView desc = Ui.text(this, "语言包不预置在安装包中，按需下载；切换后立即应用到全部界面。", 9, Ui.SUB);
        desc.setLineSpacing(0, 1.18f);
        desc.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 7));
        content.addView(desc);
        content.addView(Ui.text(this, "当前语言：" + Lang.name(), 11, Ui.ACCENT));

        content.addView(builtInCard());

        TextView online = action("在线语言包 · " + LanguageCatalog.ITEMS.length + " 种", Ui.ACCENT);
        online.setOnClickListener(v -> startActivity(
                new android.content.Intent(this, LanguageDownloadActivity.class)));
        LinearLayout.LayoutParams olp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38));
        olp.topMargin = Ui.dp(this, 8);
        content.addView(online, olp);

        TextView tip = Ui.text(this, "语言包与字体采用相同的下载策略：不预置、按需下载，豆包源与 GitHub 源内容相同，"
                + "下载会校验文件大小和 SHA-256，失败不会切换当前语言。", 9, Ui.SUB);
        tip.setPadding(0, Ui.dp(this, 10), 0, 0);
        content.addView(tip);

        setContentView(root);
    }

    private View builtInCard() {
        LinearLayout card = Ui.row(this);
        card.setPadding(Ui.dp(this, 10), Ui.dp(this, 8), Ui.dp(this, 10), Ui.dp(this, 8));
        card.setBackground(Ui.round(Ui.CARD, 11, this));
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 50));
        lp.topMargin = Ui.dp(this, 7);
        card.setLayoutParams(lp);

        LinearLayout text = Ui.col(this);
        text.addView(Ui.bold(this, "简体中文", 13, Ui.TEXT));
        TextView sub = Ui.text(this, "内置 · 无需下载 · 跟随安装包更新", 9, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 2), 0, 0);
        text.addView(sub);
        card.addView(text, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        boolean current = "zh".equals(Lang.code());
        TextView action = action(current ? "使用中" : "应用", current ? Ui.SUB : Ui.ACCENT);
        action.setGravity(Gravity.CENTER);
        card.addView(action, Ui.lp(Ui.dp(this, 56), Ui.dp(this, 32)));
        if (!current) {
            card.setOnClickListener(v -> {
                Lang.use(this, "zh", "简体中文");
                Lang.restartApp(this);
            });
            action.setOnClickListener(v -> {
                Lang.use(this, "zh", "简体中文");
                Lang.restartApp(this);
            });
        }
        return card;
    }

    private TextView action(String label, int color) {
        TextView t = Ui.text(this, label, 10, color);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        t.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 9, this));
        return t;
    }
}
