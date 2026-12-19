package com.miyoushe.watch;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * 签到内核，按 MuxiaoWF/Venus v0.0.12 的 BBSDaily / BBSGameDaily 对齐：
 * 先读 getUserMissionsState（can_get_points==0 或 mission 58 已领奖视为今日完成），
 * 再对选中版块逐个 signIn；游戏先取绑定角色，再查 is_sign，未签才提交。
 * 1034 / success=1 统一回报「需极验」，由界面跳官方网页人工完成。
 */
public final class VenusDaily {
    private VenusDaily() {}

    public static final class Forum {
        public final int gid;
        public final String name;
        public final String label;
        Forum(int gid, String name, String label) {
            this.gid = gid;
            this.name = name;
            this.label = label;
        }
    }

    public static final class Game {
        public final String name;
        public final String biz;
        public final String actId;
        Game(String name, String biz, String actId) {
            this.name = name;
            this.biz = biz;
            this.actId = actId;
        }
    }

    /** Venus 的 9 个社区版块，gid 与 forumId 对齐。 */
    public static final Forum[] FORUMS = {
            new Forum(1, "崩坏3", "崩坏3"),
            new Forum(2, "原神", "原神"),
            new Forum(3, "崩坏2", "崩坏学园2"),
            new Forum(4, "未定事件簿", "未定事件簿"),
            new Forum(5, "大别野", "大别野"),
            new Forum(6, "星铁", "星穹铁道"),
            new Forum(8, "绝区零", "绝区零"),
            new Forum(9, "崩坏因缘精灵", "崩坏因缘精灵"),
            new Forum(10, "星布谷地", "星布谷地"),
    };

    /** Venus 国服游戏签到 7 项。 */
    public static final Game[] GAMES = {
            new Game("原神", "hk4e_cn", "e202311201442471"),
            new Game("星穹铁道", "hkrpg_cn", "e202304121516551"),
            new Game("绝区零", "nap_cn", "e202406242138391"),
            new Game("崩坏3", "bh3_cn", "e202306201626331"),
            new Game("崩坏学园2", "bh2_cn", "e202203291431091"),
            new Game("未定事件簿", "nxx_cn", "e202202251749321"),
            new Game("星布谷地", "hyg_cn", "e202611241658231"),
    };

    public static final class BbsState {
        public boolean completed;
        public int earnable;
    }

    /** Venus 的今日任务判断：can_get_points==0 或 mission_id=58 已领奖。 */
    public static BbsState bbsState() throws Api.ApiException, IOException {
        return bbsState(null);
    }

    public static BbsState bbsState(Map<String, String> geetest) throws Api.ApiException, IOException {
        Auth.bindVenus(true);
        try {
            return bbsStateInner(geetest);
        } finally {
            Auth.unbind();
        }
    }

    private static BbsState bbsStateInner(Map<String, String> geetest) throws Api.ApiException, IOException {
        JSONObject data;
        try {
            data = Api.bbsTasks(geetest);
        } catch (Api.ApiException e) {
            String alt = Auth.isLoginError(e.code, e.getMessage()) ? fallbackCookie() : null;
            if (alt == null) throw e;
            Auth.bindCookie(alt);
            data = Api.bbsTasks(geetest);
        }
        BbsState s = new BbsState();
        s.earnable = data.optInt("can_get_points", 0);
        s.completed = s.earnable == 0;
        JSONArray states = data.optJSONArray("states");
        if (states != null) {
            for (int i = 0; i < states.length(); i++) {
                JSONObject o = states.optJSONObject(i);
                if (o == null || o.optInt("mission_id", -1) != 58) continue;
                if (o.optBoolean("is_get_award", false) || o.optInt("is_get_award", 0) == 1) {
                    s.completed = true;
                }
                break;
            }
        }
        return s;
    }

    /** 主客户端账号的 Cookie；与当前 Cookie 相同、为空或缺 cookie_token 时返回 null。 */
    private static String fallbackCookie() {
        String alt = Prefs.cookie();
        if (alt == null || alt.trim().isEmpty()) return null;
        if (alt.equals(Auth.cookie())) return null;
        String ct = Http.firstNonEmpty(Http.getCookieValue(alt, "cookie_token"),
                Http.getCookieValue(alt, "cookie_token_v2"));
        return ct.isEmpty() ? null : alt;
    }

    /**
     * 单个社区版块签到。返回界面状态：成功 / 已签 / 需极验 / 登录失效 / 限流 / 失败。
     * Venus 的 1034 重试语义保留：非 1034、非登录失效的错误最多再试 3 次。
     */
    public static String signForum(Forum f, boolean allDone) {
        return signForum(f, allDone, null);
    }

    public static String signForum(Forum f, boolean allDone, Map<String, String> geetest) {
        Auth.bindVenus(true);
        try {
            return signForumInner(f, allDone, geetest);
        } finally {
            Auth.unbind();
        }
    }

    private static String signForumInner(Forum f, boolean allDone, Map<String, String> geetest) {
        if (allDone) return "今日已完成";
        // 签到工具账号的服务端 Cookie 经常是扫码换来的半套（只有 stoken/mid），
        // 社区接口只认 ltoken + cookie_token，直接打就会回 not login。
        // 先做体检；签名工具账号不可用时回落到主客户端账号（同一米游社账号的另一份 Cookie）。
        boolean usedFallback = false;
        String pre = Auth.bbsPreflight();
        if (!pre.isEmpty()) {
            String alt = fallbackCookie();
            if (alt == null) return pre;
            Auth.bindCookie(alt);
            usedFallback = true;
        }
        Http.Resp last = null;
        boolean refreshed = false;
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                last = Api.bbsSign(f.gid, geetest);
            } catch (Exception e) {
                String msg = e.getMessage();
                if (Auth.isLoginError(-1, msg)) {
                    if (!refreshed && Api.refreshCookieToken()) {
                        refreshed = true;
                        continue;
                    }
                    String alt = usedFallback ? null : fallbackCookie();
                    if (alt != null) {
                        Auth.bindCookie(alt);
                        usedFallback = true;
                        refreshed = false;
                        continue;
                    }
                    return "登录失效：请重新登录";
                }
                if (attempt == 2) return "失败：" + shortMsg(msg);
                sleep(1200);
                continue;
            }
            if (last.ok()) return "成功";
            if (last.code == -5003) return "已签";
            if (last.code == 1034) return "需极验";
            if (Auth.isLoginError(last.code, last.msg)) {
                if (!refreshed && Api.refreshCookieToken()) {
                    refreshed = true;
                    continue;
                }
                String alt = usedFallback ? null : fallbackCookie();
                if (alt != null) {
                    Auth.bindCookie(alt);
                    usedFallback = true;
                    refreshed = false;
                    continue;
                }
                return "登录失效：请重新登录";
            }
            if (last.code == 429) {
                if (attempt < 2) {
                    sleep(10000);
                    continue;
                }
                return "限流";
            }
            if (attempt == 2) return "失败：" + shortMsg(last.msg);
            sleep(1200);
        }
        return last == null ? "失败：无响应" : "失败：" + shortMsg(last.msg);
    }

    /**
     * 单个游戏签到，遍历该游戏下全部绑定角色。
     * Venus 的账号列表 → is_sign → sign 流程；429 冷却 10 秒，success=1 记为需极验。
     */
    public static String signGame(Game g) {
        return signGame(g, null);
    }

    public static String signGame(Game g, Map<String, String> geetest) {
        Auth.bindVenus(true);
        try {
            return signGameInner(g, geetest);
        } finally {
            Auth.unbind();
        }
    }

    private static String signGameInner(Game g, Map<String, String> geetest) {
        List<Map<String, String>> roles;
        try {
            roles = Api.gameRoles(g.name, g.biz);
        } catch (Exception e) {
            return "失败：" + shortMsg(e.getMessage());
        }
        if (roles == null || roles.isEmpty()) return "未绑定角色";

        int signed = 0, already = 0, failed = 0;
        for (int index = 0; index < roles.size(); index++) {
            Map<String, String> role = roles.get(index);
            if (index > 0) sleep(500);
            String region = role.get("region");
            String uid = role.get("game_uid");
            try {
                Http.Resp info = Api.gameSignInfo(g.name, g.actId, region, uid, geetest);
                if (!info.ok()) {
                    if (info.code == -100) return "登录失效";
                    // 游戏签到同样要立即弹极验：不能因为还有别的角色就继续等。
                    if (info.code == 1034) return "需极验";
                    failed++;
                    continue;
                }
                boolean isSign = info.data != null && (info.data.optBoolean("is_sign", false)
                        || info.data.optInt("is_sign", 0) == 1);
                if (isSign) {
                    already++;
                    continue;
                }
                Http.Resp sign = null;
                boolean done = false;
                for (int attempt = 0; attempt < 3; attempt++) {
                    sign = Api.gameSign(g.name, g.actId, region, uid, geetest);
                    if (sign.ok()) {
                        int success = sign.data == null ? 0 : sign.data.optInt("success", 0);
                        if (success == 1) {
                            return "需极验";
                        }
                        signed++;
                        done = true;
                        break;
                    }
                    if (sign.code == -5003) {
                        already++;
                        done = true;
                        break;
                    }
                    if (sign.code == -100) return "登录失效";
                    if (sign.code == 1034) return "需极验";
                    if (sign.code == 429) {
                        if (attempt < 2) {
                            sleep(10000);
                            continue;
                        }
                        failed++;
                        done = true;
                        break;
                    }
                    if (attempt == 2) {
                        failed++;
                        done = true;
                        break;
                    }
                    sleep(1500);
                }
                if (!done) failed++;
            } catch (Exception e) {
                failed++;
            }
            sleep(randomDelay(2000, 5000));
        }
        if (failed > 0 && signed == 0 && already == 0) return "失败 " + failed + "/" + roles.size();
        if (signed > 0) return "成功 " + signed + "/" + roles.size();
        if (already > 0) return "已签 " + already + "/" + roles.size();
        return "失败 0/" + roles.size();
    }


    /** 只读查询 9 个社区版块的今日签到状态；不调用签到接口。 */
    public static Map<Integer, String> forumStatuses() throws Api.ApiException, IOException {
        Auth.bindVenus(true);
        try {
            Map<Integer, String> out = new HashMap<>();
            BbsState all = null;
            try {
                all = bbsStateInner(null);
            } catch (Exception ignored) {
            }
            if (all != null && all.completed) {
                for (Forum f : FORUMS) out.put(f.gid, "已完成");
                return out;
            }
            for (Forum f : FORUMS) {
                try {
                    Http.Resp r = Api.missions(f.gid);
                    if (r.code == 1034) out.put(f.gid, "需验证");
                    else if (r.code == -100) out.put(f.gid, "登录失效");
                    else if (!r.ok() || r.data == null) out.put(f.gid, "查询失败");
                    else out.put(f.gid, missionDone(r.data) ? "已完成" : "未完成");
                } catch (Exception e) {
                    out.put(f.gid, "查询失败");
                }
            }
            return out;
        } finally {
            Auth.unbind();
        }
    }

    private static boolean missionDone(JSONObject data) {
        if (data.optInt("can_get_points", 1) == 0) return true;
        JSONArray states = data.optJSONArray("states");
        if (states != null) {
            for (int i = 0; i < states.length(); i++) {
                JSONObject o = states.optJSONObject(i);
                if (o != null && o.optInt("mission_id", -1) == 58
                        && (o.optBoolean("is_get_award", false) || o.optInt("is_get_award", 0) == 1)) {
                    return true;
                }
            }
        }
        return false;
    }

    /** 只读查询 7 个游戏的今日签到状态；不提交签到。 */
    public static Map<String, String> gameStatuses() throws Api.ApiException, IOException {
        Auth.bindVenus(true);
        try {
            Map<String, String> out = new HashMap<>();
            for (Game g : GAMES) out.put(g.name, gameStatusInner(g));
            return out;
        } finally {
            Auth.unbind();
        }
    }

    private static String gameStatusInner(Game g) {
        List<Map<String, String>> roles;
        try {
            roles = Api.gameRoles(g.name, g.biz);
        } catch (Exception e) {
            return "查询失败";
        }
        if (roles == null || roles.isEmpty()) return "未绑定";
        int signed = 0, unsigned = 0, errors = 0;
        for (int i = 0; i < roles.size(); i++) {
            Map<String, String> role = roles.get(i);
            if (i > 0) sleep(400);
            try {
                Http.Resp info = Api.gameSignInfo(g.name, g.actId, role.get("region"), role.get("game_uid"), null);
                if (info.code == 1034) return "需验证";
                if (info.code == -100) return "登录失效";
                if (!info.ok() || info.data == null) {
                    errors++;
                    continue;
                }
                boolean isSign = info.data.optBoolean("is_sign", false)
                        || info.data.optInt("is_sign", 0) == 1;
                if (isSign) signed++;
                else unsigned++;
            } catch (Exception e) {
                errors++;
            }
        }
        if (unsigned > 0) return "未完成 " + unsigned + "/" + roles.size();
        if (signed > 0) return "已完成";
        return errors > 0 ? "查询失败" : "未完成 0/" + roles.size();
    }

    public static boolean needsVerify(String status) {
        return status != null && status.startsWith("需极验");
    }

    public static boolean isBad(String status) {
        return status != null && (status.startsWith("失败") || status.equals("登录失效")
                || status.equals("未绑定角色") || status.equals("限流"));
    }

    private static int randomDelay(int min, int max) {
        if (max <= min) return min;
        return min + new Random().nextInt(max - min + 1);
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static String shortMsg(String s) {
        if (s == null || s.isEmpty()) return "接口错误";
        // 服务端有时直接回英文 not login，界面上按登录失效提示，避免出现原文
        if (Auth.isLoginError(-1, s)) return "登录失效，请重新登录签到工具";
        return s.length() > 32 ? s.substring(0, 32) : s;
    }
}
