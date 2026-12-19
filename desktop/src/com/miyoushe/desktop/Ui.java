package com.miyoushe.desktop;

import javax.swing.*;
import javax.swing.border.EmptyBorder;
import java.awt.*;
import java.util.function.Consumer;

/** 桌面端统一样式与常用组件。 */
public final class Ui {
    public static final Color BG = new Color(0x17181C);
    public static final Color CARD = new Color(0x23252B);
    public static final Color CARD_HOVER = new Color(0x2B2E36);
    public static final Color LINE = new Color(0x30333B);
    public static final Color TEXT = new Color(0xE8EAED);
    public static final Color SUB = new Color(0x9AA0A6);
    public static final Color ACCENT = new Color(0x4C8DFF);
    public static final Color ACCENT_DIM = new Color(0x2A4372);
    public static final Color DANGER = new Color(0xFF5B5B);

    public static String fontName = pickFont();
    public static int scale = 100;

    private Ui() {}

    private static String pickFont() {
        String[] want = {"Microsoft YaHei UI", "Microsoft YaHei", "PingFang SC", "Noto Sans CJK SC",
                "Source Han Sans SC", "WenQuanYi Micro Hei", "SansSerif"};
        java.util.List<String> have = java.util.Arrays.asList(
                GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames());
        for (String f : want) if (have.contains(f)) return f;
        return "SansSerif";
    }

    public static Font font(int size, boolean bold) {
        return new Font(fontName, bold ? Font.BOLD : Font.PLAIN, Math.max(10, size * scale / 100));
    }

    public static JLabel label(String text, int size, Color color, boolean bold) {
        JLabel l = new JLabel(text);
        l.setFont(font(size, bold));
        l.setForeground(color);
        return l;
    }

    public static JLabel label(String text, int size, Color color) { return label(text, size, color, false); }

    public static JButton button(String text, boolean primary) {
        JButton b = new JButton(text) {
            @Override protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(getBackground());
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        b.setFont(font(13, false));
        b.setForeground(primary ? Color.WHITE : TEXT);
        b.setBackground(primary ? ACCENT : CARD);
        b.setOpaque(false);
        b.setContentAreaFilled(false);
        b.setBorder(new EmptyBorder(7, 14, 7, 14));
        b.setFocusPainted(false);
        b.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return b;
    }

    public static JButton flat(String text) {
        JButton b = new JButton(text);
        b.setFont(font(13, false));
        b.setForeground(SUB);
        b.setContentAreaFilled(false);
        b.setBorder(new EmptyBorder(4, 8, 4, 8));
        b.setFocusPainted(false);
        b.setCursor(new Cursor(Cursor.HAND_CURSOR));
        return b;
    }

    public static JPanel card(LayoutManager lm) {
        JPanel p = new JPanel(lm);
        p.setBackground(CARD);
        p.setBorder(new EmptyBorder(12, 14, 12, 14));
        return p;
    }

    public static JPanel row(int gap) {
        JPanel p = new JPanel(new FlowLayout(FlowLayout.LEFT, gap, 0));
        p.setOpaque(false);
        return p;
    }

    public static JScrollPane scroll(Component c) {
        JScrollPane sp = new JScrollPane(c);
        sp.setBorder(null);
        sp.setOpaque(false);
        sp.getViewport().setOpaque(false);
        sp.getVerticalScrollBar().setUnitIncrement(24);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        return sp;
    }

    public static JTextArea area(String text, int rows) {
        JTextArea a = new JTextArea(text, rows, 20);
        a.setFont(font(13, false));
        a.setForeground(TEXT);
        a.setBackground(CARD);
        a.setCaretColor(TEXT);
        a.setLineWrap(true);
        a.setWrapStyleWord(true);
        a.setBorder(new EmptyBorder(8, 10, 8, 10));
        return a;
    }

    /** 后台执行，回调在 EDT。 */
    public static <T> void bg(ThrowingSupplier<T> work, Consumer<T> done, Consumer<Exception> fail) {
        new Thread(() -> {
            try {
                T v = work.get();
                SwingUtilities.invokeLater(() -> done.accept(v));
            } catch (Exception e) {
                SwingUtilities.invokeLater(() -> {
                    if (fail != null) fail.accept(e);
                });
            }
        }, "ui-worker").start();
    }

    public interface ThrowingSupplier<T> { T get() throws Exception; }

    public static void error(Component parent, String msg) {
        JOptionPane.showMessageDialog(parent, msg, "提示", JOptionPane.WARNING_MESSAGE);
    }

    public static String shortTime(String t) { return t == null ? "" : t; }
}
