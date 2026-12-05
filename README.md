# MiyousheWatch

米游社手表版：原生 Java 手表客户端，适配 240×320 小屏与 armv7a，支持社区浏览、签到工具、搜索历史、游戏中心与发帖。

## 2.1.23 关于页检查更新

- 「我的 → 关于米游社手表版」新增「检查更新」按钮，通过 GitHub 公开 `update.json` 读取最新版本。
- 有新版本时显示版本号与「新功能」说明，点「下载安装包」走豆包下载直链，下载完成后自动调起系统安装器。
- 更新清单仓库：`Winnie8964/MiyousheWatch-update`，只放版本号、豆包直链、SHA-256 和更新说明。
- 关于页版本号改为从 `PackageManager` 读取，不再硬编码。
- 保留 2.1.22 的 `gids` / HTML content / snake_case 发帖修复。

## 下载

- APK（2.1.23 / versionCode 46）：https://aka.doubaocdn.com/s/q08G2UOUSn
- 源码包（2.1.23）：https://aka.doubaocdn.com/s/gnSUpiOlk9

APK SHA-256：`f79c27006f264c7b081a3274f0cd0cc66bd7936d46eb2773c57cfb6777bab02c`

## 构建

源码包内执行 `./build.sh`，需要 Android SDK 33、build-tools 33.0.2 与 JDK 17；`libs/zxing-core.jar` 缺失时脚本会从 Maven Central 自动下载。签名密钥不入库。
