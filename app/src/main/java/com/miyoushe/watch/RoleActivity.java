package com.miyoushe.watch;

import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 账号绑定角色中心：卡片、UID、战绩、官方记录；活动/成就等不稳定入口已移除。 */
public class RoleActivity extends android.app.Activity {
    private LinearLayout content;
    private boolean loading;

    private static final String[] GAME_NAMES = {"", "崩坏3", "原神", "未定事件簿", "?", "?", "星穹铁道", "?", "绝区零"};
    private static final String[] GAME_BIZ = {"", "bh3_cn", "hk4e_cn", "nxx_cn", "", "", "hkrpg_cn", "", "nap_cn"};

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        LinearLayout root = Ui.col(this);
        root.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 14));
        scroll.addView(root);
        setContentView(scroll);
        root.addView(Widgets.topBar(this, "我的角色", "刷新", v -> load()));
        content = Ui.col(this);
        root.addView(content);
        load();
    }

    private void load() {
        if (loading) return;
        if (!Prefs.loggedIn()) {
            content.removeAllViews();
            content.addView(Widgets.hint(this, "登录后读取账号绑定的游戏角色", "去登录",
                    v -> startActivity(new Intent(this, LoginActivity.class))));
            return;
        }
        loading = true;
        content.removeAllViews();
        content.addView(Ui.text(this, "正在读取角色…", 10, Ui.SUB));
        Ui.bg(() -> {
            JSONArray cards = null;
            String err = null;
            try {
                cards = Api.recordCards();
            } catch (Exception e) {
                err = e.getMessage();
            }
            if (cards == null || !hasBoundRole(cards)) {
                try {
                    cards = fallbackCards();
                    err = null;
                } catch (Exception e) {
                    err = e.getMessage();
                }
            }
            final JSONArray arr = cards;
            final String error = err;
            Ui.ui(() -> {
                loading = false;
                content.removeAllViews();
                if (arr != null && arr.length() > 0) {
                    renderCards(arr);
                } else {
                    content.addView(Ui.text(this, "未读取到绑定角色" + (error == null ? "" : "：" + error), 10, Ui.SUB));
                    content.addView(Widgets.hint(this, "可刷新重试，或复制官方记录链接到手机打开", "复制链接", v ->
                            copyLink("https://webstatic.mihoyo.com/app/community-game-records/?bbs_presentation_style=fullscreen&bbs_auth_required=true&v=101")));
                }
            });
        });
    }

    private JSONArray fallbackCards() throws Exception {
        JSONArray out = new JSONArray();
        for (int i = 0; i < GAME_NAMES.length; i++) {
            if (GAME_NAMES[i].isEmpty() || i >= GAME_BIZ.length || GAME_BIZ[i].isEmpty()) continue;
            java.util.List<java.util.Map<String, String>> roles;
            try {
                roles = Api.gameRoles(GAME_NAMES[i], Community.gameBiz(GAME_BIZ[i]));
            } catch (Exception ignored) {
                continue;
            }
            for (java.util.Map<String, String> role : roles) {
                JSONObject o = new JSONObject();
                o.put("has_role", true);
                o.put("game_id", i);
                o.put("game_role_id", role.get("game_uid"));
                o.put("nickname", role.get("nickname"));
                o.put("region", role.get("region"));
                o.put("region_name", role.get("region_name"));
                o.put("level", role.get("level"));
                o.put("is_public", true);
                o.put("url", "https://webstatic.mihoyo.com/app/community-game-records/?bbs_presentation_style=fullscreen&bbs_auth_required=true&v=101&gid="
                        + i + "&user_id=" + Prefs.get("uid", ""));
                out.put(o);
            }
        }
        if (out.length() == 0) throw new Exception("未取到绑定角色");
        return out;
    }

    private void renderCards(JSONArray arr) {
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null || !o.optBoolean("has_role", true)) continue;
            int gid = o.optInt("game_id", 0);
            String game = gid >= 0 && gid < GAME_NAMES.length && !GAME_NAMES[gid].isEmpty()
                    ? GAME_NAMES[gid] : ("游戏 " + gid);
            String roleId = o.optString("game_role_id", "");
            String server = o.optString("region", "");
            String cardUrl = o.optString("url", "");
            final String recordUrl = cardUrl.isEmpty()
                    ? "https://webstatic.mihoyo.com/app/community-game-records/?bbs_presentation_style=fullscreen&bbs_auth_required=true&v=101&gid="
                    + gid + "&user_id=" + Prefs.get("uid", "") : cardUrl;

            LinearLayout card = Ui.col(this);
            card.setBackground(Ui.round(Ui.CARD, 11, this));
            card.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
            LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = Ui.dp(this, 7);
            card.setLayoutParams(lp);

            LinearLayout head = Ui.row(this);
            TextView gameTag = Ui.text(this, game, 9, Ui.GOLD);
            gameTag.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 6, this));
            gameTag.setPadding(Ui.dp(this, 5), Ui.dp(this, 2), Ui.dp(this, 5), Ui.dp(this, 2));
            head.addView(gameTag);
            TextView name = Ui.bold(this, o.optString("nickname", "未命名"), 13, Ui.TEXT);
            LinearLayout.LayoutParams nlp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
            nlp.leftMargin = Ui.dp(this, 6);
            head.addView(name, nlp);
            card.addView(head);

            String meta = "Lv." + o.optInt("level", 0) + "  " + o.optString("region_name", server)
                    + "  UID " + roleId + (o.optBoolean("is_public", true) ? "" : "  · 未公开");
            card.addView(Ui.text(this, meta, 9, Ui.SUB));

            JSONArray data = o.optJSONArray("data");
            if (data != null && data.length() > 0) {
                LinearLayout stats = Ui.row(this);
                stats.setPadding(0, Ui.dp(this, 4), 0, 0);
                for (int k = 0; k < data.length() && k < 4; k++) {
                    JSONObject d = data.optJSONObject(k);
                    if (d == null) continue;
                    LinearLayout cell = Ui.col(this);
                    cell.setGravity(Gravity.CENTER);
                    TextView v = Ui.bold(this, d.optString("value", "-"), 12, Ui.TEXT);
                    v.setGravity(Gravity.CENTER);
                    cell.addView(v);
                    TextView l = Ui.text(this, d.optString("name", ""), 8, Ui.SUB);
                    l.setGravity(Gravity.CENTER);
                    cell.addView(l);
                    LinearLayout.LayoutParams clp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
                    cell.setLayoutParams(clp);
                    stats.addView(cell);
                }
                card.addView(stats);
            }

            LinearLayout actions = Ui.row(this);
            actions.setPadding(0, Ui.dp(this, 6), 0, 0);
            if (recordSupported(game) && !roleId.isEmpty()) {
                addAction(actions, "战绩", v -> showRecord(game, server, roleId, recordUrl));
            }
            addAction(actions, "复制链接", v -> copyLink(recordUrl));
            card.addView(actions);
            content.addView(card);
        }
        content.addView(Widgets.hint(this, "角色记录页由官方提供；可复制链接到手机查看完整记录", "复制链接", v ->
                copyLink("https://webstatic.mihoyo.com/app/community-game-records/?bbs_presentation_style=fullscreen&bbs_auth_required=true&v=101&user_id="
                        + Prefs.get("uid", ""))));
    }

    private boolean hasBoundRole(JSONArray arr) {
        if (arr == null) return false;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o != null && o.optBoolean("has_role", true)) return true;
        }
        return false;
    }

    /** 目前只有原神 / 星铁 / 绝区零有稳定的原生战绩接口。 */
    private boolean recordSupported(String game) {
        return "原神".equals(game) || "星穹铁道".equals(game) || "绝区零".equals(game);
    }

    private void addAction(LinearLayout row, String label, View.OnClickListener l) {
        TextView t = Ui.text(this, label, 9, Ui.ACCENT);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 7, this));
        t.setPadding(0, Ui.dp(this, 4), 0, Ui.dp(this, 4));
        LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(this, 28), 1);
        lp.rightMargin = Ui.dp(this, 4);
        t.setOnClickListener(l);
        row.addView(t, lp);
    }

    /** 战绩改为原生优先：直接请求 recordIndex，失败时给出官方页兜底。 */
    private void showRecord(String game, String server, String roleId, String officialUrl) {
        if (roleId.isEmpty()) {
            dialog(game + " · 战绩", "该角色未公开战绩记录。\n\n可复制记录链接到手机查看：\n" + officialUrl);
            return;
        }
        Ui.toast(this, "读取战绩…");
        Ui.bg(() -> {
            String text;
            try {
                JSONObject d = Api.recordIndex(game, server, roleId);
                text = recordSummary(d);
                if (text.trim().isEmpty()) {
                    text = "接口返回为空，可能是角色战绩未公开。\n\n可复制记录链接到手机查看：\n" + officialUrl;
                }
            } catch (Exception e) {
                text = "原生战绩读取失败：" + e.getMessage()
                        + "\n\n可复制记录链接到手机查看：\n" + officialUrl;
            }
            final String msg = text;
            Ui.ui(() -> recordDialog(game + " · 战绩", msg, officialUrl));
        });
    }

    private void recordDialog(String title, String msg, String officialUrl) {
        ScrollView sv = new ScrollView(this);
        TextView t = Ui.text(this, msg == null || msg.isEmpty() ? "暂无数据" : msg, 10, Ui.TEXT);
        t.setTextIsSelectable(true);
        t.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        sv.addView(t);
        Lang.builder(this).setTitle(title).setView(sv)
                .setPositiveButton("复制记录链接", (d, w) -> copyLink(officialUrl))
                .setNegativeButton("关闭", null).show();
    }

    private String recordSummary(JSONObject d) {
        if (d == null) return "";
        StringBuilder sb = new StringBuilder();
        JSONObject role = d.optJSONObject("role");
        if (role != null) {
            String name = role.optString("nickname", "");
            int level = role.optInt("level", 0);
            if (!name.isEmpty()) sb.append("角色：").append(name);
            if (level > 0) sb.append("  Lv.").append(level);
            if (sb.length() > 0) sb.append('\n');
        }
        JSONObject stats = d.optJSONObject("stats");
        if (stats != null) {
            java.util.Iterator<String> it = stats.keys();
            while (it.hasNext()) {
                String k = it.next();
                Object v = stats.opt(k);
                if (v == null || "null".equals(String.valueOf(v))) continue;
                sb.append(label(k)).append("：").append(v).append('\n');
            }
        }
        if (sb.length() == 0) appendJson(sb, d, 0);
        return sb.toString();
    }

    private String label(String key) {
        if ("active_day_number".equals(key)) return "活跃天数";
        if ("achievement_number".equals(key)) return "成就数";
        if ("anemoculus_number".equals(key)) return "风神瞳";
        if ("geoculus_number".equals(key)) return "岩神瞳";
        if ("electroculus_number".equals(key)) return "雷神瞳";
        if ("dendroculus_number".equals(key)) return "草神瞳";
        if ("hydroculus_number".equals(key)) return "水神瞳";
        if ("pyroculus_number".equals(key)) return "火神瞳";
        if ("cryoculus_number".equals(key)) return "冰神瞳";
        if ("anemoculus".equals(key)) return "风神瞳";
        if ("geoculus".equals(key)) return "岩神瞳";
        if ("avatar_number".equals(key)) return "角色数";
        if ("way_point_number".equals(key)) return "传送点";
        if ("domain_number".equals(key)) return "秘境";
        if ("luxurious_chest_number".equals(key)) return "华丽宝箱";
        if ("precious_chest_number".equals(key)) return "珍贵宝箱";
        if ("exquisite_chest_number".equals(key)) return "精致宝箱";
        if ("common_chest_number".equals(key)) return "普通宝箱";
        if ("magic_chest_number".equals(key)) return "奇馈宝箱";
        return key;
    }

    private void appendJson(StringBuilder sb, JSONObject d, int depth) {
        if (d == null) return;
        java.util.Iterator<String> it = d.keys();
        while (it.hasNext()) {
            String k = it.next();
            Object v = d.opt(k);
            if (v instanceof JSONObject) {
                if (depth < 2) appendJson(sb, (JSONObject) v, depth + 1);
            } else if (v instanceof JSONArray) {
                sb.append(k).append("：").append(((JSONArray) v).length()).append(" 项\n");
            } else if (v != null && !"null".equals(String.valueOf(v))) {
                sb.append(k).append("：").append(v).append('\n');
            }
        }
    }

    private void dialog(String title, String msg) {
        ScrollView sv = new ScrollView(this);
        TextView t = Ui.text(this, msg == null || msg.isEmpty() ? "暂无数据" : msg, 10, Ui.TEXT);
        t.setTextIsSelectable(true);
        t.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        sv.addView(t);
        Lang.builder(this).setTitle(title).setView(sv).setPositiveButton("关闭", null).show();
    }

    private void copyLink(String url) {
        if (url == null || url.isEmpty()) {
            Ui.toast(this, "记录链接为空");
            return;
        }
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("米游社角色记录", url));
            Ui.toast(this, "记录链接已复制");
        } catch (Exception e) {
            Ui.toast(this, "复制失败：" + e.getMessage());
        }
    }
}
