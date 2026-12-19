package com.miyoushe.watch;

import java.util.Set;

/** 后台执行签到方案：只跑社区/游戏/云游戏签到，不自动发帖、评论或点赞。 */
public final class CheckInRunner {
    public static final class Result {
        public String summary = "";
        public boolean needVerify;
        public boolean loginRequired;
        public int success;
        public int failed;
    }

    private CheckInRunner() {}

    public static Result run() {
        Result out = new Result();
        if (!VenusAuth.loggedIn()) {
            out.loginRequired = true;
            out.summary = "签到工具未登录，已跳过";
            return out;
        }
        Set<String> ids = CheckInStore.selectedIds();
        if (ids.isEmpty()) {
            out.summary = "签到方案未勾选项目";
            return out;
        }

        boolean hasForum = false;
        for (VenusDaily.Forum f : VenusDaily.FORUMS) {
            if (ids.contains("f" + f.gid) || ids.contains("e" + f.gid + "_sign")) hasForum = true;
        }

        Boolean bbsDone = null;
        String bbsProblem = null;
        if (hasForum) {
            try {
                bbsDone = VenusDaily.bbsState(null).completed;
            } catch (Api.ApiException e) {
                if (e.code == 1034) bbsProblem = "需极验";
                else if (e.code == -100) bbsProblem = "登录失效";
                else bbsProblem = "失败：" + shortMsg(e.getMessage());
            } catch (Exception e) {
                bbsProblem = "失败：" + shortMsg(e.getMessage());
            }
        }
        if (bbsProblem != null && VenusDaily.needsVerify(bbsProblem)) out.needVerify = true;

        StringBuilder log = new StringBuilder();
        if (hasForum) {
            for (VenusDaily.Forum f : VenusDaily.FORUMS) {
                if (!ids.contains("f" + f.gid) && !ids.contains("e" + f.gid + "_sign")) continue;
                String result = bbsProblem != null ? bbsProblem
                        : VenusDaily.signForum(f, bbsDone != null && bbsDone, null);
                record(out, log, "社区 · " + f.label, result);
                remember("f" + f.gid, result);
                remember("e" + f.gid + "_sign", result);
                if (VenusDaily.needsVerify(result)) out.needVerify = true;
                if ("成功".equals(result)) sleep(350);
            }
        }

        for (VenusDaily.Game g : VenusDaily.GAMES) {
            if (!ids.contains("g" + g.name)) continue;
            String result = VenusDaily.signGame(g, null);
            record(out, log, "游戏 · " + g.name, result);
            remember("g" + g.name, result);
            if (VenusDaily.needsVerify(result)) out.needVerify = true;
            if (result.startsWith("成功")) sleep(350);
        }

        if (ids.contains(CheckInStore.CLOUD_GENSHIN)) {
            String result = cloud("genshin", "cloud_token_genshin");
            record(out, log, "云游戏 · 云原神", result);
            remember(CheckInStore.CLOUD_GENSHIN, result);
        }
        if (ids.contains(CheckInStore.CLOUD_ZZZ)) {
            String result = cloud("zzz", "cloud_token_zzz");
            record(out, log, "云游戏 · 云绝区零", result);
            remember(CheckInStore.CLOUD_ZZZ, result);
        }

        int experience = 0;
        for (String id : ids) {
            if (id.startsWith("e") && !id.endsWith("_sign")) experience++;
        }
        if (experience > 0) log.append("社区经验发帖/评论/点赞已跳过（只自动签到）");
        out.summary = log.length() == 0 ? "没有可执行的签到项目" : log.toString().trim();
        return out;
    }

    private static String cloud(String game, String key) {
        String token = Prefs.get(key, "");
        if (token == null || token.length() < 32 || token.contains(" ")
                || "undefined".equalsIgnoreCase(token) || "null".equalsIgnoreCase(token)) {
            return "未配置 Token";
        }
        try {
            Api.CloudResult c = Api.cloudSign(game, token);
            if (c.sendFreeTime > 0) return "成功 +" + c.sendFreeTime + " 分钟";
            if (c.freeTime >= 600) return "余额充足 " + c.freeTime + " 分钟";
            if (c.freeTime >= 0) return "已签/未发放 剩余 " + c.freeTime + " 分钟";
            return "钱包已响应";
        } catch (Exception e) {
            return "失败：" + shortMsg(e.getMessage());
        }
    }

    /** 后台跑出的结果也写进当日记录，重进签到方案能看到；需极验这类中间态不写。 */
    private static void remember(String id, String result) {
        if (id == null || id.isEmpty()) return;
        if (result == null || result.isEmpty() || result.contains("极验")) return;
        CheckInDayState.put(id, result);
    }

    private static void record(Result out, StringBuilder log, String title, String result) {
        if (VenusDaily.isBad(result) || (result != null && result.startsWith("未配置"))) out.failed++;
        else out.success++;
        if (log.length() > 0) log.append('\n');
        log.append(title).append("：").append(result);
    }

    private static String shortMsg(String s) {
        if (s == null || s.isEmpty()) return "接口错误";
        return s.length() > 36 ? s.substring(0, 36) : s;
    }

    private static void sleep(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
