package com.miyoushe.watch;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import io.nayuki.qrcodegen.QrCode;

/**
 * 通行证扫码登录：createQRLogin 取码 → 本地 Nayuki QR 渲染（与 Venus 源码同一套二维码库）
 * → queryQRLoginStatus 轮询。手机扫码确认后自动换取 Cookie；也可复制链接到其他设备。
 */
public class QrLoginActivity extends Activity {
    private ImageView qrView;
    private TextView status;
    private volatile boolean stopped;
    private volatile boolean saving;
    private boolean venus;
    private String qrUrl = "";
    private String ticket = "";
    private int round;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        venus = getIntent().getBooleanExtra("venus", false);
        round = getIntent().getIntExtra("round", 0);
        Auth.setVenus(venus);

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "扫码登录", "换码", v -> {
            if (round >= 4) {
                Ui.toast(this, "换码次数过多，请稍后再试");
                return;
            }
            android.content.Intent i = new android.content.Intent(this, QrLoginActivity.class);
            i.putExtra("venus", venus);
            i.putExtra("round", round + 1);
            startActivity(i);
            finish();
        }));
        status = Ui.text(this, "正在生成二维码…", 10, Ui.SUB);
        status.setGravity(Gravity.CENTER);
        status.setPadding(Ui.dp(this, 8), Ui.dp(this, 3), Ui.dp(this, 8), Ui.dp(this, 3));
        root.addView(status);

        FrameLayout qrWrap = new FrameLayout(this);
        qrWrap.setBackground(Ui.round(Ui.CARD, 14, this));
        qrView = new ImageView(this);
        qrView.setScaleType(ImageView.ScaleType.FIT_CENTER);
        qrView.setBackgroundColor(Color.WHITE);
        qrView.setPadding(Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6), Ui.dp(this, 6));
        FrameLayout.LayoutParams qlp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.CENTER);
        qlp.setMargins(Ui.dp(this, 6), Ui.dp(this, 2), Ui.dp(this, 6), Ui.dp(this, 2));
        qrWrap.addView(qrView, qlp);
        root.addView(qrWrap, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 8), Ui.dp(this, 4), Ui.dp(this, 8), Ui.dp(this, 6));
        TextView copy = Ui.text(this, "复制二维码链接", 11, Ui.ACCENT);
        copy.setGravity(Gravity.CENTER);
        copy.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 9, this));
        copy.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
        copy.setOnClickListener(v -> copyLink());
        bar.addView(copy, Ui.lp(0, Ui.dp(this, 36), 1));
        TextView hint = Ui.text(this, "本地二维码，不加载网页", 9, Ui.SUB);
        hint.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(this, 36), 1);
        lp.leftMargin = Ui.dp(this, 6);
        bar.addView(hint, lp);
        root.addView(bar);
        setContentView(root);

        if (android.os.Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
        createQr();
    }

    private void createQr() {
        Ui.bg(() -> {
            try {
                JSONObject root = Api.qrCreate();
                int code = root.optInt("retcode", -1);
                if (code != 0) throw new Exception(root.optString("message", "取码失败") + "（" + code + "）");
                JSONObject data = root.optJSONObject("data");
                if (data == null) throw new Exception("取码响应为空");
                final String url = data.optString("url", "");
                final String tk = data.optString("ticket", "");
                if (url.isEmpty() || tk.isEmpty()) throw new Exception("二维码链接或 ticket 为空");
                qrUrl = url;
                ticket = tk;
                Ui.ui(() -> {
                    status.setText("等待扫码 · 用手机米游社扫描二维码");
                    showQr(url);
                });
                poll();
            } catch (Exception e) {
                Ui.ui(() -> {
                    status.setText("扫码登录不可用：" + e.getMessage() + "\n可返回使用其他登录方式");
                    status.setTextColor(Color.parseColor("#FF8A80"));
                });
            }
        });
    }

    /** 与 Venus 源码一致：Nayuki QrCode.encodeText + 逐模块绘制，不依赖 WebView / ZXing。 */
    private void showQr(String url) {
        try {
            QrCode qr = QrCode.encodeText(url, QrCode.Ecc.MEDIUM);
            int n = qr.size;
            // 尽量铺满屏宽：手机扫手表屏幕时，码越大越好扫
            int target = Math.max(Ui.dp(this, 180), Ui.screenWidth(this) - Ui.dp(this, 14));
            int quiet = 4; // 二维码规范要求四周留 4 个模块的白边，缺了手机端会拒识
            int scale = Math.max(1, target / (n + quiet * 2));
            int px = (n + quiet * 2) * scale;
            int[] row = new int[px];
            for (int i = 0; i < px; i++) row[i] = Color.WHITE;
            Bitmap bmp = Bitmap.createBitmap(px, px, Bitmap.Config.RGB_565);
            for (int y = 0; y < px; y++) {
                int my = y / scale - quiet;
                if (my < 0 || my >= n) {
                    bmp.setPixels(row, 0, px, 0, y, px, 1);
                    continue;
                }
                for (int x = 0; x < px; x++) {
                    int mx = x / scale - quiet;
                    row[x] = (mx >= 0 && mx < n && qr.getModule(mx, my)) ? Color.BLACK : Color.WHITE;
                }
                bmp.setPixels(row, 0, px, 0, y, px, 1);
            }
            qrView.setPadding(0, 0, 0, 0);
            qrView.setImageBitmap(bmp);
        } catch (Exception e) {
            status.setText("二维码生成失败：" + e.getMessage());
        }
    }

    private void poll() {
        Ui.bg(() -> {
            String last = "";
            for (int i = 0; i < 100 && !stopped && !saving; i++) {
                try {
                    JSONObject root = Api.qrQuery(ticket);
                    int code = root.optInt("retcode", -1);
                    if (code == -106 || code == -3501) {
                        Ui.ui(() -> status.setText("二维码已过期，点右上角「换码」重新生成"));
                        return;
                    }
                    if (code != 0) throw new Exception(root.optString("message", "查询失败") + "（" + code + "）");
                    JSONObject data = root.optJSONObject("data");
                    String st = data == null ? "" : data.optString("status", "");
                    if ("Confirmed".equals(st)) {
                        saving = true;
                        Ui.ui(() -> status.setText("已确认，正在保存登录态…"));
                        save(data);
                        return;
                    }
                    if (!st.equals(last)) {
                        last = st;
                        final String text = "Scanned".equals(st)
                                ? "已扫码，请在手机上确认登录" : "等待扫码 · 用手机米游社扫描二维码";
                        Ui.ui(() -> status.setText(text));
                    }
                    Thread.sleep(2000);
                } catch (Exception e) {
                    final String msg = e.getMessage();
                    Ui.ui(() -> status.setText("扫码状态查询失败：" + msg));
                    return;
                }
            }
        });
    }

    /** Confirmed 响应：tokens[0].token 是 stoken，user_info 里是 mid / aid。 */
    private void save(JSONObject data) {
        Ui.bg(() -> {
            try {
                String stoken = "";
                JSONArray tokens = data.optJSONArray("tokens");
                if (tokens != null && tokens.length() > 0) {
                    JSONObject t = tokens.optJSONObject(0);
                    if (t != null) stoken = t.optString("token", "");
                }
                JSONObject info = data.optJSONObject("user_info");
                String mid = info == null ? "" : info.optString("mid", "");
                String aid = info == null ? "" : info.optString("aid", "");
                if (stoken.isEmpty() || mid.isEmpty() || aid.isEmpty()) throw new Exception("登录凭证缺少 stoken / mid / aid");
                String cookie = "stoken=" + stoken + "; mid=" + mid + "; stuid=" + aid
                        + "; ltuid=" + aid + "; account_id=" + aid;
                Auth.setRuntimeCookie(cookie);
                Api.refreshCookieToken();
                String finalCookie = Auth.cookie();
                Model.User user;
                try {
                    user = Api.selfInfo();
                } catch (Exception e) {
                    user = new Model.User();
                    user.uid = aid;
                    user.nickname = info == null ? "" : info.optString("nickname", "");
                    if (user.nickname.isEmpty()) user.nickname = "米游社用户";
                }
                Auth.saveAccount(finalCookie, user);
                final String nick = user.nickname == null ? "" : user.nickname;
                Ui.ui(() -> {
                    Ui.toast(this, "扫码登录成功" + (nick.isEmpty() ? "" : "：" + nick));
                    finish();
                });
            } catch (Exception e) {
                saving = false;
                Ui.ui(() -> status.setText("保存登录态失败：" + e.getMessage()));
            }
        });
    }

    private void copyLink() {
        if (qrUrl.isEmpty()) {
            Ui.toast(this, "二维码还没生成");
            return;
        }
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("米游社扫码登录", qrUrl));
            Ui.toast(this, "二维码链接已复制，可在其他设备打开");
        } catch (Exception e) {
            Ui.toast(this, "复制失败：" + e.getMessage());
        }
    }

    @Override
    protected void onDestroy() {
        stopped = true;
        super.onDestroy();
    }
}
