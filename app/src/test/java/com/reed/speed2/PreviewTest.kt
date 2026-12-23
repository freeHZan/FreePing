package com.reed.speed2

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Density
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

// v88 交付前视觉核实：Robolectric 原生图形按手机尺寸（411x914dp ≈1080x2400）
// 渲染真实 IpPage，假数据复刻 Reed 截图场景（22 分、机房+blackbox 已标记、VPN 未标记）。
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h914dp-xxhdpi")
class PreviewTest {
    // 试版 applicationId 与类包名不同，用 debug ui-tooling 已在合并 manifest 声明的
    // PreviewActivity 作宿主（同实色试版 v3 修法），自有 PreviewActivity 解析不到
    @get:Rule val rule = createAndroidComposeRule<androidx.compose.ui.tooling.PreviewActivity>()

    // 字号试版深浅三页手机+平板 12 张
    @Test fun speedDark() { render("/tmp/freeping-font-v2-speed-dark.png", speed = true) }
    @Test fun speedLight() { render("/tmp/freeping-font-v2-speed-light.png", speed = true, light = true) }
    // 字号试版v2：手机滚动到网站测通卡核对删徽章+汇总分段点亮
    @Test @Config(qualifiers = "w411dp-h1500dp-xxhdpi")
    fun speedDarkSvc() { render("/tmp/freeping-font-v2-speed-dark-svc.png", speed = true) }
    @Test @Config(qualifiers = "w411dp-h1500dp-xxhdpi")
    fun speedLightSvc() { render("/tmp/freeping-font-v2-speed-light-svc.png", speed = true, light = true) }
    @Test fun ipDark() { render("/tmp/freeping-font-ip-dark-preview-raw.png") }
    @Test fun ipLight() { render("/tmp/freeping-font-ip-light-preview-raw.png", light = true) }
    @Test fun leakDark() { render("/tmp/freeping-font-leak-dark-preview-raw.png", page = "leak") }
    @Test fun leakLight() { render("/tmp/freeping-font-leak-light-preview-raw.png", page = "leak", light = true) }
    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun speedDarkTablet() { render("/tmp/freeping-font-v2-speed-dark-tablet.png", speed = true) }
    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun speedLightTablet() { render("/tmp/freeping-font-speed-light-tablet-preview-raw.png", speed = true, light = true) }
    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun ipDarkTablet() { render("/tmp/freeping-font-ip-dark-tablet-preview-raw.png") }
    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun ipLightTablet() { render("/tmp/freeping-font-ip-light-tablet-preview-raw.png", light = true) }
    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun leakDarkTablet() { render("/tmp/freeping-font-leak-dark-tablet-preview-raw.png", page = "leak") }
    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun leakLightTablet() { render("/tmp/freeping-font-leak-light-tablet-preview-raw.png", page = "leak", light = true) }

    // 字号试版追加：展开态核对（网站小卡名/历史图轴/IP详情分组/泄露展开同号）
    // 字号试版v3：完成态（结论15sp/本次曲线下挪/涨幅改差值/无提示行大表盘）
    @Test fun speedDoneDarkV3() { render("/tmp/freeping-font-v3-done-dark.png", speed = true, page = "done") }
    @Test fun speedDoneLightV3() { render("/tmp/freeping-font-v3-done-light.png", speed = true, page = "done", light = true) }
    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun speedDoneTabletV3() { render("/tmp/freeping-font-v3-done-tablet.png", speed = true, page = "done") }
    // 对照：模拟 v2 新装提示行占高19dp，量表盘外径差
    @Test fun speedDoneHintSimV3() { render("/tmp/freeping-font-v3-done-hintsim.png", speed = true, page = "done-hintsim") }
    @Test fun speedSvcExpanded() { render("/tmp/freeping-font-speed-svc-expanded.png", speed = true, page = "svc-expanded") }
    @Test fun speedHistExpanded() { render("/tmp/freeping-font-speed-hist-expanded.png", speed = true, page = "hist-expanded") }
    @Test fun ipExpanded() { render("/tmp/freeping-font-ip-expanded.png", page = "ip-expanded") }
    @Test fun leakExpanded() { render("/tmp/freeping-font-leak-expanded.png", page = "leak-expanded") }
    // 字号试版v4：测速记录去卡片化（5条复刻截图）+ DNS解析器分组双列（26台）+ 国内警告组
    @Test fun histV4Dark() { render("/tmp/freeping-font-v4-hist-dark.png", speed = true, page = "hist-v4") }
    @Test fun histV4Light() { render("/tmp/freeping-font-v4-hist-light.png", speed = true, page = "hist-v4", light = true) }
    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun histV4Tablet() { render("/tmp/freeping-font-v4-hist-tablet.png", speed = true, page = "hist-v4") }
    @Test @Config(qualifiers = "w411dp-h1700dp-xxhdpi")
    fun dnsV4Dark() { render("/tmp/freeping-font-v4-dns-dark.png", page = "leak-dns-v4") }
    @Test @Config(qualifiers = "w411dp-h1700dp-xxhdpi")
    fun dnsV4Light() { render("/tmp/freeping-font-v4-dns-light.png", page = "leak-dns-v4", light = true) }
    @Test @Config(qualifiers = "w411dp-h1700dp-xxhdpi")
    fun dnsV4Warn() { render("/tmp/freeping-font-v4-dns-warn.png", page = "leak-dns-warn-v4") }
    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun dnsV4Tablet() { render("/tmp/freeping-font-v4-dns-tablet.png", page = "leak-dns-v4") }
    // 字号试版v5：记录紧凑（复刻截图+三位数+浮窗选中）+ DNS browserleaks表格（18台/警告）
    @Test fun histV5Dark() { render("/tmp/freeping-font-v5-hist-dark.png", speed = true, page = "hist-v5") }
    @Test fun histV5Light() { render("/tmp/freeping-font-v5-hist-light.png", speed = true, page = "hist-v5", light = true) }
    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun histV5Tablet() { render("/tmp/freeping-font-v5-hist-tablet.png", speed = true, page = "hist-v5") }
    @Test @Config(qualifiers = "w411dp-h1700dp-xxhdpi")
    fun dnsV5Dark() { render("/tmp/freeping-font-v5-dns-dark.png", page = "leak-dns-v5") }
    @Test @Config(qualifiers = "w411dp-h1700dp-xxhdpi")
    fun dnsV5Light() { render("/tmp/freeping-font-v5-dns-light.png", page = "leak-dns-v5", light = true) }
    @Test @Config(qualifiers = "w411dp-h1700dp-xxhdpi")
    fun dnsV5Warn() { render("/tmp/freeping-font-v5-dns-warn.png", page = "leak-dns-warn-v5") }
    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun dnsV5Tablet() { render("/tmp/freeping-font-v5-dns-tablet.png", page = "leak-dns-v5") }
    // 字号试版v6：记录列表日期灰+双Mbps+小数点对齐（复刻用户数据+三位数123.4）
    @Test fun histV6Dark() { render("/tmp/freeping-v98-hist-dark.png", speed = true, page = "hist-v6") }
    @Test fun histV6Light() { render("/tmp/freeping-v98-hist-light.png", speed = true, page = "hist-v6", light = true) }
    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun histV6Tablet() { render("/tmp/freeping-v98-hist-tablet.png", speed = true, page = "hist-v6") }
    @Test @Config(qualifiers = "w411dp-h1700dp-xxhdpi")
    fun dnsV6Dark() { render("/tmp/freeping-v98-dns-dark.png", page = "leak-dns-v6") }
    @Test @Config(qualifiers = "w411dp-h1700dp-xxhdpi")
    fun dnsV6Light() { render("/tmp/freeping-v98-dns-light.png", page = "leak-dns-v6", light = true) }
    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun dnsV6Tablet() { render("/tmp/freeping-v98-dns-tablet.png", page = "leak-dns-v6") }
    // v99：对比并入每张卡（无药丸、DNS/WebRTC展开含代理关基线行、IPv6折叠）
    @Test fun leakV99Dark() { render("/tmp/freeping-v99-leak-dark.png", page = "leak-v99") }
    @Test fun leakV99Light() { render("/tmp/freeping-v99-leak-light.png", page = "leak-v99", light = true) }
    @Test @Config(qualifiers = "w800dp-h1280dp-xxhdpi")
    fun leakV99Tablet() { render("/tmp/freeping-v99-leak-tablet.png", page = "leak-v99") }
    @Test fun leakV99NoBase() { render("/tmp/freeping-v99-leak-nobase.png", page = "leak-v99-nobase") }

    // preview-shot.sh 参数化入口：-Dpreview.page / -Dpreview.light / -Dpreview.out
    // page 取值见 PREVIEW-SHOT.md；尺寸由方法上的 @Config 决定（phone/tablet/tall/phone-land/tablet-land）
    private fun shot() {
        val page = System.getProperty("preview.page") ?: "speed-pinging"
        val light = System.getProperty("preview.light") == "true"
        val out = System.getProperty("preview.out") ?: "/tmp/preview-shot.png"
        val fontScale = System.getProperty("preview.fontScale")?.toFloatOrNull() ?: 1.0f
        val speed = page.startsWith("speed") || page.startsWith("done") || page.startsWith("hist") || page == "idle"
        render(out, speed = speed, page = page, light = light, fontScale = fontScale)
    }
    @Test fun shotPhone() { shot() }
    @Test @Config(qualifiers = "w800dp-h1280dp-xhdpi")
    fun shotTablet() { shot() }
    @Test @Config(qualifiers = "w411dp-h1700dp-xxhdpi")
    fun shotTall() { shot() }
    @Test @Config(qualifiers = "w914dp-h411dp-land-xxhdpi")
    fun shotPhoneLand() { shot() }
    @Test @Config(qualifiers = "w1280dp-h800dp-land-xhdpi")
    fun shotTabletLand() { shot() }

    @OptIn(ExperimentalFoundationApi::class)
    private fun render(outPath: String, speed: Boolean = false, page: String = "", light: Boolean = false, fontScale: Float = 1.0f) {
        rule.mainClock.autoAdvance = false
        // 正式版覆盖安装场景：首次提示已点掉，表盘高度与 Reed 真机一致
        rule.activity.getSharedPreferences("ui", android.content.Context.MODE_PRIVATE)
            .edit().putBoolean("ip_hint_seen", true).apply()
        var captured: Engine? = null
        var tick by mutableStateOf(0) // v3完成态预览：引擎notifyUi驱动重组
        rule.setContent {
          // v103 字体缩放预览：preview-shot.sh 第5参/数值第4参，如 1.3 复刻平板大字体
          val baseDensity = LocalDensity.current
          CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale)) {
            @Suppress("UNUSED_EXPRESSION") tick
            val ctx = LocalContext.current
            applyPalette(light)
            val engine = remember {
                // 字号试版v3 完成态假数据在下方 when(page) 后统一覆盖
                val listener = object : Engine.Listener {
                    override fun onUi(key: String) { tick++ }
                    override fun onDialog(t: String, m: String) {}
                }
                // v99 预览模拟代理已开，验卡内「代理关 · 基线对比」行
                (if (page == "leak-v99" || page == "done-hint") object : Engine(ctx, listener) {
                    override fun isVpnOn(): Boolean = true
                } else Engine(ctx, listener)).apply {
                    publicIp = "198.84.126.24"; ipHidden = true
                    netLabel = "Wi-Fi · VPN 已开" // v135 预览假数据用真实文案+绿点，不显「网络检测中…」
                    // 字号试版测速页复刻 Reed 截图上传进行态：验浅紫蓝/激活卡描边/炭灰停止按钮与偏高黄较差红同框
                    if (speed) { running = true; phaseText.text = "正在测上传"; gauge.speed = 98.1; gauge.testing = true; gauge.mb = 18.8 }
                    else { phaseText.text = "测速完成" }
                    startBtn.text = "重新测速"
                    downText.text = "48.7"; upText.text = "98.1"; pingText.text = "205"; jitterText.text = "38"
                    modeText.text = "智能测速"
                    historyText.text = "12-20 21:03 节点A ↓42.1 ↑88.0 延迟180ms 抖动30ms\n12-21 09:12 节点A ↓48.7 ↑98.1 延迟205ms 抖动38ms\n12-22 19:39 节点A ↓51.2 ↑96.4 延迟196ms 抖动33ms"
                    svcStatus.forEach { it.text = "✓ 可访问" }
                    // 字号试版v2 预览：造 1 不可访问 + 1 未知，验汇总行分段点亮（红/琥珀）与删徽章
                    svcStatus[3].text = "✗ 不可访问"; svcStatus[3].color = Engine.RED
                    svcStatus[4].text = "？ 未知"
                    svcSummaryText.text = "14/16 可访问（经代理） · 1 不可访问 · 1 未知（点图标看详情）"
                    if (page.startsWith("done")) {
                        // 复刻 Reed 167200 完成态：54.1/57.6、延迟307抖动156、上次下载5.1超大涨幅
                        running = true; phaseText.text = "正在测下载"; gauge.speed = 20.0; gauge.testing = true; gauge.mb = 30.0
                        downText.text = "54.1"; upText.text = "57.6"; pingText.text = "307"; jitterText.text = "156"
                        modeText.text = "代理测速 · 洛杉矶 Clouvider"
                        historyText.text = "12-22 20:22 代理测速 · 洛杉矶 Clouvider ↓5.1 ↑67.0 延迟300ms 抖动90ms\n12-22 21:03 代理测速 · 洛杉矶 Clouvider ↓54.1 ↑57.6 延迟307ms 抖动156ms"
                    }
                    if (page == "done-hint") {
                        // v104 复刻 Reed 2026-12-23 02:08 截图：完成态延迟205偏高+代理已开，提示卡须首屏完整露出
                        downText.text = "72.7"; upText.text = "55.5"; pingText.text = "205"; jitterText.text = "58"
                        modeText.text = "代理测速 · 洛杉矶 Sharktech"
                        historyText.text = "12-23 01:23 代理测速 · 洛杉矶 Sharktech ↓75.6 ↑57.6 延迟284ms 抖动38ms\n12-23 02:08 代理测速 · 洛杉矶 Sharktech ↓72.7 ↑55.5 延迟205ms 抖动58ms"
                    }
                    if (page == "speed-pinging") {
                        // 复刻 Reed 2026-12-22 23:37 截图：测延迟中、选站芯片现状、延迟307抖动140较差
                        running = true; phaseText.text = "正在测延迟"; gauge.speed = -1.0; gauge.testing = true; gauge.mb = 0.0
                        modeText.text = "代理测速 · 洛杉矶 Sharktech"
                        downText.text = "--"; upText.text = "--"; pingText.text = "307"; jitterText.text = "140"
                        historyText.text = "12-22 22:31 代理测速 · 洛杉矶 Sharktech ↓68.6 ↑34.1 延迟266ms 抖动128ms"
                    }
                    if (page == "idle") {
                        // v105 复刻 Reed 打开界面初始态：智能测速、准备就绪、四卡 --、下方记录卡须完整露出
                        running = false; phaseText.text = "准备就绪"; gauge.speed = 0.0; gauge.testing = false; gauge.mb = 0.0
                        modeText.text = "智能测速"; startBtn.text = "开始测速"
                        downText.text = "--"; upText.text = "--"; pingText.text = "--"; jitterText.text = "--"
                    }
                    if (page == "hist-v4") {
                        // 复刻 Reed 测速记录截图：延迟92绿/307红、抖动全>30、最高81.1在上传线
                        // 真机历史文本新→旧：列表新在前，折线图内部反转为旧→新
                        historyText.text = "12-22 21:25 代理测速 · Cloudflare ↓5.3 ↑81.1 延迟92ms 抖动110ms\n" +
                            "12-22 21:23 代理测速 · Cloudflare ↓0.4 ↑43.0 延迟307ms 抖动84ms\n" +
                            "12-22 21:02 代理测速 · Cloudflare ↓50.4 ↑52.8 延迟307ms 抖动71ms\n" +
                            "12-22 21:00 代理测速 · 洛杉矶 Clouvider ↓57.4 ↑15.8 延迟306ms 抖动97ms\n" +
                            "12-22 20:23 代理测速 · 洛杉矶 Clouvider ↓54.1 ↑57.6 延迟307ms 抖动156ms"
                    }
                    if (page == "hist-v5") {
                        // 复刻 Reed v4 记录截图 + 一条三位数下载核列宽不裁；最旧一条供浮窗选中
                        historyText.text = "12-22 22:00 代理测速 · 洛杉矶 Clouvider ↓6.4 ↑6.4 延迟221ms 抖动178ms\n" +
                            "12-22 21:57 代理测速 · Cloudflare ↓3.9 ↑1.1 延迟282ms 抖动196ms\n" +
                            "12-22 21:25 代理测速 · Cloudflare ↓5.3 ↑81.1 延迟92ms 抖动110ms\n" +
                            "12-22 21:23 代理测速 · Cloudflare ↓0.4 ↑43.0 延迟307ms 抖动84ms\n" +
                            "12-22 21:02 代理测速 · Cloudflare ↓123.4 ↑52.8 延迟307ms 抖动71ms\n" +
                            "12-22 20:23 代理测速 · 洛杉矶 Clouvider ↓74.1 ↑55.3 延迟303ms 抖动95ms"
                    }
                    if (page == "hist-v6") {
                        historyText.text = "12-22 22:31 代理测速 · 洛杉矶 Sharktech ↓68.6 ↑34.1 延迟266ms 抖动128ms\n" +
                            "12-22 22:26 代理测速 · Cloudflare ↓3.2 ↑6.4 延迟270ms 抖动169ms\n" +
                            "12-22 21:25 代理测速 · Cloudflare ↓5.3 ↑81.1 延迟92ms 抖动110ms\n" +
                            "12-22 21:02 代理测速 · Cloudflare ↓50.4 ↑52.8 延迟307ms 抖动71ms\n" +
                            "12-22 21:00 代理测速 · 洛杉矶 Clouvider ↓123.4 ↑15.8 延迟306ms 抖动97ms"
                    }
                    ipLocBig.text = "🇺🇸 美国 · 加利福尼亚 · 洛杉矶"
                    ipTypeBadge.text = "机房"
                    ipOrgRow.text = "HostPapa"; ipAsnRow.text = "AS36352"
                    purityRing.score = 8
                    ipRiskRow.text = "33"; ipEstimateRow.text = "40\n算法：基础 0 分 · 机房 +30 · blackbox +10"
                    ipInfoText.text = "来源：proxycheck.io ✓ · ipapi.is ✓ · ipwho.is ✓ · blackbox ✓ · IPPure ✓ · DNSBL ✓"
                    // 顺序：代理/VPN/Tor/机房/blackbox/黑名单
                    listOf("✓ 无", "✓ 无", "✓ 无", "✗ 有", "✗ 有", "✓ 无")
                        .forEachIndexed { i, t -> riskStatus[i].text = t }
                    when (page) {
                        "ip-empty" -> { // v127 未检测空态：清掉默认假数据，复刻打开 app 未点检测
                            publicIp = null; ipLabel = "获取中…"; netLabel = "Wi-Fi · VPN 已开"
                            ipLocBig.text = ""; ipTypeBadge.text = ""; ipOrgRow.text = ""; ipAsnRow.text = ""
                            purityRing.score = null; ipRiskRow.text = ""; ipEstimateRow.text = ""
                            ipInfoText.text = ""; ippureDetail.text = ""
                            riskStatus.forEach { it.text = "" }
                            dnsShield.state = 0; rtcShield.state = 0; ipv6Shield.state = 0
                        }
                        "speed-empty" -> { // v127 主页空态：顶栏未检测 + 网站测通未检测
                            publicIp = null; ipLabel = "获取中…"; netLabel = "Wi-Fi · VPN 已开"
                            running = false; phaseText.text = ""; gauge.speed = 0.0; gauge.testing = false; gauge.mb = 0.0
                            modeText.text = ""; startBtn.text = "开始测速"
                            downText.text = "--"; upText.text = "--"; pingText.text = "--"; jitterText.text = "--"
                            svcStatus.forEach { it.text = ""; it.color = 0 }
                            svcSummaryText.text = ""; historyText.text = ""
                        }
                        "leak-pending" -> { dnsShield.state = 0; rtcShield.state = 0; ipv6Shield.state = 0 }
                        "leak-running" -> { dnsShield.state = 4; rtcShield.state = 4; ipv6Shield.state = 4; leakRunning = true }
                        "leak-leak" -> { dnsShield.state = 2; rtcShield.state = 1; ipv6Shield.state = 1 }
                        "leak-dns-v4", "leak-dns-warn-v4", "leak-dns-v5", "leak-dns-warn-v5", "leak-dns-v6" -> {
                            dnsShield.state = 1; rtcShield.state = 1; ipv6Shield.state = 1
                            val warn = page.contains("warn")
                            val v5 = page.endsWith("v5")
                            val total = when { page.endsWith("v6") -> 8; v5 -> 18; else -> 26 }
                            dnsVerdictText.text = "解析器不属于真实运营商"
                            leakDnsText.text = "检测到解析器 $total 台" +
                                (if (warn) "（抽样见 3 台国内解析器，复测未再现）" else "") +
                                "\n抽样一台解析器：172.253.235.16（日本 · Google LLC）\n系统 DNS：172.19.0.2"
                            val usCount = when { v5 && warn -> 14; v5 -> 17; warn -> 22; else -> 25 }
                            val us = (1..usCount).map {
                                if (v5) "🇺🇸 172.253.15.${15 + it}（美国 · AS15169 Google LLC）"
                                else "🇺🇸 172.253.${235 + it / 10}.${16 + it}（美国 · AS15169 Google LLC）"
                            }
                            val cn = if (warn) listOf(
                                "⚠ 🇨🇳 223.5.5.5（中国 · AS37963 Alibaba）",
                                "⚠ 🇨🇳 119.29.29.29（中国 · AS45090 Tencent）",
                                "⚠ 🇨🇳 114.114.114.114（中国 · AS23724 ChinaNet）") else emptyList()
                            leakDnsList.text = (us + cn +
                                "🇯🇵 172.253.235.16（日本 · AS15169 Google LLC）").joinToString("\n")
                            if (page == "leak-dns-v6") {
                                // 复刻用户真机：IPv6 行与运营商粘连场景 + IPv4 + 国内警告行
                                leakDnsText.text = "检测到解析器 8 台\n抽样一台解析器：2001:4860:4860::8888（美国 · Google LLC）\n系统 DNS：172.19.0.2"
                                leakDnsList.text = listOf(
                                    "🇺🇸 2001:4860:4860::8888（美国 · AS15169 Google LLC）",
                                    "🇺🇸 2001:4860:4860::8844（美国 · AS15169 Google LLC）",
                                    "🇺🇸 172.253.15.16（美国 · AS15169 Google LLC）",
                                    "🇺🇸 172.253.15.17（美国 · AS15169 Google LLC）",
                                    "🇺🇸 172.253.15.18（美国 · AS15169 Google LLC）",
                                    "🇺🇸 172.253.15.19（美国 · AS15169 Google LLC）",
                                    "🇯🇵 172.253.235.16（日本 · AS15169 Google LLC）",
                                    "⚠ 🇨🇳 223.5.5.5（中国 · AS37963 Alibaba）").joinToString("\n")
                            }
                            dnsListToggle.text = "展开解析器（$total 台）▾"
                            dnsListToggle.vis = android.view.View.VISIBLE
                        }
                        "leak-v99", "leak-v99-nobase" -> {
                            dnsShield.state = 1; rtcShield.state = 1; ipv6Shield.state = 1
                            dnsVerdictText.text = "解析器不属于真实运营商"
                            leakDnsText.text = "检测到解析器 27 台\n抽样一台解析器：172.253.9.210（美国 · Google LLC）\n系统 DNS：172.19.0.2"
                            dnsListToggle.text = "展开解析器（27 台）▾"
                            dnsListToggle.vis = android.view.View.VISIBLE
                            rtcVerdictText.text = "未暴露真实 IP"
                            leakWebrtcText.text = "公网候选：198.84.126.24"
                            if (page == "leak-v99") leakCompareOff =
                                "{\"dns\":{\"s\":2,\"t\":\"国内解析器\",\"ip\":\"114.114.114.114\"}," +
                                "\"rtc\":{\"s\":2,\"t\":\"真实 IP 暴露\",\"ip\":\"114.226.88.12\"}," +
                                "\"ipv6\":{\"s\":3,\"t\":\"警告\",\"ip\":\"2409:8a00::1\"}}"
                        }
                        else -> { dnsShield.state = 1; rtcShield.state = 1; ipv6Shield.state = 1
                            dnsVerdictText.text = "未见国内解析器"
                            leakDnsText.text = "检测到解析器：23 台\n抽样一台解析器：172.253.1.30（美国 · Google LLC）\n系统 DNS：172.19.0.2" }
                    }
                }
            }
            captured = engine
            val breath = Breath(remember { mutableFloatStateOf(0.5f) },
                remember { mutableFloatStateOf(0f) }, remember { mutableFloatStateOf(0.5f) },
                remember { mutableFloatStateOf(0f) }, reducedMotion = !page.startsWith("leak"))
            MaterialTheme(colorScheme = if (light) lightColorScheme(background = Bg, surface = CardC, onSurface = OnS, primary = Accent) else darkColorScheme(background = Bg, surface = CardC, onSurface = OnS, primary = Accent)) {
                Surface(Modifier.fillMaxSize(), color = Bg) {
                  Box(Modifier.fillMaxSize()) {
                    // 字号试版预览带真实环境暗光层：测速页上传态顶部靛灰蓝，IP/泄露页保持绿
                    AmbientGlow(speed, Modifier.fillMaxSize())
                    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                        Spacer(Modifier.height(24.dp)) // 状态栏占位
                        TopHeader(engine, false) {} // v130 预览用真实顶栏
                        if (page == "done-hintsim") Spacer(Modifier.height(19.dp)) // 模拟v2提示行占高
                        Spacer(Modifier.height(8.dp)) // 与正式版一致
                        Box(Modifier.weight(1f)) {
                            when {
                                page == "svc-expanded" -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("网站测通", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = OnS)
                                    Text(engine.svcSummaryText.text, fontSize = 12.sp, color = Muted)
                                    for (row in Engine.SERVICES.indices.chunked(4)) {
                                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            for (idx in row) Box(Modifier.weight(1f)) { SvcCell(engine, idx, {}) }
                                            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
                                        }
                                    }
                                }
                                page == "hist-expanded" || page == "hist-v4" || page == "hist-v5" || page == "hist-v6" -> CardBox(breath, padDp = 12) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("测速记录", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = OnS)
                                        Spacer(Modifier.width(8.dp))
                                        Text("最近10次", fontSize = 11.sp, color = Muted.copy(alpha = 0.75f))
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    HistoryChart(engine.historyText.text, breath)
                                    Spacer(Modifier.height(8.dp))
                                    HistoryList(engine.historyText.text)
                                }
                                speed -> SpeedPage(engine, breath) {}
                                page.startsWith("leak") -> IpPage(engine, breath) {} // v114 整合页
                                page == "score" -> Column {
                                    GroupTitle("风险分 · 越低越好")
                                    ScoreBarRow("IPPure", 8, "my.ippure.com", icon = "globe")
                                    DetailDivider()
                                    ScoreBarRow("proxycheck", 33, "proxycheck.io", icon = "shield")
                                    DetailDivider()
                                    ScoreBarRow("本地估算", 40, "本机计算", icon = "home")
                                }
                                else -> IpPage(engine, breath) {}
                            }
                        }
                        // v92 预览用真实 BottomBar+BottomNav 核对底栏选中深绿/IP图标/去外边框
                        val pageIdx = if (speed) 0 else 1 // v114 两 Tab
                        Spacer(Modifier.height(12.dp))
                        BottomBar(engine, pageIdx, breath)
                        Spacer(Modifier.height(4.dp))
                        val pager = rememberPagerState(initialPage = pageIdx, pageCount = { 2 })
                        BottomNav(pager) {}
                        Spacer(Modifier.height(12.dp))
                    }
                  }
                }
            }
          }
        }
        when (page) {
            "leak-expanded" -> rule.onNodeWithText("DNS 泄漏").performClick()
            "leak-v99", "leak-v99-nobase" -> {
                rule.onNodeWithText("DNS 泄漏").performClick()
                rule.mainClock.advanceTimeBy(500)
                rule.onNodeWithText("WebRTC 泄漏").performClick()
            }
            "leak-dns-v4", "leak-dns-warn-v4", "leak-dns-v5", "leak-dns-warn-v5", "leak-dns-v6" -> {
                rule.onNodeWithText("DNS 泄漏").performClick()
                rule.mainClock.advanceTimeBy(500)
                rule.onNodeWithText(when { page.endsWith("v6") -> "解析器列表（8 台）"; page.endsWith("v5") -> "解析器列表（18 台）"; else -> "解析器列表（26 台）" }).performClick()
            }
            "hist-v5" -> {
                // 点折线图最左数据点出游标浮窗（20:23 洛杉矶）
                rule.mainClock.advanceTimeBy(1000)
                rule.onRoot().performTouchInput { click(androidx.compose.ui.geometry.Offset(180f, 800f)) }
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                rule.onRoot().performTouchInput { click(androidx.compose.ui.geometry.Offset(180f, 800f)) }
            }
            "ip-expanded" -> rule.onNodeWithText("IP 详情").performClick()
        }
        if (page == "speed-curve") {
            // v112 测试中曲线场景：喂速度点成形，保持 testing 验「本次曲线」不穿字
            rule.mainClock.advanceTimeBy(600)
            fun pump() { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); rule.mainClock.advanceTimeBy(400) }
            captured?.apply { running = true; phaseText.setText("正在测下载"); gauge.setTesting(true) }
            captured?.gauge?.setSpeed(35.0); pump()
            captured?.gauge?.setSpeed(89.4); pump()
            captured?.gauge?.setSpeed(72.0); pump()
            captured?.gauge?.setSpeed(89.4); pump()
        }
        if (page.startsWith("done")) {
            // 喂几个速度点让表盘折线成形，再切完成态出中心结论+本次曲线
            rule.mainClock.advanceTimeBy(600)
            fun pump() { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); rule.mainClock.advanceTimeBy(400) }
            captured?.gauge?.setSpeed(35.0); pump()
            captured?.gauge?.setSpeed(48.0); pump()
            captured?.gauge?.setSpeed(54.1); pump()
            captured?.apply { running = false; gauge.setTesting(false); phaseText.setText("测速完成") }; pump()
        }
        // 等 FadeIn 与圆环弹簧动画走完（主时钟推进）
        rule.mainClock.advanceTimeBy(3000)
        val decor = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(decor.width, decor.height, Bitmap.Config.ARGB_8888)
        decor.draw(android.graphics.Canvas(bmp))
        val out = File(outPath)
        out.parentFile?.mkdirs()
        FileOutputStream(out).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        println("PREVIEW_SAVED ${out.absolutePath} ${bmp.width}x${bmp.height}")
    }
}

class PreviewActivity : ComponentActivity()
