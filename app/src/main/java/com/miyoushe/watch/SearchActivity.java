package com.miyoushe.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.List;

/** 全局搜索：帖子 / 话题 / 用户，支持分页与综合结果。 */
public class SearchActivity extends Activity {
    private EditText input;
    private LinearLayout chipRow;
    private LinearLayout list;
    private TextView footer;
    private ScrollView scroll;
    private String type = "post";
    private String lastId = "";
    private boolean last = true;
    private boolean loading;
    private String currentKeyword = "";
    private TextView scopeChip;
    private int scopeGid = 0;
    private int scopeForum = 0;
    private String scopeLabel = "全站";
    private List<Model.GameForums> scopeGames;

    private static final String[] TYPES = {"all", "post", "topic", "user"};
    private static final String[] LABELS = {"综合", "帖子", "话题", "用户"};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        String t = getIntent().getStringExtra("type");
        if (t != null && !t.isEmpty()) type = t;

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "搜索", "返回", v -> finish()));

        LinearLayout searchRow = Ui.row(this);
        searchRow.setPadding(Ui.dp(this, 10), Ui.dp(this, 4), Ui.dp(this, 10), Ui.dp(this, 4));
        input = new EditText(this);
        input.setHint("输入关键词");
        input.setHintTextColor(Ui.SUB);
        input.setTextColor(Ui.TEXT);
        Ui.textSize(input, 12);
        input.setSingleLine(true);
        input.setPadding(Ui.dp(this, 9), 0, Ui.dp(this, 9), 0);
        input.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 10, this));
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard();
                doSearch(true);
                return true;
            }
            return false;
        });
        searchRow.addView(input, Ui.lp(0, Ui.dp(this, 38), 1));
        TextView go = Ui.text(this, "搜索", 12, Color.WHITE);
        go.setGravity(Gravity.CENTER);
        go.setBackground(Ui.round(Ui.ACCENT, 10, this));
        LinearLayout.LayoutParams glp = Ui.lp(Ui.dp(this, 52), Ui.dp(this, 38));
        glp.leftMargin = Ui.dp(this, 6);
        go.setOnClickListener(v -> {
            hideKeyboard();
            doSearch(true);
        });
        searchRow.addView(go, glp);
        root.addView(searchRow);

        chipRow = Ui.row(this);
        chipRow.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 4));
        for (int i = 0; i < TYPES.length; i++) {
            final String key = TYPES[i];
            TextView chip = Ui.text(this, LABELS[i], 11, Ui.SUB);
            chip.setGravity(Gravity.CENTER);
            chip.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
            chip.setOnClickListener(v -> {
                if (type.equals(key)) return;
                type = key;
                updateChips();
                if (!currentKeyword.isEmpty()) doSearch(true);
            });
            LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(this, 30), 1);
            if (i > 0) lp.leftMargin = Ui.dp(this, 5);
            chipRow.addView(chip, lp);
        }
        root.addView(chipRow);
        updateChips();

        LinearLayout scopeRow = Ui.row(this);
        scopeRow.setGravity(Gravity.CENTER_VERTICAL);
        scopeRow.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 4));
        TextView scopeLabelView = Ui.text(this, "范围", 9, Ui.SUB);
        scopeRow.addView(scopeLabelView, Ui.lp(Ui.dp(this, 26), Ui.dp(this, 28)));
        scopeChip = Ui.text(this, "全站", 10, Ui.ACCENT);
        scopeChip.setGravity(Gravity.CENTER);
        scopeChip.setSingleLine(true);
        scopeChip.setEllipsize(TextUtils.TruncateAt.END);
        scopeChip.setPadding(Ui.dp(this, 7), 0, Ui.dp(this, 7), 0);
        scopeChip.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 8, this));
        scopeChip.setOnClickListener(v -> showScopePicker());
        scopeRow.addView(scopeChip, Ui.lp(0, Ui.dp(this, 28), 1));
        TextView historyBtn = Ui.text(this, "历史", 9, Ui.ACCENT);
        historyBtn.setGravity(Gravity.CENTER);
        historyBtn.setPadding(Ui.dp(this, 4), 0, Ui.dp(this, 4), 0);
        historyBtn.setOnClickListener(v -> {
            hideKeyboard();
            showHistory();
        });
        LinearLayout.LayoutParams hlp = Ui.lp(Ui.dp(this, 34), Ui.dp(this, 28));
        hlp.leftMargin = Ui.dp(this, 5);
        scopeRow.addView(historyBtn, hlp);
        root.addView(scopeRow);

        scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(this);
        list.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 16));
        scroll.addView(list);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
        showHistory();
    }

    private void updateChips() {
        for (int i = 0; i < chipRow.getChildCount(); i++) {
            TextView chip = (TextView) chipRow.getChildAt(i);
            boolean selected = TYPES[i].equals(type);
            Ui.selectChip(chip, selected, this);
            chip.setBackground(selected ? Ui.round(Ui.ACCENT, 9, this) : Ui.round(Ui.CARD, 9, this));
        }
    }

    /** 范围选择：全站 → 游戏 → 具体版块，对应 searchPosts 的 gids / forum_id。 */
    private void showScopePicker() {
        if (scopeGames == null) {
            Ui.toast(this, "正在读取分区…");
            Ui.bg(() -> {
                List<Model.GameForums> games = null;
                String err = null;
                try {
                    games = Api.forums();
                } catch (Exception e) {
                    err = e.getMessage();
                }
                final List<Model.GameForums> got = games;
                final String error = err;
                Ui.ui(() -> {
                    if (got == null || got.isEmpty()) {
                        Ui.toast(this, "分区读取失败" + (error == null ? "" : "：" + error));
                        return;
                    }
                    scopeGames = got;
                    showGamePicker();
                });
            });
            return;
        }
        showGamePicker();
    }

    private void showGamePicker() {
        if (scopeGames == null || scopeGames.isEmpty()) return;
        String[] labels = new String[scopeGames.size() + 1];
        labels[0] = "全站";
        for (int i = 0; i < scopeGames.size(); i++) {
            labels[i + 1] = scopeGames.get(i).gameName;
        }
        compactPicker("选择游戏", labels, 3, which -> {
            if (which == 0) applyScope(0, 0, "全站");
            else showForumPicker(scopeGames.get(which - 1));
        });
    }

    private void showForumPicker(Model.GameForums game) {
        String[] labels = new String[game.forums.size() + 1];
        labels[0] = "全部分区";
        for (int i = 0; i < game.forums.size(); i++) labels[i + 1] = game.forums.get(i).name;
        compactPicker(game.gameName, labels, 2, which -> {
            if (which == 0) applyScope(game.gameId, 0, game.gameName);
            else {
                Model.Forum forum = game.forums.get(which - 1);
                applyScope(game.gameId, forum.id, game.gameName + " · " + forum.name);
            }
        });
    }

    /** 小屏专用紧凑选择器：固定列数 + 30dp 行高，避免系统弹窗在 240×320 只露出 3 行。 */
    private interface Picker { void pick(int index); }

    private void compactPicker(String title, String[] labels, int columns, Picker onPick) {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = Ui.col(this);
        sheet.setBackground(Ui.round(Ui.CARD, 14, this));
        sheet.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        TextView head = Ui.bold(this, title, 12, Ui.TEXT);
        sheet.addView(head);

        ScrollView sv = new ScrollView(this);
        sv.setVerticalScrollBarEnabled(false);
        LinearLayout grid = Ui.col(this);
        LinearLayout line = null;
        for (int i = 0; i < labels.length; i++) {
            if (i % columns == 0) {
                line = Ui.row(this);
                grid.addView(line);
            }
            final int idx = i;
            TextView item = Ui.text(this, labels[i], 9, Ui.TEXT);
            item.setGravity(Gravity.CENTER);
            item.setSingleLine(true);
            item.setEllipsize(TextUtils.TruncateAt.END);
            item.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 7, this));
            item.setOnClickListener(v -> {
                dialog.dismiss();
                onPick.pick(idx);
            });
            LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(this, 28), 1);
            lp.rightMargin = Ui.dp(this, 4);
            lp.bottomMargin = Ui.dp(this, 4);
            line.addView(item, lp);
        }
        sv.addView(grid);
        LinearLayout.LayoutParams slp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                Ui.dp(this, 132));
        slp.topMargin = Ui.dp(this, 4);
        sheet.addView(sv, slp);

        TextView cancel = Ui.text(this, "取消", 10, Ui.SUB);
        cancel.setGravity(Gravity.CENTER);
        cancel.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
        cancel.setOnClickListener(v -> dialog.dismiss());
        sheet.addView(cancel);

        dialog.setContentView(sheet);
        dialog.show();
        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            win.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = win.getAttributes();
            lp.dimAmount = 0.55f;
            win.setAttributes(lp);
        }
    }

    private void applyScope(int gid, int forumId, String label) {
        scopeGid = gid;
        scopeForum = forumId;
        scopeLabel = label;
        scopeChip.setText(label);
        if (!currentKeyword.isEmpty()) doSearch(true);
    }

    private boolean scoped() {
        return scopeGid > 0 || scopeForum > 0;
    }

    private void hideKeyboard() {
        try {
            InputMethodManager imm = (InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE);
            imm.hideSoftInputFromWindow(input.getWindowToken(), 0);
        } catch (Exception ignored) {
        }
    }

    private void doSearch(boolean reset) {
        String keyword = input.getText().toString().trim();
        if (keyword.isEmpty()) {
            showHistory();
            return;
        }
        if (loading) return;
        // 分区/游戏范围由 searchPosts 的 gids + forum_id 实现，只对帖子搜索生效。
        if (scoped() && ("topic".equals(type) || "user".equals(type))) {
            type = "post";
            updateChips();
            Ui.toast(this, "分区范围只作用于帖子，已切换为帖子搜索");
        }
        if (reset) {
            currentKeyword = keyword;
            lastId = "";
            last = true;
            list.removeAllViews();
        } else if (last || loading) return;
        loading = true;
        if (reset) list.addView(Widgets.loading(this, "搜索中…"));
        final String after = lastId;
        final String tt = type;
        final String kw = keyword;
        final int sg = scopeGid;
        final int sf = scopeForum;
        Ui.bg(() -> {
            try {
                if ("all".equals(tt)) {
                    if (sg > 0 || sf > 0) {
                        Model.Page<Model.Post> posts = Api.searchPosts(kw, "", sg, sf);
                        Ui.ui(() -> {
                            loading = false;
                            if (reset) remember(kw, tt, sg, sf, scopeLabel, posts.list, null, null,
                                    !(posts.last || posts.lastId.isEmpty()), posts.lastId);
                            list.removeAllViews();
                            if (posts.list.isEmpty()) {
                                list.addView(Widgets.hint(this, "「" + scopeLabel + "」内没有找到「" + kw + "」相关帖子", null, null));
                                return;
                            }
                            list.addView(Widgets.section(this, "帖子 · " + scopeLabel, "查看更多", v -> {
                                type = "post"; updateChips(); doSearch(true);
                            }));
                            int n = Math.min(10, posts.list.size());
                            for (int i = 0; i < n; i++) addPost(posts.list.get(i));
                        });
                        return;
                    }
                    Model.Page<Model.Post> posts = Api.searchPosts(kw, "");
                    Model.Page<Model.Topic> topics = Api.searchTopics(kw, "");
                    Model.Page<Model.User> users = Api.searchUsers(kw, "");
                    Ui.ui(() -> {
                        loading = false;
                        if (reset) remember(kw, tt, sg, sf, scopeLabel, posts.list, topics.list, users.list,
                                !(posts.last && topics.last && users.last), "");
                        list.removeAllViews();
                        boolean any = false;
                        if (!posts.list.isEmpty()) {
                            any = true;
                            list.addView(Widgets.section(this, "帖子", "查看更多", v -> {
                                type = "post"; updateChips(); doSearch(true);
                            }));
                            int n = Math.min(5, posts.list.size());
                            for (int i = 0; i < n; i++) addPost(posts.list.get(i));
                        }
                        if (!topics.list.isEmpty()) {
                            any = true;
                            list.addView(Widgets.section(this, "话题", "查看更多", v -> {
                                type = "topic"; updateChips(); doSearch(true);
                            }));
                            int n = Math.min(4, topics.list.size());
                            for (int i = 0; i < n; i++) addTopic(topics.list.get(i));
                        }
                        if (!users.list.isEmpty()) {
                            any = true;
                            list.addView(Widgets.section(this, "用户", "查看更多", v -> {
                                type = "user"; updateChips(); doSearch(true);
                            }));
                            int n = Math.min(4, users.list.size());
                            for (int i = 0; i < n; i++) addUser(users.list.get(i));
                        }
                        if (!any) list.addView(Widgets.hint(this, "没有找到「" + kw + "」相关内容", null, null));
                    });
                } else if ("post".equals(tt)) {
                    Model.Page<Model.Post> page = Api.searchPosts(kw, after, sg, sf);
                    Ui.ui(() -> {
                        loading = false;
                        if (reset) list.removeAllViews();
                        lastId = page.lastId;
                        last = page.last || page.lastId.isEmpty();
                        if (reset) remember(kw, tt, sg, sf, scopeLabel, page.list, null, null,
                                !last, page.lastId);
                        if (reset && page.list.isEmpty()) {
                            list.addView(Widgets.hint(this, (sg > 0 || sf > 0 ? "「" + scopeLabel + "」内" : "")
                                    + "没有找到相关帖子", null, null));
                            return;
                        }
                        for (Model.Post p : page.list) addPost(p);
                        addFooter();
                    });
                } else if ("topic".equals(tt)) {
                    Model.Page<Model.Topic> page = Api.searchTopics(kw, after);
                    Ui.ui(() -> {
                        loading = false;
                        if (reset) list.removeAllViews();
                        lastId = page.lastId;
                        last = page.last || page.lastId.isEmpty();
                        if (reset) remember(kw, tt, sg, sf, scopeLabel, null, page.list, null,
                                !last, page.lastId);
                        if (reset && page.list.isEmpty()) {
                            list.addView(Widgets.hint(this, "没有找到相关话题", null, null));
                            return;
                        }
                        for (Model.Topic t : page.list) addTopic(t);
                        addFooter();
                    });
                } else {
                    Model.Page<Model.User> page = Api.searchUsers(kw, after);
                    Ui.ui(() -> {
                        loading = false;
                        if (reset) list.removeAllViews();
                        lastId = page.lastId;
                        last = page.last || page.lastId.isEmpty();
                        if (reset) remember(kw, tt, sg, sf, scopeLabel, null, null, page.list,
                                !last, page.lastId);
                        if (reset && page.list.isEmpty()) {
                            list.addView(Widgets.hint(this, "没有找到相关用户", null, null));
                            return;
                        }
                        for (Model.User u : page.list) addUser(u);
                        addFooter();
                    });
                }
            } catch (Exception e) {
                Ui.ui(() -> {
                    loading = false;
                    if (reset) {
                        list.removeAllViews();
                        list.addView(Widgets.hint(this, "搜索失败：" + e.getMessage(), "重试", v -> doSearch(true)));
                    }
                });
            }
        });
    }

    private void remember(String kw, String type, int gid, int forum, String scope,
                          List<Model.Post> posts, List<Model.Topic> topics, List<Model.User> users,
                          boolean more, String lastId) {
        try {
            SearchHistory.save(kw, type, gid, forum, scope, posts, topics, users, more, lastId);
        } catch (Exception ignored) {
        }
    }

    /** 空输入或点「历史」时展示本地缓存；点条目直接还原上次首屏结果。 */
    private void showHistory() {
        if (list == null) return;
        list.removeAllViews();
        List<SearchHistory.Entry> entries = SearchHistory.load();
        if (entries.isEmpty()) {
            list.addView(Widgets.hint(this, "还没有搜索历史", "输入关键词开始搜索", null));
            return;
        }
        list.addView(Widgets.section(this, "搜索历史", "清空", v -> confirmClearHistory()));
        for (SearchHistory.Entry e : entries) list.addView(historyRow(e));
        scroll.scrollTo(0, 0);
    }

    private View historyRow(SearchHistory.Entry e) {
        LinearLayout card = Ui.row(this);
        card.setBackground(Ui.round(Ui.CARD, 10, this));
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 7), Ui.dp(this, 9), Ui.dp(this, 7));
        LinearLayout.LayoutParams clp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = Ui.dp(this, 6);
        card.setLayoutParams(clp);

        LinearLayout info = Ui.col(this);
        TextView kw = Ui.bold(this, e.keyword, 12, Ui.TEXT);
        kw.setMaxLines(1);
        kw.setEllipsize(TextUtils.TruncateAt.END);
        info.addView(kw);
        String count = e.count() == 0 ? "无结果" : e.count() + " 条";
        TextView meta = Ui.text(this, typeLabel(e.type) + " · " + e.scope + " · " + count
                + (e.timeLabel().isEmpty() ? "" : " · " + e.timeLabel()), 9, Ui.SUB);
        meta.setMaxLines(1);
        meta.setEllipsize(TextUtils.TruncateAt.END);
        meta.setPadding(0, Ui.dp(this, 2), 0, 0);
        info.addView(meta);
        card.addView(info, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        ImageView del = Icons.view(this, R.drawable.ic_close, 10, Ui.SUB);
        del.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 4), 0);
        del.setOnClickListener(v -> {
            SearchHistory.delete(e);
            Ui.toast(this, "已删除这条历史");
            showHistory();
        });
        card.addView(del, Ui.lp(Ui.dp(this, 30), Ui.dp(this, 30)));
        card.setOnClickListener(v -> openHistory(e));
        return card;
    }

    private void openHistory(SearchHistory.Entry e) {
        input.setText(e.keyword);
        input.setSelection(input.getText().length());
        type = e.type;
        scopeGid = e.gid;
        scopeForum = e.forum;
        scopeLabel = e.scope == null || e.scope.isEmpty() ? "全站" : e.scope;
        scopeChip.setText(scopeLabel);
        updateChips();
        currentKeyword = e.keyword;
        lastId = e.lastId == null ? "" : e.lastId;
        last = true;
        showCached(e);
    }

    private void showCached(SearchHistory.Entry e) {
        list.removeAllViews();
        list.addView(Widgets.section(this, "历史结果 · " + e.timeLabel(), "刷新", v -> doSearch(true)));
        if (e.more) {
            TextView tip = Ui.text(this, "历史只缓存了首屏，刷新可查看最新结果", 9, Ui.SUB);
            tip.setPadding(0, 0, 0, Ui.dp(this, 6));
            list.addView(tip);
        }
        boolean any = false;
        if (!e.posts.isEmpty()) {
            any = true;
            if ("all".equals(e.type)) list.addView(Widgets.section(this, "帖子", null, null));
            for (Model.Post p : e.posts) addPost(p);
        }
        if (!e.topics.isEmpty()) {
            any = true;
            if ("all".equals(e.type)) list.addView(Widgets.section(this, "话题", null, null));
            for (Model.Topic t : e.topics) addTopic(t);
        }
        if (!e.users.isEmpty()) {
            any = true;
            if ("all".equals(e.type)) list.addView(Widgets.section(this, "用户", null, null));
            for (Model.User u : e.users) addUser(u);
        }
        if (!any) list.addView(Widgets.hint(this, "这条历史没有缓存到结果", "重新搜索", v -> doSearch(true)));
        scroll.scrollTo(0, 0);
    }

    private void confirmClearHistory() {
        Lang.builder(this)
                .setTitle("清空搜索历史")
                .setMessage("将删除全部本地缓存结果，确定清空？")
                .setPositiveButton("清空", (d, w) -> {
                    SearchHistory.clear();
                    showHistory();
                    Ui.toast(this, "搜索历史已清空");
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private String typeLabel(String type) {
        if ("all".equals(type)) return "综合";
        if ("topic".equals(type)) return "话题";
        if ("user".equals(type)) return "用户";
        return "帖子";
    }

    private void addPost(Model.Post p) {
        list.addView(Widgets.postCard(this, p, v -> openPost(p.id)));
    }

    private void addTopic(Model.Topic t) {
        list.addView(Widgets.topicCard(this, t, v -> {
            android.content.Intent i = new android.content.Intent(this, TopicActivity.class);
            i.putExtra("topic_id", t.id);
            i.putExtra("name", t.name);
            startActivity(i);
        }));
    }

    private void addUser(Model.User u) {
        list.addView(Widgets.userRow(this, u, v -> {
            android.content.Intent i = new android.content.Intent(this, UserActivity.class);
            i.putExtra("uid", u.uid);
            i.putExtra("name", u.nickname);
            startActivity(i);
        }));
    }

    private void openPost(String id) {
        android.content.Intent i = new android.content.Intent(this, PostDetailActivity.class);
        i.putExtra("post_id", id);
        startActivity(i);
    }

    private void addFooter() {
        if (footer != null && footer.getParent() == list) list.removeView(footer);
        footer = (TextView) Widgets.pagerFooter(this, last, v -> {
            if (!loading) doSearch(false);
        });
        list.addView(footer);
    }
}
