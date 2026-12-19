package com.miyoushe.watch;

import android.content.Context;
import android.content.SharedPreferences;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 本地存储：多账号 Cookie、当前账号资料、主题、界面缩放、常用版块。 */
public final class Prefs {
    private static final String NAME = "mys_watch";
    private static SharedPreferences sp;
    private static boolean syncing;

    public static void init(Context c) {
        if (sp == null) sp = c.getApplicationContext().getSharedPreferences(NAME, Context.MODE_PRIVATE);
        migrateLegacy();
        adoptVenusAccount();
        loadCurrentMirror();
    }

    /**
     * 老用户只登录过 签到工具账号时，主客户端 cookie 为空，社区页会显示未登录，
     * 社区经验也无法发帖/评论。这里把当前 Venus 账号镜像为主客户端账号，保留独立账号列表。
     */
    private static void adoptVenusAccount() {
        if (sp == null || !get("cookie", "").isEmpty() || !accounts().isEmpty()) return;
        String cookie = get("venus_cookie", "");
        if (cookie.isEmpty()) return;
        Account a = null;
        try {
            JSONArray arr = new JSONArray(get("venus_accounts", "[]"));
            int idx = getInt("venus_account_index", 0);
            if (idx < 0 || idx >= arr.length()) idx = 0;
            for (int i = 0; i < arr.length(); i++) {
                Account t = Account.from(arr.optJSONObject(i));
                if (i == idx && !t.cookie.isEmpty()) {
                    a = t;
                    break;
                }
            }
        } catch (Exception ignored) {
        }
        if (a == null) {
            a = new Account();
        }
        a.cookie = cookie;
        List<Account> list = new ArrayList<>();
        list.add(a);
        saveAccounts(list);
        switchTo(0);
    }

    public static String get(String k, String def) {
        return sp.getString(k, def);
    }

    public static void set(String k, String v) {
        sp.edit().putString(k, v).apply();
        if (!syncing && isAccountField(k)) updateCurrentField(k, v);
    }

    public static boolean getBool(String k, boolean def) {
        return sp.getBoolean(k, def);
    }

    public static void setBool(String k, boolean v) {
        sp.edit().putBoolean(k, v).apply();
    }

    public static int getInt(String k, int def) {
        return sp.getInt(k, def);
    }

    public static void setInt(String k, int v) {
        sp.edit().putInt(k, v).apply();
    }

    public static boolean loggedIn() {
        return !get("cookie", "").isEmpty();
    }

    public static String cookie() {
        return get("cookie", "");
    }

    /** 登录抓取阶段临时写入 Cookie，不覆盖账号列表；确认资料后再 saveAccount。 */
    public static void setRuntimeCookie(String cookie) {
        sp.edit().putString("cookie", cookie).apply();
    }

    // ---------------- 多账号 ----------------

    public static final class Account {
        public String cookie = "";
        public String uid = "";
        public String nickname = "";
        public String avatar = "";
        public String signature = "";
        public int level;
        public int follow;
        public int fans;

        public JSONObject toJson() {
            JSONObject o = new JSONObject();
            try {
                o.put("cookie", cookie);
                o.put("uid", uid);
                o.put("nickname", nickname);
                o.put("avatar", avatar);
                o.put("signature", signature);
                o.put("level", level);
                o.put("follow", follow);
                o.put("fans", fans);
            } catch (Exception ignored) {
            }
            return o;
        }

        public static Account from(JSONObject o) {
            Account a = new Account();
            if (o == null) return a;
            a.cookie = o.optString("cookie", "");
            a.uid = o.optString("uid", "");
            a.nickname = o.optString("nickname", "");
            a.avatar = o.optString("avatar", "");
            a.signature = o.optString("signature", "");
            a.level = o.optInt("level", 0);
            a.follow = o.optInt("follow", 0);
            a.fans = o.optInt("fans", 0);
            return a;
        }

        public String label() {
            return nickname.isEmpty() ? (uid.isEmpty() ? "账号" : "UID " + uid) : nickname;
        }
    }

    public static List<Account> accounts() {
        List<Account> out = new ArrayList<>();
        try {
            JSONArray arr = new JSONArray(get("accounts", "[]"));
            for (int i = 0; i < arr.length(); i++) {
                Account a = Account.from(arr.optJSONObject(i));
                if (!a.cookie.isEmpty()) out.add(a);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    private static void saveAccounts(List<Account> list) {
        JSONArray arr = new JSONArray();
        for (Account a : list) arr.put(a.toJson());
        sp.edit().putString("accounts", arr.toString()).apply();
    }

    public static int activeIndex() {
        int n = accounts().size();
        if (n == 0) return -1;
        int idx = getInt("account_index", 0);
        return idx < 0 || idx >= n ? 0 : idx;
    }

    public static Account current() {
        List<Account> list = accounts();
        int idx = activeIndex();
        return idx < 0 ? null : list.get(idx);
    }

    /** 保存/更新一个账号并切为当前账号。 */
    public static void saveAccount(String cookie, Model.User u) {
        List<Account> list = accounts();
        Account found = null;
        for (Account a : list) {
            if (!u.uid.isEmpty() && u.uid.equals(a.uid)) { found = a; break; }
            if (u.uid.isEmpty() && cookie.equals(a.cookie)) { found = a; break; }
        }
        if (found == null) {
            found = new Account();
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
    }

    public static void switchTo(int index) {
        List<Account> list = accounts();
        if (index < 0 || index >= list.size()) return;
        sp.edit().putInt("account_index", index).apply();
        syncing = true;
        Account a = list.get(index);
        sp.edit().putString("cookie", a.cookie)
                .putString("uid", a.uid)
                .putString("nickname", a.nickname)
                .putString("avatar", a.avatar)
                .putString("signature", a.signature)
                .putInt("level", a.level)
                .putInt("follow", a.follow)
                .putInt("fans", a.fans)
                .apply();
        syncing = false;
    }

    public static void updateCurrent(Model.User u) {
        Account a = current();
        if (a == null) return;
        a.uid = u.uid;
        a.nickname = u.nickname;
        a.avatar = u.avatar;
        a.signature = u.signature;
        a.level = u.level;
        a.follow = u.follow;
        a.fans = u.fans;
        List<Account> list = accounts();
        int idx = activeIndex();
        if (idx >= 0 && idx < list.size()) {
            list.set(idx, a);
            saveAccounts(list);
        }
        switchTo(idx);
    }

    public static void updateCurrentCookie(String newCookie) {
        Account a = current();
        if (a == null) return;
        a.cookie = newCookie;
        List<Account> list = accounts();
        int idx = activeIndex();
        if (idx >= 0 && idx < list.size()) {
            list.set(idx, a);
            saveAccounts(list);
        }
        sp.edit().putString("cookie", newCookie).apply();
    }

    private static void updateCurrentField(String key, String value) {
        Account a = current();
        if (a == null) return;
        if ("uid".equals(key)) a.uid = value;
        else if ("nickname".equals(key)) a.nickname = value;
        else if ("avatar".equals(key)) a.avatar = value;
        else if ("signature".equals(key)) a.signature = value;
        else return;
        List<Account> list = accounts();
        int idx = activeIndex();
        if (idx >= 0 && idx < list.size()) {
            list.set(idx, a);
            saveAccounts(list);
        }
    }

    private static boolean isAccountField(String k) {
        return "uid".equals(k) || "nickname".equals(k) || "avatar".equals(k) || "signature".equals(k);
    }

    /** 退出当前账号：还有其它账号则自动切换，否则清空当前资料。 */
    public static void logout() {
        List<Account> list = accounts();
        int idx = activeIndex();
        if (idx >= 0 && idx < list.size()) list.remove(idx);
        saveAccounts(list);
        if (list.isEmpty()) {
            clearMirror();
        } else {
            switchTo(Math.min(idx, list.size() - 1));
        }
    }

    public static void logoutAll() {
        sp.edit().remove("accounts").remove("account_index").apply();
        clearMirror();
    }

    private static void clearMirror() {
        syncing = true;
        sp.edit().remove("cookie").remove("uid").remove("nickname").remove("avatar").remove("signature")
                .remove("level").remove("follow").remove("fans").apply();
        syncing = false;
    }

    private static void migrateLegacy() {
        if (!get("accounts", "").isEmpty()) return;
        String cookie = get("cookie", "");
        if (cookie.isEmpty()) return;
        Account a = new Account();
        a.cookie = cookie;
        a.uid = get("uid", "");
        a.nickname = get("nickname", "");
        a.avatar = get("avatar", "");
        a.signature = get("signature", "");
        a.level = getInt("level", 0);
        a.follow = getInt("follow", 0);
        a.fans = getInt("fans", 0);
        List<Account> list = new ArrayList<>();
        list.add(a);
        saveAccounts(list);
        sp.edit().putInt("account_index", 0).apply();
    }

    private static void loadCurrentMirror() {
        List<Account> list = accounts();
        int idx = activeIndex();
        if (idx >= 0) {
            Account a = list.get(idx);
            syncing = true;
            sp.edit().putString("cookie", a.cookie)
                    .putString("uid", a.uid)
                    .putString("nickname", a.nickname)
                    .putString("avatar", a.avatar)
                    .putString("signature", a.signature)
                    .putInt("level", a.level)
                    .putInt("follow", a.follow)
                    .putInt("fans", a.fans)
                    .apply();
            syncing = false;
        }
    }
}
