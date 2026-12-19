package com.miyoushe.watch;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 与某人的私信记录（只读，接口 /chat/api/getMessageList）。 */
public class ChatActivity extends Activity {
    private static final int PAGE = 50;

    private String chatId;
    private String name;
    private LinearLayout content;
    private ScrollView scroll;
    private boolean loading;
    private final List<JSONObject> messages = new ArrayList<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        chatId = getIntent().getStringExtra("chat_id");
        name = getIntent().getStringExtra("name");

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, name == null || name.isEmpty() ? "私信" : name, "返回", v -> finish()));
        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 16));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
        content.addView(Widgets.loading(this, "读取聊天记录…"));
        load(true);
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    private void load(boolean reset) {
        if (loading || chatId == null || chatId.isEmpty()) return;
        loading = true;
        Ui.bg(() -> {
            List<JSONObject> page = new ArrayList<>();
            String err = null;
            try {
                JSONObject o = Api.chatMessages(chatId, 2, PAGE);
                JSONObject data = o.optJSONObject("data");
                JSONArray arr = data == null ? null : data.optJSONArray("list");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        JSONObject m = arr.optJSONObject(i);
                        if (m != null) page.add(m);
                    }
                }
                if (o.optInt("retcode", -1) != 0) err = o.optString("message", "读取失败");
            } catch (Exception e) {
                err = e.getMessage();
            }
            final String error = err;
            final List<JSONObject> got = page;
            Ui.ui(() -> {
                loading = false;
                if (reset) content.removeAllViews();
                if (error != null) {
                    content.addView(Widgets.hint(this, "读取失败：" + error, "重试", v -> load(true)));
                    return;
                }
                messages.clear();
                for (JSONObject m : got) {
                    String id = m.optString("message_id", "");
                    if (!id.isEmpty() && !containsId(id)) messages.add(m);
                }
                render();
            });
        });
    }

    private boolean containsId(String id) {
        for (JSONObject m : messages) if (id.equals(m.optString("message_id", ""))) return true;
        return false;
    }

    private void render() {
        content.removeAllViews();
        if (messages.isEmpty()) {
            content.addView(Widgets.hint(this, "还没有聊天记录", null, null));
            return;
        }
        List<JSONObject> sorted = new ArrayList<>(messages);
        Collections.sort(sorted, new Comparator<JSONObject>() {
            @Override
            public int compare(JSONObject a, JSONObject b) {
                return Long.compare(a.optLong("send_time", 0), b.optLong("send_time", 0));
            }
        });
        String me = Auth.uid();
        String day = "";
        for (JSONObject m : sorted) {
            String d = dayOf(m.optLong("send_time", 0));
            if (!d.equals(day)) {
                day = d;
                TextView t = Ui.text(this, d, 8, Ui.SUB);
                t.setGravity(Gravity.CENTER);
                t.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 4));
                content.addView(t);
            }
            content.addView(bubble(m, me));
        }
        content.addView(Ui.text(this, "共 " + messages.size() + " 条 · 手表端暂不支持发送", 8, Ui.SUB));
    }

    private View bubble(JSONObject m, String me) {
        boolean mine = me != null && !me.isEmpty() && me.equals(m.optString("sender_id", ""));
        String body = ChatListActivity.text(m.optString("message_content", ""));
        if (body.isEmpty()) body = m.optInt("message_type", 0) == 9 ? "[非文字消息]" : "[消息] " + m.optInt("message_type", 0);

        LinearLayout wrap = Ui.row(this);
        wrap.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
        wrap.setGravity(mine ? Gravity.RIGHT : Gravity.LEFT);
        TextView t = Ui.text(this, body, 10, mine ? Ui.ACCENT : Ui.TEXT);
        t.setBackground(Ui.round(mine ? Ui.CARD2 : Ui.CARD, 9, this));
        t.setPadding(Ui.dp(this, 7), Ui.dp(this, 5), Ui.dp(this, 7), Ui.dp(this, 5));
        t.setMaxWidth(Ui.dp(this, 190));
        CopyText.attach(t);
        wrap.addView(t);
        return wrap;
    }

    private String dayOf(long sec) {
        if (sec <= 0) return "";
        return new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(sec * 1000L));
    }

    @Override
    public void onBackPressed() {
        finish();
    }
}
