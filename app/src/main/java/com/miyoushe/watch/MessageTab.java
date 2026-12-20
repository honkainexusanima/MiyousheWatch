package com.miyoushe.watch;

import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.HashMap;
import java.util.Map;

/** 消息中心：回复 / @我 / 获赞 / 系统，支持分页与未读数。 */
public class MessageTab extends BaseTab {
    private LinearLayout catRow;
    private LinearLayout list;
    private TextView footer;
    private boolean loading;
    private int cat = 0;
    private String lastId = "";
    private boolean last = true;
    private final Map<String, Integer> counts = new HashMap<>();

    private static final String[] LABELS = {"回复", "@我", "获赞", "系统"};
    private static final int[] ICONS = {R.drawable.ic_msg_reply, R.drawable.ic_msg_at,
            R.drawable.ic_msg_like, R.drawable.ic_msg_system};
    private static final String[] CATS = {"reply", "active_mention", "comment", "system"};

    public MessageTab(MainActivity a) {
        super(a);
    }

    @Override
    protected void onCreate() {
        catRow = Ui.row(act);
        catRow.setPadding(Ui.dp(act, 8), 0, Ui.dp(act, 8), Ui.dp(act, 4));
        for (int i = 0; i < LABELS.length; i++) {
            final int idx = i;
            TextView t = Ui.text(act, LABELS[i], 11, Ui.SUB);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(act, 6), 0, Ui.dp(act, 6));
            t.setOnClickListener(v -> {
                if (cat == idx) return;
                cat = idx;
                updateCats();
                load();
            });
            LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(act, 32), 1);
            if (i > 0) lp.leftMargin = Ui.dp(act, 4);
            catRow.addView(t, lp);
        }
        root.addView(catRow);
        updateCats();

        ScrollView scroll = new ScrollView(act);
        scroll.setVerticalScrollBarEnabled(false);
        list = Ui.col(act);
        list.setPadding(Ui.dp(act, 10), Ui.dp(act, 8), Ui.dp(act, 10), Ui.dp(act, 14));
        scroll.addView(list);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        loadCounts();
        load();
    }

    private void updateCats() {
        for (int i = 0; i < catRow.getChildCount(); i++) {
            TextView t = (TextView) catRow.getChildAt(i);
            boolean sel = i == cat;
            int n = counts.containsKey(CATS[i]) ? counts.get(CATS[i]) : 0;
            t.setText(LABELS[i] + (n > 0 ? " " + (n > 99 ? "99+" : n) : ""));
            Ui.selectChip(t, sel, act);
            t.setBackground(sel ? Ui.round(Ui.ACCENT, 8, act) : Ui.round(Ui.CARD, 8, act));
        }
    }

    private void loadCounts() {
        if (!Prefs.loggedIn()) return;
        Ui.bg(() -> {
            try {
                Map<String, Integer> c = Api.unreadCounts();
                Ui.ui(() -> {
                    counts.clear();
                    counts.putAll(c);
                    updateCats();
                });
            } catch (Exception ignored) {
            }
        });
    }

    public void markAllRead() { clearAll(); }

    private void clearAll() {
        if (!Prefs.loggedIn()) {
            Ui.toast(act, "登录后才能操作消息");
            return;
        }
        final String category = CATS[cat];
        Ui.bg(() -> {
            try {
                Http.Resp r = "system".equals(category)
                        ? Api.clearChannelUnreadAll()
                        : Api.clearUnread(category);
                Ui.ui(() -> {
                    Ui.toast(act, r.ok() ? "已全部标记为已读" : ("操作失败：" + r.msg));
                    if (r.ok()) {
                        counts.put(category, 0);
                        updateCats();
                        load();
                    }
                });
            } catch (Exception e) {
                Ui.ui(() -> Ui.toast(act, "操作失败：" + e.getMessage()));
            }
        });
    }

    private void load() {
        if (loading) return;
        loading = true;
        lastId = "";
        last = true;
        list.removeAllViews();
        if (!Prefs.loggedIn()) {
            loading = false;
            list.addView(Widgets.hint(act, "登录后可接收回复、@ 与系统通知", "去登录", v -> act.openLogin()));
            return;
        }
        list.addView(Widgets.loading(act, "正在拉取消息…"));
        final String category = CATS[cat];
        Ui.bg(() -> {
            try {
                Model.Page<Model.Notice> page = Api.noticesPage(category, false, "");
                Ui.ui(() -> {
                    loading = false;
                    list.removeAllViews();
                    lastId = page.lastId;
                    last = page.last || page.lastId.isEmpty();
                    if (page.list.isEmpty()) {
                        list.addView(Widgets.hint(act, "暂时没有消息", "刷新", v -> {
                            loadCounts();
                            load();
                        }));
                        return;
                    }
                    for (Model.Notice n : page.list) addNotice(n);
                    addFooter();
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    loading = false;
                    list.removeAllViews();
                    list.addView(Widgets.hint(act, "消息读取失败：" + e.getMessage(), "重试", v -> load()));
                });
            }
        });
    }

    private void loadMore() {
        if (loading || last) return;
        loading = true;
        final String category = CATS[cat];
        final String after = lastId;
        Ui.bg(() -> {
            try {
                Model.Page<Model.Notice> page = Api.noticesPage(category, false, after);
                Ui.ui(() -> {
                    loading = false;
                    lastId = page.lastId;
                    last = page.last || page.lastId.isEmpty();
                    if (footer != null && footer.getParent() == list) list.removeView(footer);
                    for (Model.Notice n : page.list) addNotice(n);
                    addFooter();
                });
            } catch (Exception e) {
                loading = false;
                Ui.ui(() -> Ui.toast(act, "加载失败：" + e.getMessage()));
            }
        });
    }

    private void addNotice(Model.Notice n) {
        list.addView(Widgets.noticeCard(act, n, v -> {
            if (!n.postId.isEmpty()) {
                act.openPost(n.postId);
            } else {
                Ui.toast(act, "这条消息没带帖子编号，可能原帖已删除");
            }
        }));
    }

    private void addFooter() {
        if (last) {
            TextView end = Ui.text(act, "— 已经到底了 —", 9, Ui.SUB);
            end.setGravity(Gravity.CENTER);
            end.setPadding(0, Ui.dp(act, 8), 0, Ui.dp(act, 8));
            list.addView(end);
            footer = null;
            return;
        }
        footer = Ui.text(act, "加载更多消息", 11, Ui.ACCENT);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(0, Ui.dp(act, 10), 0, Ui.dp(act, 10));
        footer.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 9, act));
        footer.setOnClickListener(v -> loadMore());
        list.addView(footer);
    }

    @Override
    public void onShow() {
        if (list != null && !loading && Prefs.loggedIn()) {
            loadCounts();
            load();
        }
    }
}
