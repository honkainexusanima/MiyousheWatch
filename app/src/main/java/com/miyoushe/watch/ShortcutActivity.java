package com.miyoushe.watch;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** 自定义桌面快捷方式的入口，始终启用，避免图标 alias 切换后快捷方式失效。 */
public class ShortcutActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
