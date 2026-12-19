package com.miyoushe.desktop;

import org.json.JSONObject;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.text.html.HTMLEditorKit;
import java.awt.*;
import java.util.List;

/** 帖子详情窗口：正文、图片、点赞收藏、评论与回复。 */
public final class PostWindow extends JFrame {
    private final String postId;
    private final JPanel body = new JPanel();
    private final JLabel title = Ui.label("", 20, Ui.TEXT, true);
    private final JLabel meta = Ui.label("", 12, Ui.SUB);
    private final JTextPane content = new JTextPane();
    private final JPanel images = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
    private final JPanel replyList = new JPanel();
    private final JTextArea input = Ui.area("", 2);
    private Model.Post post;
    private JButton likeBtn;
    private JButton collectBtn;
    private String replyTo = "";

    public PostWindow(Component parent, String postId) {
        super("帖子详情");
        this.postId = postId;
        setSize(900, 720);
        setMinimumSize(new Dimension(720, 560));
        setLocationRelativeTo(parent);
        getContentPane().setBackground(Ui.BG);

        body.setLayout(new BoxLayout(body, BoxLayout.Y_AXIS));
        body.setBackground(Ui.BG);
        body.setBorder(new EmptyBorder(18, 22, 18, 22));

        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        meta.setAlignmentX(Component.LEFT_ALIGNMENT);

        content.setEditable(false);
        content.setOpaque(false);
        content.setEditorKit(new HTMLEditorKit());
        content.setBorder(null);
        content.setAlignmentX(Component.LEFT_ALIGNMENT);

        images.setOpaque(false);
        images.setAlignmentX(Component.LEFT_ALIGNMENT);

        replyList.setLayout(new BoxLayout(replyList, BoxLayout.Y_AXIS));
        replyList.setOpaque(false);
        replyList.setAlignmentX(Component.LEFT_ALIGNMENT);

        body.add(title);
        body.add(Box.createVerticalStrut(8));
        body.add(meta);
        body.add(Box.createVerticalStrut(12));
        body.add(content);
        body.add(images);
        body.add(Box.createVerticalStrut(6));
        body.add(sectionTitle("评论"));
        body.add(replyList);

        JPanel bottom = new JPanel(new BorderLayout(8, 0));
        bottom.setBackground(Ui.CARD);
        bottom.setBorder(new EmptyBorder(10, 12, 10, 12));
        input.setRows(2);
        JButton send = Ui.button("发送", true);
        send.addActionListener(e -> sendReply());
        JPanel right = new JPanel(new BorderLayout());
        right.setOpaque(false);
        right.add(send, BorderLayout.SOUTH);
        bottom.add(new JScrollPane(input) {{ setBorder(null); getViewport().setOpaque(false); setOpaque(false); }},
                BorderLayout.CENTER);
        bottom.add(right, BorderLayout.EAST);

        add(Ui.scroll(body), BorderLayout.CENTER);
        add(bottom, BorderLayout.SOUTH);
        getRootPane().registerKeyboardAction(e -> dispose(),
                KeyStroke.getKeyStroke("ESCAPE"), JComponent.WHEN_IN_FOCUSED_WINDOW);
        load();
        setVisible(true);
    }

    private JComponent sectionTitle(String text) {
        JPanel p = new JPanel(new BorderLayout());
        p.setOpaque(false);
        p.setBorder(new EmptyBorder(14, 0, 8, 0));
        p.add(Ui.label(text, 15, Ui.TEXT, true), BorderLayout.WEST);
        p.setAlignmentX(Component.LEFT_ALIGNMENT);
        p.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
        return p;
    }

    private void load() {
        Ui.bg(() -> Api.postFull(postId), p -> {
            post = p;
            render();
        }, e -> {
            String msg = String.valueOf(e.getMessage());
            if (msg.contains("not exist")) msg = "原帖可能已被删除，或仅作者可见";
            title.setText("帖子读取失败");
            meta.setText(msg);
        });
    }

    private void render() {
        title.setText(post.title.isEmpty() ? "无标题" : post.title);
        meta.setText(post.author + "  ·  " + post.forum + "  ·  " + post.time
                + "  ·  " + post.viewNum + " 浏览");
        content.setText(html(post.content));
        content.setCaretPosition(0);

        images.removeAll();
        for (String url : post.images) {
            JLabel thumb = new JLabel();
            thumb.setPreferredSize(new Dimension(150, 150));
            thumb.setCursor(new Cursor(Cursor.HAND_CURSOR));
            final String u = url;
            thumb.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override public void mouseClicked(java.awt.event.MouseEvent e) { openImage(u); }
            });
            ImageCache.load(url, 150, 150, thumb::setIcon);
            images.add(thumb);
        }
        images.revalidate();
        images.repaint();

        JPanel bar = actionBar();
        if (body.getComponentCount() > 3 && body.getComponent(3) instanceof JPanel
                && ((JPanel) body.getComponent(3)).getClientProperty("bar") != null) {
            body.remove(3);
        }
        body.add(bar, 3);
        body.revalidate();
        body.repaint();

        loadReplies();
    }

    private JPanel actionBar() {
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        bar.setOpaque(false);
        bar.putClientProperty("bar", Boolean.TRUE);
        bar.setAlignmentX(Component.LEFT_ALIGNMENT);
        likeBtn = Ui.button("赞 " + post.likeNum, false);
        likeBtn.setForeground(post.liked ? Ui.ACCENT : Ui.TEXT);
        likeBtn.addActionListener(e -> toggleLike());
        collectBtn = Ui.button(post.collected ? "已收藏" : "收藏", false);
        collectBtn.setForeground(post.collected ? Ui.ACCENT : Ui.TEXT);
        collectBtn.addActionListener(e -> toggleCollect());
        JButton refresh = Ui.button("刷新", false);
        refresh.addActionListener(e -> load());
        bar.add(likeBtn);
        bar.add(collectBtn);
        bar.add(refresh);
        return bar;
    }

    private void toggleLike() {
        boolean target = !post.liked;
        Ui.bg(() -> Api.upvote(postId, target), r -> {
            if (r.ok()) {
                post.liked = target;
                post.likeNum += target ? 1 : -1;
                likeBtn.setText("赞 " + post.likeNum);
                likeBtn.setForeground(target ? Ui.ACCENT : Ui.TEXT);
            } else {
                Ui.error(this, r.msg);
            }
        }, e -> Ui.error(this, String.valueOf(e.getMessage())));
    }

    private void toggleCollect() {
        boolean cancel = post.collected;
        Ui.bg(() -> Api.collectPost(postId, cancel), r -> {
            if (r.ok()) {
                post.collected = !cancel;
                collectBtn.setText(post.collected ? "已收藏" : "收藏");
                collectBtn.setForeground(post.collected ? Ui.ACCENT : Ui.TEXT);
            } else {
                Ui.error(this, r.msg);
            }
        }, e -> Ui.error(this, String.valueOf(e.getMessage())));
    }

    private void loadReplies() {
        Ui.bg(() -> Api.replies(postId, "", "1"), page -> {
            replyList.removeAll();
            if (page.list.isEmpty()) {
                replyList.add(Ui.label("还没有评论", 13, Ui.SUB));
            }
            for (Model.Notice n : page.list) replyList.add(replyRow(n));
            replyList.revalidate();
            replyList.repaint();
        }, e -> {
            replyList.removeAll();
            replyList.add(Ui.label("评论加载失败：" + e.getMessage(), 13, Ui.DANGER));
            replyList.revalidate();
        });
    }

    private JComponent replyRow(Model.Notice n) {
        JPanel card = Ui.card(new BorderLayout(10, 6));
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 200));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);

        JLabel avatar = new JLabel();
        avatar.setPreferredSize(new Dimension(34, 34));
        if (n.avatar != null && !n.avatar.isEmpty()) ImageCache.load(n.avatar, 34, 34, avatar::setIcon);
        JPanel head = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        head.setOpaque(false);
        head.add(avatar);
        head.add(Ui.label(n.user, 13, Ui.TEXT, true));
        if (!n.ip.isEmpty()) head.add(Ui.label(n.ip, 11, Ui.SUB));
        head.add(Ui.label(n.time, 11, Ui.SUB));

        JTextArea text = new JTextArea(n.content);
        text.setEditable(false);
        text.setLineWrap(true);
        text.setWrapStyleWord(true);
        text.setOpaque(false);
        text.setForeground(Ui.TEXT);
        text.setFont(Ui.font(13, false));
        text.setBorder(null);

        JPanel actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        actions.setOpaque(false);
        JButton up = Ui.flat("赞 " + n.likeNum);
        up.addActionListener(e -> Ui.bg(() -> Api.upvoteReply(postId, n.id, n.liked), r -> {
            if (r.ok()) { n.liked = !n.liked; n.likeNum += n.liked ? 1 : -1; up.setText("赞 " + n.likeNum); }
        }, null));
        JButton re = Ui.flat("回复");
        re.addActionListener(e -> {
            replyTo = n.user;
            input.setText("@" + n.user + " ");
            input.requestFocusInWindow();
        });
        actions.add(up);
        actions.add(re);

        JPanel center = new JPanel(new BorderLayout(0, 4));
        center.setOpaque(false);
        center.add(head, BorderLayout.NORTH);
        center.add(text, BorderLayout.CENTER);
        center.add(actions, BorderLayout.SOUTH);
        card.add(center, BorderLayout.CENTER);
        return card;
    }

    private void sendReply() {
        String text = input.getText().trim();
        if (text.isEmpty()) return;
        if (!Auth.logged()) { Ui.error(this, "请先在「我的」里登录"); return; }
        String structured = replyTo.isEmpty() ? "" : "@" + replyTo + " ";
        input.setText("");
        Ui.bg(() -> Api.reply(postId, text, structured), r -> {
            if (r.ok()) {
                replyTo = "";
                loadReplies();
            } else {
                Ui.error(this, "发送失败：" + r.msg);
            }
        }, e -> Ui.error(this, "发送失败：" + e.getMessage()));
    }

    private void openImage(String url) {
        JDialog d = new JDialog(this, "图片", true);
        d.setSize(760, 620);
        d.setLocationRelativeTo(this);
        d.getContentPane().setBackground(Ui.BG);
        JLabel holder = new JLabel("", SwingConstants.CENTER);
        ImageCache.load(url, 740, 600, holder::setIcon);
        d.add(holder);
        d.setVisible(true);
    }

    private String html(String body) {
        String src = body == null ? "" : body;
        src = src.replaceAll("(?is)<img[^>]*>", "");
        if (!src.toLowerCase().contains("<p") && !src.toLowerCase().contains("<div")) {
            src = "<p>" + src.replace("\n", "<br>") + "</p>";
        }
        return "<html><body style='font-family:sans-serif;color:#E8EAED;font-size:13px;line-height:1.7'>"
                + src + "</body></html>";
    }
}
