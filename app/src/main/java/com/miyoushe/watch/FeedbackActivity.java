package com.miyoushe.watch;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.qrcode.QRCodeWriter;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

/**
 * 问题反馈入口：不直接调 GitHub API，也不要求用户在手表上打字。
 * 手表展示预填模板的二维码，手机扫码后在 GitHub Issue 表单里填写；
 * 反馈统一落到公开仓库，豆包每天凌晨 4 点汇总前一天的新反馈。
 */
public class FeedbackActivity extends Activity {

    private static final String NEW_ISSUE =
            "https://github.com/honkainexusanima/MiyousheWatch-update/issues/new?template=bug_report.yml";
    private static final String ISSUES =
            "https://github.com/honkainexusanima/MiyousheWatch-update/issues";

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "问题反馈", "←", v -> finish()));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 18));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        TextView title = Ui.bold(this, "把问题反馈到 GitHub", 15, Ui.TEXT);
        content.addView(title);

        TextView desc = Ui.text(this, "闪退、功能异常、界面问题或建议，请提交到公开仓库。", 10, Ui.SUB);
        desc.setLineSpacing(0, 1.18f);
        desc.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 8));
        content.addView(desc);

        LinearLayout env = Ui.col(this);
        env.setBackground(Ui.round(Ui.CARD, 10, this));
        env.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
        env.addView(Ui.bold(this, "反馈时请附上这些信息", 10, Ui.ACCENT));
        env.addView(Ui.text(this, "App " + versionName() + "（" + versionCode() + "）", 9, Ui.TEXT));
        env.addView(Ui.text(this, "Android " + Build.VERSION.RELEASE + " / API " + Build.VERSION.SDK_INT, 9, Ui.TEXT));
        env.addView(Ui.text(this, "设备 " + manufacturer() + " " + model(), 9, Ui.TEXT));
        env.addView(Ui.text(this, "ABI " + abi(), 9, Ui.SUB));
        final String crash = CrashLog.summary(this);
        if (!crash.isEmpty()) env.addView(Ui.text(this, "上次崩溃 " + crash, 9, Ui.RED));
        env.addView(Ui.text(this, "请勿填写 Cookie、密码、手机号等隐私信息", 9, Ui.RED));
        content.addView(env);

        TextView scan = Ui.bold(this, "手机扫码打开反馈表", 11, Ui.ACCENT);
        scan.setGravity(Gravity.CENTER);
        scan.setPadding(0, Ui.dp(this, 12), 0, Ui.dp(this, 5));
        content.addView(scan);

        ImageView qr = new ImageView(this);
        qr.setScaleType(ImageView.ScaleType.FIT_CENTER);
        qr.setBackgroundColor(Color.WHITE);
        qr.setPadding(Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4), Ui.dp(this, 4));
        int size = Math.min(Ui.dp(this, 172), Ui.screenWidth(this) - Ui.dp(this, 48));
        size = Math.max(112, size);
        try {
            qr.setImageBitmap(qr(NEW_ISSUE, size));
        } catch (Throwable e) {
            scan.setText("二维码生成失败，请用下方按钮复制链接");
        }
        LinearLayout qrWrap = Ui.col(this);
        qrWrap.setGravity(Gravity.CENTER_HORIZONTAL);
        qrWrap.addView(qr, Ui.lp(size, size));
        content.addView(qrWrap);

        TextView hint = Ui.text(this, "扫码后在 GitHub 表单填写：反馈类型、问题描述、复现步骤。"
                + "没有 GitHub 账号会先提示登录。", 9, Ui.SUB);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 10));
        content.addView(hint);

        Button copy = Ui.button(this, "复制反馈链接");
        copy.setOnClickListener(v -> copy("反馈链接", NEW_ISSUE));
        content.addView(copy, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38)));

        Button copyEnv = Ui.button(this, "复制环境信息");
        copyEnv.setOnClickListener(v -> copy("环境信息", environment()));
        LinearLayout.LayoutParams elp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38));
        elp.topMargin = Ui.dp(this, 6);
        content.addView(copyEnv, elp);

        if (CrashLog.has(this)) {
            Button copyCrash = Ui.button(this, "复制上次崩溃日志");
            copyCrash.setOnClickListener(v -> copy("崩溃日志", CrashLog.read(this)));
            LinearLayout.LayoutParams clp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38));
            clp.topMargin = Ui.dp(this, 6);
            content.addView(copyCrash, clp);
        }

        Button open = Ui.button(this, "在手表浏览器打开");
        open.setOnClickListener(v -> {
            Intent i = new Intent(this, WebActivity.class);
            i.putExtra("url", NEW_ISSUE);
            i.putExtra("title", "问题反馈");
            startActivity(i);
        });
        LinearLayout.LayoutParams olp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 38));
        olp.topMargin = Ui.dp(this, 6);
        content.addView(open, olp);

        TextView list = Ui.text(this, "查看已提交的问题与处理进度 ›", 9, Ui.ACCENT);
        list.setGravity(Gravity.CENTER);
        list.setPadding(0, Ui.dp(this, 12), 0, 0);
        list.setOnClickListener(v -> {
            Intent i = new Intent(this, WebActivity.class);
            i.putExtra("url", ISSUES);
            i.putExtra("title", "问题列表");
            startActivity(i);
        });
        content.addView(list);
    }

    private void copy(String label, String text) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm != null) cm.setPrimaryClip(ClipData.newPlainText(label, text));
            Ui.toast(this, label + "已复制");
        } catch (Throwable e) {
            Ui.toast(this, "复制失败：" + e.getMessage());
        }
    }

    private String environment() {
        return "MiyousheWatch " + versionName() + " (" + versionCode() + ")\n"
                + "Android " + Build.VERSION.RELEASE + " / API " + Build.VERSION.SDK_INT + "\n"
                + "设备 " + manufacturer() + " " + model() + "\n"
                + "ABI " + abi() + "\n"
                + "时间 " + new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA).format(new Date());
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Throwable e) {
            return "未知";
        }
    }

    private int versionCode() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionCode;
        } catch (Throwable e) {
            return 0;
        }
    }

    private static String manufacturer() {
        return Build.MANUFACTURER == null ? "未知" : Build.MANUFACTURER;
    }

    private static String model() {
        return Build.MODEL == null ? "未知" : Build.MODEL;
    }

    @SuppressWarnings("deprecation")
    private static String abi() {
        // minSdk 19：SUPPORTED_ABIS 要 API 21，旧的 CPU_ABI 在 19 上也可用。
        String abi = Build.CPU_ABI;
        return abi == null || abi.trim().isEmpty() ? "未知" : abi;
    }

    private Bitmap qr(String text, int size) throws Exception {
        Map<EncodeHintType, Object> hints = new EnumMap<>(EncodeHintType.class);
        hints.put(EncodeHintType.CHARACTER_SET, "UTF-8");
        hints.put(EncodeHintType.MARGIN, 1);
        com.google.zxing.common.BitMatrix m = new QRCodeWriter().encode(
                text, BarcodeFormat.QR_CODE, size, size, hints);
        int w = m.getWidth();
        int h = m.getHeight();
        int[] pixels = new int[w * h];
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                pixels[y * w + x] = m.get(x, y) ? 0xFF111111 : Color.WHITE;
            }
        }
        Bitmap bm = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888);
        bm.setPixels(pixels, 0, w, 0, 0, w, h);
        return bm;
    }
}
