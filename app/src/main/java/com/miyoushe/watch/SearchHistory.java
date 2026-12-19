package com.miyoushe.watch;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * 搜索历史：保存关键词、类型、分区和首屏结果快照。
 * 用本地 JSON 存储，断网也能从历史里回看上次搜到的帖子 / 话题 / 用户。
 */
public final class SearchHistory {
    private static final String KEY = "search_history_v1";
    private static final int MAX = 15;

    private SearchHistory() {}

    public static final class Entry {
        public String keyword = "";
        public String type = "post";
        public int gid;
        public int forum;
        public String scope = "全站";
        public long time;
        public boolean more;
        public String lastId = "";
        public List<Model.Post> posts = new ArrayList<>();
        public List<Model.Topic> topics = new ArrayList<>();
        public List<Model.User> users = new ArrayList<>();

        public int count() {
            return posts.size() + topics.size() + users.size();
        }

        public String timeLabel() {
            if (time <= 0) return "";
            return new SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(new Date(time * 1000));
        }
    }

    public static List<Entry> load() {
        List<Entry> out = new ArrayList<>();
        String raw = Prefs.get(KEY, "[]");
        try {
            JSONArray arr = new JSONArray(raw);
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Entry e = new Entry();
                e.keyword = o.optString("keyword", "");
                e.type = o.optString("type", "post");
                e.gid = o.optInt("gid", 0);
                e.forum = o.optInt("forum", 0);
                e.scope = o.optString("scope", "全站");
                e.time = o.optLong("time", 0);
                e.more = o.optBoolean("more", false);
                e.lastId = o.optString("last_id", "");
                e.posts = readPosts(o.optJSONArray("posts"));
                e.topics = readTopics(o.optJSONArray("topics"));
                e.users = readUsers(o.optJSONArray("users"));
                if (!e.keyword.isEmpty()) out.add(e);
            }
        } catch (Exception ignored) {
        }
        return out;
    }

    public static void save(String keyword, String type, int gid, int forum, String scope,
                            List<Model.Post> posts, List<Model.Topic> topics, List<Model.User> users,
                            boolean more, String lastId) {
        if (keyword == null || keyword.trim().isEmpty()) return;
        try {
            List<Entry> old = load();
            String key = keyword.trim().toLowerCase(Locale.ROOT) + "|" + type + "|" + gid + "|" + forum;
            for (int i = old.size() - 1; i >= 0; i--) {
                Entry e = old.get(i);
                String k = e.keyword.trim().toLowerCase(Locale.ROOT) + "|" + e.type + "|" + e.gid + "|" + e.forum;
                if (k.equals(key)) old.remove(i);
            }
            Entry e = new Entry();
            e.keyword = keyword.trim();
            e.type = type == null || type.isEmpty() ? "post" : type;
            e.gid = gid;
            e.forum = forum;
            e.scope = scope == null || scope.isEmpty() ? "全站" : scope;
            e.time = System.currentTimeMillis() / 1000;
            e.more = more;
            e.lastId = lastId == null ? "" : lastId;
            if (posts != null) e.posts = posts;
            if (topics != null) e.topics = topics;
            if (users != null) e.users = users;
            old.add(0, e);
            while (old.size() > MAX) old.remove(old.size() - 1);
            Prefs.set(KEY, toJson(old).toString());
        } catch (Exception ignored) {
        }
    }

    public static void clear() {
        Prefs.set(KEY, "[]");
    }

    public static void delete(Entry entry) {
        if (entry == null) return;
        List<Entry> all = load();
        for (int i = all.size() - 1; i >= 0; i--) {
            Entry e = all.get(i);
            if (e.keyword.equals(entry.keyword) && e.type.equals(entry.type)
                    && e.gid == entry.gid && e.forum == entry.forum && e.time == entry.time) {
                all.remove(i);
            }
        }
        Prefs.set(KEY, toJson(all).toString());
    }

    private static JSONArray toJson(List<Entry> entries) {
        JSONArray arr = new JSONArray();
        for (Entry e : entries) {
            try {
                JSONObject o = new JSONObject();
                o.put("keyword", e.keyword);
                o.put("type", e.type);
                o.put("gid", e.gid);
                o.put("forum", e.forum);
                o.put("scope", e.scope);
                o.put("time", e.time);
                o.put("more", e.more);
                o.put("last_id", e.lastId);
                o.put("posts", postsJson(e.posts));
                o.put("topics", topicsJson(e.topics));
                o.put("users", usersJson(e.users));
                arr.put(o);
            } catch (Exception ignored) {
            }
        }
        return arr;
    }

    private static JSONArray postsJson(List<Model.Post> list) throws Exception {
        JSONArray arr = new JSONArray();
        if (list == null) return arr;
        int n = Math.min(10, list.size());
        for (int i = 0; i < n; i++) {
            Model.Post p = list.get(i);
            JSONObject o = new JSONObject();
            o.put("id", p.id);
            o.put("uid", p.uid);
            o.put("title", cut(p.title, 200));
            o.put("content", cut(p.content, 600));
            o.put("cover", p.cover);
            o.put("author", p.author);
            o.put("author_uid", p.authorUid);
            o.put("avatar", p.avatar);
            o.put("forum", p.forum);
            o.put("time", p.time);
            o.put("view_type", p.viewType);
            o.put("like_num", p.likeNum);
            o.put("reply_num", p.replyNum);
            o.put("view_num", p.viewNum);
            o.put("created_at", p.createdAt);
            o.put("video_url", p.videoUrl);
            JSONArray imgs = new JSONArray();
            for (String s : p.images) imgs.put(s);
            o.put("images", imgs);
            arr.put(o);
        }
        return arr;
    }

    private static JSONArray topicsJson(List<Model.Topic> list) throws Exception {
        JSONArray arr = new JSONArray();
        if (list == null) return arr;
        int n = Math.min(10, list.size());
        for (int i = 0; i < n; i++) {
            Model.Topic t = list.get(i);
            JSONObject o = new JSONObject();
            o.put("id", t.id);
            o.put("name", t.name);
            o.put("desc", cut(t.desc, 300));
            o.put("cover", t.cover);
            o.put("view_num", t.viewNum);
            o.put("discuss_num", t.discussNum);
            o.put("post_num", t.postNum);
            arr.put(o);
        }
        return arr;
    }

    private static JSONArray usersJson(List<Model.User> list) throws Exception {
        JSONArray arr = new JSONArray();
        if (list == null) return arr;
        int n = Math.min(10, list.size());
        for (int i = 0; i < n; i++) {
            Model.User u = list.get(i);
            JSONObject o = new JSONObject();
            o.put("uid", u.uid);
            o.put("nickname", u.nickname);
            o.put("signature", cut(u.signature, 300));
            o.put("avatar", u.avatar);
            o.put("level", u.level);
            o.put("follow", u.follow);
            o.put("fans", u.fans);
            o.put("posts", u.posts);
            o.put("certification", u.certification);
            arr.put(o);
        }
        return arr;
    }

    private static List<Model.Post> readPosts(JSONArray arr) {
        List<Model.Post> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Model.Post p = new Model.Post();
            p.id = o.optString("id", "");
            p.uid = o.optString("uid", "");
            p.title = o.optString("title", "");
            p.content = o.optString("content", "");
            p.cover = o.optString("cover", "");
            p.author = o.optString("author", "");
            p.authorUid = o.optString("author_uid", "");
            p.avatar = o.optString("avatar", "");
            p.forum = o.optString("forum", "");
            p.time = o.optString("time", "");
            p.viewType = o.optInt("view_type", 1);
            p.likeNum = o.optInt("like_num", 0);
            p.replyNum = o.optInt("reply_num", 0);
            p.viewNum = o.optInt("view_num", 0);
            p.createdAt = o.optLong("created_at", 0);
            p.videoUrl = o.optString("video_url", "");
            JSONArray imgs = o.optJSONArray("images");
            if (imgs != null) for (int k = 0; k < imgs.length(); k++) p.images.add(imgs.optString(k, ""));
            out.add(p);
        }
        return out;
    }

    private static List<Model.Topic> readTopics(JSONArray arr) {
        List<Model.Topic> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Model.Topic t = new Model.Topic();
            t.id = o.optString("id", "");
            t.name = o.optString("name", "");
            t.desc = o.optString("desc", "");
            t.cover = o.optString("cover", "");
            t.viewNum = o.optInt("view_num", 0);
            t.discussNum = o.optInt("discuss_num", 0);
            t.postNum = o.optInt("post_num", 0);
            out.add(t);
        }
        return out;
    }

    private static List<Model.User> readUsers(JSONArray arr) {
        List<Model.User> out = new ArrayList<>();
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            Model.User u = new Model.User();
            u.uid = o.optString("uid", "");
            u.nickname = o.optString("nickname", "");
            u.signature = o.optString("signature", "");
            u.avatar = o.optString("avatar", "");
            u.level = o.optInt("level", 0);
            u.follow = o.optInt("follow", 0);
            u.fans = o.optInt("fans", 0);
            u.posts = o.optInt("posts", 0);
            u.certification = o.optString("certification", "");
            out.add(u);
        }
        return out;
    }

    private static String cut(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) + "…" : s;
    }
}
