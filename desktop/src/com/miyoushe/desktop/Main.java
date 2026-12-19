package com.miyoushe.desktop;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.LinkedHashMap;
import java.util.Map;

/** 米游社桌面版入口。 */
public final class Main {
    public static final String VERSION = Updater.VERSION_NAME;

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        System.setProperty("swing.aatext", "true");
        SwingUtilities.invokeLater(() -> {
            Prefs.init();
            Ui.scale = Prefs.getInt("ui_scale", 100);
            Http.init();
            AppFrame frame = new AppFrame();
            frame.setVisible(true);
            Http.warmUp();
        });
    }

    static final class AppFrame extends JFrame {
        private final JPanel content = new JPanel(new CardLayout());
        private final Map<String, JComponent> pages = new LinkedHashMap<>();
        private final JLabel msgBadge = Ui.label("", 11, Color.WHITE, true);
        private HomePage home;
        private ForumPage forum;
        private MsgPage msg;
        private MePage me;
        private SearchPage search;

        AppFrame() {
            super("米游社 " + VERSION);
            setDefaultCloseOperation(EXIT_ON_CLOSE);
            setSize(1120, 760);
            setMinimumSize(new Dimension(920, 620));
            setLocationRelativeTo(null);
            getContentPane().setBackground(Ui.BG);
            setLayout(new BorderLayout());

            JPanel sidebar = new JPanel();
            sidebar.setPreferredSize(new Dimension(196, 0));
            sidebar.setBackground(new Color(0x121317));
            sidebar.setLayout(new BoxLayout(sidebar, BoxLayout.Y_AXIS));
            sidebar.setBorder(new EmptyBorder(18, 12, 14, 12));

            JLabel logo = Ui.label("米游社", 20, Ui.TEXT, true);
            logo.setAlignmentX(Component.LEFT_ALIGNMENT);
            sidebar.add(logo);
            JLabel ver = Ui.label("桌面版 " + VERSION, 11, Ui.SUB);
            ver.setAlignmentX(Component.LEFT_ALIGNMENT);
            sidebar.add(ver);
            sidebar.add(Box.createVerticalStrut(18));

            home = new HomePage();
            forum = new ForumPage();
            msg = new MsgPage();
            me = new MePage();
            search = new SearchPage();

            addPage(sidebar, "首页", home);
            addPage(sidebar, "论坛", forum);
            addPage(sidebar, "消息", msg);
            addPage(sidebar, "我的", me);
            addPage(sidebar, "搜索", search);

            search.setVisible(false);
            pages.put("搜索", search);
            content.add(search, "搜索");

            sidebar.add(Box.createVerticalGlue());
            JLabel tip = Ui.label("内容来自 miyoushe.com", 10, new Color(0x5F6368));
            tip.setAlignmentX(Component.LEFT_ALIGNMENT);
            sidebar.add(tip);

            JPanel top = new JPanel(new BorderLayout(10, 0));
            top.setBackground(Ui.BG);
            top.setBorder(new EmptyBorder(10, 14, 4, 14));
            JTextField kw = new JTextField();
            kw.setFont(Ui.font(13, false));
            kw.setBackground(Ui.CARD);
            kw.setForeground(Ui.TEXT);
            kw.setCaretColor(Ui.TEXT);
            kw.setBorder(javax.swing.BorderFactory.createCompoundBorder(
                    javax.swing.BorderFactory.createLineBorder(Ui.LINE),
                    new EmptyBorder(8, 12, 8, 12)));
            kw.putClientProperty("JTextField.placeholderText", "搜索帖子、话题、用户");
            JButton go = Ui.button("搜索", true);
            Runnable doSearch = () -> {
                String q = kw.getText().trim();
                if (q.isEmpty()) return;
                show("搜索");
                search.search(q);
            };
            kw.addActionListener(e -> doSearch.run());
            go.addActionListener(e -> doSearch.run());
            top.add(kw, BorderLayout.CENTER);
            top.add(go, BorderLayout.EAST);

            JPanel main = new JPanel(new BorderLayout());
            main.setBackground(Ui.BG);
            main.add(top, BorderLayout.NORTH);
            main.add(content, BorderLayout.CENTER);

            add(sidebar, BorderLayout.WEST);
            add(main, BorderLayout.CENTER);

            show("首页");
            refreshBadge();
        }

        private void addPage(JPanel sidebar, String name, JComponent page) {
            pages.put(name, page);
            content.add(page, name);
            JButton b = new JButton(name);
            b.setFont(Ui.font(14, false));
            b.setForeground(Ui.SUB);
            b.setHorizontalAlignment(SwingConstants.LEFT);
            b.setAlignmentX(Component.LEFT_ALIGNMENT);
            b.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
            b.setContentAreaFilled(false);
            b.setBorder(new EmptyBorder(9, 12, 9, 12));
            b.setFocusPainted(false);
            b.setCursor(new Cursor(Cursor.HAND_CURSOR));
            b.putClientProperty("name", name);
            b.addActionListener(e -> show(name));
            sidebar.add(b);
            if ("消息".equals(name)) {
                JPanel wrap = new JPanel(new BorderLayout());
                wrap.setOpaque(false);
                wrap.setMaximumSize(new Dimension(Integer.MAX_VALUE, 40));
                wrap.setAlignmentX(Component.LEFT_ALIGNMENT);
                wrap.add(b, BorderLayout.CENTER);
                sidebar.remove(b);
                JPanel badgeRow = new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 10));
                badgeRow.setOpaque(false);
                badgeRow.add(msgBadge);
                wrap.add(badgeRow, BorderLayout.EAST);
                sidebar.add(wrap);
                b.addActionListener(e -> refreshBadge());
            }
        }

        void show(String name) {
            ((CardLayout) content.getLayout()).show(content, name);
            for (Component c : ((JPanel) getContentPane().getComponent(0)).getComponents()) {
                JComponent jc = (JComponent) c;
                for (Component inner : jc instanceof JPanel ? ((JPanel) jc).getComponents() : new Component[0]) {
                    if (inner instanceof JButton) {
                        JButton b = (JButton) inner;
                        if (name.equals(b.getClientProperty("name"))) {
                            b.setForeground(Ui.ACCENT);
                            b.setFont(Ui.font(14, true));
                        } else if (b.getClientProperty("name") != null) {
                            b.setForeground(Ui.SUB);
                            b.setFont(Ui.font(14, false));
                        }
                    }
                }
            }
            if ("首页".equals(name)) home.load();
            if ("论坛".equals(name)) { /* 首次点击时按需加载 */ }
            if ("消息".equals(name)) msg.load();
            if ("我的".equals(name)) me.load();
            refreshBadge();
        }

        private void refreshBadge() {
            if (!Auth.logged()) { msgBadge.setText(""); return; }
            Ui.bg(Api::unreadCounts, counts -> {
                int total = 0;
                for (Integer v : counts.values()) if (v != null) total += v;
                msgBadge.setText(total <= 0 ? "" : (total > 99 ? "99+" : String.valueOf(total)));
                msgBadge.setForeground(Ui.DANGER);
            }, e -> { });
        }
    }
}
