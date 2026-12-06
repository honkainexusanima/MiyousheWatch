# 米游社手表版（MiyousheWatch）

面向小屏、低配置 Android 手表的第三方米游社客户端。原生 Java + Android 框架，适配 240×320 等小屏与 armv7a 设备，安装包约 630 KB，不含 `.so`。

> 本应用为第三方客户端，非米哈游官方产品。

## 下载

- 最新版本：**2.1.45（versionCode 68）**
- [前往 Releases 下载 APK 与源码](https://github.com/honkainexusanima/MiyousheWatch/releases/latest)
- APK：`MiyousheWatch-2.1.45-armv7a.apk`（644,840 字节）
- 源码：`MiyousheWatch-src-2.1.45.zip`（1,036,753 字节）
- APK SHA-256：`ee826e0fceb093464ff645d7eed5c65bb0a6ecbb699c3badd76ac82a2a87e175`

## 2.1.45 多语言支持

- 「我的 → 设置」新增语言入口，内置简体中文，另提供繁體中文、English、日本語、한국어。
- 语言包不预置在 APK，按需下载；豆包源与 GitHub 源内容一致，可任选。
- 下载校验文件大小与 SHA-256，失败不会覆盖当前语言；下载完成后立即切换并重建界面。
- 切回简体中文无需下载；切换语言不会清理账号、Cookie、字体或其他设置。
- TextView、Button、Toast 与 AlertDialog 的标题、正文、按钮和列表均接入语言层。

## 主要功能

- 社区首页、关注、推荐、视频与游戏分区浏览。
- 论坛版块、排序、帖子详情、评论、楼中楼、点赞、收藏与转发。
- 发帖、图片上传、话题搜索、用户主页与消息通知。
- 签到工具账号独立登录，支持社区与游戏签到、签到方案、社区经验。
- 游戏中心、角色与战绩入口、本地缓存与下载管理。
- 多账号保存与切换、Cookie 导入导出、应用数据迁移。
- 字体与界面字号无级调节，支持在线字体与自定义桌面图标。
- 深浅色模式、展示信息隐私设置、应用内检查更新。

## 更新检查

应用通过公开清单读取最新版本：

`https://raw.githubusercontent.com/honkainexusanima/MiyousheWatch-update/main/update.json`

清单包含版本号、APK 直链、文件大小、SHA-256 与更新说明。发现新版本后可下载并调起系统安装器。

## 构建

源码包内执行 `./build.sh`。需要 Android SDK 33、build-tools 33.0.2 与 JDK 17；`libs/zxing-core.jar` 缺失时脚本会从 Maven Central 自动下载。签名密钥不入库。

- 包名：`com.miyoushe.watch`
- minSdk 19 / targetSdk 33
- 架构：armv7a
