package com.miyoushe.watch;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Html;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.TextUtils;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.text.style.URLSpan;
import android.text.util.Linkify;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 帖子详情：富文本 / 多图 / 视频 / 评论 / 点赞 / 回复。 */
public class PostDetailActivity extends Activity {
    private String postId;
    private Model.Post post;
    private LinearLayout content;
    private LinearLayout commentBox;
    private ScrollView scrollView;
    private String replyLastId = "";
    private final List<Model.Notice> replyItems = new ArrayList<>();
    private boolean replyHasMore;
    private boolean replyLoading;
    private int replyTotal = -1;
    private String replySort = "1";
    private boolean compactReplies;
    private boolean onlyOpReplies;
    private TextView filterAllChip;
    private TextView filterOpChip;
    private TextView sortHotChip;
    private TextView sortNewChip;
    private TextView viewFullChip;
    private TextView viewCompactChip;
    private Icons.IconText likeBtn;
    private Icons.IconText collectBtn;
    private TextView replyTitle;
    private int pendingVideoMode = -1;
    private TextView authorFollowBtn;
    private AlertDialog composeDialog;
    private EditText composeInput;
    private TextView composeStatus;
    private final List<String> composeImages = new ArrayList<>();
    private final List<String> composeEmojis = new ArrayList<>();
    private String composeReplyId = "";
    private String composeRootId = "";
    private boolean pickingEmoji;
    private boolean liking;
    private boolean toolsOpen;
    private LinearLayout toolsBox;
    private TextView toolsToggle;
    private TextView toolsSummary;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        postId = getIntent().getStringExtra("post_id");
        replySort = Prefs.get("reply_sort", "1");
        compactReplies = Prefs.getBool("reply_compact", false);
        onlyOpReplies = Prefs.getBool("reply_only_op", false);

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "帖子详情", "⋯", v -> showMenu()));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        scrollView = scroll;
        content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 18));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        content.addView(Widgets.loading(this, "正在打开帖子…"));
        Ui.bg(() -> {
            try {
                Model.Post p = Api.postFull(postId);
                Ui.ui(() -> {
                    post = p;
                    PostHistory.add(p);
                    render();
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    content.removeAllViews();
                    String msg = String.valueOf(e.getMessage());
                    if (msg.contains("not exist") || msg.contains("已被删除")) {
                        msg = "原帖可能已被删除，或仅作者可见";
                    }
                    content.addView(Widgets.hint(this, "帖子读取失败：" + msg, "重试", v -> recreate()));
                    TextView web = Ui.text(this, "改为在网页版打开", 10, Ui.ACCENT);
                    web.setGravity(Gravity.CENTER);
                    web.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
                    web.setOnClickListener(v -> openWebLink(Http.web() + Community.postPath() + postId));
                    content.addView(web);
                });
            }
        });
    }

    private void render() {
        try {
            renderInner();
        } catch (Throwable e) {
            // 渲染期出错不能把整个页面带崩：退化成文字提示，仍可返回或去网页版。
            try {
                content.removeAllViews();
                String msg = String.valueOf(e);
                if (msg.length() > 200) msg = msg.substring(0, 200);
                content.addView(Widgets.hint(this, "帖子显示失败：" + msg, "重试", v -> recreate()));
                TextView web = Ui.text(this, "改为在网页版打开", 10, Ui.ACCENT);
                web.setGravity(Gravity.CENTER);
                web.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 6));
                web.setOnClickListener(v -> openWebLink(Http.web() + Community.postPath() + postId));
                content.addView(web);
            } catch (Throwable ignored) {
            }
        }
    }

    private void renderInner() {
        content.removeAllViews();
        TextView title = Ui.bold(this, post.title.isEmpty() ? "无标题" : post.title, 17, Ui.TEXT);
        title.setLineSpacing(0, 1.15f);
        content.addView(title);

        LinearLayout author = Ui.row(this);
        author.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        ImageView av = Widgets.avatar(this, post.avatar, 30);
        author.addView(av, Ui.lp(Ui.dp(this, 30), Ui.dp(this, 30)));
        av.setOnClickListener(v -> Ui.openUser(this, post.authorUid, post.author));
        LinearLayout info = Ui.col(this);
        LinearLayout.LayoutParams ilp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        ilp.leftMargin = Ui.dp(this, 7);
        info.addView(Ui.bold(this, post.author.isEmpty() ? "米游社用户" : post.author, 12, Ui.TEXT));
        info.addView(Ui.text(this, (post.forum.isEmpty() ? "" : post.forum + " · ") + post.time, 9, Ui.SUB));
        author.addView(info, ilp);
        if (!post.authorUid.isEmpty() && !post.authorUid.equals(Prefs.get("uid", ""))) {
            authorFollowBtn = Ui.text(this, post.authorFollowing ? "已关注" : "+ 关注", 9,
                    post.authorFollowing ? Ui.SUB : Ui.ACCENT);
            authorFollowBtn.setPadding(Ui.dp(this, 7), Ui.dp(this, 3), Ui.dp(this, 7), Ui.dp(this, 3));
            authorFollowBtn.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 7, this));
            authorFollowBtn.setOnClickListener(v -> toggleAuthorFollow());
            author.addView(authorFollowBtn);
        }
        author.setOnClickListener(v -> {
            if (!post.authorUid.isEmpty()) {
                Intent i = new Intent(this, UserActivity.class);
                i.putExtra("uid", post.authorUid);
                i.putExtra("name", post.author);
                startActivity(i);
            }
        });
        content.addView(author);
        content.addView(Ui.divider(this));

        renderBody();

        LinearLayout stats = Ui.row(this);
        stats.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 6));
        likeBtn = new Icons.IconText(this, (post.liked ? "已赞 " : "赞 ") + post.likeNum, 10,
                post.liked ? Ui.ACCENT : Ui.GOLD);
        likeBtn.setGravity(Gravity.CENTER);
        likeBtn.setBackground(Ui.stroke(Ui.CARD2, post.liked ? Ui.ACCENT : Ui.LINE, 9, this));
        likeBtn.setPadding(0, Ui.dp(this, 7), 0, Ui.dp(this, 7));
        likeBtn.setText(likeLabel());
        likeBtn.setOnClickListener(v -> doLike());
        stats.addView(likeBtn, Ui.lp(0, Ui.dp(this, 28), 1));

        collectBtn = new Icons.IconText(this, post.collected ? "已藏" : "收藏", 10,
                post.collected ? Ui.GOLD : Ui.TEXT);
        collectBtn.setGravity(Gravity.CENTER);
        collectBtn.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 9, this));
        collectBtn.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        collectBtn.setText(collectLabel());
        collectBtn.setOnClickListener(v -> doCollect());
        LinearLayout.LayoutParams clp = Ui.lp(0, Ui.dp(this, 28), 1);
        clp.leftMargin = Ui.dp(this, 5);
        stats.addView(collectBtn, clp);

        Icons.IconText replyBtn = new Icons.IconText(this, "评论", 10, Ui.ACCENT);
        replyBtn.setGravity(Gravity.CENTER);
        replyBtn.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 9, this));
        replyBtn.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        LinearLayout.LayoutParams rlp = Ui.lp(0, Ui.dp(this, 28), 1);
        rlp.leftMargin = Ui.dp(this, 5);
        replyBtn.setIcon(R.drawable.ic_comment, 12, Ui.ACCENT);
        replyBtn.setOnClickListener(v -> writeReply());
        stats.addView(replyBtn, rlp);
        content.addView(stats);

        LinearLayout quick = Ui.row(this);
        quick.setPadding(0, 0, 0, Ui.dp(this, 6));
        TextView refresh = quickAction("↻ 刷新帖子");
        refresh.setOnClickListener(v -> refreshPost());
        quick.addView(refresh, Ui.lp(0, Ui.dp(this, 26), 1));
        TextView forward = quickAction("↗ 转发到米游社");
        forward.setOnClickListener(v -> shareToMiyoushe());
        LinearLayout.LayoutParams flp = Ui.lp(0, Ui.dp(this, 26), 1);
        flp.leftMargin = Ui.dp(this, 5);
        quick.addView(forward, flp);
        content.addView(quick);

        LinearLayout replySec = Widgets.section(this, "评论 " + post.replyNum, null, null);
        replyTitle = (TextView) replySec.getChildAt(0);
        content.addView(replySec);
        content.addView(replyTools());
        commentBox = Ui.col(this);
        content.addView(commentBox);
        commentBox.addView(Widgets.loading(this, "读取评论…"));
        loadReplies(true);
        if (!EmoteStore.loaded()) {
            EmoteStore.ensure(() -> {
                if (!isFinishing()) loadReplies(true);
            });
        }
    }

    /** 评论区排序/显示/筛选：默认折叠成一行摘要，点「调整」展开。 */
    private LinearLayout replyTools() {
        LinearLayout box = Ui.col(this);
        box.setPadding(0, 0, 0, Ui.dp(this, 4));

        LinearLayout head = Ui.row(this);
        head.setGravity(Gravity.CENTER_VERTICAL);
        toolsSummary = Ui.text(this, "", 9, Ui.SUB);
        toolsSummary.setSingleLine(true);
        head.addView(toolsSummary, Ui.lp(0, Ui.dp(this, 22), 1));
        toolsToggle = Ui.text(this, "", 9, Ui.ACCENT);
        toolsToggle.setGravity(Gravity.CENTER);
        toolsToggle.setBackground(Ui.stroke(Ui.CARD, Ui.LINE, 7, this));
        LinearLayout.LayoutParams tlp = Ui.lp(Ui.dp(this, 44), Ui.dp(this, 22));
        tlp.leftMargin = Ui.dp(this, 6);
        head.addView(toolsToggle, tlp);
        toolsToggle.setOnClickListener(v -> setToolsOpen(!toolsOpen));
        box.addView(head);

        toolsBox = Ui.col(this);

        LinearLayout sortRow = replyToolRow("排序");
        sortHotChip = replyChip("热度");
        sortHotChip.setOnClickListener(v -> changeReplySort("1"));
        sortRow.addView(sortHotChip, Ui.lp(0, Ui.dp(this, 23), 1));
        sortNewChip = replyChip("最新");
        sortNewChip.setOnClickListener(v -> changeReplySort("2"));
        LinearLayout.LayoutParams nlp = Ui.lp(0, Ui.dp(this, 23), 1);
        nlp.leftMargin = Ui.dp(this, 4);
        sortRow.addView(sortNewChip, nlp);
        toolsBox.addView(sortRow);

        LinearLayout viewRow = replyToolRow("显示");
        viewFullChip = replyChip("详细");
        viewFullChip.setOnClickListener(v -> changeReplyView(false));
        viewRow.addView(viewFullChip, Ui.lp(0, Ui.dp(this, 23), 1));
        viewCompactChip = replyChip("紧凑");
        viewCompactChip.setOnClickListener(v -> changeReplyView(true));
        LinearLayout.LayoutParams clp = Ui.lp(0, Ui.dp(this, 23), 1);
        clp.leftMargin = Ui.dp(this, 4);
        viewRow.addView(viewCompactChip, clp);
        toolsBox.addView(viewRow);

        LinearLayout filterRow = replyToolRow("筛选");
        filterAllChip = replyChip("全部");
        filterAllChip.setOnClickListener(v -> changeReplyFilter(false));
        filterRow.addView(filterAllChip, Ui.lp(0, Ui.dp(this, 23), 1));
        filterOpChip = replyChip("只看楼主");
        filterOpChip.setOnClickListener(v -> changeReplyFilter(true));
        LinearLayout.LayoutParams olp = Ui.lp(0, Ui.dp(this, 23), 1);
        olp.leftMargin = Ui.dp(this, 4);
        filterRow.addView(filterOpChip, olp);
        toolsBox.addView(filterRow);

        box.addView(toolsBox);
        setToolsOpen(false);
        syncReplyChips();
        return box;
    }

    private void setToolsOpen(boolean open) {
        toolsOpen = open;
        if (toolsBox != null) toolsBox.setVisibility(open ? View.VISIBLE : View.GONE);
        if (toolsToggle != null) toolsToggle.setText(open ? "收起" : "调整");
        updateToolsSummary();
    }

    private void updateToolsSummary() {
        if (toolsSummary == null) return;
        String sort = "2".equals(replySort) ? "最新" : "热度";
        String view = compactReplies ? "紧凑" : "详细";
        String filter = onlyOpReplies ? "只看楼主" : "全部";
        toolsSummary.setText("评论排序 " + sort + " · " + view + " · " + filter);
    }

    private LinearLayout replyToolRow(String label) {
        LinearLayout row = Ui.row(this);
        row.setPadding(0, 0, 0, Ui.dp(this, 3));
        TextView tag = Ui.text(this, label, 9, Ui.SUB);
        tag.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(tag, Ui.lp(Ui.dp(this, 30), Ui.dp(this, 23)));
        return row;
    }

    private TextView replyChip(String label) {
        TextView chip = Ui.text(this, label, 10, Ui.SUB);
        chip.setGravity(Gravity.CENTER);
        chip.setBackground(Ui.stroke(Ui.CARD, Ui.LINE, 8, this));
        return chip;
    }

    private void syncReplyChips() {
        markReplyChip(sortHotChip, "1".equals(replySort));
        markReplyChip(sortNewChip, "2".equals(replySort));
        markReplyChip(viewFullChip, !compactReplies);
        markReplyChip(viewCompactChip, compactReplies);
        markReplyChip(filterAllChip, !onlyOpReplies);
        markReplyChip(filterOpChip, onlyOpReplies);
        updateToolsSummary();
    }

    private void markReplyChip(TextView chip, boolean on) {
        if (chip == null) return;
        if (on) {
            chip.setTextColor(Color.WHITE);
            chip.setBackground(Ui.round(Ui.ACCENT, 8, this));
        } else {
            chip.setTextColor(Ui.SUB);
            chip.setBackground(Ui.stroke(Ui.CARD, Ui.LINE, 8, this));
        }
    }

    private void changeReplySort(String sort) {
        setToolsOpen(false);
        if (sort.equals(replySort)) return;
        replySort = sort;
        Prefs.set("reply_sort", sort);
        syncReplyChips();
        loadReplies(true);
    }

    private void changeReplyView(boolean compact) {
        setToolsOpen(false);
        if (compact == compactReplies) return;
        compactReplies = compact;
        Prefs.setBool("reply_compact", compact);
        syncReplyChips();
        if (!replyLoading) renderReplies();
    }

    /** 只看楼主：本地过滤已加载评论，切换不重新请求网络。 */
    private void changeReplyFilter(boolean onlyOp) {
        setToolsOpen(false);
        if (onlyOp == onlyOpReplies) return;
        onlyOpReplies = onlyOp;
        Prefs.setBool("reply_only_op", onlyOp);
        syncReplyChips();
        if (!replyLoading) renderReplies();
    }

    private void renderBody() {
        String raw = post.content == null ? "" : post.content.trim();
        List<String> images = new ArrayList<>(post.images);
        String text;
        if (raw.startsWith("{")) {
            try {
                JSONObject json = new JSONObject(raw);
                text = json.optString("describe", "");
                JSONArray arr = json.optJSONArray("imgs");
                if (arr != null) {
                    for (int i = 0; i < arr.length(); i++) {
                        String u = arr.optString(i, "");
                        if (!u.isEmpty() && !images.contains(u)) images.add(0, u);
                    }
                }
            } catch (Exception e) {
                text = raw;
            }
        } else {
            text = raw;
        }
        String html = text.replaceAll("(?is)<img[^>]*>", "");
        TextView body = Ui.text(this, "", 13, Ui.TEXT);
        body.setLineSpacing(Ui.dp(this, 2), 1.25f);
        bindBodyLinks(body, html);
        CopyText.attach(body);
        content.addView(body);

        for (String url : images) {
            if (url.startsWith("//")) url = "https:" + url;
            ImageView iv = new ImageView(this);
            iv.setAdjustViewBounds(true);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            iv.setBackgroundColor(Ui.CARD2);
            int w = Ui.screenWidth(this) - Ui.dp(this, 24);
            LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 7);
            content.addView(iv, lp);
            iv.setMaxHeight(Ui.dp(this, 300));
            ImageLoader.load(url, iv, w);
            final String full = url;
            iv.setOnClickListener(v -> showImage(full));
        }

        if (post.videoUrl != null && !post.videoUrl.isEmpty()) {
            final String videoUrl = post.videoUrl;
            LinearLayout card = Ui.col(this);
            card.setBackground(Ui.round(Ui.CARD, 11, this));
            card.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
            LinearLayout.LayoutParams clp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.topMargin = Ui.dp(this, 8);
            card.setLayoutParams(clp);

            Icons.IconText play = new Icons.IconText(this, "全屏播放视频", 12, Ui.ACCENT);
            play.setIcon(R.drawable.ic_play, 12, Ui.ACCENT);
            play.setGravity(Gravity.CENTER);
            play.setBackground(Ui.stroke(Ui.CARD2, Ui.ACCENT, 9, this));
            play.setOnClickListener(v -> {
                Intent i = new Intent(this, VideoActivity.class);
                i.putExtra("url", videoUrl);
                i.putExtra("title", "视频");
                startActivity(i);
            });
            card.addView(play, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38)));

            LinearLayout row = Ui.row(this);
            row.setPadding(0, Ui.dp(this, 5), 0, 0);
            TextView copy = Ui.text(this, "复制下载链接", 9, Ui.ACCENT);
            copy.setGravity(Gravity.CENTER);
            copy.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 8, this));
            copy.setOnClickListener(v -> {
                ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(ClipData.newPlainText("视频链接", videoUrl));
                Ui.toast(this, "下载链接已复制");
            });
            row.addView(copy, Ui.lp(0, Ui.dp(this, 32), 1));
            TextView save = Ui.text(this, "保存视频", 9, Ui.ACCENT);
            save.setGravity(Gravity.CENTER);
            save.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 8, this));
            save.setOnClickListener(v -> saveVideoDialog(videoUrl));
            LinearLayout.LayoutParams slp = Ui.lp(0, Ui.dp(this, 32), 1);
            slp.leftMargin = Ui.dp(this, 5);
            row.addView(save, slp);
            card.addView(row);

            TextView link = Ui.text(this, "全屏页支持画面无级缩放、0.25–3.0× 无级倍速、横屏与保存", 8, Ui.SUB);
            link.setPadding(0, Ui.dp(this, 5), 0, 0);
            card.addView(link);
            content.addView(card);
        }
    }

    /** 正文里的 HTML 链接和裸 URL 都变成可点击链接；站外链接沿用浏览器确认。 */
    private void bindBodyLinks(TextView body, String html) {
        SpannableStringBuilder text;
        if (html.contains("<")) {
            try {
                text = new SpannableStringBuilder(Html.fromHtml(html, null, null));
            } catch (Exception e) {
                text = new SpannableStringBuilder(Api.htmlToText(html));
            }
        } else {
            text = new SpannableStringBuilder(html);
        }
        try {
            Linkify.addLinks(text, Linkify.WEB_URLS);
        } catch (Exception ignored) {
        }
        URLSpan[] spans = text.getSpans(0, text.length(), URLSpan.class);
        for (URLSpan span : spans) {
            final String url = span.getURL();
            int start = text.getSpanStart(span);
            int end = text.getSpanEnd(span);
            text.removeSpan(span);
            if (url == null || url.isEmpty() || start < 0 || end <= start) continue;
            text.setSpan(new ClickableSpan() {
                @Override
                public void onClick(View widget) {
                    openPostLink(url);
                }

                @Override
                public void updateDrawState(TextPaint ds) {
                    ds.setColor(Ui.ACCENT);
                    ds.setUnderlineText(true);
                }
            }, start, end, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        body.setText(text);
        if (spans.length > 0) {
            body.setMovementMethod(LinkMovementMethod.getInstance());
            body.setHighlightColor(0x33FFFFFF);
        }
    }

    private void openPostLink(String url) {
        if (url == null || url.isEmpty()) return;
        if (!WebLinks.isHttp(url)) {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (Exception e) {
                Ui.toast(this, "无法打开该链接");
            }
            return;
        }
        WebLinks.confirm(this, url, () -> openWebLink(url));
    }

    private void openWebLink(String url) {
        Intent i = new Intent(this, WebActivity.class);
        i.putExtra("url", url);
        i.putExtra("title", "网页");
        i.putExtra("confirmed", true);
        startActivity(i);
    }

    private void saveVideoDialog(final String videoUrl) {
        String[] items = {"应用外部视频目录（推荐）", "应用内部目录", "系统下载 / MiyousheWatch"};
        Lang.builder(this).setTitle("视频保存到")
                .setItems(items, (d, which) -> {
                    if (which == 2 && Build.VERSION.SDK_INT >= 23 && Build.VERSION.SDK_INT <= 28
                            && checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)
                            != PackageManager.PERMISSION_GRANTED) {
                        pendingVideoMode = which;
                        requestPermissions(new String[]{Manifest.permission.WRITE_EXTERNAL_STORAGE}, 8);
                        return;
                    }
                    doSaveVideo(videoUrl, which);
                })
                .setNegativeButton("取消", null).show();
    }

    private void doSaveVideo(final String videoUrl, final int mode) {
        DownloadNotifier.withPermission(this, () -> {
            Ui.toast(this, "正在保存视频…");
            Ui.bg(() -> {
                try {
                    String path = Saver.saveVideo(this, videoUrl, mode);
                    Ui.ui(() -> Ui.toast(this, "视频已保存：" + path));
                } catch (Exception e) {
                    Ui.ui(() -> Ui.toast(this, "保存失败：" + e.getMessage()));
                }
            });
        });
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (DownloadNotifier.onPermissionResult(this, requestCode, grantResults)) return;
        if (requestCode == 8) {
            int mode = pendingVideoMode;
            pendingVideoMode = -1;
            String videoUrl = post == null ? "" : post.videoUrl;
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                doSaveVideo(videoUrl, mode);
            } else {
                Ui.toast(this, "未授予存储权限，无法写入系统下载目录");
            }
        }
    }

    private void showImage(String url) {
        if (url == null || url.isEmpty()) return;
        Intent i = new Intent(this, ImageZoomActivity.class);
        i.putExtra("url", url);
        startActivity(i);
    }

    private void saveImage(String url) {
        DownloadNotifier.withPermission(this, () -> {
            Ui.toast(this, "正在保存图片…");
            Ui.bg(() -> {
                try {
                    java.io.File f = Saver.download(this, url, "img_" + System.currentTimeMillis());
                    Ui.ui(() -> Ui.toast(this, "已保存：" + f.getAbsolutePath()));
                } catch (Exception e) {
                    Ui.ui(() -> Ui.toast(this, "保存失败：" + e.getMessage()));
                }
            });
        });
    }

    private TextView quickAction(String label) {
        TextView t = Ui.text(this, label, 10, Ui.ACCENT);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 9, this));
        t.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
        return t;
    }

    private void refreshPost() {
        if (post == null) {
            recreate();
            return;
        }
        Ui.toast(this, "正在刷新帖子与评论…");
        content.removeAllViews();
        content.addView(Widgets.loading(this, "正在刷新…"));
        Ui.bg(() -> {
            try {
                Model.Post p = Api.postFull(postId);
                Ui.ui(() -> {
                    post = p;
                    render();
                    Ui.toast(this, "已刷新");
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    content.removeAllViews();
                    content.addView(Widgets.hint(this, "刷新失败：" + e.getMessage(), "重试", v -> refreshPost()));
                });
            }
        });
    }

    private void showMenu() {
        if (post == null) return;
        final boolean mine = isMinePost();
        String readLater = ReadLater.contains(post.id) ? "移出稍后读" : "加入稍后读";
        String[] items = mine
                ? new String[]{"保存本帖（文字+图片+视频）", "只保存文字和评论", "转发到米游社",
                "转发/分享到其他应用", "复制帖子链接", "复制标题和正文", readLater, "查看本地保存", "删除本帖"}
                : new String[]{"保存本帖（文字+图片+视频）", "只保存文字和评论", "转发到米游社",
                "转发/分享到其他应用", "复制帖子链接", "复制标题和正文", readLater, "查看本地保存", "举报本帖"};
        Lang.builder(this).setTitle("帖子操作").setItems(items, (d, which) -> {
            if (which == 0) savePost(true);
            else if (which == 1) savePost(false);
            else if (which == 2) shareToMiyoushe();
            else if (which == 3) shareSystem();
            else if (which == 4) copyLink();
            else if (which == 5) copyBody();
            else if (which == 6) toggleReadLater();
            else if (which == 7) showSaved();
            else if (which == 8) {
                if (mine) deletePost();
                else openReportDialog(postId, "");
            }
        }).show();
    }

    private boolean isMinePost() {
        String me = Auth.uid();
        return post != null && me != null && !me.isEmpty() && me.equals(post.uid);
    }

    private void savePost(boolean media) {
        DownloadNotifier.withPermission(this, () -> {
            Ui.toast(this, media ? "正在保存帖子、评论与媒体…" : "正在保存文字与评论…");
            final Model.Post p = post;
            Ui.bg(() -> {
                try {
                    List<Model.Notice> all = Api.allReplies(postId);
                    java.io.File f = Saver.savePost(this, p, all, media);
                    Ui.ui(() -> Ui.toast(this, "已保存 " + all.size() + " 条评论：" + f.getAbsolutePath()));
                } catch (Exception e) {
                    Ui.ui(() -> Ui.toast(this, "保存失败：" + e.getMessage()));
                }
            });
        });
    }

    /**
     * 官方引用式转发：调用动态接口创建一条“转发帖子”，发布后是灰底引用卡片，
     * 自动带原帖作者、来源、标题、正文和图片；不再走 ACTION_SEND 文本分享。
     */
    private void shareToMiyoushe() {
        if (post == null) return;
        if (!Prefs.loggedIn()) {
            Ui.toast(this, "登录后才能转发帖子");
            return;
        }
        String name = post.author.isEmpty() ? "米游社用户" : post.author;
        String title = post.title.isEmpty() ? "无标题帖子" : post.title;
        Lang.builder(this)
                .setTitle("转发为「转发帖子」")
                .setMessage("将以引用卡片发布到你的米游社动态：\n\n"
                        + name + "：" + title + "\n\n"
                        + "卡片会自动嵌入原帖作者、版块、正文和图片。")
                .setPositiveButton("转发", (d, w) -> doForwardPost())
                .setNegativeButton("取消", null)
                .show();
    }

    private void doForwardPost() {
        Ui.toast(this, "正在转发帖子…");
        Ui.bg(() -> {
            try {
                Http.Resp r = Api.forwardPost(postId);
                Ui.ui(() -> {
                    if (r.ok()) {
                        String instantId = r.data == null ? "" : r.data.optString("instant_id", "");
                        Ui.toast(this, instantId.isEmpty()
                                ? "已转发到米游社，可在 App「我的-发布」查看"
                                : "已转发到米游社（动态 " + instantId + "）");
                    } else {
                        Ui.toast(this, "转发失败：" + (r.msg == null || r.msg.isEmpty()
                                ? ("错误码 " + r.code) : r.msg));
                    }
                });
            } catch (Exception e) {
                Ui.ui(() -> Ui.toast(this, "转发失败：" + e.getMessage()));
            }
        });
    }

    private void deletePost() {
        if (!isMinePost()) {
            Ui.toast(this, "只能删除自己发布的帖子");
            return;
        }
        Lang.builder(this)
                .setTitle("删除本帖")
                .setMessage("删除后本帖和其下评论将从米游社移除，且不可恢复。")
                .setPositiveButton("删除", (d, w) -> Ui.bg(() -> {
                    try {
                        Http.Resp r = Api.deletePost(postId);
                        Ui.ui(() -> {
                            if (r.ok()) {
                                Ui.toast(this, "帖子已删除");
                                finish();
                            } else {
                                Ui.toast(this, "删除失败：" + (r.msg == null ? ("错误码 " + r.code) : r.msg));
                            }
                        });
                    } catch (Exception e) {
                        Ui.ui(() -> Ui.toast(this, "删除失败：" + e.getMessage()));
                    }
                }))
                .setNegativeButton("取消", null)
                .show();
    }

    private void deleteReply(Model.Notice n) {
        if (!Prefs.loggedIn()) {
            Ui.toast(this, "登录后才能删除评论");
            return;
        }
        String me = Auth.uid();
        if (me == null || me.isEmpty() || !me.equals(n.uid)) {
            Ui.toast(this, "只能删除自己的评论");
            return;
        }
        Lang.builder(this)
                .setTitle("删除评论")
                .setMessage("删除后这条评论将从帖子下移除，且不可恢复。")
                .setPositiveButton("删除", (d, w) -> Ui.bg(() -> {
                    try {
                        Http.Resp r = Api.deleteReply(postId, n.id);
                        Ui.ui(() -> {
                            if (r.ok()) {
                                if (post != null) post.replyNum = Math.max(0, post.replyNum - 1);
                                if (replyTitle != null) replyTitle.setText("评论 " + post.replyNum);
                                Ui.toast(this, "评论已删除");
                                loadReplies(true);
                            } else {
                                Ui.toast(this, "删除失败：" + (r.msg == null ? ("错误码 " + r.code) : r.msg));
                            }
                        });
                    } catch (Exception e) {
                        Ui.ui(() -> Ui.toast(this, "删除失败：" + e.getMessage()));
                    }
                }))
                .setNegativeButton("取消", null)
                .show();
    }

    /** 举报本帖 / 某条评论：先拉官方原因列表，再提交。replyId 为空表示举报帖子本身。 */
    private void openReportDialog(final String pid, final String rid) {
        if (!Prefs.loggedIn()) {
            Ui.toast(this, "登录后才能举报");
            return;
        }
        Ui.bg(() -> {
            final List<String[]> causes;
            try {
                causes = Api.reasons(1);
            } catch (Exception e) {
                Ui.ui(() -> Ui.toast(this, "获取举报类型失败：" + e.getMessage()));
                return;
            }
            Ui.ui(() -> {
                if (causes.isEmpty()) {
                    Ui.toast(this, "获取举报类型失败");
                    return;
                }
                String[] labels = new String[causes.size()];
                for (int i = 0; i < causes.size(); i++) labels[i] = causes.get(i)[1];
                Lang.builder(this)
                        .setTitle(rid.isEmpty() ? "举报本帖" : "举报该评论")
                        .setItems(labels, (d, w) -> confirmReport(pid, rid, causes.get(w)))
                        .setNegativeButton("取消", null)
                        .show();
            });
        });
    }

    private void confirmReport(final String pid, final String rid, final String[] cause) {
        Lang.builder(this)
                .setTitle("确认举报")
                .setMessage("原因：" + cause[1] + "\n举报会提交给米游社审核，请勿滥用。")
                .setPositiveButton("提交举报", (d, w) -> Ui.bg(() -> {
                    try {
                        Http.Resp r = Api.report(pid, rid, cause[0], "");
                        if (r.ok()) {
                            Ui.ui(() -> Ui.toast(this, "举报已提交，等待审核"));
                        } else if (r.code == 1028) {
                            Ui.ui(() -> Ui.toast(this, "需要完成验证：请到网页版或官方客户端提交"));
                        } else {
                            String msg = r.msg == null || r.msg.isEmpty() ? ("错误码 " + r.code) : r.msg;
                            Ui.ui(() -> Ui.toast(this, "举报失败：" + msg));
                        }
                    } catch (Exception e) {
                        Ui.ui(() -> Ui.toast(this, "举报失败：" + e.getMessage()));
                    }
                }))
                .setNegativeButton("取消", null)
                .show();
    }

    private void shareSystem() {
        String url = Http.web() + Community.postPath() + postId;
        String text = (post.title.isEmpty() ? "米游社帖子" : post.title) + "\n" + url;
        try {
            Intent send = new Intent(Intent.ACTION_SEND);
            send.setType("text/plain");
            send.putExtra(Intent.EXTRA_SUBJECT, post.title);
            send.putExtra(Intent.EXTRA_TEXT, text);
            startActivity(Intent.createChooser(send, "转发到"));
        } catch (Exception e) {
            Ui.toast(this, "没有可用的分享应用，链接已复制");
            copyLink();
        }
    }

    private void showSaved() {
        java.util.List<java.io.File> files = Saver.list(this);
        if (files.isEmpty()) {
            Ui.toast(this, "还没有本地保存");
            return;
        }
        String[] names = new String[files.size()];
        for (int i = 0; i < files.size(); i++) {
            java.io.File f = files.get(i);
            names[i] = f.getName() + "  (" + Saver.humanSize(f.length()) + ")";
        }
        Lang.builder(this).setTitle("本地保存 · " + Saver.dir(this).getAbsolutePath())
                .setItems(names, (d, which) -> {
                    java.io.File f = files.get(which);
                    if (f.getName().endsWith(".txt")) openText(f);
                    else Ui.toast(this, "文件：" + f.getAbsolutePath());
                })
                .setNegativeButton("关闭", null).show();
    }

    private void openText(java.io.File f) {
        try {
            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(
                    new java.io.FileInputStream(f), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            int n = 0;
            while ((line = r.readLine()) != null && n++ < 2000) sb.append(line).append('\n');
            r.close();
            TextView tv = Ui.text(this, sb.toString(), 11, Ui.TEXT);
            tv.setTextIsSelectable(true);
            ScrollView sv = new ScrollView(this);
            sv.addView(tv);
            Lang.builder(this).setTitle(f.getName()).setView(sv)
                    .setPositiveButton("关闭", null).show();
        } catch (Exception e) {
            Ui.toast(this, "读取失败：" + e.getMessage());
        }
    }

    private void loadReplies(boolean reset) {
        if (reset) {
            replyLastId = "";
            replyItems.clear();
            replyHasMore = false;
            replyLoading = true;
            commentBox.removeAllViews();
            commentBox.addView(Widgets.loading(this, "读取评论…"));
        }
        final String after = replyLastId;
        final boolean first = reset;
        Ui.bg(() -> {
            try {
                Model.Page<Model.Notice> page = Api.replies(postId, after, replySort);
                Ui.ui(() -> {
                    replyLoading = false;
                    if (first) {
                        replyItems.clear();
                        replyTotal = page.total;
                        if (page.total >= 0 && replyTitle != null) {
                            replyTitle.setText("评论 " + page.total);
                        }
                    }
                    replyItems.addAll(page.list);
                    replyLastId = page.lastId;
                    replyHasMore = !page.last && !replyLastId.isEmpty();
                    renderReplies();
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    replyLoading = false;
                    if (first) {
                        commentBox.removeAllViews();
                        commentBox.addView(Widgets.hint(this, "评论读取失败：" + e.getMessage(),
                                "重试", v -> loadReplies(true)));
                    } else {
                        Ui.toast(this, "加载更多失败：" + e.getMessage());
                        renderReplies();
                    }
                });
            }
        });
    }

    /** 按当前排序/显示形式重建评论列表；切换显示形式时不再请求网络。 */
    private void renderReplies() {
        if (commentBox == null) return;
        commentBox.removeAllViews();
        if (replyLoading) {
            commentBox.addView(Widgets.loading(this, "读取评论…"));
            return;
        }
        if (replyItems.isEmpty()) {
            commentBox.addView(Widgets.hint(this, "还没有评论，来抢沙发", null, null));
            return;
        }
        String opUid = post == null ? "" : post.authorUid;
        int shown = 0;
        if (onlyOpReplies && !opUid.isEmpty()) {
            for (Model.Notice n : replyItems) {
                if (opUid.equals(n.uid)) {
                    commentBox.addView(replyCard(n));
                    shown++;
                }
            }
            if (shown == 0) {
                commentBox.addView(Widgets.hint(this, replyHasMore ? "已加载的评论里还没有楼主的回复" : "楼主还没有评论",
                        "查看全部", v -> changeReplyFilter(false)));
                return;
            }
        } else {
            for (Model.Notice n : replyItems) commentBox.addView(replyCard(n));
        }
        if (replyHasMore) {
            TextView more = Ui.text(this, "加载更多评论", 11, Ui.ACCENT);
            more.setGravity(Gravity.CENTER);
            more.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            more.setOnClickListener(v -> {
                if (replyLoading) return;
                replyLoading = true;
                v.setVisibility(View.GONE);
                loadReplies(false);
            });
            commentBox.addView(more);
        }
    }

    private View replyCard(Model.Notice n) {
        boolean compact = compactReplies;
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.round(compact ? Ui.CARD2 : Ui.CARD, compact ? 8 : 10, this));
        card.setPadding(Ui.dp(this, compact ? 6 : 8), Ui.dp(this, compact ? 5 : 7),
                Ui.dp(this, compact ? 6 : 8), Ui.dp(this, compact ? 5 : 7));
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(this, compact ? 4 : 6);
        card.setLayoutParams(lp);
        LinearLayout head = Ui.row(this);
        int avatarSize = compact ? 18 : 22;
        ImageView av = Widgets.avatar(this, n.avatar, avatarSize);
        head.addView(av, Ui.lp(Ui.dp(this, avatarSize), Ui.dp(this, avatarSize)));
        av.setOnClickListener(v -> Ui.openUser(this, n.uid, n.user));
        TextView who = Ui.bold(this, n.user.isEmpty() ? "旅行者" : n.user,
                compact ? 9 : 10, Ui.TEXT);
        who.setOnClickListener(v -> Ui.openUser(this, n.uid, n.user));
        LinearLayout.LayoutParams wlp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        wlp.leftMargin = Ui.dp(this, compact ? 4 : 5);
        head.addView(who, wlp);
        head.addView(Ui.text(this, n.time, compact ? 8 : 9, Ui.SUB));
        card.addView(head);
        String meUid = Auth.uid();
        if (!compact && !n.ip.isEmpty() && (meUid.isEmpty() || !meUid.equals(n.uid))) {
            TextView ipLine = Ui.text(this, "IP 属地 " + n.ip, 9, Ui.SUB);
            ipLine.setPadding(Ui.dp(this, 27), 0, 0, 0);
            card.addView(ipLine);
        }

        addNoticeBody(card, n, compact ? 2 : 3, compact ? 10 : 11);
        addSubReplies(card, n);

        LinearLayout actions = Ui.row(this);
        actions.setGravity(Gravity.RIGHT);
        actions.addView(commentLikeButton(n, compact ? 8 : 9));
        if (!compact) {
            TextView save = Ui.text(this, "存", 9, Ui.SUB);
            save.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), 0, 0);
            save.setOnClickListener(v -> DownloadNotifier.withPermission(this, () -> Ui.bg(() -> {
                try {
                    java.io.File f = Saver.saveComment(this, n);
                    Ui.ui(() -> Ui.toast(this, "评论已保存：" + f.getAbsolutePath()));
                } catch (Exception e) {
                    Ui.ui(() -> Ui.toast(this, "保存失败：" + e.getMessage()));
                }
            })));
            actions.addView(save);
        }
        TextView reply = Ui.text(this, "↩ 回复", compact ? 8 : 9, Ui.ACCENT);
        reply.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), 0, 0);
        reply.setOnClickListener(v -> writeReply(n.id, n.rootId.isEmpty() ? n.id : n.rootId,
                n.user.isEmpty() ? "" : n.user));
        actions.addView(reply);
        String me = Auth.uid();
        if (me.isEmpty() || !me.equals(n.uid)) {
            TextView rp = Ui.text(this, "举报", compact ? 8 : 9, Ui.SUB);
            rp.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), 0, 0);
            rp.setOnClickListener(v -> openReportDialog(postId, n.id));
            actions.addView(rp);
        }
        if (!me.isEmpty() && me.equals(n.uid)) {
            TextView del = Ui.text(this, "删除", compact ? 8 : 9, Ui.RED);
            del.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), 0, 0);
            del.setOnClickListener(v -> deleteReply(n));
            actions.addView(del);
        }
        card.addView(actions);
        return card;
    }

    /** 正文 + 图片 + _(表情名) 表情图，避免只显示原始标记。 */
    private void addNoticeBody(LinearLayout card, Model.Notice n, int maxLines, int size) {
        String raw = n.content == null ? "" : n.content;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("_\\(([^)]+)\\)").matcher(raw);
        StringBuilder clean = new StringBuilder();
        List<String> emoteNames = new ArrayList<>();
        int last = 0;
        while (m.find()) {
            clean.append(raw, last, m.start());
            emoteNames.add(m.group(1));
            last = m.end();
        }
        clean.append(raw.substring(last));
        String bodyText = clean.toString().trim();
        if (!bodyText.isEmpty()) {
            addCollapsibleText(card, bodyText, size, maxLines);
        }
        addEmoteStrip(card, emoteNames, n.emoteUrls);
        addImageStrip(card, n.images);
        if (bodyText.isEmpty() && emoteNames.isEmpty() && n.emoteUrls.isEmpty() && n.images.isEmpty()) {
            TextView body = Ui.text(this, "（暂无内容）", 10, Ui.SUB);
            body.setPadding(0, Ui.dp(this, 4), 0, 0);
            card.addView(body);
        }
    }

    /** 长评论自动折叠，按实际排版行数判断，避免小屏被一条评论占满。 */
    private void addCollapsibleText(LinearLayout card, String text, int size, int collapsedLines) {
        TextView body = Ui.text(this, text, size, Ui.TEXT);
        body.setPadding(0, Ui.dp(this, 4), 0, 0);
        CopyText.attach(body);
        body.setMaxLines(collapsedLines);
        body.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(body);

        TextView toggle = Ui.text(this, "展开全文", 9, Ui.ACCENT);
        toggle.setPadding(0, Ui.dp(this, 2), 0, 0);
        toggle.setVisibility(View.GONE);
        toggle.setOnClickListener(v -> {
            boolean expanded = body.getMaxLines() == Integer.MAX_VALUE;
            if (expanded) {
                body.setMaxLines(collapsedLines);
                body.setEllipsize(TextUtils.TruncateAt.END);
                toggle.setText("展开全文");
            } else {
                body.setMaxLines(Integer.MAX_VALUE);
                body.setEllipsize(null);
                toggle.setText("收起");
            }
        });
        card.addView(toggle);

        body.post(() -> {
            android.text.Layout layout = body.getLayout();
            if (layout == null || body.getMaxLines() == Integer.MAX_VALUE) return;
            int lines = layout.getLineCount();
            boolean cut = lines > collapsedLines
                    || (lines == collapsedLines && layout.getLineEnd(lines - 1) < text.length());
            toggle.setVisibility(cut ? View.VISIBLE : View.GONE);
        });
    }

    private void addEmoteStrip(LinearLayout card, List<String> names, List<String> directUrls) {
        if (names.isEmpty() && directUrls.isEmpty()) return;
        LinearLayout row = Ui.row(this);
        row.setPadding(0, Ui.dp(this, 4), 0, 0);
        boolean any = false;
        for (String name : names) {
            String url = EmoteStore.get(name);
            if (url != null && !url.isEmpty()) {
                ImageView iv = new ImageView(this);
                iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
                LinearLayout.LayoutParams lp = Ui.lp(Ui.dp(this, 28), Ui.dp(this, 28));
                lp.rightMargin = Ui.dp(this, 3);
                row.addView(iv, lp);
                ImageLoader.load(url, iv, Ui.dp(this, 28));
                String emoteName = name;
                iv.setOnClickListener(v -> Ui.toast(this, emoteName));
                any = true;
            } else {
                TextView chip = Ui.text(this, "〔" + name + "〕", 9, Ui.ACCENT);
                chip.setBackground(Ui.round(Ui.CARD2, 6, this));
                chip.setPadding(Ui.dp(this, 5), Ui.dp(this, 2), Ui.dp(this, 5), Ui.dp(this, 2));
                LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                lp.rightMargin = Ui.dp(this, 3);
                row.addView(chip, lp);
                any = true;
            }
        }
        for (String url : directUrls) {
            if (url == null || url.isEmpty()) continue;
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.FIT_CENTER);
            LinearLayout.LayoutParams lp = Ui.lp(Ui.dp(this, 28), Ui.dp(this, 28));
            lp.rightMargin = Ui.dp(this, 3);
            row.addView(iv, lp);
            ImageLoader.load(url, iv, Ui.dp(this, 28));
            any = true;
        }
        if (!any) return;
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        hs.addView(row);
        card.addView(hs);
    }

    private void addImageStrip(LinearLayout card, List<String> images) {
        if (images.isEmpty()) return;
        android.widget.HorizontalScrollView hs = new android.widget.HorizontalScrollView(this);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout imgs = Ui.row(this);
        imgs.setPadding(0, Ui.dp(this, 4), 0, 0);
        for (String url : images) {
            ImageView iv = new ImageView(this);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundColor(Ui.CARD2);
            LinearLayout.LayoutParams ilp = Ui.lp(Ui.dp(this, 56), Ui.dp(this, 56));
            ilp.rightMargin = Ui.dp(this, 4);
            imgs.addView(iv, ilp);
            ImageLoader.load(url, iv, Ui.dp(this, 56));
            iv.setOnClickListener(v -> showImage(url));
        }
        hs.addView(imgs);
        card.addView(hs);
    }

    /** 楼中楼默认折叠；展开时走官方 getSubReplies（必须带 floor_id）。 */
    private void addSubReplies(LinearLayout card, Model.Notice n) {
        int count = n.subNum > 0 ? n.subNum : n.subReplies.size();
        if (count <= 0) return;
        LinearLayout box = Ui.col(this);
        box.setVisibility(View.GONE);
        TextView toggle = Ui.text(this, "▸ 展开楼中楼 " + count + " 条", 9, Ui.ACCENT);
        toggle.setPadding(Ui.dp(this, 2), Ui.dp(this, 5), 0, Ui.dp(this, 2));
        final boolean[] loaded = {false};
        final boolean[] busy = {false};
        toggle.setOnClickListener(v -> {
            if (box.getVisibility() == View.VISIBLE) {
                box.setVisibility(View.GONE);
                toggle.setText("▸ 展开楼中楼 " + count + " 条");
                return;
            }
            box.setVisibility(View.VISIBLE);
            if (loaded[0]) {
                toggle.setText("▾ 收起楼中楼");
                return;
            }
            if (busy[0]) return;
            busy[0] = true;
            toggle.setText("读取楼中楼…");
            Ui.bg(() -> {
                Model.Page<Model.Notice> page = null;
                try {
                    page = Api.subReplies(postId, n.id, n.floorId, "0");
                } catch (Exception ignored) {
                }
                final Model.Page<Model.Notice> got = page;
                Ui.ui(() -> {
                    List<Model.Notice> list = got == null || got.list.isEmpty() ? n.subReplies : got.list;
                    java.util.Map<String, String> names = new java.util.HashMap<>();
                    names.put(n.uid, n.user);
                    for (Model.Notice s : list) names.put(s.uid, s.user);
                    box.removeAllViews();
                    for (Model.Notice s : list) box.addView(subReplyCard(s, n, names));
                    if (got != null && got.list.size() >= 15 && !got.last && !got.lastId.isEmpty()) {
                        TextView more = Ui.text(this, "加载更多楼中楼", 9, Ui.ACCENT);
                        more.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), 0, Ui.dp(this, 4));
                        final String nextLast = got.lastId;
                        more.setOnClickListener(mv -> {
                            more.setText("读取中…");
                            Ui.bg(() -> {
                                try {
                                    Model.Page<Model.Notice> next = Api.subReplies(postId, n.id, n.floorId, nextLast);
                                    Ui.ui(() -> {
                                        box.removeView(more);
                                        for (Model.Notice s : next.list) {
                                            names.put(s.uid, s.user);
                                            box.addView(subReplyCard(s, n, names));
                                        }
                                        if (next.list.size() >= 15 && !next.last && !next.lastId.isEmpty()) {
                                            more.setText("加载更多楼中楼");
                                            box.addView(more);
                                        }
                                    });
                                } catch (Exception e) {
                                    Ui.ui(() -> more.setText("加载更多楼中楼"));
                                }
                            });
                        });
                        box.addView(more);
                    }
                    loaded[0] = true;
                    busy[0] = false;
                    toggle.setText("▾ 收起楼中楼");
                    if (list.isEmpty()) {
                        TextView none = Ui.text(this, "暂无楼中楼", 9, Ui.SUB);
                        none.setPadding(Ui.dp(this, 16), Ui.dp(this, 4), 0, 0);
                        box.addView(none);
                    }
                });
            });
        });
        card.addView(toggle);
        card.addView(box);
    }

    private View subReplyCard(Model.Notice s, Model.Notice root,
                              java.util.Map<String, String> names) {
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.round(Ui.CARD2, 8, this));
        card.setPadding(Ui.dp(this, 7), Ui.dp(this, 5), Ui.dp(this, 7), Ui.dp(this, 5));
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(this, 16);
        lp.topMargin = Ui.dp(this, 4);
        card.setLayoutParams(lp);

        LinearLayout head = Ui.row(this);
        ImageView av = Widgets.avatar(this, s.avatar, 18);
        head.addView(av, Ui.lp(Ui.dp(this, 18), Ui.dp(this, 18)));
        av.setOnClickListener(v -> Ui.openUser(this, s.uid, s.user));
        TextView who = Ui.bold(this, s.user.isEmpty() ? "旅行者" : s.user, 9, Ui.TEXT);
        who.setOnClickListener(v -> Ui.openUser(this, s.uid, s.user));
        head.addView(who, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        head.addView(Ui.text(this, s.time, 8, Ui.SUB));
        card.addView(head);

        String target = names.get(s.rUid);
        if (target == null) target = "";
        if (!target.isEmpty() && !target.equals(s.user)) {
            TextView replyTo = Ui.text(this, "回复 @" + target, 8, Ui.SUB);
            replyTo.setPadding(Ui.dp(this, 23), 0, 0, 0);
            card.addView(replyTo);
        }

        addNoticeBody(card, s, 3, 9);

        LinearLayout actions = Ui.row(this);
        actions.setGravity(Gravity.RIGHT);
        actions.addView(commentLikeButton(s, 8));
        TextView reply = Ui.text(this, "↩ 回复", 8, Ui.ACCENT);
        reply.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), 0, 0);
        reply.setOnClickListener(v -> writeReply(s.id, root.id, s.user));
        actions.addView(reply);
        String me = Auth.uid();
        if (!me.isEmpty() && me.equals(s.uid)) {
            TextView del = Ui.text(this, "删除", 8, Ui.RED);
            del.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), 0, 0);
            del.setOnClickListener(v -> deleteReply(s));
            actions.addView(del);
        }
        card.addView(actions);
        return card;
    }

    private TextView commentLikeButton(Model.Notice n, int size) {
        TextView like = Ui.text(this, commentLikeText(n), size, n.liked ? Ui.ACCENT : Ui.SUB);
        like.setText(commentLikeText(n));
        like.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), 0, 0);
        like.setOnClickListener(v -> toggleCommentLike(like, n));
        return like;
    }

    private String commentLikeText(Model.Notice n) {
        String text = n.liked ? "已赞" : "赞";
        if (n.likeNum > 0) text += " " + n.likeNum;
        return text;
    }

    /** 主楼和楼中楼共用：先请求成功再改本地状态和计数。 */
    private void toggleCommentLike(TextView btn, Model.Notice n) {
        if (!Prefs.loggedIn()) {
            Ui.toast(this, "登录后才能给评论点赞");
            startActivity(new Intent(this, LoginActivity.class));
            return;
        }
        if (n.id == null || n.id.isEmpty()) return;
        final boolean cancel = n.liked;
        btn.setEnabled(false);
        Ui.bg(() -> {
            try {
                Http.Resp r = Api.upvoteReply(postId, n.id, cancel);
                Ui.ui(() -> {
                    btn.setEnabled(true);
                    if (r.ok()) {
                        n.liked = !cancel;
                        n.likeNum = Math.max(0, n.likeNum + (n.liked ? 1 : -1));
                        btn.setText(commentLikeText(n));
                        btn.setTextColor(n.liked ? Ui.ACCENT : Ui.SUB);

                    } else {
                        Ui.toast(this, (cancel ? "取消点赞失败：" : "点赞失败：")
                                + (r.msg == null || r.msg.isEmpty() ? ("错误码 " + r.code) : r.msg));
                    }
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    btn.setEnabled(true);
                    Ui.toast(this, (cancel ? "取消点赞失败：" : "点赞失败：") + e.getMessage());
                });
            }
        });
    }

    /** 点赞按钮文字：图标与文字一起居中，随状态换灰色/橙色大拇指。 */
    /** 点赞按钮文字 + 左侧拇指图标；compound drawable 会随文字一起被居中。 */
    private CharSequence likeLabel() {
        likeBtn.setIcon(post.liked ? R.drawable.ic_liked : R.drawable.ic_like, 12,
                post.liked ? 0 : Ui.SUB);
        return (post.liked ? "已赞 " : "赞 ") + post.likeNum;
    }

    /** 收藏按钮文字：未收藏灰星，已收藏金色。 */
    private CharSequence collectLabel() {
        collectBtn.setIcon(R.drawable.ic_star, 12, post.collected ? 0 : Ui.GOLD);
        return post.collected ? "已藏" : "收藏";
    }

    private void doLike() {
        if (!Prefs.loggedIn()) {
            Ui.toast(this, "登录后才能点赞");
            startActivity(new Intent(this, LoginActivity.class));
            return;
        }
        if (liking) return;
        liking = true;
        likeBtn.setEnabled(false);
        final boolean target = !post.liked;
        Ui.bg(() -> {
            try {
                Http.Resp r = Api.upvote(postId, target);
                Ui.ui(() -> {
                    liking = false;
                    likeBtn.setEnabled(true);
                    if (r.ok()) {
                        post.liked = target;
                        post.likeNum = Math.max(0, post.likeNum + (target ? 1 : -1));
                        likeBtn.setText(likeLabel());
                        likeBtn.setTextColor(post.liked ? Ui.ACCENT : Ui.GOLD);
                        likeBtn.setBackground(Ui.stroke(Ui.CARD2, post.liked ? Ui.ACCENT : Ui.LINE, 9, this));
                    } else Ui.toast(this, "点赞失败：" + r.msg);
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    liking = false;
                    likeBtn.setEnabled(true);
                    Ui.toast(this, "点赞失败：" + e.getMessage());
                });
            }
        });
    }

    private void doCollect() {
        if (!Prefs.loggedIn()) {
            Ui.toast(this, "登录后才能收藏");
            startActivity(new Intent(this, LoginActivity.class));
            return;
        }
        final boolean target = !post.collected;
        Ui.bg(() -> {
            try {
                Http.Resp r = Api.collectPost(postId, !target);
                Ui.ui(() -> {
                    if (r.ok()) {
                        post.collected = target;
                        collectBtn.setText(collectLabel());
                        collectBtn.setTextColor(post.collected ? Ui.GOLD : Ui.TEXT);
                        Ui.toast(this, post.collected ? "已收藏" : "已取消收藏");
                    } else Ui.toast(this, "收藏失败：" + r.msg);
                });
            } catch (Exception e) {
                Ui.ui(() -> Ui.toast(this, "收藏失败：" + e.getMessage()));
            }
        });
    }

    private void toggleAuthorFollow() {
        if (!Prefs.loggedIn()) {
            startActivity(new Intent(this, LoginActivity.class));
            return;
        }
        final boolean target = !post.authorFollowing;
        Ui.bg(() -> {
            try {
                Http.Resp r = Api.followUser(post.authorUid, target);
                Ui.ui(() -> {
                    if (r.ok()) {
                        post.authorFollowing = target;
                        if (authorFollowBtn != null) {
                            authorFollowBtn.setText(target ? "已关注" : "+ 关注");
                            authorFollowBtn.setTextColor(target ? Ui.SUB : Ui.ACCENT);
                        }
                        Ui.toast(this, target ? "已关注作者" : "已取消关注");
                    } else Ui.toast(this, "操作失败：" + r.msg);
                });
            } catch (Exception e) {
                Ui.ui(() -> Ui.toast(this, "操作失败：" + e.getMessage()));
            }
        });
    }

    private void writeReply() {
        writeReply("", "", "");
    }

    private void writeReply(String replyId, String rootId, String targetName) {
        if (!Prefs.loggedIn()) {
            Ui.toast(this, "登录后才能评论");
            startActivity(new Intent(this, LoginActivity.class));
            return;
        }
        composeImages.clear();
        composeEmojis.clear();
        composeReplyId = replyId == null ? "" : replyId;
        composeRootId = rootId == null ? "" : rootId;

        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 12), Ui.dp(this, 4), Ui.dp(this, 12), Ui.dp(this, 4));
        composeInput = new EditText(this);
        composeInput.setHint(targetName.isEmpty() ? "说点什么…" : ("回复 @" + targetName));
        Ui.textSize(composeInput, 11);
        composeInput.setMinLines(2);
        composeInput.setMaxLines(5);
        box.addView(composeInput);
        composeStatus = Ui.text(this, "附件：无", 9, Ui.SUB);
        composeStatus.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        box.addView(composeStatus);

        LinearLayout tools = Ui.row(this);
        tools.setPadding(0, Ui.dp(this, 4), 0, 0);
        addTool(tools, "图片", v -> pickCommentImage(false));
        addTool(tools, "表情", v -> emojiDialog());
        addTool(tools, "附UID", v -> appendUid());
        box.addView(tools);

        ScrollView composeScroll = new ScrollView(this);
        composeScroll.addView(box);
        composeDialog = Lang.builder(this)
                .setTitle(targetName.isEmpty() ? "写评论" : ("回复 " + targetName))
                .setView(composeScroll)
                .setPositiveButton("发送", null)
                .setNegativeButton("取消", null)
                .create();
        composeDialog.show();
        composeDialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> sendCompose());
    }

    private void addTool(LinearLayout row, String label, View.OnClickListener l) {
        TextView t = Ui.text(this, label, 10, Ui.ACCENT);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 8, this));
        t.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
        LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(this, 30), 1);
        lp.rightMargin = Ui.dp(this, 4);
        t.setOnClickListener(l);
        row.addView(t, lp);
    }

    private void appendUid() {
        String uid = Prefs.get("uid", "");
        if (uid.isEmpty() || composeInput == null) return;
        String cur = composeInput.getText().toString();
        if (cur.contains("UID:" + uid)) return;
        composeInput.append((cur.isEmpty() ? "" : "\n") + "UID:" + uid);
        composeInput.setSelection(composeInput.getText().length());
    }

    private void pickCommentImage(boolean emoji) {
        pickingEmoji = emoji;
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(i, emoji ? "选择表情图" : "选择评论图片"), 3001);
        } catch (Exception e) {
            Ui.toast(this, "没有找到图库应用");
        }
    }

    private void emojiDialog() {
        String[] sys = {"😀", "😁", "😂", "🤣", "😊", "🥰", "😍", "🤔", "😭", "😡", "👍", "👏", "🎉", "❤️", "⭐", "🔥", "🍀", "🌈"};
        LinearLayout box = Ui.col(this);
        LinearLayout row = Ui.row(this);
        for (String e : sys) {
            TextView t = Ui.text(this, e, 18, Ui.TEXT);
            t.setGravity(Gravity.CENTER);
            t.setPadding(Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 2));
            t.setOnClickListener(v -> {
                if (composeInput != null) composeInput.getText().insert(composeInput.getSelectionStart(), e);
            });
            row.addView(t);
            if (row.getChildCount() >= 6) {
                box.addView(row);
                row = Ui.row(this);
            }
        }
        if (row.getChildCount() > 0) box.addView(row);
        TextView mine = Ui.text(this, "我的表情图：" + composeEmojis.size() + " 张已选（随评论内嵌）", 9, Ui.SUB);
        mine.setPadding(0, Ui.dp(this, 5), 0, 0);
        box.addView(mine);
        LinearLayout savedRow = Ui.row(this);
        String saved = Prefs.get("custom_emojis", "");
        if (!saved.isEmpty()) {
            for (String url : saved.split("\n")) {
                if (url.trim().isEmpty()) continue;
                ImageView iv = new ImageView(this);
                iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                iv.setBackgroundColor(Ui.CARD2);
                LinearLayout.LayoutParams ilp = Ui.lp(Ui.dp(this, 30), Ui.dp(this, 30));
                ilp.rightMargin = Ui.dp(this, 4);
                savedRow.addView(iv, ilp);
                ImageLoader.load(url.trim(), iv, Ui.dp(this, 30));
                final String u = url.trim();
                iv.setOnClickListener(v -> {
                    if (!composeEmojis.contains(u)) composeEmojis.add(u);
                    updateComposeStatus();
                    Ui.toast(this, "已添加表情");
                });
            }
            box.addView(savedRow);
        }
        TextView up = Ui.text(this, "＋ 上传自定义表情", 10, Ui.ACCENT);
        up.setPadding(0, Ui.dp(this, 6), 0, 0);
        up.setOnClickListener(v -> pickCommentImage(true));
        box.addView(up);
        TextView clear = Ui.text(this, "清空已保存的表情图", 9, Ui.SUB);
        clear.setPadding(0, Ui.dp(this, 4), 0, 0);
        clear.setOnClickListener(v -> {
            Prefs.set("custom_emojis", "");
            Ui.toast(this, "已清空");
        });
        box.addView(clear);
        ScrollView emojiScroll = new ScrollView(this);
        emojiScroll.addView(box);
        Lang.builder(this).setTitle("表情").setView(emojiScroll).setPositiveButton("关闭", null).show();
    }

    private void sendCompose() {
        if (composeInput == null) return;
        String text = composeInput.getText().toString().trim();
        if (text.isEmpty() && composeImages.isEmpty() && composeEmojis.isEmpty()) {
            Ui.toast(this, "请输入内容或添加图片/表情");
            return;
        }
        final String replyId = composeReplyId;
        final String rootId = composeRootId;
        final List<String> images = new ArrayList<>(composeImages);
        final List<String> emojis = new ArrayList<>(composeEmojis);
        if (composeDialog != null) composeDialog.dismiss();
        Ui.bg(() -> {
            try {
                // releaseReply 的 content 必须是纯文本；structured_content 必须是 [{"insert":...}] 数组。
                // 传 HTML 或 {"ops":...} 服务端都会返回“内容错误”。
                JSONArray ops = new JSONArray();
                JSONObject op = new JSONObject();
                op.put("insert", text);
                ops.put(op);
                for (String im : images) {
                    JSONObject img = new JSONObject();
                    JSONObject ins = new JSONObject();
                    ins.put("image", im);
                    img.put("insert", ins);
                    ops.put(img);
                }
                for (String e : emojis) {
                    JSONObject img = new JSONObject();
                    JSONObject ins = new JSONObject();
                    ins.put("image", e);
                    img.put("insert", ins);
                    ops.put(img);
                }
                JSONObject tail = new JSONObject();
                tail.put("insert", "\n");
                ops.put(tail);
                Http.Resp r = Api.reply(postId, text, ops.toString(), replyId, rootId, images);
                Ui.ui(() -> {
                    if (r.ok()) {
                        Ui.toast(this, "评论成功");
                        loadReplies(true);
                    } else Ui.toast(this, r.code == -10001
                            ? "评论失败：服务端拒绝请求（-10001），请先在官方客户端确认账号评论权限"
                            : "评论失败：" + (r.msg.isEmpty() ? ("错误码 " + r.code) : r.msg));
                });
            } catch (Exception e) {
                Ui.ui(() -> Ui.toast(this, "评论失败：" + e.getMessage()));
            }
        });
    }

    private void updateComposeStatus() {
        if (composeStatus == null) return;
        int n = composeImages.size() + composeEmojis.size();
        composeStatus.setText(n == 0 ? "附件：无" : ("附件：" + composeImages.size() + " 张图片"
                + (composeEmojis.isEmpty() ? "" : "，" + composeEmojis.size() + " 个表情图")));
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != 3001 || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        final Uri uri = data.getData();
        final boolean emoji = pickingEmoji;
        Ui.toast(this, "正在上传…");
        Ui.bg(() -> {
            try {
                java.io.File f = Api.copyToCache(this, uri);
                String url = Api.uploadImage(f);
                Ui.ui(() -> {
                    if (emoji) {
                        composeEmojis.add(url);
                        String saved = Prefs.get("custom_emojis", "");
                        if (!saved.contains(url)) {
                            Prefs.set("custom_emojis", saved.isEmpty() ? url : saved + "\n" + url);
                        }
                    } else composeImages.add(url);
                    updateComposeStatus();
                    Ui.toast(this, "已添加" + (emoji ? "表情" : "图片"));
                });
            } catch (Exception e) {
                Ui.ui(() -> Ui.toast(this, "上传失败：" + e.getMessage()));
            }
        });
    }

    private void toggleReadLater() {
        if (ReadLater.contains(post.id)) {
            ReadLater.remove(post.id);
            Ui.toast(this, "已移出稍后读");
        } else {
            ReadLater.add(post);
            Ui.toast(this, "已加入稍后读");
        }
    }

    private void copyBody() {
        String title = post.title == null ? "" : post.title.trim();
        String body = "";
        try {
            body = Html.fromHtml(post.content == null ? "" : post.content).toString().trim();
        } catch (Exception ignored) {
        }
        String text = (title.isEmpty() ? "" : title + "\n\n") + body;
        if (text.trim().isEmpty()) {
            Ui.toast(this, "帖子没有可复制的正文");
            return;
        }
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("米游社帖子正文", text));
            Ui.toast(this, "标题和正文已复制");
        } catch (Exception e) {
            Ui.toast(this, "复制失败");
        }
    }

    private void copyLink() {
        String url = Http.web() + Community.postPath() + postId;
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("米游社帖子", url));
            Ui.toast(this, "链接已复制：" + url);
        } catch (Exception e) {
            Ui.toast(this, url);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }
}
