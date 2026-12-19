package com.miyoushe.watch;

import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;
import android.os.Environment;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStreamReader;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** 本地缓存与下载：帖子/评论文字、图片、视频、下载进度分类查看。 */
public class LocalTab extends BaseTab {
    private static final String[] FILTERS = {"全部", "视频", "图片", "帖子", "评论", "下载"};
    private static final int PAGE_SIZE = 80;

    private ScrollView scroll;
    private LinearLayout listBox;
    private LinearLayout chipRow;
    private TextView summary;
    private TextView cacheLine;
    private final List<TextView> chips = new ArrayList<>();
    private String filter = "全部";
    private int pageLimit = PAGE_SIZE;
    private boolean sortBySize;
    private final Runnable ticker = new Runnable() {
        @Override
        public void run() {
            if (root != null && root.isShown()) {
                if (DownloadStore.runningCount() > 0 || "下载".equals(filter)) {
                    renderList();
                }
                Ui.MAIN.postDelayed(this, 900);
            }
        }
    };

    public LocalTab(MainActivity a) {
        super(a);
    }

    @Override
    protected void onCreate() {
        root.setPadding(Ui.dp(act, 10), Ui.dp(act, 6), Ui.dp(act, 10), Ui.dp(act, 6));

        LinearLayout head = Ui.col(act);
        head.setBackground(Ui.round(Ui.CARD, 11, act));
        head.setPadding(Ui.dp(act, 10), Ui.dp(act, 8), Ui.dp(act, 10), Ui.dp(act, 8));
        summary = Ui.bold(act, "", 12, Ui.TEXT);
        head.addView(summary);
        TextView path = Ui.text(act, Saver.dir(act).getAbsolutePath(), 8, Ui.SUB);
        path.setTextIsSelectable(true);
        path.setPadding(0, Ui.dp(act, 3), 0, 0);
        head.addView(path);
        cacheLine = Ui.text(act, "", 8, Ui.ACCENT);
        cacheLine.setPadding(0, Ui.dp(act, 4), 0, 0);
        cacheLine.setOnClickListener(v -> {
            long freed = ImageLoader.clearDisk();
            updateCacheLine();
            Ui.toast(act, "图片缓存已清理 " + Saver.humanSize(freed));
        });
        head.addView(cacheLine);
        root.addView(head, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        HorizontalScrollView hs = new HorizontalScrollView(act);
        hs.setHorizontalScrollBarEnabled(false);
        chipRow = Ui.row(act);
        chipRow.setPadding(0, Ui.dp(act, 4), Ui.dp(act, 4), Ui.dp(act, 4));
        for (String f : FILTERS) {
            TextView chip = Ui.chip(act, f);
            chip.setTag(f);
            chip.setOnClickListener(v -> {
                filter = String.valueOf(v.getTag());
                pageLimit = PAGE_SIZE;
                updateChips();
                renderList();
            });
            chipRow.addView(chip);
            chips.add(chip);
        }
        hs.addView(chipRow);
        root.addView(hs, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(act, 42)));

        LinearLayout tools = Ui.row(act);
        TextView refresh = Ui.text(act, "刷新", 9, Ui.ACCENT);
        refresh.setGravity(Gravity.CENTER);
        refresh.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 8, act));
        refresh.setOnClickListener(v -> {
            pageLimit = PAGE_SIZE;
            updateCacheLine();
            renderList();
            Ui.toast(act, "已刷新");
        });
        tools.addView(refresh, Ui.lp(0, Ui.dp(act, 30), 1));
        final TextView sort = Ui.text(act, sortBySize ? "按大小" : "按时间", 9, Ui.SUB);
        sort.setGravity(Gravity.CENTER);
        sort.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 8, act));
        sort.setOnClickListener(v -> {
            sortBySize = !sortBySize;
            sort.setText(sortBySize ? "按大小" : "按时间");
            pageLimit = PAGE_SIZE;
            renderList();
        });
        LinearLayout.LayoutParams slp = Ui.lp(0, Ui.dp(act, 30), 1);
        slp.leftMargin = Ui.dp(act, 5);
        tools.addView(sort, slp);
        TextView clear = Ui.text(act, "清空下载记录", 9, Ui.SUB);
        clear.setGravity(Gravity.CENTER);
        clear.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 8, act));
        clear.setOnClickListener(v -> {
            DownloadStore.clearFinished();
            renderList();
            Ui.toast(act, "已清理完成/失败的下载记录");
        });
        LinearLayout.LayoutParams clp = Ui.lp(0, Ui.dp(act, 30), 1);
        clp.leftMargin = Ui.dp(act, 5);
        tools.addView(clear, clp);
        root.addView(tools, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(act, 34)));

        scroll = new ScrollView(act);
        listBox = Ui.col(act);
        listBox.setPadding(0, Ui.dp(act, 3), 0, Ui.dp(act, 10));
        scroll.addView(listBox);
        root.addView(scroll, Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1));
        updateChips();
        renderList();
    }

    @Override
    public void onShow() {
        if (root != null) {
            updateCacheLine();
            renderList();
            Ui.MAIN.removeCallbacks(ticker);
            Ui.MAIN.postDelayed(ticker, 900);
        }
    }

    private void updateCacheLine() {
        if (cacheLine == null) return;
        long bytes = ImageLoader.diskBytes();
        int count = ImageLoader.diskCount();
        cacheLine.setText("应用图片缓存 " + Saver.humanSize(bytes) + " · " + count
                + " 张 · 点击清理");
    }

    public void refreshNow() {
        renderList();
    }

    private void updateChips() {
        for (TextView chip : chips) {
            Ui.selectChip(chip, filter.equals(chip.getTag()), act);
        }
    }

    private void renderList() {
        if (listBox == null) return;
        int y = scroll == null ? 0 : scroll.getScrollY();
        listBox.removeAllViews();
        List<File> files = gatherFiles();
        List<File> shown = new ArrayList<>();
        for (File f : files) {
            if ("全部".equals(filter) || filter.equals(kind(f))) shown.add(f);
        }
        List<DownloadStore.Item> downloads = "下载".equals(filter)
                ? DownloadStore.recent() : new ArrayList<DownloadStore.Item>();
        int running = DownloadStore.runningCount();
        if ("下载".equals(filter)) {
            summary.setText("下载记录 · " + downloads.size() + " 项"
                    + (running > 0 ? " · 下载中 " + running : ""));
        } else {
            long total = 0;
            for (File f : shown) total += f.length();
            summary.setText("本地缓存与下载 · " + shown.size() + " 项 · " + Saver.humanSize(total)
                    + (shown.size() > pageLimit ? " · 已显示 " + pageLimit : "")
                    + (running > 0 ? " · 下载中 " + running : ""));
        }

        if ("下载".equals(filter)) {
            if (downloads.isEmpty()) {
                listBox.addView(hint("暂无下载任务。保存图片、视频或帖子附件后会显示在这里。"));
            } else {
                for (DownloadStore.Item it : downloads) listBox.addView(downloadCard(it));
            }
        } else {
            if (running > 0) {
                for (DownloadStore.Item it : DownloadStore.recent()) {
                    if (it.state == DownloadStore.RUNNING) listBox.addView(downloadCard(it));
                }
            }
            List<File> page = shown.size() > pageLimit
                    ? new ArrayList<>(shown.subList(0, pageLimit)) : shown;
            for (File f : page) listBox.addView(fileCard(f));
            if (shown.size() > pageLimit) {
                TextView more = Ui.text(act, "加载更多 · 剩余 " + (shown.size() - pageLimit) + " 项",
                        9, Ui.ACCENT);
                more.setGravity(Gravity.CENTER);
                more.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 8, act));
                more.setOnClickListener(v -> {
                    pageLimit += PAGE_SIZE;
                    renderList();
                });
                LinearLayout.LayoutParams mlp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                        Ui.dp(act, 34));
                mlp.topMargin = Ui.dp(act, 3);
                listBox.addView(more, mlp);
            }
            if (shown.isEmpty() && running == 0) {
                listBox.addView(hint("还没有保存内容。帖子详情的保存、图片查看页的保存都会出现在这里。"));
            }
        }
        if (scroll != null) {
            scroll.post(() -> scroll.scrollTo(0, Math.min(y, Math.max(0, scroll.getChildAt(0).getHeight()
                    - scroll.getHeight()))));
        }
    }

    private View hint(String text) {
        TextView t = Ui.text(act, text, 10, Ui.SUB);
        t.setGravity(Gravity.CENTER);
        t.setPadding(Ui.dp(act, 12), Ui.dp(act, 24), Ui.dp(act, 12), Ui.dp(act, 24));
        return t;
    }

    private View fileCard(File f) {
        LinearLayout card = Ui.col(act);
        card.setBackground(Ui.round(Ui.CARD, 10, act));
        card.setPadding(Ui.dp(act, 9), Ui.dp(act, 7), Ui.dp(act, 9), Ui.dp(act, 7));
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(act, 5);
        card.setLayoutParams(lp);

        LinearLayout top = Ui.row(act);
        TextView tag = Ui.bold(act, kind(f), 9, Ui.ACCENT);
        tag.setPadding(Ui.dp(act, 6), Ui.dp(act, 1), Ui.dp(act, 6), Ui.dp(act, 1));
        tag.setBackground(Ui.stroke(Ui.CARD2, Ui.LINE, 7, act));
        top.addView(tag, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT));
        TextView name = Ui.bold(act, Ui.ellipsis(f.getName(), 36), 11, Ui.TEXT);
        name.setPadding(Ui.dp(act, 7), 0, 0, 0);
        name.setSingleLine(true);
        top.addView(name, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        card.addView(top);

        String stamp = new SimpleDateFormat("MM-dd HH:mm", Locale.US)
                .format(new Date(f.lastModified()));
        TextView sub = Ui.text(act, Saver.humanSize(f.length()) + " · " + stamp, 8, Ui.SUB);
        sub.setPadding(0, Ui.dp(act, 2), 0, 0);
        card.addView(sub);

        card.setOnClickListener(v -> openFile(f));
        card.setOnLongClickListener(v -> {
            confirmDelete(f);
            return true;
        });
        return card;
    }

    private View downloadCard(DownloadStore.Item it) {
        LinearLayout card = Ui.col(act);
        card.setBackground(Ui.round(Ui.CARD, 10, act));
        card.setPadding(Ui.dp(act, 9), Ui.dp(act, 7), Ui.dp(act, 9), Ui.dp(act, 7));
        LinearLayout.LayoutParams lp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = Ui.dp(act, 5);
        card.setLayoutParams(lp);

        LinearLayout top = Ui.row(act);
        TextView name = Ui.bold(act, Ui.ellipsis(it.name, 34), 11, Ui.TEXT);
        name.setSingleLine(true);
        top.addView(name, Ui.lp(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        TextView state = Ui.text(act, it.state == DownloadStore.RUNNING ? "下载中"
                : (it.state == DownloadStore.DONE ? "已完成" : "失败"), 9,
                it.state == DownloadStore.FAILED ? Ui.RED : Ui.ACCENT);
        top.addView(state);
        card.addView(top);

        String sub = it.sizeText();
        if (it.state == DownloadStore.RUNNING && it.total > 0) sub += " · " + it.percent() + "%";
        if (it.state == DownloadStore.FAILED && !it.error.isEmpty()) sub += " · " + Ui.ellipsis(it.error, 24);
        TextView line = Ui.text(act, sub, 8, Ui.SUB);
        line.setPadding(0, Ui.dp(act, 2), 0, 0);
        card.addView(line);

        if (it.state == DownloadStore.RUNNING) {
            ProgressBar bar = new ProgressBar(act, null, android.R.attr.progressBarStyleHorizontal);
            bar.setMax(100);
            bar.setProgress(it.percent());
            bar.setIndeterminate(it.total <= 0);
            if (Build.VERSION.SDK_INT >= 21) {
                bar.setProgressTintList(android.content.res.ColorStateList.valueOf(Ui.ACCENT));
            }
            LinearLayout.LayoutParams blp = Ui.lp(LinearLayout.LayoutParams.MATCH_PARENT, Ui.dp(act, 12));
            blp.topMargin = Ui.dp(act, 5);
            card.addView(bar, blp);
        }

        card.setOnClickListener(v -> {
            if (it.state == DownloadStore.RUNNING) {
                Ui.toast(act, "正在下载：" + it.percent() + "%");
            } else if (it.state == DownloadStore.DONE && !it.path.isEmpty()) {
                File f = new File(it.path);
                if (f.isFile()) openFile(f);
                else Ui.toast(act, "文件已移动或删除");
            } else if (it.state == DownloadStore.FAILED) {
                Ui.toast(act, "下载失败：" + it.error);
            }
        });
        return card;
    }

    private void openFile(File f) {
        String kind = kind(f);
        if ("图片".equals(kind)) {
            Intent i = new Intent(act, ImageZoomActivity.class);
            i.putExtra("url", f.getAbsolutePath());
            act.startActivity(i);
        } else if ("视频".equals(kind)) {
            Intent i = new Intent(act, VideoActivity.class);
            i.putExtra("url", f.getAbsolutePath());
            i.putExtra("title", f.getName());
            act.startActivity(i);
        } else if ("帖子".equals(kind) || "评论".equals(kind)) {
            openText(f);
        } else {
            Ui.toast(act, f.getAbsolutePath());
        }
    }

    private void openText(File f) {
        try {
            BufferedReader r = new BufferedReader(new InputStreamReader(new FileInputStream(f), "UTF-8"));
            StringBuilder sb = new StringBuilder();
            String line;
            int n = 0;
            while ((line = r.readLine()) != null && n++ < 900) sb.append(line).append('\n');
            r.close();
            TextView tv = Ui.text(act, sb.toString(), 10, Ui.TEXT);
            tv.setTextIsSelectable(true);
            ScrollView sv = new ScrollView(act);
            sv.addView(tv);
            Lang.builder(act).setTitle(f.getName()).setView(sv)
                    .setPositiveButton("关闭", null).show();
        } catch (Exception e) {
            Ui.toast(act, "读取失败：" + e.getMessage());
        }
    }

    private void confirmDelete(File f) {
        Lang.builder(act)
                .setTitle("删除文件")
                .setMessage(f.getName() + "\n" + Saver.humanSize(f.length()))
                .setPositiveButton("删除", (d, w) -> {
                    Saver.delete(f);
                    renderList();
                    Ui.toast(act, "已删除");
                })
                .setNegativeButton("取消", null).show();
    }

    private List<File> gatherFiles() {
        List<File> out = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        List<File> dirs = new ArrayList<>();
        dirs.add(Saver.dir(act));
        dirs.add(new File(act.getFilesDir(), "videos"));
        File movies = act.getExternalFilesDir(Environment.DIRECTORY_MOVIES);
        if (movies != null) dirs.add(new File(movies, "MiyousheWatch"));
        for (File d : dirs) {
            File[] fs = d.listFiles();
            if (fs == null) continue;
            for (File f : fs) {
                if (!f.isFile()) continue;
                String p;
                try { p = f.getCanonicalPath(); } catch (Exception e) { p = f.getAbsolutePath(); }
                if (seen.add(p)) out.add(f);
            }
        }
        if (sortBySize) out.sort((a, b) -> Long.compare(b.length(), a.length()));
        else out.sort((a, b) -> Long.compare(b.lastModified(), a.lastModified()));
        return out;
    }

    private String kind(File f) {
        String n = f.getName().toLowerCase(Locale.US);
        if (n.matches(".*\\.(mp4|webm|mkv|mov|avi|m3u8)$")) return "视频";
        if (n.matches(".*\\.(jpg|jpeg|png|gif|webp|bmp)$")) return "图片";
        if (n.endsWith(".txt")) return n.startsWith("comment_") ? "评论" : "帖子";
        return "其他";
    }
}
