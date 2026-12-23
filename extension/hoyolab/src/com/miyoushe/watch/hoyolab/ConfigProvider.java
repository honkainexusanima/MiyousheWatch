package com.miyoushe.watch.hoyolab;

import android.content.ContentProvider;
import android.content.ContentValues;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;

/**
 * 只读配置提供者。主应用必须持有 signature 级 READ_CONFIG 权限，
 * 因此任意第三方应用即使知道 authority，也无法伪造“已安装 HoYoLab 扩展”。
 */
public class ConfigProvider extends ContentProvider {
    public static final String AUTHORITY = "com.miyoushe.watch.hoyolab.config";

    @Override
    public boolean onCreate() {
        return true;
    }

    @Override
    public Bundle call(String method, String arg, Bundle extras) {
        Bundle b = new Bundle();
        // 国际服社区接口统一挂在 /community 前缀下；记录卡/战绩接口仍在根路径，由 record 字段单独提供。
        b.putString("bbs", "https://bbs-api-os.hoyolab.com/community");
        b.putString("bbs_static", "https://bbs-api-os-static.hoyolab.com");
        b.putString("takumi", "https://api-account-os.hoyolab.com");
        b.putString("game", "https://sg-public-api.hoyolab.com");
        b.putString("binding", "https://api-account-os.hoyolab.com");
        b.putString("record", "https://bbs-api-os.hoyolab.com");
        b.putString("upload", "https://upload-os-bbs.hoyolab.com");
        b.putString("web", "https://www.hoyolab.com");
        b.putString("user_web", "https://www.hoyolab.com/accountCenter");
        b.putString("act", "https://act.hoyolab.com");
        b.putString("webstatic", "https://webstatic-sea.hoyolab.com");
        b.putString("cookie_domain", ".hoyolab.com");
        b.putString("app_version", "2.119.2");
        b.putString("app_id", "bll8iq97cem8");
        b.putString("package", "com.mihoyo.hoyolab");
        b.putString("ua_prefix", "HoYoLAB");
        b.putString("origin", "https://www.hoyolab.com");
        b.putString("salt_6x", "6s25p5ox5y14umn1p61aqyyvbvvl3lrt");
        b.putString("salt_4x", "6s25p5ox5y14umn1p61aqyyvbvvl3lrt");
        b.putString("k2", "6s25p5ox5y14umn1p61aqyyvbvvl3lrt");
        b.putString("lk2", "6s25p5ox5y14umn1p61aqyyvbvvl3lrt");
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
