package com.miyoushe.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Dialog;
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

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.json.JSONObject;

/**
 * Venus 签到页：9 个社区版块 + 7 个游戏，可勾选任意部分后一键执行。
 * 签到判定与 Venus v0.0.12 的 BBSDaily / BBSGameDaily 对齐，旧「签到中心」已移除。
 */
public class VenusTaskActivity extends Activity {
    private static final int BBS = 0;
    private static final int GAME = 1;

    private final List<Task> tasks = new ArrayList<>();
    private LinearLayout taskBox;
    private TextView summary;
    private TextView runBtn;
    private TextView log;
    private boolean running;
    private boolean querying;
    private boolean venus;
    private boolean wasLogged;
    /** 极验 API2 换到的 x-rpc-challenge / x-rpc-validate / x-rpc-seccode。 */
    private volatile Map<String, String> geetestHeaders;
    private boolean geetestShowing;
    private boolean geetestRetried;
    private Dialog geetestDialog;

    private static final class Task {
        int type;
        String title;
        String sub;
        VenusDaily.Forum forum;
        VenusDaily.Game game;
        boolean checked = true;
        TextView checkView;
        TextView statusView;
        String status = "待执行";
    }

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        venus = getIntent().getBooleanExtra("venus", true);
        Auth.setVenus(venus);
        wasLogged = VenusAuth.loggedIn();

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        LinearLayout top = Widgets.topBar(this, "签到", null, null);
        top.setGravity(Gravity.CENTER_VERTICAL);
        ImageView doneIcon = Icons.view(this, R.drawable.ic_check, 14, 0);
        doneIcon.setContentDescription("查看当前已完成任务");
        doneIcon.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 7, this));
        doneIcon.setPadding(Ui.dp(this, 6), 0, Ui.dp(this, 6), 0);
        doneIcon.setOnClickListener(v -> queryStatus(false));
        top.addView(doneIcon, Ui.lp(Ui.dp(this, 34), Ui.dp(this, 28)));
        TextView pendingAction = Ui.text(this, "未完成", 10, Ui.GOLD);
        pendingAction.setGravity(Gravity.CENTER);
        pendingAction.setPadding(Ui.dp(this, 5), 0, Ui.dp(this, 5), 0);
        pendingAction.setContentDescription("一键执行未完成项");
        pendingAction.setOnClickListener(v -> queryStatus(true));
        top.addView(pendingAction, Ui.lp(Ui.dp(this, 46), Ui.dp(this, 28)));
        TextView verify = Ui.text(this, "验证", 11, Ui.ACCENT);
        verify.setGravity(Gravity.CENTER);
        verify.setPadding(Ui.dp(this, 6), 0, 0, 0);
        verify.setOnClickListener(v -> verifyDialog());
        top.addView(verify, Ui.lp(Ui.dp(this, 36), Ui.dp(this, 28)));
        root.addView(top);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 10));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        if (!VenusAuth.loggedIn()) {
            content.addView(Widgets.hint(this, "需要先登录签到工具账号", "去登录", v -> login()));
            setContentView(root);
            return;
        }

        TextView note = Ui.text(this, "按签到工具内置规则：社区 9 版块 + 游戏 7 项，可只选需要的。", 9, Ui.SUB);
        note.setPadding(0, 0, 0, Ui.dp(this, 5));
        content.addView(note);

        buildTasks();
        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 2), Ui.dp(this, 6));
        summary = Ui.text(this, "", 10, Ui.SUB);
        bar.addView(summary, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView all = Ui.text(this, "全选", 10, Ui.ACCENT);
        all.setPadding(Ui.dp(this, 7), Ui.dp(this, 3), Ui.dp(this, 7), Ui.dp(this, 3));
        all.setOnClickListener(v -> selectAll(true));
        bar.addView(all);
        TextView none = Ui.text(this, "清空", 10, Ui.SUB);
        none.setPadding(Ui.dp(this, 7), Ui.dp(this, 3), 0, Ui.dp(this, 3));
        none.setOnClickListener(v -> selectAll(false));
        bar.addView(none);
        content.addView(bar);

        taskBox = Ui.col(this);
        content.addView(taskBox);
        renderTasks();

        content.addView(Widgets.section(this, "运行日志", null, null));
        log = Ui.text(this, "勾选任务后点底部「执行选中」。遇到极验可点右上角「验证」。", 9, Ui.SUB);
        log.setLineSpacing(0, 1.3f);
        content.addView(log);

        LinearLayout footer = Ui.row(this);
        footer.setBackgroundColor(Ui.CARD2);
        footer.setPadding(Ui.dp(this, 10), Ui.dp(this, 6), Ui.dp(this, 10), Ui.dp(this, 6));
        runBtn = Ui.text(this, "执行选中", 11, Ui.ACCENT);
        runBtn.setGravity(Gravity.CENTER);
        runBtn.setBackground(Ui.stroke(Ui.CARD2, Ui.ACCENT, 9, this));
        runBtn.setOnClickListener(v -> runSelected());
        footer.addView(runBtn, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38)));
        root.addView(footer, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 50)));
        setContentView(root);

        updateSummary();
        if (Build.VERSION.SDK_INT >= 19) immersive();
    }

    private void buildTasks() {
        tasks.clear();
        for (VenusDaily.Forum f : VenusDaily.FORUMS) {
            Task t = new Task();
            t.type = BBS;
            t.title = f.label;
            t.sub = "米游社社区签到 · gid " + f.gid;
            t.forum = f;
            tasks.add(t);
        }
        for (VenusDaily.Game g : VenusDaily.GAMES) {
            Task t = new Task();
            t.type = GAME;
            t.title = g.name;
            t.sub = "游戏签到 · " + g.biz;
            t.game = g;
            tasks.add(t);
        }
    }

    private void renderTasks() {
        taskBox.removeAllViews();
        int lastType = -1;
        for (Task t : tasks) {
            if (t.type != lastType) {
                lastType = t.type;
                taskBox.addView(Widgets.section(this, t.type == BBS
                        ? "社区版块（" + VenusDaily.FORUMS.length + "）"
                        : "游戏签到（" + VenusDaily.GAMES.length + "）", null, null));
            }
            taskBox.addView(taskRow(t));
        }
    }

    private View taskRow(Task t) {
        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setBackground(Ui.round(Ui.CARD, 10, this));
        row.setPadding(Ui.dp(this, 8), Ui.dp(this, 5), Ui.dp(this, 8), Ui.dp(this, 5));
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40));
        lp.bottomMargin = Ui.dp(this, 3);
        row.setLayoutParams(lp);

        t.checkView = Ui.text(this, "", 15, Ui.ACCENT);
        Icons.left(t.checkView, R.drawable.ic_check_off, 10, 0);
        t.checkView.setPadding(0, 0, Ui.dp(this, 5), 0);
        row.addView(t.checkView);

        LinearLayout text = Ui.col(this);
        text.addView(Ui.bold(this, t.title, 11, Ui.TEXT));
        TextView sub = Ui.text(this, t.sub, 8, Ui.SUB);
        sub.setMaxLines(1);
        text.addView(sub);
        row.addView(text, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        t.statusView = Ui.text(this, t.status, 9, Ui.SUB);
        t.statusView.setMaxLines(1);
        row.addView(t.statusView);
        row.setOnClickListener(v -> {
            if (running) return;
            t.checked = !t.checked;
            Icons.left(t.checkView, t.checked ? R.drawable.ic_check : R.drawable.ic_check_off, 10, 0);
            updateSummary();
        });
        return row;
    }

    private void selectAll(boolean all) {
        if (running) return;
        for (Task t : tasks) {
            t.checked = all;
            Icons.left(t.checkView, all ? R.drawable.ic_check : R.drawable.ic_check_off, 10, 0);
        }
        updateSummary();
    }

    private void updateSummary() {
        int n = 0;
        for (Task t : tasks) if (t.checked) n++;
        if (summary != null) summary.setText("已选 " + n + " / " + tasks.size());
        if (runBtn != null) {
            runBtn.setText("执行选中（" + n + "）");
            runBtn.setTextColor(n == 0 ? Ui.SUB : Ui.ACCENT);
        }
    }


    /** 右上角勾选：查询今日社区/游戏状态，结果不写入签到，只展示。 */
    private void queryStatus(boolean runPending) {
        if (running || querying) return;
        if (!VenusAuth.loggedIn()) {
            login();
            return;
        }
        querying = true;
        append("正在查询今日签到状态…");
        Ui.bg(() -> {
            Map<Integer, String> forums = null;
            Map<String, String> games = null;
            String forumError = null;
            String gameError = null;
            try {
                forums = VenusDaily.forumStatuses();
            } catch (Exception e) {
                forumError = shortMsg(e.getMessage());
            }
            try {
                games = VenusDaily.gameStatuses();
            } catch (Exception e) {
                gameError = shortMsg(e.getMessage());
            }
            final Map<Integer, String> fForums = forums;
            final Map<String, String> fGames = games;
            final String fForumError = forumError;
            final String fGameError = gameError;
            Ui.ui(() -> {
                querying = false;
                applyLiveStatuses(fForums, fGames, fForumError, fGameError);
                int done = 0, pending = 0;
                for (Task t : tasks) {
                    if ("已完成".equals(t.status)) done++;
                    else if (isPendingStatus(t.status)) pending++;
                }
                append("查询完成：已完成 " + done + " / " + tasks.size() + "，未完成 " + pending);
                if (runPending) startPending();
                else showStatusDialog();
            });
        });
    }

    private void applyLiveStatuses(Map<Integer, String> forums, Map<String, String> games,
                                   String forumError, String gameError) {
        for (Task t : tasks) {
            String s = null;
            if (t.type == BBS && forums != null) s = forums.get(t.forum.gid);
            if (t.type == GAME && games != null) s = games.get(t.game.name);
            if (s == null) s = "查询失败";
            t.status = s;
            if (t.statusView != null) {
                t.statusView.setText(s);
                t.statusView.setTextColor(liveColor(s));
            }
        }
        if (forums == null && forumError != null) append("社区查询失败：" + forumError);
        if (games == null && gameError != null) append("游戏查询失败：" + gameError);
    }

    private static int liveColor(String s) {
        if (s == null) return Ui.SUB;
        if ("已完成".equals(s)) return Ui.GREEN;
        if (s.startsWith("未完成") || s.equals("需验证")) return Ui.GOLD;
        if (s.equals("未绑定")) return Ui.SUB;
        return Ui.RED;
    }

    private static boolean isPendingStatus(String s) {
        return s != null && (s.startsWith("未完成") || s.equals("需验证"));
    }

    private void startPending() {
        int n = 0;
        for (Task t : tasks) {
            boolean pending = isPendingStatus(t.status);
            t.checked = pending;
            if (t.checkView != null) {
                Icons.left(t.checkView, pending ? R.drawable.ic_check : R.drawable.ic_check_off, 10, 0);
            }
            if (pending) n++;
        }
        updateSummary();
        if (n == 0) {
            Ui.toast(this, "今日没有未完成项");
            showStatusDialog();
            return;
        }
        append("一键执行未完成：" + n + " 项");
        runSelected();
    }

    private void showStatusDialog() {
        final Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE);
        LinearLayout panel = Ui.col(this);
        panel.setBackground(Ui.round(Ui.CARD, 14, this));
        panel.setPadding(Ui.dp(this, 10), Ui.dp(this, 9), Ui.dp(this, 10), Ui.dp(this, 8));
        int done = 0, pending = 0;
        for (Task t : tasks) {
            if ("已完成".equals(t.status)) done++;
            else if (isPendingStatus(t.status)) pending++;
        }
        panel.addView(Ui.bold(this, "今日签到状态", 13, Ui.TEXT));
        TextView sum = Ui.text(this, "已完成 " + done + " / " + tasks.size()
                + " · 未完成 " + pending, 9, Ui.SUB);
        sum.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 5));
        panel.addView(sum);

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout list = Ui.col(this);
        int last = -1;
        for (Task t : tasks) {
            if (t.type != last) {
                last = t.type;
                TextView group = Ui.bold(this, t.type == BBS ? "社区版块" : "游戏签到", 10, Ui.SUB);
                group.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 2));
                list.addView(group);
            }
            LinearLayout row = Ui.row(this);
            row.setGravity(Gravity.CENTER_VERTICAL);
            row.setPadding(0, Ui.dp(this, 3), 0, Ui.dp(this, 3));
            TextView name = Ui.text(this, t.title, 10, Ui.TEXT);
            row.addView(name, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            TextView state = Ui.text(this, t.status, 9, liveColor(t.status));
            row.addView(state);
            list.addView(row);
        }
        scroll.addView(list);
        panel.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 176)));

        LinearLayout actions = Ui.row(this);
        actions.setPadding(0, Ui.dp(this, 8), 0, 0);
        TextView close = Ui.text(this, "关闭", 11, Ui.SUB);
        close.setGravity(Gravity.CENTER);
        close.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 8, this));
        close.setOnClickListener(v -> dialog.dismiss());
        actions.addView(close, Ui.lp(0, Ui.dp(this, 34), 1));
        if (pending > 0) {
            TextView go = Ui.text(this, "执行未完成（" + pending + "）", 10, Ui.ACCENT);
            go.setGravity(Gravity.CENTER);
            go.setBackground(Ui.stroke(Ui.CARD2, Ui.ACCENT, 8, this));
            go.setOnClickListener(v -> {
                dialog.dismiss();
                startPending();
            });
            LinearLayout.LayoutParams glp = Ui.lp(0, Ui.dp(this, 34), 1);
            glp.leftMargin = Ui.dp(this, 6);
            actions.addView(go, glp);
        }
        panel.addView(actions);
        dialog.setContentView(panel);
        dialog.show();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setLayout(Ui.dp(this, 224), WindowManager.LayoutParams.WRAP_CONTENT);
        }
    }

    private void runSelected() {
        if (running || querying) return;
        List<Task> selected = new ArrayList<>();
        for (Task t : tasks) if (t.checked) selected.add(t);
        if (selected.isEmpty()) {
            Ui.toast(this, "请先勾选任务");
            return;
        }
        running = true;
        if (log != null) log.setText("");
        runBtn.setText("执行中…");
        runBtn.setTextColor(Ui.SUB);
        setAllEnabled(false);
        append("开始执行：" + selected.size() + " 项");

        Ui.bg(() -> {
            boolean hasBbs = false;
            for (Task t : selected) if (t.type == BBS) hasBbs = true;

            Boolean bbsDone = null;
            String bbsProblem = null;
            if (hasBbs) {
                try {
                    bbsDone = VenusDaily.bbsState(geetestHeaders).completed;
                } catch (Api.ApiException e) {
                    if (e.code == 1034) bbsProblem = "需极验";
                    else if (e.code == -100) bbsProblem = "登录失效";
                    else bbsProblem = "失败：" + shortMsg(e.getMessage());
                } catch (Exception e) {
                    bbsProblem = "失败：" + shortMsg(e.getMessage());
                }
            }

            int success = 0, problem = 0, verify = 0;
            for (int i = 0; i < selected.size(); i++) {
                Task t = selected.get(i);
                setStatus(t, "运行中…", Ui.GOLD);
                String result;
                if (t.type == BBS) {
                    if (bbsProblem != null) result = bbsProblem;
                    else result = VenusDaily.signForum(t.forum, bbsDone != null && bbsDone, geetestHeaders);
                } else {
                    result = VenusDaily.signGame(t.game, geetestHeaders);
                }

                int color;
                if (VenusDaily.needsVerify(result)) {
                    verify++;
                    color = Ui.GOLD;
                } else if (VenusDaily.isBad(result)) {
                    problem++;
                    color = Ui.RED;
                } else {
                    success++;
                    color = Ui.GREEN;
                }
                setStatus(t, result, color);
                append(t.title + "：" + result);
                if (i < selected.size() - 1) sleep(t.type == BBS ? 1200 : 800);
            }
            final int okCount = success, failCount = problem, verifyCount = verify;
            Ui.ui(() -> {
                running = false;
                setAllEnabled(true);
                runBtn.setTextColor(Ui.ACCENT);
                updateSummary();
                append("完成：成功 " + okCount + "，需处理 " + failCount
                        + (verifyCount > 0 ? "，需极验 " + verifyCount : ""));
                CheckInHistory.add(log == null ? "" : log.getText().toString(),
                        okCount, failCount, verifyCount);
                if (verifyCount > 0) showGeetest(!geetestRetried);
            });
        });
    }

    private void setStatus(Task t, String text, int color) {
        t.status = text;
        Ui.ui(() -> {
            if (t.statusView != null) {
                t.statusView.setText(text);
                t.statusView.setTextColor(color);
            }
        });
    }

    private void setAllEnabled(boolean enabled) {
        for (Task t : tasks) {
            if (t.checkView != null) t.checkView.setAlpha(enabled ? 1f : 0.5f);
        }
    }

    private void append(String s) {
        Ui.ui(() -> {
            if (log == null) return;
            log.setText(log.getText() + "\n" + s);
        });
    }

    /** 右上角「验证」：直接拉起内置极验 GT3 窗口。 */
    private void verifyDialog() {
        showGeetest(false);
    }

    /**
     * API1 取 gt/challenge，弹 WebView 极验；用户完成后 API2 换签到凭证。
     * retry=true 时验证成功后自动重跑当前勾选任务。
     */
    private void showGeetest(boolean retry) {
        if (geetestShowing || running) {
            if (running) Ui.toast(this, "签到执行中，稍后再验证");
            return;
        }
        if (!VenusAuth.loggedIn()) {
            Ui.toast(this, "请先登录签到工具账号");
            return;
        }
        geetestShowing = true;
        append("正在获取极验参数…");
        Ui.bg(() -> {
            String gt = null, challenge = null;
            boolean newCaptcha = true;
            String fail = null;
            try {
                Auth.bindVenus(true);
                Http.Resp r = Api.geetestChallenge();
                if (r.code != 0 || r.data == null) {
                    fail = "极验参数失败：" + shortMsg(r.msg);
                } else {
                    gt = r.data.optString("gt", "");
                    challenge = r.data.optString("challenge", "");
                    newCaptcha = r.data.optInt("new_captcha", 1) != 0;
                    if (gt.isEmpty() || challenge.isEmpty()) fail = "极验参数为空";
                }
            } catch (Exception e) {
                fail = "极验参数异常：" + shortMsg(e.getMessage());
            } finally {
                Auth.unbind();
            }
            final String fgt = gt, fchallenge = challenge, ffail = fail;
            final boolean fnew = newCaptcha;
            Ui.ui(() -> {
                if (ffail != null) {
                    geetestShowing = false;
                    append(ffail);
                    Ui.toast(this, ffail);
                    verifyOfficialDialog();
                    return;
                }
                geetestDialog = GeetestDialog.show(this, fgt, fchallenge, fnew, validateJson -> {
                    geetestShowing = false;
                    geetestDialog = null;
                    if (validateJson == null) {
                        append("已取消极验验证");
                        return;
                    }
                    finishGeetest(fchallenge, validateJson, retry);
                });
                if (geetestDialog == null) {
                    geetestShowing = false;
                    Ui.toast(this, "无法打开验证窗口");
                    verifyOfficialDialog();
                } else {
                    append("已打开极验窗口");
                }
            });
        });
    }

    /** API2 校验 validate，成功后保存三件套并重跑签到。 */
    private void finishGeetest(String api1Challenge, String validateJson, boolean retry) {
        Ui.bg(() -> {
            String validate = "";
            String challenge = api1Challenge;
            String fail = null;
            Map<String, String> headers = null;
            try {
                JSONObject v = new JSONObject(validateJson);
                validate = v.optString("geetest_validate", "");
                challenge = v.optString("geetest_challenge", api1Challenge);
                if (validate.isEmpty() || challenge.isEmpty()) fail = "验证结果不完整";
                if (fail == null) {
                    Auth.bindVenus(true);
                    Http.Resp r = Api.geetestVerify(challenge, validate);
                    String newChallenge = r.data == null ? "" : r.data.optString("challenge", "");
                    if (r.code != 0 || newChallenge.isEmpty()) {
                        fail = "极验校验失败：" + shortMsg(r.msg);
                    } else {
                        headers = new HashMap<>();
                        headers.put("x-rpc-challenge", newChallenge);
                        headers.put("x-rpc-validate", validate);
                        headers.put("x-rpc-seccode", validate + "|jordan");
                    }
                }
            } catch (Exception e) {
                fail = "极验校验异常：" + shortMsg(e.getMessage());
            } finally {
                Auth.unbind();
            }
            final String ffail = fail;
            final Map<String, String> fheaders = headers;
            Ui.ui(() -> {
                if (ffail != null) {
                    append(ffail);
                    Ui.toast(this, ffail);
                    return;
                }
                geetestHeaders = fheaders;
                geetestRetried = true;
                append("极验通过，凭证已就绪");
                Ui.toast(this, "验证通过");
                if (retry) {
                    append("自动重新执行签到…");
                    runSelected();
                }
            });
        });
    }

    /** 内置窗口不可用时保留官方网页兜底。 */
    private void verifyOfficialDialog() {
        String[] names = {"米游社社区", "原神", "绝区零", "未定事件簿"};
        String[] urls = {
                "https://www.miyoushe.com/",
                "https://webstatic.mihoyo.com/bbs/event/signin-ys/index.html?bbs_auth_required=true&act_id=e202311201442471&bbs_presentation_style=fullscreen",
                "https://act.miyoushe.com/bbs/event/signin/zzz/index.html?bbs_auth_required=true&act_id=e202406242138391&bbs_presentation_style=fullscreen",
                "https://webstatic.mihoyo.com/bbs/event/signin/nxx/index.html?bbs_auth_required=true&act_id=e202202251749321&bbs_presentation_style=fullscreen"
        };
        Lang.builder(this).setTitle("官方验证页")
                .setItems(names, (d, which) -> {
                    Intent i = new Intent(this, WebActivity.class);
                    i.putExtra("url", urls[which]);
                    i.putExtra("title", "官方验证 · " + names[which]);
                    startActivity(i);
                })
                .setNegativeButton("关闭", null).show();
    }

    private void login() {
        startActivity(new Intent(this, VenusLoginActivity.class));
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException ignored) {
        }
    }

    private static String shortMsg(String s) {
        if (s == null || s.isEmpty()) return "接口错误";
        return s.length() > 32 ? s.substring(0, 32) : s;
    }

    private void immersive() {
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    @Override
    protected void onDestroy() {
        if (geetestDialog != null) {
            try { geetestDialog.dismiss(); } catch (Exception ignored) {}
            geetestDialog = null;
        }
        super.onDestroy();
    }

    @Override
    protected void onResume() {
        super.onResume();
        Auth.setVenus(venus);
        if (VenusAuth.loggedIn() != wasLogged) {
            recreate();
            return;
        }
        if (Build.VERSION.SDK_INT >= 19) immersive();
    }
}
