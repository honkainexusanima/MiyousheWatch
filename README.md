# MiyousheWatch

米游社手表版：原生 Java 手表客户端，适配 240×320 小屏与 armv7a，支持社区浏览、签到工具、搜索历史、游戏中心与发帖。

## 2.1.22 发帖修复

- `releasePost/v2` 补齐必填 `gids`；普通帖 `content` 必须是 HTML，不能传纯文本。
- 兼容 camelCase / snake_case 两套调用方字段，修复「氵帖」与社区经验批量发帖版块为 0 的问题。
- 发帖页去掉重复的「官方视频」「官方网页发帖」入口，只保留文字/图片；官方网页发帖降为备用链接。
- 版块不再静默选中第一个，改为上次使用版块；首次进入必须手动选择。标题限制 30 字。
- 实测 `releasePost/v2` 返回 `retcode=0` 并拿到 `post_id`，测试帖已删除。

## 下载

- APK（2.1.22 / versionCode 45）：https://aka.doubaocdn.com/s/HPF1UBLMZX
- 源码包（2.1.22）：https://aka.doubaocdn.com/s/yEvZVoi7yb

APK SHA-256：`48f7bd1f5f352025adc9df8c258d7db6df9e1d883b9ac92eb999b2fbcd1a7ef6`

## 构建

源码包内执行 `./build.sh`，需要 Android SDK 33、build-tools 33.0.2 与 JDK 17；`libs/zxing-core.jar` 缺失时脚本会从 Maven Central 自动下载。签名密钥不入库。
