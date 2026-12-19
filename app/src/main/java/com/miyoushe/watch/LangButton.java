package com.miyoushe.watch;

import android.content.Context;
import android.widget.Button;

/** Button 的 setText 同样经过语言包。 */
public class LangButton extends Button {
    public LangButton(Context c) { super(c); }

    @Override
    public void setText(CharSequence text, BufferType type) {
        super.setText(Lang.tr(text), type);
    }
}
