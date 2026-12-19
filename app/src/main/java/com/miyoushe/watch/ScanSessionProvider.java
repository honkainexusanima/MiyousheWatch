package com.miyoushe.watch;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.database.MatrixCursor;
import android.net.Uri;

/**
 * 扫码登录扩展包的只读会话入口。
 * 使用 signature 级权限，只有同一签名证书安装的扩展包能读取；
 * 不返回 stoken，只返回当前主账号 Cookie 与请求所需的公开参数。
 */
public class ScanSessionProvider extends ContentProvider {
    public static final String AUTHORITY = "com.miyoushe.watch.session";
    public static final String PERMISSION = "com.miyoushe.watch.READ_SESSION";

    private static final String[] COLUMNS = {
            "cookie", "uid", "nickname", "app_version", "app_id",
            "package_name", "device_id", "device_fp", "salt4x", "ua"
    };

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
                        String[] selectionArgs, String sortOrder) {
        MatrixCursor c = new MatrixCursor(COLUMNS);
        String cookie = Prefs.cookie();
        c.addRow(new Object[]{
                cookie,
                Prefs.get("uid", ""),
                Prefs.get("nickname", ""),
                Http.CN_APP_VERSION,
                Http.CN_APP_ID,
                Http.CN_PACKAGE,
                Http.deviceId(),
                Http.fp(),
                Http.CN_SALT_4X,
                Http.ua()
        });
        return c;
    }

    @Override
    public String getType(Uri uri) {
        return "vnd.android.cursor.item/vnd.miyoushe.watch.session";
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
