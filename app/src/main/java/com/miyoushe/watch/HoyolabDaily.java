package com.miyoushe.watch;

import org.json.JSONObject;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * HoYoLab 国际服游戏签到。只依赖主应用当前 Cookie，不走国服 Venus 账号。
 * 原神走 sol 接口，星穹铁道/绝区零走 luna os 接口。
 */
public final class HoyolabDaily {

    public static final class Game {
        public final String name;
        public final String base;
        public final String infoPath;
        public final String signPath;
        public final String actId;
        public final String signGame;
        public final String page;

        Game(String name, String base, String infoPath, String signPath,
             String actId, String signGame, String page) {
            this.name = name;
            this.base = base;
            this.infoPath = infoPath;
            this.signPath = signPath;
            this.actId = actId;
            this.signGame = signGame;
            this.page = page;
        }
    }

    public static final Game[] GAMES = {
            new Game("原神", "https://sg-hk4e-api.hoyolab.com",
                    "/event/sol/info", "/event/sol/sign?lang=en-us",
                    "e202102251931481", "hk4e",
                    "https://act.hoyolab.com/ys/event/signin-sea-v3/index.html?act_id=e202102251931481"),
            new Game("星穹铁道", "https://sg-public-api.hoyolab.com",
                    "/event/luna/hkrpg/os/info", "/event/luna/hkrpg/os/sign",
                    "e202303301540311", "hkrpg",
                    "https://act.hoyolab.com/bbs/event/signin/hkrpg/index.html?act_id=e202303301540311"),
            new Game("绝区零", "https://sg-public-api.hoyolab.com",
                    "/event/luna/zzz/os/info", "/event/luna/zzz/os/sign",
                    "e202406031448091", "zzz",
                    "https://act.hoyolab.com/bbs/event/signin/zzz/e202406031448091.html?act_id=e202406031448091")
    };

    private HoyolabDaily() {}

    /** 返回：成功 / 已签 / 需验证 / 登录失效 / 限流 / 失败：... */
    public static String sign(Game g) {
        Auth.bindVenus(false);
        try {
            return signInner(g);
        } finally {
            Auth.unbind();
        }
    }

    private static String signInner(Game g) {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("lang", "en-us");
        q.put("act_id", g.actId);
        Map<String, String> extra = new LinkedHashMap<>();
        extra.put("x-rpc-language", "en-us");
        extra.put("Referer", g.page);

        Http.Resp info = null;
        for (int attempt = 0; attempt < 2; attempt++) {
            try {
                info = Http.parse(Http.getWithGameHeaders(g.base, g.infoPath, q, g.signGame, extra).toString());
            } catch (Exception e) {
                if (attempt == 1) return "失败：" + shortMsg(e.getMessage());
                sleep(1500);
                continue;
            }
            if (info.code == -500001 && attempt == 0) {
                sleep(2500);
                continue;
            }
            break;
        }
        if (info == null) return "失败：无响应";
        if (info.code == -100) return "登录失效";
        if (!info.ok()) return "失败：" + shortMsg(info.msg);

        JSONObject data = info.data;
        if (data != null && (data.optBoolean("is_sign", false) || data.optInt("is_sign", 0) == 1)) {
            return "已签";
        }

        JSONObject body = new JSONObject();
        try {
            body.put("act_id", g.actId);
            body.put("lang", "en-us");
        } catch (Exception ignored) {
        }
        try {
            Http.Resp sign = Http.parse(Http.postWithGameHeaders(
                    g.base, g.signPath, body, g.signGame, extra).toString());
            if (sign.code == 1034) return "需验证";
            if (sign.code == -5003) return "已签";
            if (sign.code == -100) return "登录失效";
            if (sign.code == 429) return "限流";
            if (sign.code == 0) {
                JSONObject d = sign.data;
                JSONObject gt = d == null ? null : d.optJSONObject("gt_result");
                if (gt != null && gt.optInt("risk_code", 0) != 0) return "需验证";
                return "成功";
            }
            return "失败：" + shortMsg(sign.msg);
        } catch (Exception e) {
            return "失败：" + shortMsg(e.getMessage());
        }
    }

    public static boolean needsVerify(String status) {
        return status != null && status.equals("需验证");
    }

    public static boolean isBad(String status) {
        return status != null && (status.startsWith("失败") || status.equals("登录失效")
                || status.equals("限流"));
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
        return s.length() > 32 ? s.substring(0, 32) : s;
    }
}
