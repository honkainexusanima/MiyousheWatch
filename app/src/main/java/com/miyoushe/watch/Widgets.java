package com.miyoushe.watch;

import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.List;

/** 通用表盘控件：顶栏、帖子卡片、消息卡片、横向 chip 组。 */
public final class Widgets {

    public static LinearLayout topBar(Activity a, String title, String right, View.OnClickListener onRight) {
        LinearLayout bar = Ui.row(a);
        bar.setPadding(Ui.dp(a, 10), Ui.dp(a, 6), Ui.dp(a, 10), Ui.dp(a, 6));
        bar.setBackgroundColor(Ui.BG);
        TextView t = Ui.bold(a, title, 17, Ui.TEXT);
        bar.addView(t, Ui.lp(0, Ui.dp(a, 40), 1));
        if (right != null) {
            TextView r = Ui.text(a, right, 12, Ui.ACCENT);
            r.setPadding(Ui.dp(a, 8), Ui.dp(a, 6), 0, Ui.dp(a, 6));
            if (onRight != null) r.setOnClickListener(onRight);
            bar.addView(r);
        }
        return bar;
    }


    /** 帖子统计行：大拇指数 + 评论数（图标取自米游社资源包）+ 时间。 */
    public static LinearLayout statsRow(Activity a, int likeNum, int replyNum, String time, int size) {
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, Ui.dp(a, 5), 0, 0);
        if (likeNum > 0) {
            row.addView(Icons.view(a, R.drawable.ic_like_s, size - 1, Ui.SUB),
                    Ui.lp(Ui.dp(a, size - 1), Ui.dp(a, size - 1)));
            row.addView(meta(a, String.valueOf(likeNum), size, 2, 6));
        }
        if (replyNum > 0) {
            row.addView(Icons.view(a, R.drawable.ic_comment_s, size - 1, Ui.SUB),
                    Ui.lp(Ui.dp(a, size - 1), Ui.dp(a, size - 1)));
            row.addView(meta(a, String.valueOf(replyNum), size, 2, 6));
        }
        if (time != null && !time.isEmpty()) row.addView(meta(a, time, size, 0, 0));
        return row;
    }

    private static TextView meta(Activity a, String text, int size, int left, int right) {
        TextView t = Ui.text(a, text, size, Ui.SUB);
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(a, left);
        lp.rightMargin = Ui.dp(a, right);
        t.setLayoutParams(lp);
        return t;
    }

    public static LinearLayout section(Activity a, String title, String action, View.OnClickListener l) {
        LinearLayout row = Ui.row(a);
        row.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 6));
        TextView t = Ui.bold(a, title, 13, Ui.SUB);
        row.addView(t, Ui.lp(0, Ui.dp(a, 28), 1));
        if (action != null) {
            TextView r = Ui.text(a, action, 12, Ui.ACCENT);
            r.setOnClickListener(l);
            row.addView(r);
        }
        return row;
    }

    public static LinearLayout chipRow(Activity a) {
        HorizontalScrollView hs = new HorizontalScrollView(a);
        hs.setHorizontalScrollBarEnabled(false);
        LinearLayout row = Ui.row(a);
        row.setPadding(0, 0, Ui.dp(a, 6), 0);
        hs.addView(row);
        LinearLayout wrap = Ui.col(a);
        wrap.addView(hs, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(a, 44)));
        wrap.setTag(row);
        return wrap;
    }

    public static LinearLayout chipContainer(LinearLayout wrap) {
        return (LinearLayout) wrap.getTag();
    }

    public static TextView addChip(LinearLayout container, Activity a, String label, boolean selected,
                                   View.OnClickListener click) {
        TextView t = Ui.chip(a, label);
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT, Ui.dp(a, 32));
        lp.rightMargin = Ui.dp(a, 6);
        t.setLayoutParams(lp);
        Ui.selectChip(t, selected, a);
        t.setOnClickListener(click);
        container.addView(t);
        return t;
    }

    public static View postCard(Activity a, Model.Post p, View.OnClickListener click) {
        return postCard(a, p, click, null);
    }

    public static View postCard(Activity a, Model.Post p, View.OnClickListener click,
                                View.OnClickListener delete) {
        LinearLayout card = Ui.col(a);
        card.setBackground(Ui.round(Ui.CARD, 14, a));
        card.setPadding(Ui.dp(a, 9), Ui.dp(a, 9), Ui.dp(a, 9), Ui.dp(a, 9));
        LinearLayout.LayoutParams clp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = Ui.dp(a, 8);
        card.setLayoutParams(clp);

        if (!p.cover.isEmpty()) {
            FrameLayout coverWrap = new FrameLayout(a);
            ImageView iv = new ImageView(a);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundColor(Ui.CARD2);
            int w = Ui.screenWidth(a) - Ui.dp(a, 38);
            int h = Math.max(Ui.dp(a, 80), (int) (w * 9f / 16f));
            coverWrap.addView(iv, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, h));
            ImageLoader.load(p.cover, iv, w);
            if (p.viewType == 5 || !p.videoUrl.isEmpty()) {
                LinearLayout badge = Ui.row(a);
                badge.setGravity(Gravity.CENTER_VERTICAL);
                badge.setPadding(Ui.dp(a, 6), Ui.dp(a, 2), Ui.dp(a, 7), Ui.dp(a, 2));
                badge.setBackground(Ui.round(0xB3000000, 7, a));
                badge.addView(Icons.view(a, R.drawable.ic_play, 9, Color.WHITE),
                        Ui.lp(Ui.dp(a, 9), Ui.dp(a, 9)));
                TextView badgeText = Ui.text(a, "视频", 10, Color.WHITE);
                LinearLayout.LayoutParams btlp = Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                btlp.leftMargin = Ui.dp(a, 3);
                badge.addView(badgeText, btlp);
                FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.RIGHT);
                blp.setMargins(0, 0, Ui.dp(a, 6), Ui.dp(a, 6));
                coverWrap.addView(badge, blp);
            }
            card.addView(coverWrap, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, h));
            LinearLayout.LayoutParams gap = Ui.lp(1, Ui.dp(a, 7));
            card.addView(new View(a), gap);
        }

        TextView title = Ui.bold(a, p.title.isEmpty() ? Api.htmlToText(p.content) : p.title, 14, Ui.TEXT);
        title.setMaxLines(3);
        title.setEllipsize(TextUtils.TruncateAt.END);
        card.addView(title);

        LinearLayout meta = Ui.row(a);
        meta.setPadding(0, Ui.dp(a, 6), 0, 0);
        if (!p.avatar.isEmpty()) {
            ImageView av = new ImageView(a);
            av.setScaleType(ImageView.ScaleType.CENTER_CROP);
            av.setBackground(Ui.round(Ui.CARD2, 10, a));
            meta.addView(av, Ui.lp(Ui.dp(a, 20), Ui.dp(a, 20)));
            ImageLoader.load(p.avatar, av, Ui.dp(a, 20));
            av.setOnClickListener(v -> Ui.openUser(a, p.authorUid, p.author));
        }
        TextView author = Ui.text(a, p.author.isEmpty() ? "米游社" : p.author, 11, Ui.SUB);
        LinearLayout.LayoutParams alp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        alp.leftMargin = Ui.dp(a, 5);
        meta.addView(author, alp);
        if (!p.forum.isEmpty()) {
            TextView f = Ui.text(a, p.forum, 10, Ui.ACCENT);
            meta.addView(f);
        }
        card.addView(meta);

        if (p.replyNum > 0 || p.likeNum > 0) {
            card.addView(statsRow(a, p.likeNum, p.replyNum, p.time, 10));
        } else if (!p.time.isEmpty()) {
            TextView stats = Ui.text(a, p.time, 10, Ui.SUB);
            stats.setPadding(0, Ui.dp(a, 5), 0, 0);
            card.addView(stats);
        }

        if (delete != null) {
            TextView del = Ui.text(a, "删除本帖", 9, Ui.RED);
            del.setGravity(Gravity.RIGHT);
            del.setPadding(0, Ui.dp(a, 6), Ui.dp(a, 2), 0);
            LinearLayout.LayoutParams dlp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            card.addView(del, dlp);
            del.setOnClickListener(delete);
        }

        card.setOnClickListener(click);
        return card;
    }

    public static View instantCard(Activity a, Model.Instant in, View.OnClickListener click) {
        LinearLayout card = Ui.col(a);
        card.setBackground(Ui.round(Ui.CARD, 14, a));
        card.setPadding(Ui.dp(a, 9), Ui.dp(a, 8), Ui.dp(a, 9), Ui.dp(a, 8));
        LinearLayout.LayoutParams clp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = Ui.dp(a, 8);
        card.setLayoutParams(clp);

        LinearLayout head = Ui.row(a);
        if (!in.avatar.isEmpty()) {
            ImageView av = new ImageView(a);
            av.setScaleType(ImageView.ScaleType.CENTER_CROP);
            av.setBackground(Ui.round(Ui.CARD2, 10, a));
            head.addView(av, Ui.lp(Ui.dp(a, 22), Ui.dp(a, 22)));
            ImageLoader.load(in.avatar, av, Ui.dp(a, 22));
            av.setOnClickListener(v -> Ui.openUser(a, in.uid, in.author));
        }
        LinearLayout nameBox = Ui.col(a);
        LinearLayout.LayoutParams nlp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        nlp.leftMargin = Ui.dp(a, 6);
        nameBox.addView(Ui.bold(a, in.author.isEmpty() ? "我的动态" : in.author, 11, Ui.TEXT));
        TextView kind = Ui.text(a, in.quotePostId.isEmpty() ? "动态" : "转发帖子", 9, Ui.ACCENT);
        kind.setPadding(0, Ui.dp(a, 1), 0, 0);
        nameBox.addView(kind);
        head.addView(nameBox, nlp);
        if (!in.time.isEmpty()) head.addView(Ui.text(a, in.time, 9, Ui.SUB));
        card.addView(head);

        String bodyText = in.content;
        if (bodyText.isEmpty()) bodyText = in.images.isEmpty() ? "（无正文）" : "（图片动态）";
        TextView body = Ui.text(a, bodyText, 12, Ui.TEXT);
        body.setMaxLines(4);
        body.setEllipsize(TextUtils.TruncateAt.END);
        body.setPadding(0, Ui.dp(a, 6), 0, 0);
        card.addView(body);

        if (!in.images.isEmpty()) {
            FrameLayout imageWrap = new FrameLayout(a);
            ImageView iv = new ImageView(a);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundColor(Ui.CARD2);
            int w = Ui.screenWidth(a) - Ui.dp(a, 38);
            int h = Math.max(Ui.dp(a, 70), (int) (w * 9f / 16f));
            imageWrap.addView(iv, new FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, h));
            ImageLoader.load(in.images.get(0), iv, w);
            if (in.images.size() > 1) {
                TextView count = Ui.text(a, "图 " + in.images.size(), 9, Color.WHITE);
                count.setPadding(Ui.dp(a, 6), Ui.dp(a, 2), Ui.dp(a, 6), Ui.dp(a, 2));
                count.setBackground(Ui.round(0xB3000000, 7, a));
                FrameLayout.LayoutParams clp2 = new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.RIGHT);
                clp2.setMargins(0, 0, Ui.dp(a, 6), Ui.dp(a, 6));
                imageWrap.addView(count, clp2);
            }
            LinearLayout.LayoutParams ilp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, h);
            ilp.topMargin = Ui.dp(a, 7);
            card.addView(imageWrap, ilp);
        }

        if (!in.quoteTitle.isEmpty() || !in.quoteContent.isEmpty() || !in.quoteAuthor.isEmpty()) {
            LinearLayout quote = Ui.col(a);
            quote.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 9, a));
            quote.setPadding(Ui.dp(a, 8), Ui.dp(a, 6), Ui.dp(a, 8), Ui.dp(a, 6));
            LinearLayout.LayoutParams qlp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            qlp.topMargin = Ui.dp(a, 7);
            quote.setLayoutParams(qlp);
            quote.addView(Ui.text(a, "引用原帖", 9, Ui.ACCENT));
            if (!in.quoteTitle.isEmpty()) {
                TextView qt = Ui.bold(a, in.quoteTitle, 12, Ui.TEXT);
                qt.setMaxLines(2);
                qt.setEllipsize(TextUtils.TruncateAt.END);
                qt.setPadding(0, Ui.dp(a, 2), 0, 0);
                quote.addView(qt);
            }
            if (!in.quoteAuthor.isEmpty()) {
                quote.addView(Ui.text(a, in.quoteAuthor, 9, Ui.SUB));
            }
            if (!in.quoteContent.isEmpty() && !in.quoteContent.equals(in.content)) {
                TextView qc = Ui.text(a, in.quoteContent, 10, Ui.SUB);
                qc.setMaxLines(3);
                qc.setEllipsize(TextUtils.TruncateAt.END);
                qc.setPadding(0, Ui.dp(a, 3), 0, 0);
                quote.addView(qc);
            }
            if (!in.quoteCover.isEmpty()) {
                ImageView qiv = new ImageView(a);
                qiv.setScaleType(ImageView.ScaleType.CENTER_CROP);
                qiv.setBackgroundColor(Ui.CARD);
                int qw = Ui.screenWidth(a) - Ui.dp(a, 56);
                int qh = Math.max(Ui.dp(a, 52), (int) (qw * 9f / 16f));
                LinearLayout.LayoutParams qilp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, qh);
                qilp.topMargin = Ui.dp(a, 4);
                quote.addView(qiv, qilp);
                ImageLoader.load(in.quoteCover, qiv, qw);
            }
            card.addView(quote);
        }

        if (in.likeNum > 0 || in.replyNum > 0) {
            card.addView(statsRow(a, in.likeNum, in.replyNum, null, 9));
        }
        card.setOnClickListener(click);
        return card;
    }

    public static View noticeCard(Activity a, Model.Notice n, View.OnClickListener click) {
        LinearLayout card = Ui.col(a);
        card.setBackground(Ui.round(Ui.CARD, 12, a));
        card.setPadding(Ui.dp(a, 9), Ui.dp(a, 8), Ui.dp(a, 9), Ui.dp(a, 8));
        LinearLayout.LayoutParams clp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = Ui.dp(a, 7);
        card.setLayoutParams(clp);
        LinearLayout head = Ui.row(a);
        if (!n.avatar.isEmpty()) {
            ImageView av = new ImageView(a);
            av.setScaleType(ImageView.ScaleType.CENTER_CROP);
            head.addView(av, Ui.lp(Ui.dp(a, 22), Ui.dp(a, 22)));
            ImageLoader.load(n.avatar, av, Ui.dp(a, 22));
            av.setOnClickListener(v -> Ui.openUser(a, n.uid, n.user));
        }
        TextView who = Ui.bold(a, n.user.isEmpty() ? "米游社" : n.user, 12, Ui.TEXT);
        LinearLayout.LayoutParams wlp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        wlp.leftMargin = Ui.dp(a, 6);
        head.addView(who, wlp);
        if (!n.time.isEmpty()) head.addView(Ui.text(a, n.time, 10, Ui.SUB));
        card.addView(head);
        if (!n.content.isEmpty()) {
            TextView body = Ui.text(a, n.content, 12, Ui.SUB);
            body.setMaxLines(4);
            body.setEllipsize(TextUtils.TruncateAt.END);
            body.setPadding(0, Ui.dp(a, 4), 0, 0);
            CopyText.attach(body);
            card.addView(body);
        }
        if (!n.postTitle.isEmpty()) {
            TextView pt = Ui.text(a, "原文：" + n.postTitle, 10, Ui.ACCENT);
            pt.setPadding(0, Ui.dp(a, 4), 0, 0);
            card.addView(pt);
        }
        card.setOnClickListener(click);
        return card;
    }


    public static View userRow(Activity a, Model.User u, View.OnClickListener click) {
        LinearLayout row = Ui.row(a);
        row.setBackground(Ui.round(Ui.CARD, 10, a));
        row.setPadding(Ui.dp(a, 8), Ui.dp(a, 7), Ui.dp(a, 8), Ui.dp(a, 7));
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(a, 6);
        row.setLayoutParams(lp);
        ImageView av = avatar(a, u.avatar, 34);
        row.addView(av, Ui.lp(Ui.dp(a, 34), Ui.dp(a, 34)));
        LinearLayout info = Ui.col(a);
        LinearLayout.LayoutParams ilp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        ilp.leftMargin = Ui.dp(a, 7);
        info.addView(Ui.bold(a, u.nickname.isEmpty() ? "米游社用户" : u.nickname, 12, Ui.TEXT));
        info.addView(Ui.text(a, (u.signature.isEmpty() ? "Lv." + u.level : u.signature), 9, Ui.SUB));
        row.addView(info, ilp);
        row.setOnClickListener(click);
        return row;
    }

    public static View topicCard(Activity a, Model.Topic t, View.OnClickListener click) {
        LinearLayout card = Ui.col(a);
        card.setBackground(Ui.round(Ui.CARD, 12, a));
        LinearLayout.LayoutParams clp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = Ui.dp(a, 8);
        card.setLayoutParams(clp);
        if (!t.cover.isEmpty()) {
            ImageView iv = new ImageView(a);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundColor(Ui.CARD2);
            int w = Ui.screenWidth(a) - Ui.dp(a, 20);
            int h = Math.max(Ui.dp(a, 64), (int) (w * 9f / 16f));
            card.addView(iv, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, h));
            ImageLoader.load(t.cover, iv, w);
        }
        LinearLayout body = Ui.col(a);
        body.setPadding(Ui.dp(a, 9), Ui.dp(a, 7), Ui.dp(a, 9), Ui.dp(a, 8));
        body.addView(Ui.bold(a, "#" + t.name, 14, Ui.TEXT));
        if (!t.desc.isEmpty()) {
            TextView d = Ui.text(a, t.desc, 10, Ui.SUB);
            d.setMaxLines(2);
            d.setEllipsize(TextUtils.TruncateAt.END);
            body.addView(d);
        }
        body.addView(Ui.text(a, "浏览 " + t.viewNum + "  ·  讨论 " + t.discussNum + (t.postNum > 0 ? "  ·  帖子 " + t.postNum : ""), 9, Ui.ACCENT));
        card.addView(body);
        card.setOnClickListener(click);
        return card;
    }

    public static View collectionCard(Activity a, Model.Collection c, View.OnClickListener click) {
        LinearLayout row = Ui.row(a);
        row.setBackground(Ui.round(Ui.CARD, 11, a));
        row.setPadding(Ui.dp(a, 8), Ui.dp(a, 7), Ui.dp(a, 8), Ui.dp(a, 7));
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(a, 7);
        row.setLayoutParams(lp);
        if (!c.cover.isEmpty()) {
            ImageView iv = new ImageView(a);
            iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
            iv.setBackgroundColor(Ui.CARD2);
            row.addView(iv, Ui.lp(Ui.dp(a, 48), Ui.dp(a, 48)));
            ImageLoader.load(c.cover, iv, Ui.dp(a, 48));
        }
        LinearLayout info = Ui.col(a);
        LinearLayout.LayoutParams ilp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        ilp.leftMargin = Ui.dp(a, 8);
        info.addView(Ui.bold(a, c.name.isEmpty() ? "未命名合集" : c.name, 12, Ui.TEXT));
        TextView d = Ui.text(a, c.desc.isEmpty() ? "合集" : c.desc, 9, Ui.SUB);
        d.setMaxLines(2);
        info.addView(d);
        info.addView(Ui.text(a, "帖子 " + c.postNum + "  ·  浏览 " + c.viewNum, 9, Ui.ACCENT));
        row.addView(info, ilp);
        row.setOnClickListener(click);
        return row;
    }

    public static View replyCard(Activity a, Model.Reply r, View.OnClickListener click) {
        LinearLayout card = Ui.col(a);
        card.setBackground(Ui.round(Ui.CARD, 10, a));
        card.setPadding(Ui.dp(a, 9), Ui.dp(a, 8), Ui.dp(a, 9), Ui.dp(a, 8));
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(a, 7);
        card.setLayoutParams(lp);
        LinearLayout head = Ui.row(a);
        if (!r.avatar.isEmpty()) {
            ImageView av = avatar(a, r.avatar, 20);
            head.addView(av, Ui.lp(Ui.dp(a, 20), Ui.dp(a, 20)));
            av.setOnClickListener(v -> Ui.openUser(a, r.uid, r.user));
        }
        TextView who = Ui.text(a, r.user.isEmpty() ? "我" : r.user, 10, Ui.SUB);
        LinearLayout.LayoutParams wlp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        wlp.leftMargin = Ui.dp(a, 5);
        head.addView(who, wlp);
        head.addView(Ui.text(a, r.time, 9, Ui.SUB));
        card.addView(head);
        if (!r.ip.isEmpty()) {
            TextView ipLine = Ui.text(a, "IP 属地 " + r.ip, 9, Ui.SUB);
            ipLine.setPadding(Ui.dp(a, 25), 0, 0, 0);
            card.addView(ipLine);
        }
        TextView body = Ui.text(a, r.content.isEmpty() ? "（图片回复）" : r.content, 11, Ui.TEXT);
        body.setMaxLines(4);
        body.setPadding(0, Ui.dp(a, 5), 0, 0);
        card.addView(body);
        card.addView(Ui.text(a, "查看原帖 #" + r.postId, 9, Ui.ACCENT));
        card.setOnClickListener(click);
        return card;
    }

    /** 分页底部：还有下一页时显示可点击的「加载更多」，否则显示到底提示。 */
    public static View pagerFooter(Activity a, boolean last, View.OnClickListener more) {
        if (last) {
            TextView t = Ui.text(a, "— 已经到底了 —", 9, Ui.SUB);
            t.setGravity(Gravity.CENTER);
            t.setPadding(0, Ui.dp(a, 8), 0, Ui.dp(a, 8));
            return t;
        }
        TextView t = Ui.text(a, "加载更多", 11, Ui.ACCENT);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(a, 10), 0, Ui.dp(a, 10));
        t.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 9, a));
        t.setOnClickListener(more);
        return t;
    }
    public static View loading(Activity a, String text) {
        LinearLayout row = Ui.row(a);
        row.setGravity(Gravity.CENTER);
        row.setPadding(0, Ui.dp(a, 14), 0, Ui.dp(a, 14));
        TextView dots = Ui.text(a, "●  ●  ●", 9, Ui.ACCENT);
        dots.setGravity(Gravity.CENTER);
        row.addView(dots);
        TextView t = Ui.text(a, text == null ? "加载中…" : text, 12, Ui.SUB);
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = Ui.dp(a, 6);
        row.addView(t, lp);
        return row;
    }

    public static View hint(Activity a, String text, String action, View.OnClickListener l) {
        LinearLayout box = Ui.col(a);
        box.setGravity(Gravity.CENTER);
        box.setPadding(Ui.dp(a, 14), Ui.dp(a, 24), Ui.dp(a, 14), Ui.dp(a, 24));
        TextView t = Ui.text(a, text, 12, Ui.SUB);
        t.setGravity(Gravity.CENTER);
        box.addView(t);
        if (action != null) {
            TextView b = Ui.text(a, action, 12, Ui.ACCENT);
            b.setGravity(Gravity.CENTER);
            b.setPadding(0, Ui.dp(a, 10), 0, 0);
            b.setOnClickListener(l);
            box.addView(b);
        }
        return box;
    }

    public static View bigButton(Activity a, String text, int color, View.OnClickListener l) {
        TextView b = Ui.bold(a, text, 14, Color.WHITE);
        b.setGravity(Gravity.CENTER);
        b.setPadding(Ui.dp(a, 10), Ui.dp(a, 11), Ui.dp(a, 10), Ui.dp(a, 11));
        GradientDrawable bg = Ui.round(color, 12, a);
        b.setBackground(bg);
        b.setOnClickListener(l);
        return b;
    }

    public static ImageView avatar(Activity a, String url, int dp) {
        ImageView iv = new ImageView(a);
        iv.setScaleType(ImageView.ScaleType.CENTER_CROP);
        iv.setBackground(Ui.round(Ui.CARD2, 12, a));
        ImageLoader.load(url, iv, Ui.dp(a, dp));
        return iv;
    }
}
