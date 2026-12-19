package com.miyoushe.watch;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.widget.RemoteViews;

/** 桌面小组件：账号状态 + 首页 / 论坛 / 发布 / 我的快捷入口。 */
public class WidgetProvider extends AppWidgetProvider {
    public static void refresh(Context c) {
        if (c == null) return;
        try {
            AppWidgetManager m = AppWidgetManager.getInstance(c);
            int[] ids = m.getAppWidgetIds(new ComponentName(c, WidgetProvider.class));
            for (int id : ids) m.updateAppWidget(id, build(c));
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onUpdate(Context c, AppWidgetManager m, int[] ids) {
        for (int id : ids) m.updateAppWidget(id, build(c));
    }

    private static RemoteViews build(Context c) {
        RemoteViews v = new RemoteViews(c.getPackageName(), R.layout.widget_main);
        v.setImageViewResource(R.id.widget_icon, IconSwitcher.iconRes());
        String nick = Prefs.loggedIn() ? Prefs.get("nickname", "旅行者") : "未登录 · 点击进入";
        v.setTextViewText(R.id.widget_nick, nick == null || nick.isEmpty() ? "旅行者" : nick);
        v.setOnClickPendingIntent(R.id.widget_header, tab(c, 0, 100));
        v.setOnClickPendingIntent(R.id.widget_icon, tab(c, 0, 101));
        v.setOnClickPendingIntent(R.id.widget_home, tab(c, 0, 0));
        v.setOnClickPendingIntent(R.id.widget_forum, tab(c, 1, 1));
        v.setOnClickPendingIntent(R.id.widget_compose, tab(c, 4, 4));
        v.setOnClickPendingIntent(R.id.widget_me, tab(c, 5, 5));
        return v;
    }

    private static PendingIntent tab(Context c, int tab, int request) {
        Intent i = new Intent(c, MainActivity.class);
        i.putExtra("widget_tab", tab);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getActivity(c, request, i, flags);
    }
}
