package com.miyoushe.desktop;

import org.json.JSONObject;

import javax.swing.*;
import java.awt.*;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLDecoder;

/** 桌面版检查更新：读取 MiyousheWatch-update 仓库的 update.json，桌面与手机共用同一份清单。 */
public final class Updater {

    /** 桌面版版本号，与 update.json 的 desktop.versionCode 对应。 */
    public static final int VERSION_CODE = 122;
    public static final String VERSION_NAME = "2.1.99";

    private static final String[] MANIFESTS = {
            "https://raw.githubusercontent.com/Winnie8964/MiyousheWatch-update/main/update.json",
            "https://cdn.jsdelivr.net/gh/Winnie8964/MiyousheWatch-update@main/update.json"
    };

    private Updater() {}

    public static String version() {
        return VERSION_NAME + "（" + VERSION_CODE + "）";
    }

    /** 后台拉清单并回调。 */
    public static void check(java.util.function.Consumer<JSONObject> ok,
                             java.util.function.Consumer<Exception> fail) {
        new Thread(() -> {
            Exception last = null;
            for (String url : MANIFESTS) {
                try {
                    JSONObject o = new JSONObject(fetch(url));
                    SwingUtilities.invokeLater(() -> ok.accept(o));
                    return;
                } catch (Exception e) {
                    last = e;
                }
            }
            final Exception e = last;
            SwingUtilities.invokeLater(() -> fail.accept(e));
        }, "update").start();
    }

    private static String fetch(String url) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(10000);
        c.setRequestProperty("User-Agent", Http.ua());
        c.setRequestProperty("Cache-Control", "no-cache");
        try (InputStream in = c.getInputStream()) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            return new String(out.toByteArray(), "UTF-8");
        }
    }

    /** 弹出更新对话框；已经是同一版本时只提示「已是最新」。 */
    public static void showDialog(Component parent, JSONObject manifest) {
        JSONObject d = manifest.optJSONObject("desktop");
        if (d == null) d = manifest;
        int code = d.optInt("versionCode", manifest.optInt("versionCode", 0));
        String name = d.optString("versionName", manifest.optString("versionName", "?"));
        String notes = d.optString("notes", manifest.optString("notes", ""));
        String win = pick(d, "windowsUrl", "winUrl", "windows");
        String deb = pick(d, "debUrl", "linuxDebUrl");
        String linux = pick(d, "linuxUrl", "linuxPortableUrl", "portableUrl");
        String macX64 = pick(d, "macosX64Url", "macosIntelUrl", "macUrl");
        String macArm = pick(d, "macosArm64Url", "macosAppleSiliconUrl", "macosUrl");
        String apk = manifest.optString("apkUrlDoubao", manifest.optString("apkUrl", ""));

        java.awt.Window owner = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        JDialog dlg = new JDialog(owner, "检查更新", Dialog.ModalityType.APPLICATION_MODAL);
        dlg.setSize(620, 400);
        dlg.setLocationRelativeTo(parent);
        dlg.getContentPane().setBackground(Ui.BG);

        JPanel root = new JPanel(new BorderLayout(0, 12));
        root.setBackground(Ui.BG);
        root.setBorder(new javax.swing.border.EmptyBorder(18, 20, 16, 20));

        boolean newer = code > VERSION_CODE;
        String head = newer
                ? "发现新版本 " + name + "（当前 " + VERSION_NAME + "）"
                : "已是最新版本 " + VERSION_NAME;
        JLabel title = Ui.label(head, 16, newer ? Ui.ACCENT : Ui.TEXT, true);
        root.add(title, BorderLayout.NORTH);

        JTextArea body = new JTextArea();
        body.setEditable(false);
        body.setLineWrap(true);
        body.setWrapStyleWord(true);
        body.setFont(Ui.font(12, false));
        body.setForeground(Ui.TEXT);
        body.setBackground(Ui.CARD);
        body.setBorder(new javax.swing.border.EmptyBorder(10, 12, 10, 12));
        StringBuilder sb = new StringBuilder();
        sb.append("当前版本：").append(VERSION_NAME).append("（").append(VERSION_CODE).append("）\n");
        sb.append("最新版本：").append(name).append("（").append(code).append("）\n");
        if (!notes.isEmpty()) sb.append("\n更新说明：\n").append(notes);
        sb.append("\n\n");
        if (newer) sb.append("点击下方按钮下载对应平台安装包，下载后覆盖安装即可保留账号与设置。");
        else sb.append("当前已是最新版本，无需更新。");
        body.setText(sb.toString());
        body.setCaretPosition(0);
        root.add(new JScrollPane(body) {{ setBorder(null); }}, BorderLayout.CENTER);

        JPanel bar = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 0));
        bar.setOpaque(false);
        if (newer) {
            if (!win.isEmpty()) bar.add(linkButton("Windows 版", win));
            if (!deb.isEmpty()) bar.add(linkButton("Debian/Ubuntu 版", deb));
            if (!linux.isEmpty()) bar.add(linkButton("Linux 便携版", linux));
            if (!macX64.isEmpty()) bar.add(linkButton("macOS Intel 版", macX64));
            if (!macArm.isEmpty()) bar.add(linkButton("macOS 芯片版", macArm));
            if (!apk.isEmpty()) bar.add(linkButton("Android APK", apk));
        }
        JButton close = Ui.button("关闭", false);
        close.addActionListener(e -> dlg.dispose());
        bar.add(close);
        root.add(bar, BorderLayout.SOUTH);

        dlg.add(root);
        dlg.setVisible(true);
    }

    private static String pick(JSONObject o, String... keys) {
        for (String k : keys) {
            String v = o.optString(k, "");
            if (v != null && !v.isEmpty()) return v;
        }
        return "";
    }

    private static JButton linkButton(String text, String url) {
        JButton b = Ui.button(text, true);
        b.addActionListener(e -> open(url));
        return b;
    }

    static void open(String url) {
        try {
            String u = url;
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                Desktop.getDesktop().browse(new java.net.URI(u));
                return;
            }
        } catch (Exception ignored) {
        }
        try {
            String os = System.getProperty("os.name", "").toLowerCase();
            if (os.contains("win")) {
                Runtime.getRuntime().exec(new String[]{"rundll32", "url.dll,FileProtocolHandler", url});
            } else if (os.contains("mac")) {
                Runtime.getRuntime().exec(new String[]{"open", url});
            } else {
                Runtime.getRuntime().exec(new String[]{"xdg-open", url});
            }
        } catch (Exception e) {
            JOptionPane.showMessageDialog(null, "请手动打开：\n" + URLDecoder.decode(url));
        }
    }
}
