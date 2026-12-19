package com.miyoushe.watch;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** 云游戏签到：云原神 / 云绝区零钱包查询，支持网页抓 Token 与手动粘贴。 */
public class CloudSignActivity extends Activity {
    private LinearLayout content;
    private TextView genshinState;
    private TextView zzzState;
    private TextView genshinResult;
    private TextView zzzResult;
    private boolean busy;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "云游戏签到", "返回", v -> finish()));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 16));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        LinearLayout intro = Ui.col(this);
        intro.setBackground(Ui.round(Ui.CARD, 12, this));
        intro.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        intro.addView(Ui.bold(this, "钱包查询即签到", 13, Ui.TEXT));
        intro.addView(Ui.text(this, "云游戏每日首次查询钱包会发放免费时长。只需云游戏 Token，"
                + "不依赖米游社 Cookie，也不会触发社区极验。", 9, Ui.SUB));
        content.addView(intro);

        content.addView(Widgets.section(this, "云原神", null, null));
        content.addView(cloudCard("genshin"));

        content.addView(Widgets.section(this, "云绝区零", null, null));
        content.addView(cloudCard("zzz"));

        TextView note = Ui.text(this, "Token 获取：点「网页抓取」登录云原神，进入云游戏后自动保存；"
                + "云绝区零没有网页版，需从官方云游戏客户端抓包后手动粘贴。", 9, Ui.SUB);
        note.setPadding(0, Ui.dp(this, 8), 0, 0);
        content.addView(note);

        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    private View cloudCard(String game) {
        boolean genshin = "genshin".equals(game);
        LinearLayout card = Ui.col(this);
        card.setBackground(Ui.round(Ui.CARD, 12, this));
        card.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        LinearLayout.LayoutParams clp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.bottomMargin = Ui.dp(this, 7);
        card.setLayoutParams(clp);

        TextView state = Ui.text(this, tokenStatus(game), 10, Ui.SUB);
        if (genshin) genshinState = state; else zzzState = state;
        card.addView(state);

        TextView result = Ui.text(this, "尚未签到", 10, Ui.SUB);
        result.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
        result.setLineSpacing(0, 1.2f);
        if (genshin) genshinResult = result; else zzzResult = result;
        card.addView(result);

        LinearLayout row1 = Ui.row(this);
        row1.setPadding(0, Ui.dp(this, 4), 0, 0);
        row1.addView(button("立即签到", Ui.GREEN, v -> sign(game)), Ui.lp(0, Ui.dp(this, 34), 1));
        if (genshin) {
            TextView grab = button("网页抓取", Ui.ACCENT, v -> grab());
            LinearLayout.LayoutParams glp = Ui.lp(0, Ui.dp(this, 34), 1);
            glp.leftMargin = Ui.dp(this, 6);
            row1.addView(grab, glp);
        } else {
            TextView paste = button("粘贴 Token", Ui.ACCENT, v -> paste(game));
            LinearLayout.LayoutParams glp = Ui.lp(0, Ui.dp(this, 34), 1);
            glp.leftMargin = Ui.dp(this, 6);
            row1.addView(paste, glp);
        }
        card.addView(row1);

        LinearLayout row2 = Ui.row(this);
        row2.setPadding(0, Ui.dp(this, 5), 0, 0);
        if (genshin) {
            row2.addView(button("手动粘贴", Ui.SUB, v -> paste(game)), Ui.lp(0, Ui.dp(this, 30), 1));
            TextView clear = button("清除 Token", Ui.SUB, v -> clear(game));
            LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(this, 30), 1);
            lp.leftMargin = Ui.dp(this, 6);
            row2.addView(clear, lp);
        } else {
            TextView clear = button("清除 Token", Ui.SUB, v -> clear(game));
            row2.addView(clear, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 30)));
        }
        card.addView(row2);
        return card;
    }

    private TextView button(String text, int color, View.OnClickListener l) {
        TextView b = Ui.text(this, text, 10, color);
        b.setGravity(Gravity.CENTER);
        b.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 8, this));
        b.setOnClickListener(l);
        return b;
    }

    private String tokenKey(String game) {
        return "zzz".equals(game) ? "cloud_token_zzz" : "cloud_token_genshin";
    }

    private String tokenStatus(String game) {
        String t = Prefs.get(tokenKey(game), "");
        if (t.isEmpty()) return "Token：未录入";
        return "Token：已保存 · " + preview(t);
    }

    private String preview(String t) {
        if (t.length() <= 12) return t;
        return t.substring(0, 5) + "…" + t.substring(t.length() - 5);
    }

    private boolean valid(String token) {
        return token != null && token.length() >= 32 && !token.contains(" ")
                && !"undefined".equalsIgnoreCase(token) && !"null".equalsIgnoreCase(token);
    }

    private void sign(String game) {
        if (busy) return;
        String token = Prefs.get(tokenKey(game), "");
        if (!valid(token)) {
            Ui.toast(this, "请先获取并保存云游戏 Token");
            if ("genshin".equals(game)) grab();
            return;
        }
        busy = true;
        TextView result = "genshin".equals(game) ? genshinResult : zzzResult;
        result.setText("查询钱包中…");
        result.setTextColor(Ui.SUB);
        Ui.bg(() -> {
            try {
                Api.CloudResult c = Api.cloudSign(game, token);
                Ui.ui(() -> {
                    busy = false;
                    StringBuilder sb = new StringBuilder();
                    if (c.sendFreeTime > 0) {
                        sb.append("签到成功：今日发放 ").append(c.sendFreeTime).append(" 分钟");
                    } else if (c.freeTime >= 600) {
                        sb.append("余额充足：剩余 ").append(c.freeTime).append(" 分钟，本次无需领取");
                    } else if (c.freeTime >= 0) {
                        sb.append("今日已签或本次未发放，剩余 ").append(c.freeTime).append(" 分钟");
                    } else {
                        sb.append("钱包已响应，未返回免费时长");
                    }
                    if (!c.playCard.isEmpty()) sb.append("\n").append(c.playCard);
                    if (c.coin > 0) sb.append("\n").append(c.coinName).append("：").append(c.coin);
                    result.setText(sb.toString());
                    result.setTextColor(c.sendFreeTime > 0 ? Ui.GREEN : Ui.TEXT);
                    if (c.sendFreeTime > 0) Ui.toast(this, "云游戏签到成功");
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    busy = false;
                    result.setText("签到失败：" + e.getMessage());
                    result.setTextColor(Ui.RED);
                });
            }
        });
    }

    private void grab() {
        Intent i = new Intent(this, WebActivity.class);
        i.putExtra("url", "https://ys.mihoyo.com/cloud/");
        i.putExtra("title", "登录云原神");
        i.putExtra("capture_cloud", "genshin");
        startActivityForResult(i, 3001);
    }

    private void paste(String game) {
        String key = tokenKey(game);
        EditText input = new EditText(this);
        input.setHint("粘贴 x-rpc-combo_token（长度 ≥ 32）");
        input.setText(Prefs.get(key, ""));
        Ui.textSize(input, 10);
        input.setSingleLine(false);
        input.setMaxLines(4);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            if (cm.hasPrimaryClip() && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0) {
                String clip = cm.getPrimaryClip().getItemAt(0).coerceToText(this).toString().trim();
                if (valid(clip)) input.setText(clip);
            }
        } catch (Exception ignored) {
        }
        Lang.builder(this)
                .setTitle("粘贴云游戏 Token")
                .setView(input)
                .setPositiveButton("保存", (d, w) -> {
                    String t = input.getText().toString().trim();
                    if (!valid(t)) {
                        Ui.toast(this, "Token 形态不正确");
                        return;
                    }
                    Prefs.set(key, t);
                    refreshState();
                    Ui.toast(this, "Token 已保存");
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void clear(String game) {
        Lang.builder(this)
                .setTitle("清除 Token")
                .setMessage("清除后需重新获取才能签到。")
                .setPositiveButton("清除", (d, w) -> {
                    Prefs.set(tokenKey(game), "");
                    refreshState();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void refreshState() {
        if (genshinState != null) genshinState.setText(tokenStatus("genshin"));
        if (zzzState != null) zzzState.setText(tokenStatus("zzz"));
    }

    @Override
    protected void onResume() {
        super.onResume();
        refreshState();
    }
}
