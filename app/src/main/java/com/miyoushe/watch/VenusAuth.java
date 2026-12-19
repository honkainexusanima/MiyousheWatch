package com.miyoushe.watch;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** Venus 独立登录态：与主客户端账号完全分开，只服务签到 / 抽卡 / 云游戏工具。 */
public final class VenusAuth {
    private static final String K_COOKIE = "venus_cookie";
    private static final String K_ACCOUNTS = "venus_accounts";
    private static final String K_INDEX = "venus_account_index";

    private VenusAuth() {}

    public static boolean loggedIn() {
        return !cookie().isEmpty();
    }

    public static String cookie() {
        return Prefs.get(K_COOKIE, "");
    }

    /** 登录抓取阶段临时写入，确认资料后再 saveAccount。 */
    public static void setRuntimeCookie(String cookie) {
        Prefs.set(K_COOKIE, cookie == null ? "" : cookie);
    }

    public static List<Prefs.Account> accounts() {
        List<Prefs.Account> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(Prefs.get(K_ACCOUNTS, "[]"));
            for (int i = 0; i < arr.length(); i++) {
                Prefs.Account a = Prefs.Account.from(arr.optJSONObject(i));
                if (!a.cookie.isEmpty()) out.add(a);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private static void saveAccounts(List<Prefs.Account> list) {
        JSONArray arr = new JSONArray();
        for (Prefs.Account a : list) arr.put(a.toJson());
        Prefs.set(K_ACCOUNTS, arr.toString());
    }

    public static int activeIndex() {
        int n = accounts().size();
        if (n == 0) return -1;
        int idx = Prefs.getInt(K_INDEX, 0);
        return idx < 0 || idx >= n ? 0 : idx;
    }

    public static Prefs.Account current() {
        List<Prefs.Account> list = accounts();
        int idx = activeIndex();
        return idx < 0 ? null : list.get(idx);
    }

    /** 保存/更新 Venus 账号并切为当前账号。 */
    public static void saveAccount(String cookie, Model.User u) {
        List<Prefs.Account> list = accounts();
        Prefs.Account found = null;
        for (Prefs.Account a : list) {
            if (!u.uid.isEmpty() && u.uid.equals(a.uid)) {
                found = a;
                break;
            }
        }
        if (found == null) {
            found = new Prefs.Account();
            list.add(found);
        }
        found.cookie = cookie;
        found.uid = u.uid;
        found.nickname = u.nickname;
        found.avatar = u.avatar;
        found.signature = u.signature;
        found.level = u.level;
        found.follow = u.follow;
        found.fans = u.fans;
        saveAccounts(list);
        switchTo(list.indexOf(found));
        // 主客户端没有任何账号时，把刚登录的 Venus 账号同步一份到主账号列表，
        // 否则社区首页/社区经验仍会显示未登录，发帖和评论也会缺 Cookie。
        if (!Prefs.loggedIn()) Prefs.saveAccount(cookie, u);
    }

    public static void switchTo(int index) {
        List<Prefs.Account> list = accounts();
        if (index < 0 || index >= list.size()) return;
        Prefs.setInt(K_INDEX, index);
        Prefs.set(K_COOKIE, list.get(index).cookie);
    }

    /** 换票后回写当前 Venus 账号 Cookie。 */
    public static void updateCookie(String newCookie) {
        Prefs.Account a = current();
        if (a == null) {
            Prefs.set(K_COOKIE, newCookie);
            return;
        }
        a.cookie = newCookie;
        List<Prefs.Account> list = accounts();
        int idx = activeIndex();
        if (idx >= 0 && idx < list.size()) {
            list.set(idx, a);
            saveAccounts(list);
        }
        Prefs.set(K_COOKIE, newCookie);
    }

    public static void logout() {
        List<Prefs.Account> list = accounts();
        int idx = activeIndex();
        if (idx >= 0 && idx < list.size()) list.remove(idx);
        saveAccounts(list);
        if (list.isEmpty()) {
            Prefs.set(K_COOKIE, "");
            Prefs.setInt(K_INDEX, 0);
        } else {
            switchTo(Math.min(idx, list.size() - 1));
        }
    }

    public static String uid() {
        Prefs.Account a = current();
        return a == null ? "" : a.uid;
    }

    public static String nickname() {
        Prefs.Account a = current();
        return a == null ? "" : a.nickname;
    }
}
