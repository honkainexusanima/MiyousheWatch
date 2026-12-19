package com.miyoushe.desktop;

import org.json.JSONObject;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 页面使用的轻量数据模型。 */
public final class Model {
    public static class Page<T> {
        public java.util.List<T> list = new java.util.ArrayList<>();
        public String lastId = "";
        public boolean last = true;
        public int total = -1;
    }

    public static class Post {
        public String id = "";
        public String uid = "";
        public String title = "";
        public String content = "";
        public String cover = "";
        public String author = "";
        public String authorUid = "";
        public String avatar = "";
        public String forum = "";
        public String time = "";
        public int viewType;
        public int likeNum;
        public int replyNum;
        public int viewNum;
        public long createdAt;
        public String videoUrl = "";
        public boolean liked;
        public boolean collected;
        public boolean authorFollowing;
        public List<String> images = new ArrayList<>();
        public JSONObject raw;
    }

    /** 用户主页合并流：论坛帖子或动态。 */
    public static class Feed {
        public Post post;
        public Instant instant;
    }

    /** 米游社动态（含转发帖子的引用动态）。 */
    public static class Instant {
        public String id = "";
        public String uid = "";
        public String content = "";
        public String time = "";
        public String author = "";
        public String avatar = "";
        public String quoteTitle = "";
        public String quoteContent = "";
        public String quoteCover = "";
        public String quoteAuthor = "";
        public String quoteUid = "";
        public String quotePostId = "";
        public int forwardType;
        public int referTypes;
        public int likeNum;
        public int replyNum;
        public int viewNum;
        public long createdAt;
        public List<String> images = new ArrayList<>();
        public JSONObject raw;
    }

    public static class User {
        public String uid = "";
        public String nickname = "";
        public String signature = "";
        public String avatar = "";
        public int level;
        /** 按社区 game_id 的游戏区等级；level_exps 里没有该区时为 0。 */
        public Map<Integer, Integer> gameLevels = new HashMap<>();
        public int follow;
        public int fans;
        public int posts;
        public String certification = "";
        public boolean isFollowing;
        public boolean isFollowed;
        public JSONObject raw;
    }

    public static class Notice {
        public String id = "";
        public String uid = "";
        public String rootId = "";
        public String parentId = "";
        public String rUid = "";
        public int floorId;
        public int subNum;
        public String contentHtml = "";
        public List<String> images = new ArrayList<>();
        public List<String> emoteUrls = new ArrayList<>();
        public List<Notice> subReplies = new ArrayList<>();
        public String title = "";
        public String content = "";
        public String user = "";
        public String avatar = "";
        public String time = "";
        public String ip = "";
        public String postId = "";
        public String postTitle = "";
        public int likeNum;
        public boolean liked;
        public boolean unread;
        public JSONObject raw;
    }

    /** 用户回复列表项。 */
    public static class Reply {
        public String id = "";
        public String uid = "";
        public String rootId = "";
        public String contentHtml = "";
        public List<String> images = new ArrayList<>();
        public String postId = "";
        public String content = "";
        public String time = "";
        public String user = "";
        public String avatar = "";
        public String ip = "";
        public JSONObject raw;
    }

    public static class Topic {
        public String id = "";
        public String name = "";
        public String desc = "";
        public String cover = "";
        public int viewNum;
        public int discussNum;
        public int postNum;
        public boolean focused;
        public JSONObject raw;
    }

    public static class Collection {
        public String id = "";
        public String uid = "";
        public String name = "";
        public String desc = "";
        public String cover = "";
        public int postNum;
        public int viewNum;
        public boolean following;
        public JSONObject raw;
    }

    public static class Forum {
        public int id;
        public int gameId;
        public String name = "";
        public String icon = "";
        public String desc = "";
    }

    public static class GameForums {
        public int gameId;
        public String gameName = "";
        public List<Forum> forums = new ArrayList<>();
    }

    /** 米哈游游戏中心条目：预约、下载与分享都基于这份配置。 */
    public static class Game {
        public long configId;
        public int gameId;
        public String name = "";
        public String desc = "";
        public String icon = "";
        public String status = "";
        public String pkgName = "";
        public String pkgUrl = "";
        public String pkgFile = "";
        public long pkgSize;
        public String shareUrl = "";
        public boolean canShare = true;
        public boolean deviceSupport = true;
        public boolean reserved;
        public int preRegisterStatus;
    }
}
