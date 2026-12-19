package com.miyoushe.watch;

import android.app.Activity;
import android.app.Dialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

public class MainActivity extends Activity {
    public static final int REQ_IMAGE = 1001;

    private FrameLayout content;
    private LinearLayout topBar;
    private LinearLayout searchWrap;
    private TextView searchHint;
    private ImageView checkInIcon;
    private TextView pageTitle;
    private final BaseTab[] tabs = new BaseTab[7];
    private int current = 0;
    public ComposeTab composeTab;

    /** 导航图标全部取自米游社资源包：首页 / 论坛 / 发现 / 消息 / 发布 / 我的 / 本地。 */
    private static final int[] NAV_ICON = {
            R.drawable.ic_nav_home, R.drawable.ic_nav_forum, R.drawable.ic_search, R.drawable.ic_nav_msg,
            R.drawable.ic_nav_post, R.drawable.ic_nav_me, R.drawable.ic_nav_local};
    private static final String[] NAV_LABEL = {"首页", "论坛", "发现", "消息", "发布", "我的", "本地"};
    /** 「消息」在导航九宫格里的下标，未读数角标挂这一格。 */
    private static final int NAV_MSG = 3;
    private int unreadTotal = -1;
    private TextView msgBadge;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION | View.SYSTEM_UI_FLAG_FULLSCREEN
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
        }

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        topBar = buildTopBar();
        root.addView(topBar, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 46)));
        content = new FrameLayout(this);
        root.addView(content, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        setContentView(root);
        showTab(0);
        handleWidgetTab(getIntent());
        refreshUnread();
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent.getBooleanExtra("restart_language", false)) { recreate(); return; }
        handleWidgetTab(intent);
    }

    private void handleWidgetTab(Intent intent) {
        if (intent == null) return;
        int tab = intent.getIntExtra("widget_tab", -1);
        if (tab >= 0 && tab < tabs.length) showTab(tab);
    }

    /** 顶部常驻搜索框 + 折叠菜单按钮；「我的」页隐藏，沿用账号标题栏。 */
    private LinearLayout buildTopBar() {
        LinearLayout bar = Ui.row(this);
        bar.setPadding(Ui.dp(this, 8), Ui.dp(this, 5), Ui.dp(this, 8), Ui.dp(this, 5));
        bar.setBackgroundColor(Ui.BG);

        LinearLayout search = Ui.row(this);
        search.setGravity(Gravity.CENTER_VERTICAL);
        search.setPadding(Ui.dp(this, 9), 0, Ui.dp(this, 9), 0);
        search.setBackground(Ui.stroke(Ui.CARD, Ui.LINE, 14, this));
        ImageView icon = Icons.view(this, R.drawable.ic_search, 12, Ui.ACCENT);
        search.addView(icon, Ui.lp(Ui.dp(this, 22), Ui.dp(this, 32)));
        searchHint = Ui.text(this, "搜索帖子 / 话题 / 用户", 11, Ui.SUB);
        searchHint.setSingleLine(true);
        search.addView(searchHint, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        search.setOnClickListener(v -> openSearch("post"));
        searchWrap = search;
        bar.addView(search, Ui.lp(0, Ui.dp(this, 36), 1));

        checkInIcon = Icons.view(this, R.drawable.ic_check, 15, 0);
        checkInIcon.setPadding(Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8), Ui.dp(this, 8));
        checkInIcon.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 12, this));
        checkInIcon.setOnClickListener(v -> openCheckIn());
        LinearLayout.LayoutParams clp = Ui.lp(Ui.dp(this, 34), Ui.dp(this, 36));
        clp.leftMargin = Ui.dp(this, 6);
        bar.addView(checkInIcon, clp);

        pageTitle = Ui.bold(this, "我的", 16, Ui.TEXT);
        pageTitle.setVisibility(View.GONE);
        pageTitle.setPadding(Ui.dp(this, 4), 0, 0, 0);
        bar.addView(pageTitle, Ui.lp(0, Ui.dp(this, 36), 1));

        ImageView menu = Icons.view(this, R.drawable.ic_more, 13, Ui.TEXT);
        menu.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 12, this));
        menu.setOnClickListener(v -> showNavSheet());
        LinearLayout.LayoutParams mlp = Ui.lp(Ui.dp(this, 38), Ui.dp(this, 36));
        mlp.leftMargin = Ui.dp(this, 6);
        bar.addView(menu, mlp);
        return bar;
    }

    /** 拉一次未读消息总数，用于导航里「消息」图标的角标。 */
    private void refreshUnread() {
        if (!Prefs.loggedIn()) {
            unreadTotal = 0;
            applyBadge();
            return;
        }
        Ui.bg(() -> {
            int total = -1;
            try {
                java.util.Map<String, Integer> m = Api.unreadCounts();
                total = 0;
                for (Integer v : m.values()) if (v != null) total += v;
            } catch (Exception ignored) {
            }
            final int sum = total;
            Ui.ui(() -> {
                unreadTotal = sum;
                applyBadge();
            });
        });
    }

    private void applyBadge() {
        if (msgBadge == null) return;
        int n = unreadTotal;
        if (n <= 0) {
            msgBadge.setVisibility(View.GONE);
            return;
        }
        msgBadge.setVisibility(View.VISIBLE);
        msgBadge.setText(n > 99 ? "99+" : String.valueOf(n));
    }

    /** 折叠导航：6 个页签 + 当前页动作，替代底部图标条。 */
    private void showNavSheet() {
        Dialog dialog = new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout sheet = Ui.col(this);
        sheet.setBackground(Ui.round(Ui.CARD, 16, this));
        sheet.setPadding(Ui.dp(this, 9), Ui.dp(this, 8), Ui.dp(this, 9), Ui.dp(this, 9));

        TextView title = Ui.bold(this, "导航", 13, Ui.TEXT);
        sheet.addView(title);
        TextView sub = Ui.text(this, "选择页面，当前页动作在下方", 9, Ui.SUB);
        sub.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 6));
        sheet.addView(sub);

        LinearLayout grid = Ui.col(this);
        for (int row = 0; row < 3; row++) {
            LinearLayout line = Ui.row(this);
            for (int col = 0; col < 3; col++) {
                final int idx = row * 3 + col;
                if (idx >= NAV_LABEL.length) {
                    LinearLayout.LayoutParams slp = Ui.lp(0, Ui.dp(this, 48), 1);
                    slp.rightMargin = col == 2 ? 0 : Ui.dp(this, 5);
                    slp.bottomMargin = Ui.dp(this, 5);
                    line.addView(new View(this), slp);
                    continue;
                }
                LinearLayout tile = Ui.col(this);
                tile.setGravity(Gravity.CENTER);
                tile.setPadding(0, Ui.dp(this, 2), 0, Ui.dp(this, 2));
                tile.setBackground(Ui.stroke(idx == current ? Ui.ACCENT : Ui.CARD2,
                        idx == current ? Ui.ACCENT : Ui.LINE, 10, this));
                ImageView ti = Icons.view(this, NAV_ICON[idx], 14,
                        idx == current ? Color.WHITE : Ui.SUB);
                tile.addView(ti, Ui.lp(Ui.dp(this, 20), Ui.dp(this, 20)));
                TextView tl = Ui.text(this, NAV_LABEL[idx], 8, idx == current ? Color.WHITE : Ui.TEXT);
                tl.setGravity(Gravity.CENTER);
                tile.addView(tl);
                tile.setOnClickListener(v -> {
                    dialog.dismiss();
                    showTab(idx);
                });
                FrameLayout holder = new FrameLayout(this);
                holder.addView(tile, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
                if (idx == NAV_MSG) {
                    msgBadge = Ui.bold(this, "", 7, Color.WHITE);
                    msgBadge.setGravity(Gravity.CENTER);
                    msgBadge.setBackground(Ui.round(0xFFFF5B5B, 7, this));
                    msgBadge.setPadding(Ui.dp(this, 3), 0, Ui.dp(this, 3), 0);
                    FrameLayout.LayoutParams blp = new FrameLayout.LayoutParams(
                            FrameLayout.LayoutParams.WRAP_CONTENT, Ui.dp(this, 12));
                    blp.gravity = Gravity.TOP | Gravity.END;
                    blp.topMargin = Ui.dp(this, 1);
                    blp.rightMargin = Ui.dp(this, 2);
                    holder.addView(msgBadge, blp);
                    applyBadge();
                }
                LinearLayout.LayoutParams tlp = Ui.lp(0, Ui.dp(this, 48), 1);
                tlp.rightMargin = col == 2 ? 0 : Ui.dp(this, 5);
                tlp.bottomMargin = Ui.dp(this, 5);
                line.addView(holder, tlp);
            }
            grid.addView(line);
        }
        sheet.addView(grid);

        refreshUnread();

        String action = currentActionLabel();
        if (action != null) {
            TextView doAction = Ui.text(this, action, 11, Ui.ACCENT);
            doAction.setGravity(Gravity.CENTER);
            doAction.setPadding(0, Ui.dp(this, 8), 0, Ui.dp(this, 8));
            doAction.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 10, this));
            doAction.setOnClickListener(v -> {
                dialog.dismiss();
                runCurrentAction();
            });
            LinearLayout.LayoutParams alp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 34));
            alp.topMargin = Ui.dp(this, 2);
            sheet.addView(doAction, alp);
        }

        dialog.setContentView(sheet);
        dialog.show();
        Window win = dialog.getWindow();
        if (win != null) {
            win.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            win.setGravity(Gravity.BOTTOM);
            win.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT);
            win.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            WindowManager.LayoutParams lp = win.getAttributes();
            lp.dimAmount = 0.55f;
            win.setAttributes(lp);
        }
    }

    private String currentActionLabel() {
        if (current == 0) return "刷新首页";
        if (current == 1) return "游戏排序";
        if (current == 3) return "全部标为已读";
        if (current == 4) return null;
        if (current == 5) return "账号管理";
        if (current == 6) return "刷新本地列表";
        return null;
    }

    private void runCurrentAction() {
        if (current == 0 && tabs[0] instanceof HomeTab) ((HomeTab) tabs[0]).refreshNow();
        else if (current == 1 && tabs[1] instanceof ForumTab) ((ForumTab) tabs[1]).showOrderDialog();
        else if (current == 3 && tabs[3] instanceof MessageTab) ((MessageTab) tabs[3]).markAllRead();
        else if (current == 4 && tabs[4] instanceof ComposeTab) ((ComposeTab) tabs[4]).openOfficialPublishNow();
        else if (current == 5 && tabs[5] instanceof MeTab) ((MeTab) tabs[5]).showAccountDialog();
        else if (current == 6 && tabs[6] instanceof LocalTab) ((LocalTab) tabs[6]).refreshNow();
    }

    public void showTab(int index) {
        current = index;
        topBar.setVisibility(View.VISIBLE);
        searchWrap.setVisibility(index >= 5 ? View.GONE : View.VISIBLE);
        if (checkInIcon != null) checkInIcon.setVisibility(index >= 5 ? View.GONE : View.VISIBLE);
        pageTitle.setVisibility(index >= 5 ? View.VISIBLE : View.GONE);
        if (index >= 5) pageTitle.setText(index == 6 ? "本地缓存与下载" : "我的");
        if (searchHint != null) searchHint.setText(NAV_LABEL[index] + " · 搜索");
        content.removeAllViews();
        if (tabs[index] == null) {
            switch (index) {
                case 0: tabs[index] = new HomeTab(this); break;
                case 1: tabs[index] = new ForumTab(this); break;
                case 2: tabs[index] = new DiscoverTab(this); break;
                case 3: tabs[index] = new MessageTab(this); break;
                case 4:
                    composeTab = new ComposeTab(this);
                    tabs[index] = composeTab;
                    break;
                case 5: tabs[index] = new MeTab(this); break;
                case 6: tabs[index] = new LocalTab(this); break;
            }
        }
        content.addView(tabs[index].build(), new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
    }

    @Override
    protected void onResume() {
        super.onResume();
        Auth.setVenus(false);
        if (tabs[current] != null) tabs[current].onShow();
        WidgetProvider.refresh(this);
    }

    @Override
    public void onBackPressed() {
        if (current != 0) {
            showTab(0);
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_IMAGE && resultCode == RESULT_OK && data != null && composeTab != null) {
            Uri uri = data.getData();
            if (uri != null) composeTab.onImagePicked(uri);
        }
    }

    public void openPost(String postId) {
        Intent i = new Intent(this, PostDetailActivity.class);
        i.putExtra("post_id", postId);
        startActivity(i);
    }

    public void openUser(String uid, String name) {
        openUserTab(uid, name, 0);
    }

    public void openUserTab(String uid, String name, int tab) {
        Intent i = new Intent(this, UserActivity.class);
        i.putExtra("uid", uid);
        i.putExtra("name", name);
        i.putExtra("tab", tab);
        startActivity(i);
    }

    public void openSearch(String type) {
        Intent i = new Intent(this, SearchActivity.class);
        i.putExtra("type", type);
        startActivity(i);
    }

    public void openTopic(String id, String name) {
        Intent i = new Intent(this, TopicActivity.class);
        i.putExtra("topic_id", id);
        i.putExtra("name", name);
        startActivity(i);
    }

    public void openCollection(String id, String name) {
        Intent i = new Intent(this, CollectionActivity.class);
        i.putExtra("collection_id", id);
        i.putExtra("name", name);
        startActivity(i);
    }

    public void openCloudSign() {
        startActivity(new Intent(this, CloudSignActivity.class));
    }

    public void openLogin() {
        if (Community.enabled()) {
            Ui.toast(this, "HoYoLab 请导入国际服 Cookie（ltoken_v2 / ltuid_v2）");
            startActivity(new Intent(this, CookieActivity.class));
            return;
        }
        startActivity(new Intent(this, LoginActivity.class));
    }

    public void openWeb(String url, String title) {
        WebLinks.confirm(this, url, () -> openWebNow(url, title));
    }

    private void openWebNow(String url, String title) {
        Intent i = new Intent(this, WebActivity.class);
        i.putExtra("url", url);
        i.putExtra("title", title);
        i.putExtra("confirmed", true);
        startActivity(i);
    }

    public void openGacha() {
        startActivity(new Intent(this, GachaActivity.class));
    }

    /** 签到工具独立入口：签到 / 抽卡 / 云游戏 + 登录与多账号。 */
    public void openVenus() {
        startActivity(new Intent(this, VenusActivity.class));
    }

    /** 搜索框旁的统一签到入口：Venus + 社区经验方案。 */
    public void openCheckIn() {
        if (!VenusAuth.loggedIn()) {
            startActivity(new Intent(this, VenusLoginActivity.class));
            return;
        }
        startActivity(new Intent(this, CheckInPlanActivity.class));
    }

    public void openRoles() {
        startActivity(new Intent(this, RoleActivity.class));
    }
}
