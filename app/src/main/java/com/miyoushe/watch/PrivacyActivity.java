package com.miyoushe.watch;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 展示信息设置：对应米游社「设置 → 隐私设置 → 社交主页设置」。
 * 只控制他人访问你的主页时可见的内容，不会隐藏你自己的浏览入口。
 */
public class PrivacyActivity extends Activity {
    private boolean profilePublic = true;
    private boolean showPosts = true;
    private boolean showComments = true;
    private boolean showFavourites = true;
    private boolean watermarkVisible = true; // privacyInvisibleWatermark
    private boolean historyView = true;       // privacyEnableHistoryView
    private boolean protectedMode;     // isProtectedModeOn

    private TextView profileSwitch, postsSwitch, commentsSwitch, favSwitch;
    private TextView status;
    private boolean loading;
    private boolean loadedRemote;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        setContentView(build());
        loadLocal();
        render();
        loadRemote();
    }

    private View build() {
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "展示信息", "保存", v -> save()));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 14));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        TextView intro = Ui.text(this, "控制他人访问你的主页时能看到什么；保存后同步米游社社交主页设置。", 9, Ui.SUB);
        intro.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 8));
        content.addView(intro);

        content.addView(Widgets.section(this, "主页可见范围", null, null));
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.round(Ui.CARD, 12, this));
        profileSwitch = toggleRow(card, "个人主页访问权限",
                "关闭后，他人无法查看你的个人主页", () -> {
                    profilePublic = !profilePublic;
                    render();
                });
        content.addView(card);

        content.addView(Widgets.section(this, "在个人中心展示", null, null));
        LinearLayout card2 = Ui.col(this);
        card2.setBackground(Ui.round(Ui.CARD, 12, this));
        postsSwitch = toggleRow(card2, "我发布的帖子、动态",
                "关闭后，他人主页不展示你的帖子", () -> {
                    showPosts = !showPosts;
                    render();
                });
        commentsSwitch = toggleRow(card2, "我的评论",
                "关闭后，他人主页不展示你的评论", () -> {
                    showComments = !showComments;
                    render();
                });
        favSwitch = toggleRow(card2, "我的收藏",
                "关闭后，他人主页不展示你的收藏", () -> {
                    showFavourites = !showFavourites;
                    render();
                });
        content.addView(card2);

        TextView note = Ui.text(this, "说明：合集与关注/粉丝列表由米游社单独控制；本页只同步上述四项官方开关。", 9, Ui.SUB);
        note.setPadding(Ui.dp(this, 2), Ui.dp(this, 8), Ui.dp(this, 2), 0);
        content.addView(note);

        status = Ui.text(this, "", 9, Ui.SUB);
        status.setPadding(Ui.dp(this, 2), Ui.dp(this, 8), Ui.dp(this, 2), Ui.dp(this, 6));
        content.addView(status);

        TextView save = Ui.button(this, "同步到米游社");
        save.setAllCaps(false);
        save.setOnClickListener(v -> save());
        content.addView(save, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38)));

        TextView open = Ui.text(this, "打开官方隐私设置页", 9, Ui.ACCENT);
        open.setGravity(Gravity.CENTER);
        open.setPadding(0, Ui.dp(this, 10), 0, 0);
        open.setOnClickListener(v -> startActivity(new android.content.Intent(this, WebActivity.class)
                .putExtra("url", Http.userWeb()).putExtra("title", "隐私设置")));
        content.addView(open);
        return root;
    }

    private TextView toggleRow(LinearLayout parent, String title, String sub, Runnable onTap) {
        LinearLayout row = Ui.row(this);
        row.setPadding(Ui.dp(this, 10), Ui.dp(this, 9), Ui.dp(this, 10), Ui.dp(this, 9));
        row.setBackground(Ui.stroke(Ui.CARD, Ui.LINE, 10, this));
        LinearLayout col = Ui.col(this);
        col.addView(Ui.bold(this, title, 12, Ui.TEXT));
        TextView s = Ui.text(this, sub, 9, Ui.SUB);
        s.setMaxLines(2);
        col.addView(s);
        row.addView(col, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView sw = Ui.bold(this, "开", 11, Ui.GREEN);
        sw.setGravity(Gravity.CENTER);
        sw.setPadding(Ui.dp(this, 8), Ui.dp(this, 5), Ui.dp(this, 8), Ui.dp(this, 5));
        sw.setBackground(Ui.round(Ui.CARD2, 8, this));
        row.addView(sw);
        row.setOnClickListener(v -> onTap.run());
        parent.addView(row);
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        if (parent.getChildCount() > 1) lp.topMargin = Ui.dp(this, 5);
        row.setLayoutParams(lp);
        return sw;
    }

    private void loadLocal() {
        profilePublic = Prefs.getBool("privacy_profile_public", true);
        showPosts = Prefs.getBool("privacy_show_posts", true);
        showComments = Prefs.getBool("privacy_show_comments", true);
        showFavourites = Prefs.getBool("privacy_show_favourites", true);
    }

    private void render() {
        setSwitch(profileSwitch, profilePublic);
        setSwitch(postsSwitch, showPosts);
        setSwitch(commentsSwitch, showComments);
        setSwitch(favSwitch, showFavourites);
        if (status != null && status.getText().length() == 0) {
            status.setText(loadedRemote ? "已读取当前设置" : (loading ? "正在读取当前设置…" : ""));
        }
    }

    private void setSwitch(TextView v, boolean on) {
        if (v == null) return;
        v.setText(on ? "开" : "关");
        v.setTextColor(on ? Ui.GREEN : Ui.SUB);
    }

    private void loadRemote() {
        if (Prefs.get("cookie", "").isEmpty()) {
            status.setText("未登录：当前为本机设置，登录后再保存会同步服务端。");
            return;
        }
        loading = true;
        status.setText("正在读取当前设置…");
        Ui.bg(() -> {
            try {
                JSONObject data = Api.getPrivacy();
                final JSONObject f = data;
                Ui.ui(() -> {
                    loading = false;
                    loadedRemote = true;
                    applyRemote(f);
                    render();
                    status.setText("已读取米游社当前设置");
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    loading = false;
                    status.setText("读取失败：" + friendly(e));
                });
            }
        });
    }

    private void applyRemote(JSONObject data) {
        int view = intValue(data, "privacyUserCenterView", "user_center_view", "userCenterView");
        if (view >= 0) profilePublic = view != 0;
        Boolean post = boolValue(data, "privacyInvisiblePostAndInstant", "post_and_instant", "postAndInstant");
        if (post != null) showPosts = !post;
        Boolean reply = boolValue(data, "privacyVisibleReply", "visible_reply", "visibleReply");
        if (reply != null) {
            showComments = reply;
        } else {
            Boolean invisibleReply = boolValue(data, "reply", "invisible_reply", "invisibleReply");
            if (invisibleReply != null) showComments = invisibleReply;
        }
        Boolean collect = boolValue(data, "privacyInvisibleCollect", "collect", "invisible_collect");
        if (collect != null) showFavourites = !collect;
        Boolean mark = boolValue(data, "privacyInvisibleWatermark", "watermark", "invisible_watermark");
        if (mark != null) watermarkVisible = !mark;
        Boolean history = boolValue(data, "privacyEnableHistoryView", "enable_history_view", "enableHistoryView");
        if (history != null) historyView = history;
        Boolean prot = boolValue(data, "isProtectedModeOn", "protected_mode_on", "protectedModeOn");
        if (prot != null) protectedMode = prot;
    }

    private void save() {
        if (loading) return;
        Prefs.setBool("privacy_profile_public", profilePublic);
        Prefs.setBool("privacy_show_posts", showPosts);
        Prefs.setBool("privacy_show_comments", showComments);
        Prefs.setBool("privacy_show_favourites", showFavourites);
        if (Prefs.get("cookie", "").isEmpty()) {
            status.setText("已保存本机；未登录，无法同步到米游社。");
            return;
        }
        JSONObject body = new JSONObject();
        try {
            body.put("privacyUserCenterView", profilePublic ? 1 : 0);
            body.put("privacyInvisiblePostAndInstant", !showPosts);
            body.put("privacyVisibleReply", showComments);
            body.put("privacyInvisibleCollect", !showFavourites);
            body.put("privacyInvisibleWatermark", watermarkVisible ? false : true);
            body.put("privacyEnableHistoryView", historyView);
            body.put("isProtectedModeOn", protectedMode);
        } catch (Exception ignored) {
        }
        loading = true;
        status.setText("正在保存到米游社…");
        Ui.bg(() -> {
            try {
                Http.Resp r = Api.setPrivacy(body);
                final int code = r.code;
                final String msg = r.msg;
                Ui.ui(() -> {
                    loading = false;
                    if (code == 0) {
                        status.setText("已同步到米游社");
                        Ui.toast(this, "展示信息已保存");
                    } else {
                        status.setText("本机已保存；服务端返回 " + code + "：" + msg);
                    }
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    loading = false;
                    status.setText("本机已保存；同步失败：" + friendly(e));
                });
            }
        });
    }

    private String friendly(Exception e) {
        String m = e == null ? "" : String.valueOf(e.getMessage());
        if (m.contains("登录") || m.contains("-100")) return "登录已失效，请重新登录";
        if (m.length() > 42) m = m.substring(0, 42) + "…";
        return m.isEmpty() ? "网络异常" : m;
    }

    private static int intValue(JSONObject o, String... keys) {
        Object v = find(o, keys);
        if (v instanceof Number) return ((Number) v).intValue();
        if (v instanceof String) {
            try { return Integer.parseInt((String) v); } catch (Exception ignored) {}
        }
        return -1;
    }

    private static Boolean boolValue(JSONObject o, String... keys) {
        Object v = find(o, keys);
        if (v instanceof Boolean) return (Boolean) v;
        if (v instanceof Number) return ((Number) v).intValue() != 0;
        if (v instanceof String) {
            String s = ((String) v).toLowerCase();
            if (s.equals("true") || s.equals("1")) return true;
            if (s.equals("false") || s.equals("0")) return false;
        }
        return null;
    }

    private static Object find(JSONObject o, String... keys) {
        if (o == null) return null;
        for (String k : keys) {
            if (o.has(k)) return o.opt(k);
        }
        JSONArray names = o.names();
        if (names == null) return null;
        for (int i = 0; i < names.length(); i++) {
            String name = names.optString(i);
            Object v = o.opt(name);
            if (v instanceof JSONObject) {
                Object found = find((JSONObject) v, keys);
                if (found != null) return found;
            } else if (v instanceof JSONArray) {
                Object found = find((JSONArray) v, keys);
                if (found != null) return found;
            }
        }
        return null;
    }

    private static Object find(JSONArray a, String... keys) {
        if (a == null) return null;
        for (int i = 0; i < a.length(); i++) {
            Object v = a.opt(i);
            if (v instanceof JSONObject) {
                Object found = find((JSONObject) v, keys);
                if (found != null) return found;
            }
        }
        return null;
    }
}
