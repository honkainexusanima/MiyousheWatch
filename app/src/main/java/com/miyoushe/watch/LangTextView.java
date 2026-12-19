package com.miyoushe.watch;

import android.content.Context;
import android.widget.TextView;

/** 所有 Ui.text 生成的文本在 setText 时自动查语言包，动态刷新也能翻译。 */
public class LangTextView extends TextView {
    public LangTextView(Context c) { super(c); }

    @Override
    public void setText(CharSequence text, BufferType type) {
        super.setText(Lang.tr(text), type);
    }
}
