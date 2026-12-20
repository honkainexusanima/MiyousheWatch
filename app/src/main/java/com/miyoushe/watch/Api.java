package com.miyoushe.watch;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** 米游社社区接口封装（全部为 2026-11 实测可用的 wapi/api 路径）。 */
public final class Api {

    public static class ApiException extends Exception {
        public final int code;

        public ApiException(int code, String message) {
            super(message);
            this.code = code;
        }
    }

    public static class Page<T> {
        public List<T> list = new ArrayList<>();
        public String lastId = "";
        public boolean last = true;
    }

    // ---------------- 首页 ----------------

    public static List<Model.Post> homeRecommended(int gid) throws IOException, ApiException {
        Map<String, String> q = new HashMap<>();
        q.put("gids", String.valueOf(gid));
        Http.Resp r = Http.parse(Http.get(Http.bbsStatic(), "/apihub/wapi/webHome", q).toString());
        check(r);
        List<Model.Post> out = new ArrayList<>();
        JSONObject data = r.data;
        if (data == null) return out;
        JSONArray arr = data.optJSONArray("recommended_posts");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                if (item == null) continue;
                Model.Post p = parsePost(item.optJSONObject("post"), item.optJSONObject("user"),
                        item.optJSONObject("forum"), item.optJSONObject("stat"));
                if (p.id.isEmpty()) continue;
                if (p.cover.isEmpty()) {
                    JSONObject cover = item.optJSONObject("cover");
                    if (cover != null) p.cover = cover.optString("url", cover.optString("image", ""));
                }
                JSONArray imgs = item.optJSONArray("image_list");
                if (imgs != null) {
                    for (int k = 0; k < imgs.length(); k++) {
                        JSONObject im = imgs.optJSONObject(k);
                        String u = im == null ? "" : im.optString("url", "");
                        if (!u.isEmpty() && !p.images.contains(u)) p.images.add(u);
                    }
                    if (p.cover.isEmpty() && !p.images.isEmpty()) p.cover = p.images.get(0);
                }
                JSONArray vods = item.optJSONArray("vod_list");
                if (vods != null && vods.length() > 0) {
                    JSONObject v = vods.optJSONObject(0);
                    p.videoUrl = vodUrl(v);
                    if (!p.videoUrl.isEmpty()) {
                        p.viewType = 5;
                        if (p.cover.isEmpty() && v != null) p.cover = v.optString("cover", "");
                    }
                }
                out.add(p);
            }
        }
        return out;
    }

    public static List<Model.Post> homeOfficial(int gid) throws IOException, ApiException {
        Map<String, String> q = new HashMap<>();
        q.put("gids", String.valueOf(gid));
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/apihub/api/home/new", q).toString());
        check(r);
        List<Model.Post> out = new ArrayList<>();
        JSONObject official = r.data == null ? null : r.data.optJSONObject("official");
        JSONArray arr = official == null ? null : official.optJSONArray("data");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Model.Post p = new Model.Post();
                p.id = o.optString("post_id", "");
                p.title = o.optString("title", "");
                p.cover = firstNonEmpty(o.optString("cover", ""), o.optString("image_url", ""),
                        o.optJSONObject("image") == null ? "" : o.optJSONObject("image").optString("url", ""));
                p.forum = o.optString("label", "官方");
                p.viewType = 1;
                String d = o.optString("date", "");
                try {
                    p.createdAt = Long.parseLong(d);
                } catch (Exception ignored) {
                }
                p.time = time(p.createdAt);
                out.add(p);
            }
        }
        return out;
    }

    // ---------------- 版块 ----------------

    public static List<Model.GameForums> forums() throws IOException, ApiException {
        Http.Resp r = Http.parse(Http.get(Http.bbsStatic(), "/apihub/wapi/getAllGamesForums", null).toString());
        check(r);
        List<Model.GameForums> out = new ArrayList<>();
        JSONArray list = r.data == null ? null : r.data.optJSONArray("list");
        if (list == null) return out;
        for (int i = 0; i < list.length(); i++) {
            JSONObject g = list.optJSONObject(i);
            if (g == null) continue;
            Model.GameForums gf = new Model.GameForums();
            gf.gameId = g.optInt("game_id", 0);
            gf.gameName = gameName(gf.gameId);
            JSONArray fs = g.optJSONArray("forums");
            if (fs != null) {
                for (int j = 0; j < fs.length(); j++) {
                    JSONObject f = fs.optJSONObject(j);
                    if (f == null) continue;
                    Model.Forum forum = new Model.Forum();
                    forum.id = f.optInt("id", 0);
                    forum.gameId = gf.gameId;
                    forum.name = f.optString("name", "");
                    forum.icon = f.optString("icon", "");
                    forum.desc = f.optString("des", "");
                    if (forum.id > 0 && forum.name.length() > 0) gf.forums.add(forum);
                }
            }
            if (!gf.forums.isEmpty()) out.add(gf);
        }
        return out;
    }

    public static Model.Page<Model.Post> forumPosts(int forumId, int sortType, String lastId)
            throws IOException, ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("forum_id", String.valueOf(forumId));
        q.put("is_good", "false");
        q.put("is_hot", "false");
        q.put("page_size", "20");
        q.put("sort_type", String.valueOf(sortType));
        if (lastId != null && !lastId.isEmpty() && !"0".equals(lastId)) q.put("last_id", lastId);
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/post/wapi/getForumPostList", q).toString());
        check(r);
        Model.Page<Model.Post> page = new Model.Page<>();
        if (r.data != null) {
            page.lastId = r.data.optString("last_id", "");
            page.last = r.data.optBoolean("is_last", true);
            JSONArray list = r.data.optJSONArray("list");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) {
                    JSONObject item = list.optJSONObject(i);
                    if (item == null) continue;
                    Model.Post p = parsePost(item.optJSONObject("post"), item.optJSONObject("user"),
                            item.optJSONObject("forum"), item.optJSONObject("stat"));
                    if (!p.id.isEmpty()) page.list.add(p);
                }
            }
        }
        return page;
    }

    public static Model.Post postFull(String postId) throws IOException, ApiException {
        Map<String, String> q = new HashMap<>();
        q.put("post_id", postId);
        q.put("read", "1");
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/post/wapi/getPostFull", q).toString());
        check(r);
        JSONObject box = r.data == null ? null : r.data.optJSONObject("post");
        if (box == null) throw new ApiException(-1, "帖子不存在");
        JSONObject post = box.optJSONObject("post");
        JSONObject author = box.optJSONObject("user");
        Model.Post p = parsePost(post, author, box.optJSONObject("forum"),
                box.optJSONObject("stat"));
        // getPostFull 的 self_operation 在 box 外层，不在内层 post 里；详情页点赞/收藏状态要从这里补。
        JSONObject self = box.optJSONObject("self_operation");
        if (self != null) {
            if (self.has("attitude")) {
                p.liked = self.optInt("attitude", 0) == 1;
            } else {
                p.liked = self.optBoolean("is_upvote", self.optBoolean("is_liked", false));
            }
            if (!p.liked && self.optInt("upvote_type", 0) == 1) p.liked = true;
            p.collected = self.optBoolean("is_collected", false);
        }
        JSONObject rel = box.optJSONObject("follow_relation");
        if (rel == null && author != null) rel = author.optJSONObject("follow_relation");
        if (rel != null) p.authorFollowing = rel.optBoolean("is_following", false);
        if (p.content.isEmpty() && post != null) p.content = post.optString("content", "");
        JSONArray vods = box.optJSONArray("vod_list");
        if (vods != null && vods.length() > 0) {
            JSONObject v = vods.optJSONObject(0);
            if (v != null) {
                p.videoUrl = vodUrl(v);
                if (p.cover.isEmpty()) p.cover = v.optString("cover", "");
            }
        }
        JSONArray imgs = post == null ? null : post.optJSONArray("images");
        if (imgs != null) {
            for (int i = 0; i < imgs.length(); i++) {
                String s = imgs.optString(i, "");
                if (!s.isEmpty() && !p.images.contains(s)) p.images.add(s);
            }
        }
        if (p.images.isEmpty()) extractImages(p.content, p.images);
        return p;
    }

    /** 拉取全部评论（最多 15 页），供本地保存使用。 */
    public static List<Model.Notice> allReplies(String postId) throws IOException, ApiException {
        List<Model.Notice> out = new ArrayList<>();
        String last = "";
        for (int i = 0; i < 15; i++) {
            Model.Page<Model.Notice> page = replies(postId, last, "1");
            out.addAll(page.list);
            if (page.last || page.lastId.isEmpty() || page.lastId.equals(last)) break;
            last = page.lastId;
        }
        return out;
    }

    public static Model.Page<Model.Notice> replies(String postId, String lastId, String sort)
            throws IOException, ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("post_id", postId);
        q.put("size", "15");
        if (lastId != null && !lastId.isEmpty()) q.put("last_id", lastId);
        q.put("order_type", sort == null || sort.isEmpty() ? "1" : sort);
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/post/wapi/getPostReplies", q).toString());
        check(r);
        Model.Page<Model.Notice> page = new Model.Page<>();
        if (r.data != null) {
            page.lastId = r.data.optString("last_id", "");
            page.last = r.data.optBoolean("is_last", true);
            page.total = r.data.optInt("total_reply_num", -1);
            JSONArray list = r.data.optJSONArray("list");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) {
                    JSONObject item = list.optJSONObject(i);
                    if (item == null) continue;
                    Model.Notice n = parseReplyItem(item);
                    if (!n.id.isEmpty()) page.list.add(n);
                }
            }
        }
        return page;
    }

    /** 楼中楼：官方接口必须带 floor_id；last_id 从 0 开始翻页。 */
    public static Model.Page<Model.Notice> subReplies(String postId, String rootReplyId,
                                                      int floorId, String lastId)
            throws IOException, ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("post_id", postId);
        q.put("reply_id", rootReplyId);
        q.put("floor_id", String.valueOf(floorId));
        q.put("size", "15");
        q.put("last_id", lastId == null || lastId.isEmpty() ? "0" : lastId);
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/post/api/getSubReplies", q).toString());
        check(r);
        Model.Page<Model.Notice> page = new Model.Page<>();
        if (r.data != null) {
            page.lastId = r.data.optString("last_id", "");
            page.last = r.data.optBoolean("is_last", true);
            JSONArray list = r.data.optJSONArray("list");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) {
                    JSONObject item = list.optJSONObject(i);
                    if (item == null) continue;
                    Model.Notice n = parseReplyItem(item);
                    if (!n.id.isEmpty()) page.list.add(n);
                }
            }
        }
        return page;
    }

    private static Model.Notice parseReplyItem(JSONObject item) {
        JSONObject reply = item.optJSONObject("reply");
        if (reply == null) reply = item;
        Model.Notice n = new Model.Notice();
        n.raw = item;
        JSONObject user = item.optJSONObject("user");
        if (user == null) user = reply.optJSONObject("user");
        n.user = user == null ? "" : user.optString("nickname", "");
        n.uid = user == null ? "" : user.optString("uid", "");
        n.ip = user == null ? "" : user.optString("ip_region", "");
        n.avatar = user == null ? "" : avatar(user);
        n.contentHtml = reply.optString("content", "");
        n.content = htmlToText(n.contentHtml);
        if (n.content.isEmpty()) n.content = reply.optString("text", "");
        n.time = time(reply.optLong("created_at", 0));
        n.id = reply.optString("reply_id", "");
        n.floorId = reply.optInt("floor_id", 0);
        n.rUid = reply.optString("r_uid", "");
        n.parentId = reply.optString("f_reply_id", "");
        n.rootId = firstNonEmpty(reply.optString("root_reply_id", ""),
                reply.optString("root_id", ""), n.parentId, n.id);
        n.title = reply.optString("floor", "");
        JSONObject stat = item.optJSONObject("stat");
        n.subNum = stat == null ? 0 : stat.optInt("sub_num", 0);
        if (n.subNum <= 0) n.subNum = item.optInt("sub_reply_count", 0);
        n.likeNum = stat == null ? 0 : stat.optInt("like_num", 0);
        JSONObject self = item.optJSONObject("self_operation");
        if (self != null) {
            int attitude = self.optInt("reply_vote_attitude", self.optInt("attitude", 0));
            n.liked = attitude == 1;
        }
        JSONArray imgs = reply.optJSONArray("images");
        if (imgs != null) {
            for (int k = 0; k < imgs.length(); k++) {
                String u = httpUrl(imgs.optString(k, ""));
                if (!u.isEmpty() && !n.images.contains(u)) n.images.add(u);
            }
        }
        extractImages(n.contentHtml, n.images);
        parseStruct(reply.optString("struct_content", ""), n);
        JSONArray subs = item.optJSONArray("sub_replies");
        if (subs != null) {
            for (int k = 0; k < subs.length(); k++) {
                JSONObject sub = subs.optJSONObject(k);
                if (sub == null) continue;
                Model.Notice sn = parseReplyItem(sub);
                if (!sn.id.isEmpty()) n.subReplies.add(sn);
            }
        }
        return n;
    }

    /** 解析 Quill/struct_content：补正文、图片和自定义表情，避免只显示空白。 */
    private static void parseStruct(String struct, Model.Notice n) {
        if (struct == null || struct.trim().isEmpty()) return;
        try {
            JSONArray arr = new JSONArray(struct);
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject op = arr.optJSONObject(i);
                if (op == null) continue;
                Object insert = op.opt("insert");
                if (insert instanceof String) {
                    text.append((String) insert);
                } else if (insert instanceof JSONObject) {
                    JSONObject obj = (JSONObject) insert;
                    String image = obj.optString("image", "");
                    if (!image.isEmpty() && !n.images.contains(image)) n.images.add(httpUrl(image));
                    JSONObject emote = obj.optJSONObject("custom_emoticon");
                    if (emote == null) emote = obj.optJSONObject("emoticon");
                    if (emote != null) {
                        String u = emote.optString("url", "");
                        if (!u.isEmpty() && !n.emoteUrls.contains(u)) n.emoteUrls.add(httpUrl(u));
                    }
                }
            }
            if (n.content.isEmpty() && text.length() > 0) n.content = text.toString().trim();
        } catch (Exception ignored) {
        }
    }

    private static String httpUrl(String u) {
        return u.startsWith("//") ? "https:" + u : u;
    }

    // ---------------- 用户 ----------------


    // ---------------- 发现 / 搜索 / 话题 / 合集 ----------------

    /** 首页推荐话题。 */
    public static List<Model.Topic> recommendedTopics(int gid) throws IOException, ApiException {
        Map<String, String> q = new HashMap<>();
        q.put("gids", String.valueOf(gid));
        Http.Resp r = Http.parse(Http.get(Http.bbsStatic(), "/apihub/wapi/webHome", q).toString());
        check(r);
        List<Model.Topic> out = new ArrayList<>();
        JSONObject rt = r.data == null ? null : r.data.optJSONObject("recommended_topics");
        JSONArray arr = rt == null ? null : rt.optJSONArray("list");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                Model.Topic t = parseTopic(arr.optJSONObject(i));
                if (!t.id.isEmpty()) out.add(t);
            }
        }
        return out;
    }

    /** 游戏中心列表：无需登录也能拿到 14 款游戏的图标、安装包和预约状态。 */
    public static List<Model.Game> games() throws IOException, ApiException {
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/reception/api/gameCenter", null).toString());
        check(r);
        List<Model.Game> out = new ArrayList<>();
        JSONArray arr = r.data == null ? null : r.data.optJSONArray("list");
        if (arr == null) return out;
        for (int i = 0; i < arr.length(); i++) {
            JSONObject it = arr.optJSONObject(i);
            if (it == null) continue;
            JSONObject c = it.optJSONObject("config");
            if (c == null) continue;
            JSONObject u = it.optJSONObject("user_status");
            Model.Game g = new Model.Game();
            g.configId = c.optLong("id", 0);
            g.gameId = c.optInt("game_id", 0);
            g.name = c.optString("name", "");
            g.desc = c.optString("description", "");
            g.icon = c.optString("icon", "");
            g.status = c.optString("status", "");
            g.canShare = c.optBoolean("can_share", true);
            if (u != null) {
                g.deviceSupport = u.optBoolean("is_device_support", true);
                g.preRegisterStatus = u.optInt("pre_register_status", 0);
                g.reserved = u.optBoolean("is_order", false) || g.preRegisterStatus == 1;
            }
            JSONObject pkg = c.optJSONObject("pkg");
            if (pkg != null) {
                g.pkgName = pkg.optString("pkg_name", "");
                g.pkgUrl = pkg.optString("android_url", "");
                g.pkgFile = firstNonEmpty(pkg.optString("new_filename", ""),
                        pkg.optString("filename", ""), g.name + ".apk");
                try { g.pkgSize = Long.parseLong(pkg.optString("pkg_length", "0")); } catch (Exception ignored) {}
            }
            g.shareUrl = gameShareUrl(g);
            if (g.configId > 0 && !g.name.isEmpty()) out.add(g);
        }
        return out;
    }

    /** 一键预约：先做资格检查，再提交；失败时把服务端原文抛给页面。 */
    public static void reserveGame(Model.Game g, String phone) throws IOException, ApiException {
        // 预约接口只认 stoken 形态的登录态；普通社区 Cookie（ltoken/cookie_token）会返回“用户未登录”。
        String cookie = Http.stokenCookie();
        if (!cookie.startsWith("stoken=")) {
            throw new ApiException(-100, "当前登录缺少预约凭据，请重新登录米游社账号");
        }
        String p = phone == null ? "" : phone.trim();
        JSONObject body = new JSONObject();
        try {
            body.put("config_id", g.configId);
            body.put("game_uid", "");
            body.put("phone_num", p);
            // Bind=2：使用账号已绑定手机；Self=3：使用用户刚输入的手机号。
            body.put("phone_type", p.isEmpty() ? 2 : 3);
            body.put("reception_src", 0);
            body.put("source_url", "");
        } catch (Exception e) {
            throw new ApiException(-1, e.getMessage());
        }
        java.util.Map<String, String> extra = new java.util.HashMap<>();
        extra.put("Cookie", cookie);
        check(Http.parse(Http.postBbs("/reception/api/preRegisterCheck", body.toString(), extra).toString()));
        check(Http.parse(Http.postBbs("/reception/api/preRegister", body.toString(), extra).toString()));
        g.reserved = true;
        g.preRegisterStatus = 1;
    }

    private static String gameShareUrl(Model.Game g) {
        String n = g.name == null ? "" : g.name;
        String route = "";
        if (n.contains("星布谷地")) route = "planet";
        else if (n.contains("因缘精灵")) route = "hna";
        else if (n.contains("绝区零")) route = "zzz";
        else if (n.contains("星穹铁道")) route = "sr";
        else if (n.contains("原神")) route = "ys";
        else if (n.contains("未定")) route = "wd";
        else if (n.contains("崩坏3")) route = "bh3";
        else if (n.contains("崩坏学园2")) route = "bh2";
        else if (n.contains("人工桌面")) route = "dby";
        if (route.isEmpty()) {
            switch (g.gameId) {
                case 10: route = "planet"; break;
                case 9: route = "hna"; break;
                case 8: route = "zzz"; break;
                case 6: route = "sr"; break;
                case 4: route = "wd"; break;
                case 3: route = "bh2"; break;
                case 2: route = "ys"; break;
                case 1: route = "bh3"; break;
                default: route = ""; break;
            }
        }
        return route.isEmpty() ? Http.web() + "/" : Http.web() + "/" + route + "/";
    }

    public static Model.Page<Model.Post> searchPosts(String keyword, String lastId)
            throws IOException, ApiException {
        return searchPosts(keyword, lastId, 0, 0);
    }

    /**
     * 帖子搜索：scope 对应 /painter/wapi/searchPosts 的 gids（游戏）与 forum_id（具体版块）。
     * 两者都为 0 时即全站搜索。
     */
    public static Model.Page<Model.Post> searchPosts(String keyword, String lastId, int gid, int forumId)
            throws IOException, ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("keyword", keyword);
        q.put("page_size", "20");
        if (gid > 0) q.put("gids", String.valueOf(gid));
        if (forumId > 0) q.put("forum_id", String.valueOf(forumId));
        if (lastId != null && !lastId.isEmpty()) q.put("last_id", lastId);
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/painter/wapi/searchPosts", q).toString());
        check(r);
        Model.Page<Model.Post> page = new Model.Page<>();
        if (r.data != null) {
            page.lastId = r.data.optString("last_id", "");
            page.last = r.data.optBoolean("is_last", true);
            JSONArray list = r.data.optJSONArray("list");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) {
                    JSONObject item = list.optJSONObject(i);
                    if (item == null) continue;
                    Model.Post p = parsePost(item.optJSONObject("post"), item.optJSONObject("user"),
                            item.optJSONObject("forum"), item.optJSONObject("stat"));
                    if (!p.id.isEmpty()) page.list.add(p);
                }
            }
        }
        return page;
    }

    public static Model.Page<Model.Topic> searchTopics(String keyword, String lastId)
            throws IOException, ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("keyword", keyword);
        q.put("page_size", "20");
        if (lastId != null && !lastId.isEmpty()) q.put("last_id", lastId);
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/topic/wapi/searchTopic", q).toString());
        check(r);
        Model.Page<Model.Topic> page = new Model.Page<>();
        if (r.data != null) {
            page.lastId = r.data.optString("last_id", "");
            page.last = r.data.optBoolean("is_last", true);
            JSONArray list = r.data.optJSONArray("topics");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) {
                    Model.Topic t = parseTopic(list.optJSONObject(i));
                    if (!t.id.isEmpty()) page.list.add(t);
                }
            }
        }
        return page;
    }

    public static Model.Page<Model.User> searchUsers(String keyword, String lastId)
            throws IOException, ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("keyword", keyword);
        q.put("page_size", "20");
        if (lastId != null && !lastId.isEmpty()) q.put("last_id", lastId);
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/user/wapi/searchUser", q).toString());
        check(r);
        Model.Page<Model.User> page = new Model.Page<>();
        if (r.data != null) {
            page.lastId = "";
            page.last = true;
            JSONArray list = r.data.optJSONArray("users");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) {
                    Model.User u = parseUser(list.optJSONObject(i));
                    if (!u.uid.isEmpty()) page.list.add(u);
                }
            }
        }
        return page;
    }

    public static Model.Topic topicInfo(String id) throws IOException, ApiException {
        Map<String, String> q = new HashMap<>();
        q.put("id", id);
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/topic/wapi/getTopicFullInfo", q).toString());
        check(r);
        JSONObject t = r.data == null ? null : r.data.optJSONObject("topic");
        if (t == null) throw new ApiException(-1, "话题不存在");
        return parseTopic(t);
    }

    public static Model.Page<Model.Post> topicPosts(String topicId, String lastId)
            throws IOException, ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("topic_id", topicId);
        q.put("page_size", "20");
        if (lastId != null && !lastId.isEmpty()) q.put("last_id", lastId);
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/post/wapi/getTopicPostList", q).toString());
        check(r);
        Model.Page<Model.Post> page = new Model.Page<>();
        if (r.data != null) {
            page.lastId = r.data.optString("last_id", "");
            page.last = r.data.optBoolean("is_last", true);
            JSONArray list = r.data.optJSONArray("posts");
            if (list == null) list = r.data.optJSONArray("list");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) outPost(list.optJSONObject(i), page.list);
            }
        }
        return page;
    }

    public static Model.Collection collectionInfo(String id) throws IOException, ApiException {
        Map<String, String> q = new HashMap<>();
        q.put("id", id);
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/collection/wapi/collection/detail", q).toString());
        check(r);
        JSONObject c = r.data == null ? null : r.data.optJSONObject("collection_info");
        if (c == null && r.data != null) c = r.data.optJSONObject("collection");
        if (c == null) throw new ApiException(-1, "合集不存在或无权限");
        return parseCollection(c);
    }

    public static Model.Page<Model.Post> collectionPosts(String id, String lastId)
            throws IOException, ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("collection_id", id);
        q.put("page_size", "20");
        if (lastId != null && !lastId.isEmpty()) q.put("last_id", lastId);
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/post/wapi/getPostFullInCollection", q).toString());
        check(r);
        Model.Page<Model.Post> page = new Model.Page<>();
        if (r.data != null) {
            page.lastId = r.data.optString("last_id", "");
            page.last = r.data.optBoolean("is_last", true);
            JSONArray list = r.data.optJSONArray("posts");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) outPost(list.optJSONObject(i), page.list);
            }
        }
        return page;
    }

    public static Model.Page<Model.Reply> userReplies(String uid, String lastId)
            throws IOException, ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("uid", uid);
        q.put("size", "20");
        q.put("page_size", "20");
        if (lastId != null && !lastId.isEmpty()) {
            q.put("last_id", lastId);
            q.put("offset", lastId);
        }
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/instant_reply/api/comment/userReply", q).toString());
        check(r);
        Model.Page<Model.Reply> page = new Model.Page<>();
        if (r.data != null) {
            page.lastId = r.data.optString("next_offset", r.data.optString("last_id", ""));
            page.last = r.data.optBoolean("is_last", true);
            JSONArray list = r.data.optJSONArray("list");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) {
                    JSONObject item = list.optJSONObject(i);
                    if (item == null) continue;
                    JSONObject post = item.optJSONObject("post");
                    JSONObject reply = item.optJSONObject("reply");
                    if (post != null) {
                        if (post.optJSONObject("reply") != null) reply = post.optJSONObject("reply");
                        else if (reply == null) reply = post;
                    }
                    if (reply == null) reply = item;
                    Model.Reply rr = new Model.Reply();
                    rr.raw = item;
                    rr.id = firstNonEmpty(reply.optString("reply_id", ""), reply.optString("comment_id", ""));
                    rr.postId = firstNonEmpty(reply.optString("post_id", ""),
                            post == null ? "" : post.optString("post_id", ""),
                            reply.optJSONObject("post") == null ? "" : reply.optJSONObject("post").optString("post_id", ""));
                    rr.contentHtml = firstNonEmpty(reply.optString("content", ""), reply.optString("content_html", ""));
                    rr.content = htmlToText(rr.contentHtml);
                    rr.rootId = firstNonEmpty(reply.optString("root_reply_id", ""),
                            reply.optString("root_id", ""), rr.id);
                    rr.time = time(reply.optLong("created_at", 0));
                    JSONObject u = reply.optJSONObject("user");
                    if (u == null) u = item.optJSONObject("user");
                    if (u == null && reply.optJSONObject("post") != null) u = reply.optJSONObject("post").optJSONObject("user");
                    if (u != null) {
                        rr.user = u.optString("nickname", "");
                        rr.uid = u.optString("uid", "");
                        rr.ip = u.optString("ip_region", "");
                        rr.avatar = avatar(u);
                    }
                    extractImages(rr.contentHtml, rr.images);
                    if (!rr.postId.isEmpty()) page.list.add(rr);
                }
            }
        }
        return page;
    }

    /** 当前登录账号的合集列表（官方接口仅对本人开放）。 */
    public static Model.Page<Model.Collection> myCollections(String lastId)
            throws IOException, ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("uid", Prefs.get("uid", ""));
        q.put("offset", lastId == null ? "0" : lastId);
        q.put("size", "20");
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/collection/api/collection/userList", q).toString());
        check(r);
        Model.Page<Model.Collection> page = new Model.Page<>();
        if (r.data != null) {
            page.lastId = r.data.optString("next_offset", r.data.optString("last_id", ""));
            page.last = r.data.optBoolean("is_last", true);
            JSONArray list = r.data.optJSONArray("list");
            if (list == null) list = r.data.optJSONArray("collection_list");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) {
                    JSONObject item = list.optJSONObject(i);
                    if (item == null) continue;
                    JSONObject cj = item.optJSONObject("collection");
                    Model.Collection c = parseCollection(cj == null ? item : cj);
                    if (!c.id.isEmpty()) page.list.add(c);
                }
            }
        }
        return page;
    }

    public static Model.Page<Model.Collection> userCollections(String uid, String lastId)
            throws IOException, ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("uid", uid);
        q.put("offset", lastId == null ? "0" : lastId);
        q.put("size", "20");
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/collection/api/collection/userList", q).toString());
        check(r);
        Model.Page<Model.Collection> page = new Model.Page<>();
        if (r.data != null) {
            page.lastId = r.data.optString("next_offset", r.data.optString("last_id", ""));
            page.last = r.data.optBoolean("is_last", true);
            JSONArray list = r.data.optJSONArray("list");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) {
                    JSONObject item = list.optJSONObject(i);
                    if (item == null) continue;
                    Model.Collection c = parseCollection(item.optJSONObject("collection") == null ? item : item.optJSONObject("collection"));
                    if (!c.id.isEmpty()) page.list.add(c);
                }
            }
        }
        return page;
    }

    public static Model.Page<Model.Post> userFavourites(String uid, String lastId)
            throws IOException, ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("uid", uid);
        q.put("size", "20");
        q.put("page_size", "20");
        if (lastId != null && !lastId.isEmpty()) q.put("last_id", lastId);
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/painter/api/userFavouritePostList", q).toString());
        check(r);
        Model.Page<Model.Post> page = new Model.Page<>();
        if (r.data != null) {
            page.lastId = r.data.optString("next_offset", r.data.optString("last_id", ""));
            page.last = r.data.optBoolean("is_last", true);
            JSONArray list = r.data.optJSONArray("list");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) outPost(list.optJSONObject(i), page.list);
            }
        }
        return page;
    }

    public static Model.Page<Model.User> followers(String uid, String lastId)
            throws IOException, ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("uid", uid);
        q.put("page_size", "20");
        if (lastId != null && !lastId.isEmpty()) q.put("last_id", lastId);
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/user/wapi/followers", q).toString());
        check(r);
        Model.Page<Model.User> page = new Model.Page<>();
        if (r.data != null) {
            page.lastId = r.data.optString("last_id", "");
            page.last = r.data.optBoolean("is_last", true);
            JSONArray list = r.data.optJSONArray("result");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) {
                    JSONObject item = list.optJSONObject(i);
                    if (item == null) continue;
                    Model.User u = parseUser(item.optJSONObject("user"));
                    if (u.uid.isEmpty()) continue;
                    u.isFollowing = item.optBoolean("is_following", u.isFollowing);
                    page.list.add(u);
                }
            }
        }
        return page;
    }

    public static Model.Page<Model.Notice> noticesPage(String category, boolean onlyFocus, String lastId)
            throws IOException, ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("category", category);
        q.put("page_size", "20");
        q.put("only_focus", String.valueOf(onlyFocus));
        if (lastId != null && !lastId.isEmpty()) q.put("last_id", lastId);
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/notification/api/getUserNotifications", q).toString());
        check(r);
        Model.Page<Model.Notice> page = new Model.Page<>();
        if (r.data != null) {
            page.lastId = r.data.optString("last_id", "");
            page.last = r.data.optBoolean("is_last", true);
            JSONArray list = r.data.optJSONArray("list");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) {
                    Model.Notice n = parseNotice(list.optJSONObject(i));
                    if (n != null) page.list.add(n);
                }
            }
        }
        return page;
    }

    public static Map<String, Integer> unreadCounts() throws IOException {
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/notification/api/getUserUnreadCount", null).toString());
        Map<String, Integer> out = new HashMap<>();
        if (r.data != null) {
            JSONObject src = r.data.optJSONObject("count");
            if (src == null) src = r.data;
            out.put("reply", intOf(src, "reply", "reply_focus"));
            out.put("active_mention", intOf(src, "mention", "active_mention", "active_mention_focus"));
            out.put("comment", intOf(src, "comment"));
        }
        // 「系统」这一栏不要用上面接口的 system 字段：它是老的聚合计数，只能由 wapi 清除接口归零，
        // 而 wapi 在 App 登录态下返回 -100，永远清不掉，会一直显示 99+。
        // 实时数据在 v2 通知首页的频道卡片里（系统通知、各游戏推送），这里求和。
        int system = -1;
        try {
            system = channelUnreadTotal();
        } catch (Exception ignored) {
        }
        if (system < 0) system = intOf(r.data == null ? new JSONObject() : (r.data.optJSONObject("count") == null
                ? r.data : r.data.optJSONObject("count")), "system");
        out.put("system", system);
        return out;
    }

    /** v2 通知首页：各频道（游戏推送、系统通知、福利资讯…）未读数之和。 */
    public static int channelUnreadTotal() throws IOException {
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/notification/api/v2/notificationHome", null).toString());
        if (r.data == null) return -1;
        JSONArray cards = r.data.optJSONArray("channel_cards");
        if (cards == null) return -1;
        int total = 0;
        for (int i = 0; i < cards.length(); i++) {
            JSONObject c = cards.optJSONObject(i);
            if (c != null) total += c.optInt("unread_count", 0);
        }
        return total;
    }

    /** 把所有频道推送标记为已读（v2 接口，App 登录态可用）。 */
    public static Http.Resp clearChannelUnreadAll() throws IOException {
        return Http.parse(Http.postBbs("/notification/api/v2/clearUserAllUnread", "{}", null).toString());
    }

    public static Http.Resp followUser(String uid, boolean follow) throws IOException {
        JSONObject body = new JSONObject();
        try {
            body.put("entity_id", uid);
        } catch (Exception ignored) {
        }
        String path = follow ? "/timeline/api/follow" : "/timeline/api/unfollow";
        Http.Resp r = Http.parse(Http.postBbs(path, body.toString(), null).toString());
        if (r.code == -10001 || r.code == -100 || r.code == 404) {
            String legacy = follow ? "/timeline/wapi/follow" : "/timeline/wapi/unfollow";
            r = Http.parse(Http.postBbs(legacy, body.toString(), null).toString());
        }
        return r;
    }

    /** 收藏 / 取消收藏帖子。 */
    public static Http.Resp collectPost(String postId, boolean cancel) throws IOException {
        JSONObject body = new JSONObject();
        try {
            body.put("post_id", postId);
            if (cancel) body.put("is_cancel", 1);
        } catch (Exception ignored) {
        }
        Http.Resp r = Http.parse(Http.postBbs("/post/api/collectPost", body.toString(), null).toString());
        if (r.code == -10001 || r.code == -100 || r.code == 404) {
            r = Http.parse(Http.postBbs("/post/wapi/collectPost", body.toString(), null).toString());
        }
        return r;
    }

    /** 删除自己的帖子。 */
    public static Http.Resp deletePost(String postId) throws IOException {
        JSONObject body = new JSONObject();
        try { body.put("post_id", postId); } catch (Exception ignored) {}
        Http.Resp r = Http.parse(Http.postBbs("/post/wapi/deletePost", body.toString(), null).toString());
        if (r.code == -10001 || r.code == -100) {
            // wapi 在部分账号上鉴权失败，退回旧 App 接口。
            r = Http.parse(Http.postBbs("/post/api/deletePost", body.toString(), null).toString());
        }
        return r;
    }

    /** 删除自己的评论 / 回复。 */
    public static Http.Resp deleteReply(String postId, String replyId) throws IOException {
        JSONObject body = new JSONObject();
        try {
            body.put("post_id", postId);
            body.put("reply_id", replyId);
        } catch (Exception ignored) {}
        Http.Resp r = Http.parse(Http.postBbs("/post/api/deleteReply", body.toString(), null).toString());
        if (r.code == -10001 || r.code == -100 || r.code == 404) {
            r = Http.parse(Http.postBbs("/post/wapi/deleteReply", body.toString(), null).toString());
        }
        return r;
    }

    public static Map<String, Boolean> bbsSignStatus() throws IOException, ApiException {
        Map<String, Boolean> out = new HashMap<>();
        JSONObject data = bbsTasks();
        boolean completed = data.optInt("can_get_points", 1) == 0;
        JSONArray states = data.optJSONArray("states");
        if (states != null) {
            for (int i = 0; i < states.length(); i++) {
                JSONObject o = states.optJSONObject(i);
                if (o == null || o.optInt("mission_id", -1) != 58) continue;
                if (o.optBoolean("is_get_award", false) || o.optInt("is_get_award", 0) == 1) completed = true;
                break;
            }
        }
        if (completed) {
            for (int gid : new int[]{1, 2, 3, 4, 5, 6, 8, 9, 10}) out.put(String.valueOf(gid), true);
        }
        return out;
    }

    /** 云游戏钱包查询（GET 即签到）。 */
    public static class CloudResult {
        public int freeTime = -1;
        public int sendFreeTime;
        public String playCard = "";
        public int coin;
        public String coinName = "米游币";
        public JSONObject raw;
    }

    public static CloudResult cloudSign(String game, String token) throws IOException, ApiException {
        Http.Resp r = Http.parse(Http.cloudWallet(game, token).toString());
        if (r.code == -100) throw new ApiException(-100, "云游戏 Token 已失效，请重新获取");
        if (r.code == 429) throw new ApiException(429, "请求过于频繁，请稍后再试");
        check(r);
        CloudResult c = new CloudResult();
        c.raw = r.data;
        JSONObject ft = r.data == null ? null : r.data.optJSONObject("free_time");
        if (ft != null) {
            c.freeTime = ft.optInt("free_time", -1);
            c.sendFreeTime = ft.optInt("send_freetime", 0);
        }
        JSONObject pc = r.data == null ? null : r.data.optJSONObject("play_card");
        if (pc != null) c.playCard = pc.optString("short_msg", pc.optString("msg", ""));
        JSONObject coin = r.data == null ? null : r.data.optJSONObject("coin");
        if (coin != null) {
            c.coin = coin.optInt("coin_num", 0);
            c.coinName = coin.optString("coin_name", "zzz".equals(game) ? "菲林" : "米游币");
        }
        return c;
    }

    public static Model.User userInfo(String uid) throws IOException, ApiException {
        Map<String, String> q = new HashMap<>();
        if (uid != null && !uid.isEmpty()) q.put("uid", uid);
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/user/wapi/getUserFullInfo", q).toString());
        check(r);
        JSONObject info = r.data == null ? null : r.data.optJSONObject("user_info");
        if (info == null) throw new ApiException(-1, "无法获取账号信息");
        JSONObject rel = r.data.optJSONObject("follow_relation");
        if (rel != null) {
            try {
                info.put("follow_relation", rel);
            } catch (Exception ignored) {
            }
        }
        return parseUser(info);
    }

    public static Model.User parseUser(JSONObject info) {
        Model.User u = new Model.User();
        if (info == null) return u;
        u.raw = info;
        u.uid = info.optString("uid", "");
        u.nickname = info.optString("nickname", "");
        u.signature = info.optString("introduce", info.optString("signature", ""));
        u.avatar = avatar(info);
        JSONArray exps = info.optJSONArray("level_exps");
        if (exps != null) {
            for (int i = 0; i < exps.length(); i++) {
                JSONObject e = exps.optJSONObject(i);
                if (e == null) continue;
                int lv = e.optInt("level", 0);
                int gid = e.optInt("game_id", 0);
                u.level = Math.max(u.level, lv);
                if (gid > 0 && lv > 0) u.gameLevels.put(gid, lv);
            }
        }
        JSONObject cert = info.optJSONObject("certification");
        if (cert != null) u.certification = cert.optString("label", "");
        JSONObject achieve = info.optJSONObject("achieve");
        if (achieve == null) achieve = info.optJSONObject("stat");
        if (achieve != null) {
            u.follow = intOf(achieve, "follow_cnt", "follow", "following_num");
            u.fans = intOf(achieve, "followed_cnt", "fans", "follower_num");
            u.posts = intOf(achieve, "post_num", "post");
        }
        JSONObject rel = info.optJSONObject("follow_relation");
        if (rel != null) {
            u.isFollowing = rel.optBoolean("is_following", false);
            u.isFollowed = rel.optBoolean("is_followed", false);
        } else {
            u.isFollowing = info.optBoolean("is_following", false);
            u.isFollowed = info.optBoolean("is_followed", false);
        }
        return u;
    }

    /** 读取本账号资料：优先无 uid 的自有资料接口，失败时用 Cookie 里的账号 ID 兜底。 */
    public static Model.User selfInfo() throws IOException, ApiException {
        try {
            return userInfo("");
        } catch (ApiException e) {
            String raw = Auth.cookie();
            String aid = Http.firstNonEmpty(Http.getCookieValue(raw, "account_id"),
                    Http.getCookieValue(raw, "ltuid"), Http.getCookieValue(raw, "stuid"),
                    Http.getCookieValue(raw, "account_id_v2"), Http.getCookieValue(raw, "ltuid_v2"));
            if (!aid.isEmpty()) return userInfo(aid);
            throw e;
        }
    }

    public static Model.Page<Model.Post> userPosts(String uid, String lastId)
            throws IOException, ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("uid", uid);
        q.put("page_size", "20");
        if (lastId != null && !lastId.isEmpty()) q.put("last_id", lastId);
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/post/wapi/userPost", q).toString());
        check(r);
        Model.Page<Model.Post> page = new Model.Page<>();
        if (r.data != null) {
            page.lastId = r.data.optString("last_id", "");
            page.last = r.data.optBoolean("is_last", true);
            JSONArray list = r.data.optJSONArray("list");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) {
                    JSONObject item = list.optJSONObject(i);
                    if (item == null) continue;
                    Model.Post p = parsePost(item.optJSONObject("post"), item.optJSONObject("user"),
                            item.optJSONObject("forum"), item.optJSONObject("stat"));
                    if (!p.id.isEmpty()) page.list.add(p);
                }
            }
        }
        return page;
    }

    /**
     * 用户主页合并流：论坛帖子 + 动态（含“转发帖子”生成的引用动态）。
     * 官方个人页的“发布”使用的就是该接口；userPost 只返回论坛帖子，会漏掉转发。
     */
    public static Model.Page<Model.Feed> userFeed(String uid, String lastId)
            throws IOException, ApiException {
        try {
            return userFeedDirect(uid, lastId);
        } catch (Exception e) {
            // 老接口兜底：动态接口不可用时至少保留原有“我的帖子”能力。
            Model.Page<Model.Post> posts = userPosts(uid, lastId);
            Model.Page<Model.Feed> page = new Model.Page<>();
            page.lastId = posts.lastId;
            page.last = posts.last;
            for (Model.Post p : posts.list) {
                Model.Feed f = new Model.Feed();
                f.post = p;
                page.list.add(f);
            }
            return page;
        }
    }

    private static Model.Page<Model.Feed> userFeedDirect(String uid, String lastId)
            throws IOException, ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("uid", uid);
        q.put("offset", lastId == null || lastId.isEmpty() ? "0" : lastId);
        q.put("size", "20");
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/painter/api/user_instant/list", q).toString());
        check(r);
        Model.Page<Model.Feed> page = new Model.Page<>();
        if (r.data == null) return page;
        page.lastId = r.data.optString("next_offset", "");
        page.last = r.data.optBoolean("is_last", true);
        JSONArray list = r.data.optJSONArray("list");
        if (list != null) {
            for (int i = 0; i < list.length(); i++) {
                JSONObject item = list.optJSONObject(i);
                if (item == null) continue;
                Model.Feed f = parseFeedItem(item);
                if (f != null) page.list.add(f);
            }
        }
        return page;
    }

    private static Model.Feed parseFeedItem(JSONObject item) {
        JSONObject postBox = item.optJSONObject("post");
        if (postBox != null) {
            List<Model.Post> posts = new ArrayList<>();
            outPost(postBox, posts);
            if (!posts.isEmpty()) {
                Model.Feed f = new Model.Feed();
                f.post = posts.get(0);
                return f;
            }
        }
        JSONObject instantBox = item.optJSONObject("instant");
        if (instantBox == null) return null;
        JSONObject instant = instantBox.optJSONObject("instant");
        if (instant == null) instant = instantBox;
        Model.Instant in = new Model.Instant();
        in.raw = instant;
        in.id = instant.optString("id", "");
        in.uid = instant.optString("uid", "");
        in.content = firstNonEmpty(instant.optString("content", ""),
                instant.optString("summary", ""), deltaText(instant.optString("structured_content", "")));
        in.createdAt = instant.optLong("created_at", item.optLong("publish_at", 0));
        in.time = time(in.createdAt);
        in.forwardType = instant.optInt("forward_type", 0);
        in.referTypes = instant.optInt("refer_types", 0);
        JSONObject stat = instantBox.optJSONObject("stat");
        if (stat != null) {
            in.likeNum = stat.optInt("like_num", 0);
            in.replyNum = stat.optInt("reply_num", 0);
            in.viewNum = stat.optInt("view_num", 0);
        }
        JSONObject user = instantBox.optJSONObject("user");
        if (user == null) user = instant.optJSONObject("user");
        if (user != null) {
            in.author = user.optString("nickname", "");
            in.avatar = avatar(user);
        }
        JSONArray images = instantBox.optJSONArray("image_list");
        if (images != null) {
            for (int i = 0; i < images.length(); i++) {
                JSONObject img = images.optJSONObject(i);
                if (img == null) continue;
                String u = httpUrl(img.optString("url", ""));
                if (!u.isEmpty() && !in.images.contains(u)) in.images.add(u);
            }
        }
        JSONObject refer = instantBox.optJSONObject("refer_object");
        if (refer != null) {
            in.quoteTitle = refer.optString("title", "");
            in.quoteContent = firstNonEmpty(refer.optString("content", ""),
                    deltaText(refer.optString("structured_content", "")));
            in.quoteCover = coverUrl(refer);
            JSONObject ru = refer.optJSONObject("user");
            if (ru != null) {
                in.quoteAuthor = ru.optString("nickname", "");
                in.quoteUid = ru.optString("uid", "");
            }
            in.quotePostId = refer.optString("refer_id", "");
            if (in.quotePostId.isEmpty() && in.referTypes == 2) {
                in.quotePostId = instant.optString("refer_id", "");
            }
        } else if (in.referTypes == 2) {
            in.quotePostId = instant.optString("refer_id", "");
        }
        Model.Feed f = new Model.Feed();
        f.instant = in;
        return f;
    }

    private static String coverUrl(JSONObject o) {
        if (o == null) return "";
        JSONObject cover = o.optJSONObject("cover");
        if (cover != null) return httpUrl(cover.optString("url", ""));
        return httpUrl(o.optString("cover", ""));
    }

    /** 把 Quill 的 structured_content 提取成纯文本。 */
    private static String deltaText(String struct) {
        if (struct == null || struct.trim().isEmpty()) return "";
        try {
            JSONArray arr = new JSONArray(struct);
            StringBuilder text = new StringBuilder();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject op = arr.optJSONObject(i);
                if (op == null) continue;
                Object insert = op.opt("insert");
                if (insert instanceof String) text.append((String) insert);
                else if (insert instanceof JSONObject) {
                    String s = ((JSONObject) insert).optString("text", "");
                    if (!s.isEmpty()) text.append(s);
                }
            }
            return text.toString().trim();
        } catch (Exception e) {
            return "";
        }
    }

    public static List<Model.User> following(String uid, int pageSize) throws IOException, ApiException {
        Map<String, String> q = new HashMap<>();
        q.put("uid", uid);
        q.put("page_size", String.valueOf(pageSize));
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/user/wapi/following", q).toString());
        check(r);
        List<Model.User> out = new ArrayList<>();
        JSONArray arr = r.data == null ? null : r.data.optJSONArray("result");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject item = arr.optJSONObject(i);
                JSONObject user = item == null ? null : item.optJSONObject("user");
                if (user == null) continue;
                Model.User u = parseUser(user);
                u.isFollowing = item.optBoolean("is_following", u.isFollowing);
                out.add(u);
            }
        }
        return out;
    }

    public static Model.Page<Model.User> followingPage(String uid, String lastId)
            throws IOException, ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("uid", uid);
        q.put("page_size", "20");
        if (lastId != null && !lastId.isEmpty()) q.put("last_id", lastId);
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/user/wapi/following", q).toString());
        check(r);
        Model.Page<Model.User> page = new Model.Page<>();
        if (r.data != null) {
            page.lastId = r.data.optString("last_id", "");
            page.last = r.data.optBoolean("is_last", true);
            JSONArray list = r.data.optJSONArray("result");
            if (list != null) {
                for (int i = 0; i < list.length(); i++) {
                    JSONObject item = list.optJSONObject(i);
                    if (item == null) continue;
                    Model.User u = parseUser(item.optJSONObject("user"));
                    if (u.uid.isEmpty()) continue;
                    u.isFollowing = item.optBoolean("is_following", u.isFollowing);
                    page.list.add(u);
                }
            }
        }
        return page;
    }

    public static List<Model.Notice> notices(String category, boolean onlyFocus) throws IOException, ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("category", category);
        q.put("page_size", "20");
        q.put("only_focus", String.valueOf(onlyFocus));
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/notification/api/getUserNotifications", q).toString());
        check(r);
        List<Model.Notice> out = new ArrayList<>();
        JSONArray arr = r.data == null ? null : r.data.optJSONArray("list");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                Model.Notice n = parseNotice(arr.optJSONObject(i));
                if (n != null) out.add(n);
            }
        }
        return out;
    }

    /** "0" 也是无效帖子号，统一按空处理。 */
    private static String cleanId(String id) {
        return id == null || "0".equals(id.trim()) ? "" : id.trim();
    }

    /** 通知里的 post_id 常在 item / ext / post / reply / reply.post 多层嵌套，逐层兜底。 */
    private static String noticePostId(JSONObject item) {
        if (item == null) return "";
        String id = cleanId(firstNonEmpty(item.optString("post_id", ""), item.optString("postId", "")));
        if (!id.isEmpty()) return id;
        JSONObject ext = item.optJSONObject("ext");
        if (ext != null) {
            id = cleanId(firstNonEmpty(ext.optString("post_id", ""), ext.optString("instant_id", "")));
            if (!id.isEmpty()) return id;
        }
        id = cleanId(postIdFromPath(item.optString("app_path", "")));
        if (!id.isEmpty()) return id;
        JSONObject post = item.optJSONObject("post");
        if (post != null) {
            id = cleanId(firstNonEmpty(post.optString("post_id", ""), post.optString("postId", "")));
            if (!id.isEmpty()) return id;
            JSONObject rp = post.optJSONObject("reply");
            if (rp != null) {
                JSONObject inner = rp.optJSONObject("post");
                if (inner != null) {
                    id = cleanId(firstNonEmpty(inner.optString("post_id", ""), inner.optString("postId", "")));
                    if (!id.isEmpty()) return id;
                }
            }
        }
        JSONObject reply = item.optJSONObject("reply");
        if (reply != null) {
            id = cleanId(firstNonEmpty(reply.optString("post_id", ""), reply.optString("postId", "")));
            if (!id.isEmpty()) return id;
            JSONObject inner = reply.optJSONObject("post");
            if (inner != null) {
                id = cleanId(firstNonEmpty(inner.optString("post_id", ""), inner.optString("postId", "")));
                if (!id.isEmpty()) return id;
            }
        }
        return "";
    }

    private static String postIdFromPath(String path) {
        if (path == null || path.isEmpty()) return "";
        java.util.regex.Matcher m = java.util.regex.Pattern
                .compile("(?:article|post|instant)/([0-9]+)").matcher(path);
        return m.find() ? m.group(1) : "";
    }

    /** 通知条目：新版 /notification/api 把帖子、回复放在 ext 里，作者在 op_user 里。 */
    private static Model.Notice parseNotice(JSONObject item) {
        if (item == null) return null;
        Model.Notice n = new Model.Notice();
        n.raw = item;
        JSONObject user = item.optJSONObject("op_user");
        if (user == null) user = item.optJSONObject("user");
        JSONObject ext = item.optJSONObject("ext");
        n.user = user == null ? item.optString("title", "") : user.optString("nickname", "");
        n.uid = user == null ? "" : firstNonEmpty(user.optString("uid", ""), item.optString("op_uid", ""));
        n.ip = user == null ? "" : user.optString("ip_region", "");
        n.avatar = user == null ? "" : avatar(user);
        n.title = firstNonEmpty(item.optString("subject", ""), item.optString("title", ""));
        String body = firstNonEmpty(item.optString("content", ""), item.optString("detail", ""));
        if (body.isEmpty() && ext != null) body = ext.optString("reply_content", "");
        n.contentHtml = body;
        n.content = htmlToText(body);
        extractImages(body, n.images);
        n.time = time(item.optLong("created_at", item.optLong("time", 0)));
        n.postId = noticePostId(item);
        n.postTitle = firstNonEmpty(item.optString("subject", ""), ext == null ? "" : ext.optString("post_subject", ""));
        n.id = firstNonEmpty(ext == null ? "" : ext.optString("reply_id", ""),
                item.optString("id", item.optString("notification_id", item.optString("notice_id", ""))));
        n.unread = !item.optBoolean("is_read", !item.optBoolean("is_unread", false));
        return n;
    }

    // ---------------- 签到 ----------------

    /** 最新 Venus 的抽卡链接：用 stoken 取角色，再为原神/绝区零申请 authkey 拼 URL。 */
    public static List<Map<String, String>> gachaLinks(String gameName) throws IOException, ApiException {
        JSONObject root = Http.gameRolesByStoken();
        Http.Resp r = Http.parse(root.toString());
        check(r);
        JSONArray list = r.data == null ? null : r.data.optJSONArray("list");
        if (list == null) throw new ApiException(-1, "未获取到游戏角色");
        String biz = "原神".equals(gameName) ? "hk4e_cn"
                : ("绝区零".equals(gameName) ? "nap_cn" : "hkrpg_cn");
        List<Map<String, String>> out = new ArrayList<>();
        for (int i = 0; i < list.length(); i++) {
            JSONObject role = list.optJSONObject(i);
            if (role == null || !biz.equals(role.optString("game_biz", ""))) continue;
            String uid = role.optString("game_uid", "");
            String region = role.optString("region", "cn_gf01");
            if (uid.isEmpty()) continue;
            try {
                JSONObject body = new JSONObject();
                body.put("auth_appid", "webview_gacha");
                body.put("game_biz", biz);
                body.put("game_uid", Long.parseLong(uid));
                if ("原神".equals(gameName)) body.put("region", "cn_gf01");
                else if ("绝区零".equals(gameName)) body.put("region", "prod_gf_cn");
                else body.put("region", region);
                JSONObject resp = Http.genAuthKey(body);
                int code = resp.optInt("retcode", -1);
                if (code != 0) throw new ApiException(code, resp.optString("message", "申请 authkey 失败"));
                JSONObject data = resp.optJSONObject("data");
                String auth = data == null ? "" : data.optString("authkey", "");
                if (auth.isEmpty()) throw new ApiException(-1, "authkey 为空");
                auth = auth.replace("/", "%2F").replace("+", "%2B");
                String base;
                if ("原神".equals(gameName)) {
                    base = "https://public-operation-hk4e.mihoyo.com/gacha_info/api/getGachaLog?win_mode=fullscreen&authkey_ver=1&sign_type=2&auth_appid=webview_gacha&init_type=301&lang=zh-cn&region=cn_gf01&authkey=";
                } else if ("绝区零".equals(gameName)) {
                    base = "https://public-operation-nap.mihoyo.com/common/gacha_record/api/getGachaLog?authkey_ver=1&sign_type=2&auth_appid=webview_gacha&win_mode=fullscreen&init_log_gacha_type=2001&init_log_gacha_base_type=2&ui_layout=&button_mode=default&plat_type=3&authkey=";
                } else {
                    base = "https://public-operation-hkrpg.mihoyo.com/common/gacha_record/api/getGachaLog?authkey_ver=1&sign_type=2&auth_appid=webview_gacha&lang=zh-cn&authkey=";
                }
                String url = base + auth + "&game_biz=" + biz
                        + "&gacha_type=" + ("绝区零".equals(gameName) ? "2001" : "301")
                        + "&page=1&size=5&end_id=0";
                if ("绝区零".equals(gameName)) url += "&lang=zh-cn&region=prod_gf_cn&real_gacha_type=2";
                else if ("星穹铁道".equals(gameName)) url += "&region=" + region;
                Map<String, String> m = new HashMap<>();
                m.put("uid", uid);
                m.put("nickname", role.optString("nickname", ""));
                m.put("region", region);
                m.put("url", url);
                out.add(m);
            } catch (Exception ignored) {
            }
        }
        if (out.isEmpty()) throw new ApiException(-1, "没有可生成链接的角色");
        return out;
    }

    /** 今日社区任务状态，签到前先拉取（与官方 App 一致）。 */
    public static JSONObject bbsTasks() throws IOException, ApiException {
        return bbsTasks(null);
    }

    public static JSONObject bbsTasks(java.util.Map<String, String> geetest) throws IOException, ApiException {
        JSONObject root = Http.getBbs("/apihub/sapi/getUserMissionsState", geetest);
        Http.Resp r = Http.parse(root.toString());
        if (r.code == -100 && refreshCookieToken()) {
            root = Http.getBbs("/apihub/sapi/getUserMissionsState", geetest);
            r = Http.parse(root.toString());
        }
        check(r);
        return r.data == null ? new JSONObject() : r.data;
    }

    /** Cookie 是否含游戏签到所需的 cookie_token。 */
    public static boolean hasCookieToken() {
        String raw = Auth.cookie();
        return !Http.getCookieValue(raw, "cookie_token").isEmpty()
                || !Http.getCookieValue(raw, "cookie_token_v2").isEmpty();
    }

    /** 用 stoken + mid 走通行证 V2 换票，把新 cookie_token 合并回当前账号 Cookie。 */
    public static boolean refreshCookieToken() {
        String raw = Auth.cookie();
        String stoken = Http.firstNonEmpty(Http.getCookieValue(raw, "stoken"), Http.getCookieValue(raw, "stoken_v2"));
        String ltoken = Http.firstNonEmpty(Http.getCookieValue(raw, "ltoken"), Http.getCookieValue(raw, "ltoken_v2"));
        String mid = Http.getCookieValue(raw, "mid");
        String stuid = Http.firstNonEmpty(Http.getCookieValue(raw, "stuid"), Http.getCookieValue(raw, "ltuid"),
                Http.getCookieValue(raw, "account_id"), Http.getCookieValue(raw, "account_id_v2"));
        if (stoken.isEmpty() || mid.isEmpty() || stuid.isEmpty()) return false;
        try {
            // Venus 最新登录会同时换 LToken(2) 与 CookieToken(4)；扫码/密码登录后缺 ltoken 会导致后续接口失效。
            String ltokenNew = "";
            try {
                ltokenNew = Http.exchangeToken(stoken, mid, 2);
            } catch (Exception ignored) {
            }
            String cookieToken = "";
            try {
                cookieToken = Http.exchangeToken(stoken, mid, 4);
            } catch (Exception ignored) {
            }
            if (cookieToken.isEmpty() && ltokenNew.isEmpty()) return false;
            Map<String, String> map = Http.parseCookie(raw);
            if (!cookieToken.isEmpty()) {
                map.put("cookie_token", cookieToken);
                map.put("cookie_token_v2", cookieToken);
            }
            String finalLtoken = ltokenNew.isEmpty() ? ltoken : ltokenNew;
            if (!finalLtoken.isEmpty()) {
                map.put("ltoken", finalLtoken);
                map.put("ltoken_v2", finalLtoken);
            }
            map.put("ltuid", stuid);
            map.put("ltuid_v2", stuid);
            map.put("account_id", stuid);
            map.put("account_id_v2", stuid);
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, String> e : map.entrySet()) {
                if (sb.length() > 0) sb.append("; ");
                sb.append(e.getKey()).append('=').append(e.getValue());
            }
            Auth.updateCookie(sb.toString());
            return true;
        } catch (Exception ignored) {
            return false;
        }
    }

    /** 游戏签到前确保有 cookie_token；没有则自动换票一次。 */
    public static void ensureCookieToken() throws ApiException {
        if (hasCookieToken()) return;
        if (refreshCookieToken()) return;
        throw new ApiException(-100, "缺少 cookie_token 且自动换票失败，请重新登录");
    }

    public static Http.Resp bbsSign(int gameId) throws IOException {
        return bbsSign(gameId, null);
    }

    public static Http.Resp bbsSign(int gameId, java.util.Map<String, String> geetest) throws IOException {
        JSONObject body = new JSONObject();
        try {
            body.put("gids", gameId);
        } catch (Exception ignored) {
        }
        Http.Resp r = Http.parse(Http.postBbsSign("/apihub/app/api/signIn", body.toString(), geetest).toString());
        if (r.code == -100 && refreshCookieToken()) {
            r = Http.parse(Http.postBbsSign("/apihub/app/api/signIn", body.toString(), geetest).toString());
        }
        return r;
    }

    /** 极验 API1：取 gt / challenge，用于内置验证窗口。 */
    public static Http.Resp geetestChallenge() throws IOException {
        String q = "is_high=true";
        String t = String.valueOf(System.currentTimeMillis() / 1000);
        String r = Http.rand(6);
        String ds = t + "," + r + "," + Http.md5("salt=" + Http.salt6x()
                + "&t=" + t + "&r=" + r + "&b=&q=" + q);
        java.util.Map<String, String> h = Http.headers(ds);
        h.remove("X-Requested-With");
        h.put("Origin", Http.act());
        h.put("Referer", Http.act());
        h.put("x-rpc-verify_key", Http.appId());
        return Http.parse(Http.getWithHeaders(Http.bbs() + "/misc/api/createVerification?is_high=true", h).toString());
    }

    /** 极验 API2：用 WebView 得到的 validate 换取签到所需的 x-rpc-* 凭证。 */
    public static Http.Resp geetestVerify(String challenge, String validate) throws IOException {
        JSONObject body = new JSONObject();
        try {
            body.put("geetest_challenge", challenge);
            body.put("geetest_seccode", validate + "|jordan");
            body.put("geetest_validate", validate);
        } catch (Exception ignored) {
        }
        return Http.parse(Http.postBbsSign("/misc/api/verifyVerification", body.toString()).toString());
    }

    public static Http.Resp missions(int gameId) throws IOException {
        Map<String, String> q = new HashMap<>();
        q.put("gids", String.valueOf(gameId));
        return Http.parse(Http.get(Http.bbs(), "/apihub/wapi/getUserMissionsState", q).toString());
    }

    // ---------------- 通行证扫码登录 ----------------

    /** 创建扫码登录会话：返回 {url,ticket}。 */
    public static JSONObject qrCreate() throws IOException {
        return Http.postPassportQr("/account/ma-cn-passport/app/createQRLogin", "{}");
    }

    /** 查询扫码状态：Init / Created / Scanned / Confirmed；-106 表示二维码过期。 */
    public static JSONObject qrQuery(String ticket) throws IOException {
        String body = "{\"ticket\":" + JSONObject.quote(ticket) + "}";
        return Http.postPassportQr("/account/ma-cn-passport/app/queryQRLoginStatus", body);
    }

    /**
     * 扫描米游社网页登录码（PC 端登录页二维码）。
     * 网页二维码 URL 里的 token_types 需要按数组提交；先 scan 标记已扫描，再 confirm 允许登录。
     */
    public static Http.Resp webQrScan(String ticket, String tokenTypes) throws IOException, ApiException {
        return webQrCall("/account/ma-cn-passport/app/scanQRLogin", ticket, tokenTypes);
    }

    public static Http.Resp webQrConfirm(String ticket, String tokenTypes) throws IOException, ApiException {
        return webQrCall("/account/ma-cn-passport/app/confirmQRLogin", ticket, tokenTypes);
    }

    private static Http.Resp webQrCall(String path, String ticket, String tokenTypes)
            throws IOException, ApiException {
        JSONObject body = new JSONObject();
        try {
            body.put("ticket", ticket);
            JSONArray types = new JSONArray();
            String raw = tokenTypes == null ? "" : tokenTypes.trim();
            if (raw.isEmpty()) raw = "1";
            for (String part : raw.split(",")) {
                try {
                    types.put(Integer.parseInt(part.trim()));
                } catch (Exception ignored) {
                }
            }
            if (types.length() == 0) types.put(1);
            body.put("token_types", types);
        } catch (Exception ignored) {
        }
        Http.Resp r = Http.parse(Http.postPassportQrAuth(path, body.toString()).toString());
        check(r);
        return r;
    }

    /** 扫描游戏登录二维码：把其他设备上的原神/星铁/绝区零登录码标记为已扫描。 */
    public static JSONObject gameQrScan(String ticket, String appId, String bizKey) throws IOException, ApiException {
        JSONObject b = new JSONObject();
        try {
            b.put("app_id", appId == null || appId.isEmpty() ? "4" : appId);
            b.put("device", Http.deviceId());
            b.put("ticket", ticket);
            if (bizKey != null && !bizKey.isEmpty()) b.put("biz_key", bizKey);
        } catch (Exception ignored) {}
        Http.Resp r = Http.parse(Http.postGameQr("/hk4e_cn/combo/panda/qrcode/scan", b).toString());
        check(r);
        return r.data;
    }

    /** 确认其他设备的游戏登录：成功后那台设备以当前账号进入游戏。 */
    public static JSONObject gameQrConfirm(String ticket, String appId, String bizKey) throws IOException, ApiException {
        JSONObject b = new JSONObject();
        try {
            b.put("app_id", appId == null || appId.isEmpty() ? "4" : appId);
            b.put("device", Http.deviceId());
            b.put("ticket", ticket);
            if (bizKey != null && !bizKey.isEmpty()) b.put("biz_key", bizKey);
        } catch (Exception ignored) {}
        Http.Resp r = Http.parse(Http.postGameQr("/hk4e_cn/combo/panda/qrcode/confirm", b).toString());
        check(r);
        return r.data;
    }

    /** 账号绑定角色的记录卡片（含等级、服务器、公开状态、官方详情页 url）。 */
    public static JSONArray recordCards() throws IOException, ApiException {
        Map<String, String> q = new HashMap<>();
        q.put("uid", Prefs.get("uid", ""));
        JSONObject root = Http.cardRecordGet("/game_record/card/api/getGameRecordCard", q);
        Http.Resp r = Http.parse(root.toString());
        check(r);
        JSONArray list = r.data == null ? null : r.data.optJSONArray("list");
        return list == null ? new JSONArray() : list;
    }

    /** 原神/星铁/绝区零战绩总览。 */
    public static JSONObject recordIndex(String gameName, String server, String roleId) throws IOException, ApiException {
        String path = "原神".equals(gameName) ? "/game_record/app/genshin/api/index"
                : ("星穹铁道".equals(gameName) ? "/game_record/app/hkrpg/api/index"
                : ("绝区零".equals(gameName) ? "/event/game_record_zzz/api/zzz/index"
                : "/game_record/app/genshin/api/index"));
        Map<String, String> q = new HashMap<>();
        q.put("server", server);
        q.put("role_id", roleId);
        Http.Resp r = Http.parse(Http.recordGet(path, q).toString());
        check(r);
        return r.data == null ? new JSONObject() : r.data;
    }

    public static List<Map<String, String>> gameRoles(String gameBiz) throws IOException, ApiException {
        return gameRoles("", gameBiz);
    }

    public static List<Map<String, String>> gameRoles(String gameName, String gameBiz)
            throws IOException, ApiException {
        ensureCookieToken();
        Map<String, String> q = new HashMap<>();
        q.put("game_biz", gameBiz);
        String signGame = "原神".equals(gameName) ? "hk4e"
                : ("绝区零".equals(gameName) ? "zzz" : ("星布谷地".equals(gameName) ? "hyg" : null));
        Http.Resp r = Http.parse(Http.getWithGameHeaders(Http.binding(),
                "/binding/api/getUserGameRolesByCookie", q, signGame).toString());
        if (r.code == -100 && refreshCookieToken()) {
            r = Http.parse(Http.getWithGameHeaders(Http.binding(),
                    "/binding/api/getUserGameRolesByCookie", q, signGame).toString());
        }
        check(r);
        List<Map<String, String>> out = new ArrayList<>();
        JSONArray arr = r.data == null ? null : r.data.optJSONArray("list");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                Map<String, String> m = new HashMap<>();
                m.put("nickname", o.optString("nickname", ""));
                m.put("game_uid", o.optString("game_uid", ""));
                m.put("region", o.optString("region", ""));
                m.put("region_name", o.optString("region_name", ""));
                m.put("level", o.optString("level", ""));
                m.put("game_biz", o.optString("game_biz", gameBiz));
                out.add(m);
            }
        }
        return out;
    }

    /** 游戏签到通用：国服 luna 接口；ZZZ 走 act-nap-api。返回原始 Resp。 */
    public static Http.Resp gameSignInfo(String gameName, String actId, String region, String uid) throws IOException, ApiException {
        return gameSignInfo(gameName, actId, region, uid, null);
    }

    public static Http.Resp gameSignInfo(String gameName, String actId, String region, String uid,
                                         java.util.Map<String, String> geetest) throws IOException, ApiException {
        ensureCookieToken();
        String base = Http.game();
        String path = "/event/luna/info";
        if ("绝区零".equals(gameName)) {
            base = "https://act-nap-api.mihoyo.com";
            path = "/event/luna/zzz/info";
        } else if ("星布谷地".equals(gameName)) {
            path = "/event/luna/hyg/info";
        }
        Map<String, String> q = new LinkedHashMap<>();
        q.put("lang", "zh-cn");
        q.put("act_id", actId);
        if (region != null && !region.isEmpty()) q.put("region", region);
        if (uid != null && !uid.isEmpty()) q.put("uid", uid);
        String sg = "绝区零".equals(gameName) ? "zzz"
                : ("原神".equals(gameName) ? "hk4e" : ("星布谷地".equals(gameName) ? "hyg" : null));
        Http.Resp r = Http.parse(Http.getWithGameHeaders(base, path, q, sg, geetest).toString());
        if (r.code == -100 && refreshCookieToken()) {
            r = Http.parse(Http.getWithGameHeaders(base, path, q, sg, geetest).toString());
        }
        return r;
    }

    public static Http.Resp gameSign(String gameName, String actId, String region, String uid) throws IOException, ApiException {
        return gameSign(gameName, actId, region, uid, null);
    }

    public static Http.Resp gameSign(String gameName, String actId, String region, String uid,
                                     java.util.Map<String, String> geetest) throws IOException, ApiException {
        ensureCookieToken();
        String base = Http.game();
        String path = "/event/luna/sign";
        if ("绝区零".equals(gameName)) {
            base = "https://act-nap-api.mihoyo.com";
            path = "/event/luna/zzz/sign";
        } else if ("星布谷地".equals(gameName)) {
            path = "/event/luna/hyg/sign";
        }
        JSONObject body = new JSONObject();
        try {
            body.put("act_id", actId);
            if (region != null && !region.isEmpty()) body.put("region", region);
            if (uid != null && !uid.isEmpty()) body.put("uid", uid);
        } catch (Exception ignored) {
        }
        String sg = "绝区零".equals(gameName) ? "zzz"
                : ("原神".equals(gameName) ? "hk4e" : ("星布谷地".equals(gameName) ? "hyg" : null));
        Http.Resp r = Http.parse(Http.postWithGameHeaders(base, path, body, sg, geetest).toString());
        if (r.code == -100 && refreshCookieToken()) {
            r = Http.parse(Http.postWithGameHeaders(base, path, body, sg, geetest).toString());
        }
        return r;
    }

    // ---------------- 发帖 ----------------

    /**
     * 发主帖。优先使用官方网页端当前在用的 wapi 协议（snake_case + f_forum_id），
     * 旧 apk 的 /post/api 接口在部分账号上会直接返回 -10001；仅在该错误时回退一次。
     */
    public static Http.Resp publish(JSONObject in) throws IOException {
        return publish(in, null);
    }

    public static Http.Resp publish(JSONObject in, Map<String, String> geetest) throws IOException {
        JSONObject body = new JSONObject();
        try {
            int forum = optInt(first(in, "forumId", "forum_id", "f_forum_id"));
            int game = optInt(first(in, "gameId", "game_id", "gids"));
            // 新版 wapi 发帖必须带 gids（社区 ID），且普通帖 content 必须是 HTML，
            // 不能传纯文本；缺 gids 会 -1 param err，纯文本会 -1 但不带原因。
            body.put("gids", String.valueOf(game));
            body.put("forum_id", forum);
            body.put("f_forum_id", forum);
            String postId = optStr(in, "", "postId", "post_id");
            if (!postId.isEmpty()) body.put("post_id", postId);
            body.put("subject", optStr(in, "", "subject"));
            int viewType = optInt(first(in, "viewType", "view_type"), 1);
            body.put("content", optStr(in, "", "content"));
            body.put("structured_content", normalizeDelta(optStr(in, "", "structuredContent", "structured_content")));
            body.put("cover", optStr(in, "", "cover"));
            JSONArray topicIds = optArray(in, "topicIds", "topic_ids");
            body.put("topic_ids", topicIds == null ? new JSONArray() : topicIds);
            int original = optInt(first(in, "isOriginal", "is_original"), 0);
            body.put("is_original", original);
            body.put("republish_authorization",
                    optInt(first(in, "republishAuthorization", "republish_authorization"), original == 1 ? 1 : 0));
            body.put("user_ai_content_choice",
                    optStr(in, "USER_AI_CONTENT_CHOICE_NOT_AI", "userAIContentChoice", "user_ai_content_choice"));
            body.put("view_type", viewType);
            body.put("forum_cate_id", optInt(first(in, "forumCateId", "forum_cate_id"), 0));
            body.put("block_reply_img", optInt(first(in, "blockReplyImg", "block_reply_img"), 1));
        } catch (Exception ignored) {
        }
        Http.Resp r = Http.parse(Http.postBbs("/post/wapi/releasePost/v2", body.toString(), geetest).toString());
        // -10001：新版 wapi 参数被拒；-100：web 通道鉴权失败（部分账号的 cookie 只对 App 通道有效）。
        // 两者都回退到旧 App 接口，否则发帖会直接失败。
        if (r.code == -10001 || r.code == -100) {
            JSONObject legacy = new JSONObject();
            try {
                legacy.put("postId", optStr(in, "", "postId", "post_id"));
                legacy.put("forumId", String.valueOf(optInt(first(in, "forumId", "forum_id", "f_forum_id"))));
                legacy.put("gameId", String.valueOf(optInt(first(in, "gameId", "game_id", "gids"))));
                // 旧接口缺 gids 会返回“请选择游戏”。
                legacy.put("gids", String.valueOf(optInt(first(in, "gameId", "game_id", "gids"))));
                legacy.put("subject", optStr(in, "", "subject"));
                legacy.put("structuredContent", normalizeDelta(optStr(in, "", "structuredContent", "structured_content")));
                legacy.put("cover", optStr(in, "", "cover"));
                legacy.put("topicIdList", new JSONArray());
                legacy.put("isOriginal", optInt(first(in, "isOriginal", "is_original"), 0));
                legacy.put("isProfit", false);
                int lv = optInt(first(in, "viewType", "view_type"), 1);
                legacy.put("content", optStr(in, "", "content"));
                legacy.put("viewType", lv);
            } catch (Exception ignored) {
            }
            r = Http.parse(Http.postBbs("/post/api/releasePost/v2", legacy.toString(), geetest).toString());
        }
        return r;
    }

    /**
     * 转发帖子（官方“转发帖子/动态转发”）。
     *
     * 不是发新主帖，也不是外部文本分享：调用动态发布接口创建一条 forward_type=1 的
     * 引用动态，服务端会把原帖作者、版块、标题、正文和图片嵌成灰色引用卡片。
     * content 传空串即官方截图里那种“只转发、不加字”的效果。
     */
    public static Http.Resp forwardPost(String postId) throws IOException {
        JSONObject body = new JSONObject();
        try {
            body.put("structured_content", "");
            body.put("image_list", new JSONArray());
            body.put("link_card_ids", new JSONArray());
            body.put("topic_id_list", new JSONArray());
            body.put("forward_id", postId);
            body.put("forward_show_instant_id_list", new JSONArray());
            body.put("forward_type", 1); // 1=转发帖子，2=转发动态
            body.put("csm_source", "");
        } catch (Exception ignored) {
        }
        Map<String, String> extra = new LinkedHashMap<>();
        extra.put("x-rpc-connector_app_id", "");
        return Http.parse(Http.postBbs("/instant/api/instant", body.toString(), extra).toString());
    }

    /** 兼容同一字段的 camelCase / snake_case 两种调用方写法。 */
    private static Object first(JSONObject in, String... keys) {
        for (String key : keys) {
            if (in.has(key) && !in.isNull(key)) return in.opt(key);
        }
        return null;
    }

    private static String optStr(JSONObject in, String def, String... keys) {
        Object v = first(in, keys);
        return v == null ? def : String.valueOf(v);
    }

    private static JSONArray optArray(JSONObject in, String... keys) {
        Object v = first(in, keys);
        return v instanceof JSONArray ? (JSONArray) v : null;
    }

    private static int optInt(Object o, int def) {
        if (o == null) return def;
        if (o instanceof Number) return ((Number) o).intValue();
        try {
            return Integer.parseInt(String.valueOf(o));
        } catch (Exception e) {
            return def;
        }
    }

    /** 把 App 内部生成的 HTML 还原成纯文本；官方 releasePost/releaseReply 的 content 不接受 HTML。 */
    private static String plainFromHtml(String raw) {
        if (raw == null) return "";
        String s = raw;
        if (!s.contains("<") && !s.contains("&")) return s;
        s = s.replace("<br/>", "\n").replace("<br />", "\n").replace("<br>", "\n");
        s = s.replaceAll("<[^>]+>", "");
        s = s.replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&amp;", "&");
        return s;
    }

    /** 兼容旧调用方的 {"ops":[...]}，统一转成官方发帖要的 [{"insert":...}]。 */
    private static String normalizeDelta(String raw) {
        if (raw == null) return "";
        String s = raw.trim();
        if (s.isEmpty() || s.startsWith("[")) return s;
        if (s.startsWith("{")) {
            try {
                JSONArray ops = new JSONObject(s).optJSONArray("ops");
                if (ops != null) return ops.toString();
            } catch (Exception ignored) {
            }
        }
        return s;
    }

    private static int optInt(Object o) {
        if (o instanceof Number) return ((Number) o).intValue();
        try {
            return Integer.parseInt(String.valueOf(o));
        } catch (Exception e) {
            return 0;
        }
    }

    public static Http.Resp reply(String postId, String text, String structured) throws IOException {
        return reply(postId, text, structured, "", "", null);
    }

    /** 发评论 / 楼中楼；只提交官方网页端使用的四个字段，空 reply_id 直接省略。 */
    public static Http.Resp reply(String postId, String text, String structured,
                                  String replyId, String rootId, List<String> images) throws IOException {
        JSONObject body = new JSONObject();
        try {
            body.put("post_id", postId);
            body.put("content", plainFromHtml(text));
            body.put("structured_content", normalizeDelta(structured));
            if (replyId != null && !replyId.isEmpty()) body.put("reply_id", replyId);
            if (rootId != null && !rootId.isEmpty()) body.put("root_reply_id", rootId);
            if (images != null && !images.isEmpty()) {
                JSONArray arr = new JSONArray();
                for (String u : images) arr.put(u);
                body.put("images", arr);
            }
        } catch (Exception ignored) {
        }
        Http.Resp r = Http.parse(Http.post(Http.bbs(), "/post/wapi/releaseReply", body).toString());
        if (r.code == -10001) {
            JSONObject legacy = new JSONObject();
            try {
                legacy.put("post_id", postId);
                legacy.put("content", plainFromHtml(text));
                legacy.put("structured_content", structured);
                legacy.put("reply_id", replyId == null ? "" : replyId);
                legacy.put("game_uid", "");
                legacy.put("region", "");
                legacy.put("csm_source", "");
                if (rootId != null && !rootId.isEmpty()) legacy.put("root_reply_id", rootId);
                if (images != null && !images.isEmpty()) {
                    JSONArray arr = new JSONArray();
                    for (String u : images) arr.put(u);
                    legacy.put("images", arr);
                }
            } catch (Exception ignored) {
            }
            r = Http.parse(Http.post(Http.bbs(), "/post/api/releaseReply", legacy).toString());
        }
        return r;
    }

    /** 读取官方“社交主页设置”。GET /user/api/getUserCommunityInfo */
    public static JSONObject getPrivacy() throws IOException, ApiException {
        Http.Resp r = Http.parse(Http.get(Http.bbs(), "/user/api/getUserCommunityInfo", null).toString());
        check(r);
        return r.data == null ? new JSONObject() : r.data;
    }

    /** 保存官方“社交主页设置”。POST /user/api/userPrivacySetting */
    public static Http.Resp setPrivacy(JSONObject body) throws IOException {
        return Http.parse(Http.post(Http.bbs(), "/user/api/userPrivacySetting", body).toString());
    }

    public static Http.Resp clearUnread(String category) throws IOException {
        JSONObject body = new JSONObject();
        try {
            body.put("category", category);
            body.put("only_focus", false);
        } catch (Exception ignored) {
        }
        return Http.parse(Http.post(Http.bbs(), "/notification/wapi/clearUserGameUnread", body).toString());
    }

    public static Http.Resp upvote(String postId, boolean up) throws IOException {
        // 官方网页通道的 wapi 写接口对 App 登录态返回 -100；点赞走 sapi，取消只传 is_cancel。
        JSONObject body = new JSONObject();
        try {
            body.put("post_id", postId);
            if (up) body.put("is_upvote", true);
            else body.put("is_cancel", true);
        } catch (Exception ignored) {
        }
        Http.Resp r = Http.parse(Http.postBbs("/apihub/sapi/upvotePost", body.toString(), null).toString());
        if (r.code == -10001 || r.code == -100 || r.code == 404) {
            JSONObject legacy = new JSONObject();
            try {
                legacy.put("post_id", postId);
                legacy.put("is_upvote", up);
                legacy.put("is_cancel", !up);
            } catch (Exception ignored) {
            }
            r = Http.parse(Http.postBbs("/apihub/api/upvotePost", legacy.toString(), null).toString());
        }
        return r;
    }

    /** 评论点赞/取消：主楼与楼中楼共用，is_cancel=true 表示取消点赞。 */
    public static Http.Resp upvoteReply(String postId, String replyId, boolean cancel) throws IOException {
        JSONObject body = new JSONObject();
        try {
            body.put("post_id", postId);
            body.put("reply_id", replyId);
            body.put("is_cancel", cancel);
            body.put("csm_source", "");
            body.put("game_uid", "");
            body.put("region", "");
        } catch (Exception ignored) {
        }
        return Http.parse(Http.post(Http.bbs(), "/apihub/sapi/upvoteReply", body).toString());
    }

    // ---------------- 图片上传 ----------------

    /** 把 content:// 选择结果复制到缓存文件。 */
    public static java.io.File copyToCache(android.content.Context c, android.net.Uri uri) throws Exception {
        java.io.InputStream is = c.getContentResolver().openInputStream(uri);
        java.io.File f = new java.io.File(c.getCacheDir(), "upload_" + System.currentTimeMillis() + ".jpg");
        java.io.FileOutputStream fos = new java.io.FileOutputStream(f);
        byte[] buf = new byte[8192];
        int n;
        while ((n = is.read(buf)) > 0) fos.write(buf, 0, n);
        is.close();
        fos.close();
        return f;
    }

    /** 获取 OSS 上传参数（需登录）。返回参数集合，失败抛出。 */
    public static JSONObject uploadParams() throws IOException, ApiException {
        Http.Resp r = Http.parse(Http.post(Http.bbs(), "/apihub/wapi/getUploadParams", new JSONObject()).toString());
        check(r);
        if (r.data == null) throw new ApiException(-1, "未获取到上传参数");
        JSONObject p = r.data.optJSONObject("image_upload_params");
        return p != null ? p : r.data;
    }

    /** 上传本地图片，返回 CDN 地址；参数结构按常见字段容错解析。 */
    public static String uploadImage(java.io.File file) throws Exception {
        JSONObject p = uploadParams();
        String access = firstNonEmpty(p.optString("accessid", ""), p.optString("OSSAccessKeyId", ""),
                p.optString("access_id", ""));
        String policy = p.optString("policy", "");
        String signature = p.optString("signature", "");
        String host = firstNonEmpty(p.optString("host", ""), p.optString("endpoint", ""), Http.upload());
        if (!host.startsWith("http")) host = "https://" + host;
        String dir = p.optString("dir", "");
        String callback = p.optString("callback", "");
        String ext = "jpg";
        String name = file.getName();
        int dot = name.lastIndexOf('.');
        if (dot > 0) ext = name.substring(dot + 1);
        String key = dir + (dir.endsWith("/") || dir.isEmpty() ? "" : "/") + System.currentTimeMillis() + "_w." + ext;
        String upUrl = host.endsWith("/uploadImage") || host.endsWith("/upload/image") ? host : host + "/uploadImage";

        String boundary = "----MysWatch" + System.currentTimeMillis();
        java.net.HttpURLConnection conn = (java.net.HttpURLConnection) new java.net.URL(upUrl).openConnection();
        conn.setConnectTimeout(20000);
        conn.setReadTimeout(40000);
        conn.setRequestMethod("POST");
        conn.setDoOutput(true);
        conn.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
        conn.setRequestProperty("User-Agent", Http.ua());
        java.io.OutputStream os = conn.getOutputStream();
        java.io.ByteArrayOutputStream head = new java.io.ByteArrayOutputStream();
        writeField(head, boundary, "name", file.getName());
        writeField(head, boundary, "key", key);
        if (!policy.isEmpty()) writeField(head, boundary, "policy", policy);
        if (!signature.isEmpty()) writeField(head, boundary, "signature", signature);
        if (!access.isEmpty()) writeField(head, boundary, "OSSAccessKeyId", access);
        writeField(head, boundary, "success_action_status", "200");
        if (!callback.isEmpty()) writeField(head, boundary, "callback", callback);
        os.write(head.toByteArray());
        os.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"" + file.getName()
                + "\"\r\nContent-Type: image/*\r\n\r\n").getBytes("UTF-8"));
        java.io.FileInputStream fis = new java.io.FileInputStream(file);
        byte[] buf = new byte[8192];
        int n;
        while ((n = fis.read(buf)) > 0) os.write(buf, 0, n);
        fis.close();
        os.write(("\r\n--" + boundary + "--\r\n").getBytes("UTF-8"));
        os.flush();
        os.close();
        int code = conn.getResponseCode();
        java.io.InputStream is = code >= 400 ? conn.getErrorStream() : conn.getInputStream();
        String body = is == null ? "" : new java.util.Scanner(is, "UTF-8").useDelimiter("\\A").next();
        conn.disconnect();
        if (code < 200 || code >= 300) throw new Exception("上传失败 HTTP " + code + " " + trim(body));
        try {
            JSONObject json = new JSONObject(body);
            String url = firstNonEmpty(json.optString("url", ""), json.optString("preview_url", ""),
                    json.optJSONObject("data") == null ? "" : json.optJSONObject("data").optString("url", ""));
            if (!url.isEmpty()) return url;
        } catch (Exception ignored) {
        }
        return host + "/" + key;
    }

    /** 把外部图片直链转存到米游社图床（网页发帖使用的 upload/fetch 接口）。 */
    public static String fetchImageUrl(String url) throws Exception {
        JSONObject body = new JSONObject();
        body.put("biz", "community");
        body.put("url", url);
        Http.Resp r = Http.parse(Http.post(Http.takumi(), "/upload/fetch", body).toString());
        check(r);
        if (r.data == null) throw new ApiException(-1, "图床转存失败");
        String out = firstNonEmpty(r.data.optString("url", ""), r.data.optString("file_url", ""));
        if (out.isEmpty()) throw new ApiException(-1, "图床未返回地址");
        return out;
    }

    private static void writeField(java.io.ByteArrayOutputStream out, String boundary, String name, String value)
            throws IOException {
        out.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n"
                + value + "\r\n").getBytes("UTF-8"));
    }

    // ---------------- 解析辅助 ----------------

    /** 视频地址：优先直链字段，其次 resolutions 里的 MP4（通常 480P 在最前）。 */
    private static int intOf(JSONObject o, String... keys) {
        for (String k : keys) {
            String v = o.optString(k, "");
            if (!v.isEmpty()) {
                try {
                    return (int) Long.parseLong(v);
                } catch (Exception ignored) {
                }
            }
        }
        return 0;
    }

    private static String vodUrl(JSONObject v) {
        if (v == null) return "";
        String direct = firstNonEmpty(v.optString("url", ""), v.optString("video_url", ""),
                v.optString("play_url", ""), nested(v, "video_info", "url"));
        if (!direct.isEmpty()) return direct;
        JSONArray res = v.optJSONArray("resolutions");
        if (res != null) {
            for (int i = 0; i < res.length(); i++) {
                JSONObject o = res.optJSONObject(i);
                if (o == null) continue;
                String u = firstNonEmpty(o.optString("url", ""), o.optString("play_url", ""));
                if (!u.isEmpty()) return u;
            }
        }
        return "";
    }

    private static void check(Http.Resp r) throws ApiException {
        if (!r.ok()) throw new ApiException(r.code, r.msg == null || r.msg.isEmpty() ? ("错误码 " + r.code) : r.msg);
    }

    private static Model.Post parsePost(JSONObject post, JSONObject user, JSONObject forum, JSONObject stat) {
        Model.Post p = new Model.Post();
        p.raw = post;
        if (post == null) return p;
        p.id = post.optString("post_id", "");
        p.uid = post.optString("uid", "");
        p.title = post.optString("subject", "");
        p.content = post.optString("content", "");
        p.cover = post.optString("cover", "");
        p.viewType = post.optInt("view_type", 1);
        p.createdAt = post.optLong("created_at", 0);
        p.time = time(p.createdAt);
        JSONArray imgs = post.optJSONArray("images");
        if (imgs != null) {
            for (int k = 0; k < imgs.length(); k++) {
                String u = imgs.optString(k, "");
                if (!u.isEmpty() && !p.images.contains(u)) p.images.add(u);
            }
        }
        if (user != null) {
            p.author = user.optString("nickname", "");
            p.authorUid = user.optString("uid", "");
            p.avatar = avatar(user);
            if (p.uid.isEmpty()) p.uid = p.authorUid;
        }
        JSONObject self = post.optJSONObject("self_operation");
        if (self != null) {
            // 帖子详情用 attitude(0/1) 表示是否已赞，而不是 is_upvote/is_liked。
            if (self.has("attitude")) {
                p.liked = self.optInt("attitude", 0) == 1;
            } else {
                p.liked = self.optBoolean("is_upvote", self.optBoolean("is_liked", false));
            }
            if (!p.liked && self.optInt("upvote_type", 0) == 1) p.liked = true;
            p.collected = self.optBoolean("is_collected", false);
        }
        if (forum != null) p.forum = forum.optString("name", "");
        if (stat != null) {
            p.likeNum = stat.optInt("like_num", 0);
            p.replyNum = stat.optInt("reply_num", 0);
            p.viewNum = stat.optInt("view_num", 0);
        }
        if (p.cover.isEmpty() && !p.images.isEmpty()) p.cover = p.images.get(0);
        return p;
    }


    /** 列表项可能是 {post,user,forum,stat}，也可能是嵌套 {post:{post,user...}}。 */
    private static void outPost(JSONObject item, List<Model.Post> out) {
        if (item == null) return;
        JSONObject box = item;
        JSONObject inner = item.optJSONObject("post");
        if (inner != null && inner.optJSONObject("post") != null) box = inner;
        JSONObject post = inner != null ? (inner.optJSONObject("post") == null ? inner : inner.optJSONObject("post")) : item;
        Model.Post p = parsePost(post, box.optJSONObject("user"), box.optJSONObject("forum"), box.optJSONObject("stat"));
        if (!p.id.isEmpty()) out.add(p);
    }

    private static Model.Topic parseTopic(JSONObject o) {
        Model.Topic t = new Model.Topic();
        if (o == null) return t;
        t.raw = o;
        t.id = firstNonEmpty(o.optString("id", ""), o.optString("topic_id", ""));
        t.name = o.optString("name", "");
        t.desc = o.optString("desc", "");
        t.cover = o.optString("cover", "");
        if (t.cover.startsWith("//")) t.cover = "https:" + t.cover;
        t.viewNum = intOf(o, "view_num", "view_count");
        t.discussNum = intOf(o, "discuss_num", "discuss_count");
        t.postNum = intOf(o, "post_num", "post_count");
        t.focused = o.optBoolean("is_focus", o.optBoolean("is_following", false));
        return t;
    }

    private static Model.Collection parseCollection(JSONObject o) {
        Model.Collection c = new Model.Collection();
        if (o == null) return c;
        c.raw = o;
        c.id = firstNonEmpty(o.optString("id", ""), o.optString("collection_id", ""));
        c.uid = firstNonEmpty(o.optString("uid", ""), o.optString("creator_uid", ""));
        c.name = o.optString("name", "");
        c.desc = o.optString("desc", "");
        c.cover = o.optString("cover", "");
        if (c.cover.startsWith("//")) c.cover = "https:" + c.cover;
        c.postNum = intOf(o, "post_num", "post_count");
        c.viewNum = intOf(o, "view_num", "view_count");
        c.following = o.optBoolean("is_following", false);
        return c;
    }

    public static String avatar(JSONObject user) {
        if (user == null) return "";
        String u = user.optString("avatar_url", "");
        if (!u.isEmpty()) return u;
        String a = user.optString("avatar", "");
        if (a.startsWith("http")) return a;
        if (a.isEmpty()) return "";
        if (a.matches("\\d+")) return Http.bbsStatic() + "/avatar/avatar" + a + ".png";
        return Http.bbsStatic() + "/avatar/" + a;
    }

    public static String gameName(int gid) {
        switch (gid) {
            case 1: return "崩坏3";
            case 2: return "原神";
            case 3: return "崩坏学园2";
            case 4: return "未定事件簿";
            case 5: return "大别野";
            case 6: return "星穹铁道";
            case 8: return "绝区零";
            case 9: return "因缘精灵";
            case 10: return "星布谷地";
            default: return "社区 " + gid;
        }
    }

    public static String time(long sec) {
        if (sec <= 0) return "";
        long now = System.currentTimeMillis() / 1000;
        long diff = now - sec;
        if (diff < 60) return "刚刚";
        if (diff < 3600) return (diff / 60) + "分钟前";
        if (diff < 86400) return (diff / 3600) + "小时前";
        if (diff < 86400 * 7) return (diff / 86400) + "天前";
        return new SimpleDateFormat("yyyy-MM-dd", Locale.CHINA).format(new Date(sec * 1000));
    }

    public static String htmlToText(String html) {
        if (html == null) return "";
        String s = html.replaceAll("(?i)<br\\s*/?>", "\n").replaceAll("(?i)</p>", "\n")
                .replaceAll("<[^>]+>", "");
        s = s.replace("&nbsp;", " ").replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">")
                .replace("&quot;", "\"").replace("&#39;", "'");
        return s.trim();
    }

    public static void extractImages(String html, List<String> out) {
        if (html == null) return;
        java.util.regex.Matcher m = java.util.regex.Pattern.compile("<img[^>]+src=[\"']([^\"']+)[\"']",
                java.util.regex.Pattern.CASE_INSENSITIVE).matcher(html);
        while (m.find()) {
            String u = m.group(1);
            if (u.startsWith("//")) u = "https:" + u;
            if (!out.contains(u)) out.add(u);
        }
    }

    private static String nested(JSONObject o, String a, String b) {
        JSONObject x = o.optJSONObject(a);
        return x == null ? "" : x.optString(b, "");
    }

    // ---------------- 举报 / 私信 ----------------
    // 路径取自官方 App 2.121.0 的 Retrofit 接口注解，2026-12 用真实账号 Cookie 实测通过。

    /** 举报原因列表。entity_type=1 为帖子与评论通用的 12 项原因。 */
    public static List<String[]> reasons(int entityType) throws IOException, ApiException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("entity_type", String.valueOf(entityType));
        JSONObject o = Http.get(Http.bbs(), "/misc/api/reasonList", q);
        int code = o.optInt("retcode", -1);
        if (code != 0) throw new ApiException(code, o.optString("message", "获取举报类型失败"));
        List<String[]> out = new ArrayList<>();
        JSONObject data = o.optJSONObject("data");
        JSONArray arr = data == null ? null : data.optJSONArray("list");
        if (arr != null) {
            for (int i = 0; i < arr.length(); i++) {
                JSONObject it = arr.optJSONObject(i);
                if (it == null) continue;
                String key = it.optString("reason_key", "");
                String text = it.optString("reason", "");
                if (key.isEmpty() || text.isEmpty()) continue;
                out.add(new String[]{key, text});
            }
        }
        return out;
    }

    /** 举报帖子或评论：replyId 为空串表示举报帖子本身。 */
    public static Http.Resp report(String postId, String replyId, String type, String desc)
            throws IOException {
        JSONObject body = new JSONObject();
        try {
            body.put("post_id", postId == null ? "" : postId);
            if (replyId != null && !replyId.isEmpty()) body.put("reply_id", replyId);
            body.put("type", type);
            if (desc != null && !desc.isEmpty()) body.put("desc", desc);
        } catch (Exception ignored) {
        }
        return Http.parse(Http.post(Http.bbs(), "/post/api/tipPostReply", body).toString());
    }

    /** 私信会话列表。 */
    public static JSONObject chatList(int size) throws IOException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("size", String.valueOf(size));
        return Http.get(Http.bbs(), "/chat/api/getChatList", q);
    }

    /** 私信聊天记录：fetchType 2 = 最新一页，1 = 往前翻旧消息。 */
    public static JSONObject chatMessages(String chatId, int fetchType, int size) throws IOException {
        Map<String, String> q = new LinkedHashMap<>();
        q.put("chat_id", chatId);
        q.put("fetch_type", String.valueOf(fetchType));
        q.put("size", String.valueOf(size));
        return Http.get(Http.bbs(), "/chat/api/getMessageList", q);
    }

    public static String firstNonEmpty(String... values) {
        for (String v : values) if (v != null && !v.isEmpty()) return v;
        return "";
    }

    public static String trim(String s) {
        if (s == null) return "";
        return s.length() > 200 ? s.substring(0, 200) : s;
    }
}
