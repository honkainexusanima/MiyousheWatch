package com.miyoushe.watch;

import android.app.Activity;
import android.app.AlertDialog;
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

/** 用户主页：资料 + 发布（帖子/动态合并） / 回复 / 合集 / 关注 / 粉丝 / 收藏。 */
public class UserActivity extends Activity {
    private String uid;
    private String name;
    private int tab;
    private Model.User user;
    private LinearLayout content;
    private LinearLayout headerBox;
    private LinearLayout tabRow;
    private LinearLayout listBox;
    private String lastId = "";
    private boolean last = true;
    private boolean loading;
    private TextView footer;

    private static final String[] TABS = {"发布", "评论", "合集", "关注", "粉丝", "收藏"};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        uid = getIntent().getStringExtra("uid");
        name = getIntent().getStringExtra("name");
        tab = getIntent().getIntExtra("tab", 0);
        if (name != null && name.contains("关注") && !getIntent().hasExtra("tab")) tab = 3;
        if (tab < 0 || tab > 5) tab = 0;

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, name == null ? "用户主页" : name, "返回", v -> finish()));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 16));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        content.addView(Widgets.loading(this, "读取用户资料…"));
        loadUser();
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    private void loadUser() {
        String target = uid == null ? "" : uid;
        Ui.bg(() -> {
            try {
                Model.User u = target.isEmpty() ? Api.selfInfo() : Api.userInfo(target);
                Ui.ui(() -> {
                    user = u;
                    uid = u.uid;
                    if (u.nickname != null && !u.nickname.isEmpty()) name = u.nickname;
                    renderShell();
                    selectTab(tab);
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    content.removeAllViews();
                    content.addView(Widgets.hint(this, "读取失败：" + e.getMessage(), "重试", v -> loadUser()));
                });
            }
        });
    }

    private void renderShell() {
        content.removeAllViews();
        headerBox = Ui.col(this);
        content.addView(headerBox);
        renderHeader();

        tabRow = Ui.row(this);
        tabRow.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 4));
        for (int i = 0; i < TABS.length; i++) {
            TextView t = Ui.text(this, TABS[i], 10, Ui.SUB);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
            final int idx = i;
            t.setOnClickListener(v -> selectTab(idx));
            LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(this, 32), 1);
            if (i > 0) lp.leftMargin = Ui.dp(this, 3);
            tabRow.addView(t, lp);
        }
        content.addView(tabRow);

        listBox = Ui.col(this);
        content.addView(listBox);
    }

    private void renderHeader() {
        if (headerBox == null) return;
        headerBox.removeAllViews();
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.round(Ui.CARD, 13, this));
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9), Ui.dp(this, 9));
        LinearLayout head = Ui.row(this);
        ImageView av = Widgets.avatar(this, user.avatar, 48);
        head.addView(av, Ui.lp(Ui.dp(this, 48), Ui.dp(this, 48)));
        av.setOnClickListener(v -> Ui.openUser(this, user.uid, user.nickname));
        LinearLayout info = Ui.col(this);
        LinearLayout.LayoutParams ilp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        ilp.leftMargin = Ui.dp(this, 8);
        info.addView(Ui.bold(this, user.nickname.isEmpty() ? "米游社用户" : user.nickname, 14, Ui.TEXT));
        info.addView(Ui.text(this, "Lv." + user.level + (user.certification.isEmpty() ? "" : "  " + user.certification), 9, Ui.GOLD));
        TextView sig = Ui.text(this, user.signature.isEmpty() ? "暂无签名" : user.signature, 9, Ui.SUB);
        sig.setMaxLines(2);
        info.addView(sig);
        head.addView(info, ilp);

        boolean self = isSelf();
        TextView action = Ui.text(this, self ? "编辑" : (user.isFollowing ? "已关注" : "+ 关注"),
                10, self ? Ui.SUB : (user.isFollowing ? Ui.SUB : Ui.ACCENT));
        action.setGravity(Gravity.CENTER);
        action.setPadding(Ui.dp(this, 7), Ui.dp(this, 5), Ui.dp(this, 7), Ui.dp(this, 5));
        action.setBackground(self || user.isFollowing ? Ui.stroke(Ui.CARD2, Ui.LINE, 8, this) : Ui.round(Ui.ACCENT, 8, this));
        if (!self && !user.isFollowing) action.setTextColor(0xFFFFFFFF);
        action.setOnClickListener(v -> {
            if (self) {
                startActivity(new Intent(this, WebActivity.class).putExtra("url", Http.userWeb()).putExtra("title", "编辑资料"));
            } else {
                toggleFollow();
            }
        });
        head.addView(action);
        card.addView(head);

        LinearLayout stats = Ui.row(this);
        stats.setPadding(0, Ui.dp(this, 8), 0, 0);
        stats.addView(stat("关注", user.follow), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(stat("粉丝", user.fans), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(stat("帖子", user.posts), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.addView(stats);
        if (self) {
            TextView privacy = Ui.text(this, "展示信息设置 · 控制他人可见范围 ›", 9, Ui.ACCENT);
            privacy.setGravity(Gravity.END);
            privacy.setPadding(0, Ui.dp(this, 6), 0, 0);
            privacy.setOnClickListener(v -> startActivity(new android.content.Intent(this, PrivacyActivity.class)));
            card.addView(privacy);
        }
        headerBox.addView(card);
    }

    private View stat(String label, int value) {
        LinearLayout box = Ui.col(this);
        box.setGravity(Gravity.CENTER);
        TextView v = Ui.bold(this, String.valueOf(value), 13, Ui.TEXT);
        v.setGravity(Gravity.CENTER);
        TextView l = Ui.text(this, label, 9, Ui.SUB);
        l.setGravity(Gravity.CENTER);
        box.addView(v);
        box.addView(l);
        return box;
    }

    private boolean isSelf() {
        return user != null && !user.uid.isEmpty() && user.uid.equals(Prefs.get("uid", ""));
    }

    private void selectTab(int index) {
        tab = index;
        for (int i = 0; i < tabRow.getChildCount(); i++) {
            TextView t = (TextView) tabRow.getChildAt(i);
            boolean selected = i == index;
            Ui.selectChip(t, selected, this);
            t.setBackground(selected ? Ui.round(Ui.ACCENT, 8, this) : Ui.round(Ui.CARD, 8, this));
        }
        loadList(true);
    }

    private void loadList(boolean reset) {
        if (loading || user == null) return;
        loading = true;
        if (reset) {
            lastId = "";
            last = true;
            listBox.removeAllViews();
            listBox.addView(Widgets.loading(this, loadingText()));
        }
        final String after = lastId;
        final String target = uid;
        final int which = tab;
        Ui.bg(() -> {
            try {
                if (which == 0) {
                    Model.Page<Model.Feed> page = Api.userFeed(target, after);
                    Ui.ui(() -> showFeed(page, reset));
                } else if (which == 1) {
                    Model.Page<Model.Reply> page = Api.userReplies(target, after);
                    Ui.ui(() -> showReplies(page, reset));
                } else if (which == 2) {
                    Model.Page<Model.Collection> page = target.equals(Prefs.get("uid", ""))
                            ? Api.myCollections(after) : Api.userCollections(target, after);
                    Ui.ui(() -> showCollections(page, reset));
                } else if (which == 3) {
                    Model.Page<Model.User> page = Api.followingPage(target, after);
                    Ui.ui(() -> showUsers(page, reset, "还没有关注任何人"));
                } else if (which == 4) {
                    Model.Page<Model.User> page = Api.followers(target, after);
                    Ui.ui(() -> showUsers(page, reset, "还没有粉丝"));
                } else {
                    Model.Page<Model.Post> page = Api.userFavourites(target, after);
                    Ui.ui(() -> showPosts(page, reset));
                }
            } catch (Exception e) {
                Ui.ui(() -> {
                    loading = false;
                    if (reset) {
                        listBox.removeAllViews();
                        listBox.addView(Widgets.hint(this, "读取失败：" + friendly(e), "重试", v -> loadList(true)));
                    }
                });
            }
        });
    }

    private String friendly(Exception e) {
        String m = e == null ? "" : String.valueOf(e.getMessage());
        if (m.contains("登录") || m.contains("-100")) return "登录已失效，请重新登录后查看";
        if (m.contains("权限") || m.contains("隐私") || m.contains("不可见")) return "对方未公开这部分内容";
        if (m.contains("404") || m.contains("not found")) return "接口不可用";
        if (m.length() > 34) m = m.substring(0, 34) + "…";
        return m.isEmpty() ? "网络异常" : m;
    }

    private String loadingText() {
        switch (tab) {
            case 1: return "读取回复…";
            case 2: return "读取合集…";
            case 3: return "读取关注列表…";
            case 4: return "读取粉丝…";
            case 5: return "读取收藏…";
            default: return "读取发布…";
        }
    }

    private void beginRender(boolean reset) {
        loading = false;
        if (reset) listBox.removeAllViews();
        if (footer != null && footer.getParent() == listBox) listBox.removeView(footer);
    }

    private void showFeed(Model.Page<Model.Feed> page, boolean reset) {
        beginRender(reset);
        if (reset && page.list.isEmpty()) {
            listBox.addView(Widgets.hint(this, "还没有发过帖子或动态", null, null));
            return;
        }
        for (Model.Feed f : page.list) {
            if (f.post != null) {
                final Model.Post p = f.post;
                listBox.addView(Widgets.postCard(this, p, v -> openPost(p.id),
                        isSelf() ? v -> confirmDelete(p) : null));
            } else if (f.instant != null) {
                final Model.Instant in = f.instant;
                listBox.addView(Widgets.instantCard(this, in, v -> openInstant(in)));
            }
        }
        afterPage(page.lastId, page.last);
    }

    private void confirmDelete(Model.Post p) {
        if (!isSelf()) {
            Ui.toast(this, "只能删除自己发布的帖子");
            return;
        }
        Lang.builder(this)
                .setTitle("删除本帖")
                .setMessage("删除后本帖和其下评论将从米游社移除，且不可恢复。")
                .setPositiveButton("删除", (d, w) -> Ui.bg(() -> {
                    try {
                        Http.Resp r = Api.deletePost(p.id);
                        Ui.ui(() -> {
                            if (r.ok()) {
                                Ui.toast(this, "帖子已删除");
                                loadList(true);
                            } else {
                                Ui.toast(this, "删除失败：" + (r.msg == null || r.msg.isEmpty()
                                        ? ("错误码 " + r.code) : r.msg));
                            }
                        });
                    } catch (Exception e) {
                        Ui.ui(() -> Ui.toast(this, "删除失败：" + e.getMessage()));
                    }
                }))
                .setNegativeButton("取消", null)
                .show();
    }

    private void openInstant(Model.Instant in) {
        if (!in.quotePostId.isEmpty()) {
            openPost(in.quotePostId);
            return;
        }
        Ui.toast(this, "动态详情暂未支持");
    }

    private void showPosts(Model.Page<Model.Post> page, boolean reset) {
        beginRender(reset);
        if (reset && page.list.isEmpty()) {
            listBox.addView(Widgets.hint(this, tab == 5 ? "还没有收藏帖子" : "还没有发过帖子", null, null));
            return;
        }
        for (Model.Post p : page.list) {
            listBox.addView(Widgets.postCard(this, p, v -> openPost(p.id)));
        }
        afterPage(page.lastId, page.last);
    }

    private void showReplies(Model.Page<Model.Reply> page, boolean reset) {
        beginRender(reset);
        if (reset && page.list.isEmpty()) {
            listBox.addView(Widgets.hint(this, "还没有评论过帖子", null, null));
            return;
        }
        for (Model.Reply r : page.list) {
            listBox.addView(Widgets.replyCard(this, r, v -> {
                if (!r.postId.isEmpty()) openPost(r.postId);
            }));
        }
        afterPage(page.lastId, page.last);
    }

    private void showCollections(Model.Page<Model.Collection> page, boolean reset) {
        beginRender(reset);
        if (reset && page.list.isEmpty()) {
            listBox.addView(Widgets.hint(this, "还没有创建合集", null, null));
            return;
        }
        for (Model.Collection c : page.list) {
            listBox.addView(Widgets.collectionCard(this, c, v -> {
                Intent i = new Intent(this, CollectionActivity.class);
                i.putExtra("collection_id", c.id);
                i.putExtra("name", c.name);
                startActivity(i);
            }));
        }
        afterPage(page.lastId, page.last);
    }

    private void showUsers(Model.Page<Model.User> page, boolean reset, String empty) {
        beginRender(reset);
        if (reset && page.list.isEmpty()) {
            listBox.addView(Widgets.hint(this, empty, null, null));
            return;
        }
        for (Model.User u : page.list) {
            listBox.addView(userRow(u));
        }
        afterPage(page.lastId, page.last);
    }

    private View userRow(Model.User u) {
        LinearLayout row = (LinearLayout) Widgets.userRow(this, u, v -> openUser(u));
        if (!isSelf() && Prefs.loggedIn() && !u.uid.equals(Prefs.get("uid", ""))) {
            TextView follow = Ui.text(this, u.isFollowing ? "已关注" : "+ 关注", 9,
                    u.isFollowing ? Ui.SUB : Ui.ACCENT);
            follow.setPadding(Ui.dp(this, 6), Ui.dp(this, 3), Ui.dp(this, 6), Ui.dp(this, 3));
            follow.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 7, this));
            follow.setOnClickListener(v -> toggleUser(u, follow));
            LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 26));
            lp.leftMargin = Ui.dp(this, 4);
            row.addView(follow, lp);
        }
        return row;
    }

    private void toggleUser(Model.User u, TextView btn) {
        if (!Prefs.loggedIn()) {
            startActivity(new Intent(this, LoginActivity.class));
            return;
        }
        Ui.bg(() -> {
            try {
                Http.Resp r = Api.followUser(u.uid, !u.isFollowing);
                Ui.ui(() -> {
                    if (r.ok()) {
                        u.isFollowing = !u.isFollowing;
                        btn.setText(u.isFollowing ? "已关注" : "+ 关注");
                        btn.setTextColor(u.isFollowing ? Ui.SUB : Ui.ACCENT);
                    } else Ui.toast(this, "操作失败：" + r.msg);
                });
            } catch (Exception e) {
                Ui.ui(() -> Ui.toast(this, "操作失败：" + e.getMessage()));
            }
        });
    }

    private void toggleFollow() {
        if (!Prefs.loggedIn()) {
            startActivity(new Intent(this, LoginActivity.class));
            return;
        }
        Ui.bg(() -> {
            try {
                Http.Resp r = Api.followUser(uid, !user.isFollowing);
                Ui.ui(() -> {
                    if (r.ok()) {
                        user.isFollowing = !user.isFollowing;
                        renderHeader();
                        Ui.toast(this, user.isFollowing ? "已关注" : "已取消关注");
                    } else Ui.toast(this, "操作失败：" + r.msg);
                });
            } catch (Exception e) {
                Ui.ui(() -> Ui.toast(this, "操作失败：" + e.getMessage()));
            }
        });
    }

    private void afterPage(String nextLastId, boolean isLast) {
        lastId = nextLastId;
        last = isLast || lastId.isEmpty();
        if (last) return;
        if (footer != null && footer.getParent() == listBox) listBox.removeView(footer);
        footer = (TextView) Widgets.pagerFooter(this, false, v -> loadList(false));
        listBox.addView(footer);
    }

    private void openPost(String id) {
        Intent i = new Intent(this, PostDetailActivity.class);
        i.putExtra("post_id", id);
        startActivity(i);
    }

    private void openUser(Model.User u) {
        Intent i = new Intent(this, UserActivity.class);
        i.putExtra("uid", u.uid);
        i.putExtra("name", u.nickname);
        startActivity(i);
    }
}
