package com.miyoushe.watch.hoyolab;

import android.app.Activity;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;

/** 扩展包说明页：安装后从这里返回主应用切换线路即可。 */
public class InfoActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setGravity(Gravity.CENTER);
        root.setPadding(24, 24, 24, 24);

        TextView title = new TextView(this);
        title.setText("HoYoLab 扩展包已安装");
        title.setTextSize(22);
        title.setGravity(Gravity.CENTER);
        root.addView(title);

        TextView desc = new TextView(this);
        desc.setText("返回「米游社手表版」→ 我的 → 设置 → HoYoLab 国际服，\n即可切换社区线路。\n\n本扩展只提供国际服接口配置，不含社区客户端代码，不能单独使用。");
        desc.setTextSize(14);
        desc.setGravity(Gravity.CENTER);
        desc.setPadding(0, 24, 0, 0);
        root.addView(desc);

        setContentView(root);
    }
}
