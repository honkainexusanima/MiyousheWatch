package com.miyoushe.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.text.SpannableString;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 氵帖：把预设文本按“---”分隔成多篇，按设定间隔逐篇发布。
 * 第一行是标题，其余行是正文；可随时停止。
 */
public class WaterPostActivity extends Activity {
    /** 遇 1028/-100 的等待：服务端发帖冷却约 60~90 秒。 */
    private static final int RETRY_WAIT = 60000;
    private EditText presets;
    private EditText interval;
    private TextView forumLabel;
    private TextView status;
    private TextView log;
    private List<Model.GameForums> forums;
    private Model.Forum forum;
    private volatile boolean running;
    private volatile boolean stopped;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "氵帖", "停止", v -> stop()));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 16));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        forumLabel = Ui.text(this, "选择版块…", 12, Ui.ACCENT);
        forumLabel.setPadding(Ui.dp(this, 10), Ui.dp(this, 9), Ui.dp(this, 10), Ui.dp(this, 9));
        forumLabel.setBackground(Ui.stroke(Ui.CARD, Ui.LINE, 10, this));
        forumLabel.setOnClickListener(v -> chooseForum());
        content.addView(forumLabel, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38)));
        content.addView(gap(6));

        LinearLayout intervalRow = Ui.row(this);
        intervalRow.addView(Ui.text(this, "发帖间隔（秒）", 11, Ui.SUB), Ui.lp(0, Ui.dp(this, 36), 1));
        interval = new EditText(this);
        interval.setText("45");
        interval.setInputType(InputType.TYPE_CLASS_NUMBER);
        Ui.textSize(interval, 12);
        interval.setSingleLine(true);
        interval.setGravity(Gravity.CENTER);
        interval.setBackground(Ui.round(Ui.CARD, 9, this));
        intervalRow.addView(interval, Ui.lp(Ui.dp(this, 76), Ui.dp(this, 36)));
        content.addView(intervalRow);
        content.addView(gap(6));

        presets = new EditText(this);
        presets.setHint("每篇之间用 --- 分隔；每篇第一行标题，其余正文\n\n示例：\n今天也来星空街市逛逛\n随手一贴\n---\n晚安星布谷地\n明天见");
        Ui.textSize(presets, 11);
        presets.setGravity(Gravity.TOP | Gravity.START);
        presets.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        presets.setBackground(Ui.round(Ui.CARD, 10, this));
        presets.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        presets.setMinLines(8);
        content.addView(presets, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 190)));
        String saved = Prefs.get("water_presets", "");
        if (!saved.isEmpty()) presets.setText(saved);

        View start = Widgets.bigButton(this, "开始按顺序发帖", Ui.ACCENT, v -> start());
        LinearLayout.LayoutParams slp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
        slp.topMargin = Ui.dp(this, 8);
        content.addView(start, slp);

        status = Ui.text(this, "未开始", 10, Ui.SUB);
        status.setPadding(0, Ui.dp(this, 6), 0, 0);
        content.addView(status);
        log = Ui.text(this, "", 10, Ui.TEXT);
        log.setTextIsSelectable(true);
        log.setPadding(0, Ui.dp(this, 4), 0, 0);
        content.addView(log);
        content.addView(Widgets.hint(this, "发帖会真实提交到米游社。请遵守版规，不要高频刷屏；每篇间隔建议 ≥ 30 秒。", null, null));

        setContentView(root);
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
        loadForums();
    }

    private View gap(int dp) {
        View v = new View(this);
        v.setLayoutParams(Ui.lp(1, Ui.dp(this, dp)));
        return v;
    }

    private void loadForums() {
        Ui.bg(() -> {
            try {
                List<Model.GameForums> list = ForumTab.CACHE != null ? ForumTab.CACHE : Api.forums();
                ForumTab.CACHE = list;
                Ui.ui(() -> {
                    forums = list;
                    forum = findForum(950);
                    if (forum == null) forum = findForum(949);
                    if (forum == null && !list.isEmpty() && !list.get(0).forums.isEmpty()) forum = list.get(0).forums.get(0);
                    updateForum();
                });
            } catch (Exception e) {
                Ui.ui(() -> Ui.toast(this, "版块加载失败：" + e.getMessage()));
            }
        });
    }

    private Model.Forum findForum(int id) {
        if (forums == null) return null;
        for (Model.GameForums g : forums) {
            for (Model.Forum f : g.forums) if (f.id == id) return f;
        }
        return null;
    }

    private void updateForum() {
        if (forum == null) {
            forumLabel.setText("选择版块…");
            return;
        }
        forumLabel.setText("版块：" + Api.gameName(forum.gameId) + " · " + forum.name);
    }

    private void chooseForum() {
        if (forums == null || forums.isEmpty()) {
            Ui.toast(this, "版块还在加载，请稍候");
            loadForums();
            return;
        }
        final List<Model.GameForums> list = forums;
        String[] games = new String[list.size()];
        for (int i = 0; i < list.size(); i++) games[i] = list.get(i).gameName;
        Lang.builder(this).setTitle("选择游戏")
                .setItems(games, (d, which) -> chooseForumOf(list.get(which)))
                .setNegativeButton("取消", null).show();
    }

    private void chooseForumOf(Model.GameForums g) {
        if (g.forums.isEmpty()) return;
        String[] names = new String[g.forums.size()];
        for (int i = 0; i < g.forums.size(); i++) names[i] = g.forums.get(i).name;
        Lang.builder(this).setTitle(g.gameName)
                .setItems(names, (d, which) -> {
                    forum = g.forums.get(which);
                    updateForum();
                }).setNegativeButton("取消", null).show();
    }

    private void stop() {
        stopped = true;
        running = false;
        setStatus("已停止", Color.parseColor("#FFB74D"));
    }

    private void setStatus(String text, int color) {
        Ui.ui(() -> {
            status.setText(text);
            status.setTextColor(color);
        });
    }

    private void appendLog(String text) {
        Ui.ui(() -> log.append((log.length() == 0 ? "" : "\n") + text));
    }

    private void start() {
        if (running) {
            Ui.toast(this, "队列正在运行");
            return;
        }
        if (!Prefs.loggedIn()) {
            Ui.toast(this, "请先登录米游社");
            return;
        }
        if (forum == null) {
            Ui.toast(this, "请先选择版块");
            return;
        }
        int delay;
        try {
            delay = Integer.parseInt(interval.getText().toString().trim());
        } catch (Exception e) {
            delay = 75;
        }
        if (delay < 1) delay = 1;
        if (delay > 3600) delay = 3600;
        interval.setText(String.valueOf(delay));
        List<Preset> list = parsePresets(presets.getText().toString());
        if (list.isEmpty()) {
            Ui.toast(this, "请至少写一篇（第一行标题，其余正文）");
            return;
        }
        Prefs.set("water_presets", presets.getText().toString());
        running = true;
        stopped = false;
        log.setText("");
        final int wait = delay;
        final List<Preset> queue = list;
        final Model.Forum target = forum;
        setStatus("队列准备：" + queue.size() + " 篇，间隔 " + wait + " 秒", Ui.ACCENT);
        Ui.bg(() -> {
            int ok = 0;
            int fail = 0;
            for (int i = 0; i < queue.size(); i++) {
                if (!running) break;
                Preset p = queue.get(i);
                appendLog("[" + (i + 1) + "/" + queue.size() + "] 发布：" + p.title);
                try {
                    Http.Resp r = null;
                    // 发帖冷却实测 60~90 秒：1028（操作太频繁）与 -100（通道鉴权失败）都等待后重试。
                    for (int attempt = 0; attempt < 3 && running; attempt++) {
                        if (attempt > 0) {
                            appendLog("  冷却中，等待 " + RETRY_WAIT / 1000 + " 秒后重试（第 " + (attempt + 1) + " 次）");
                            for (int s2 = 0; s2 < RETRY_WAIT / 1000 && running; s2++) {
                                try { Thread.sleep(1000); } catch (InterruptedException e) { break; }
                            }
                        }
                        r = Api.publish(buildPost(target, p));
                        if (r.code == 1034) {
                            appendLog("  需要极验，正在打开验证窗口…");
                            Map<String, String> verify = BbsVerify.solveBlocking(this);
                            if (verify != null) {
                                appendLog("  极验通过，重试发帖");
                                r = Api.publish(buildPost(target, p), verify);
                            }
                        }
                        if (r.code != 1028 && r.code != -100) break;
                    }
                    if (r != null && r.ok()) {
                        ok++;
                        String pid = r.data == null ? "" : r.data.optString("post_id", "");
                        appendLog("  成功" + (pid.isEmpty() ? "" : " · post_id " + pid));
                    } else {
                        fail++;
                        appendLog("  失败：" + (r == null ? "无响应" : r.msg + "（" + r.code + "）"));
                    }
                } catch (Exception e) {
                    fail++;
                    appendLog("  异常：" + e.getMessage());
                }
                if (i < queue.size() - 1 && running) {
                    for (int s = 0; s < wait && running; s++) {
                        try {
                            Thread.sleep(1000);
                        } catch (InterruptedException e) {
                            break;
                        }
                    }
                }
            }
            running = false;
            final int done = ok;
            final int bad = fail;
            Ui.ui(() -> {
                setStatus("完成：成功 " + done + " 篇，失败 " + bad + " 篇", bad == 0 ? Ui.ACCENT : Color.parseColor("#FFB74D"));
                Ui.toast(this, "氵帖完成：成功 " + done + "，失败 " + bad);
            });
        });
    }

    private List<Preset> parsePresets(String raw) {
        List<Preset> out = new ArrayList<>();
        if (raw == null) return out;
        String[] blocks = raw.split("\\n\\s*---+\\s*\\n");
        for (String block : blocks) {
            String text = block.trim();
            if (text.isEmpty()) continue;
            String[] lines = text.split("\\n", 2);
            String title = lines[0].trim();
            String body = lines.length > 1 ? lines[1].trim() : "";
            if (title.isEmpty()) continue;
            if (title.length() > 60) title = title.substring(0, 60);
            if (body.isEmpty()) body = title;
            out.add(new Preset(title, body));
        }
        return out;
    }

    private JSONObject buildPost(Model.Forum f, Preset p) throws Exception {
        JSONObject body = new JSONObject();
        body.put("post_id", "");
        body.put("forum_id", f.id);
        body.put("f_forum_id", f.id);
        body.put("game_id", f.gameId);
        body.put("subject", p.title);
        SpannableString text = new SpannableString(p.body);
        body.put("structured_content", RichText.toDeltaArray(text));
        body.put("cover", "");
        body.put("topics", new JSONArray());
        body.put("is_original", 0);
        body.put("is_profit", false);
        body.put("user_ai_content_choice", "USER_AI_CONTENT_CHOICE_NOT_AI");
        body.put("content", "<p>" + RichText.escape(p.body).replace("\n", "<br/>") + "</p>");
        body.put("view_type", 1);
        return body;
    }

    private static final class Preset {
        final String title;
        final String body;

        Preset(String title, String body) {
            this.title = title;
            this.body = body;
        }
    }

    @Override
    protected void onPause() {
        if (presets != null) Prefs.set("water_presets", presets.getText().toString());
        super.onPause();
    }
}
