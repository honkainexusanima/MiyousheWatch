package com.miyoushe.watch;

import android.view.View;
import android.widget.LinearLayout;

/** 首页/论坛等页签基类：首次 build 创建，之后复用并触发 onShow 刷新。 */
public abstract class BaseTab {
    protected final MainActivity act;
    protected LinearLayout root;

    public BaseTab(MainActivity a) {
        this.act = a;
    }

    public View build() {
        if (root == null) {
            root = Ui.col(act);
            root.setBackgroundColor(Ui.BG);
            onCreate();
        } else {
            onShow();
        }
        return root;
    }

    protected abstract void onCreate();

    public void onShow() {
    }
}
