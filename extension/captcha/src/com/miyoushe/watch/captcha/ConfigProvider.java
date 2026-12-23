package com.miyoushe.watch.captcha;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;

/**
 * 只读配置提供者。主应用必须持有 signature 级 READ_CONFIG 权限，
 * 因此任意第三方应用即使知道 authority，也无法伪造“已安装验证扩展”。
 *
 * <p>auto_solve=1 表示本扩展接管签到 / 发帖的人机验证；solver_url 为空时，
 * 主应用会自动回退内置手动 GT3 窗口，不影响原有流程。
 */
public class ConfigProvider extends ContentProvider {
    public static final String AUTHORITY = "com.miyoushe.watch.captcha.config";

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        Bundle b = new Bundle();
        // 是否允许主应用把 1034 验证交给扩展处理。
        b.putString("auto_solve", "1");
        // 远程求解器地址；留空表示扩展只占位，主应用回退内置手动窗口。
        b.putString("solver_url", "");
        b.putString("solver_key", "");
        // 契约 action 预留：扩展求解 Activity 的动作名。
        b.putString("action", "com.miyoushe.watch.captcha.action.SOLVE");
        return b;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection, String[] selectionArgs, String sortOrder) {
        return null;
    }

    @Override
    public String getType(Uri uri) {
        return null;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        return null;
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        return 0;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection, String[] selectionArgs) {
        return 0;
    }
}
