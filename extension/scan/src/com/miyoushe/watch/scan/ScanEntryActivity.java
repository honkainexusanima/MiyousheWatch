package com.miyoushe.watch.scan;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;

/** 桌面/主应用入口，只负责打开扫码页。 */
public class ScanEntryActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        startActivity(new Intent(this, ScanLoginActivity.class));
        finish();
    }
}
