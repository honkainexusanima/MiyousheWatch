package com.miyoushe.desktop;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.List;

/** 帖子卡片与列表。 */
public final class Widgets {
    private Widgets() {}

    public static JComponent postCard(Component parent, Model.Post p) {
        JPanel card = new JPanel(new BorderLayout(12, 0));
        card.setBackground(Ui.CARD);
        card.setBorder(new EmptyBorder(12, 14, 12, 14));
        card.setMaximumSize(new Dimension(Integer.MAX_VALUE, 132));
        card.setAlignmentX(Component.LEFT_ALIGNMENT);
        card.setCursor(new Cursor(Cursor.HAND_CURSOR));

        JPanel left = new JPanel();
        left.setOpaque(false);
        left.setLayout(new BoxLayout(left, BoxLayout.Y_AXIS));

        JLabel title = Ui.label(trim(p.title, 42), 14, Ui.TEXT, true);
        title.setAlignmentX(Component.LEFT_ALIGNMENT);
        JLabel desc = Ui.label(trim(plain(p.content), 46), 12, Ui.SUB);
        desc.setAlignmentX(Component.LEFT_ALIGNMENT);
        JPanel meta = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
        meta.setOpaque(false);
        meta.add(Ui.label(p.author, 12, Ui.SUB));
        if (!p.forum.isEmpty()) meta.add(Ui.label(p.forum, 11, Ui.ACCENT));
        meta.add(Ui.label(p.time, 11, Ui.SUB));
        meta.add(Ui.label("赞 " + p.likeNum + "  评论 " + p.replyNum, 11, Ui.SUB));
        meta.setAlignmentX(Component.LEFT_ALIGNMENT);

        left.add(title);
        left.add(Box.createVerticalStrut(4));
        left.add(desc);
        left.add(Box.createVerticalStrut(6));
        left.add(meta);
        card.add(left, BorderLayout.CENTER);

        String coverUrl = p.cover;
        if ((coverUrl == null || coverUrl.isEmpty()) && !p.images.isEmpty()) coverUrl = p.images.get(0);
        if (coverUrl != null && !coverUrl.isEmpty()) {
            JLabel cover = new JLabel();
            cover.setPreferredSize(new Dimension(120, 90));
            ImageCache.load(coverUrl, 120, 90, cover::setIcon);
            card.add(cover, BorderLayout.EAST);
        }

        card.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override public void mouseClicked(java.awt.event.MouseEvent e) {
                if (!p.id.isEmpty()) new PostWindow(parent, p.id);
            }
            @Override public void mouseEntered(java.awt.event.MouseEvent e) { card.setBackground(Ui.CARD_HOVER); }
            @Override public void mouseExited(java.awt.event.MouseEvent e) { card.setBackground(Ui.CARD); }
        });
        return card;
    }

    public static String plain(String html) {
        if (html == null) return "";
        return html.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
    }

    public static String trim(String s, int n) {
        if (s == null) return "";
        String t = s.replace('\n', ' ').trim();
        return t.length() <= n ? t : t.substring(0, n) + "…";
    }

    /** 宽度跟随视口，避免长文本把列表撑出横向滚动。 */
    public static final class ScrollPanel extends JPanel implements Scrollable {
        public ScrollPanel() { super(); }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return 240; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    /** 列表容器工厂：空态、滚动。 */
    public static JPanel listPanel() {
        JPanel p = new ScrollPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBackground(Ui.BG);
        p.setBorder(new EmptyBorder(10, 18, 18, 18));
        return p;
    }

    public static void fillPosts(JPanel list, Component parent, List<Model.Post> posts, String emptyText) {
        list.removeAll();
        if (posts.isEmpty()) {
            list.add(Ui.label(emptyText, 13, Ui.SUB));
        }
        for (Model.Post p : posts) {
            list.add(postCard(parent, p));
            list.add(Box.createVerticalStrut(8));
        }
        list.revalidate();
        list.repaint();
        list.setBorder(new EmptyBorder(10, 18, 18, 18));
    }
}
