package com.miyoushe.watch;

import android.app.Activity;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import org.json.JSONObject;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 星布谷地卡池：读取官方公开概率接口，展示卡池、保底、重复转化和花费分析。 */
public class PlanetGachaActivity extends Activity {
    private LinearLayout out;
    private boolean busy;
    private List<PlanetGacha.Pool> pools;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "星布谷地卡池", "刷新", v -> load()));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 14));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);

        TextView tip = Ui.text(this, "官方公开卡池已接入。星布谷地目前没有个人抽卡记录网页链接，无法像原神/星铁那样粘贴 authkey；这里提供卡池概率、10 抽保底、重复转化和花费分析。", 9, Ui.SUB);
        tip.setPadding(0, 0, 0, Ui.dp(this, 6));
        content.addView(tip);

        LinearLayout tools = Ui.row(this);
        tools.setGravity(Gravity.CENTER_VERTICAL);
        TextView calc = pill("保底/花费计算", Ui.ACCENT);
        calc.setOnClickListener(v -> showCalculator());
        tools.addView(calc, Ui.lp(0, Ui.dp(this, 30), 1));
        TextView notice = pill("官方概率公示", Ui.GOLD);
        notice.setOnClickListener(v -> openNotice());
        LinearLayout.LayoutParams nlp = Ui.lp(0, Ui.dp(this, 30), 1);
        nlp.leftMargin = Ui.dp(this, 6);
        tools.addView(notice, nlp);
        content.addView(tools);

        TextView api = Ui.text(this, "星布谷地抽卡链接（官方公开数据）：prod-gacha-public-cn-outer.hygxbgd.com（点此复制）", 8, Ui.SUB);
        api.setPadding(0, Ui.dp(this, 5), 0, 0);
        api.setOnClickListener(v -> copy(PlanetGacha.API_URL, "公开卡池数据链接已复制"));
        content.addView(api);

        out = Ui.col(this);
        content.addView(out);
        load();

        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    private TextView pill(String text, int color) {
        TextView t = Ui.bold(this, text, 9, color);
        t.setGravity(Gravity.CENTER);
        t.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 8, this));
        return t;
    }

    private void load() {
        if (busy) return;
        busy = true;
        out.removeAllViews();
        out.addView(Widgets.loading(this, "正在读取星布谷地卡池…"));
        new Thread(() -> {
            List<PlanetGacha.Pool> result = null;
            String error = "";
            String cache = Prefs.get("planet_gacha_cache", "");
            try {
                Map<String, String> q = new HashMap<>();
                q.put("region", "cn");
                q.put("lang", "sc");
                JSONObject root = Http.get(PlanetGacha.HOST, PlanetGacha.PATH, q);
                int code = root.optInt("code", root.optInt("retcode", 0));
                if (code != 0) throw new Exception(root.optString("message", "接口返回 " + code));
                result = PlanetGacha.parse(root);
                Prefs.set("planet_gacha_cache", root.toString());
            } catch (Exception e) {
                error = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                if (!cache.isEmpty()) {
                    try {
                        result = PlanetGacha.parse(new JSONObject(cache));
                    } catch (Exception ignored) {
                    }
                }
            }
            final List<PlanetGacha.Pool> found = result;
            final String err = error;
            runOnUiThread(() -> {
                busy = false;
                if (found == null || found.isEmpty()) {
                    out.removeAllViews();
                    out.addView(Widgets.hint(this, "读取失败：" + err, "重试", v -> load()));
                    return;
                }
                pools = found;
                render(!err.isEmpty());
            });
        }).start();
    }

    private void render(boolean cached) {
        out.removeAllViews();
        LinearLayout summary = Ui.col(this);
        summary.setBackground(Ui.round(Ui.CARD, 11, this));
        summary.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
        LinearLayout.LayoutParams slp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        slp.topMargin = Ui.dp(this, 7);
        out.addView(summary, slp);

        int dress = 0;
        int furniture = 0;
        int season = 0;
        for (PlanetGacha.Pool p : pools) {
            if (p.baseType == 1) {
                if (p.probType == 2) furniture++;
                else dress++;
            } else season++;
        }
        summary.addView(Ui.bold(this, "当前 " + pools.size() + " 个卡池" + (cached ? " · 离线缓存" : ""), 12, Ui.TEXT));
        summary.addView(Ui.text(this, "上新奇物 " + dress + " 服饰 / " + furniture + " 家具 · 当季好礼 " + season + " 个", 9, Ui.SUB));
        summary.addView(Ui.text(this, "全部为 10 抽保底；保底只保证套装内服饰或当季奇迹/特等家具，不保证整套或指定部件。", 9, Ui.GOLD));

        for (PlanetGacha.Pool p : pools) {
            LinearLayout card = Ui.col(this);
            card.setBackground(Ui.round(Ui.CARD, 11, this));
            card.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 8));
            LinearLayout.LayoutParams clp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT);
            clp.topMargin = Ui.dp(this, 7);
            out.addView(card, clp);

            LinearLayout head = Ui.row(this);
            head.setGravity(Gravity.CENTER_VERTICAL);
            TextView type = Ui.text(this, p.typeName, 8, Ui.ACCENT);
            type.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 6, this));
            type.setPadding(Ui.dp(this, 4), Ui.dp(this, 1), Ui.dp(this, 4), Ui.dp(this, 1));
            head.addView(type);
            TextView time = Ui.text(this, (p.start.isEmpty() ? "" : p.start + " ~ " + p.end), 8, Ui.SUB);
            time.setGravity(Gravity.END);
            head.addView(time, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
            card.addView(head);

            TextView title = Ui.bold(this, p.name, 13, Ui.TEXT);
            title.setPadding(0, Ui.dp(this, 4), 0, 0);
            card.addView(title);
            card.addView(Ui.text(this, PlanetGacha.rateSummary(p), 9, Ui.GOLD));
            card.addView(Ui.text(this, (p.tenPity ? "◆ 10 抽保底：" + p.pityLine : p.pityLine), 9, Ui.TEXT));
            card.addView(Ui.text(this, p.costLine, 8, Ui.SUB));
            TextView rank = Ui.text(this, "单品：" + PlanetGacha.rankSummary(p), 8, Ui.SUB);
            rank.setMaxLines(2);
            card.addView(rank);
            if (!p.duplicateLine.isEmpty()) {
                TextView dup = Ui.text(this, p.duplicateLine, 8, Ui.SUB);
                dup.setMaxLines(2);
                card.addView(dup);
            }

            TextView more = Ui.text(this, "查看全部单品与官方规则 ›", 8, Ui.ACCENT);
            more.setPadding(0, Ui.dp(this, 4), 0, 0);
            card.addView(more);
            card.setOnClickListener(v -> showDetail(p));
        }

        TextView end = Ui.text(this, "数据来自官方公开概率接口 · 消耗按 80 露芽/抽估算", 8, Ui.SUB);
        end.setGravity(Gravity.CENTER);
        end.setPadding(0, Ui.dp(this, 9), 0, Ui.dp(this, 4));
        out.addView(end);
    }

    private void showDetail(PlanetGacha.Pool p) {
        ScrollView sv = new ScrollView(this);
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 12), Ui.dp(this, 8), Ui.dp(this, 12), Ui.dp(this, 8));
        box.addView(Ui.bold(this, p.name, 14, Ui.TEXT));
        box.addView(Ui.text(this, p.typeName + " · " + p.start + " ~ " + p.end, 9, Ui.SUB));
        box.addView(Ui.text(this, PlanetGacha.rateSummary(p), 10, Ui.GOLD));
        box.addView(Ui.text(this, p.costLine, 9, Ui.TEXT));
        box.addView(Ui.text(this, "保底：" + p.pityLine, 9, Ui.TEXT));
        if (!p.duplicateLine.isEmpty()) box.addView(Ui.text(this, p.duplicateLine, 9, Ui.SUB));
        box.addView(Ui.text(this, "全部单品与概率：", 10, Ui.TEXT));

        for (int r = 4; r >= 0; r--) {
            if (p.rankCount[r] == 0) continue;
            box.addView(Ui.bold(this, PlanetGacha.rankName(r) + " · " + p.rankCount[r] + " 件 · 合计 "
                    + PlanetGacha.trim(p.rankProb[r]) + "%", 9, r == 4 ? Ui.GOLD : Ui.SUB));
            for (PlanetGacha.Item it : p.items) {
                if (it.rank != r) continue;
                box.addView(Ui.text(this, "  " + it.name + "  " + PlanetGacha.trim(it.prob) + "%", 9, Ui.TEXT));
            }
        }
        box.addView(Ui.text(this, "官方规则全文：", 10, Ui.TEXT));
        box.addView(Ui.text(this, p.plain, 8, Ui.SUB));
        sv.addView(box);

        Lang.builder(this).setTitle("卡池详情").setView(sv)
                .setPositiveButton("关闭", null).show();
    }

    private void showCalculator() {
        LinearLayout box = Ui.col(this);
        box.setPadding(Ui.dp(this, 12), Ui.dp(this, 6), Ui.dp(this, 12), Ui.dp(this, 6));
        box.addView(Ui.text(this, "按「上新奇物」80 露芽/抽估算；当前垫抽 0-9。", 9, Ui.SUB));

        LinearLayout row = Ui.row(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.addView(Ui.text(this, "当前垫抽", 10, Ui.TEXT), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        EditText pity = num("0");
        row.addView(pity, Ui.lp(Ui.dp(this, 54), Ui.dp(this, 32)));
        box.addView(row);

        LinearLayout row2 = Ui.row(this);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        row2.setPadding(0, Ui.dp(this, 4), 0, 0);
        row2.addView(Ui.text(this, "计划抽数", 10, Ui.TEXT), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        EditText plan = num("10");
        row2.addView(plan, Ui.lp(Ui.dp(this, 54), Ui.dp(this, 32)));
        box.addView(row2);

        TextView result = Ui.text(this, "", 10, Ui.ACCENT);
        result.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 4));
        box.addView(result);

        TextWatcher watcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
            @Override public void afterTextChanged(Editable s) { updateCalc(pity, plan, result); }
        };
        pity.addTextChangedListener(watcher);
        plan.addTextChangedListener(watcher);
        updateCalc(pity, plan, result);

        Lang.builder(this).setTitle("保底/花费计算").setView(box)
                .setPositiveButton("关闭", null).show();
    }

    private EditText num(String value) {
        EditText e = new EditText(this);
        e.setText(value);
        e.setGravity(Gravity.CENTER);
        e.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        Ui.textSize(e, 11);
        e.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 7, this));
        return e;
    }

    private void updateCalc(EditText pityE, EditText planE, TextView result) {
        int pity = clamp(pityE.getText().toString(), 0, 9, 0);
        int plan = clamp(planE.getText().toString(), 1, 200, 10);
        int guaranteed = (pity + plan) / 10 - pity / 10;
        int next = 10 - pity;
        String text = "至少保底 " + guaranteed + " 件套装内服饰；下一件保底在第 " + next + " 抽。\n"
                + "最多花费 " + (plan * 80) + " 露芽 ≈ " + (plan * 8) + " 元（按 80 露芽/抽）。\n"
                + "保底不保证整套，也不保证指定部件；重复部件会转成奇物星布，可奇兑未获得部件。";
        result.setText(text);
    }

    private int clamp(String s, int min, int max, int def) {
        try {
            int v = Integer.parseInt(s.trim());
            return Math.max(min, Math.min(max, v));
        } catch (Exception e) {
            return def;
        }
    }

    private void openNotice() {
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(PlanetGacha.NOTICE_URL)));
        } catch (Exception e) {
            copy(PlanetGacha.NOTICE_URL, "没有可用浏览器，官方公示链接已复制");
        }
    }

    private void copy(String text, String toast) {
        try {
            ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
            cm.setPrimaryClip(ClipData.newPlainText("星布谷地卡池", text));
            Ui.toast(this, toast);
        } catch (Exception e) {
            Ui.toast(this, "复制失败");
        }
    }
}
