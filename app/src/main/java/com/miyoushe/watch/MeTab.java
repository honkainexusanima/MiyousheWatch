package com.miyoushe.watch;

import android.app.AlertDialog;
import android.app.DownloadManager;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.pm.PackageManager;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;

import java.io.File;

/** 我的：账号资料、关注/粉丝、签到、抽卡记录、编辑资料、退出。 */
public class MeTab extends BaseTab {
    private LinearLayout profileBox;
    private TextView hoyolabSub;
    private Model.User user;
    private boolean loading;
    private DownloadManager updateDm;
    private long updateDownloadId = -1;
    private UpdateChecker.Info pendingUpdate;
    private String pendingSource = "github";
    private boolean updateReceiverRegistered;
    private static final String GITHUB_PROJECT = "https://github.com/honkainexusanima/MiyousheWatch-update";

    private final BroadcastReceiver updateReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (intent == null || !DownloadManager.ACTION_DOWNLOAD_COMPLETE.equals(intent.getAction())) return;
            long id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1);
            if (id == updateDownloadId) installUpdate(id);
        }
    };

    public MeTab(MainActivity a) {
        super(a);
    }

    @Override
    protected void onCreate() {
        ScrollView scroll = new ScrollView(act);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.col(act);
        content.setPadding(Ui.dp(act, 10), 0, Ui.dp(act, 10), Ui.dp(act, 16));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        profileBox = Ui.col(act);
        content.addView(profileBox);

        updateDm = (DownloadManager) act.getSystemService(Context.DOWNLOAD_SERVICE);
        if (!updateReceiverRegistered) {
            IntentFilter filter = new IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE);
            if (Build.VERSION.SDK_INT >= 33) {
                act.registerReceiver(updateReceiver, filter, Context.RECEIVER_EXPORTED);
            } else {
                act.registerReceiver(updateReceiver, filter);
            }
            updateReceiverRegistered = true;
        }

        addGroup(content, "设置", "settings", new View[]{
                menu("展示信息设置", "控制他人访问主页时可见的帖子 / 评论 / 收藏", v -> {
                    if (Prefs.loggedIn()) act.startActivity(new android.content.Intent(act, PrivacyActivity.class));
                    else act.openLogin();
                }),
                hoyolabMenu(),
                menu("深色 / 浅色模式", Ui.isLight() ? "当前：浅色" : "当前：深色", v -> {
                    Prefs.setBool("light_theme", !Ui.isLight());
                    Ui.applyTheme(act);
                    act.recreate();
                }),
                menu("无图省流模式", Prefs.getBool("no_image", false)
                        ? "当前：开启 · 大图不自动加载" : "当前：关闭 · 正常加载图片", v -> {
                    Prefs.setBool("no_image", !Prefs.getBool("no_image", false));
                    Ui.toast(act, Prefs.getBool("no_image", false) ? "已开启无图省流" : "已关闭无图省流");
                    act.recreate();
                }),
                menu("仅 Wi-Fi 加载大图", Prefs.getBool("wifi_only_images", false)
                        ? "当前：开启 · 移动网络只读缓存" : "当前：关闭 · 移动网络也加载大图", v -> {
                    Prefs.setBool("wifi_only_images", !Prefs.getBool("wifi_only_images", false));
                    Ui.toast(act, Prefs.getBool("wifi_only_images", false)
                            ? "已开启，移动网络不再下载新大图" : "已关闭，移动网络正常加载大图");
                }),
                menu("显示与字体大小", "界面 / 字体分别无级调节", v -> displayDialog()),
                menu("语言", Lang.tr("当前：") + Lang.name() + Lang.tr(" · 语言包按需下载"), v ->
                        act.startActivity(new android.content.Intent(act, LanguageActivity.class))),
                menu("字体", "当前：" + FontManager.name(), v ->
                        act.startActivity(new android.content.Intent(act, FontActivity.class))),
                menu("应用图标", "当前：" + IconSwitcher.label(), v -> IconSwitcher.showDialog(act)),
                menu("自定义桌面图标", "导入图片，修改图标下的文字", v ->
                        act.startActivity(new android.content.Intent(act, CustomIconActivity.class))),
                menu("更新下载源", updateSourceLabel(), v -> updateSourceDialog()),
                menu("本地缓存与下载", "分类查看视频/图片/帖子/评论与下载进度", v -> act.showTab(6)),
                menu("内存与性能", "省内存模式 · 图片缓存上限 · 实时堆占用", v -> memoryDialog()),
                menu("关闭电池优化", BatteryOptimization.status(act) + " · 提高定时签到稳定性",
                        v -> BatteryOptimization.open(act)),
                menu("隐藏已浏览帖子", Prefs.getBool("hide_read", false)
                        ? "当前：开启 · 首页过滤看过的帖子" : "当前：关闭 · 首页显示全部", v -> {
                    Prefs.setBool("hide_read", !Prefs.getBool("hide_read", false));
                    Ui.toast(act, Prefs.getBool("hide_read", false)
                            ? "已开启隐藏已浏览帖子" : "已关闭隐藏");
                }),
                menu("首页屏蔽词", BlockWords.count() == 0
                        ? "未设置 · 按标题和正文过滤" : "已设置 " + BlockWords.count() + " 个词 · 首页过滤",
                        v -> blockWordsDialog()),
                menu("应用数据迁移", "账号、签到方案、全部设置一键导出/导入", v ->
                        act.startActivity(new android.content.Intent(act, BackupActivity.class))),
                menu("清理图片缓存", "释放手表存储", v -> clearCache())
        });

        addGroup(content, "功能", "features", new View[]{
                menu("扫一扫登录其他设备", "扫描游戏登录码或米游社网页登录码，确认登录", v -> {
                    if (!Prefs.loggedIn()) { act.openLogin(); return; }
                    act.startActivity(new android.content.Intent(act, ScanExtActivity.class));
                }),
                menu("氵帖", "预设多篇内容，按间隔批量发帖", v -> {
                    if (Prefs.loggedIn()) act.startActivity(new android.content.Intent(act, WaterPostActivity.class));
                    else act.openLogin();
                }),
                menu("签到方案", "签到工具 + 社区经验合并 · 自选项目一键执行", v -> {
                    if (!VenusAuth.loggedIn()) act.startActivity(new android.content.Intent(act, VenusLoginActivity.class));
                    else act.startActivity(new android.content.Intent(act, CheckInPlanActivity.class));
                }),
                menu("签到记录", "最近 30 次手动/定时签到的结果", v ->
                        act.startActivity(new android.content.Intent(act, CheckInHistoryActivity.class))),
                menu("社区经验", "国服 9 社区频道经验 · 可切换", v -> {
                    if (Prefs.loggedIn()) act.startActivity(new android.content.Intent(act, CommunityExpActivity.class));
                    else act.openLogin();
                }),
                menu("我的游戏角色", "绑定角色、UID、战绩", v -> {
                    if (Prefs.loggedIn()) act.startActivity(new android.content.Intent(act, RoleActivity.class));
                    else act.openLogin();
                }),
                menu("签到工具", "签到 / 抽卡链接 / 云游戏", v -> act.openVenus()),
                menu("星布谷地卡池", "官方概率 · 10 抽保底 · 花费分析", v ->
                        act.startActivity(new android.content.Intent(act, PlanetGachaActivity.class))),
                menu("我的帖子", "帖子与转发动态合并显示", v -> openMine(0)),
                menu("我的评论", "我评论过的帖子", v -> openMine(1)),
                menu("我的合集", "我创建的帖子合集", v -> openMine(2)),
                menu("关注列表", "我关注的人", v -> openMine(3)),
                menu("粉丝列表", "关注我的人", v -> openMine(4)),
                menu("我的收藏", "收藏的帖子", v -> openMine(5)),
                menu("稍后读", "本地帖子清单，最多 60 条", v ->
                        act.startActivity(new android.content.Intent(act, ReadLaterActivity.class))),
                menu("浏览历史", "最近看过的帖子，最多 40 条", v ->
                        act.startActivity(new android.content.Intent(act, HistoryActivity.class))),
                menu("私信", "会话列表与聊天记录（只读）", v -> {
                    if (Prefs.loggedIn()) act.startActivity(new android.content.Intent(act, ChatListActivity.class));
                    else act.openLogin();
                })
        });

        addGroup(content, "个人账户", "account", new View[]{
                menu("账号切换 / 添加", "多账号保存，一键切换", v -> accountDialog()),
                menu("Cookie 导入 / 导出", "主账号与签到工具独立保存", v ->
                        act.startActivity(new android.content.Intent(act, CookieActivity.class))),
                menu("编辑资料", "昵称 / 头像 / 签名（官方账号中心）", v -> {
                    if (Prefs.loggedIn()) act.openWeb(Http.userWeb(), Community.label() + " 账号中心");
                    else act.openLogin();
                })
        });

        addGroup(content, "关于", "about", new View[]{
                menu("GitHub 问题反馈", "扫码打开 Issues（备用）", v ->
                        act.startActivity(new android.content.Intent(act, FeedbackActivity.class))),
                menu("GitHub 项目主页", "源码 / 更新记录 / 问题反馈", v ->
                        act.openWeb(GITHUB_PROJECT, "GitHub 项目")),
                menu("关于米游社手表版", currentVersionName() + " · 检查更新 · armv7a", v -> about())
        });

        renderGuest();
        load();
    }

    /** 可折叠分组：标题栏点击展开 / 收起，状态保存在本机。 */
    private void addGroup(LinearLayout parent, String title, String key, View[] rows) {
        LinearLayout box = Ui.col(act);
        LinearLayout.LayoutParams blp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        blp.topMargin = Ui.dp(act, 8);
        box.setLayoutParams(blp);

        final boolean[] open = {Prefs.getBool("me_group_" + key, false)};
        LinearLayout head = Ui.row(act);
        head.setBackground(Ui.round(Ui.CARD2, 11, act));
        head.setPadding(Ui.dp(act, 10), Ui.dp(act, 9), Ui.dp(act, 10), Ui.dp(act, 9));
        TextView arrow = Ui.bold(act, open[0] ? "−" : "＋", 14, Ui.ACCENT);
        head.addView(arrow, Ui.lp(Ui.dp(act, 20), LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView name = Ui.bold(act, title, 13, Ui.TEXT);
        head.addView(name, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView count = Ui.text(act, rows.length + " 项", 10, Ui.SUB);
        head.addView(count);

        LinearLayout body = Ui.col(act);
        body.setPadding(0, Ui.dp(act, 5), 0, 0);
        for (View row : rows) body.addView(row);
        body.setVisibility(open[0] ? View.VISIBLE : View.GONE);

        head.setOnClickListener(v -> {
            open[0] = !open[0];
            Prefs.setBool("me_group_" + key, open[0]);
            arrow.setText(open[0] ? "−" : "＋");
            body.setVisibility(open[0] ? View.VISIBLE : View.GONE);
        });

        box.addView(head);
        box.addView(body);
        parent.addView(box);
    }

    private void showSaved() {
        java.util.List<File> files = Saver.list(act);
        if (files.isEmpty()) {
            Ui.toast(act, "本地还没有保存内容");
            return;
        }
        String[] names = new String[files.size()];
        for (int i = 0; i < files.size(); i++) {
            File f = files.get(i);
            names[i] = f.getName() + "  (" + Saver.humanSize(f.length()) + ")";
        }
        Lang.builder(act).setTitle("本地保存 · " + Saver.dir(act).getAbsolutePath())
                .setItems(names, (d, which) -> {
                    File f = files.get(which);
                    if (f.getName().endsWith(".txt")) {
                        try {
                            java.io.BufferedReader r = new java.io.BufferedReader(new java.io.InputStreamReader(
                                    new java.io.FileInputStream(f), "UTF-8"));
                            StringBuilder sb = new StringBuilder();
                            String line;
                            int n = 0;
                            while ((line = r.readLine()) != null && n++ < 800) sb.append(line).append('\n');
                            r.close();
                            TextView tv = Ui.text(act, sb.toString(), 11, Ui.TEXT);
                            tv.setTextIsSelectable(true);
                            ScrollView sv = new ScrollView(act);
                            sv.addView(tv);
                            Lang.builder(act).setTitle(f.getName()).setView(sv)
                                    .setPositiveButton("关闭", null).show();
                        } catch (Exception e) {
                            Ui.toast(act, "读取失败：" + e.getMessage());
                        }
                    } else {
                        Ui.toast(act, f.getAbsolutePath());
                    }
                })
                .setNegativeButton("关闭", null).show();
    }

    private void openMine(int tab) {
        if (!Prefs.loggedIn()) {
            act.openLogin();
            return;
        }
        act.openUserTab(Prefs.get("uid", ""), Prefs.get("nickname", "我"), tab);
    }

    private View hoyolabMenu() {
        LinearLayout row = (LinearLayout) menu("HoYoLab 国际服", Community.statusLabel(), v ->
                act.startActivity(new android.content.Intent(act, HoyolabActivity.class)));
        hoyolabSub = (TextView) row.getChildAt(1);
        return row;
    }

    private View menu(String title, String sub, View.OnClickListener l) {
        LinearLayout row = Ui.col(act);
        row.setBackground(Ui.round(Ui.CARD, 11, act));
        row.setPadding(Ui.dp(act, 10), Ui.dp(act, 8), Ui.dp(act, 10), Ui.dp(act, 8));
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(act, 6);
        row.setLayoutParams(lp);
        TextView t = Ui.bold(act, title, 13, Ui.TEXT);
        row.addView(t);
        TextView s = Ui.text(act, sub, 10, Ui.SUB);
        s.setPadding(0, Ui.dp(act, 2), 0, 0);
        row.addView(s);
        row.setOnClickListener(l);
        return row;
    }

    private void renderGuest() {
        profileBox.removeAllViews();
        LinearLayout box = Ui.col(act);
        box.setGravity(Gravity.CENTER);
        box.setPadding(0, Ui.dp(act, 18), 0, Ui.dp(act, 10));
        ImageView logo = new ImageView(act);
        String custom = Prefs.get("custom_icon_path", "");
        android.graphics.Bitmap bmp = custom.isEmpty() ? null : BitmapFactory.decodeFile(custom);
        if (bmp != null) logo.setImageBitmap(bmp);
        else logo.setImageResource(R.drawable.ic_default);
        logo.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        LinearLayout.LayoutParams logoLp = Ui.lp(Ui.dp(act, 64), Ui.dp(act, 64));
        box.addView(logo, logoLp);
        TextView t = Ui.text(act, "尚未登录", 13, Ui.TEXT);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, Ui.dp(act, 4), 0, 0);
        box.addView(t);
        TextView s = Ui.text(act, "游客可浏览帖子；登录后可签到、发帖、收消息", 10, Ui.SUB);
        s.setGravity(Gravity.CENTER);
        box.addView(s);
        View login = Widgets.bigButton(act, "登录米游社", Ui.ACCENT, v -> act.openLogin());
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(act, 40));
        lp.topMargin = Ui.dp(act, 10);
        box.addView(login, lp);
        profileBox.addView(box);
    }

    private void load() {
        if (loading) return;
        if (!Prefs.loggedIn()) {
            renderGuest();
            return;
        }
        loading = true;
        if (user == null) {
            profileBox.removeAllViews();
            profileBox.addView(Widgets.loading(act, "读取账号资料…"));
        }
        Ui.bg(() -> {
            try {
                Model.User u = Api.selfInfo();
                Ui.ui(() -> {
                    loading = false;
                    user = u;
                    Prefs.updateCurrent(u);
                    renderUser();
                });
            } catch (Exception e) {
                Ui.ui(() -> {
                    loading = false;
                    if (user != null) {
                        renderUser();
                    } else {
                        profileBox.removeAllViews();
                        profileBox.addView(Widgets.hint(act, "账号资料读取失败：" + e.getMessage(), "重试", v -> load()));
                    }
                });
            }
        });
    }

    private void renderUser() {
        profileBox.removeAllViews();
        LinearLayout card = Ui.col(act);
        card.setBackground(Ui.round(Ui.CARD, 14, act));
        card.setPadding(Ui.dp(act, 10), Ui.dp(act, 10), Ui.dp(act, 10), Ui.dp(act, 10));
        LinearLayout head = Ui.row(act);
        ImageView av = Widgets.avatar(act, user.avatar, 54);
        head.addView(av, Ui.lp(Ui.dp(act, 54), Ui.dp(act, 54)));
        av.setOnClickListener(v -> Ui.openUser(act, user.uid, user.nickname));
        LinearLayout names = Ui.col(act);
        LinearLayout.LayoutParams nlp = Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        nlp.leftMargin = Ui.dp(act, 8);
        TextView name = Ui.bold(act, user.nickname, 15, Ui.TEXT);
        names.addView(name);
        TextView lv = Ui.text(act, "Lv." + user.level + (user.certification.isEmpty() ? "" : "  " + user.certification), 10, Ui.GOLD);
        names.addView(lv);
        TextView sig = Ui.text(act, user.signature.isEmpty() ? "这个人很懒，什么都没写" : user.signature, 10, Ui.SUB);
        sig.setMaxLines(2);
        sig.setPadding(0, Ui.dp(act, 3), 0, 0);
        names.addView(sig);
        head.addView(names, nlp);
        card.addView(head);

        LinearLayout stats = Ui.row(act);
        stats.setPadding(0, Ui.dp(act, 8), 0, 0);
        stats.addView(stat("关注", user.follow), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(stat("粉丝", user.fans), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        stats.addView(stat("帖子", user.posts), Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.addView(stats);
        profileBox.addView(card);

        LinearLayout actions = Ui.row(act);
        actions.setPadding(0, Ui.dp(act, 8), 0, 0);
        TextView posts = Ui.text(act, "我的帖子", 11, Ui.ACCENT);
        posts.setGravity(Gravity.CENTER);
        posts.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 9, act));
        posts.setPadding(0, Ui.dp(act, 7), 0, Ui.dp(act, 7));
        posts.setOnClickListener(v -> act.openUserTab(user.uid, user.nickname, 0));
        actions.addView(posts, Ui.lp(0, Ui.dp(act, 34), 1));
        TextView follow = Ui.text(act, "关注列表", 11, Ui.ACCENT);
        follow.setGravity(Gravity.CENTER);
        follow.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 9, act));
        follow.setPadding(0, Ui.dp(act, 7), 0, Ui.dp(act, 7));
        LinearLayout.LayoutParams flp = Ui.lp(0, Ui.dp(act, 34), 1);
        flp.leftMargin = Ui.dp(act, 6);
        follow.setOnClickListener(v -> act.openUserTab(user.uid, user.nickname, 3));
        actions.addView(follow, flp);
        profileBox.addView(actions);

        TextView switchAcc = Ui.text(act, "切换账号", 11, Ui.ACCENT);
        switchAcc.setGravity(Gravity.CENTER);
        switchAcc.setPadding(0, Ui.dp(act, 9), 0, Ui.dp(act, 3));
        switchAcc.setOnClickListener(v -> accountDialog());
        profileBox.addView(switchAcc);

        TextView logout = Ui.text(act, "退出当前账号", 11, Ui.RED);
        logout.setGravity(Gravity.CENTER);
        logout.setPadding(0, Ui.dp(act, 10), 0, Ui.dp(act, 4));
        logout.setOnClickListener(v -> Lang.builder(act)
                .setTitle("退出当前账号")
                .setMessage(Prefs.accounts().size() > 1 ? "将移除当前账号，并自动切换到下一个账号。" : "将清除本机保存的 Cookie 与账号资料。")
                .setPositiveButton("退出", (d, w) -> {
                    Prefs.logout();
                    user = null;
                    if (Prefs.loggedIn()) load(); else renderGuest();
                    Ui.toast(act, Prefs.loggedIn() ? "已切换账号" : "已退出登录");
                })
                .setNegativeButton("取消", null).show());
        profileBox.addView(logout);
    }

    public void showAccountDialog() { accountDialog(); }

    private void accountDialog() {
        java.util.List<Prefs.Account> list = Prefs.accounts();
        int idx = Prefs.activeIndex();
        String[] labels = new String[list.size() + 1];
        for (int i = 0; i < list.size(); i++) {
            labels[i] = (i == idx ? "✓ " : "   ") + list.get(i).label()
                    + (list.get(i).uid.isEmpty() ? "" : "  UID " + list.get(i).uid);
        }
        labels[list.size()] = "＋ 添加新账号";
        Lang.builder(act)
                .setTitle("账号")
                .setItems(labels, (d, which) -> {
                    if (which == list.size()) {
                        if (Community.enabled()) {
                            act.startActivity(new android.content.Intent(act, CookieActivity.class));
                        } else {
                            android.content.Intent i = new android.content.Intent(act, LoginActivity.class);
                            i.putExtra("new_account", true);
                            act.startActivity(i);
                        }
                    } else if (which != idx) {
                        Prefs.switchTo(which);
                        user = null;
                        Ui.toast(act, "已切换：" + list.get(which).label());
                        load();
                    }
                })
                .setNegativeButton("关闭", null)
                .show();
    }

    private void blockWordsDialog() {
        EditText input = new EditText(act);
        input.setText(BlockWords.raw());
        input.setHint("一行一个关键词，例如：剧透、代肝、广告");
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setGravity(Gravity.TOP | Gravity.START);
        input.setMinLines(5);
        input.setMaxLines(8);
        Ui.textSize(input, 11);
        Lang.builder(act)
                .setTitle("首页屏蔽词")
                .setMessage("标题或正文包含任一词的帖子不会出现在首页；最多 50 个。")
                .setView(input)
                .setPositiveButton("保存", (d, w) -> {
                    BlockWords.save(input.getText().toString());
                    Ui.toast(act, BlockWords.count() == 0 ? "已清空屏蔽词"
                            : "已保存 " + BlockWords.count() + " 个屏蔽词");
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private void displayDialog() {
        final float auto = Ui.getAutoScale(act);
        float uiNow = Ui.getUiScale(act);
        float fontNow = Ui.getFontScale(act);

        LinearLayout box = Ui.col(act);
        box.setPadding(Ui.dp(act, 14), Ui.dp(act, 8), Ui.dp(act, 14), Ui.dp(act, 4));

        TextView tip = Ui.text(act, "两项独立调节，按 1% 连续变化；应用到全部页面，重启当前页生效。", 10, Ui.SUB);
        tip.setLineSpacing(0, 1.25f);
        box.addView(tip);

        TextView uiLabel = Ui.bold(act, "界面大小 " + Math.round(uiNow * 100) + "%", 11, Ui.TEXT);
        uiLabel.setPadding(0, Ui.dp(act, 10), 0, 0);
        box.addView(uiLabel);
        SeekBar uiBar = seekBar(uiNow);
        box.addView(uiBar, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(act, 34)));
        uiBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                uiLabel.setText("界面大小 " + Math.round(scaleOf(progress) * 100) + "%");
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        TextView fontLabel = Ui.bold(act, "字体大小 " + Math.round(fontNow * 100) + "%", 11, Ui.TEXT);
        fontLabel.setPadding(0, Ui.dp(act, 8), 0, 0);
        box.addView(fontLabel);
        SeekBar fontBar = seekBar(fontNow);
        box.addView(fontBar, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(act, 34)));
        fontBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                fontLabel.setText("字体大小 " + Math.round(scaleOf(progress) * 100) + "%");
            }

            @Override public void onStartTrackingTouch(SeekBar seekBar) {}
            @Override public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        TextView reset = Ui.text(act, "恢复自动：界面 " + Math.round(auto * 100) + "% · 字体 100%", 9, Ui.ACCENT);
        reset.setGravity(Gravity.CENTER);
        reset.setPadding(0, Ui.dp(act, 9), 0, Ui.dp(act, 2));
        reset.setOnClickListener(v -> {
            uiBar.setProgress(progressOf(auto));
            fontBar.setProgress(progressOf(1f));
        });
        box.addView(reset);

        Lang.builder(act)
                .setTitle("显示与字体大小")
                .setView(box)
                .setPositiveButton("应用", (d, w) -> {
                    Ui.setDisplayScale(act, scaleOf(uiBar.getProgress()), scaleOf(fontBar.getProgress()));
                    act.recreate();
                })
                .setNegativeButton("取消", null)
                .show();
    }

    private SeekBar seekBar(float value) {
        SeekBar bar = new SeekBar(act);
        bar.setMax(140);
        bar.setProgress(progressOf(value));
        if (Build.VERSION.SDK_INT >= 21) {
            bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
            bar.setThumbTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
        }
        return bar;
    }

    private float scaleOf(int progress) {
        return Ui.clampScale(0.60f + progress / 100f);
    }

    private int progressOf(float value) {
        return Math.max(0, Math.min(140, Math.round((Ui.clampScale(value) - 0.60f) * 100f)));
    }

    private View stat(String label, int value) {
        LinearLayout box = Ui.col(act);
        box.setGravity(Gravity.CENTER);
        TextView v = Ui.bold(act, String.valueOf(value), 14, Ui.TEXT);
        v.setGravity(Gravity.CENTER);
        TextView l = Ui.text(act, label, 9, Ui.SUB);
        l.setGravity(Gravity.CENTER);
        box.addView(v);
        box.addView(l);
        return box;
    }

    private void memoryDialog() {
        LinearLayout box = Ui.col(act);
        box.setPadding(Ui.dp(act, 14), Ui.dp(act, 8), Ui.dp(act, 14), Ui.dp(act, 6));

        final TextView stats = Ui.text(act, ImageLoader.stats(), 10, Ui.SUB);
        stats.setLineSpacing(0, 1.35f);
        box.addView(stats);

        final TextView mode = Ui.bold(act, "省内存模式：" + (ImageLoader.isLowMemory() ? "开启" : "关闭"),
                11, Ui.TEXT);
        mode.setPadding(0, Ui.dp(act, 10), 0, 0);
        box.addView(mode);

        TextView desc = Ui.text(act,
                "开启：图片内存缓存 2MB，解码宽度上限 480px。\n"
                        + "关闭：内存缓存 4MB，解码宽度上限 720px。\n"
                        + "磁盘缓存只保存 img_ 图片，7 天前或超额部分自动回收。",
                9, Ui.SUB);
        desc.setLineSpacing(0, 1.3f);
        box.addView(desc);

        final Button toggle = Ui.button(act, ImageLoader.isLowMemory() ? "切换到标准模式" : "切换到省内存模式");
        LinearLayout.LayoutParams tlp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        tlp.topMargin = Ui.dp(act, 8);
        box.addView(toggle, tlp);
        toggle.setOnClickListener(v -> {
            Prefs.setBool("low_mem_mode", !ImageLoader.isLowMemory());
            ImageLoader.configure();
            mode.setText("省内存模式：" + (ImageLoader.isLowMemory() ? "开启" : "关闭"));
            toggle.setText(ImageLoader.isLowMemory() ? "切换到标准模式" : "切换到省内存模式");
            stats.setText(ImageLoader.stats());
            Ui.toast(act, "已切换，图片缓存按新上限立即回收");
        });

        final Button quota = Ui.button(act, "磁盘缓存上限：" + ImageLoader.diskLimitMb()
                + "MB（点击切换 12 / 24 / 48）");
        LinearLayout.LayoutParams qlp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        qlp.topMargin = Ui.dp(act, 6);
        box.addView(quota, qlp);
        quota.setOnClickListener(v -> {
            int now = ImageLoader.diskLimitMb();
            int next = now == 24 ? 48 : (now == 48 ? 12 : 24);
            Prefs.setInt("img_disk_mb", next);
            long freed = ImageLoader.trimDisk();
            quota.setText("磁盘缓存上限：" + ImageLoader.diskLimitMb()
                    + "MB（点击切换 12 / 24 / 48）");
            stats.setText(ImageLoader.stats());
            Ui.toast(act, "上限已设为 " + next + "MB"
                    + (freed > 0 ? "，回收 " + Saver.humanSize(freed) : ""));
        });

        Button release = Ui.button(act, "立即释放图片内存");
        LinearLayout.LayoutParams rlp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        rlp.topMargin = Ui.dp(act, 6);
        box.addView(release, rlp);
        release.setOnClickListener(v -> {
            ImageLoader.release();
            stats.setText(ImageLoader.stats());
            Ui.toast(act, "图片内存已释放");
        });

        Button clear = Ui.button(act, "清理图片磁盘缓存（" + Saver.humanSize(ImageLoader.diskBytes()) + "）");
        LinearLayout.LayoutParams clp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        clp.topMargin = Ui.dp(act, 6);
        box.addView(clear, clp);
        clear.setOnClickListener(v -> {
            long freed = ImageLoader.clearDisk();
            stats.setText(ImageLoader.stats());
            clear.setText("清理图片磁盘缓存（" + Saver.humanSize(ImageLoader.diskBytes()) + "）");
            Ui.toast(act, "已清理 " + Saver.humanSize(freed));
        });

        Button optimize = Ui.button(act, "一键优化：内存 + 过期缓存 + 临时文件");
        LinearLayout.LayoutParams olp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        olp.topMargin = Ui.dp(act, 6);
        box.addView(optimize, olp);
        optimize.setOnClickListener(v -> {
            ImageLoader.release();
            Ui.bg(() -> {
                long freed = ImageLoader.trimDisk() + ImageLoader.clearTemp();
                Ui.ui(() -> {
                    stats.setText(ImageLoader.stats());
                    clear.setText("清理图片磁盘缓存（" + Saver.humanSize(ImageLoader.diskBytes()) + "）");
                    Ui.toast(act, "优化完成，释放 " + Saver.humanSize(freed));
                });
            });
        });

        ScrollView sv = new ScrollView(act);
        sv.setFillViewport(true);
        sv.addView(box);
        Lang.builder(act)
                .setTitle("内存与性能")
                .setView(sv)
                .setPositiveButton("关闭", null)
                .show();
    }

    private void clearCache() {
        Ui.bg(() -> {
            long freed = ImageLoader.clearDisk();
            Ui.ui(() -> Ui.toast(act, "已清理图片缓存 " + Saver.humanSize(freed)));
        });
    }

    private void about() {
        final String version = currentVersionName();
        Lang.builder(act)
                .setTitle("米游社手表版 " + version)
                .setMessage("armv7a 通用版 · 无第三方依赖\n\n"
                        + "数据来自米游社公开/登录态接口，与官方 App 同账号。\n"
                        + "发帖、消息、关注、签到、抽卡记录均可使用。\n\n"
                        + "检查更新通过 GitHub 读取版本清单；有新版本时显示更新内容，并使用 GitHub Release 直链下载，校验 SHA-256 后交给系统安装器。\n\n"
                        + "项目主页：github.com/honkainexusanima/MiyousheWatch-update\n\n"
                        + "本应用为第三方客户端，非米哈游官方产品。")
                .setPositiveButton("检查更新", (d, w) -> checkUpdate())
                .setNeutralButton("GitHub 项目", (d, w) ->
                        act.openWeb(GITHUB_PROJECT, "GitHub 项目"))
                .setNegativeButton("关闭", null)
                .show();
    }

    private void checkUpdate() {
        Ui.toast(act, "正在通过 GitHub 检查更新…");
        UpdateChecker.check(act, (info, error) -> {
            if (info == null) {
                Lang.builder(act)
                        .setTitle("检查更新失败")
                        .setMessage((error == null ? "无法读取更新清单" : error)
                                + "\n\n请确认手表已联网后重试。")
                        .setPositiveButton("知道了", null)
                        .show();
                return;
            }
            if (info.versionCode <= currentVersionCode()) {
                Lang.builder(act)
                        .setTitle("已是最新版本")
                        .setMessage("当前版本 " + currentVersionName()
                                + "\nGitHub 最新版本 " + info.versionName
                                + "\n\n" + (info.notes == null ? "" : info.notes.trim()))
                        .setPositiveButton("知道了", null)
                        .show();
                return;
            }
            String notes = info.notes == null ? "" : info.notes.trim();
            if (notes.isEmpty()) notes = "包含问题修复与体验改进。";
            Lang.builder(act)
                    .setTitle("发现新版本 " + info.versionName)
                    .setMessage("当前版本 " + currentVersionName()
                            + " → " + info.versionName
                            + "\n\n新功能：\n" + notes
                            + "\n\n下载源：" + updateSourceLabel())
                    .setPositiveButton("下载安装包", (d, w) -> downloadUpdate(info, selectedSource()))
                    .setNegativeButton("稍后", null)
                    .show();
        });
    }

    private String selectedSource() {
        return "doubao".equals(Prefs.get("update_source", "github")) ? "doubao" : "github";
    }

    private String updateSourceLabel() {
        return "doubao".equals(selectedSource())
                ? "当前：豆包加速（失效自动回退 GitHub）" : "当前：GitHub Release（稳定）";
    }

    private void updateSourceDialog() {
        String[] labels = new String[]{"GitHub Release（长期稳定）", "豆包加速（临时链接，失效回退）"};
        int current = "doubao".equals(selectedSource()) ? 1 : 0;
        Lang.builder(act).setTitle("更新下载源")
                .setSingleChoiceItems(labels, current, (d, which) -> {
                    Prefs.set("update_source", which == 0 ? "github" : "doubao");
                    Ui.toast(act, which == 0 ? "已选择 GitHub" : "已选择豆包加速");
                    d.dismiss();
                })
                .setNegativeButton("取消", null).show();
    }

    private void downloadUpdate(UpdateChecker.Info info, String source) {
        if (updateDm == null || info == null) {
            Ui.toast(act, "下载链接为空");
            return;
        }
        if (updateDownloadId >= 0) {
            Ui.toast(act, "安装包正在下载，请稍候");
            return;
        }
        String url = "doubao".equals(source) ? info.apkUrlDoubao : info.apkUrlGithub;
        if (url == null || url.isEmpty()) {
            String fallback = "doubao".equals(source) ? info.apkUrlGithub : info.apkUrlDoubao;
            if (fallback == null || fallback.isEmpty()) {
                Ui.toast(act, "下载链接为空");
                return;
            }
            source = "doubao".equals(source) ? "github" : "doubao";
            url = fallback;
            Ui.toast(act, "选中的下载源没有链接，已切换");
        }
        try {
            String file = "MiyousheWatch-" + info.versionName + "-armv7a.apk";
            DownloadManager.Request req = new DownloadManager.Request(Uri.parse(url));
            req.setTitle("米游社手表版 " + info.versionName);
            req.setDescription("doubao".equals(source) ? "来自豆包加速源" : "来自 GitHub Release");
            req.setMimeType("application/vnd.android.package-archive");
            req.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            req.setDestinationInExternalFilesDir(act, Environment.DIRECTORY_DOWNLOADS, file);
            updateDownloadId = updateDm.enqueue(req);
            pendingUpdate = info;
            pendingSource = source;
            Ui.toast(act, "开始下载 " + info.versionName + " 安装包 · "
                    + ("doubao".equals(source) ? "豆包源" : "GitHub源"));
        } catch (Exception e) {
            updateDownloadId = -1;
            Ui.toast(act, "下载失败：" + (e.getMessage() == null ? e.toString() : e.getMessage()));
        }
    }

    /** 豆包临时链接失败时自动改用 GitHub。 */
    private boolean fallbackToGithub() {
        if (!"doubao".equals(pendingSource) || pendingUpdate == null
                || pendingUpdate.apkUrlGithub == null || pendingUpdate.apkUrlGithub.isEmpty()) {
            return false;
        }
        updateDownloadId = -1;
        pendingSource = "github";
        Ui.toast(act, "豆包源下载失败，自动改用 GitHub");
        downloadUpdate(pendingUpdate, "github");
        return true;
    }

    private void installUpdate(long id) {
        try {
            DownloadManager.Query q = new DownloadManager.Query();
            q.setFilterById(id);
            android.database.Cursor c = updateDm.query(q);
            if (c != null && c.moveToFirst()) {
                int status = c.getInt(c.getColumnIndex(DownloadManager.COLUMN_STATUS));
                c.close();
                if (status != DownloadManager.STATUS_SUCCESSFUL) {
                    if (fallbackToGithub()) return;
                    updateDownloadId = -1;
                    Ui.toast(act, "安装包下载未完成或失败");
                    return;
                }
            }
            Uri uri = updateDm.getUriForDownloadedFile(id);
            if (uri == null) {
                updateDownloadId = -1;
                Ui.toast(act, "下载完成，但找不到安装包");
                return;
            }
            UpdateChecker.Info info = pendingUpdate;
            File apk = copyDownloadedApk(uri, info == null ? "update" : info.versionName);
            if (apk == null) {
                updateDownloadId = -1;
                Ui.toast(act, "安装包校验失败，已删除，请重新下载");
                return;
            }
            updateDownloadId = -1;
            if (Build.VERSION.SDK_INT >= 26 && !act.getPackageManager().canRequestPackageInstalls()) {
                Ui.toast(act, "请允许安装未知应用后，再点一次检查更新");
                try {
                    act.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.parse("package:" + act.getPackageName())));
                } catch (Exception ignored) {
                }
                return;
            }
            Uri installUri = ExtFileProvider.uriFor(apk);
            Intent i = new Intent(Intent.ACTION_VIEW);
            i.setDataAndType(installUri, "application/vnd.android.package-archive");
            i.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            act.startActivity(i);
        } catch (Exception e) {
            updateDownloadId = -1;
            Ui.toast(act, "下载完成，请到文件管理器安装：" + (e.getMessage() == null ? e.toString() : e.getMessage()));
        }
    }

    /** 把 DownloadManager 的 content URI 复制到应用内部，校验大小和 SHA-256，再交给安装器。 */
    private File copyDownloadedApk(Uri uri, String version) {
        UpdateChecker.Info info = pendingUpdate;
        File dir = new File(act.getFilesDir(), "ext");
        if (!dir.exists() && !dir.mkdirs()) return null;
        File out = new File(dir, "update-" + version.replaceAll("[^0-9A-Za-z._-]", "_") + ".apk");
        java.io.InputStream in = null;
        java.io.FileOutputStream fos = null;
        try {
            in = act.getContentResolver().openInputStream(uri);
            if (in == null) return null;
            fos = new java.io.FileOutputStream(out);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) fos.write(buf, 0, n);
            fos.close();
            fos = null;
            if (info != null) {
                if (info.size > 0 && out.length() != info.size) {
                    out.delete();
                    return null;
                }
                if (!info.sha256.isEmpty() && !info.sha256.equalsIgnoreCase(sha256(out))) {
                    out.delete();
                    return null;
                }
            }
            return out;
        } catch (Exception e) {
            out.delete();
            return null;
        } finally {
            try { if (in != null) in.close(); } catch (Exception ignored) {}
            try { if (fos != null) fos.close(); } catch (Exception ignored) {}
        }
    }

    private String sha256(File file) {
        java.io.FileInputStream in = null;
        try {
            java.security.MessageDigest md = java.security.MessageDigest.getInstance("SHA-256");
            in = new java.io.FileInputStream(file);
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) md.update(buf, 0, n);
            StringBuilder sb = new StringBuilder();
            for (byte b : md.digest()) sb.append(String.format("%02x", b & 0xff));
            return sb.toString();
        } catch (Exception e) {
            return "";
        } finally {
            try { if (in != null) in.close(); } catch (Exception ignored) {}
        }
    }

    private int currentVersionCode() {
        try {
            return act.getPackageManager().getPackageInfo(act.getPackageName(), 0).versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    private String currentVersionName() {
        try {
            return act.getPackageManager().getPackageInfo(act.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "2.1.23";
        }
    }

    @Override
    public void onShow() {
        if (hoyolabSub != null) {
            Community.reload(act);
            hoyolabSub.setText(Community.statusLabel());
        }
        if (Prefs.loggedIn()) {
            if (user != null && !user.uid.equals(Prefs.get("uid", ""))) user = null;
            load();
        }
        else if (user != null) {
            user = null;
            renderGuest();
        }
    }
}
