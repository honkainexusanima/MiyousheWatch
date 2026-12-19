package com.miyoushe.watch;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.ShortcutInfo;
import android.content.pm.ShortcutManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.Icon;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputFilter;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.util.Collections;

/** 导入图片 + 自定义文字，创建带自定义图标和名称的桌面快捷方式。 */
public class CustomIconActivity extends Activity {
    private static final int REQ_PICK = 2001;
    private static final String SHORTCUT_ID = "mys_custom_icon";
    private static final int SIZE = 256;

    private ImageView preview;
    private EditText name;
    private TextView status;
    private Bitmap icon;
    private File iconFile;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().setFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN,
                android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
        iconFile = new File(getFilesDir(), "custom_icon.png");

        LinearLayout root = Ui.col(this);
        root.setBackgroundColor(Ui.BG);
        root.addView(Widgets.topBar(this, "自定义桌面图标", "关闭", v -> finish()));

        ScrollView scroll = new ScrollView(this);
        scroll.setVerticalScrollBarEnabled(false);
        LinearLayout content = Ui.col(this);
        content.setPadding(Ui.dp(this, 10), 0, Ui.dp(this, 10), Ui.dp(this, 14));
        scroll.addView(content);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));

        preview = new ImageView(this);
        preview.setScaleType(ImageView.ScaleType.CENTER_CROP);
        preview.setBackground(Ui.round(Ui.CARD, 14, this));
        LinearLayout.LayoutParams plp = Ui.lp(Ui.dp(this, 100), Ui.dp(this, 100));
        plp.gravity = Gravity.CENTER_HORIZONTAL;
        plp.topMargin = Ui.dp(this, 8);
        content.addView(preview, plp);

        TextView hint = Ui.text(this, "图标和桌面文字都可以自定义；图片会自动裁成方形。", 10, Ui.SUB);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(0, Ui.dp(this, 6), 0, Ui.dp(this, 8));
        content.addView(hint);

        name = new EditText(this);
        name.setHint("桌面图标下的文字");
        Ui.textSize(name, 12);
        name.setTextColor(Ui.TEXT);
        name.setHintTextColor(Ui.SUB);
        name.setSingleLine(true);
        name.setFilters(new InputFilter[]{new InputFilter.LengthFilter(16)});
        name.setPadding(Ui.dp(this, 10), Ui.dp(this, 2), Ui.dp(this, 10), Ui.dp(this, 2));
        name.setBackground(Ui.stroke(Ui.CARD, Ui.LINE, 10, this));
        content.addView(name, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 42)));

        name.setText(Prefs.get("custom_icon_name", getString(R.string.app_name)));

        View pick = Widgets.bigButton(this, "从相册导入图片", Ui.ACCENT, v -> pickImage());
        LinearLayout.LayoutParams pickLp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 40));
        pickLp.topMargin = Ui.dp(this, 9);
        content.addView(pick, pickLp);

        View create = Widgets.bigButton(this, "创建桌面图标", Ui.ACCENT, v -> createShortcut());
        LinearLayout.LayoutParams createLp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(this, 42));
        createLp.topMargin = Ui.dp(this, 8);
        content.addView(create, createLp);

        status = Ui.text(this, "", 10, Ui.SUB);
        status.setGravity(Gravity.CENTER);
        status.setPadding(0, Ui.dp(this, 6), 0, 0);
        content.addView(status);

        content.addView(Ui.text(this,
                "说明：Android 不允许第三方应用在运行时直接改已安装应用的名称，"
                        + "所以这里创建带自定义图标和文字的桌面快捷方式。"
                        + "如果桌面不支持，会提示创建失败。", 9, Ui.SUB));

        if (iconFile.exists()) {
            icon = BitmapFactory.decodeFile(iconFile.getAbsolutePath());
            preview.setImageBitmap(icon);
        } else {
            preview.setImageResource(R.drawable.ic_default);
        }

        setContentView(root);
        if (Build.VERSION.SDK_INT >= 19) {
            getWindow().getDecorView().setSystemUiVisibility(
                    View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
        }
    }

    private void pickImage() {
        Intent i = new Intent(Intent.ACTION_GET_CONTENT);
        i.setType("image/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        try {
            startActivityForResult(Intent.createChooser(i, "选择桌面图标"), REQ_PICK);
        } catch (Exception e) {
            Ui.toast(this, "没有找到图库应用");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        super.onActivityResult(req, res, data);
        if (req != REQ_PICK || res != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            icon = loadSquare(uri);
            saveIcon(icon);
            preview.setImageBitmap(icon);
            status.setText("图片已导入，可修改文字后创建");
            status.setTextColor(Ui.GREEN);
        } catch (Exception e) {
            status.setText("导入失败：" + e.getMessage());
            status.setTextColor(Ui.RED);
        }
    }

    private Bitmap loadSquare(Uri uri) throws Exception {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        InputStream in = getContentResolver().openInputStream(uri);
        BitmapFactory.decodeStream(in, null, bounds);
        if (in != null) in.close();
        int sample = bounds.outWidth <= 0 || bounds.outHeight <= 0 ? 4 : 1;
        while (bounds.outWidth > 0 && bounds.outHeight > 0
                && (bounds.outWidth / sample > 512 || bounds.outHeight / sample > 512)) sample *= 2;

        BitmapFactory.Options o = new BitmapFactory.Options();
        o.inSampleSize = sample;
        o.inPreferredConfig = Bitmap.Config.ARGB_8888;
        in = getContentResolver().openInputStream(uri);
        Bitmap src = BitmapFactory.decodeStream(in, null, o);
        if (in != null) in.close();
        if (src == null) throw new Exception("无法解码图片");

        int side = Math.min(src.getWidth(), src.getHeight());
        Bitmap cropped = Bitmap.createBitmap(src, (src.getWidth() - side) / 2,
                (src.getHeight() - side) / 2, side, side);
        Bitmap out = Bitmap.createScaledBitmap(cropped, SIZE, SIZE, true);
        if (cropped != src) cropped.recycle();
        return out;
    }

    private void saveIcon(Bitmap bmp) throws Exception {
        FileOutputStream fos = new FileOutputStream(iconFile);
        bmp.compress(Bitmap.CompressFormat.PNG, 100, fos);
        fos.close();
        Prefs.set("custom_icon_path", iconFile.getAbsolutePath());
    }

    private void createShortcut() {
        if (icon == null && iconFile.exists()) icon = BitmapFactory.decodeFile(iconFile.getAbsolutePath());
        if (icon == null) {
            status.setText("请先导入一张图片");
            status.setTextColor(Ui.RED);
            return;
        }
        String label = name.getText().toString().trim();
        if (label.isEmpty()) {
            status.setText("请填写桌面图标下的文字");
            status.setTextColor(Ui.RED);
            return;
        }
        try {
            saveIcon(icon);
        } catch (Exception ignored) {
        }
        Prefs.set("custom_icon_name", label);

        Intent launch = new Intent(Intent.ACTION_MAIN);
        launch.setClassName(this, ShortcutActivity.class.getName());
        launch.addCategory(Intent.CATEGORY_LAUNCHER);

        if (Build.VERSION.SDK_INT >= 26) {
            try {
                ShortcutManager sm = (ShortcutManager) getSystemService(SHORTCUT_SERVICE);
                if (sm != null && sm.isRequestPinShortcutSupported()) {
                    ShortcutInfo info = new ShortcutInfo.Builder(this, SHORTCUT_ID)
                            .setShortLabel(label)
                            .setLongLabel(label)
                            .setIcon(Icon.createWithBitmap(icon))
                            .setIntent(launch)
                            .build();
                    for (ShortcutInfo s : sm.getPinnedShortcuts()) {
                        if (SHORTCUT_ID.equals(s.getId())) {
                            sm.updateShortcuts(Collections.singletonList(info));
                            status.setText("桌面图标已更新");
                            status.setTextColor(Ui.GREEN);
                            return;
                        }
                    }
                    boolean requested = sm.requestPinShortcut(info, null);
                    status.setText(requested ? "已请求创建，请在桌面确认" : "当前桌面不支持固定快捷方式");
                    status.setTextColor(requested ? Ui.GREEN : Ui.RED);
                    return;
                }
            } catch (Exception ignored) {
            }
        }
        legacyShortcut(label, launch);
    }

    private void legacyShortcut(String label, Intent launch) {
        try {
            Intent shortcut = new Intent("com.android.launcher.action.INSTALL_SHORTCUT");
            shortcut.putExtra(Intent.EXTRA_SHORTCUT_INTENT, launch);
            shortcut.putExtra(Intent.EXTRA_SHORTCUT_NAME, label);
            shortcut.putExtra(Intent.EXTRA_SHORTCUT_ICON, icon);
            shortcut.putExtra("duplicate", false);
            sendBroadcast(shortcut);
            status.setText("已发送创建请求；若桌面没有出现，请换支持快捷方式的桌面");
            status.setTextColor(Ui.SUB);
        } catch (Exception e) {
            status.setText("创建失败：" + e.getMessage());
            status.setTextColor(Ui.RED);
        }
    }
}
