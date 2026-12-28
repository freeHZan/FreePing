# FreePing

![FreePing](docs/banner.svg)

Android 测速与 IP / 泄漏检测工具（Kotlin Compose + Java 引擎）。

## 功能
- 下载/上传/延迟/抖动测速、网站测通、测速记录
- 实时波形曲线（下载/上传卡内）、4 场景评分（网页/游戏/视频/通话，5 点评分）
- 测速真实化：上传服务器确认计数、抖动不剔慢样本、延迟复用连接
- 当前版本 v154（versionCode 154）
- 出口 IP 风险分与标记、DNS/WebRTC/IPv6 泄漏检测、IP 详情
- 深/浅色主题；检测只在点击按钮时联网

## 构建
需要 JDK 17、Android SDK 35。用 Android Studio 打开本目录，或：
用 Android Studio 打开本目录构建，或配置 Gradle 后运行 `gradle assembleDebug`。

## 说明
- 风险分越低越纯净；数据源当次返回，查不到显示未知，不假判。
- 仓库：https://github.com/freeHZan/FreePing
- 本工具仅做测速与网络诊断，不提供代理/VPN 服务。
- 第三方站点名称/图标归各自权利人所有，仅作连通性标识。

## 第三方图标
部分界面图标来自 Lucide（ISC License）。

## License
MIT，见 LICENSE。

## 图标资源说明
网站与启动图标以 base64 文本存放在 `assets-b64/`（便于纯文本推送），Gradle 构建前会自动解码到 `app/src/main/res/`，克隆后直接构建即可，无需手动处理。
