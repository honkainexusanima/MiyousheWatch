package com.miyoushe.watch;

/** 在线语言包清单：语言包不预置在 APK，按需从豆包或 GitHub 下载。 */
public final class LanguageCatalog {

    public static final class Item {
        public final String code;
        public final String name;
        public final String file;
        public final long size;
        public final String sha256;
        public final String doubaoUrl;
        public final String githubUrl;

        Item(String code, String name, String file, long size, String sha256, String doubaoUrl) {
            this.code = code;
            this.name = name;
            this.file = file;
            this.size = size;
            this.sha256 = sha256;
            this.doubaoUrl = doubaoUrl;
            this.githubUrl = "https://raw.githubusercontent.com/honkainexusanima/MiyousheWatch-update/main/language/" + file;
        }
    }

    public static final Item[] ITEMS = new Item[]{
            new Item("zh-TW", "繁體中文", "2.1.46/zh-TW.json", 97285L,
                    "3d0be1fb407c072654ff686715cc3d46f8a5fa6f78c7825dc6a5e8df2bb4da14",
                    "https://aka.doubaocdn.com/s/b943knLode"),
            new Item("en", "English", "2.1.46/en.json", 102393L,
                    "7f57406c558c7480fe44f51d803bd9284960255fdd503b82aacc54f69089239d",
                    "https://aka.doubaocdn.com/s/6KzFsgWa8D"),
            new Item("ja", "日本語", "2.1.46/ja.json", 123526L,
                    "d937eb8f82f2ac47c371a69725549c731bb8b1a37b273644b1322f42cbfddb6e",
                    "https://aka.doubaocdn.com/s/o5THOgYj5w"),
            new Item("ko", "한국어", "2.1.46/ko.json", 109976L,
                    "cedf7355827e175f409ee3b8b9dbcf3ef533a4bd407285bb379efb04e388f8b3",
                    "https://aka.doubaocdn.com/s/2AZUnw6Fc9")
    };

    public static Item byCode(String code) {
        for (Item item : ITEMS) if (item.code.equals(code)) return item;
        return null;
    }

    public static String sizeLabel(long bytes) {
        if (bytes >= 1024L * 1024L) {
            return String.format(java.util.Locale.CHINA, "%.1f MB", bytes / 1048576.0);
        }
        return String.format(java.util.Locale.CHINA, "%.0f KB", Math.max(1, bytes / 1024.0));
    }

    private LanguageCatalog() {}
}
