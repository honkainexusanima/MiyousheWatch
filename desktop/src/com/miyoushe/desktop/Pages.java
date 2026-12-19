package com.miyoushe.desktop;

import org.json.JSONObject;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 首页：推荐 / 关注 / 视频 / 官方 + 频道切换。 */
final class HomePage extends JPanel {
    private final JPanel list = Widgets.listPanel();
    private final JPanel tabs = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    private final JComboBox<String> channel = new JComboBox<>();
    private final List<Integer> gids = new ArrayList<>();
    private final JLabel state = Ui.label("", 12, Ui.SUB);
    private String tab = "推荐";

    HomePage() {
        setLayout(new BorderLayout());
        setBackground(Ui.BG);
        tabs.setOpaque(false);
        tabs.setBorder(new EmptyBorder(10, 16, 4, 16));
        for (String t : new String[]{"推荐", "关注", "视频", "官方"}) {
            JButton b = Ui.flat(t);
            b.addActionListener(e -> { tab = t; buildTabs(); load(); });
            b.putClientProperty("tab", t);
            tabs.add(b);
        }
        channel.setFont(Ui.font(12, false));
        channel.setBackground(Ui.CARD);
        channel.setForeground(Ui.TEXT);
        channel.addActionListener(e -> { if (channel.getSelectedIndex() >= 0) load(); });
        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(Ui.BG);
        top.add(tabs, BorderLayout.WEST);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        right.setOpaque(false);
        right.add(state);
        right.add(channel);
        JButton refresh = Ui.flat("刷新");
        refresh.addActionListener(e -> load());
        right.add(refresh);
        top.add(right, BorderLayout.EAST);

        add(top, BorderLayout.NORTH);
        add(Ui.scroll(list), BorderLayout.CENTER);
        buildTabs();
        loadChannels();
    }

    private void buildTabs() {
        for (Component c : tabs.getComponents()) {
            if (c instanceof JButton) {
                JButton b = (JButton) c;
                boolean on = tab.equals(b.getClientProperty("tab"));
                b.setForeground(on ? Ui.ACCENT : Ui.SUB);
                b.setFont(Ui.font(13, on));
            }
        }
    }

    private void loadChannels() {
        Ui.bg(Api::games, games -> {
            gids.clear();
            channel.removeAllItems();
            channel.addItem("全部频道");
            gids.add(2);
            for (Model.Game g : games) {
                channel.addItem(g.name);
                gids.add(g.gameId);
            }
        }, e -> { });
    }

    private int gid() {
        int i = channel.getSelectedIndex();
        return i <= 0 || i >= gids.size() ? 2 : gids.get(i);
    }

    void load() {
        state.setText("加载中…");
        int gid = gid();
        Ui.bg(() -> {
            switch (tab) {
                case "官方":
                    return Api.homeOfficial(gid);
                case "视频": {
                    List<Model.Post> all = Api.homeRecommended(gid);
                    List<Model.Post> out = new ArrayList<>();
                    for (Model.Post p : all) if (p.viewType == 5 || !p.videoUrl.isEmpty()) out.add(p);
                    return out.isEmpty() ? all : out;
                }
                case "关注":
                    return followFeed();
                default:
                    return Api.homeRecommended(gid);
            }
        }, posts -> {
            Widgets.fillPosts(list, this, posts, "这个频道暂时没有内容");
            state.setText(posts.size() + " 条");
        }, e -> {
            state.setText("加载失败");
            Widgets.fillPosts(list, this, new ArrayList<>(), "加载失败：" + e.getMessage());
        });
    }

    private List<Model.Post> followFeed() throws Exception {
        if (!Auth.logged()) return new ArrayList<>();
        Model.User me = Api.selfInfo();
        List<Model.Post> out = new ArrayList<>();
        List<Model.User> users = Api.following(me.uid, 30);
        int n = 0;
        for (Model.User u : users) {
            if (n++ >= 8) break;
            try {
                out.addAll(Api.userPosts(u.uid, "").list);
            } catch (Exception ignored) {
            }
        }
        return out;
    }
}

/** 论坛：左侧版块树，右侧帖子列表。 */
final class ForumPage extends JPanel {
    private final JPanel list = Widgets.listPanel();
    private final JPanel forums = new JPanel();
    private final JLabel title = Ui.label("版块", 14, Ui.TEXT, true);
    private int currentForum = 0;

    ForumPage() {
        setLayout(new BorderLayout());
        setBackground(Ui.BG);
        forums.setLayout(new BoxLayout(forums, BoxLayout.Y_AXIS));
        forums.setMaximumSize(new Dimension(200, Integer.MAX_VALUE));
        forums.setBackground(Ui.BG);
        forums.setBorder(new EmptyBorder(8, 8, 8, 8));
        JScrollPane leftScroll = Ui.scroll(forums);
        leftScroll.setPreferredSize(new Dimension(210, 0));
        leftScroll.setBorder(javax.swing.BorderFactory.createMatteBorder(0, 0, 0, 1, Ui.LINE));

        JPanel right = new JPanel(new BorderLayout());
        right.setBackground(Ui.BG);
        JPanel head = new JPanel(new BorderLayout());
        head.setBackground(Ui.BG);
        head.setBorder(new EmptyBorder(10, 16, 6, 16));
        head.add(title, BorderLayout.WEST);
        JPanel sorts = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 0));
        sorts.setOpaque(false);
        for (int s = 1; s <= 2; s++) {
            final int sort = s;
            JButton b = Ui.flat(s == 1 ? "最新" : "热门");
            b.addActionListener(e -> loadPosts(currentForum, sort));
            sorts.add(b);
        }
        head.add(sorts, BorderLayout.EAST);
        right.add(head, BorderLayout.NORTH);
        right.add(Ui.scroll(list), BorderLayout.CENTER);

        add(leftScroll, BorderLayout.WEST);
        add(right, BorderLayout.CENTER);
        loadForums();
    }

    private void loadForums() {
        Ui.bg(Api::forums, games -> {
            forums.removeAll();
            for (Model.GameForums g : games) {
                JLabel t = Ui.label(g.gameName, 12, Ui.SUB, true);
                t.setBorder(new EmptyBorder(10, 6, 4, 6));
                t.setAlignmentX(Component.LEFT_ALIGNMENT);
                forums.add(t);
                for (Model.Forum f : g.forums) {
                    JButton b = Ui.flat(f.name);
                    b.setHorizontalAlignment(SwingConstants.LEFT);
                    b.setAlignmentX(Component.LEFT_ALIGNMENT);
                    b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
                    b.addActionListener(e -> {
                        currentForum = f.id;
                        title.setText(f.name);
                        loadPosts(f.id, 1);
                    });
                    forums.add(b);
                }
            }
            forums.revalidate();
            forums.repaint();
        }, e -> { });
    }

    private void loadPosts(int forumId, int sort) {
        if (forumId == 0) return;
        Ui.bg(() -> Api.forumPosts(forumId, sort, ""), page ->
                Widgets.fillPosts(list, this, page.list, "这个版块暂时没有帖子"),
                e -> Widgets.fillPosts(list, this, new ArrayList<>(), "加载失败：" + e.getMessage()));
    }
}

/** 消息：回复 / @我 / 获赞 / 系统 通知，点开进原帖。 */
final class MsgPage extends JPanel {
    private final JPanel list = Widgets.listPanel();
    private final JPanel tabs = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
    private final JLabel state = Ui.label("", 12, Ui.SUB);
    private String category = "reply";

    MsgPage() {
        setLayout(new BorderLayout());
        setBackground(Ui.BG);
        tabs.setOpaque(false);
        tabs.setBorder(new EmptyBorder(10, 16, 4, 16));
        String[][] cats = {{"reply", "回复"}, {"active_mention", "@我"}, {"comment", "获赞"}, {"system", "系统"}, {"chat", "私信"}};
        for (String[] c : cats) {
            JButton b = Ui.flat(c[1]);
            b.putClientProperty("cat", c[0]);
            b.addActionListener(e -> { category = c[0]; buildTabs(); load(); });
            tabs.add(b);
        }
        JPanel top = new JPanel(new BorderLayout());
        top.setBackground(Ui.BG);
        top.add(tabs, BorderLayout.WEST);
        JPanel right = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 6));
        right.setOpaque(false);
        right.add(state);
        JButton refresh = Ui.flat("刷新");
        refresh.addActionListener(e -> load());
        right.add(refresh);
        top.add(right, BorderLayout.EAST);
        add(top, BorderLayout.NORTH);
        add(Ui.scroll(list), BorderLayout.CENTER);
        buildTabs();
    }

    private void buildTabs() {
        for (Component c : tabs.getComponents()) {
            if (c instanceof JButton) {
                JButton b = (JButton) c;
                boolean on = category.equals(b.getClientProperty("cat"));
                b.setForeground(on ? Ui.ACCENT : Ui.SUB);
            }
        }
    }

    void load() {
        if (!Auth.logged()) {
            Widgets.fillPosts(list, this, new ArrayList<>(), "未登录，请先在「我的」里登录");
            return;
        }
        state.setText("加载中…");
        if ("chat".equals(category)) { loadChats(); return; }
        Ui.bg(() -> Api.noticesPage(category, false, ""), page -> {
            list.removeAll();
            if (page.list.isEmpty()) list.add(Ui.label("暂时没有消息", 13, Ui.SUB));
            for (Model.Notice n : page.list) list.add(noticeCard(n));
            list.revalidate();
            list.repaint();
            state.setText(page.list.size() + " 条");
        }, e -> {
            state.setText("加载失败");
            Widgets.fillPosts(list, this, new ArrayList<>(), "加载失败：" + e.getMessage());
        });
    }

    private void loadChats() {
        Ui.bg(() -> Api.chatList(30), o -> {
            list.removeAll();
            org.json.JSONObject data = o.optJSONObject("data");
            org.json.JSONArray arr = data == null ? null : data.optJSONArray("list");
            if (arr == null || arr.length() == 0) {
                list.add(Ui.label("暂时没有私信", 13, Ui.SUB));
            } else {
                for (int i = 0; i < arr.length(); i++) {
                    org.json.JSONObject c = arr.optJSONObject(i);
                    if (c != null) list.add(chatCard(c));
                }
            }
            list.revalidate();
            list.repaint();
            state.setText(arr == null ? "0 条" : arr.length() + " 条");
        }, e -> {
            state.setText("加载失败");
            Widgets.fillPosts(list, this, new ArrayList<>(), "私信读取失败：" + e.getMessage());
        });
    }

    private JComponent chatCard(org.json.JSONObject c) {
        org.json.JSONObject target = c.optJSONObject("target");
        org.json.JSONObject last = c.optJSONObject("latest_message");
        String name = target == null ? "会话" : target.optString("nickname", "");
        String avatarUrl = target == null ? "" : target.optString("avatar_url", "");
        String text = "";
        if (last != null) {
            try {
                text = new org.json.JSONObject(last.optString("message_content", "{}")).optString("text", "");
            } catch (Exception ignored) {
                text = last.optString("message_content", "");
            }
        }
        JPanel card = new JPanel(new BorderLayout(10, 0));
        card.setBackground(Ui.CARD);
        card.setBorder(new EmptyBorder(10, 12, 10, 12));
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 66));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setCursor(new Cursor(Cursor.HAND_CURSOR));
        JLabel avatar = new JLabel();
        avatar.setPreferredSize(new Dimension(40, 40));
        if (!avatarUrl.isEmpty()) ImageCache.load(avatarUrl, 40, 40, avatar::setIcon);
        card.add(avatar, BorderLayout.WEST);
        JPanel center = new JPanel();
        center.setOpaque(false);
        center.setLayout(new BoxLayout(center, BoxLayout.Y_AXIS));
        center.add(Ui.label(name, 13, Ui.TEXT, true));
        center.add(Ui.label(Widgets.trim(text, 40), 12, Ui.SUB));
        card.add(center, BorderLayout.CENTER);
        String chatId = c.optString("chat_id", "");
        card.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) { openChat(chatId, name); }
        });
        return card;
    }

    private void openChat(String chatId, String name) {
        Ui.bg(() -> {
            java.util.List<org.json.JSONObject> out = new ArrayList<>();
            org.json.JSONObject o = Api.chatMessages(chatId, 2, 50);
            org.json.JSONObject data = o.optJSONObject("data");
            org.json.JSONArray arr = data == null ? null : data.optJSONArray("list");
            if (arr != null) for (int i = arr.length() - 1; i >= 0; i--) {
                org.json.JSONObject m = arr.optJSONObject(i);
                if (m != null) out.add(m);
            }
            return out;
        }, msgs -> {
            JDialog d = new JDialog(SwingUtilities.getWindowAncestor(this), "与 " + name + " 的私信",
                    Dialog.ModalityType.APPLICATION_MODAL);
            d.setSize(620, 640);
            d.setLocationRelativeTo(this);
            d.getContentPane().setBackground(Ui.BG);
            JPanel box = new JPanel();
            box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
            box.setBackground(Ui.BG);
            box.setBorder(new EmptyBorder(12, 14, 12, 14));
            if (msgs.isEmpty()) box.add(Ui.label("暂时没有消息", 13, Ui.SUB));
            for (org.json.JSONObject m : msgs) {
                String text = "";
                try {
                    text = new org.json.JSONObject(m.optString("message_content", "{}")).optString("text", "");
                } catch (Exception ignored) {
                    text = m.optString("message_content", "");
                }
                if (text.isEmpty()) {
                    int type = m.optInt("message_type", 0);
                    text = type == 0 ? "" : "[非文本消息]";
                }
                boolean mine = Auth.uid().equals(m.optString("sender_id", ""));
                box.add(bubble(Widgets.trim(text, 300), mine));
                box.add(Box.createVerticalStrut(6));
            }
            JScrollPane sp = new JScrollPane(box);
            sp.setBorder(null);
            sp.getVerticalScrollBar().setUnitIncrement(24);
            JPanel head = new JPanel(new BorderLayout());
            head.setBackground(Ui.CARD);
            head.setBorder(new EmptyBorder(10, 14, 10, 10));
            head.add(Ui.label(name, 14, Ui.TEXT, true), BorderLayout.WEST);
            JButton close = Ui.flat("关闭");
            close.addActionListener(e -> d.dispose());
            head.add(close, BorderLayout.EAST);
            JLabel footer = Ui.label("暂不支持发送私信，可在官方客户端回复", 11, Ui.SUB);
            footer.setBorder(new EmptyBorder(8, 14, 10, 14));
            d.add(head, BorderLayout.NORTH);
            d.add(sp, BorderLayout.CENTER);
            d.add(footer, BorderLayout.SOUTH);
            sp.setBorder(javax.swing.BorderFactory.createMatteBorder(1, 0, 1, 0, Ui.LINE));
            d.setVisible(true);
        }, e -> Ui.error(this, "私信读取失败：" + e.getMessage()));
    }

    private JComponent bubble(String text, boolean mine) {
        JPanel row = new JPanel(new FlowLayout(mine ? FlowLayout.RIGHT : FlowLayout.LEFT, 0, 0));
        row.setOpaque(false);
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, 200));
        JTextArea t = new JTextArea(text);
        t.setEditable(false);
        t.setLineWrap(true);
        t.setWrapStyleWord(true);
        t.setFont(Ui.font(12, false));
        t.setForeground(Ui.TEXT);
        t.setBackground(mine ? Ui.ACCENT_DIM : Ui.CARD);
        t.setBorder(new EmptyBorder(8, 10, 8, 10));
        t.setRows(Math.max(1, text.length() / 28 + 1));
        t.setMaximumSize(new Dimension(400, 200));
        row.add(t);
        return row;
    }

    private JComponent noticeCard(Model.Notice n) {
        JPanel card = new JPanel(new BorderLayout(10, 4));
        card.setBackground(Ui.CARD);
        card.setBorder(new EmptyBorder(10, 12, 10, 12));
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 96));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setCursor(new Cursor(Cursor.HAND_CURSOR));

        JLabel avatar = new JLabel();
        avatar.setPreferredSize(new Dimension(30, 30));
        if (n.avatar != null && !n.avatar.isEmpty()) ImageCache.load(n.avatar, 30, 30, avatar::setIcon);
        JPanel head = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        head.setOpaque(false);
        head.add(avatar);
        head.add(Ui.label(n.user.isEmpty() ? "系统消息" : n.user, 13, Ui.TEXT, true));
        head.add(Ui.label(n.time, 11, Ui.SUB));
        if (n.unread) head.add(Ui.label("未读", 10, Ui.DANGER));

        JTextArea body = new JTextArea(Widgets.trim(Widgets.plain(n.content), 60));
        body.setEditable(false);
        body.setOpaque(false);
        body.setForeground(Ui.SUB);
        body.setFont(Ui.font(12, false));
        body.setBorder(null);

        card.add(head, BorderLayout.NORTH);
        card.add(body, BorderLayout.CENTER);
        card.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (n.postId == null || n.postId.isEmpty()) {
                    Ui.error(MsgPage.this, "这条消息没有关联帖子");
                    return;
                }
                new PostWindow(MsgPage.this, n.postId);
            }
        });
        return card;
    }
}

/** 我的：登录、账号资料、签到。 */
final class MePage extends JPanel {
    private final JPanel box = new JPanel();
    private JLabel status = Ui.label("", 13, Ui.SUB);

    MePage() {
        setLayout(new BorderLayout());
        setBackground(Ui.BG);
        box.setLayout(new BoxLayout(box, BoxLayout.Y_AXIS));
        box.setBackground(Ui.BG);
        box.setBorder(new EmptyBorder(20, 24, 20, 24));
        add(Ui.scroll(box), BorderLayout.CENTER);
    }

    void load() {
        box.removeAll();
        if (!Auth.logged()) {
            box.add(Ui.label("未登录", 18, Ui.TEXT, true));
            box.add(Box.createVerticalStrut(8));
            box.add(Ui.label("在网页版登录后复制 Cookie 粘贴到这里即可。", 12, Ui.SUB));
            box.add(Box.createVerticalStrut(14));
            JPanel row = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            row.setOpaque(false);
            JButton login = Ui.button("粘贴 Cookie 登录", true);
            login.addActionListener(e -> login());
            JButton upd = Ui.button("检查更新", false);
            upd.addActionListener(e -> checkUpdate(upd));
            row.add(login);
            row.add(upd);
            box.add(row);
            box.add(Box.createVerticalStrut(10));
            box.add(Ui.label("桌面版 " + Updater.version(), 11, Ui.SUB));
            box.revalidate();
            box.repaint();
            return;
        }
        box.add(Ui.label("正在读取账号…", 13, Ui.SUB));
        box.revalidate();
        Ui.bg(Api::selfInfo, me -> {
            box.removeAll();
            JLabel avatar = new JLabel();
            avatar.setPreferredSize(new Dimension(64, 64));
            if (!me.avatar.isEmpty()) ImageCache.load(me.avatar, 64, 64, avatar::setIcon);
            JPanel head = new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0));
            head.setOpaque(false);
            head.setAlignmentX(Component.LEFT_ALIGNMENT);
            head.add(avatar);
            JPanel info = new JPanel();
            info.setOpaque(false);
            info.setLayout(new BoxLayout(info, BoxLayout.Y_AXIS));
            info.add(Ui.label(me.nickname, 18, Ui.TEXT, true));
            info.add(Ui.label("UID " + me.uid + "  ·  等级 " + me.level, 12, Ui.SUB));
            if (!me.signature.isEmpty()) info.add(Ui.label(Widgets.trim(me.signature, 40), 12, Ui.SUB));
            head.add(info);
            head.setMaximumSize(new Dimension(Integer.MAX_VALUE, 76));
            box.add(head);
            box.add(Box.createVerticalStrut(16));

            JPanel actions = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
            actions.setOpaque(false);
            actions.setAlignmentX(Component.LEFT_ALIGNMENT);
            JButton sign = Ui.button("米游社签到", true);
            sign.addActionListener(e -> sign(sign));
            JButton logout = Ui.button("退出登录", false);
            logout.addActionListener(e -> { Auth.logout(); load(); });
            JButton upd = Ui.button("检查更新", false);
            upd.addActionListener(e -> checkUpdate(upd));
            actions.add(sign);
            actions.add(upd);
            actions.add(logout);
            actions.add(status);
            box.add(actions);
            box.add(Box.createVerticalStrut(8));
            box.add(Ui.label("桌面版 " + Updater.version(), 11, Ui.SUB));
            box.revalidate();
            box.repaint();
        }, e -> {
            box.removeAll();
            box.add(Ui.label("读取账号失败：" + e.getMessage(), 13, Ui.DANGER));
            JButton login = Ui.button("重新登录", true);
            login.addActionListener(ev -> login());
            box.add(login);
            box.revalidate();
        });
    }

    private void checkUpdate(JButton btn) {
        btn.setEnabled(false);
        status.setText("正在检查更新…");
        Updater.check(manifest -> {
            btn.setEnabled(true);
            status.setText("");
            Updater.showDialog(this, manifest);
        }, err -> {
            btn.setEnabled(true);
            status.setText("检查更新失败：" + (err == null ? "网络不可用" : err.getMessage()));
        });
    }

    private void sign(JButton btn) {
        btn.setEnabled(false);
        status.setText("签到中…");
        Ui.bg(() -> {
            StringBuilder sb = new StringBuilder();
            for (int gid : new int[]{1, 2, 3, 4, 5, 6, 8, 9, 10}) {
                Http.Resp r = Api.bbsSign(gid);
                sb.append(gid).append(r.ok() ? "✓ " : "× ");
            }
            return sb.toString();
        }, s -> {
            status.setText("签到结果：" + s);
            btn.setEnabled(true);
        }, e -> {
            status.setText("签到失败：" + e.getMessage());
            btn.setEnabled(true);
        });
    }

    private void login() {
        JDialog d = new JDialog(SwingUtilities.getWindowAncestor(this), "登录米游社", Dialog.ModalityType.APPLICATION_MODAL);
        d.setSize(520, 330);
        d.setLocationRelativeTo(this);
        d.getContentPane().setBackground(Ui.BG);
        JPanel p = new JPanel(new BorderLayout(0, 10));
        p.setBackground(Ui.BG);
        p.setBorder(new EmptyBorder(16, 18, 16, 18));
        p.add(Ui.label("粘贴 Cookie（含 ltoken / ltuid）", 14, Ui.TEXT, true), BorderLayout.NORTH);
        JTextArea input = Ui.area("", 6);
        p.add(new JScrollPane(input) {{ setBorder(null); }}, BorderLayout.CENTER);
        JPanel bar = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        bar.setOpaque(false);
        JButton ok = Ui.button("登录", true);
        JButton cancel = Ui.button("取消", false);
        cancel.addActionListener(e -> d.dispose());
        ok.addActionListener(e -> {
            String cookie = input.getText().trim().replace("\n", "");
            if (cookie.isEmpty()) return;
            Auth.updateCookie(cookie);
            d.dispose();
            load();
        });
        bar.add(cancel);
        bar.add(ok);
        p.add(bar, BorderLayout.SOUTH);
        d.add(p);
        d.setVisible(true);
    }
}

/** 搜索结果。 */
final class SearchPage extends JPanel {
    private final JPanel list = Widgets.listPanel();
    private final JLabel title = Ui.label("搜索", 15, Ui.TEXT, true);
    private String keyword = "";

    SearchPage() {
        setLayout(new BorderLayout());
        setBackground(Ui.BG);
        JPanel head = new JPanel(new BorderLayout());
        head.setBackground(Ui.BG);
        head.setBorder(new EmptyBorder(12, 16, 6, 16));
        head.add(title, BorderLayout.WEST);
        add(head, BorderLayout.NORTH);
        add(Ui.scroll(list), BorderLayout.CENTER);
    }

    void search(String kw) {
        keyword = kw;
        title.setText("搜索：" + kw);
        Ui.bg(() -> Api.searchPosts(kw, ""), page ->
                Widgets.fillPosts(list, this, page.list, "没有找到相关帖子"),
                e -> Widgets.fillPosts(list, this, new ArrayList<>(), "搜索失败：" + e.getMessage()));
    }
}
