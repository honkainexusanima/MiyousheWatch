package com.miyoushe.watch;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 星布谷地公开卡池数据。个人抽卡记录目前没有公开链接，这里只做官方概率与保底分析。 */
public final class PlanetGacha {
    public static final String HOST = "https://prod-gacha-public-cn-outer.hygxbgd.com";
    public static final String PATH = "/api/v1/gacha/public/activities";
    public static final String API_URL = HOST + PATH + "?region=cn&lang=sc";
    public static final String NOTICE_URL = "https://planet.mihoyo.com/news/detail/159833";

    public static final class Item {
        public String name = "";
        public double prob;
        public int rank;
    }

    public static final class Pool {
        public int id;
        public String name = "";
        public String content = "";
        public String plain = "";
        public String start = "";
        public String end = "";
        public int baseType;
        public int probType;
        public boolean tenPity;
        public double baseRate;
        public double combinedRate;
        public String rateName = "";
        public String typeName = "";
        public String currency = "";
        public String costLine = "";
        public String pityLine = "";
        public String duplicateLine = "";
        public List<Item> items = new ArrayList<>();
        public int[] rankCount = new int[5];
        public double[] rankProb = new double[5];
        public int[] dupByRank = new int[5];
        public String duplicateItem = "";
    }

    private PlanetGacha() {}

    public static List<Pool> parse(JSONObject root) throws Exception {
        List<Pool> out = new ArrayList<>();
        JSONArray arr = root.optJSONArray("data");
        if (arr == null) throw new Exception(root.optString("message", "卡池数据为空"));
        for (int i = 0; i < arr.length(); i++) {
            JSONObject a = arr.optJSONObject(i);
            if (a == null) continue;
            Pool p = parsePool(a);
            if (!p.name.isEmpty()) out.add(p);
        }
        return out;
    }

    private static Pool parsePool(JSONObject a) throws Exception {
        Pool p = new Pool();
        p.id = a.optInt("activity_id", 0);
        p.baseType = a.optInt("base_pool_type", 0);
        p.probType = a.optInt("probability_type", 0);
        JSONArray contents = a.optJSONArray("contents");
        if (contents == null || contents.length() == 0) return p;
        JSONObject c = null;
        for (int i = 0; i < contents.length(); i++) {
            JSONObject o = contents.optJSONObject(i);
            if (o == null) continue;
            if (c == null || "sc".equals(o.optString("language", ""))) c = o;
            if ("sc".equals(o.optString("language", ""))) break;
        }
        if (c == null) return p;
        p.name = c.optString("activity_name", "");
        p.content = c.optString("content", "");
        p.plain = plain(p.content);
        String[] dates = dates(p.plain);
        p.start = dates[0];
        p.end = dates[1];
        p.tenPity = p.plain.contains("最多10次");

        Matcher base = Pattern.compile("基础概率为\\s*([0-9.]+)%").matcher(p.plain);
        if (base.find()) {
            try { p.baseRate = Double.parseDouble(base.group(1)); } catch (Exception ignored) {}
        }
        Matcher comb = Pattern.compile("综合概率（含保底）为\\s*([0-9.]+)%").matcher(p.plain);
        if (comb.find()) {
            try { p.combinedRate = Double.parseDouble(comb.group(1)); } catch (Exception ignored) {}
        }
        p.rateName = (p.probType == 1 || p.probType == 3) ? "套装服饰" : "奇迹品质家具";
        p.typeName = p.baseType == 1
                ? (p.probType == 2 ? "上新奇物 · 家具" : "上新奇物 · 服饰")
                : (p.probType == 4 ? "当季好礼 · 家具" : "当季好礼 · 服饰");
        p.currency = p.baseType == 1 ? "奇物海哨 / 露芽" : "小海哨 / 小星线或小积木";
        p.costLine = p.baseType == 1
                ? "约 80 露芽/抽，10 连 800 露芽（约 80 元）"
                : "奇造 1 次消耗 1 个小海哨；产出小星线/小积木";
        p.pityLine = p.baseType == 1
                ? (p.probType == 2 ? "每 10 抽至少 1 件当季奇迹或特等家具" : "每 10 抽至少 1 件套装内服饰")
                : "每 10 次奇造至少 1 次 20-24 个小星线/小积木";

        JSONArray items = c.optJSONArray("item_probability_list");
        if (items != null) {
            for (int i = 0; i < items.length(); i++) {
                JSONObject o = items.optJSONObject(i);
                if (o == null) continue;
                Item it = new Item();
                it.name = o.optString("item_name", "");
                it.rank = o.optInt("rank", 0);
                try { it.prob = Double.parseDouble(o.optString("probability", "0").replace("%", "")); }
                catch (Exception ignored) {}
                if (it.name.isEmpty()) continue;
                p.items.add(it);
                if (it.rank >= 0 && it.rank <= 4) {
                    p.rankCount[it.rank]++;
                    p.rankProb[it.rank] += it.prob;
                }
            }
        }

        JSONArray dup = c.optJSONArray("duplicate_transform_list");
        if (dup != null) {
            for (int i = 0; i < dup.length(); i++) {
                JSONObject o = dup.optJSONObject(i);
                if (o == null) continue;
                int num = o.optInt("trans_num", 0);
                p.duplicateItem = o.optString("to_item_name", p.duplicateItem);
                JSONArray names = o.optJSONArray("item_names");
                if (names == null || names.length() == 0) continue;
                int rank = rankOf(p.items, names.optString(0, ""));
                if (rank >= 0 && rank <= 4) p.dupByRank[rank] = num;
            }
        }
        if (!p.duplicateItem.isEmpty()) {
            StringBuilder sb = new StringBuilder("重复转化「").append(p.duplicateItem).append("」：");
            for (int r = 4; r >= 1; r--) {
                if (p.dupByRank[r] <= 0) continue;
                if (sb.charAt(sb.length() - 1) != '：') sb.append(" · ");
                sb.append(rankName(r)).append(" +").append(p.dupByRank[r]);
            }
            p.duplicateLine = sb.toString();
        }
        return p;
    }

    private static int rankOf(List<Item> items, String name) {
        for (Item it : items) if (it.name.equals(name)) return it.rank;
        return 0;
    }

    public static String rankName(int rank) {
        switch (rank) {
            case 4: return "彩";
            case 3: return "金";
            case 2: return "紫";
            case 1: return "蓝";
            default: return "其他";
        }
    }

    public static String plain(String html) {
        if (html == null) return "";
        String s = html.replace("<br>", "\n").replace("<br/>", "\n").replace("<br />", "\n");
        s = s.replaceAll("<[^>]+>", "");
        return s.replace("&nbsp;", " ").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&amp;", "&").trim();
    }

    private static String[] dates(String text) {
        String start = "";
        String end = "";
        Matcher m = Pattern.compile("(\\d{4}-\\d{2}-\\d{2} \\d{2}:\\d{2}:\\d{2})").matcher(text);
        if (m.find()) start = shortDate(m.group(1));
        if (m.find()) end = shortDate(m.group(1));
        return new String[]{start, end};
    }

    private static String shortDate(String s) {
        if (s.length() < 16) return s;
        return s.substring(0, 10).replace('-', '.') + " " + s.substring(11, 16);
    }

    public static String rateSummary(Pool p) {
        if (p.baseRate <= 0) return "概率以官方公示为准";
        String s = p.rateName + "基础 " + trim(p.baseRate) + "%";
        if (p.combinedRate > 0) s += " · 综合（含保底）" + trim(p.combinedRate) + "%";
        return s;
    }

    public static String rankSummary(Pool p) {
        StringBuilder sb = new StringBuilder();
        for (int r = 4; r >= 1; r--) {
            if (p.rankCount[r] == 0) continue;
            if (sb.length() > 0) sb.append(" · ");
            sb.append(rankName(r)).append(" ").append(p.rankCount[r]).append("件")
                    .append("（").append(trim(p.rankProb[r])).append("%）");
        }
        return sb.length() == 0 ? "暂无单品概率" : sb.toString();
    }

    public static String trim(double v) {
        String s = String.format(java.util.Locale.ROOT, "%.4f", v);
        while (s.endsWith("0")) s = s.substring(0, s.length() - 1);
        if (s.endsWith(".")) s = s.substring(0, s.length() - 1);
        return s;
    }
}
