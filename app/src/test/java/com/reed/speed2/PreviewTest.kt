package com.reed.speed2

import android.graphics.Bitmap
import androidx.activity.ComponentActivity
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.swipeUp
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
    private var previewAmoled = false // v158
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
        previewAmoled = System.getProperty("preview.amoled") == "true" // v158 纯黑预览
        LangEn = System.getProperty("preview.lang") == "en" // v158 英文预览
        val speed = page == "svc-v171" || page.startsWith("selecting") || page.startsWith("speed") || page.startsWith("done") || page.startsWith("hist") || page == "idle" || page == "live-curve" || page == "upload-curve-v6"
        render(out, speed = speed, page = page, light = light, fontScale = fontScale)
    }
    @Test fun shotPhone() { shot() }
    @Test @Config(qualifiers = "w411dp-h850dp-xxhdpi")
    fun shotPhone850() { shot() }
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
        IpHiddenUi = page != "mask-show" // v147 预览遮蔽两态
        // 正式版覆盖安装场景：首次提示已点掉，表盘高度与 Reed 真机一致
        rule.activity.getSharedPreferences("ui", android.content.Context.MODE_PRIVATE)
            .edit().putBoolean("ip_hint_seen", true).apply()
        var captured: Engine? = null
        var dlg by mutableStateOf<Pair<String,String>?>(null)
        var tick by mutableStateOf(0) // v3完成态预览：引擎notifyUi驱动重组
        rule.setContent {
          // v103 字体缩放预览：preview-shot.sh 第5参/数值第4参，如 1.3 复刻平板大字体
          val baseDensity = LocalDensity.current
          CompositionLocalProvider(LocalDensity provides Density(baseDensity.density, fontScale)) {
            @Suppress("UNUSED_EXPRESSION") tick
            val ctx = LocalContext.current
            applyPalette(light, previewAmoled)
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
                        modeText.text = "代理测速 · Cloudflare · 多线程" // v166 胶囊多线程不带数字
                        historyText.text = "12-22 20:22 代理测速 · 洛杉矶 Clouvider ↓5.1 ↑67.0 延迟300ms 抖动90ms\n12-22 21:03 代理测速 · 洛杉矶 Clouvider ↓54.1 ↑57.6 延迟307ms 抖动156ms"
                    }
                    if (page == "done-bubble") { // v167 复刻Reed截图113.9/46.8/161/31，点视频图标出气泡验档位词
                        downText.text = "113.9"; upText.text = "46.8"; pingText.text = "161"; jitterText.text = "31"
                        modeText.text = "代理测速 · 洛杉矶 Sharktech · 单线程"
                        historyText.text = "12-30 19:06 代理测速 · 洛杉矶 Sharktech · 单线程 ↓116.2 ↑39.2 延迟162ms 抖动25ms"
                    }
                    if (page == "done-curve" || page == "done-curve-dialog" || page == "done-v149") {
                        // v4复刻Reed 20:09真机：完成文案带「· 上传站」后缀、gauge残留上传末值96，
                        // 验弧严格落最终下载182.8越过182.3三角且翠绿渐变；延迟202场景游戏2/5
                        running = true; phaseText.text = "测下载中（洛杉矶 Sharktech，自适应 12 线，约 10 秒）…"; gauge.speed = 0.0; gauge.testing = true; gauge.mb = 0.0
                        downText.text = "--"; upText.text = "--"; pingText.text = if (page == "done-v149") "203" else "192"; jitterText.text = if (page == "done-v149") "16" else "49" // v149复刻真机203/16
                        modeText.text = "代理测速 · 洛杉矶 Clouvider"
                        historyText.text = listOf(
                            if (page == "done-v149") "12-27 04:30 代理测速 · Cloudflare ↓177.4 ↑76.8 延迟198ms 抖动15ms" else "12-26 21:15 代理测速 · 洛杉矶 Clouvider ↓183.3 ↑107.9 延迟192ms 抖动49ms",
                            "12-26 20:09 代理测速 · 洛杉矶 Clouvider ↓180.6 ↑93.9 延迟198ms 抖动15ms",
                            "12-26 18:24 代理测速 · 洛杉矶 Clouvider ↓195.8 ↑64.2 延迟90ms 抖动7ms",
                            "12-26 18:15 代理测速 · 洛杉矶 Clouvider ↓188.3 ↑45.9 延迟93ms 抖动9ms",
                            "12-26 18:06 代理测速 · 洛杉矶 Clouvider ↓176.4 ↑88.1 延迟97ms 抖动12ms",
                            "12-26 17:58 代理测速 · 洛杉矶 Clouvider ↓191.2 ↑52.3 延迟91ms 抖动8ms",
                            "12-26 17:49 代理测速 · 洛杉矶 Clouvider ↓184.7 ↑41.8 延迟94ms 抖动10ms",
                            "12-26 17:40 代理测速 · 洛杉矶 Clouvider ↓198.6 ↑79.5 延迟89ms 抖动6ms",
                            "12-26 17:31 代理测速 · 洛杉矶 Clouvider ↓180.9 ↑36.2 延迟96ms 抖动11ms",
                            "12-26 17:22 代理测速 · 洛杉矶 Clouvider ↓186.4 ↑58.7 延迟92ms 抖动9ms"
                        ).joinToString("\n")
                    }
                    if (page == "live-curve" || page == "upload-curve-v6") {
                        // 曲线试版v2：无历史、测速中实时采样（下方 pump 喂 gauge.mb 增量走真实采样代码）
                        running = true; phaseText.text = "测下载中（洛杉矶 Sharktech，自适应 12 线，约 10 秒）…"
                        gauge.speed = 0.0; gauge.testing = true; gauge.mb = 0.0
                        downText.text = "--"; upText.text = "--"; pingText.text = "92"; jitterText.text = "8"
                        modeText.text = "代理测速 · 洛杉矶 Sharktech"
                        // 仅一条上次记录供差值行；曲线来自实时采样（优先于历史），非历史曲线
                        historyText.text = "12-26 18:32 代理测速 · 洛杉矶 Sharktech ↓182.1 ↑38.6 延迟95ms 抖动11ms"
                        startBtn.text = "停止测速"
                    }
                    if (page == "upload-curve-v6") {
                        // v6复刻Reed真机：测上传中68.8、下载完成80.6、延迟155琥珀；下方喂真实采样
                        running = true; phaseText.text = "测下载中（洛杉矶 Sharktech，自适应 12 线，约 10 秒）…"
                        gauge.speed = 85.0; gauge.testing = true; gauge.mb = 0.0
                        downText.text = "--"; upText.text = "--"; pingText.text = "155"; jitterText.text = "18"
                        modeText.text = "代理测速 · 洛杉矶 Sharktech"
                        historyText.text = "12-26 20:40 代理测速 · 洛杉矶 Sharktech ↓92.0 ↑60.0 延迟140ms 抖动12ms"
                        startBtn.text = "停止测速"
                    }
                    if (page == "done-giga") { // v157 千兆量程：下载1500扩2000、延迟40良好
                        running = false; phaseText.text = "测速完成"; gauge.speed = 1500.0; gauge.testing = false
                        downText.text = "1500.0"; upText.text = "820.0"; pingText.text = "40"; jitterText.text = "3"
                        modeText.text = "代理测速 · Cloudflare"; startBtn.text = "重新测速"
                    }
                    if (page == "done-local") { // v161 本地胶囊英文残留复刻Reed真机623.6/75.6
                        running = false; phaseText.text = "测速完成"; gauge.speed = 623.6; gauge.testing = false
                        downText.text = "623.6"; upText.text = "75.6"; pingText.text = "68"; jitterText.text = "1"
                        modeText.text = "本地测速 · 清华 TUNA"; startBtn.text = "重新测速"
                        netLabel = "Wi-Fi · VPN 未开"
                    }
                    if (page == "selecting-local") { // v162 复刻Reed真机选站中胶囊尾字残留
                        running = true; phaseText.text = "智能选站中（并行探速 5 个下载站，约 4 秒选最快）…"; gauge.speed = 0.0; gauge.testing = true; gauge.mb = 0.0
                        downText.text = "--"; upText.text = "--"; pingText.text = "--"; jitterText.text = "--"
                        modeText.text = "本地测速 · 智能选站中"; startBtn.text = "测速中… · 取消"
                        netLabel = "Wi-Fi · VPN 未开"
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
                    if (page == "hist-v171") { // v171 复刻Reed英文记录截图多行，验Jitter不裁/Mbps不粘连
                        historyText.text = "12-31 02:12 代理测速 · 洛杉矶 Sharktech · 单线程 ↓63.0 ↑39.3 延迟202ms 抖动5ms\n" +
                            "12-30 20:37 代理测速 · Cloudflare ↓1.9 ↑24.4 延迟322ms 抖动408ms\n" +
                            "12-30 19:59 代理测速 · 洛杉矶 Clouvider · 单线程 ↓113.9 ↑46.8 延迟161ms 抖动31ms\n" +
                            "12-30 19:06 代理测速 · 洛杉矶 Sharktech · 单线程 ↓116.2 ↑39.2 延迟162ms 抖动25ms\n" +
                            "12-30 03:45 代理测速 · 洛杉矶 Sharktech · 单线程 ↓100.9 ↑41.5 延迟175ms 抖动10ms\n" +
                            "12-30 02:03 代理测速 · Cloudflare · 单线程 ↓1.4 ↑0.9 延迟821ms 抖动500ms"
                    }
                    if (page == "hist-v6") {
                        historyText.text = "12-22 22:31 代理测速 · 洛杉矶 Sharktech · 多线程 ↓68.6 ↑34.1 延迟266ms 抖动128ms 下载8线 上传6线\n" + // v166 记录详情实际路数
                            "12-22 22:28 代理测速 · 洛杉矶 Sharktech · 单线程 ↓42.0 ↑20.0 延迟260ms 抖动90ms 下载1线 上传1线\n" +
                            "12-22 22:26 代理测速 · Cloudflare ↓3.2 ↑6.4 延迟270ms 抖动169ms\n" +
                            "12-22 21:25 代理测速 · Cloudflare ↓5.3 ↑81.1 延迟92ms 抖动110ms\n" +
                            "12-22 21:02 代理测速 · Cloudflare ↓50.4 ↑52.8 延迟307ms 抖动71ms\n" +
                            "12-22 21:00 代理测速 · 洛杉矶 Clouvider ↓123.4 ↑15.8 延迟306ms 抖动97ms"
                    }
                    ipLocBig.text = "🇺🇸 美国 · 加利福尼亚 · 洛杉矶"
                    ipTypeBadge.text = "机房"
                    ipOrgRow.text = "HostPapa"; ipAsnRow.text = "AS36352"
                    ipV6Row.text = "2607:9d00:2000:319:0:0:7ca1:9d64" // v147 预览出口IPv6
                    ipv6VerdictText.text = "IPv6 泄露（出口不属代理：2607:9d00:2000:319:0:0:7ca1:9d64）"
                    leakIpv6Text.text = "本机 IPv6：2409:8a00:1234:5678::1（wlan0）\n公网 IPv6：2607:9d00:2000:319:0:0:7ca1:9d64（来源 ipify）\n地区：美国\n运营商：HostPapa\nIPv4 出口：198.84.126.24"
                    purityRing.score = 35 // v169 复刻Reed真机35分弧端圆点位置核环内标签
                    ipRiskRow.text = "33"; ipEstimateRow.text = "40\n算法：基础 0 分 · 机房 +30 · blackbox +10"
                    ipInfoText.text = "来源：proxycheck.io ✓ · ipapi.is ✓ · ipwho.is ✓ · blackbox ✓ · IPPure ✓ · DNSBL ✓"
                    // 顺序：代理/VPN/Tor/机房/blackbox/黑名单
                    dnsblHits = 0; dnsblAnsweredCount = 4 // v159 黑名单0/4源、风控1/1源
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
                            rtcVerdictText.text = "只有代理出口/假 IP，未暴露" // v159 WebRTC英文残留核
                            leakWebrtcText.text = "ICE 候选 3 个：\nsrflx 198.84.126.24 udp\nhost 192.168.1.2 udp\nrelay 203.0.113.9 udp"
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
                                page == "hist-expanded" || page == "hist-v4" || page == "hist-v5" || page == "hist-v6" || page == "hist-v171" -> CardBox(breath, padDp = 12) {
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
                                speed -> SpeedPage(engine, breath) { dlg = it }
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
                        dlg?.let { d -> Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color.Black.copy(alpha=0.45f)),
                            contentAlignment = Alignment.Center) {
                            Column(Modifier.padding(36.dp).background(if (light) androidx.compose.ui.graphics.Color.White else androidx.compose.ui.graphics.Color(0xFF1C2422), androidx.compose.foundation.shape.RoundedCornerShape(20.dp)).padding(22.dp)) {
                                Text(d.first, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = if (light) androidx.compose.ui.graphics.Color.Black else androidx.compose.ui.graphics.Color.White)
                                Spacer(Modifier.height(10.dp)); Text(d.second, fontSize = 14.sp, color = if (light) androidx.compose.ui.graphics.Color.DarkGray else androidx.compose.ui.graphics.Color.LightGray)
                                Spacer(Modifier.height(16.dp)); Text("知道了", fontSize = 14.sp, color = androidx.compose.ui.graphics.Color(0xFF22C55E), modifier = Modifier.align(Alignment.End))
                            } } }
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
            "leak-expanded" -> rule.onAllNodesWithText("DNS", substring = true)[0].performClick() // v162 标题已去泄漏二字/英文同口径
            "leak-v99", "leak-v99-nobase" -> {
                rule.onAllNodesWithText("DNS", substring = true)[0].performClick()
                rule.mainClock.advanceTimeBy(500)
                rule.onAllNodesWithText("WebRTC", substring = true)[0].performClick()
            }
            "leak-dns-v4", "leak-dns-warn-v4", "leak-dns-v5", "leak-dns-warn-v5", "leak-dns-v6" -> {
                rule.onAllNodesWithText("DNS", substring = true)[0].performClick()
                rule.mainClock.advanceTimeBy(500)
                rule.onAllNodesWithText(if (LangEn) "Resolver list" else "解析器列表", substring = true)[0].performClick()
            }
            "hist-v5" -> {
                // 点折线图最左数据点出游标浮窗（20:23 洛杉矶）
                rule.mainClock.advanceTimeBy(1000)
                rule.onRoot().performTouchInput { click(androidx.compose.ui.geometry.Offset(180f, 800f)) }
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                rule.onRoot().performTouchInput { click(androidx.compose.ui.geometry.Offset(180f, 800f)) }
            }
            "ip-expanded" -> rule.onNodeWithText(if (LangEn) "IP details" else "IP 详情").performClick()
            "ip-expanded-bottom" -> { // v169 展开后滑到底核来源行均衡折行
                rule.onNodeWithText(if (LangEn) "IP details" else "IP 详情").performClick()
                rule.mainClock.advanceTimeBy(800)
                repeat(3) {
                    rule.onRoot().performTouchInput { swipeUp(startY = height * 0.75f, endY = height * 0.25f, durationMillis = 300) }
                    rule.mainClock.advanceTimeBy(500)
                    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                }
            }
            "svc-v171" -> { // v171 滑到网站测通卡并展开核降高
                repeat(2) {
                    rule.onRoot().performTouchInput { swipeUp(startY = height * 0.75f, endY = height * 0.25f, durationMillis = 300) }
                    rule.mainClock.advanceTimeBy(500)
                    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                }
                rule.onNodeWithText(if (LangEn) "Site reachability" else "网站测通").performClick()
                rule.mainClock.advanceTimeBy(800)
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            }
            "leak-rtc" -> { rule.onAllNodesWithText("WebRTC", substring = true)[0].performClick(); rule.mainClock.advanceTimeBy(500) } // v159 英文WebRTC详情核
            "mask-on", "mask-show" -> { rule.onAllNodesWithText("IPv6", substring = true)[0].performClick(); rule.mainClock.advanceTimeBy(500); rule.onNodeWithText("IP 详情").performClick() }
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
        if (page == "live-curve") {
            // 喂累计 MB 增量模拟正式下载→上传，采样器每150ms求区间速率；真实 sleep 对齐 nanoTime dt
            rule.mainClock.advanceTimeBy(600)
            fun feed(rates: List<Double>) {
                var lastFeedT = System.nanoTime()
                for (r in rates) {
                    Thread.sleep(150)
                    // 按实际流逝时间喂累计MB，区间速率=设定速率，不被 sleep/调度抖动造出假 dip
                    val nowT = System.nanoTime()
                    captured?.gauge?.let { it.mb += r * ((nowT - lastFeedT) / 1e9) / 8.0 }
                    lastFeedT = nowT
                    rule.mainClock.advanceTimeBy(150)
                    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                }
            }
            // 下载：爬升后平稳高位自然波动（贴参考图下行）
            feed(listOf(28.0, 74.0, 128.0, 166.0, 186.0, 194.0, 188.0, 197.0, 191.0, 183.0,
                        190.0, 198.0, 193.0, 185.0, 189.0, 196.0, 192.0, 187.0, 195.0, 190.0,
                        184.0, 191.0, 197.0, 189.0, 186.0, 194.0, 192.0, 188.0, 196.0, 191.0,
                        185.0, 190.0, 198.0, 193.0, 187.0, 192.0, 189.0, 195.0, 190.0, 189.5))
            captured?.apply { downText.setText("189.5"); gauge.setSpeed(0.0)
                phaseText.setText("测上传中（洛杉矶 Sharktech站，自适应 8 路，约 8 秒）…"); gauge.mb = 0.0 }
            rule.mainClock.advanceTimeBy(300)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            // 上传：起伏明显（贴参考图上行），截图停在上传进行中，下载曲线保留本次
            feed(listOf(9.0, 26.0, 48.0, 66.0, 58.0, 41.0, 36.0, 44.0, 62.0, 79.0,
                        84.0, 71.0, 52.0, 43.0, 47.0, 58.0, 66.0, 61.0, 54.0, 63.0,
                        74.0, 88.0, 82.0, 69.0, 57.0, 64.0, 72.4))
            // 切完成态停采样器（与真机一致：测完保留本次曲线），防截图前推进时钟喂出衰减假尾巴
            captured?.apply { upText.setText("72.4"); gauge.setSpeed(72.4); running = false
                gauge.setTesting(false); phaseText.setText("测速完成 · 延迟良好"); startBtn.setText("重新测速") }
            rule.mainClock.advanceTimeBy(300)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
        if (page == "upload-curve-v6") {
            rule.mainClock.advanceTimeBy(600)
            fun feed6(rates: List<Double>) {
                var lastFeedT = System.nanoTime()
                for (r in rates) {
                    Thread.sleep(150)
                    val nowT = System.nanoTime()
                    captured?.gauge?.let { it.mb += r * ((nowT - lastFeedT) / 1e9) / 8.0 }
                    lastFeedT = nowT
                    rule.mainClock.advanceTimeBy(150)
                    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                }
            }
            // 下载爬升平稳后收尾衰减近0（真机根因样本），最终80.6
            feed6(listOf(20.0, 45.0, 70.0, 88.0, 96.0, 92.0, 98.0, 90.0, 95.0, 88.0, 50.0, 18.0, 4.0, 0.0))
            captured?.apply { downText.setText("80.6"); gauge.setSpeed(68.8)
                phaseText.setText("测上传中（洛杉矶 Sharktech站，自适应 8 路，约 8 秒）…"); gauge.mb = 0.0 }
            rule.mainClock.advanceTimeBy(300)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            // 上传区间速率山包回落（末端低位），展示值68.8；累计约20MB
            feed6(listOf(24.0, 44.0, 66.0, 84.0, 92.0, 74.0, 56.0, 42.0, 38.0, 48.0,
                         62.0, 70.0, 58.0, 44.0, 40.0, 50.0, 60.0, 54.0, 48.0, 46.0))
            captured?.gauge?.setSpeed(68.8)
            rule.mainClock.advanceTimeBy(300)
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        }
        if (page.startsWith("done")) {
            // 喂几个速度点让表盘折线成形，再切完成态出中心结论+本次曲线
            rule.mainClock.advanceTimeBy(600)
            fun pump() { org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle(); rule.mainClock.advanceTimeBy(400) }
            if (page == "done-curve" || page == "done-curve-dialog" || page == "done-v149") {
                // v7完成态曲线只显本次采样：预览先真实喂下载/上传采样再切完成（与真机一致）
                fun feed7(rates: List<Double>) {
                    var lastT = System.nanoTime()
                    for (r in rates) {
                        Thread.sleep(150)
                        val nowT = System.nanoTime()
                        captured?.gauge?.let { it.mb += r * ((nowT - lastT) / 1e9) / 8.0 }
                        lastT = nowT
                        rule.mainClock.advanceTimeBy(150)
                        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                    }
                }
                feed7(if (page == "done-v149") listOf(60.0, 120.0, 165.0, 180.0, 186.0, 182.0, 188.0, 184.0, 181.0, 185.0, 182.9) else listOf(40.0, 95.0, 150.0, 178.0, 190.0, 186.0, 194.0, 188.0, 183.0, 191.0, 187.0, 183.3))
                captured?.apply { downText.setText(if (page == "done-v149") "182.9" else "183.3"); gauge.setSpeed(0.0); gauge.mb = 0.0
                    phaseText.setText("测上传中（洛杉矶 Sharktech站，自适应 8 路，约 8 秒）…") }
                rule.mainClock.advanceTimeBy(300); org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                feed7(if (page == "done-v149") listOf(25.0, 58.0, 76.0, 84.0, 79.0, 74.0, 78.0, 80.2) else listOf(20.0, 55.0, 88.0, 104.0, 112.0, 108.0, 115.0, 106.0, 110.0, 107.9))
                captured?.apply { running = false; upText.setText(if (page == "done-v149") "80.2" else "107.9"); gauge.setSpeed(96.0); gauge.setTesting(false)
                    phaseText.setText("测速完成 · 延迟偏高 · 上传Sharktech站") }; pump()
                if (page == "done-curve-dialog") {
                    rule.mainClock.advanceTimeBy(600)
                    rule.onNodeWithContentDescription("游戏 偏高").performClick()
                    rule.mainClock.advanceTimeBy(600)
                    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
                }
            } else {
            captured?.gauge?.setSpeed(35.0); pump()
            captured?.gauge?.setSpeed(48.0); pump()
            captured?.gauge?.setSpeed(54.1); pump()
            }
            captured?.apply { running = false; gauge.setTesting(false); phaseText.setText("测速完成") }; pump()
            if (page == "done-bubble") { // v167 点视频场景图标展开气泡
                rule.mainClock.advanceTimeBy(600)
                rule.onNodeWithContentDescription(if (LangEn) "Video 4K" else "视频 4K").performClick()
                rule.mainClock.advanceTimeBy(600)
                org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            }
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
