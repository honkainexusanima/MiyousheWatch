package com.miyoushe.watch;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONArray;
import org.json.JSONObject;

import java.net.URLDecoder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 抽卡记录：粘贴官方抽卡链接，统计五星与当前垫抽。支持原神/星铁/绝区零。 */
public class GachaActivity extends Activity {
    private EditText input;
    private LinearLayout out;
    private boolean busy;
    private boolean venus;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN);
        venus = getIntent().getBooleanExtra("venus", false);
        Auth.setVenus(venus);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "抽卡记录", "返回", v -> finish()));
        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 14));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        TextView tip = Ui.text(this, "已登录可直接用 stoken 生成原神/绝区零链接；也可粘贴游戏内「抽卡记录」网页链接。只读查询，不会修改账号。", 10, Ui.SUB);
        content.addView(tip);

        TextView planet = Ui.bold(this, "星布谷地抽卡链接 · 官方公开卡池数据 ›", 10, Ui.GOLD);
        planet.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
        planet.setOnClickListener(v -> startActivity(new android.content.Intent(this, PlanetGachaActivity.class)));
        content.addView(planet);

        input = new EditText(this);
        input.setHint("https://…authkey=…&region=…");
        Ui.textSize(input, 11);
        input.setMinLines(3);
        input.setGravity(Gravity.TOP);
        input.setBackground(Ui.round(Ui.CARD, 10, this));
        input.setPadding(Ui.dp(this, 8), Ui.dp(this, 6), Ui.dp(this, 8), Ui.dp(this, 6));
        content.addView(input, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 82)));

        TextView autoTip = Ui.text(this, "已登录时可直接用 stoken 生成链接，无需手动复制：", 9, Ui.SUB);
        autoTip.setPadding(0, Ui.dp(this, 7), 0, 0);
        content.addView(autoTip);
        LinearLayout autoRow = Ui.row(this);
        autoRow.setPadding(0, Ui.dp(this, 4), 0, 0);
        addAuto(autoRow, "原神", "原神");
        addAuto(autoRow, "绝区零", "绝区零");
        addAuto(autoRow, "星布谷地", "星布谷地");
        content.addView(autoRow);

        View go = Widgets.bigButton(this, "解析抽卡记录", Ui.ACCENT, v -> parse());
        LinearLayout.LayoutParams glp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40));
        glp.topMargin = Ui.dp(this, 8);
        content.addView(go, glp);

        out = Ui.col(this);
        content.addView(out);

        TextView help = Ui.text(this, "自动链接仅原神 / 绝区零；星布谷地没有个人抽卡记录链接，点「星布谷地」打开官方公开卡池数据；星铁仍用游戏内「抽卡记录」复制地址。authkey 有效期较短，过期后重新获取。", 9, Ui.SUB);
        help.setPadding(0, Ui.dp(this, 6), 0, 0);
        content.addView(help);

        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    private void addAuto(LinearLayout row, String label, String gameName) {
        TextView t = Ui.text(this, label, 10, Ui.ACCENT);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 8, this));
        t.setPadding(0, Ui.dp(this, 5), 0, Ui.dp(this, 5));
        LinearLayout.LayoutParams lp = Ui.lp(0, Ui.dp(this, 30), 1);
        lp.rightMargin = Ui.dp(this, 4);
        t.setOnClickListener(v -> autoFetch(gameName));
        row.addView(t, lp);
    }

    private void autoFetch(String gameName) {
        if ("星布谷地".equals(gameName)) {
            startActivity(new android.content.Intent(this, PlanetGachaActivity.class));
            return;
        }
        if (busy) return;
        if (!Auth.loggedIn()) {
            Ui.toast(this, "请先登录签到工具账号");
            startActivity(new android.content.Intent(this,
                    venus ? VenusLoginActivity.class : LoginActivity.class));
            return;
        }
        busy = true;
        out.removeAllViews();
        out.addView(Widgets.loading(this, "正在申请 " + gameName + " 抽卡链接…"));
        Ui.bg(() -> {
            Auth.bindVenus(venus);
            try {
                List<Map<String, String>> links = Api.gachaLinks(gameName);
                Ui.ui(() -> showLinks(gameName, links));
            } catch (Exception e) {
                Ui.ui(() -> {
                    out.removeAllViews();
                    out.addView(Widgets.hint(this, "自动获取失败：" + e.getMessage()
                            + "。可继续手动粘贴链接。", "重试", v -> autoFetch(gameName)));
                });
            } finally {
                Auth.unbind();
                busy = false;
            }
        });
    }

    private void showLinks(String gameName, List<Map<String, String>> links) {
        out.removeAllViews();
        out.addView(Ui.text(this, gameName + " 共 " + links.size() + " 个角色，点角色即可解析：", 10, Ui.SUB));
        for (Map<String, String> m : links) {
            LinearLayout card = Ui.col(this);
            card.setBackground(Ui.round(Ui.CARD, 10, this));
            card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
            LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 6);
            card.setLayoutParams(lp);
            card.addView(Ui.bold(this, m.get("nickname") + "  UID " + m.get("uid"), 12, Ui.TEXT));
            card.addView(Ui.text(this, "服务器 " + m.get("region"), 9, Ui.SUB));
            TextView copy = Ui.text(this, "复制链接 / 点卡片解析", 9, Ui.ACCENT);
            copy.setPadding(0, Ui.dp(this, 4), 0, 0);
            card.addView(copy);
            card.setOnClickListener(v -> {
                input.setText(m.get("url"));
                parse();
            });
            copy.setOnClickListener(v -> {
                android.content.ClipboardManager cm = (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                cm.setPrimaryClip(android.content.ClipData.newPlainText("抽卡链接", m.get("url")));
                Ui.toast(this, "链接已复制");
            });
            out.addView(card);
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        Auth.setVenus(venus);
    }

    private void parse() {
        if (busy) return;
        String url = input.getText().toString().trim();
        if (url.isEmpty()) {
            Ui.toast(this, "请先粘贴抽卡链接");
            return;
        }
        busy = true;
        out.removeAllViews();
        out.addView(Widgets.loading(this, "正在读取抽卡记录…"));
        Ui.bg(() -> {
            try {
                Map<String, String> q = parseQuery(url);
                String authkey = q.get("authkey");
                if (authkey == null || authkey.isEmpty()) throw new Exception("链接里没有 authkey");
                String region = q.get("region");
                if (region == null || region.isEmpty()) region = "cn_gf01";
                String type = detect(url);
                List<JSONObject> items = fetchAll(type, authkey, region);
                Ui.ui(() -> render(type, items));
            } catch (Exception e) {
                Ui.ui(() -> {
                    out.removeAllViews();
                    out.addView(Widgets.hint(this, "解析失败：" + e.getMessage(), "重试", v -> parse()));
                });
            } finally {
                busy = false;
            }
        });
    }

    private String detect(String url) {
        if (url.contains("hkrpg")) return "hkrpg";
        if (url.contains("nap") || url.contains("zzz")) return "nap";
        return "hk4e";
    }

    private List<JSONObject> fetchAll(String type, String authkey, String region) throws Exception {
        String host;
        String path;
        if ("hkrpg".equals(type)) {
            host = "https://public-operation-hkrpg.mihoyo.com";
            path = "/common/gacha_record/api/getGachaLog";
        } else if ("nap".equals(type)) {
            host = "https://public-operation-nap.mihoyo.com";
            path = "/common/gacha_record/api/getGachaLog";
        } else {
            host = "https://public-operation-hk4e.mihoyo.com";
            path = "/gacha_info/api/getGachaLog";
        }
        List<JSONObject> all = new ArrayList<>();
        String[] types;
        if ("hkrpg".equals(type)) types = new String[]{"11", "12", "1"};
        else if ("nap".equals(type)) types = new String[]{"2", "3", "1"};
        else types = new String[]{"301", "302", "200", "500"};
        for (String gachaType : types) {
            String end = "0";
            int guard = 0;
            while (guard++ < 30) {
                Map<String, String> q = new LinkedHashMap<>();
                q.put("authkey_ver", "1");
                q.put("sign_type", "2");
                q.put("lang", "zh-cn");
                q.put("region", region);
                q.put("authkey", authkey);
                q.put("page", "1");
                q.put("size", "20");
                q.put("gacha_type", gachaType);
                q.put("end_id", end);
                q.put("game_biz", "hkrpg".equals(type) ? "hkrpg_cn" : ("nap".equals(type) ? "nap_cn" : "hk4e_cn"));
                if ("nap".equals(type)) q.put("real_gacha_type", gachaType);
                JSONObject root = Http.get(host, path, q);
                int code = root.optInt("retcode", -1);
                if (code != 0) {
                    if (guard == 1) {
                        String msg = root.optString("message", "接口返回 " + code);
                        if (all.isEmpty() && !"301".equals(gachaType)) break;
                        if (all.isEmpty()) throw new Exception(msg);
                    }
                    break;
                }
                JSONArray list = root.optJSONObject("data") == null ? null : root.optJSONObject("data").optJSONArray("list");
                if (list == null || list.length() == 0) break;
                for (int i = 0; i < list.length(); i++) {
                    JSONObject item = list.optJSONObject(i);
                    if (item != null) all.add(item);
                }
                JSONObject last = list.optJSONObject(list.length() - 1);
                end = last == null ? "0" : last.optString("id", "0");
                if ("0".equals(end)) break;
            }
        }
        return all;
    }

    private void render(String type, List<JSONObject> items) {
        out.removeAllViews();
        if (items.isEmpty()) {
            out.addView(Widgets.hint(this, "没有读到记录，authkey 可能已过期", "重试", v -> parse()));
            return;
        }
        Map<String, List<JSONObject>> pools = new LinkedHashMap<>();
        for (JSONObject o : items) {
            String g = o.optString("gacha_type", "301");
            List<JSONObject> l = pools.get(g);
            if (l == null) {
                l = new ArrayList<>();
                pools.put(g, l);
            }
            l.add(o);
        }
        // 记录按时间倒序返回，统一按 id 升序（旧→新），便于计算垫抽
        for (List<JSONObject> l : pools.values()) {
            l.sort((a, b) -> {
                try {
                    return Long.compare(Long.parseLong(a.optString("id", "0")), Long.parseLong(b.optString("id", "0")));
                } catch (Exception e) {
                    return 0;
                }
            });
        }
        LinearLayout summary = Ui.col(this);
        summary.setBackground(Ui.round(Ui.CARD, 12, this));
        summary.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        TextView total = Ui.bold(this, "共 " + items.size() + " 抽", 14, Ui.TEXT);
        summary.addView(total);
        int five = 0;
        for (JSONObject o : items) if (isTop(o, type)) five++;
        TextView fiveTv = Ui.text(this, ("nap".equals(type) ? "S级 " : "五星 ") + five + " 个 · 出金率 " + String.format("%.2f%%", items.size() == 0 ? 0 : five * 100.0 / items.size()), 10, Ui.GOLD);
        summary.addView(fiveTv);
        out.addView(summary);

        for (Map.Entry<String, List<JSONObject>> e : pools.entrySet()) {
            List<JSONObject> l = e.getValue();
            if (l.isEmpty()) continue;
            int pity = l.size();
            int lastFive = -1;
            for (int i = l.size() - 1; i >= 0; i--) {
                if (isTop(l.get(i), type)) {
                    lastFive = i;
                    break;
                }
            }
            if (lastFive >= 0) pity = l.size() - 1 - lastFive;
            String poolName = poolName(type, e.getKey());
            LinearLayout card = Ui.col(this);
            card.setBackground(Ui.round(Ui.CARD, 10, this));
            card.setPadding(Ui.dp(this, 8), Ui.dp(this, 7), Ui.dp(this, 8), Ui.dp(this, 7));
            LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Ui.dp(this, 6);
            card.setLayoutParams(lp);
            card.addView(Ui.bold(this, poolName + " · " + l.size() + " 抽", 12, Ui.TEXT));
            boolean weapon = "302".equals(e.getKey()) || "12".equals(e.getKey()) || "3".equals(e.getKey());
            card.addView(Ui.text(this, "当前垫抽 " + pity + " · 距保底 " + Math.max(0, (weapon ? 80 : 90) - pity), 10, Ui.GOLD));
            for (JSONObject o : l) {
                if (!isTop(o, type)) continue;
                TextView item = Ui.text(this, o.optString("name", "?") + "  " + o.optString("time", ""), 10, Ui.SUB);
                item.setText(Icons.inline(item, o.optString("name", "?") + "  " + o.optString("time", ""), R.drawable.ic_star, 9, 0));
                card.addView(item);
            }
            out.addView(card);
        }
    }

    private boolean isTop(JSONObject o, String type) {
        String rank = o.optString("rank_type", "");
        return "nap".equals(type) ? "4".equals(rank) : "5".equals(rank);
    }

    private String poolName(String type, String gachaType) {
        if ("hk4e".equals(type)) {
            if ("301".equals(gachaType)) return "角色活动祈愿";
            if ("302".equals(gachaType)) return "武器活动祈愿";
            if ("200".equals(gachaType)) return "常驻祈愿";
        }
        if ("hkrpg".equals(type)) {
            if ("11".equals(gachaType) || "301".equals(gachaType)) return "角色活动跃迁";
            if ("12".equals(gachaType) || "302".equals(gachaType)) return "光锥活动跃迁";
            if ("1".equals(gachaType) || "200".equals(gachaType)) return "常驻跃迁";
        }
        if ("nap".equals(type)) {
            if ("2".equals(gachaType) || "301".equals(gachaType)) return "独家频段";
            if ("3".equals(gachaType) || "302".equals(gachaType)) return "音擎频段";
            if ("1".equals(gachaType) || "200".equals(gachaType)) return "常驻频段";
        }
        return "卡池 " + gachaType;
    }

    private Map<String, String> parseQuery(String url) {
        Map<String, String> map = new LinkedHashMap<>();
        try {
            int q = url.indexOf('?');
            String s = q >= 0 ? url.substring(q + 1) : url;
            for (String part : s.split("&")) {
                int i = part.indexOf('=');
                if (i <= 0) continue;
                String k = part.substring(0, i);
                String v = URLDecoder.decode(part.substring(i + 1), "UTF-8");
                if (!map.containsKey(k)) map.put(k, v);
            }
        } catch (Exception ignored) {
        }
        return map;
    }
}
