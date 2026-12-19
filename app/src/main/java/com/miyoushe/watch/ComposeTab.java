package com.miyoushe.watch;

import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.text.Editable;
import android.text.InputType;
import android.text.Spannable;
import android.text.Spanned;
import android.text.style.ForegroundColorSpan;
import android.text.style.RelativeSizeSpan;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 发帖：富文本（加粗/斜体/颜色/字号）、图片上传、视频链接、官方网页发帖入口。 */
public class ComposeTab extends BaseTab {
    private EditText title;
    private EditText body;
    private TextView forumLabel;
    private TextView attachLabel;
    private TextView status;
    private List<Model.GameForums> forums;
    private Model.Forum forum;
    private final List<String> images = new ArrayList<>();
    private String videoUrl = "";
    private boolean busy;

    public ComposeTab(MainActivity a) {
        super(a);
    }

    @Override
    protected void onCreate() {
        ScrollView scroll = new ScrollView(act);
        scroll.setFillViewport(true);
        LinearLayout content = Ui.col(act);
        content.setPadding(Ui.dp(act, 10), 0, Ui.dp(act, 10), Ui.dp(act, 14));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        if (!Prefs.loggedIn()) {
            content.addView(Widgets.hint(act, "发帖需要米游社登录态", "立即登录", v -> act.openLogin()));
        }

        forumLabel = Ui.text(act, "选择版块（必选）", 12, Ui.ACCENT);
        forumLabel.setSingleLine(true);
        forumLabel.setEllipsize(android.text.TextUtils.TruncateAt.END);
        forumLabel.setPadding(Ui.dp(act, 10), Ui.dp(act, 9), Ui.dp(act, 10), Ui.dp(act, 9));
        forumLabel.setBackground(Ui.stroke(Ui.CARD, Ui.LINE, 10, act));
        forumLabel.setOnClickListener(v -> chooseForum());
        content.addView(forumLabel, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(act, 38)));
        content.addView(gap(6));

        title = new EditText(act);
        title.setHint("标题（必填，30 字以内）");
        Ui.textSize(title, 13);
        title.setTextColor(Ui.TEXT);
        title.setHintTextColor(Ui.SUB);
        title.setSingleLine(true);
        title.setBackground(Ui.round(Ui.CARD, 10, act));
        title.setPadding(Ui.dp(act, 9), Ui.dp(act, 7), Ui.dp(act, 9), Ui.dp(act, 7));
        content.addView(title, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(act, 40)));
        content.addView(gap(6));

        body = new EditText(act);
        body.setHint("正文（可选中文字后加粗、改色、改字号）");
        Ui.textSize(body, 12);
        body.setTextColor(Ui.TEXT);
        body.setHintTextColor(Ui.SUB);
        body.setGravity(Gravity.TOP | Gravity.START);
        body.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        body.setBackground(Ui.round(Ui.CARD, 10, act));
        body.setPadding(Ui.dp(act, 9), Ui.dp(act, 8), Ui.dp(act, 9), Ui.dp(act, 8));
        body.setMinLines(5);
        content.addView(body, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(act, 130)));

        LinearLayout tools = Ui.row(act);
        tools.setPadding(0, Ui.dp(act, 6), 0, 0);
        tools.addView(tool("B", v -> applyBold()), weight(act));
        tools.addView(tool("I", v -> applyItalic()), weight(act));
        tools.addView(tool("色", v -> chooseColor()), weight(act));
        tools.addView(tool("Aa", v -> chooseSize()), weight(act));
        tools.addView(tool("清", v -> body.setText("")), weight(act));
        content.addView(tools);

        LinearLayout tools2 = Ui.row(act);
        tools2.setPadding(0, Ui.dp(act, 6), 0, 0);
        tools2.addView(tool("＋图片", v -> addImage()), weight(act));
        tools2.addView(tool("图片链", v -> addImageUrl()), weight(act));
        content.addView(tools2);

        attachLabel = Ui.text(act, "附件：无", 10, Ui.SUB);
        attachLabel.setPadding(0, Ui.dp(act, 6), 0, 0);
        content.addView(attachLabel);

        View publish = Widgets.bigButton(act, "发布帖子", Ui.ACCENT, v -> publish());
        LinearLayout.LayoutParams plp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(act, 42));
        plp.topMargin = Ui.dp(act, 10);
        content.addView(publish, plp);

        status = Ui.text(act, "", 10, Ui.SUB);
        status.setPadding(0, Ui.dp(act, 6), 0, 0);
        content.addView(status);

        TextView official = Ui.text(act, "官方网页发帖（备用）", 10, Ui.SUB);
        official.setPadding(0, Ui.dp(act, 8), 0, 0);
        official.setOnClickListener(v -> openOfficialPublish());
        content.addView(official);

        content.addView(gap(6));
        TextView tip = Ui.text(act, "原生发帖支持文字与图片；图片会先上传到米游社图床。失败时会显示服务端返回的具体原因。", 10, Ui.SUB);
        content.addView(tip);

        loadForums();
    }

    private View gap(int dp) {
        View v = new View(act);
        v.setLayoutParams(Ui.lp(1, Ui.dp(act, dp)));
        return v;
    }

    private LinearLayout.LayoutParams weight(android.content.Context c) {
        return Ui.lp(0, Ui.dp(act, 32), 1);
    }

    private TextView tool(String label, View.OnClickListener l) {
        TextView t = Ui.text(act, label, 12, Ui.TEXT);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 9, act));
        t.setOnClickListener(l);
        return t;
    }

    private void loadForums() {
        Ui.bg(() -> {
            try {
                List<Model.GameForums> list = ForumTab.CACHE != null ? ForumTab.CACHE : Api.forums();
                ForumTab.CACHE = list;
                Ui.ui(() -> {
                    forums = list;
                    if (forum == null) {
                        int last = Prefs.getInt("compose_forum_id", 0);
                        if (last > 0) {
                            for (Model.GameForums g : list) {
                                for (Model.Forum f : g.forums) {
                                    if (f.id == last) forum = f;
                                }
                            }
                        }
                    }
                    updateForumLabel();
                });
            } catch (Exception ignored) {
            }
        });
    }

    private void updateForumLabel() {
        if (forum == null) {
            forumLabel.setText("选择版块（必选）");
            return;
        }
        String game = Api.gameName(forum.gameId);
        forumLabel.setText("版块：" + game + " · " + forum.name);
    }

    private void chooseForum() {
        if (forums == null || forums.isEmpty()) {
            Ui.toast(act, "版块还在加载，请稍候");
            loadForums();
            return;
        }
        final List<Model.GameForums> list = forums;
        String[] games = new String[list.size()];
        for (int i = 0; i < list.size(); i++) games[i] = list.get(i).gameName;
        Lang.builder(act)
                .setTitle("选择游戏")
                .setItems(games, (d, which) -> chooseForumOf(list.get(which)))
                .setNegativeButton("取消", null)
                .show();
    }

    private void chooseForumOf(Model.GameForums g) {
        if (g.forums.isEmpty()) return;
        String[] names = new String[g.forums.size()];
        for (int i = 0; i < g.forums.size(); i++) names[i] = g.forums.get(i).name;
        Lang.builder(act)
                .setTitle(g.gameName)
                .setItems(names, (d, which) -> {
                    forum = g.forums.get(which);
                    Prefs.setInt("compose_forum_id", forum.id);
                    updateForumLabel();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void applyBold() {
        int[] r = selection();
        if (r == null) return;
        body.getText().setSpan(new StyleSpan(Typeface.BOLD), r[0], r[1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private void applyItalic() {
        int[] r = selection();
        if (r == null) return;
        body.getText().setSpan(new StyleSpan(Typeface.ITALIC), r[0], r[1], Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
    }

    private void chooseColor() {
        int[] r = selection();
        if (r == null) return;
        List<String> colors = RichText.palette();
        String[] names = {"白色", "金色", "蓝色", "绿色", "粉色"};
        Lang.builder(act)
                .setTitle("文字颜色")
                .setItems(names, (d, which) -> body.getText().setSpan(
                        new ForegroundColorSpan(RichText.color(colors.get(which))), r[0], r[1],
                        Spanned.SPAN_EXCLUSIVE_EXCLUSIVE))
                .show();
    }

    private void chooseSize() {
        int[] r = selection();
        if (r == null) return;
        String[] names = {"小字", "正常", "大字"};
        float[] scales = {0.82f, 1.0f, 1.3f};
        Lang.builder(act)
                .setTitle("字号")
                .setItems(names, (d, which) -> {
                    if (which == 1) return;
                    body.getText().setSpan(new RelativeSizeSpan(scales[which]), r[0], r[1],
                            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                })
                .show();
    }

    private int[] selection() {
        Editable e = body.getText();
        int s = body.getSelectionStart();
        int t = body.getSelectionEnd();
        if (s < 0 || t < 0 || s == t) {
            Ui.toast(act, "请先在正文中选中要设置的文字");
            return null;
        }
        return new int[]{Math.min(s, t), Math.max(s, t)};
    }

    private void addImage() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            act.startActivityForResult(Intent.createChooser(i, "选择图片"), MainActivity.REQ_IMAGE);
        } catch (Exception e) {
            Ui.toast(act, "没有找到图库应用");
        }
    }

    public void onImagePicked(Uri uri) {
        if (busy) return;
        busy = true;
        status.setText("正在上传图片…");
        Ui.bg(() -> {
            try {
                File f = copyToCache(uri);
                String url = Api.uploadImage(f);
                Ui.ui(() -> {
                    busy = false;
                    images.add(url);
                    updateAttach();
                    status.setText("图片已上传：" + url);
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    busy = false;
                    status.setText("上传失败：" + e.getMessage() + "（可用「图片链」或官方网页发帖）");
                });
            }
        });
    }

    private File copyToCache(Uri uri) throws Exception {
        InputStream is = act.getContentResolver().openInputStream(uri);
        File f = new File(act.getCacheDir(), "upload_" + System.currentTimeMillis() + ".jpg");
        FileOutputStream fos = new FileOutputStream(f);
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) fos.write(buf, 0, n);
        is.close();
        fos.close();
        return f;
    }

    private void addImageUrl() {
        EditText input = new EditText(act);
        input.setHint("https://… 图片直链");
        Ui.textSize(input, 12);
        Lang.builder(act)
                .setTitle("图片直链")
                .setView(input)
                .setPositiveButton("转存并添加", (d, w) -> {
                    String url = input.getText().toString().trim();
                    if (url.isEmpty()) return;
                    status.setText("正在转存到米游社图床…");
                    Ui.bg(() -> {
                        try {
                            String out = Api.fetchImageUrl(url);
                            Ui.ui(() -> {
                                images.add(out);
                                updateAttach();
                                status.setText("已添加图片");
                            });
                        } catch (Exception e) {
                            Ui.ui(() -> {
                                images.add(url);
                                updateAttach();
                                status.setText("转存失败，已按原链接添加：" + e.getMessage());
                            });
                        }
                    });
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void addVideo() {
        EditText input = new EditText(act);
        input.setHint("https://… 视频直链");
        Ui.textSize(input, 12);
        Lang.builder(act)
                .setTitle("视频链接")
                .setMessage("原生发帖只支持文字内嵌视频链接；本地上传视频请用右上角官方网页编辑器。")
                .setView(input)
                .setPositiveButton("添加", (d, w) -> {
                    videoUrl = input.getText().toString().trim();
                    updateAttach();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void updateAttach() {
        StringBuilder sb = new StringBuilder("附件：");
        if (images.isEmpty() && videoUrl.isEmpty()) sb.append("无");
        else {
            if (!images.isEmpty()) sb.append(images.size()).append(" 张图片");
            if (!videoUrl.isEmpty()) sb.append(images.isEmpty() ? "" : "，").append("1 个视频链接");
        }
        attachLabel.setText(sb.toString());
    }

    private void publish() {
        if (!Prefs.loggedIn()) {
            act.openLogin();
            return;
        }
        if (forum == null) {
            Ui.toast(act, "请先选择版块");
            return;
        }
        String subject = title.getText().toString().trim();
        Spannable text = body.getText();
        String plain = text.toString().trim();
        if (subject.isEmpty()) {
            Ui.toast(act, "标题不能为空");
            return;
        }
        if (plain.isEmpty() && images.isEmpty()) {
            Ui.toast(act, "正文不能为空");
            return;
        }
        if (subject.length() > 30) {
            Ui.toast(act, "标题请控制在 30 字以内");
            return;
        }
        busy = true;
        status.setText("正在发布…");
        final Model.Forum f = forum;
        final List<String> imgs = new ArrayList<>(images);
        String html = RichText.toHtml(text);
        if (!plain.endsWith("\n")) html = html.replace("</p>", "<br/></p>");
        if (!videoUrl.isEmpty()) {
            html = html + "<p>视频：" + RichText.escape(videoUrl) + "</p>";
        }
        final String finalHtml = html;
        final String delta = RichText.toDeltaArray(text);
        Ui.bg(() -> {
            try {
                JSONObject post = new JSONObject();
                post.put("postId", "");
                post.put("forumId", String.valueOf(f.id));
                post.put("gameId", String.valueOf(f.gameId));
                post.put("subject", subject);
                post.put("structuredContent", delta);
                post.put("cover", "");
                post.put("topicIdList", new JSONArray());
                post.put("isOriginal", 0);
                post.put("isProfit", false);
                if (!imgs.isEmpty()) {
                    // 官方图片帖 content 只接受 {"imgs":[...]}，多带 describe 会 param err；
                    // structured_content 也是空插入 [{"insert":""}]。
                    post.put("cover", imgs.get(0));
                    JSONObject c = new JSONObject();
                    c.put("imgs", new JSONArray(imgs));
                    post.put("content", c.toString());
                    JSONObject empty = new JSONObject();
                    empty.put("insert", "");
                    JSONArray emptyDelta = new JSONArray();
                    emptyDelta.put(empty);
                    post.put("structuredContent", emptyDelta.toString());
                    post.put("viewType", 2);
                } else {
                    post.put("content", finalHtml);
                    post.put("viewType", 1);
                }
                Http.Resp r = Api.publish(post);
                if (r.code == 1034) {
                    Map<String, String> verify = BbsVerify.solveBlocking(act);
                    if (verify != null) r = Api.publish(post, verify);
                }
                final Http.Resp fr = r;
                Ui.ui(() -> {
                    busy = false;
                    if (fr.ok()) {
                        status.setText("发布成功");
                        Ui.toast(act, "发布成功");
                        title.setText("");
                        body.setText("");
                        images.clear();
                        videoUrl = "";
                        updateAttach();
                        String pid = fr.data == null ? "" : fr.data.optString("post_id", "");
                        if (!pid.isEmpty()) act.openPost(pid);
                    } else {
                        String reason = fr.msg == null || fr.msg.trim().isEmpty()
                                ? "服务端未返回原因，请检查标题/正文格式" : fr.msg;
                        status.setText("发布失败：" + reason + "（" + fr.code + "）");
                    }
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    busy = false;
                    status.setText("发布异常：" + e.getMessage());
                });
            }
        });
    }

    public void openOfficialPublishNow() { openOfficialPublish(); }

    private void openOfficialPublish() {
        if (forum == null) {
            Ui.toast(act, "请先选择版块");
            return;
        }
        String gamePath = "ys";
        switch (forum.gameId) {
            case 1: gamePath = "bh3"; break;
            case 2: gamePath = "ys"; break;
            case 3: gamePath = "bh2"; break;
            case 4: gamePath = "wd"; break;
            case 5: gamePath = "bbs"; break;
            case 6: gamePath = "sr"; break;
            case 8: gamePath = "zzz"; break;
        }
        String url = Http.web() + (Community.enabled() ? Community.composePath() : "/" + gamePath + "/newArticle/") + forum.id + "/1";
        act.openWeb(url, "官方发帖");
    }

    @Override
    public void onShow() {
        if (forumLabel != null) updateForumLabel();
    }
}
