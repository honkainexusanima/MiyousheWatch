package com.miyoushe.watch;

import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 论坛：游戏 -> 版块 -> 帖子列表，支持最新/热门与翻页。 */
public class ForumTab extends BaseTab {
    public static List<Model.GameForums> CACHE;

    private LinearLayout gameRow;
    private LinearLayout forumRow;
    private TextView levelLabel;
    private LinearLayout sortRow;
    private ScrollView scroll;
    private LinearLayout feed;
    private TextView moreBtn;

    private Model.GameForums game;
    private Model.Forum forum;
    private int sort = 1;
    private String lastId = "";
    private boolean loading;
    private List<Model.Post> posts = new ArrayList<>();
    private Map<Integer, Integer> levelMap;
    private boolean levelsRequested;

    public ForumTab(MainActivity a) {
        super(a);
    }

    @Override
    protected void onCreate() {
        gameRow = Widgets.chipRow(act);
        root.addView(gameRow);
        forumRow = Widgets.chipRow(act);
        root.addView(forumRow);

        levelLabel = Ui.text(act, Prefs.loggedIn() ? "我的等级：读取中…" : "我的等级：未登录", 10, Ui.SUB);
        levelLabel.setPadding(Ui.dp(act, 10), Ui.dp(act, 3), Ui.dp(act, 10), Ui.dp(act, 2));
        root.addView(levelLabel);

        sortRow = Ui.row(act);
        sortRow.setPadding(Ui.dp(act, 10), 0, Ui.dp(act, 10), Ui.dp(act, 3));
        String[] labels = {"最新回复", "最新发布", "热门"};
        final int[] types = {1, 2, 3};
        for (int i = 0; i < 3; i++) {
            TextView t = Ui.text(act, labels[i], 11, Ui.SUB);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(act, 5), 0, Ui.dp(act, 5));
            final int type = types[i];
            t.setOnClickListener(v -> {
                sort = type;
                updateSort();
                load(true);
            });
            sortRow.addView(t, Ui.lp(0, Ui.dp(act, 30), 1));
            if (i == 0) {
                t.setTag("first");
            }
        }
        root.addView(sortRow);
        updateSort();

        scroll = new ScrollView(act);
        scroll.setVerticalScrollBarEnabled(false);
        feed = Ui.col(act);
        feed.setPadding(Ui.dp(act, 10), Ui.dp(act, 2), Ui.dp(act, 10), Ui.dp(act, 14));
        scroll.addView(feed);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        feed.addView(Widgets.loading(act, "正在载入版块…"));
        if (CACHE != null) {
            bindForums(CACHE);
        } else {
            Ui.bg(() -> {
                try {
                    List<Model.GameForums> list = Api.forums();
                    Ui.ui(() -> {
                        CACHE = list;
                        bindForums(list);
                    });
                } catch (Exception e) {
                    Ui.ui(() -> {
                        feed.removeAllViews();
                        feed.addView(Widgets.hint(act, "版块载入失败：" + e.getMessage(), "重试", v -> {
                            CACHE = null;
                            act.showTab(1);
                        }));
                    });
                }
            });
        }
    }

    private void updateSort() {
        for (int i = 0; i < sortRow.getChildCount(); i++) {
            TextView t = (TextView) sortRow.getChildAt(i);
            boolean sel = (i == 0 && sort == 1) || (i == 1 && sort == 2) || (i == 2 && sort == 3);
            Ui.selectChip(t, sel, act);
            t.setBackground(sel ? Ui.round(Ui.ACCENT, 8, act) : Ui.round(Ui.CARD, 8, act));
        }
    }

    private List<Model.GameForums> ordered(List<Model.GameForums> src) {
        List<Model.GameForums> copy = new ArrayList<>(src);
        String saved = Prefs.get("forum_order", "");
        if (saved.isEmpty()) return copy;
        final List<String> ids = new ArrayList<>();
        for (String x : saved.split(",")) if (!x.trim().isEmpty()) ids.add(x.trim());
        copy.sort((a, b) -> {
            int ia = ids.indexOf(String.valueOf(a.gameId));
            int ib = ids.indexOf(String.valueOf(b.gameId));
            if (ia < 0 && ib < 0) return 0;
            if (ia < 0) return 1;
            if (ib < 0) return -1;
            return ia - ib;
        });
        return copy;
    }

    private void saveOrder(List<Model.GameForums> list) {
        StringBuilder sb = new StringBuilder();
        for (Model.GameForums g : list) {
            if (sb.length() > 0) sb.append(',');
            sb.append(g.gameId);
        }
        Prefs.set("forum_order", sb.toString());
    }

    public void showOrderDialog() {
        if (CACHE != null) orderDialog(CACHE); else Ui.toast(act, "版块还在载入");
    }

    private void orderDialog(List<Model.GameForums> src) {
        final List<Model.GameForums> list = new ArrayList<>(src);
        final android.app.Dialog dialog = new android.app.Dialog(act);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);

        LinearLayout sheet = Ui.col(act);
        sheet.setBackground(Ui.round(Ui.CARD, 14, act));
        sheet.setPadding(Ui.dp(act, 9), Ui.dp(act, 7), Ui.dp(act, 9), Ui.dp(act, 7));

        TextView title = Ui.bold(act, "游戏排序", 13, Ui.TEXT);
        sheet.addView(title);
        TextView sub = Ui.text(act, "点箭头调整顺序，完成后生效", 9, Ui.SUB);
        sub.setPadding(0, Ui.dp(act, 2), 0, Ui.dp(act, 5));
        sheet.addView(sub);

        final LinearLayout rows = Ui.col(act);
        ScrollView scroll = new ScrollView(act);
        scroll.setVerticalScrollBarEnabled(false);
        scroll.addView(rows);
        int maxBody = Math.max(Ui.dp(act, 60),
                act.getResources().getDisplayMetrics().heightPixels - Ui.dp(act, 118));
        int body = Math.min(maxBody, Math.max(Ui.dp(act, 30), list.size() * Ui.dp(act, 27)));
        sheet.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, body));

        final Runnable[] paintHolder = new Runnable[1];
        Runnable paint = () -> {
            rows.removeAllViews();
            for (int i = 0; i < list.size(); i++) {
                final int idx = i;
                Model.GameForums g = list.get(i);
                LinearLayout row = Ui.row(act);
                row.setGravity(Gravity.CENTER_VERTICAL);
                row.setPadding(Ui.dp(act, 6), 0, Ui.dp(act, 4), 0);
                row.setBackground(Ui.round(i % 2 == 0 ? Ui.CARD2 : Ui.CARD, 8, act));
                TextView name = Ui.text(act, (i + 1) + ". " + g.gameName, 10, Ui.TEXT);
                row.addView(name, Ui.lp(0, Ui.dp(act, 25), 1));
                TextView up = Ui.text(act, "↑", 13, Ui.ACCENT);
                up.setGravity(Gravity.CENTER);
                up.setBackground(Ui.stroke(Ui.CARD, Ui.LINE, 7, act));
                up.setOnClickListener(v -> {
                    if (idx > 0) {
                        list.add(idx - 1, list.remove(idx));
                        saveOrder(list);
                        paintHolder[0].run();
                    }
                });
                row.addView(up, Ui.lp(Ui.dp(act, 27), Ui.dp(act, 23)));
                TextView down = Ui.text(act, "↓", 13, Ui.ACCENT);
                down.setGravity(Gravity.CENTER);
                down.setBackground(Ui.stroke(Ui.CARD, Ui.LINE, 7, act));
                down.setOnClickListener(v -> {
                    if (idx < list.size() - 1) {
                        list.add(idx + 1, list.remove(idx));
                        saveOrder(list);
                        paintHolder[0].run();
                    }
                });
                LinearLayout.LayoutParams dlp = Ui.lp(Ui.dp(act, 27), Ui.dp(act, 23));
                dlp.leftMargin = Ui.dp(act, 3);
                row.addView(down, dlp);
                LinearLayout.LayoutParams rlp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(act, 27));
                rlp.bottomMargin = i == list.size() - 1 ? 0 : Ui.dp(act, 2);
                rows.addView(row, rlp);
            }
        };
        paintHolder[0] = paint;
        paint.run();

        LinearLayout bar = Ui.row(act);
        TextView cancel = Ui.text(act, "取消", 11, Ui.SUB);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 9, act));
        cancel.setOnClickListener(v -> dialog.dismiss());
        LinearLayout.LayoutParams clp = Ui.lp(0, Ui.dp(act, 33), 1);
        clp.rightMargin = Ui.dp(act, 5);
        bar.addView(cancel, clp);
        TextView done = Ui.text(act, "完成", 11, Color.WHITE);
        done.setGravity(Gravity.CENTER);
        done.setBackground(Ui.round(Ui.ACCENT, 9, act));
        done.setOnClickListener(v -> {
            saveOrder(list);
            dialog.dismiss();
            if (CACHE != null) {
                game = null;
                forum = null;
                bindForums(CACHE);
            }
        });
        bar.addView(done, Ui.lp(0, Ui.dp(act, 33), 1));
        LinearLayout.LayoutParams blp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(act, 33));
        blp.topMargin = Ui.dp(act, 6);
        sheet.addView(bar, blp);

        dialog.setContentView(sheet);
        dialog.show();
        android.view.Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(Color.TRANSPARENT));
            win.setGravity(Gravity.CENTER);
            int w = Math.min(Ui.screenWidth(act) - Ui.dp(act, 16), Ui.dp(act, 360));
            win.setLayout(w, android.view.WindowManager.LayoutParams.WRAP_CONTENT);
            win.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            android.view.WindowManager.LayoutParams lp = win.getAttributes();
            lp.dimAmount = 0.55f;
            win.setAttributes(lp);
        }
    }

    private void bindForums(List<Model.GameForums> raw) {
        final List<Model.GameForums> list = ordered(raw);
        LinearLayout grow = Widgets.chipContainer(gameRow);
        grow.removeAllViews();
        if (list.isEmpty()) {
            feed.removeAllViews();
            feed.addView(Widgets.hint(act, "没有可用版块", "刷新", v -> {
                CACHE = null;
                act.showTab(1);
            }));
            return;
        }
        if (game == null) game = list.get(0);
        for (Model.GameForums g : list) {
            int lv = levelOf(g.gameId);
            String label = g.gameName + (lv > 0 ? " Lv" + lv : "");
            TextView chip = Widgets.addChip(grow, act, label, g == game, v -> {
                game = g;
                forum = null;
                bindForums(CACHE == null ? list : CACHE);
            });
            final List<Model.GameForums> cur = list;
            chip.setOnLongClickListener(v -> {
                orderDialog(cur);
                return true;
            });
        }
        updateLevelLabel();
        ensureLevels(raw);
        buildForumChips();
    }

    private int levelOf(int gameId) {
        Integer lv = levelMap == null ? null : levelMap.get(gameId);
        return lv == null ? 0 : lv;
    }

    private void updateLevelLabel() {
        if (levelLabel == null) return;
        if (!Prefs.loggedIn()) {
            levelLabel.setText("我的等级：未登录");
            return;
        }
        if (game == null) {
            levelLabel.setText("我的等级：暂无版块");
            return;
        }
        int lv = levelOf(game.gameId);
        levelLabel.setText("我的等级：" + game.gameName + (lv > 0 ? " Lv" + lv : " 暂无数据"));
    }

    /** 只请求一次 level_exps；返回后刷新所有游戏 chip。 */
    private void ensureLevels(List<Model.GameForums> raw) {
        if (levelMap != null || levelsRequested || !Prefs.loggedIn()) return;
        levelsRequested = true;
        Ui.bg(() -> {
            Map<Integer, Integer> levels = new HashMap<>();
            try {
                Model.User u = Api.selfInfo();
                levels.putAll(u.gameLevels);
            } catch (Exception ignored) {
            }
            final Map<Integer, Integer> got = levels;
            Ui.ui(() -> {
                levelMap = got;
                if (CACHE != null) bindForums(CACHE);
                else bindForums(raw);
            });
        });
    }

    private void buildForumChips() {
        LinearLayout frow = Widgets.chipContainer(forumRow);
        frow.removeAllViews();
        if (game == null) return;
        if (forum == null && !game.forums.isEmpty()) forum = game.forums.get(0);
        for (Model.Forum f : game.forums) {
            Widgets.addChip(frow, act, f.name, f == forum, v -> {
                forum = f;
                buildForumChips();
            });
        }
        updateLevelLabel();
        if (forum != null) load(true);
    }

    @Override
    public void onShow() {
        if (levelMap == null && CACHE != null) ensureLevels(CACHE);
    }

    private void load(boolean reset) {
        if (loading || forum == null) return;
        loading = true;
        if (reset) {
            posts.clear();
            lastId = "";
        }
        final int fid = forum.id;
        final int st = sort;
        final String after = lastId;
        if (reset) {
            feed.removeAllViews();
            feed.addView(Widgets.loading(act, "正在读取帖子…"));
        } else if (moreBtn != null) {
            moreBtn.setText("加载中…");
        }
        Ui.bg(() -> {
            try {
                Model.Page<Model.Post> page = Api.forumPosts(fid, st, after);
                Ui.ui(() -> {
                    loading = false;
                    if (reset) feed.removeAllViews();
                    posts.addAll(page.list);
                    lastId = page.lastId;
                    render(page.last);
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    loading = false;
                    if (reset) {
                        feed.removeAllViews();
                        feed.addView(Widgets.hint(act, "读取失败：" + e.getMessage(), "重试", v -> load(true)));
                    } else if (moreBtn != null) {
                        moreBtn.setText("加载更多");
                    }
                });
            }
        });
    }

    private void render(boolean isLast) {
        feed.removeAllViews();
        if (posts.isEmpty()) {
            feed.addView(Widgets.hint(act, "这个版块暂时没有帖子", "刷新", v -> load(true)));
            return;
        }
        for (Model.Post p : posts) feed.addView(Widgets.postCard(act, p, v -> act.openPost(p.id)));
        if (!isLast && !lastId.isEmpty()) {
            moreBtn = Ui.text(act, "加载更多", 12, Ui.ACCENT);
            moreBtn.setGravity(Gravity.CENTER);
            moreBtn.setPadding(0, Ui.dp(act, 10), 0, Ui.dp(act, 10));
            moreBtn.setOnClickListener(v -> load(false));
            feed.addView(moreBtn);
        } else {
            TextView end = Ui.text(act, "已经到底啦", 10, Ui.SUB);
            end.setGravity(Gravity.CENTER);
            end.setPadding(0, Ui.dp(act, 8), 0, 0);
            feed.addView(end);
        }
    }
}
