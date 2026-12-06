# 米游社手表版 2.1.45

面向小屏 Android 手表的第三方米游社客户端，原生 Java 实现，适配 armv7a 与 240×320 等小屏设备。

## 本次更新

- 新增多语言支持：繁體中文、English、日本語、한국어。
- 语言包不预置在安装包中，按需从豆包或 GitHub 下载。
- 下载校验文件大小和 SHA-256，失败不会覆盖当前语言。
- 下载完成后立即切换并重建界面；切回简体中文无需下载。
- 文本、按钮、Toast 和对话框均已接入多语言。

## 下载

- `MiyousheWatch-2.1.45-armv7a.apk`：644,840 字节
- `MiyousheWatch-src-2.1.45.zip`：1,036,753 字节

APK SHA-256：

`ee826e0fceb093464ff645d7eed5c65bb0a6ecbb699c3badd76ac82a2a87e175`

## 安装说明

- 适用：armeabi-v7a / armv7a 及兼容设备
- minSdk 19，targetSdk 33
- 首次安装需允许安装未知来源应用
- 本应用为第三方客户端，非米哈游官方产品
