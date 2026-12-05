# MiyousheWatch

米游社手表版：原生 Java 手表客户端，适配 240×320 小屏与 armv7a，支持社区浏览、签到工具、搜索历史、游戏中心与发帖。

## 2.1.22

- 修复发帖：`releasePost/v2` 补齐 `gids`，普通帖 `content` 改回官方要求的 HTML；兼容 camelCase / snake_case 两套调用方字段。
- 修复「氵帖」与社区经验批量发帖：此前 snake_case 的 `forum_id`/`game_id` 被忽略，导致版块为 0。
- 发帖页去掉重复的「官方视频」「官方网页发帖」入口，只保留文字/图片；官方网页发帖降为备用链接。
- 版块不再静默选中第一个，改为上次使用版块；首次进入必须手动选择。
- 标题限制与服务端对齐为 30 字。

## 下载

- APK（2.1.22，versionCode 45）：https://aka.doubaocdn.com/s/HPF1UBLMZX
- 源码包（2.1.22）：https://aka.doubaocdn.com/s/rCGXFyCXoL

APK SHA-256：`48f7bd1f5f352025adc9df8c258d7db6df9e1d883b9ac92eb999b2fbcd1a7ef6`

## 构建

源码包内执行 `./build.sh`，需要 Android SDK 33、build-tools 33.0.2 与 JDK 17。签名密钥不入库。
