package com.miyoushe.watch.captcha;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 扩展包说明页：安装后由主应用在签到 / 发帖遇到人机验证时优先调用。 */
public class InfoActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(24, 24, 24, 24);

        TextView title = new TextView(this);
        title.setText("人机验证扩展包已安装");
        title.setTextSize(22);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView desc = new TextView(this);
        desc.setText("签到、发帖遇到人机验证时，主应用会优先尝试本扩展自动求解；\n扩展不可用或求解失败时，自动回退内置手动验证窗口。\n\n本扩展只提供验证求解能力，不含社区客户端代码，不能单独使用。");
        desc.setTextSize(14);
        desc.setGravity(Gravity.CENTER);
        desc.setPadding(0, 24, 0, 0);
        root.addView(desc);

        setContentView(root);
    }
}
