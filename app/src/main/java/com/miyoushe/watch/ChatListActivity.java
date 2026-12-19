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

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 私信会话列表（只读，接口 /chat/api/getChatList）。 */
public class ChatListActivity extends Activity {
    private LinearLayout content;
    private boolean loaded;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "私信", "返回", v -> finish()));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 16));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
        content.addView(Widgets.loading(this, "读取私信…"));
        load();
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    private void load() {
        if (loaded) return;
        if (!Prefs.loggedIn()) {
            content.removeAllViews();
            content.addView(Widgets.hint(this, "登录后才能查看私信", "去登录", v -> {
                startActivity(new Intent(this, LoginActivity.class));
                finish();
            }));
            return;
        }
        Ui.bg(() -> {
            List<JSONObject> chats = new ArrayList<>();
            String err = null;
            try {
                JSONObject o = Api.chatList(30);
                JSONObject data = o.optJSONObject("data");
                JSONArray arr = data == null ? null : data.optJSONArray("list");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject c = arr.optJSONObject(i);
                        if (c != null) chats.add(c);
                    }
                }
                if (o.optInt("retcode", -1) != 0) err = o.optString("message", "读取私信失败");
            } catch (Exception e) {
                err = e.getMessage();
            }
            final String error = err;
            final List<JSONObject> list = chats;
            Ui.ui(() -> {
                content.removeAllViews();
                if (error != null) {
                    content.addView(Widgets.hint(this, "读取失败：" + error, "重试", v -> {
                        loaded = false;
                        content.removeAllViews();
                        content.addView(Widgets.loading(this, "读取私信…"));
                        load();
                    }));
                    return;
                }
                if (list.isEmpty()) {
                    content.addView(Widgets.hint(this, "还没有私信", null, null));
                    return;
                }
                loaded = true;
                for (JSONObject c : list) content.addView(card(c));
            });
        });
    }

    private View card(JSONObject c) {
        final String chatId = c.optString("chat_id", "");
        JSONObject target = c.optJSONObject("target");
        String name = target == null ? "" : target.optString("nickname", "");
        String avatar = target == null ? "" : target.optString("avatar_url", "");
        JSONObject latest = c.optJSONObject("latest_message");
        String preview = latest == null ? "" : text(latest.optString("message_content", ""));

        LinearLayout row = Ui.row(this);
        row.setBackground(Ui.round(Ui.CARD, 10, this));
        row.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, 6);
        row.setLayoutParams(lp);

        ImageView av = Widgets.avatar(this, avatar, 24);
        row.addView(av, Ui.lp(Ui.dp(this, 24), Ui.dp(this, 24)));

        LinearLayout box = Ui.col(this);
        LinearLayout.LayoutParams boxLp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        boxLp.leftMargin = Ui.dp(this, 7);
        row.addView(box, boxLp);
        box.addView(Ui.bold(this, name.isEmpty() ? "旅行者" : name, 11, Ui.TEXT));
        TextView sub = Ui.text(this, preview.isEmpty() ? "（暂无消息）" : preview, 9, Ui.SUB);
        sub.setMaxLines(1);
        box.addView(sub);

        row.setOnClickListener(v -> {
            if (chatId.isEmpty()) return;
            Intent i = new Intent(this, ChatActivity.class);
            i.putExtra("chat_id", chatId);
            i.putExtra("name", name);
            startActivity(i);
        });
        return row;
    }

    /** 取出消息 JSON 里的纯文本。 */
    static String text(String raw) {
        if (raw == null || raw.isEmpty()) return "";
        try {
            return new JSONObject(raw).optString("text", "");
        } catch (Exception e) {
            return raw;
        }
    }
}
