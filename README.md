# FreePing

![FreePing](docs/banner.svg)

Android 测速与 IP / 泄漏检测工具（Kotlin Compose + Java 引擎），开源、无广告、数据仅存本地。真实优先于好看。

## 功能
- 下载/上传/延迟/抖动测速：动态多路对齐主流工具（下载 4 路起最高 12、上传 4 路阶梯扩 6/8），另有单线程模式看单连接日常速度
- 测速真实化：上传只算服务器确认字节、预热排除、抖动不剔慢样本、延迟复用连接，无系数不取峰值
- 指针式表盘、下载/上传整卡真实采样波形、4 场景评分（网页/游戏/视频/通话，5 点评分）
- 出口 IP 风险分与标记（黑名单/风控按真实源数）、DNS/WebRTC/IPv6 泄漏检测、IP 详情、网站测通 16 项、测速记录
- 外观四档（跟随/浅色/深色/纯黑 AMOLED 特调）、中英双语；检测只在点击按钮时联网，打开不自动检测
- 出口 IP 默认遮蔽；应用数据不参与系统备份
- 当前版本 v173（versionCode 173）

## 构建
需要 JDK 17、Android SDK 35。用 Android Studio 打开本目录，或配置 Gradle 后运行 `gradle assembleDebug`。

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
网站与启动图标以 base64 文本存放在 `assets-b64/`（便于纯文本推送），Gradle 构建前（preBuild）会自动解码到 `app/src/main/res/`，克隆后直接构建即可，无需手动处理。
