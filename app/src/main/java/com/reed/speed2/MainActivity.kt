package com.reed.speed2

import android.content.pm.ActivityInfo
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.*

// v36 背景三档：色板改状态变量，切换时读色处自动重组/重绘，浅色全页适配
var LightMode by mutableStateOf(false)
var AmoledMode by mutableStateOf(false) // v158 纯黑AMOLED档
var IpHiddenUi by mutableStateOf(true) // v147 遮蔽出口IP可观察状态，设置切换立即生效
// v148 波形采样上提文件级持有：原 downLive/upLive 是 SpeedPage 内 remember，
// HorizontalPager 切到检测页后测速页被回收（beyondViewportPageCount 默认0），
// 滑回重组采样点全丢、波形消失。文件级状态不随页面回收丢失。
var DownLiveUi by mutableStateOf<List<Float>>(emptyList())
var UpLiveUi by mutableStateOf<List<Float>>(emptyList())
var WaveWasRunning = false // v148 只在 false->true 跳变清曲线，切页重进不误清
fun maskExitIp(ip: String?): String? {
    if (ip.isNullOrEmpty() || !IpHiddenUi) return ip
    val v = ip.trim()
    if (v.contains(":")) { // IPv6 保留前两组，其余打码
        val groups = v.split(":").filter { it.isNotEmpty() }
        if (groups.size < 2) return v
        return groups[0] + ":" + groups[1] + ":*:*:*:*:*:*"
    }
    val parts = v.split(".")
    return if (parts.size == 4) parts[0] + "." + parts[1] + ".*.*" else v
}
fun maskIpsInText(text: String): String { // v147 判定文案内嵌出口地址打码（复制报告不走这里）
    if (!IpHiddenUi) return text
    var out = Regex("""\b(?:\d{1,3}\.){3}\d{1,3}\b""").replace(text) { maskExitIp(it.value) ?: it.value }
    out = Regex("""(?i)\b(?:[0-9a-f]{1,4}:){2,7}[0-9a-f]{1,4}\b""").replace(out) { maskExitIp(it.value) ?: it.value }
    return out
}
// 天蓝试版：颜色统一走 Theme.kt SkyTheme
var Bg by mutableStateOf(SkyTheme.DarkBg); var CardC by mutableStateOf(SkyTheme.DarkCard); var CardLow by mutableStateOf(SkyTheme.DarkCardLow)
var OnS by mutableStateOf(SkyTheme.DarkText); var Muted by mutableStateOf(SkyTheme.DarkMuted); var Accent by mutableStateOf(SkyTheme.Primary)
var Tertiary by mutableStateOf(SkyTheme.Upload); var Green by mutableStateOf(SkyTheme.StatusGood); var Amber by mutableStateOf(SkyTheme.StatusWarn)
var RedC by mutableStateOf(SkyTheme.StatusBad); var Track by mutableStateOf(SkyTheme.DarkBorder); var GradA by mutableStateOf(SkyTheme.Primary); var GradB by mutableStateOf(SkyTheme.Primary)
var CyberGreen by mutableStateOf(SkyTheme.StatusGood); var CyberTeal by mutableStateOf(SkyTheme.Primary)
var CyberIndigo by mutableStateOf(SkyTheme.Upload); var CyberPurple by mutableStateOf(SkyTheme.Upload)
var Overlay by mutableStateOf(Color.White); var ChipBg by mutableStateOf(SkyTheme.DarkCard)
var NavSel by mutableStateOf(SkyTheme.Primary.copy(alpha = 0.14f)); var PopupBg by mutableStateOf(SkyTheme.DarkCard)
var BorderC by mutableStateOf(SkyTheme.DarkBorder)
// v141 删未使用的液态玻璃阴影/高光描边死代码（liquidGlass/glassBorder 全界面无调用），卡片只走 solidCard 实色+单层细描边

// v93 卡片实色：三页卡片去玻璃（无 backdrop 模糊/折射/高光边），改不透明实色面；
// 比例/大小/布局/表盘/按钮全不动（按钮仍 liquidGlass）。半透明色值按原观感落成实色：
// 浅色白卡取白、染色卡保留色相，深色半透明染色与底色混合成暗色实面，不透背景色晕。
// v141 半透明色按 alpha 与基底混合落不透明实色（浅色语义 tint 不再 copy alpha=1 变全饱和）
@Composable fun solidColor(surface: Color, base: Color = Bg): Color = when {
    surface.alpha >= 0.99f -> surface
    else -> lerp(base, surface.copy(alpha = 1f), surface.alpha)
}

@Composable fun Modifier.solidCard(radius: androidx.compose.ui.unit.Dp, surface: Color): Modifier {
    return this.background(solidColor(surface), RoundedCornerShape(radius))
        .border(0.5.dp, BorderC, RoundedCornerShape(radius)) // v141 单层0.5dp细描边，不叠阴影/高光
}

// v103 非对称圆角（网格外角圆弧/内角四方）实色面
@Composable fun Modifier.solidCard(shape: RoundedCornerShape, surface: Color,
                                    borderColor: Color = BorderC, base: Color = Bg,
                                    borderWidth: androidx.compose.ui.unit.Dp = 0.5.dp): Modifier {
    return this.background(solidColor(surface, base), shape).border(borderWidth, borderColor, shape)
}

fun applyPalette(light: Boolean, amoled: Boolean = false) {
    LightMode = light
    AmoledMode = amoled && !light
    if (light) {
        Bg = SkyTheme.LightBg; CardC = SkyTheme.LightCard; CardLow = SkyTheme.LightCardLow
        OnS = SkyTheme.LightText; Muted = SkyTheme.LightMuted; Accent = SkyTheme.LightPrimary
        Tertiary = SkyTheme.LightUpload; Green = SkyTheme.LightGood; Amber = SkyTheme.LightWarn
        RedC = SkyTheme.LightBad; Track = SkyTheme.LightBorder; GradA = SkyTheme.LightPrimary; GradB = SkyTheme.LightPrimary
        CyberGreen = SkyTheme.LightGood; CyberTeal = SkyTheme.LightPrimary
        CyberIndigo = SkyTheme.LightUpload; CyberPurple = SkyTheme.LightUpload
        Overlay = Color(0xFF334155); ChipBg = Color(0xFFEAF3FA)
        NavSel = SkyTheme.LightPrimary.copy(alpha = 0.14f); PopupBg = Color.White
        BorderC = SkyTheme.LightBorder
    } else if (amoled) { // v163 纯黑AMOLED特调：灰白文字防发晕、主/状态色降饱和、表面近黑阶梯分层（见 Theme.kt）
        Bg = SkyTheme.AmoledBg; CardC = SkyTheme.AmoledCard; CardLow = SkyTheme.AmoledCardLow
        OnS = SkyTheme.AmoledText; Muted = SkyTheme.AmoledMuted; Accent = SkyTheme.AmoledPrimary
        Tertiary = SkyTheme.AmoledUpload; Green = SkyTheme.AmoledGood; Amber = SkyTheme.AmoledWarn
        RedC = SkyTheme.AmoledBad; Track = SkyTheme.AmoledBorder; GradA = SkyTheme.AmoledPrimary; GradB = SkyTheme.AmoledPrimary
        CyberGreen = SkyTheme.AmoledGood; CyberTeal = SkyTheme.AmoledPrimary
        CyberIndigo = SkyTheme.AmoledUpload; CyberPurple = SkyTheme.AmoledUpload
        Overlay = SkyTheme.AmoledText; ChipBg = SkyTheme.AmoledCard
        NavSel = SkyTheme.AmoledPrimary.copy(alpha = 0.14f); PopupBg = SkyTheme.AmoledPopup
        BorderC = SkyTheme.AmoledBorder
    } else {
        Bg = SkyTheme.DarkBg; CardC = SkyTheme.DarkCard; CardLow = SkyTheme.DarkCardLow
        OnS = SkyTheme.DarkText; Muted = SkyTheme.DarkMuted; Accent = SkyTheme.Primary
        Tertiary = SkyTheme.Upload; Green = SkyTheme.StatusGood; Amber = SkyTheme.StatusWarn
        RedC = SkyTheme.StatusBad; Track = SkyTheme.DarkBorder; GradA = SkyTheme.Primary; GradB = SkyTheme.Primary
        CyberGreen = SkyTheme.StatusGood; CyberTeal = SkyTheme.Primary
        CyberIndigo = SkyTheme.Upload; CyberPurple = SkyTheme.Upload
        Overlay = Color.White; ChipBg = SkyTheme.DarkCard
        NavSel = SkyTheme.Primary.copy(alpha = 0.14f); PopupBg = SkyTheme.DarkCard
        BorderC = SkyTheme.DarkBorder
    }
}

// v26 全局滚动底留白：底部按钮栏52 + 底部导航64 + 16，最后一项完整可见
val SCROLL_BOTTOM_PAD = 16.dp // v142 四段式：滚动区下边界停在按钮栏上方，底部只留正常16dp内边距，不再估算浮层占位

// v103 全界面卡片标准间距 6dp 细缝（参考图网格纪律，用户定不要太大）：
// 四卡/六卡/网站网格横竖同距，三页卡片列纵距同走此值，不再各页 9/5/6 各行其是
val CardGap = 6.dp

// v103 网格拼合圆角：外圈四角大圆弧、中间内角近直角（走边圆弧、中间四方），
// 六卡/四卡拼成一整块；只借排版纪律，主题与语义色不变
fun gridCardShape(row: Int, col: Int, rows: Int, cols: Int): RoundedCornerShape {
    val outer = 16.dp; val inner = 4.dp
    return RoundedCornerShape(
        topStart = if (row == 0 && col == 0) outer else inner,
        topEnd = if (row == 0 && col == cols - 1) outer else inner,
        bottomStart = if (row == rows - 1 && col == 0) outer else inner,
        bottomEnd = if (row == rows - 1 && col == cols - 1) outer else inner)
}

// v27 可滚动区域顶/底 24dp 渐隐遮罩：放在 verticalScroll 之前，遮罩固定在视口边缘，
// 内容滚到边缘时向背景色渐隐，不被硬切；只绘制不拦截触摸。
fun Modifier.scrollFade(state: ScrollState): Modifier = this.drawWithContent {
    drawContent()
    // v30 未滚动时不画遮罩：首屏数值/卡片不被渐隐吃掉；滚动后边缘才渐隐防硬切
    // v74 顶部渐隐残边一并去掉，滚动不裁切；底部靠 SCROLL_BOTTOM_PAD 留滚动余量
}

// v24 泄露页动效开关（低端机可关）：雷达扩散/扫描线/卡片弹跳
object LeakFx {
    const val ENABLE_RADAR = true
    const val ENABLE_SCAN = true
    const val ENABLE_CARD_BOUNCE = true
    const val RADAR_RINGS = 3
    const val RADAR_PERIOD_MS = 2400
    const val RADAR_PERIOD_RUNNING_MS = 1200
    const val SCAN_PERIOD_MS = 1800
}

// 全界面统一一个 infiniteTransition；各处只在绘制阶段读 State，不触发重组。
// 待机/完成 4s 缓慢呼吸，测速中 1.5s 加快（亮度增强在绘制处按 running 叠加）。
class Breath(val pulse: State<Float>, val shimmer: State<Float>, val dot: State<Float>, val flow: State<Float>,
             val reducedMotion: Boolean = false)

// v43 系统减少动态效果：Android「移除动画」会把 animator duration scale 置 0，
// 开发者选项动画缩放 0.5x 及以下也按减少动态处理。装饰性呼吸/流光/旋转全部静止，
// 只保留真实数据驱动的指针与数值变化。
@Composable fun rememberBreath(running: Boolean, reducedMotion: Boolean = false): Breath {
    if (reducedMotion) {
        val pulse = remember { mutableFloatStateOf(0.5f) }
        val shimmer = remember { mutableFloatStateOf(0f) }
        val dot = remember { mutableFloatStateOf(0.5f) }
        val flow = remember { mutableFloatStateOf(0f) }
        return remember(pulse, shimmer, dot, flow) { Breath(pulse, shimmer, dot, flow, true) }
    }
    val tr = rememberInfiniteTransition(label = "breath")
    val dur = if (running) 1800 else 4000 // v43 测速中呼吸略放慢，减持续高强度动画
    val pulse = tr.animateFloat(0f, 1f, infiniteRepeatable(tween(dur, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "pulse")
    val shimmer = tr.animateFloat(0f, 1f, infiniteRepeatable(tween(5200, easing = LinearEasing), RepeatMode.Restart), label = "shimmer")
    val dot = tr.animateFloat(0f, 1f, infiniteRepeatable(tween(if (running) 1400 else 2400, easing = FastOutSlowInEasing), RepeatMode.Restart), label = "dot")
    val flow = tr.animateFloat(0f, 360f, infiniteRepeatable(tween(14000, easing = LinearEasing), RepeatMode.Restart), label = "flow")
    return remember(pulse, shimmer, dot, flow) { Breath(pulse, shimmer, dot, flow, false) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        // v102 小屏不横屏、大屏横屏自适应：手机(<600dp)锁竖屏，平板(>=600dp)放行横竖
        requestedOrientation = if (resources.configuration.smallestScreenWidthDp < 600)
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        // v130 顶栏与手机状态栏无分界：状态栏透明、内容边到边，页面背景/环境光延展到状态栏后过渡自然；底栏不动
        androidx.core.view.WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT; window.navigationBarColor = 0xFF0B0F14.toInt()
        window.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0xFF0B0F14.toInt()))
        setContent { App() }
    }
}

fun copy(ctx: Context, label: String, text: String) {
    val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(ctx, S.copied, Toast.LENGTH_SHORT).show()
}

// 沉浸试版v5（Reed选A）：顶部绿晕拉长淡出。原顶栏径向光晕半径0.75屏宽、被顶栏段高裁切，
// 段底alpha未归零+1px分割线，与下方无光晕页底形成明显分界。现半径拉长至1.55屏宽、
// 多停靠点平滑衰减，顶栏与滚动页底共用同一圆心（页底圆心上移顶栏实测高）连续绘制，
// 光晕自然溶进黑底无分界；浅色同理极淡续接。
fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTopGlow(centerY: Float, peak: Float, base: Color = SkyTheme.Primary) {
    val r = size.width * 1.55f
    drawCircle(Brush.radialGradient(
        0f to base.copy(alpha = peak),
        0.35f to base.copy(alpha = peak * 0.55f),
        0.65f to base.copy(alpha = peak * 0.22f),
        1f to Color.Transparent,
        center = Offset(size.width / 2f, centerY), radius = r),
        r, Offset(size.width / 2f, centerY))
}

// v97 环境暗光层（原 v48 弥散光斑抽出，数值不变）：只顶部一圈随上传态
// 橄榄绿→极淡靛灰蓝，底色渐变顶端同步微偏；其余两圈与下载态全保持 v96。
@Composable fun AmbientGlow(uploading: Boolean, modifier: Modifier = Modifier) {
    val topGlow by animateColorAsState(
        when {
            uploading && LightMode -> Color(0xFFA78BFA).copy(alpha = 0.18f) // v143 上传环境光与卡片蓝紫统一
            uploading -> (if (AmoledMode) SkyTheme.AmoledUpload else SkyTheme.Upload).copy(alpha = 0.20f) // v163 纯黑上传光晕降饱和
            LightMode -> Color.Transparent // v141 环境光收弱，卡隙不再显光斑残影
            else -> Color.Transparent // v141 顶部微光收弱
        }, tween(900, easing = FastOutSlowInEasing), label = "topGlow")
    val topBase by animateColorAsState(
        when {
            uploading && LightMode -> Color(0xFFF0F7FC)
            uploading -> Bg
            LightMode -> Color(0xFFF0F7FC)
            else -> Bg
        }, tween(900, easing = FastOutSlowInEasing), label = "topBase")
    Canvas(modifier) {
        if (LightMode) {
            drawRect(Bg)
            // 沉浸试版v5：拉长淡出多停靠点，溶进底色无分界
            
        } else {
            // v136 深色纵向渐变 #0B1110→#090D10→#080B0E，顶部居中翠绿径向微光
            drawRect(Bg)
            
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun App() {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showSettings by remember { mutableStateOf(false) }
    // v158 背景四档：0 跟随 / 1 浅色 / 2 深色 / 3 纯黑AMOLED，记住选择
    var themeMode by remember { mutableIntStateOf(ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).getInt("theme_mode", 0)) }
    val dark = when (themeMode) { 1 -> false; 2, 3 -> true; else -> isSystemInDarkTheme() }
    val amoled = themeMode == 3
    // v158 语言三档：0 跟随系统 / 1 中文 / 2 English，记住选择，切换即时生效
    var langMode by remember { mutableIntStateOf(ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).getInt("lang_mode", 0)) }
    LangEn = when (langMode) { 1 -> false; 2 -> true
        else -> !java.util.Locale.getDefault().language.startsWith("zh") }
    // v43 读系统动画缩放；每秒复查一次（值不变不触发重组），从系统设置回来即生效
    var animatorScale by remember { mutableFloatStateOf(
        Settings.Global.getFloat(ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)) }
    LaunchedEffect(Unit) {
        while (true) {
            animatorScale = Settings.Global.getFloat(
                ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
            delay(1000)
        }
    }
    val reducedMotion = animatorScale <= 0.5f
    applyPalette(!dark, amoled)
    val act = ctx as? android.app.Activity
    LaunchedEffect(dark, amoled) {
        val c = when { amoled -> 0xFF000000.toInt(); dark -> 0xFF0B0F14.toInt(); else -> 0xFFF0F7FC.toInt() }
        act?.window?.statusBarColor = android.graphics.Color.TRANSPARENT // v130 状态栏透明无分界，底栏颜色保持
        act?.window?.navigationBarColor = c
        act?.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(c)) // v145 浅色顶带残留修复
        act?.window?.let { w ->
            val ctrl = androidx.core.view.WindowCompat.getInsetsController(w, w.decorView)
            ctrl.isAppearanceLightStatusBars = !dark; ctrl.isAppearanceLightNavigationBars = !dark
        }
    }
    val engine = remember {
        Engine(ctx, object : Engine.Listener {
            override fun onUi(key: String) { tick++ }
            override fun onDialog(t: String, m: String) { dialog = t to m }
        })
    }
    IpHiddenUi = engine.ipHidden // v147 与持久化遮蔽状态同步
    LaunchedEffect(Unit) { engine.refreshNet(); engine.refreshHistory() } // v126 不自动检测：首卡等按钮
    @Suppress("UNUSED_EXPRESSION") tick
    MaterialTheme(colorScheme = if (dark) darkColorScheme(background = Bg, surface = CardC, onSurface = OnS, primary = Accent) else lightColorScheme(background = Bg, surface = CardC, onSurface = OnS, primary = Accent)) {
        // v17 滑动过界填充：过界辉光改背景色 Bg，滚动到底/过界时底部空白不露异色
        CompositionLocalProvider(LocalOverscrollConfiguration provides OverscrollConfiguration(glowColor = Bg)) {
        Surface(Modifier.fillMaxSize(), color = Bg, tonalElevation = 0.dp, shadowElevation = 0.dp) { // v141 根面零阴影
            Box(Modifier.fillMaxSize()) {
                // v97 顶部环境暗光随阶段：下载/空闲橄榄绿，上传切极淡靛灰蓝（900ms 与表盘同速渐变）
                // v142 四段式：去掉全屏环境光浮层，各段实色背景自带，滚动内容不穿到顶栏/按钮栏背后
                Column(Modifier.fillMaxSize()) { // v142 严格四段式垂直流：TopBar/Scrollable(weight1)/BottomActionBar/BottomNavBar(自带navigationBarsPadding)，无浮层叠加
                    // 测速或泄露检测进行中呼吸加快，空闲慢呼吸（复用同一套动画驱动）
                    val breath = rememberBreath(engine.running || engine.leakRunning, reducedMotion)
                    val pager = rememberPagerState(pageCount = { 2 })
                    // v130 顶栏滚动收起：两页滚动状态上提，当前页滚过阈值标题区收成一行
                    val speedScroll = rememberScrollState()
                    val ipScroll = rememberScrollState()
                    // v142 TopBar 独立占位行：实色不透明+1px底分割线，高度恒定不随滚动收起（收起改高是第二页跳动来源）
                    // v142加项1 顶栏与状态栏无缝：状态栏区并入TopBar段，同一底色+顶部居中翠绿微光连续渐变，不再独立纯黑矩形切断微光
                    var topBarH by remember { mutableFloatStateOf(0f) } // 沉浸试版v5 页底光晕续接用顶栏实测高
                    Box(Modifier.fillMaxWidth().onSizeChanged { topBarH = it.height.toFloat() }.drawBehind {
                        drawRect(Bg)
                        // 沉浸试版v5（A）：拉长淡出，与页底同一圆心连续，无分割线无分界
                        // 天蓝试版去顶部绿渐变，纯色背景
                    }.statusBarsPadding().padding(horizontal = 16.dp)) { TopHeader(engine, false) { showSettings = true } }
                    val scope = rememberCoroutineScope()
                    // v35 左右滑动流畅过渡：吸附阈值降到 0.35 更跟手，吸附改软弹簧（阻尼 0.88/刚度 220）
                    // 不再硬停；页间留 8dp 间隙，滑动时两页不贴边硬切
                    Box(Modifier.weight(1f)) {
                    HorizontalPager(pager, Modifier.fillMaxSize().clipToBounds(), // v132 裁剪页外绘制，两页不重叠穿透
                        beyondViewportPageCount = 1, // v148 两页预组合：滑动中途不再首次组合检测页（掉帧重影/叠字来源），测速页不回收采样不断
                        pageSpacing = 8.dp,
                        flingBehavior = PagerDefaults.flingBehavior(pager,
                            snapPositionalThreshold = 0.35f,
                            snapAnimationSpec = spring(dampingRatio = 0.88f, stiffness = 220f))) { page ->
                        // v132 撤页面缩放+半透明淡入（两页穿透叠字根源），整页不透明平移并裁剪到页界
                        // v138 每页不透明渐变底+裁剪：滑动时相邻页文字不穿透叠字（v136 半透明卡面复发）
                        // v140 页底全宽贴边+上下羽化：原页底内缩16dp的直角矩形硬切顶部环境光晕，
                        // 左/上边缘外侧光晕与页内平底形成L形裁剪残留白边（检测首卡/测速表盘区左上角）；
                        // 现页底贴屏幕左右边、顶部64dp/底部40dp alpha渐入融回光晕，中段仍不透明防穿透，
                        // 内容16dp内边距不变
                        Box(Modifier.fillMaxSize().clipToBounds().drawBehind {
                            drawRect(Bg)
                            // 沉浸试版v5：续接顶栏光晕（圆心上移顶栏高），跨段连续溶进黑底
                            // 天蓝试版去顶部绿渐变
                        }) {
                            Box(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                                when (page) {
                                    0 -> SpeedPage(engine, breath, speedScroll) { dialog = it }
                                    else -> IpPage(engine, breath, ipScroll) { dialog = it } // v114 IP与安全整合页
                                }
                            }
                        }
                    }
                    // v142 渐变遮罩已移除：滚动区物理下边界即按钮栏上沿，末项不被压暗/压糊
                    }
                    // 底栏按钮区高度随滑动位置连续插值（0/60/62dp）：原先 currentPage 过半页瞬间跳高，
                    // pager 高度突变把下方小卡顶向长条卡显重叠；现在跟手平滑，下方卡不跳不叠
                    // v136 两页主按钮统一固定底栏正上方（48dp/圆角16），高度恒定滑动不跳
                    // v142 BottomActionBar 独立占位行：实色+顶分割线，上下10dp；按钮按settledPage切换不中途翻字
                    Box(Modifier.fillMaxWidth().background(Bg).drawWithContent {
                        drawLine(if (LightMode) Color.Black.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.05f),
                            Offset(0f, 0.5f), Offset(size.width, 0.5f), 1f); drawContent()
                    }.padding(horizontal = 16.dp, vertical = 10.dp)) { BottomBar(engine, pager.settledPage, breath) }
                    // 点底栏切页同样走软弹簧，与手势吸附同手感
                    // v100 横屏底栏限宽居中，选中态不拉成宽带；竖屏原样
                    val cfg = androidx.compose.ui.platform.LocalConfiguration.current
                    // v142 BottomNavBar 独立占位行：实色背景延展进手势条安全区，内容navigationBarsPadding避让
                    Box(Modifier.fillMaxWidth().background(Bg)
                        .navigationBarsPadding().padding(horizontal = 16.dp)) {
                    if (cfg.screenWidthDp > cfg.screenHeightDp) {
                        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Box(Modifier.widthIn(max = 560.dp)) {
                                BottomNav(pager) { scope.launch { pager.animateScrollToPage(it, animationSpec = spring(dampingRatio = 0.9f, stiffness = 200f)) } }
                            }
                        }
                    } else {
                        BottomNav(pager) { scope.launch { pager.animateScrollToPage(it, animationSpec = spring(dampingRatio = 0.9f, stiffness = 200f)) } }
                    }
                    }
                }
                AndroidView(factory = { c ->
                    WebView(c).apply {
                        alpha = 0f
                        settings.javaScriptEnabled = true; settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        addJavascriptInterface(object {
                            @JavascriptInterface fun onResult(json: String) {
                                engine.rtcResultJson = json; engine.rtcLatch?.countDown()
                            }
                        }, "AndroidRtc")
                        engine.rtcWebView = this
                    }
                }, Modifier.size(1.dp).alpha(0f))
                dialog?.let { (t, m) ->
                    // v30 设置/详情弹窗：深色面 + 分段标题加粗 + 行高放宽，不再一面长文墙
                    AlertDialog(onDismissRequest = { dialog = null },
                        containerColor = PopupBg, titleContentColor = OnS, textContentColor = Muted, tonalElevation = 0.dp, // v141 弹窗不透明零色调高度
                        title = { Text(L(t), fontSize = 18.sp, fontWeight = FontWeight.Bold) }, // v162 弹窗动态文案走L()
                        text = {
                            Column(Modifier.verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                L(m).split("\n\n").forEach { para ->
                                    val head = para.substringBefore("：", "")
                                    if (head.isNotEmpty() && head.length <= 8 && para.contains("：")) {
                                        Column {
                                            Text(head, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Accent)
                                            Spacer(Modifier.height(3.dp))
                                            Text(para.substringAfter("："), fontSize = 14.sp, color = Muted, lineHeight = 21.sp)
                                        }
                                    } else Text(para, fontSize = 14.sp, color = Muted, lineHeight = 21.sp)
                                }
                            }
                        },
                        confirmButton = { TextButton(onClick = { dialog = null }) {
                            Text(S.gotIt, color = Accent, fontWeight = FontWeight.Bold) } })
                }
                if (showSettings) {
                    AlertDialog(onDismissRequest = { showSettings = false },
                        containerColor = PopupBg, titleContentColor = OnS, textContentColor = Muted, tonalElevation = 0.dp, // v141 弹窗不透明零色调高度
                        title = { Text("FreePing v173", fontSize = 18.sp, fontWeight = FontWeight.Bold) },
                        text = {
                            Column(Modifier.verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(S.appearance, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Accent)
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CardLow)
                                    .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf(S.system, S.light, S.dark, S.pureBlack).forEachIndexed { i, label ->
                                        val sel = themeMode == i
                                        Box(Modifier.weight(1f).clip(RoundedCornerShape(9.dp))
                                            .background(if (sel) Brush.horizontalGradient(listOf(Accent, Accent)) else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)))
                                            .clickable {
                                                themeMode = i
                                                ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putInt("theme_mode", i).apply()
                                            }.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                            Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                                color = if (sel) SkyTheme.OnPrimary else Muted)
                                        }
                                    }
                                }
                                Text(S.language, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Accent)
                                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(CardLow)
                                    .padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    listOf(S.system, S.chinese, S.english).forEachIndexed { i, label ->
                                        val sel = langMode == i
                                        Box(Modifier.weight(1f).clip(RoundedCornerShape(9.dp))
                                            .background(if (sel) Brush.horizontalGradient(listOf(Accent, Accent)) else Brush.horizontalGradient(listOf(Color.Transparent, Color.Transparent)))
                                            .clickable {
                                                langMode = i
                                                ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putInt("lang_mode", i).apply()
                                            }.padding(vertical = 9.dp), contentAlignment = Alignment.Center) {
                                            Text(label, fontSize = 14.sp, fontWeight = FontWeight.Bold,
                                                color = if (sel) SkyTheme.OnPrimary else Muted)
                                        }
                                    }
                                }
                                // v160 测速模式：单线程开关（默认关=动态多路），记住选择，下次测速生效
                                var singleThread by remember { mutableStateOf(engine.singleThread) }
                                Text(S.speedMode, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Accent)
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) { Text(S.singleThreadLabel, color = OnS, fontSize = 14.sp); Text(S.singleThreadDesc, color = Muted, fontSize = 12.sp, lineHeight = 17.sp) }
                                    Switch(checked = singleThread, onCheckedChange = { singleThread = it; engine.singleThread = it; ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putBoolean("single_thread", it).apply() })
                                }
                                // v145 设置页4组真实功能：外观(上)/隐私/数据/关于，无死按钮
                                var ipHide by remember { mutableStateOf(engine.ipHidden) }
                                Text(S.privacy, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Accent)
                                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) { Text(S.maskExitIpLabel, color = OnS, fontSize = 14.sp); Text(S.maskDesc, color = Muted, fontSize = 12.sp) }
                                    Switch(checked = ipHide, onCheckedChange = { ipHide = it; engine.ipHidden = it; IpHiddenUi = it; ctx.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putBoolean("ip_hidden", it).apply() })
                                }
                                Text(S.dataGroup, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Accent)
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = { ctx.getSharedPreferences("history", Context.MODE_PRIVATE).edit().clear().apply(); engine.refreshHistory(); Toast.makeText(ctx, S.historyCleared, Toast.LENGTH_SHORT).show() }, modifier = Modifier.weight(1f)) { Text(S.clearHistory, fontSize = 13.sp) }
                                    OutlinedButton(onClick = { engine.clearBaselines(); Toast.makeText(ctx, S.baselineCleared, Toast.LENGTH_SHORT).show() }, modifier = Modifier.weight(1f)) { Text(S.clearBaselines, fontSize = 13.sp) }
                                }
                                Text(S.about, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Accent)
                                Text(S.aboutLine, color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                                // v159 英文模式整段英文说明，不再残留中文段落
                                val settingsParas = if (LangEn) S.settingsParasEn
                                    else SETTINGS.split("\n\n").drop(1).map { para ->
                                        val head = para.substringBefore("：", "")
                                        if (head.isNotEmpty() && head.length <= 8 && para.contains("："))
                                            head to para.substringAfter("：") else "" to para
                                    }
                                settingsParas.forEach { (head, body) ->
                                    if (head.isNotEmpty()) {
                                        Column {
                                            Text(head, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Accent)
                                            Spacer(Modifier.height(3.dp))
                                            Text(body, fontSize = 14.sp, color = Muted, lineHeight = 21.sp)
                                        }
                                    } else Text(body, fontSize = 14.sp, color = Muted, lineHeight = 21.sp)
                                }
                            }
                        },
                        confirmButton = { TextButton(onClick = { showSettings = false }) {
                            Text(S.gotIt, color = Accent, fontWeight = FontWeight.Bold) } })
                }
            }
        }
        }
    }
}

// v125 可展开卡头水波裁剪：卡头贴齐卡边（CardBox padDp=0、内边距移进卡头/内容），
 // 水波 clip 到卡片圆角（折叠四角16dp、展开上两角16dp下边直），不再是内缩直角矩形透出内卡。
fun Modifier.expandHeaderClick(open: Boolean, onClick: () -> Unit): Modifier =
    clip(RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp,
        bottomStart = if (open) 0.dp else 16.dp, bottomEnd = if (open) 0.dp else 16.dp))
        .clickable(onClick = onClick)

@Composable fun IconBtn(s: String, sizeDp: Int = 48, fontSp: Int = 18, onClick: () -> Unit) {
    Box(Modifier.size(sizeDp.dp).clip(CircleShape).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(s, fontSize = fontSp.sp, color = Muted)
    }
}

// v127 空态语义：没点检测不说查询/获取中；检测进行中才显示
fun Engine.ipDetecting(): Boolean = leakRunning || ipInfoRunning || running

// v130 顶栏改版（测速/检测通用）：去网络状态卡片与🙈，标题区两行——
// 第一行 FreePing+线性齿轮，第二行 14sp 灰白小字只显示网络状态（不显示检测/测速结果）；
// 圆点 VPN/代理已开绿、未开灰、无网红；滚动时收成一行，背景半透明深色（真模糊需 backdrop 采样内容层，此处半透明）。
@Composable fun TopHeader(e: Engine, collapsed: Boolean, onSettings: () -> Unit) {
    val net = (if (e.netLabel == "检测中…") S.networkChecking else e.netLabel)
        .replace("VPN 已开", "本机 VPN 已连接").replace("VPN 未开", "本机 VPN 未连接") // v136 与出口IP的VPN风险项区分语义
    val dotColor = when {
        net.contains("无连接") || net.contains("失败") -> RedC
        net.contains("VPN 已连接") -> CyberGreen
        else -> Muted
    }
    // v142 TopBar 实色恒定高：不随滚动收起/改高，分割线由外层段容器绘制
    Column(Modifier.fillMaxWidth() // v142加项1 顶栏内层透明，底色/微光由段容器统一绘制
        .padding(top = 12.dp, bottom = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("FreePing", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = OnS,
                modifier = Modifier.weight(1f))
            Box(Modifier.size(40.dp).clip(CircleShape).background(solidColor(CardC)).border(0.5.dp, BorderC, CircleShape)
                .clickable(onClick = onSettings), contentAlignment = Alignment.Center) {
                LineIcon("gear", Muted) // v136 圆形轻量容器+线性齿轮（无历史页能力，不加死按钮）
            }
        }
        run {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Canvas(Modifier.size(8.dp)) { drawCircle(dotColor, 4.dp.toPx(), center) }
                Spacer(Modifier.width(7.dp))
                Text(L(net), fontSize = 12.sp, color = Muted, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable fun BottomBar(e: Engine, page: Int, breath: Breath) {
    // v136 统一 CTA：测速/检测同位置同尺寸（全宽高48dp圆角16），三态视觉；逻辑不变
    Column(Modifier.fillMaxWidth().wrapContentWidth(Alignment.CenterHorizontally).widthIn(max = 800.dp)) {
        if (page == 0) {
            var cancelling by remember { mutableStateOf(false) }
            LaunchedEffect(e.running) { if (!e.running) cancelling = false }
            GradBtn(when {
                    cancelling -> S.cancellingDots
                    e.running -> S.testingTapStop
                    else -> L(e.startBtn.text).ifEmpty { S.startTest }
                }, false, breath, runningState = e.running || cancelling, enabled = !cancelling) {
                if (e.running) { cancelling = true; e.cancelTest() } else e.startTest()
            }
        } else {
            val doneN = listOf(e.dnsShield.state, e.rtcShield.state, e.ipv6Shield.state)
                .count { it != 0 && it != 4 }
            val everChecked = doneN > 0 || e.leakBtn.text.contains("重新")
            // v142加项3 进度内嵌按钮内部圆角填充（翠绿系），不再细黄线紧贴按钮底边；两页等高不跳
            val frac by animateFloatAsState(doneN / 3f, tween(450), label = "leakProg")
            GradBtn(when {
                    e.leakRunning -> if (LangEn) "Checking… ($doneN/3)" else "正在检测…（$doneN/3）"
                    everChecked -> S.recheck
                    else -> S.startCheck
                }, false, breath, runningState = e.leakRunning,
                enabled = !e.leakRunning, mutedRunning = true,
                progress = if (e.leakRunning) frac.coerceIn(0.04f, 1f) else null) {
                if (!e.leakRunning) { e.fetchIp(); e.runLeakCheck() }
            }
        }
        // v142加项3 进度已内嵌按钮，两页 CTA 等高无需占位
    }
}

// compact：双按钮/泄露页用，高 52dp、光晕贴边收敛（横向外扩 5dp、纵向 4dp），
// 不与相邻按钮/导航重叠糊连；非 compact（测速页）v19 外围光圈缩小贴边（横向6dp/纵向4dp、alpha调淡），不再厚光圈
@Composable fun GradBtn(text: String, danger: Boolean, breath: Breath, compact: Boolean = false,
                     whiteText: Boolean = false, shimmer: Boolean = !danger,
                     leading: String = "", spin: Boolean = false, doneGreen: Boolean = false,
                     enabled: Boolean = true, runningState: Boolean = false, mutedRunning: Boolean = false,
                     progress: Float? = null,
                     onClick: () -> Unit) {
    val h = 48.dp // v136 主按钮统一高48dp
    val rad = 16.dp // v136 圆角16dp
    // v43 按下反馈：轻微缩放+压暗（减少动态时只压暗不缩放）；enabled=false 时不可点防重复触发
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        if (pressed && enabled && !breath.reducedMotion) 1.03f else 1f, // 玻璃试版 深浅色按压膨胀
        tween(110), label = "btnPress")
    Box(Modifier.fillMaxWidth().height(h)
        .graphicsLayer {
            scaleX = pressScale; scaleY = pressScale
            alpha = when { !enabled && !runningState -> 0.72f; pressed -> 0.88f; else -> 1f }
        }
        // v58 去外扩光晕：上下外扩层被相邻间距裁成平头阴影、边缘不干净；改按钮内 1dp 细描边（见下），深浅色边缘都干净
        .clip(RoundedCornerShape(rad))
        // v94 按键实色：去 liquidGlass 玻璃折射/高光边缘，改不透明实色渐变；比例布局不动
        .background(when {
            danger -> Brush.horizontalGradient(listOf(Color(0xFF26262A), Color(0xFF1E1E21)))
            runningState -> Brush.horizontalGradient(listOf(Accent.copy(alpha = 0.10f), Accent.copy(alpha = 0.10f))) // 天蓝v2测速中淡底
            else -> Brush.horizontalGradient(listOf(if (LightMode) SkyTheme.LightPrimary.copy(alpha = 0.12f) else Accent.copy(alpha = 0.16f), if (LightMode) SkyTheme.LightPrimary.copy(alpha = 0.12f) else Accent.copy(alpha = 0.16f))) // 天蓝v6主按钮淡底无边框；v163 纯黑走 Accent 降饱和
        })
        .then(if (runningState) Modifier.border(1.dp, Accent.copy(alpha = 0.30f), RoundedCornerShape(rad)) else Modifier) // 天蓝v2按钮细边与四卡一致
        // v30 去斜向高光亮带：按钮只留渐变底+贴边呼吸光晕，不与仪表盘抢焦点
        .clickable(interactionSource = interaction, indication = LocalIndication.current,
            enabled = enabled, onClick = onClick), contentAlignment = Alignment.Center) {
        // v142加项3 按钮内进度填充：左起圆角翠绿填充，文字在其上
        // 天蓝v3填充直角矩形，圆角由按钮容器clip裁剪
        if (progress != null) Box(Modifier.align(Alignment.CenterStart)
            .fillMaxWidth(progress).fillMaxHeight()
            .background(Accent.copy(alpha = 0.22f)))
        // v27 白字固定 + 1dp 深色阴影，渐变亮处也读得清；v28 可带前置图标（刷新旋转）
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (leading.isNotEmpty()) {
                val rot = if (spin && !breath.reducedMotion) {
                    val tr = rememberInfiniteTransition(label = "btnSpin")
                    tr.animateFloat(0f, 360f, infiniteRepeatable(
                        tween(900, easing = LinearEasing), RepeatMode.Restart), label = "rot").value
                } else 0f
                Text(leading, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = if (LightMode) SkyTheme.LightPrimaryText else Accent, // 天蓝v6淡底配蓝字；v163 纯黑降饱和
                    modifier = Modifier.graphicsLayer { rotationZ = rot })
                Spacer(Modifier.width(8.dp))
            }
            if (danger) {
                Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp))
                    .background(if (AmoledMode) Color(0xFFE08A82) else Color(0xFFFF8A80))) // v96 炭灰底上红点提亮；v163 纯黑停止红降饱和
                Spacer(Modifier.width(8.dp))
            }
            Text(if (danger) text.removePrefix("■").trim() else text,
                fontSize = 16.sp, fontWeight = FontWeight.Bold,
                color = when {
                    danger -> if (AmoledMode) Color(0xFFE08A82) else Color(0xFFFF8A80) // v163 纯黑停止红降饱和
                    runningState -> if (mutedRunning) Muted else Accent // 天蓝v3检测中文字灰
                    else -> if (LightMode) SkyTheme.LightPrimaryText else Accent // 天蓝v6主按钮文字；v163 纯黑降饱和
                })
        }
    }
}

// 次级按钮：半透明深底 + 1dp 青紫细渐变描边（呼吸），不与主按钮抢饱和度
@Composable fun SecondaryBtn(text: String, breath: Breath, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(48.dp)
        .clip(RoundedCornerShape(16.dp))
        .solidCard(16.dp, if (LightMode) Color.White else CardC) // v94 次级按键实色去玻璃边缘
        .clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = OnS)
    }
}

@Composable fun CardBox(breath: Breath? = null, breathMax: Float = 0.28f, breathMin: Float = 0.12f,
                         feather: Boolean = false, glow: Boolean = false, padDp: Int = 16,
                         radial: Boolean = false,
                         content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth()
        .clip(RoundedCornerShape(16.dp))
        // v141 卡面干净统一：实色底+单层0.5dp细描边，去左上光晕与上下羽化叠层（残影来源）
        .background(solidColor(if (LightMode) Color.White else CardC), RoundedCornerShape(16.dp))
        // 沉浸试版v5 C：首卡卡内径向幕色渐变（环侧微亮向外溶开，与表盘/波形同语言）
        .drawBehind { if (radial) {
            val r = size.width * 0.78f; val ctr = Offset(size.width * 0.16f, size.height * 0.58f)
            val peak = 0f // 天蓝试版卡片纯色#141A22去径向渐变
            drawCircle(Brush.radialGradient(0f to Accent.copy(alpha = peak),
                0.45f to Accent.copy(alpha = peak * 0.45f), 1f to Color.Transparent,
                center = ctr, radius = r), r, ctr)
        } }
        .border(0.5.dp, BorderC, RoundedCornerShape(16.dp))
        .padding(padDp.dp), content = content)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable fun BottomNav(pager: PagerState, onPick: (Int) -> Unit) {
    // v136 轻量指示器：小胶囊只包图标（横20/纵4，翠绿18%底），去半屏大底块；顶部分割线
    val pos = pager.currentPage + pager.currentPageOffsetFraction
    Column(Modifier.fillMaxWidth()
        // v141 底栏不画整块底色（浅色白块/深色黑块残留），只留选中胶囊与顶部分割线
        .drawWithContent {
            drawContent()
            drawLine(if (LightMode) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.06f),
                Offset(0f, 0.5f), Offset(size.width, 0.5f), 1f)
        }
        .padding(bottom = 6.dp, top = 6.dp)) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val navW = minOf(maxWidth, 560.dp)
            Row(Modifier.width(navW).align(Alignment.Center)) {
                listOf("gauge" to S.speedTab, "shield" to S.checkTab).forEachIndexed { i, (icon, name) ->
                    val on = if (i == if (pos < 0.5f) 0 else 1) 1f else 0f
                    val fg = lerp(Muted, Accent, on)
                    Column(Modifier.weight(1f).clip(RoundedCornerShape(16.dp))
                        .clickable { onPick(i) }.padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.clip(RoundedCornerShape(50))
                            .background(Accent.copy(alpha = 0.14f * on))
                            .padding(horizontal = 20.dp, vertical = 4.dp),
                            contentAlignment = Alignment.Center) { LineIcon(icon, fg) }
                        Spacer(Modifier.height(2.dp))
                        Text(name, fontSize = 12.sp, fontWeight = FontWeight.Bold, color = fg)
                    }
                }
            }
        }
    }
}

// v96 上传主色浅紫蓝：深色 #A5B4FC、浅色加深 #5A54C7 保对比；与偏高黄/较差红彻底分开，表盘/曲线/卡片共用
fun uploadColor(): Color = when { LightMode -> SkyTheme.LightUpload; AmoledMode -> SkyTheme.AmoledUpload; else -> SkyTheme.Upload } // v163 纯黑上传紫降饱和 // v143 上传渐变起点，与卡片蓝紫同系
fun cardUploadColor(): Color = uploadColor() // v143 上传渐变终点=卡片边框/图标/折线色

// v43 阶段色定版：下载 #00CFFF / 上传 #A66BFF / 完成 #28D7A5。
// 仪表指针、刻度高亮、外圈辉光、盘内状态点共用此色，500ms 同步渐变。
// v46 浅色用同色相加深版（亮青/薄荷绿在白底发糊），深色保持定版色不变。
fun phaseColor(phase: String, running: Boolean): Color = when {
    phase.contains("完成") -> Accent // 天蓝v3完成态统一下载色，不残留上传紫
    phase.contains("取消") -> Muted
    phase.contains("失败") -> RedC
    phase.contains("上传") -> uploadColor()
    phase.contains("选站") || phase.contains("准备") -> Accent // 天蓝v2选站跟主题不落琥珀绿
    phase.contains("延迟") || phase.contains("预热") || phase.contains("探") -> Amber
    else -> Accent // 下载/完成天蓝主色
}
// v143 阶段渐变终点：下载 #22C55E→#4ADE80、上传 #60A5FA→#818CF8（终点即上传卡色）、延迟琥珀
fun phaseGradientEnd(phase: String, running: Boolean): Color = phaseColor(phase, running) // 天蓝试版同色 sweep alpha 渐变

// v62 延迟等级唯一阈值：仪表底部状态与延迟卡等级标签共用，<150 良好、150–300 偏高、>300 较差
fun latencyGrade(pingMs: Float): String = // v157 收紧分档：<20极佳/20–50良好/50–100一般/>100偏弱，40ms不再称低延迟
    when { pingMs < 20f -> S.gradeExcellent; pingMs <= 50f -> S.gradeGood; pingMs <= 100f -> S.gradeFair; else -> S.gradeWeak }

// v4延迟色唯一阈值（Reed要求）：延迟卡数字<80绿/80-200琥珀/>200红（脉冲环已删）；
// v149 卡片评语文案与颜色同80/200阈值（低延迟·流畅/延迟偏高/延迟较高）
fun latencyTierColor(pingMs: Float): Color = when {
    pingMs <= 50f -> Green // v163 走色板变量，纯黑降饱和（深/浅值不变）
    pingMs <= 100f -> if (LightMode) Color(0xFFB45309) else Amber
    else -> if (LightMode) Color(0xFFC2410C) else RedC
}

// v149 抖动等级阈值放宽：<20 良好、20–40 偏高、>40 较差（16ms不再琥珀，数值颜色与文案共用）
fun jitterGrade(jitMs: Float): String =
    if (jitMs < 20f) S.gradeGood else if (jitMs <= 40f) S.gradeHigh else S.gradePoor

// v72 测完表盘中心综合结论：按下载带宽与延迟等级生成，阈值与 latencyGrade 一致，不与卡片数值重复
fun speedConclusion(down: Float?, up: Float?, pingMs: Float?): List<String>? {
    if (down == null) return null
    val video = when {
        down >= 50f -> S.fit4k
        down >= 25f -> S.fit1080
        down >= 10f -> S.fit720
        down >= 3f -> S.fitSd
        else -> S.videoBandwidthLow
    }
    val game = when {
        pingMs == null -> null
        pingMs < 20f -> S.gameLatencyExcellent
        pingMs <= 50f -> S.gameLatencyGood
        pingMs <= 100f -> S.gameLatencyFair
        else -> S.gameLatencyWeak
    }
    val upNote = if (up != null && up < 5f) tr("上传偏慢", "Upload slow") else null
    return listOfNotNull(video, game ?: upNote) // v74 拆两行，限内圈宽度不盖刻度
}

// v15 盘内状态小字：只保留阶段、路数和已传输量，删站点/自适应/预计时长等解释文字。
// 返回值 first 是阶段键（只在阶段切换时淡入淡出），second 是单行完整文案。
fun conciseStatus(phase: String, running: Boolean, mb: Double, pingMs: Float? = null): Pair<String, String> {
    val lanes = Regex("""(\d+)\s*路""").find(phase)?.groupValues?.get(1)
    val amount = if (mb > 0) " · " + String.format(java.util.Locale.US, "%.1f", mb) + " MB" else ""
    return when {
        phase.contains("完成") ->
            "done" to S.testDone // v74 延迟结论已在表盘中心，下方不重复
        phase.contains("失败") -> "failed" to S.testFailed
        phase.contains("取消") -> "cancelled" to if (running) S.cancelling else S.cancelled
        phase.contains("选站") -> "select" to S.selectingServer // 天蓝v6选站文案含下载站/上传站，先于下载/上传判
        phase.contains("探") -> "probe" to S.probing
        phase.contains("下载") ->
            "download" to (S.testingDownload + (lanes?.let { if (LangEn) " · $it streams" else " · $it 路" } ?: "") + amount)
        phase.contains("上传") ->
            "upload" to (S.testingUpload + (lanes?.let { if (LangEn) " · $it streams" else " · $it 路" } ?: "") + amount)
        phase.contains("延迟") -> "latency" to S.testingLatency
        phase.isEmpty() -> "ready" to S.ready
        else -> phase to L(phase.substringBefore("（").removeSuffix("…")).ifEmpty { S.ready }
    }
}

// 无底色、无边框的盘内小字；同一阶段内路数/MB 直接更新，阶段切换才淡出旧字、淡入新字。
@Composable fun GaugeStatus(text: String, color: Color, statusKey: String, modifier: Modifier = Modifier) {
    val alpha = remember { Animatable(1f) }
    var shownText by remember { mutableStateOf(text) }
    var shownColor by remember { mutableStateOf(color) }
    var shownKey by remember { mutableStateOf(statusKey) }
    val latestText by rememberUpdatedState(text)
    val latestColor by rememberUpdatedState(color)

    LaunchedEffect(statusKey) {
        if (statusKey != shownKey) {
            alpha.animateTo(0f, tween(140))
            shownText = latestText
            shownColor = latestColor
            shownKey = statusKey
            alpha.animateTo(1f, tween(220))
        }
    }
    LaunchedEffect(text, color) {
        if (statusKey == shownKey) {
            shownText = text
            shownColor = color
        }
    }

    Row(modifier.alpha(alpha.value), verticalAlignment = Alignment.CenterVertically) {
        // v137 去状态绿点，待测/完成/测速中一致克制
        Text(shownText, fontSize = 11.sp, lineHeight = 15.sp, color = if (LightMode) Muted else if (AmoledMode) SkyTheme.AmoledGaugeLabel else Color(0xFFCBD5E1), // 天蓝v2盘内小字提亮；v163 纯黑灰白压一档防发晕；v13行高11→15sp松一点 maxLines = 1, letterSpacing = (-0.3).sp,
            softWrap = false, overflow = TextOverflow.Clip,
            style = TextStyle(fontFeatureSettings = "tnum")) // v5小字收窄；路数/MB等宽防抖
    }
}

// v4 4场景评分条：基于真实测速结果计算（不写死假分），完成态淡入，点击弹瓶颈说明
data class SceneScore(val name: String, val icon: String, val score: Int, val word: String, val reason: String)
fun sceneScores(down: Float, up: Float, ping: Float, jitter: Float): List<SceneScore> {
    // v5评分口径对齐延迟色档（<80绿/80-200琥珀/>200红）：延迟192只到琥珀档不再判红；
    // 各场景加权取整（不再单项瓶颈min一票否决），抖动49不再把游戏/通话直接打红
    fun latS() = when { ping < 20f -> 5; ping <= 50f -> 4; ping <= 100f -> 3; ping <= 300f -> 2; else -> 1 } // v157 与延迟分档同阈值
    fun jitS() = when { jitter < 8f -> 5; jitter < 15f -> 4; jitter < 30f -> 3; jitter < 60f -> 2; else -> 1 }
    fun downS() = when { down >= 100f -> 5; down >= 50f -> 4; down >= 25f -> 3; down >= 10f -> 2; else -> 1 }
    fun upS() = when { up >= 20f -> 5; up >= 10f -> 4; up >= 5f -> 3; up >= 2f -> 2; else -> 1 }
    val pingTxt = tr("延迟 ${ping.toInt()} ms", "Latency ${ping.toInt()} ms"); val jitTxt = tr("抖动 ${jitter.toInt()} ms", "Jitter ${jitter.toInt()} ms") // v162 气泡理由双语
    val downTxt = tr("下载 ", "Download ") + String.format(java.util.Locale.US, "%.1f", down) + " Mbps"
    val upTxt = tr("上传 ", "Upload ") + String.format(java.util.Locale.US, "%.1f", up) + " Mbps"
    fun wavg(vararg parts: Pair<Int, Float>): Int =
        kotlin.math.round(parts.sumOf { it.first * it.second.toDouble() }).toInt().coerceIn(1, 5)
    val web = wavg(latS() to 0.6f, downS() to 0.4f)
    val game = wavg(latS() to 0.6f, jitS() to 0.4f)
    val video = wavg(downS() to 0.8f, jitS() to 0.2f)
    val call = wavg(upS() to 0.35f, latS() to 0.30f, jitS() to 0.20f, downS() to 0.15f)
    fun reason(score: Int, vararg parts: Pair<Int, String>): String {
        val worst = parts.minByOrNull { it.first }!!
        return if (score >= 4) parts.joinToString(" · ") { it.second }
               else worst.second + if (worst.second.startsWith("延迟") || worst.second.startsWith("抖动") || worst.second.startsWith("Latency") || worst.second.startsWith("Jitter")) S.tooHigh else S.tooLow
    }
    return listOf(
        SceneScore(S.web, "web", web,
            when (web) { 5 -> S.veryFast; 4 -> S.smooth; 3 -> S.okay; else -> S.slow },
            reason(web, latS() to pingTxt, downS() to downTxt)),
        SceneScore(S.game, "game", game,
            when (game) { 5, 4 -> S.smooth; 3 -> S.okay; 2 -> S.gradeHigh; else -> S.laggy },
            reason(game, latS() to pingTxt, jitS() to jitTxt)),
        SceneScore(S.video, "video", video,
            when (video) { 5, 4 -> "4K"; 3 -> "1080p"; 2 -> "720p"; else -> S.choppy },
            reason(video, downS() to downTxt, jitS() to jitTxt)),
        SceneScore(S.call, "call", call,
            when (call) { 5 -> S.clear; 4, 3 -> S.okay; 2 -> S.gradeWeak; else -> S.stutterProne },
            reason(call, upS() to upTxt, latS() to pingTxt, jitS() to jitTxt))
    )
}

// 沉浸试版v4：四场景图标改 Lucide 矢量图标（globe/gamepad-2/monitor-play/video，
// lucide-static v1.96.0，ISC License，Copyright (c) 2026 Lucide Icons and Contributors；
// https://lucide.dev）统一线宽1.5（24网格）小尺寸清晰，裸放无框，
// 天蓝v9：四标图标恒灰不染色（测完依然灰色）、5点表分不变（口径在 SceneStrip）
@Composable fun SceneIcon(kind: String, col: Color, accent: Color) {
    val paths = remember(kind) {
        when (kind) {
            "web" -> listOf("M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20", "M2 12h20")
            "game" -> listOf("M6 11h4", "M8 9v4", "M15 12h.01", "M18 10h.01",
                "M17.32 5H6.68a4 4 0 0 0-3.978 3.59l-.017.152C2.604 9.416 2 14.456 2 16a3 3 0 0 0 3 3c1 0 1.5-.5 2-1l1.414-1.414A2 2 0 0 1 9.828 16h4.344a2 2 0 0 1 1.414.586L17 18c.5.5 1 1 2 1a3 3 0 0 0 3-3c0-1.545-.604-6.584-.685-7.258q-.01-.075-.017-.151A4 4 0 0 0 17.32 5")
            "video" -> listOf(
                "M15.033 9.44a.647.647 0 0 1 0 1.12l-4.065 2.352a.645.645 0 0 1-.968-.56V7.648a.645.645 0 0 1 .967-.56z",
                "M12 17v4", "M8 21h8")
            else -> listOf("m16 13 5.223 3.482a.5.5 0 0 0 .777-.416V7.87a.5.5 0 0 0-.752-.432L16 10.5")
        }.map { PathParser().parsePathString(it).toPath() }
    }
    Canvas(Modifier.size(26.dp)) {
        val u = size.width / 24f
        val st = Stroke(1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        withTransform({ scale(u, u, Offset.Zero) }) {
            when (kind) {
                "web" -> drawCircle(col, 10f, Offset(12f, 12f), style = st)
                "video" -> drawRoundRect(col, Offset(2f, 3f), Size(20f, 14f),
                    androidx.compose.ui.geometry.CornerRadius(2f), style = st)
                "call" -> drawRoundRect(col, Offset(2f, 6f), Size(14f, 12f),
                    androidx.compose.ui.geometry.CornerRadius(2f), style = st)
            }
            paths.forEach { drawPath(it, col, style = st) }
        }
    }
}
@Composable fun SceneStrip(e: Engine, dialog: (Pair<String, String>) -> Unit) {
    val phase = e.phaseText.text
    val done = !e.running && phase.contains("完成")
    var selected by remember { mutableStateOf<Pair<String, String>?>(null) }
    LaunchedEffect(done) { selected = null }
    // v7场景三态（Reed：5点不能是摆设、没测不能显示上次分冒充）：
    // 未测=图标+5点全暗无点亮；测速中=5点流动波；测完=按本次真实结果阈值点亮分数与颜色
    val down = e.downText.text.toFloatOrNull(); val up = e.upText.text.toFloatOrNull()
    val ping = e.pingText.text.toFloatOrNull(); val jitter = e.jitterText.text.toFloatOrNull()
    val scores: List<SceneScore>? = if (done && down != null && up != null && ping != null && jitter != null)
        sceneScores(down, up, ping, jitter) else null
    val running = e.running
    // 测速中流动波相位（0..1循环，5点依次点亮呼吸；减少动态时静态半亮）
    val wave: State<Float> = rememberInfiniteTransition(label = "sceneWave").animateFloat(0f, 1f,
        infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart), label = "sceneWavePhase")
    val neutral = listOf(S.web to "web", S.game to "game", S.video to "video", S.call to "call")
    Box(Modifier.fillMaxWidth().height(36.dp), contentAlignment = Alignment.Center) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically) {
            neutral.forEachIndexed { idx, (name, icon) ->
                val sc = scores?.getOrNull(idx)
                // 天蓝v9（Reed定）：四标图标恒灰不染色，测完依然保持灰色；
                // 分数只由下方5点表达（点亮数=分数、同档色，保持不变）。
                // baseCol 只供5点用：>=4中性灰白 / 3琥珀 / <=2红（浅色加深）
                val baseCol = when {
                    sc == null -> Muted
                    sc.score >= 4 -> if (LightMode) Color(0xFF1E293B) else if (AmoledMode) SkyTheme.AmoledText else Color(0xFFE2E8F0) // v163 纯黑点灰白
                    sc.score == 3 -> if (LightMode) Color(0xFFB45309) else Amber
                    else -> if (LightMode) Color(0xFFDC2626) else RedC }
                val iconCol = Muted.copy(alpha = when { sc != null -> 0.92f; running -> 0.70f; else -> 0.32f }) // 图标恒灰，未测全暗、测速中半亮、测完灰色常亮
                val bubble = if (sc != null) "${sc.name} ${sc.score}/5 · ${sc.word} · ${sc.reason}" // v167 气泡拼档位词（4K/流畅/清晰等）
                    else if (running) if (LangEn) "$name · testing, score after finish" else "$name · 测速中，完成后显示评分"
                    else if (LangEn) "$name · not tested yet, score after test" else "$name · 尚未测速，测完显示评分"
                Box(Modifier.clip(RoundedCornerShape(10.dp))
                    .semantics { contentDescription = "$name ${sc?.word ?: if (running) tr("测速中", "testing") else tr("未测速", "not tested")}" } // v162 无障碍文案双语
                    .clickable { selected = if (selected?.first == name) null else name to bubble }
                    .padding(horizontal = 10.dp, vertical = 1.dp),
                    contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        SceneIcon(icon, iconCol, iconCol)
                        Spacer(Modifier.height(3.dp))
                        // v7评分点三态：测完点亮数=分数（同档色）；测速中流动波依次点亮；
                        // 未测5点全暗（极淡灰、无点亮），绝不显示上次分
                        // 沉浸试版v4（Reed选A）：点缩小压暗不抢戏，图标主角点配角，三态语义保留
                        Row(horizontalArrangement = Arrangement.spacedBy(3.5.dp)) {
                            repeat(5) { i ->
                                val dotCol = when {
                                    sc != null && i < sc.score -> baseCol.copy(alpha = 0.55f)
                                    running -> {
                                        // 波峰沿5点流动（图标间错相），alpha 0.12..0.55呼吸
                                        val ph = (wave.value + idx * 0.12f) % 1f
                                        val d = kotlin.math.abs(ph * 6f - (i + 0.5f))
                                        Accent.copy(alpha = (0.55f - d * 0.24f).coerceIn(0.12f, 0.55f))
                                    }
                                    else -> Muted.copy(alpha = if (LightMode) 0.16f else 0.13f)
                                }
                                Box(Modifier.size(3.5.dp).clip(CircleShape).background(dotCol))
                            }
                        }
                    }
                }
            }
        }
        // 点击悬浮气泡：图标上方居中浮层，再点同一图标关闭
        selected?.let { (_, text) ->
            Box(Modifier.align(Alignment.TopCenter).offset(y = (-40).dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (LightMode) Color.White else CardC)
                .border(0.5.dp, BorderC, RoundedCornerShape(10.dp))
                .clickable { selected = null }
                .widthIn(max = 352.dp) // v167 英文长气泡限宽换行不溢出窄屏
                .padding(horizontal = 12.dp, vertical = 8.dp)) {
                Text(text, fontSize = 13.sp, color = OnS, maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    style = TextStyle(fontFeatureSettings = "tnum"))
            }
        }
    }
}

@Composable fun SpeedPage(e: Engine, breath: Breath, extScroll: ScrollState? = null, dialog: (Pair<String, String>) -> Unit) {
    val ctx = LocalContext.current
    var histOpen by remember { mutableStateOf(false) }
    var svcOpen by remember { mutableStateOf(false) } // v28 服务检测默认折叠摘要
    val phase = e.phaseText.text
    // 曲线试版v2 实时采样：v1 曲线只吃同节点历史，独立包无历史打开即无曲线（Reed 真机反馈）。
    // 改从引擎已有的 gauge.mb（正式下载/上传每100ms更新的累计MB）求区间速率，EMA平滑后
    // 每150ms一点、保留最近36点；不改 Engine 与测速逻辑。测完保留本次曲线，下一轮开始清零。
    var downLive by ::DownLiveUi // v148 上提持有，切检测页再滑回波形保留
    var upLive by ::UpLiveUi
    LaunchedEffect(e.running) {
        if (e.running && !WaveWasRunning) { downLive = emptyList(); upLive = emptyList() } // 重测清零不变
        WaveWasRunning = e.running
    }
    val liveKind = when {
        e.running && !phase.contains("探") && !phase.contains("选站") && phase.contains("下载") -> "down"
        e.running && !phase.contains("探") && !phase.contains("选站") && phase.contains("上传") -> "up"
        else -> null
    }
    LaunchedEffect(liveKind) {
        val kind = liveKind ?: return@LaunchedEffect
        // 阶段一开始先种两个零点：曲线区立刻有线，随后采样点生长，不等历史
        if (kind == "down") { if (downLive.isEmpty()) downLive = listOf(0f, 0f) }
        else if (upLive.isEmpty()) upLive = listOf(0f, 0f)
        var lastMb = e.gauge.mb
        var lastT = System.nanoTime()
        var ema: Float? = null
        while (true) {
            delay(150)
            // 阶段已切走（如下载->上传选站/正式上传，引擎会把 gauge.mb 清零）就停，
            // 不把清零误判成切站重测而清掉已测完的曲线（取消与引擎清零有竞态）
            val ph = e.phaseText.text
            val stillKind = e.running && !ph.contains("探") && !ph.contains("选站") &&
                if (kind == "down") ph.contains("下载") else ph.contains("上传")
            if (!stillKind) return@LaunchedEffect
            val now = System.nanoTime()
            if ((now - lastT) / 1e9 < 0.1) continue // 最小采样间隔护栏：防连跑两次 ΔMB=0 造出假 dip
            val mb = e.gauge.mb
            val dt = ((now - lastT) / 1e9).coerceIn(0.12, 0.5) // 钳制防 UI 卡顿把区间速率算出尖峰
            if (mb < lastMb - 0.001) { // 切站重测 mb 清零：本阶段曲线重起，不串上一站
                ema = null
                if (kind == "down") downLive = listOf(0f, 0f) else upLive = listOf(0f, 0f)
                lastMb = mb; lastT = now; continue
            }
            if (dt <= 0.0) continue
            val inst = ((mb - lastMb) * 8.0 / dt).toFloat() // MB差 -> Mbps 区间速率
            lastMb = mb; lastT = now
            if (inst.isFinite() && inst >= 0f) {
                // v4毛刺根因：累计MB按分片完成跳增，150ms区间速率锯齿远超EMAα0.3滤除能力；
                // 先钳制尖峰（相对EMA的2.2倍/绝对+60封顶）再EMA，展示层再做中值+滑动平均
                val capped = if (ema == null) inst else inst.coerceAtMost(maxOf(ema!! * 2.2f, ema!! + 60f))
                val v = if (ema == null) capped else ema!! * 0.70f + capped * 0.30f
                ema = v
                if (kind == "down") downLive = (downLive + v).takeLast(36)
                else upLive = (upLive + v).takeLast(36)
            }
        }
    }
    // v6阶段收尾修尾（真机路径）：引擎收尾/切阶段期间累计MB停增，采样器会喂入数个近0衰减点，
    // 旧版只补一个最终点，展示层中值+滑动平均把末端压回近0（下载80.6曲线末端掉0）。
    // 修法：阶段结束先修剪尾部<最终值40%的衰减样本，再补最终值作末点，曲线严格落最终速率
    fun trimTailTo(list: List<Float>, finalV: Float): List<Float> {
        var l = list
        if (l.isNotEmpty() && kotlin.math.abs(l.last() - finalV) < 0.05f) l = l.dropLast(1)
        while (l.size > 4 && l.last() < finalV * 0.4f) l = l.dropLast(1)
        return (l + finalV).takeLast(36)
    }
    LaunchedEffect(phase, e.downText.text, e.upText.text) {
        val fd = e.downText.text.toFloatOrNull()
        if (fd != null && downLive.size >= 2 && !phase.contains("下载")) {
            val fixed = trimTailTo(downLive, fd)
            if (fixed != downLive) downLive = fixed
        }
        val fu = e.upText.text.toFloatOrNull()
        if (fu != null && upLive.size >= 2 && phase.contains("完成")) {
            val fixed = trimTailTo(upLive, fu)
            if (fixed != upLive) upLive = fixed
        }
    }
    // v3 历史提升到 SpeedPage 层：四卡差值同口径（同模式同节点）；天蓝v6幽灵三角已删
    val histAll = parseHistory(e.historyText.text) // 新→旧
    val curModeAll = e.modeText.text.substringBefore(" · 下载切").trim()
    // v166 同节点同模式才比：旧记录无模式后缀=多线程（v165 前只有单线程才标），单/多不混比
    fun modeKey(s: String) = if (s.endsWith(" · 单线程") || s.endsWith(" · 多线程")) s else "$s · 多线程"
    val sameHistAll = if (curModeAll.isEmpty() || curModeAll.contains("选节点")) emptyList()
        else histAll.filter { modeKey(it.node) == modeKey(curModeAll) }
    // v5数值同源：圆心/卡片/弧共用同一动画展示值同一节拍（旧版圆心走表盘300ms动画、
    // 卡片显引擎原文，测下载137.1 vs 131.0、完成182.5 vs 183.3）；完成态吸附最终值严格相等
    val completedPhase = !e.running && phase.contains("完成")
    // v157 测完震动：只在 running→完成 的跳变震一次，打开已完成态/取消/失败不震
    val haptic = LocalHapticFeedback.current
    var wasRunning by remember { mutableStateOf(e.running) }
    LaunchedEffect(e.running, phase) {
        if (wasRunning && !e.running && phase.contains("完成"))
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        wasRunning = e.running
    }
    val downPhase = e.running && !phase.contains("探") && phase.contains("下载")
    val upPhase = e.running && !phase.contains("探") && phase.contains("上传")
    val downTarget = if (downPhase) e.gauge.speed.toFloat()
        else e.downText.text.toFloatOrNull() ?: 0f
    val upTarget = if (upPhase) e.gauge.speed.toFloat()
        else e.upText.text.toFloatOrNull() ?: 0f
    // 沉浸v8指针动态真实化（Reed定：启动/下载完回落/上传启动自然，指针运动要真）。
    // 审计旧病：①选站/探速/延迟gaugeSpeed直给0且exactDisplay无动画，启动与下载完切上传选站指针瞬跳回0；
    // ②完成态snapTo且表盘由upShown瞬切downShown，上传值一帧跳下载终值；
    // ③测速中300ms FastOutSlowIn tween每~100ms新采样重启，初速最高、速度断续像顿挫。
    // 修法：表盘独立gaugeShown与两卡共用同一弹簧；animateTo重定向保留当前速度，采样跟随有惯性。阶段目标连续：
    // v152弹簧放活（Reed真机评v151差点意思、选A）：阻尼0.95→0.82、刚度160→320。ODE模拟：
    // 阶跃0.29s→0.17s到90%、0.47s→0.23s到99%；采样163–191间100ms跳变时指针范围173.9–180.7→170.9–184.0，
    // 跟真实抖动约翻倍有物理感；阶跃过冲约1%（175峰176.7）不过冲乱跳，回落谷值-1.75由显示钳零。
    // 启动/选站/延迟→0滑回，下载→实时采样，下载完上传选站→0自然回落，上传→实时采样，
    // 完成→下载终值平滑滑回并严格落定（弹簧阈值内吸附终值）。取消/失败→0滑回。
    // 同源不变：活跃阶段卡片直接读gaugeShown，底部读数=卡片同一值、指针由同一值映射；非活跃卡各自弹簧落终值。
    val gaugeReturning = e.running && (phase.contains("选站") || phase.contains("探") || phase.contains("延迟"))
    val gaugeTarget = when {
        gaugeReturning -> 0f
        downPhase || upPhase -> e.gauge.speed.toFloat().coerceAtLeast(0f)
        !e.running && (phase.contains("取消") || phase.contains("失败")) -> 0f
        else -> downTarget // 完成/待机落下载终值（无结果0）
    }
    val gaugeShown = remember { Animatable(gaugeTarget) }
    val downShown = remember { Animatable(downTarget) }
    val upShown = remember { Animatable(upTarget) }
    val physSpec: AnimationSpec<Float> = if (breath.reducedMotion) tween(160, easing = FastOutSlowInEasing)
        else spring(dampingRatio = 0.82f, stiffness = 320f)
    LaunchedEffect(gaugeTarget) { gaugeShown.animateTo(gaugeTarget, physSpec) }
    LaunchedEffect(downTarget) { downShown.animateTo(downTarget, physSpec) }
    LaunchedEffect(upTarget) { upShown.animateTo(upTarget, physSpec) }
    // v152放活后回落过冲谷值约-1.75，卡片与表盘(shown已钳零)统一钳零不显负数，同源不变
    val downCardShown = (if (downPhase) gaugeShown.value else downShown.value).coerceAtLeast(0f)
    val upCardShown = (if (upPhase) gaugeShown.value else upShown.value).coerceAtLeast(0f)
    fun fmtShown(v: Float) = String.format(java.util.Locale.US, "%.1f", v)
    // v15 状态改仪表盘内小字，不再单独占一行，腾出的空间继续全给仪表盘；
    // 固定项约 308dp（胶囊行40+按钮60+2x2卡154+间距54），余量全给仪表盘，封顶336且不超可用宽度保呼吸边
    BoxWithConstraints(Modifier.fillMaxSize()) {
    val fs110 = androidx.compose.ui.platform.LocalDensity.current.fontScale
    // v7表盘放大（真机太小根因：旧公式 maxHeight-220 再封顶380、又扣大字体170，
    // 与 weight 区实际高度双重收缩，850dp预览弧径仅~255dp）。现尺寸只受可用宽与
    // weight 区实际高约束（见下方 gaugeBlock 调用 +34dp 裁空区），不再预留双扣
    val gaugeSize = minOf(maxWidth, 400.dp)
    // v100 横屏断点：宽>高为横屏；平板横屏(高>=600)与手机横屏(高<600)同走左右分栏，表盘按高度缩放
    val land = maxWidth > maxHeight
    val shortLand = maxHeight < 350.dp
    val landGauge = minOf(maxHeight - if (maxHeight < 350.dp) 70.dp else 110.dp, (maxWidth - 16.dp) * 0.52f).coerceIn(140.dp, 560.dp)
    val speedScroll = extScroll ?: rememberScrollState() // v130 顶栏收起需读滚动值
    val chipBlock: @Composable () -> Unit = {
        // v136 节点信息胶囊居中常显（无节点切换接口，不做死按钮）；文案由真实 modeText 派生
        val rawMode = e.modeText.text.trim()
        val nodeLabel = when {
            rawMode.isEmpty() || rawMode == "智能测速" -> S.autoMatchSmart
            rawMode.startsWith("代理测速 · ") -> S.autoMatchPrefix + rawMode.removePrefix("代理测速 · ")
            else -> rawMode
        }
        Row(Modifier.fillMaxWidth().heightIn(min = 34.dp), horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.clip(RoundedCornerShape(50)).background(solidColor(CardC)).border(0.5.dp, BorderC, RoundedCornerShape(50))
                .padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) { LineIcon("pin", Accent) } // v171 胶囊地球换定位针，不与场景网页地球撞形
                Spacer(Modifier.width(7.dp))
                Text(L(nodeLabel), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = OnS,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    val gaugeBlock: @Composable (androidx.compose.ui.unit.Dp) -> Unit = { gs ->
        // v15 状态小字叠加在 Mbps/速度曲线下方的盘内空位：无底色无边框，不横切弧线，
        // 位置避开 0/1000 刻度与低速区指针；文案精简到单行完整显示，不用省略号。
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
          // v8裁掉画布底部空区52dp（状态字已入盘内、弧尾以下无内容）：布局高 gs-52，
          // 省下高度还给 weight 区使表盘本体放大；画布仍 gs 见方顶对齐绘制
          Box(Modifier.width(gs).height((gs - 52.dp).coerceAtLeast(120.dp))) { // v8状态字入盘，底部空区再裁18dp场景条上移
            // 天蓝v6指针式：表盘读gaugeShown弹簧值全程连续（选站/延迟目标0回落、启动/完成滑回均不瞬跳），
            // 完成态落定严格等于downText最终下载，底部读数=卡片同源、指针由同一展示值映射；
            // 下载完上传选站期目标0指针先回零（蓝），正式上传才切紫200ms过渡再扫向上传值
            val gaugeSpeed = gaugeShown.value
            val (statusKey, statusText) = conciseStatus(phase, e.running, e.gauge.mb, e.pingText.text.toFloatOrNull())
            DynamicSpeedGauge(speedMbps = gaugeSpeed, reducedMotion = breath.reducedMotion,
                statusText = statusText, statusKey = statusKey,
                unitColor = if (upPhase) uploadColor() else Accent, // 天蓝v6正式上传紫，其余（下载/选站回零/测延迟/完成）下载蓝，浅色主题加深色
                modifier = Modifier.fillMaxWidth().requiredHeight(gs)) // v7 requiredHeight防裁空区把表盘本体压小
          }
        }
    }
    val metricsBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(CardGap)) { // v103 四卡纵距=横距=CardGap
        // v16 四卡实时点亮：阶段顺序 延迟/抖动（同批样本）→ 下载 → 上传；
        // 探速/探站阶段（phase 含「探」）四卡全暗，不冒充正式阶段；数值由引擎实时写卡
        val probing = phase.contains("探")
        val latencyActive = e.running && !probing && phase.contains("延迟")
        val downActive = e.running && !probing && phase.contains("下载")
        val upActive = e.running && !probing && phase.contains("上传")
        // v28 四卡补缺：下载/上传 vs 上次差值 + 最近10次迷你折线；延迟/抖动等级标签+数值绿黄红
        val hist = histAll // v3 历史已提升至 SpeedPage 层共用
        val sameHist = sameHistAll
        fun prevOf(curText: String, pick: (HistEntry) -> Float?): Float? {
            val cur = curText.toFloatOrNull() ?: return null
            val vals = sameHist.mapNotNull(pick)
            // 历史首条若就是当前结果，拿第二条比；否则首条即上次。v72 直接显示上次数值，不只给差值
            return if (vals.isNotEmpty() && kotlin.math.abs(vals[0] - cur) < 0.05f)
                vals.getOrNull(1) else vals.getOrNull(0)
        }
        // 曲线试版v2：未测速打开时同节点无历史则退到最近历史（只供曲线，差值仍只比同节点）；
        // 本次测速已有实时采样则曲线显示实时/本次，优先于历史
        // v7未测/重测清空：曲线只显本次实时采样（测完保留本次），绝不回退旧历史线冒充；
        // 无本次采样=空态淡虚线底轨（Reed真机未测残留旧曲线）
        val downSpark = if (downLive.size >= 2) downLive else emptyList()
        val upSpark = if (upLive.size >= 2) upLive else emptyList()
        // v61 完成态迷你折线必须完整描到末点：完成即强制完整，动画中断/重组不留半截
        val sparkComplete = !e.running && phase.contains("完成")
        // v6下载阶段先于整轮完成：上传进行中下载曲线已是最终态，修尾/完整描绘按阶段判不按整轮
        val downSparkComplete = e.downText.text.toFloatOrNull() != null && !downActive
        Row(horizontalArrangement = Arrangement.spacedBy(CardGap)) { // v103 四卡横距与纵距统一 CardGap
            // v61 下载/上传卡数值与仪表中心同值：都显示引擎同一平均值原文，不各自跑动画滞后
            Metric("↓", S.downloadSpeed, if (e.downText.text.toFloatOrNull() != null || downPhase) fmtShown(downCardShown) else e.downText.text, "Mbps", Accent, downActive, e.running, Modifier.weight(1f), breath,
                delta = prevOf(e.downText.text) { it.down }, spark = downSpark,
                sparkColor = Accent,
                reserveDelta = true, minH = 126, sparkLive = downLive.size >= 2, sparkActive = downActive,
                deltaStatus = when { downActive -> S.measuring; e.downText.text.toFloatOrNull() != null -> S.done; else -> S.pendingMeasure },
                exactValue = true, sparkComplete = downSparkComplete,
                sparkEnd = if (downActive || e.downText.text.toFloatOrNull() != null) downCardShown else null,
                shape = gridCardShape(0, 0, 2, 2))
            Metric("↑", S.uploadSpeed, if (e.upText.text.toFloatOrNull() != null || upPhase) fmtShown(upCardShown) else e.upText.text, "Mbps", cardUploadColor(), upActive, e.running, Modifier.weight(1f), breath,
                delta = prevOf(e.upText.text) { it.up }, spark = upSpark, sparkColor = cardUploadColor(),
                reserveDelta = true, minH = 126, sparkLive = upLive.size >= 2, sparkActive = upActive,
                deltaStatus = when { upActive -> S.measuring; e.upText.text.toFloatOrNull() != null -> S.done; else -> S.pendingMeasure },
                exactValue = true, sparkComplete = sparkComplete,
                sparkEnd = if (upActive || e.upText.text.toFloatOrNull() != null) upCardShown else null,
                shape = gridCardShape(0, 1, 2, 2))
        }
        val pingV = e.pingText.text.toFloatOrNull()
        val jitV = e.jitterText.text.toFloatOrNull()
        val pingGrade = pingV?.let { latencyGrade(it) } // v62 与仪表底部状态共用同一阈值函数，颜色随等级
        val pingCol = pingV?.let { latencyTierColor(it) } ?: OnS // v4延迟色80/200阈值
        val jitGrade = jitV?.let { jitterGrade(it) } // v62 抖动数值颜色与等级标签共用同一阈值函数
        val jitCol = when (jitGrade) { S.gradeGood -> CyberGreen; S.gradeHigh -> Amber; S.gradePoor -> if (LightMode) Color(0xFFDC2626) else RedC; else -> OnS }
        // v49 抖动徽章防闪跳：延迟阶段用迟滞阈值（20/40ms 边界附近不来回跳，v149同步）+ 800ms 防抖，
        // 新等级稳定满 800ms 才切换；离开延迟阶段按 v62 原始阈值立即落定，不拖最终结果
        // v159 抖动等级存档位序号不存文案：切语言后旧文案与新等级串比对不上曾误显 Pending
        var shownJitIdx by remember { mutableStateOf<Int?>(null) } // 0良好 1偏高 2较差
        LaunchedEffect(jitV, latencyActive) {
            val v = jitV
            if (v == null) { shownJitIdx = null; return@LaunchedEffect }
            val raw = if (v < 20f) 0 else if (v <= 40f) 1 else 2
            val target = if (!latencyActive) raw else when (shownJitIdx) {
                2 -> if (v < 16) 0 else if (v <= 34) 1 else 2
                1 -> if (v > 46) 2 else if (v < 16) 0 else 1
                0 -> if (v > 46) 2 else if (v >= 24) 1 else 0
                else -> raw
            }
            if (target != shownJitIdx) shownJitIdx = target // v91 等级与真实值同步，不防抖滞后（迟滞阈值保留防闪）
        }
        val shownJitCol = when (shownJitIdx) {
            0 -> CyberGreen; 1 -> Amber
            2 -> if (LightMode) Color(0xFFDC2626) else RedC
            else -> jitCol
        }
        Row(horizontalArrangement = Arrangement.spacedBy(CardGap)) { // v103 四卡横距与纵距统一 CardGap
            Metric("clock", S.latency, e.pingText.text, "ms", pingCol, latencyActive, e.running, Modifier.weight(1f), breath,
                plainGrey = true, activeColor = Muted, decimals = 0, valueColor = pingCol, minH = 72,
                activeBorderColor = if (pingV != null) pingCol else Accent, // 天蓝v5边框随延迟状态色，无值跟主题不取白
                iconColor = Muted,
                statusText = when (pingGrade) { S.gradeExcellent -> S.latencyExcellent; S.gradeGood -> S.latencyGood; S.gradeFair -> S.latencyFair; S.gradeWeak -> S.latencyWeak; else -> if (latencyActive) S.measuring else S.pendingMeasure },
                exactValue = true, shape = gridCardShape(1, 0, 2, 2)) // v91 四卡与表盘同步真实值，不跑数字动画滞后
            Metric("activity", S.jitter, e.jitterText.text, "ms", jitCol, latencyActive, e.running, Modifier.weight(1f), breath,
                plainGrey = true, activeColor = Muted, decimals = 0, valueColor = jitCol, minH = 72,
                activeBorderColor = if (shownJitIdx != null) shownJitCol else Accent, // 天蓝v5边框随抖动状态色（迟滞档），无值跟主题
                iconColor = Muted,
                statusText = when (shownJitIdx) { 0 -> S.stabilityGood; 1 -> S.jitterSlight; 2 -> S.jitterLarge; else -> if (jitV != null) S.stabilityGood else if (latencyActive) S.measuring else S.pendingMeasure },
                exactValue = true, shape = gridCardShape(1, 1, 2, 2))
        }
        // v111 黄色提示条移出四卡/首屏（见 hintBlock），测完不再顶动首屏布局
        }
    }
    // v111 延迟偏高提示：放首屏四卡之外、折叠线下方与测速记录相邻，出现不顶动首屏/胶囊；单行文案
    val hintBlock: @Composable () -> Unit = {
        val hintPing = e.pingText.text.toFloatOrNull()
        val hintGrade = hintPing?.let { latencyGrade(it) }
        if (!e.running && phase.contains("完成") && (hintGrade == S.gradeFair || hintGrade == S.gradeWeak) && e.isVpnOn()) {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(Brush.horizontalGradient(listOf(
                    Amber.copy(alpha = if (LightMode) 0.12f else 0.09f),
                    Amber.copy(alpha = if (LightMode) 0.04f else 0.02f), Color.Transparent)))
                .padding(horizontal = 12.dp, vertical = 8.dp)) { // 沉浸试版v6 提示条幕色微亮不整块黄
                Text(S.latencyHint,
                    fontSize = 12.sp, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis,
                    color = if (LightMode) Color(0xFF8A5000) else Amber)
            }
        }
    }
    val svcBlock: @Composable () -> Unit = {
        // v28 服务检测默认折叠成一行摘要：封堵数红 Chip + 被封堵小图标，不展开也看得到；展开完整网格
        val blockedIdx = Engine.SERVICES.indices.filter { e.svcStatus[it].color == Engine.RED }
        val svcSummary = e.svcSummaryText.text.removeSuffix("（点图标看详情）").ifEmpty { "未检测" } // v127 主页网站测通空态
        CardBox(breath, breathMax = 0.30f, breathMin = 0.14f, feather = true, padDp = 0) { // v125 内边距移进卡头/内容，水波贴卡边裁圆角
          Column(Modifier.animateContentSize()) {
            Row(Modifier.fillMaxWidth().expandHeaderClick(svcOpen) { svcOpen = !svcOpen }
                .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = if (svcOpen) 0.dp else 8.dp), // v171 网站卡降高：卡头上下内边距12→8
                verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(S.siteReach, fontSize = 15.sp, fontWeight = FontWeight.Normal, color = OnS) // v60 改名（原服务检测）
                    // 字号试版v2：删标题旁红徽章（与汇总行重复），汇总行分段点亮：不可访问红、未知琥珀、其余 Muted；11sp 与「最近10次」同号
                    // v159 英文汇总压缩：14/16 reachable · 1 down · 1 unknown，不折行悬挂
                    val svcShown = if (!LangEn) svcSummary else {
                        val m = Regex("""^(\d+/\d+) 可访问（(经代理|直连)）(?: · (\d+) 不可访问)?(?: · (\d+) 未知)?$""").find(svcSummary)
                        if (m != null) buildString {
                            append(m.groupValues[1]); append(" reachable")
                            if (m.groupValues[3].isNotEmpty()) append(" · ${m.groupValues[3]} down")
                            if (m.groupValues[4].isNotEmpty()) append(" · ${m.groupValues[4]} unknown")
                        } else svcSummary
                    }
                    val svcSummaryAnnotated = buildAnnotatedString {
                        svcShown.split(" · ").forEachIndexed { i, part ->
                            if (i > 0) append(" · ")
                            val segColor = when {
                                part.contains("不可访问") || part.contains("down") -> if (LightMode) RedC else RedC
                                part.contains("未知") -> Muted // 天蓝v3汇总未知灰
                                else -> Muted
                            }
                            withStyle(SpanStyle(color = segColor)) { append(L(part)) }
                        }
                    }
                    Text(svcSummaryAnnotated, fontSize = 11.sp, fontWeight = FontWeight.Normal, color = Muted)
                }
                if (!svcOpen) blockedIdx.take(3).forEach { bi ->
                    val bRes = ctx.resources.getIdentifier(Engine.SERVICES[bi][2], "drawable", ctx.packageName)
                    if (bRes != 0) Image(painterResource(bRes), Engine.SERVICES[bi][0],
                        Modifier.size(26.dp).clip(RoundedCornerShape(8.dp)))
                    Spacer(Modifier.width(6.dp))
                }
                IconBtn("↻", sizeDp = 40) { e.checkGoogle() } // v171 刷新钮48→40，卡头不再被按钮撑高
                Text(if (svcOpen) "▾" else "›", fontSize = 16.sp, color = Muted)
            }
            if (svcOpen) {
            Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp)) { // v171 底部12→10
            Spacer(Modifier.height(6.dp)) // v171 8→6
            // v27 封堵项排最前（同级保持原顺序），放行保持绿色；最后一行不足居左，空位不画卡
            val svcOrder = Engine.SERVICES.indices.sortedBy {
                if (e.svcStatus[it].color == Engine.RED) 0 else 1
            }
            // 墨绿试版v3 服务16项小卡组合（v103 补 Instagram/Reddit 满 4×4）：每项实心小卡，网格留缝分层，无描边
            for (r in 0 until (svcOrder.size + 3) / 4) {
                if (r > 0) Spacer(Modifier.height(CardGap)) // v103 网站网格横竖同距 CardGap
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(CardGap)) {
                    for (c in 0 until 4) {
                        val pos = r * 4 + c
                        Box(Modifier.weight(1f)) {
                            if (pos < svcOrder.size) SvcCell(e, svcOrder[pos], dialog, breath)
                        }
                    }
                }
            }
            }
            } // svcOpen
          } // animateContentSize
        }
    }
    val histBlock: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(CardGap)) {
        if (e.errorText.text.isNotEmpty())
            Text(L(e.errorText.text), fontSize = 14.sp, color = RedC)
        // v58 历史记录做成卡片（与服务检测卡同风格）：去掉展开胶囊，整卡点击展开/收起，只留小箭头指示
        CardBox(breath, breathMax = 0.30f, breathMin = 0.14f, feather = true, padDp = 0) { // v125 同网站测通
          Column(Modifier.animateContentSize()) {
            Row(Modifier.fillMaxWidth().expandHeaderClick(histOpen) { histOpen = !histOpen }
                .padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = if (histOpen) 0.dp else 12.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) { // v60 改名测速记录，最近10次缩小作副字
                    Text(S.history, fontSize = 15.sp, fontWeight = FontWeight.Normal, color = OnS)
                    Spacer(Modifier.width(6.dp))
                    Text(S.last10, fontSize = 11.sp, fontWeight = FontWeight.Normal, color = Muted) // v60 加项：缩小并淡化
                }
                Text(if (histOpen) "▾" else "›", fontSize = 16.sp, color = Muted)
            }
            if (histOpen) {
                Column(Modifier.padding(start = 12.dp, end = 12.dp, bottom = 12.dp)) {
                    Spacer(Modifier.height(8.dp))
                    HistoryChart(e.historyText.text, breath)
                    Spacer(Modifier.height(8.dp))
                    HistoryList(e.historyText.text)
                }
            }
          }
        }
        }
    }
    if (land) {
        // v100 横屏左右分栏（参考极Speed 平板横屏）：左芯片+表盘+按钮，右四卡+网站测通+测速记录可滚动
        Row(Modifier.fillMaxSize().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) { // v142 横屏上内边距12dp
            Column(Modifier.weight(1.05f), verticalArrangement = Arrangement.spacedBy(CardGap)) {
                if (!shortLand) {
                    chipBlock()
                    // v160 横屏胶囊压弧修复：表盘画布比布局高52dp且居中溢出，弧顶上探约29dp，
                    // 横屏原只有6dp间距弧带盖住胶囊文字（平板横屏真机截图）；补40dp确定性间距，
                    // 左列原有约120dp底部余量吸收，表盘尺寸不变。竖屏平板44dp/手机weight区同理已避开
                    Spacer(Modifier.height(40.dp))
                }
                gaugeBlock(landGauge) // v136 CTA统一底栏上方，横屏同理
                // v160 说明行移左列表盘下方空位：右列内容高、说明行曾在折叠线被按钮栏切半截
                Text(S.speedHint, fontSize = 12.sp, color = Muted, lineHeight = 17.sp,
                    modifier = Modifier.padding(horizontal = 8.dp))
            }
            val rightScroll = rememberScrollState()
            Column(Modifier.weight(1f).fillMaxHeight().scrollFade(rightScroll).verticalScroll(rightScroll)
                .padding(bottom = SCROLL_BOTTOM_PAD), verticalArrangement = Arrangement.spacedBy(CardGap)) {
                if (shortLand) chipBlock()
                SceneStrip(e, dialog)
                metricsBlock()
                svcBlock()
                hintBlock()
                histBlock()
            }
        }
    } else {
    // v110 确定性布局（用户要求必需修好，不再靠推算公式）：手机竖屏首屏区高度钉死为
    // 视口高 maxHeight，按钮与四卡之间权重填充，四卡底边精确落在视口底（底栏上方），
    // 下一张卡完全在折叠线下，任何屏幕高度都不露边。内容超高时 heightIn 只保底不截断。
    val vw110 = maxWidth; val vh110 = maxHeight
    Column(Modifier.fillMaxSize().scrollFade(speedScroll).verticalScroll(speedScroll).padding(top = 12.dp, bottom = SCROLL_BOTTOM_PAD),
        verticalArrangement = Arrangement.spacedBy(CardGap)) {
        if (vw110 < 600.dp) {
            // v142 结构根治遮挡（Gemini 结构）：首屏区精确锁定视口高（外层 top padding 4dp，
            // 故高 = vh110-4dp），不再 heightIn(min=) 只保底——原写法内容（大字体四卡长高/
            // 真机视口偏矮）一超高就把四卡底边顶出 pager 视口、被下方固定按钮区压出残边。
            // 表盘区 weight(1f) 吸收全部高度差：空间够表盘保持原尺寸贴四卡上方，空间紧
            // 表盘按剩余高度等比收缩，四卡永远锚定首屏底部（底留 2dp 防描边贴裁剪边），
            // 下一张卡（网站测通）起点恒在折叠线下 6dp，任何高度/字号都不露边、不被 CTA 压。
            Column(Modifier.fillMaxWidth().height(vh110 - 12.dp).padding(bottom = 2.dp), // v142 外层top padding 12dp
                verticalArrangement = Arrangement.spacedBy(CardGap)) {
                chipBlock()
                Spacer(Modifier.height(8.dp)) // 天蓝v10节点胶囊与表圈拉开间距（净增约14dp，表盘区weight吸收）
                BoxWithConstraints(Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.BottomCenter) {
                    // v7负Spacer不生效（高度被钳0）是旧版空截来源之一，已删；
                    // 表盘布局高=gs-52裁空区，故 gs 可比 weight 区高52dp
                    gaugeBlock(minOf(gaugeSize, maxHeight + 26.dp, maxWidth)) // v7原公式不动（Reed:其他不要动），表盘尺寸=v7
                }
                SceneStrip(e, dialog) // 4场景评分条三态（高度恒定不跳布局）
                metricsBlock()
            }
        } else {
            chipBlock()
            Spacer(Modifier.height(44.dp)) // v154平板胶囊与弧带拉开（表盘画布溢出居中上探约29dp，20dp时实测间隙仅3.5dp）
            gaugeBlock(gaugeSize)
            SceneStrip(e, dialog)
            metricsBlock()
        }
        if (LightMode) Spacer(Modifier.height(4.dp))
        svcBlock()
        hintBlock()
        histBlock()
        Text(S.speedHint,
            fontSize = 12.sp, color = Muted)
    }
    }
    }
}

@Composable fun Metric(icon: String, label: String, value: String, unit: String, color: Color, active: Boolean, running: Boolean, mod: Modifier, breath: Breath? = null, plainGrey: Boolean = false, activeColor: Color = color,
                        delta: Float? = null, spark: List<Float> = emptyList(), sparkColor: Color = CyberGreen, reserveDelta: Boolean = false,
                        grade: String? = null, gradeColor: Color = Muted, valueColor: Color? = null, decimals: Int = 1, labelSize: Float = 13f,
                        exactValue: Boolean = false, sparkComplete: Boolean = false, sparkLive: Boolean = false, sparkActive: Boolean = false, sparkEnd: Float? = null, minH: Int = 84,
                        iconColor: Color? = null, statusText: String? = null, deltaStatus: String? = null,
                        activeBorderColor: Color? = null,
                        shape: RoundedCornerShape = RoundedCornerShape(16.dp)) { // v103 网格拼合圆角由位置决定
    // v96 四卡激活态：暗底+10%微染色+1dp亮色描边+轻呼吸，不整块实色；
    // 测速中其余卡底色压暗+整体变暗
    val dim by animateFloatAsState(if (running && !active) 0.65f else 1f, tween(350), label = "mdim") // v4定稿非活跃卡压暗0.65，活跃卡100%
    val cardBg by animateColorAsState(
        when {
            active -> CardC // v5活跃卡去整卡泛绿底色光晕，只留淡描边alpha0.30+100%不透明
            running -> CardLow
            else -> CardC
        }, tween(500), label = "mbg") // 试版v4 与表盘阶段色500ms同步
    // 天蓝v5 活跃卡边框随数据配色：下载天蓝/上传紫（color），延迟/抖动传状态色；数据变档时平滑过渡不硬闪
    val activeBorder by animateColorAsState((activeBorderColor ?: color).copy(alpha = 0.30f), tween(350), label = "mborder")
    Box(mod.alpha(dim).heightIn(min = minH.dp) // 沉浸试版：Box叠层，波形作整卡背景、文字浮上
        .clip(shape)
        // 天蓝v4先按卡片shape裁剪再画背景/曲线，消除圆角外直角（无elevation/shadow）
        // 曲线贴底时底边跟随卡片圆角裁切
        // v141 单层描边：激活色直接作 solidCard 描边，不再叠第二层边框；去呼吸染色叠层
        .solidCard(shape, if (LightMode) cardBg.copy(alpha = 0.40f) else cardBg,
            borderColor = if (active) activeBorder else BorderC, // 天蓝v5活跃细线1dp极淡，边框随数据配色一致
            borderWidth = if (active) 1.dp else 0.5.dp,
            base = if (LightMode) Color.White else Bg)) {
      // 沉浸试版v2：下载/上传波形铺满整卡作背景，顶边硬切断不淡化（幕色+切断体现波纹真感）
      if (reserveDelta) {
        MiniSpark(spark, sparkColor, sparkComplete, sparkLive, sparkActive, sparkEnd,
            modifier = Modifier.matchParentSize(), immersive = true)
        // 顶部极淡渐隐衬底保标题/数值可读，不做实色块
        Box(Modifier.matchParentSize().background(Brush.verticalGradient(
            colorStops = run { val sc = if (LightMode) Color.White else Bg; val sa = if (LightMode) 0.55f else 0.45f
                arrayOf(0f to sc.copy(alpha = sa), 0.25f to sc.copy(alpha = sa * 0.55f),
                    0.45f to sc.copy(alpha = sa * 0.22f), 0.65f to Color.Transparent, 1f to Color.Transparent) })))
      }
      Column(Modifier.fillMaxWidth().heightIn(min = minH.dp)
          .padding(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (icon == "clock" || icon == "activity")
                Box(Modifier.size(18.dp), contentAlignment = Alignment.Center) {
                    LineIcon(icon, iconColor ?: if (active) activeColor else color) } // v136 延迟时钟/抖动波形图标
            else Text(icon, fontSize = (labelSize + 2f).sp, fontWeight = FontWeight.Light, color = if (active) activeColor else color)
            Spacer(Modifier.width(6.dp))
            Text(label, fontSize = labelSize.sp, fontWeight = FontWeight.Normal, color = Muted) // 天蓝试版标题次字 alpha1 卡片标题 Regular，中文小字保可读
            if (grade != null || plainGrey) {
                // v32 等级 Chip 占位：无值时透明同尺寸占位，Chip 出现时卡高不变、不顶动下方
                // v49 徽章颜色 350ms 平滑过渡，等级切换不硬闪
                val gradeColAnim by animateColorAsState(gradeColor, tween(350), label = "gradeCol")
                Spacer(Modifier.weight(1f))
                Box(Modifier.clip(RoundedCornerShape(50))
                    .background(if (grade != null) gradeColAnim.copy(alpha = if (LightMode) 0.15f else 0.20f) else Color.Transparent) // v4 Chip 15%浅底
                    .padding(horizontal = 6.dp, vertical = 1.dp)) {
                    Text(grade ?: S.gradeGood, fontSize = 10.sp, fontWeight = FontWeight.Normal, // v51 次级徽章不粗
                        color = if (grade != null) gradeColAnim else Color.Transparent)
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        // v28 数字滚动：进入页面从 0 滚到当前值，测速中平滑跟随不跳变
        val numTarget = value.toFloatOrNull()
        val numAnim = remember { Animatable(0f) }
        LaunchedEffect(numTarget, exactValue) {
            // v61 exactValue（下载/上传）不跑数字滚动，与仪表中心同显引擎平均值原文
            if (numTarget != null && !exactValue) numAnim.animateTo(numTarget, tween(450, easing = FastOutSlowInEasing))
        }
        Row(verticalAlignment = Alignment.Bottom) {
            Text(if (numTarget == null) value.ifEmpty { "--" }
                 else String.format(java.util.Locale.US, "%.${decimals}f", if (exactValue) numTarget else numAnim.value),
                fontSize = 20.sp, fontWeight = FontWeight.Bold, // v136 数值20sp加粗
                color = if (numTarget == null) Color(0xFF64748B) else valueColor ?: OnS,
                letterSpacing = (-0.5).sp, style = TextStyle(fontFeatureSettings = "tnum"))
            Spacer(Modifier.width(5.dp))
            Text(unit, fontSize = 12.sp, fontWeight = FontWeight.Light, color = Muted, modifier = Modifier.padding(bottom = 2.dp))
        }
        if (reserveDelta) {
            // v32 差值行固定占位：测速中/无同节点历史时透明同字号占位，卡高与测完一致，
            // 服务摘要不再被顶上首屏露半截；差值只在非测速且有同模式历史时显示（v30 口径不变）
            val show = delta != null && !running
            val up = (value.toFloatOrNull() ?: 0f) >= (delta ?: 0f)
            val curV = value.toFloatOrNull()
            // 字号试版v3 涨幅超300%改显示差值，避免961%式夸张百分比
            val ratioPct = if (show && curV != null && delta != null && delta > 0f)
                (curV - delta) / delta * 100f else null
            val flat = ratioPct != null && kotlin.math.abs(ratioPct) < 0.5f // v137 0%持平不显绿箭头
            val pct = if (ratioPct != null && curV != null && delta != null) {
                if (flat) S.flat
                else if (ratioPct > 300f) " ↑" + String.format(java.util.Locale.US, "%.1f", curV - delta) // v3 去重复符号，不写↑+
                else " " + (if (curV >= delta) "↑" else "↓") +
                    String.format(java.util.Locale.US, "%.0f%%", kotlin.math.abs(ratioPct))
            } else ""
            Row(Modifier.fillMaxWidth().padding(top = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                // 天蓝v13「上次」灰字提亮：深色#94A3B8→#B6C2D2、浅色#64748B→#475569，
                // 暗底/室外可读；涨跌箭头语义色（绿/红）保持不变，字重Light→Normal
                val deltaGrey = if (LightMode) Color(0xFF475569) else if (AmoledMode) SkyTheme.AmoledGaugeLabel else Color(0xFFB6C2D2) // v163 纯黑上次灰字压一档
                val pctCol = if (!show || flat) deltaGrey else if (up) Green else RedC
                Text(buildAnnotatedString {
                    if (show) {
                        withStyle(SpanStyle(color = deltaGrey)) { append(S.lastPrefix + String.format(java.util.Locale.US, "%.1f", delta)) }
                        withStyle(SpanStyle(color = pctCol)) { append(pct) }
                    } else withStyle(SpanStyle(color = deltaGrey)) {
                        append(deltaStatus ?: S.pendingMeasure)
                    }
                }, fontSize = 11.sp, fontWeight = FontWeight.Normal, maxLines = 1,
                    style = TextStyle(fontFeatureSettings = "tnum"), modifier = Modifier.weight(1f))
            }
        }
        if (statusText != null)
            Text(statusText, fontSize = 11.sp, color = if (statusText == S.pendingMeasure) Color(0xFF64748B) else Muted,
                modifier = Modifier.padding(top = 2.dp), maxLines = 1)
        if (reserveDelta) Spacer(Modifier.height(40.dp))
      } // 文字区
    }
}

// v28 卡内迷你折线：最近10次，高24dp无坐标轴，末点亮点，进入从左到右描出
// v61 complete（测速完成态）强制完整：初值即 1、绘制进度恒 1，动画被中断或重组也直接完整描到末点+亮点
@Composable fun MiniSpark(data: List<Float>, col: Color, complete: Boolean = false, live: Boolean = false, active: Boolean = false, endValue: Float? = null, modifier: Modifier = Modifier.fillMaxWidth().height(54.dp), immersive: Boolean = false) {
    // 描绘动画只在首次出现时播一次；实时采样新点追加不重播、不跳点
    val reveal = remember { Animatable(if (complete || live) 1f else 0f) }
    LaunchedEffect(complete, live) {
        if (complete || live) reveal.snapTo(1f)
        else if (reveal.value == 0f) reveal.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }
    val progress = if (complete || live) 1f else reveal.value
    // v3 末端圆点仅该卡阶段进行中显示，完成后淡出
    val dotAlpha by animateFloatAsState(if (active) 1f else 0f, tween(300), label = "sparkDot")
    // 历史曲线形态平滑过渡；实时模式直接用真实样本，不经形态插值（防样本已更新曲线未跟上）
    var fromData by remember { mutableStateOf(data) }
    var toData by remember { mutableStateOf(data) }
    val morph = remember { Animatable(1f) }
    LaunchedEffect(data, complete, live) {
        if (data != toData) {
            fromData = toData; toData = data
            if (live || complete || fromData.size < 2 || data.size < 2) morph.snapTo(1f)
            else { morph.snapTo(0f); morph.animateTo(1f, tween(450, easing = FastOutSlowInEasing)) }
        }
    }
    fun resample(src: List<Float>, n: Int): List<Float> {
        if (src.size < 2 || n < 2) return src
        return (0 until n).map { i ->
            val pos = i.toFloat() * (src.size - 1) / (n - 1)
            val loI = pos.toInt().coerceAtMost(src.size - 2); val f = pos - loI
            src[loI] + (src[loI + 1] - src[loI]) * f
        }
    }
    val rawShown = when {
        live -> data // 真实样本直达渲染
        morph.value >= 1f || toData.size < 2 -> toData
        else -> {
            val oldR = resample(fromData, toData.size)
            toData.indices.map { oldR[it] + (toData[it] - oldR[it]) * morph.value }
        }
    }
    // v152波纹C（Reed选）：历史段平滑保留、末端两三点渐入实时值、末点严格落当前值。
    // 旧居中中值+5点平均每来新采样会回改最近数个历史点（模拟最大位移2.67），波形跳动锯齿；
    // 改因果EMA(α0.45，只依赖当前及过去样本)：追加新点历史段零位移，采样±15锯齿压到约±4，
    // 形状保留不滞后成直线；末三点再按0.30/0.60/1.0渐入当前展示值，末点严格相等。
    val shownData = if (rawShown.size < 5) {
        // v6末点=当前/最终展示值（样本少时同样严格对值）
        if (endValue != null && rawShown.size >= 2) rawShown.dropLast(1) + endValue else rawShown
    } else {
        val avg = mutableListOf<Float>()
        for (v in rawShown) avg += if (avg.isEmpty()) v else avg.last() + 0.45f * (v - avg.last())
        // v6末点严格落当前/最终展示值：实时样本是区间速率、卡片是累计平均，
        // 山包回落后末端低于展示值（上传68.8曲线末端低位）；末点以展示值为准，yMax随之含末点
        val endV = endValue ?: if (complete) rawShown.last() else null
        if (endV != null && avg.size >= 4) {
            // 末三点渐进靠拢展示值，避免单点强制造成末端钩子
            avg[avg.size-3] += (endV - avg[avg.size-3]) * 0.30f
            avg[avg.size-2] += (endV - avg[avg.size-2]) * 0.60f
            avg[avg.size-1] = endV
            if (complete && avg[avg.size-2] < endV * 0.45f)
                avg[avg.size-2] = (avg[avg.size-3] + endV) / 2f
        }
        avg
    }
    // v3定稿A：高60dp贴边；无方格，只留45%高参考虚线；线1.4dp（v4收细）；填充渐隐至0融进卡底
    val refCol = if (LightMode) Color(0xFF0F172A).copy(alpha = 0.06f) else Color.White.copy(alpha = 0.06f)
    Canvas(modifier) { // 沉浸试版整卡背景；非沉浸54dp
        if (shownData.size < 2 || shownData.all { it <= 0f }) return@Canvas // v147 空态全空不留虚线
        // v147 删45%参考虚线（碍眼）
        // 沉浸试版v2：去掉左右alpha渐隐蒙版，波形顶边硬切断铺满整卡；
        // Reed定：波纹真感靠幕色与边缘切断体现，淡化吃幕色
        var lastPt: Offset? = null
        clipRect(right = size.width * progress.coerceIn(0f, 1f)) {
            val padTop = if (immersive) 84.dp.toPx() else 4.dp.toPx() // 沉浸v2遮挡规避：峰值上限压到数值+副文案行下方，不穿字（卡高126，文字区约80）
            // 纵轴从0开始（最关键）：yMin=0，yMax=max(最大样本,当前值,1)*1.22，曲线稳居中上部
            val yMax = maxOf(shownData.max(), shownData.last(), 1f) * 1.1f // v149 yMax收紧×1.1，曲线占满波形区高度
            fun xAt(i: Int) = size.width * i / (shownData.size - 1) // v150 全幅顶边
            val padBottom = if (immersive) 6.dp.toPx() else 9.dp.toPx()
            fun yAt(v: Float) = size.height - padBottom - (size.height - padTop - padBottom) * (v / yMax).coerceIn(0f, 1f)
            val pts = shownData.indices.map { Offset(xAt(it), yAt(shownData[it])) }
            lastPt = pts.last()
            // 平滑贝塞尔连接真实点（Catmull-Rom，控制点钳制防过冲），不加人为抖动
            val path = Path().apply {
                moveTo(pts[0].x, pts[0].y)
                for (i in 0 until pts.size - 1) {
                    val p0 = pts[maxOf(i - 1, 0)]; val p1 = pts[i]; val p2 = pts[i + 1]; val p3 = pts[minOf(i + 2, pts.size - 1)]
                    val c1 = Offset(p1.x + (p2.x - p0.x) / 6f, (p1.y + (p2.y - p0.y) / 6f).coerceIn(padTop, size.height))
                    val c2 = Offset(p2.x - (p3.x - p1.x) / 6f, (p2.y - (p3.y - p1.y) / 6f).coerceIn(padTop, size.height))
                    cubicTo(c1.x, c1.y, c2.x, c2.y, p2.x, p2.y)
                }
            }
            val fill = Path().apply {
                addPath(path)
                lineTo(pts.last().x, size.height); lineTo(pts.first().x, size.height); close()
            }
            // 沉浸试版v2 幕色自然过渡：多停靠点平滑衰减（近线浓、向下渐淡），不生硬分层、无塑料感
            drawPath(fill, Brush.verticalGradient(
                colorStops = if (immersive) {
                    val a = if (LightMode) 0.28f else 0.36f
                    arrayOf(0f to col.copy(alpha = a), 0.18f to col.copy(alpha = a * 0.78f),
                        0.38f to col.copy(alpha = a * 0.55f), 0.58f to col.copy(alpha = a * 0.36f),
                        0.76f to col.copy(alpha = a * 0.22f), 0.90f to col.copy(alpha = a * 0.13f),
                        1f to col.copy(alpha = a * 0.08f))
                }
                else arrayOf(0f to col.copy(alpha = if (LightMode) 0.16f else 0.18f),
                    0.35f to col.copy(alpha = if (LightMode) 0.04f else 0.05f),
                    0.65f to col.copy(alpha = 0f), 1f to col.copy(alpha = 0f)),
                startY = padTop, endY = size.height))
            // 沉浸v2 线幕融合：线是幕色波纹边——线下同色柔光晕逐层过渡，边与幕一体不分离
            if (immersive) {
                drawPath(path, col.copy(alpha = 0.14f), style = Stroke(7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(path, col.copy(alpha = 0.28f), style = Stroke(3.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            }
            drawPath(path, col, style = Stroke(1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
        // 沉浸试版v2 阶段圆点中心内收4dp不被卡边裁半（波形本身顶边硬切）
        if (dotAlpha > 0.01f && lastPt != null) {
            val c = Offset(size.width - 4.dp.toPx(), lastPt!!.y)
            drawCircle(if (LightMode) Color.White else CardC, 3.4.dp.toPx(), c, alpha = dotAlpha)
            drawCircle(col, 2.6.dp.toPx(), c, alpha = dotAlpha)
        }
    }
}
@Composable fun SvcCell(e: Engine, idx: Int, dialog: (Pair<String, String>) -> Unit, breath: Breath? = null) {
    val ctx = LocalContext.current
    val name = Engine.SERVICES[idx][0]
    val resId = remember(name) { ctx.resources.getIdentifier(Engine.SERVICES[idx][2], "drawable", ctx.packageName) }
    // 行距收紧（vertical 6dp）；最后一行 X/Telegram 在前两列左对齐（空列占位保网格）
    val blocked = e.svcStatus[idx].color == Engine.RED
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
        .background(if (blocked) RedC.copy(alpha = 0.08f) else Color.Transparent) // 天蓝v3不可访问格子8%底
        // 沉浸试版v6 格子去底块裸图标
        .clickable { dialog(name + S.checkDetails to L((e.svcDetail[idx] ?: "未检测").let { if (it == "等待检测…") "未检测" else it })) } // v127 空态详情
        .padding(vertical = 5.dp, horizontal = 4.dp), horizontalAlignment = Alignment.CenterHorizontally) { // v171 格子上下8→5
        // 圆角底托 + 微内边距，白底图标不直接贴深色卡、降刺眼
        if (resId != 0) Image(painterResource(resId), name,
            Modifier.size(28.dp).clip(RoundedCornerShape(8.dp)).alpha(0.94f)) // v171 图标32→28降格高（沉浸试版v6 裸图标）
        val st = e.svcStatus[idx]
        val unknown = st.text.contains("未知")
        // 天蓝v3网站测通：可访问✓绿+文字灰常规，不可访问文字✗红，未知灰，品牌图标不改
        Text(name, fontSize = 11.sp, lineHeight = 13.sp, color = if (blocked) RedC else Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 3.dp)) // v171 名距4→3、行高收紧
        val stText = st.text.removePrefix("? ").removePrefix("？ ").ifEmpty { "未检测" }
        val stAnnotated = buildAnnotatedString {
            if (stText.startsWith("✓")) {
                withStyle(SpanStyle(color = Green)) { append("✓") }
                withStyle(SpanStyle(color = Muted)) { append(L(stText.drop(1).trim()).let { if (it.isEmpty()) it else " $it" }) }
            } else withStyle(SpanStyle(color = when {
                blocked -> RedC; unknown -> Muted; else -> Muted })) {
                append(if (LangEn && blocked) "✗ down" else L(stText)) } // v171 英文Unreachable格内裁边改短down，与汇总行同词
        }
        Text(stAnnotated, fontSize = 11.sp, lineHeight = 13.sp,
            fontWeight = if (blocked) FontWeight.Bold else FontWeight.Normal,
            color = Muted, maxLines = 1, softWrap = false)
    }
}

// ---- DynamicSpeedGauge 天蓝v13：刻度统一径向拉开间距（指针保持v12）----
// 深蓝粗弧带底轨（平头收尾）+ 弧带从起点到指针角度填阶段色 alpha0.25
// （下载蓝/上传紫，随 needleDeg 同步、颜色200ms过渡）+ 刻度数字贴弧带内缘、
// 沿弧切线旋转 + 银白细长楔形指针（根部约5.2dp、尖端收细且缩短约13dp、
// 与刻度数字内缘留约13dp间隙不压字、
// 无尾巴，银白渐变不随阶段变色）+ 空心小轴心（银白圆环、中心镂空透底）。
// 角度由同一展示值经 speedToFrac 非线性刻度映射；v9去抖：指针改
// animateFloatAsState spring(阻尼1.0临界, 刚度140)——目标逐帧变化时重定向
// 保留当前速度（旧 Animatable+LaunchedEffect 每帧重启 animateTo、速度被打断
// 是抖动主因），刚度190→140再压一层采样毛刺，真实跟随不毛刺、无过冲
// （卡片/读数同源逻辑不变），减少动态时 tween100 快速到位。读数+Mbps 仍在表盘底部缺口、
// 颜色随阶段（下载蓝/上传紫，unitColor 200ms 过渡），阶段文字单行在其下方，
// 表盘区高度不变。四场景图标恒灰不染色、5点表分不变。
object GaugeFx {
    const val START_DEG = 135f
    const val SWEEP_DEG = 270f
}

private val GAUGE_TICKS = floatArrayOf(0f, 5f, 10f, 25f, 50f, 100f, 250f, 500f, 1000f)
private val GAUGE_TICKS_GIGA = floatArrayOf(0f, 10f, 20f, 50f, 100f, 200f, 500f, 1000f, 2000f) // v157 超900扩量程

private fun speedToFrac(speedMbps: Float, ticks: FloatArray = GAUGE_TICKS): Float {
    if (speedMbps <= 0f) return 0f
    if (speedMbps >= ticks.last()) return 1f
    for (i in 0 until ticks.size - 1) {
        val lo = ticks[i]; val hi = ticks[i + 1]
        if (speedMbps <= hi) {
            // v5段内对数插值：刻度标签角度严格对应数值（100/250等），0-5段线性
            val f = if (lo <= 0f) (speedMbps - lo) / (hi - lo)
                else kotlin.math.ln(speedMbps / lo) / kotlin.math.ln(hi / lo)
            return (i + f) / (ticks.size - 1)
        }
    }
    return 1f
}

@Composable
fun DynamicSpeedGauge(speedMbps: Float, modifier: Modifier = Modifier,
                      reducedMotion: Boolean = false,
                      statusText: String? = null, statusKey: String = "", unitColor: Color? = null) {
    val shown = speedMbps.coerceAtLeast(0f) // 与卡片同源展示值，底部读数直接显此值不二次动画
    // v157 量程自适应：超900扩到2000不顶格；扩后锁定不随回落抖动，回零（新一轮）恢复1000
    var gigaRange by remember { mutableStateOf(shown > 900f) }
    LaunchedEffect(shown) {
        if (shown > 900f) gigaRange = true else if (shown < 1f) gigaRange = false
    }
    val ticks = if (gigaRange) GAUGE_TICKS_GIGA else GAUGE_TICKS
    // 天蓝v9指针去抖：目标=同一展示值的非线性刻度角。animateFloatAsState 在
    // 目标逐帧变化时重定向并保留当前速度，不像旧 LaunchedEffect+animateTo
    // 每帧重启打断速度；临界阻尼1.0无过冲，刚度140比v8的190更稳、压采样
    // 毛刺，阶跃仍约0.3s跟上真实变化，不迟滞成假表。
    val targetDeg = GaugeFx.START_DEG + GaugeFx.SWEEP_DEG * speedToFrac(shown, ticks)
    val needleDeg by animateFloatAsState(targetDeg,
        if (reducedMotion) tween(100, easing = FastOutSlowInEasing)
        else spring(dampingRatio = 1f, stiffness = 140f),
        label = "needleDeg")
    val needleColor by animateColorAsState(unitColor ?: Accent,
        tween(200, easing = FastOutSlowInEasing), label = "gaugeCol") // 天蓝v6阶段色200ms过渡
    val paint = remember {
        android.graphics.Paint().apply {
            isAntiAlias = true; isSubpixelText = true; isLinearText = true
            textAlign = android.graphics.Paint.Align.CENTER
        }
    }

    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = minOf(maxWidth, maxHeight)
        Canvas(Modifier.size(side)) {
            val c = Offset(center.x, center.y - 10.dp.toPx()) // 圆心位置沿用v5（表盘区高度不变）
            val r = size.minDimension / 2f - 21.dp.toPx() // 弧带中心半径沿用v5校准
            val start = GaugeFx.START_DEG; val sweep = GaugeFx.SWEEP_DEG
            // 天蓝v8深蓝粗弧带底轨：约28dp宽、平头收尾、无刻度线（参考图）
            val bandW = 28.dp.toPx()
            drawArc(when { LightMode -> SkyTheme.GaugeBandLight; AmoledMode -> SkyTheme.AmoledGaugeBand; else -> SkyTheme.GaugeBand }, // v163 纯黑弧带压暗降饱和
                start, sweep, false,
                Offset(c.x - r, c.y - r), Size(r * 2f, r * 2f),
                style = Stroke(bandW, cap = StrokeCap.Butt))
            // 天蓝v10弧带阶段色填充：从起点填到指针当前角度，阶段色 alpha0.25
            // 叠在深蓝底轨上（下载蓝/上传紫，needleColor 已含200ms阶段过渡）；
            // sweep 取动画后 needleDeg，填充末端与指针角度严格同位、平头收尾
            val fillSweep = (needleDeg - start).coerceIn(0f, sweep)
            if (fillSweep > 0.01f) {
                drawArc(needleColor.copy(alpha = 0.25f),
                    start, fillSweep, false,
                    Offset(c.x - r, c.y - r), Size(r * 2f, r * 2f),
                    style = Stroke(bandW, cap = StrokeCap.Butt))
            }
            // 刻度数字贴弧带内缘、统一径向对齐（天蓝v13）：文字轴线全圈
            // 沿同一径向规则（切线方向读数、字顶朝外），但旋转角落入
            // 倒置区（90°–270°）的标签翻转180°读数朝内，避免0/5/500/1000
            // 倒置斜排显廉价；全圈无一倒置、径向轴线仍统一。固定浅灰
            // 不点亮不变色。标签半径外移约4dp（中心距弧带内缘15→11dp，
            // 字外缘与弧带仍留约7dp）拉开相邻刻度弧长间距，右半侧
            // 100/250/500/1000不再挤；字号11.5→11sp再让一点呼吸，
            // 全圈统一字号（1000不单独缩小）。角度映射/指针指向不变。
            val labelCol = when { LightMode -> SkyTheme.LightMuted; AmoledMode -> SkyTheme.AmoledGaugeLabel; else -> SkyTheme.GaugeLabel } // v163 纯刻度灰白压一档
            for (idx in ticks.indices) {
                val v = ticks[idx]
                val f = idx.toFloat() / (ticks.size - 1)
                val deg = start + sweep * f
                val a = Math.toRadians(deg.toDouble())
                paint.textSize = (if (side < 220.dp) 8.5f else 11f).dp.toPx()
                paint.setShadowLayer(0f, 0f, 0f, 0)
                paint.color = android.graphics.Color.argb(235,
                    (labelCol.red * 255).toInt(), (labelCol.green * 255).toInt(),
                    (labelCol.blue * 255).toInt())
                val rr = r - bandW / 2f - 11.dp.toPx() // v13外移拉开弧长间距、全圈同半径
                val lx = c.x + rr * cos(a).toFloat(); val ly = c.y + rr * sin(a).toFloat()
                val rot = (deg + 90f) % 360f
                val readRot = if (rot > 90f && rot < 270f) rot - 180f else rot // 倒置区翻转、全圈可读
                with(drawContext.canvas.nativeCanvas) {
                    save(); translate(lx, ly); rotate(readRot)
                    drawText(v.toInt().toString(), 0f, paint.textSize * 0.35f, paint)
                    restore()
                }
            }
            // 天蓝v12银白指针（Reed定：按截图长短、后段宽前段针尖）：
            // 后段约6.6dp宽、到约42%长处肩部约4dp宽，前段再渐收至
            // 针尖小圆尖；v11尖端贴刻度数字内侧显得太长、零位压到
            // 「0」，v12尖端半径再内收约13dp，与数字内缘留约13dp
            // 间隙（数字中心半径 r-29dp、径向半高约4dp，尖端 r-48dp），
            // 指向仍对刻度、角度映射不变；两边用二次曲线平滑过渡
            // （后段饱满、前段利落），不留直线折角锯齿；
            // 无尾巴（针身只从圆心向外，圆心后不留配重段）；
            // 空心小轴心：银白圆环外径约9.2dp、环宽约1.8dp，中心镂空透底，
            // 与针根宽度比例协调；银白沿针身渐变（根部暗银→尖端亮银），
            // 针身与轴心环不随阶段变色。边缘平滑抗锯齿：同路径细描边
            // 圆角连接 + 尖端/根部圆弧过渡，放大不毛边、不改变细长比例。
            val na = Math.toRadians(needleDeg.toDouble())
            val dir = Offset(cos(na).toFloat(), sin(na).toFloat())
            val perp = Offset(-dir.y, dir.x)
            val rootHalf = 3.3.dp.toPx() // 后段宽：根部约6.6dp
            val shoulderHalf = 2.0.dp.toPx() // 肩部（约42%长处）约4dp宽
            val tipHalf = 0.28.dp.toPx() // 前段针尖
            val tipLen = (r - bandW / 2f - 34.dp.toPx()).coerceAtLeast(24.dp.toPx())
            val tipOuter = c + dir * tipLen
            val shoulder = c + dir * (tipLen * 0.42f)
            val tipC = tipOuter - dir * tipHalf // 小圆尖帽中心，外缘与刻度数字留间隙
            val silverBrush = Brush.linearGradient( // v163 纯黑指针银白压一档防发晕
                listOf(if (AmoledMode) SkyTheme.AmoledNeedleSilverDim else SkyTheme.NeedleSilverDim,
                       when { LightMode -> Color(0xFF64748B); AmoledMode -> SkyTheme.AmoledNeedleSilver; else -> SkyTheme.NeedleSilver }),
                start = c, end = tipOuter)
            val needlePath = Path().apply {
                moveTo(c.x + perp.x * rootHalf, c.y + perp.y * rootHalf)
                // 后段宽：根部到肩部缓收（曲线饱满、无折角）
                quadraticBezierTo(
                    c.x + dir.x * tipLen * 0.20f + perp.x * (rootHalf + shoulderHalf) / 2f,
                    c.y + dir.y * tipLen * 0.20f + perp.y * (rootHalf + shoulderHalf) / 2f,
                    shoulder.x + perp.x * shoulderHalf,
                    shoulder.y + perp.y * shoulderHalf)
                // 前段针尖：肩部到尖端渐收成针尖（曲线利落、抗锯齿）
                quadraticBezierTo(
                    shoulder.x + dir.x * tipLen * 0.34f + perp.x * shoulderHalf * 0.42f,
                    shoulder.y + dir.y * tipLen * 0.34f + perp.y * shoulderHalf * 0.42f,
                    tipC.x + perp.x * tipHalf, tipC.y + perp.y * tipHalf)
                // 尖端小圆帽：收尖精细不扎眼、边缘平滑
                quadraticBezierTo(tipOuter.x + perp.x * tipHalf,
                    tipOuter.y + perp.y * tipHalf,
                    tipOuter.x, tipOuter.y)
                quadraticBezierTo(tipOuter.x - perp.x * tipHalf,
                    tipOuter.y - perp.y * tipHalf,
                    tipC.x - perp.x * tipHalf, tipC.y - perp.y * tipHalf)
                quadraticBezierTo(
                    shoulder.x + dir.x * tipLen * 0.34f - perp.x * shoulderHalf * 0.42f,
                    shoulder.y + dir.y * tipLen * 0.34f - perp.y * shoulderHalf * 0.42f,
                    shoulder.x - perp.x * shoulderHalf,
                    shoulder.y - perp.y * shoulderHalf)
                quadraticBezierTo(
                    c.x + dir.x * tipLen * 0.20f - perp.x * (rootHalf + shoulderHalf) / 2f,
                    c.y + dir.y * tipLen * 0.20f - perp.y * (rootHalf + shoulderHalf) / 2f,
                    c.x - perp.x * rootHalf, c.y - perp.y * rootHalf)
                // 根部半圆收尾（无尾巴）：弧线绕过圆心后侧与对边相接，
                // 随后空心轴心环盖住根部中心，只露针身与圆环
                val rootBack = c - dir * rootHalf
                quadraticBezierTo(rootBack.x - perp.x * rootHalf,
                    rootBack.y - perp.y * rootHalf, rootBack.x, rootBack.y)
                quadraticBezierTo(rootBack.x + perp.x * rootHalf,
                    rootBack.y + perp.y * rootHalf,
                    c.x + perp.x * rootHalf, c.y + perp.y * rootHalf)
                close()
            }
            drawPath(needlePath, silverBrush)
            // 抗锯齿：同路径细描边圆角连接平滑斜边阶梯（放大不毛边），
            // 描边与针身同渐变、仅约0.7dp不改变细长比例
            drawPath(needlePath, silverBrush,
                style = Stroke(0.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
            // 空心小轴心：先以页底色镂空中心（透底观感、盖住针根中心），
            // 再画银白圆环；浅色环用灰银保对比
            drawCircle(color = Bg,
                radius = 3.7.dp.toPx(), center = c)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(when { LightMode -> Color(0xFF94A3B8); AmoledMode -> SkyTheme.AmoledNeedleSilver; else -> SkyTheme.NeedleSilver },
                           when { LightMode -> Color(0xFF64748B); AmoledMode -> SkyTheme.AmoledNeedleSilverDim; else -> SkyTheme.NeedleSilverDim }),
                    center = c, radius = 4.6.dp.toPx()),
                radius = 3.7.dp.toPx(), center = c,
                style = Stroke(1.8.dp.toPx()))
        }
        // 底部缺口读数（v155数字上调、其下加灰色Mbps小字，等宽防抖）；
        // 字号随刻度标签半径缩放，半宽不压0/1000标签；Mbps居中在数字与
        // 阶段文字之间、恒灰不随阶段染色，状态行位置不变不顶四标
        val numText = if (speedMbps < 0f) "— —"
            else String.format(java.util.Locale.US, "%.1f", shown)
        val rDp = side.value / 2f - 21f
        val labelR = rDp - 27f // 天蓝v8数字贴弧内后读数位（底部缺口、0/1000之间）
        val labelCenterY = side.value / 2f - 10f + labelR * 0.7071f
        val numFontSp = (labelR * 0.30f).coerceIn(20f, 38f)
        // v155数字上调6dp给Mbps让位
        Box(Modifier.align(Alignment.TopCenter).offset(y = (labelCenterY - numFontSp * 0.62f - 6f).dp)) {
            Text(numText, fontSize = numFontSp.sp, lineHeight = numFontSp.sp,
                maxLines = 1, softWrap = false, fontWeight = FontWeight.Medium,
                color = needleColor, letterSpacing = (-0.5).sp,
                style = TextStyle(fontFeatureSettings = "tnum"))
        }
        // v156 Mbps上下间距对等：数字底=labelCenterY+0.38F-6、状态行顶=
        // labelCenterY+0.62F+9，Mbps高13居中于两者之间，上下留白同为0.12F+1
        Box(Modifier.align(Alignment.TopCenter)
            .offset(y = (labelCenterY + numFontSp * 0.5f - 5f).dp)) {
            Text("Mbps", fontSize = 11.sp, lineHeight = 13.sp,
                maxLines = 1, softWrap = false, color = Muted)
        }
        if (statusText != null) {
            Box(Modifier.align(Alignment.TopCenter)
                .offset(y = (labelCenterY + numFontSp * 0.62f + 9f).dp)) { // 天蓝v13状态行与读数间距4→9dp、行高放松，不再紧贴数字
                GaugeStatus(statusText, needleColor, statusKey)
            }
        }
    }
}


// ---- v27 历史记录：解析引擎历史行（MM-dd HH:mm 节点 ↓下载 ↑上传 延迟Xms 抖动Yms），只改视觉不动数据 ----
data class HistEntry(val date: String, val time: String, val node: String,
                     val down: Float?, val up: Float?, val ping: Int?, val jitter: Int?)

fun parseHistory(text: String): List<HistEntry> =
    text.lines().filter { it.isNotBlank() && it.trim() != "暂无" }.map { line ->
        val m = Regex("""^(\d{2}-\d{2})\s+(\d{2}:\d{2})\s+(.*?)\s+↓([\d.]+)\s+↑([\d.]+|不支持).*?延迟(\d+)ms\s+抖动(\d+)ms""")
            .find(line.trim())
        if (m != null) HistEntry(m.groupValues[1], m.groupValues[2], m.groupValues[3],
            m.groupValues[4].toFloatOrNull(), m.groupValues[5].toFloatOrNull(),
            m.groupValues[6].toIntOrNull(), m.groupValues[7].toIntOrNull())
        else {
            fun num(mark: String): Float? {
                val i = line.indexOf(mark); if (i < 0) return null
                return line.substring(i + mark.length).takeWhile { it.isDigit() || it == '.' }.toFloatOrNull()
            }
            HistEntry("", Regex("""\d{2}:\d{2}""").find(line)?.value ?: "--:--", S.speedTab,
                num("↓"), num("↑"), num("延迟")?.toInt(), num("抖动")?.toInt())
        }
    }

// v4 记录列表去卡片化：同一容器内细分割线分隔，节点灰字右对齐，延迟/抖动纯文本按主页面阈值着色
@Composable fun HistoryList(text: String) {
    val entries = parseHistory(text) // 新→旧
    if (entries.isEmpty()) {
        Text(S.noneYet, fontSize = 14.sp, color = Muted); return
    }
    fun gradeColor(grade: String?): Color = when (grade) {
        S.gradeExcellent, S.gradeGood -> CyberGreen
        S.gradeFair -> Amber
        S.gradeWeak -> if (LightMode) RedC else RedC
        else -> Muted
    }
    val divider = if (LightMode) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.06f)
    // v103 字体缩放防裁：固定 dp 列宽+sp 字在缩放>1 时数值折行被 maxLines=1 藏掉
    // （平板实证小数/延迟全缺）。数值列改 widthIn(min)+softWrap=false，列宽随 fontScale
    // 放大；整行估宽超可用宽时记录行字号等比缩小兜底（手机 1.3 缩放数值完整不溢出），
    // 同一宽度下所有行同系数，小数点对齐保留
    BoxWithConstraints(Modifier.fillMaxWidth()) {
    val fs = androidx.compose.ui.platform.LocalDensity.current.fontScale
    val needDp = (if (LangEn) 302f else 308f) * fs + 52f // v171 英文Ping/Jitter标签估宽；数值/Mbps/延迟抖动列+固定间距+中间留白兜底
    val k = if (needDp > maxWidth.value) (maxWidth.value / needDp).coerceAtLeast(0.7f) else 1f
    val valSp = 15f * k; val mbpsSp = 10f * k; val pingSp = 13f * k; val pingLabSp = 12f * k
    val valCol = (50f * fs * k).dp; val pingCol = (78f * fs * k).dp
    Column {
        entries.forEachIndexed { index, en ->
            Column(Modifier.fillMaxWidth().padding(vertical = 7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // v6 日期时间与右边节点名同色 Muted 灰，去粗体等宽字体
                    Text((if (en.date.isNotEmpty()) en.date + " " else "") + en.time,
                        fontSize = 12.sp, fontWeight = FontWeight.Normal, color = Muted,
                        style = TextStyle(fontFeatureSettings = "tnum"), maxLines = 1, softWrap = false)
                    Spacer(Modifier.width(12.dp))
                    Text(L(en.node), fontSize = 11.sp, color = Muted, maxLines = 1,
                        overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End,
                        modifier = Modifier.weight(1f))
                }
                Spacer(Modifier.height(3.dp))
                // v6 左边下载/上传各带 Mbps；数值列右对齐固定宽保小数点竖直对齐，
                // tabular 等宽数字不用等宽字体；右边延迟/抖动位置样式保持 v5 不动
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(buildAnnotatedString {
                        withStyle(SpanStyle(color = Accent)) { append("↓") }
                        withStyle(SpanStyle(color = OnS)) {
                            append(en.down?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "--")
                        }
                    }, fontSize = valSp.sp, fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum"), maxLines = 1, softWrap = false,
                        textAlign = TextAlign.End, modifier = Modifier.widthIn(min = valCol))
                    Spacer(Modifier.width(5.dp))
                    Text("Mbps", fontSize = mbpsSp.sp, color = Muted, maxLines = 1, softWrap = false,
                        modifier = Modifier.padding(top = 3.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(buildAnnotatedString {
                        withStyle(SpanStyle(color = cardUploadColor())) { append("↑") }
                        withStyle(SpanStyle(color = OnS)) {
                            append(en.up?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: S.notSupported)
                        }
                    }, fontSize = valSp.sp, fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum"), maxLines = 1, softWrap = false,
                        textAlign = TextAlign.End, modifier = Modifier.widthIn(min = valCol))
                    Spacer(Modifier.width(5.dp))
                    Text("Mbps", fontSize = mbpsSp.sp, color = Muted, maxLines = 1, softWrap = false,
                        modifier = Modifier.padding(top = 3.dp))
                    Spacer(Modifier.width(8.dp)) // v171 保底间距，Mbps与延迟标签不再粘连
                    Spacer(Modifier.weight(1f))
                    Text(buildAnnotatedString {
                        withStyle(SpanStyle(color = Muted, fontSize = pingLabSp.sp, fontWeight = FontWeight.Normal)) {
                            append(tr("延迟 ", "Ping ")) // v171 英文Latency改短Ping，Jitter保留全称
                        }
                        withStyle(SpanStyle(color = gradeColor(en.ping?.let { latencyGrade(it.toFloat()) }))) {
                            append((en.ping?.toString() ?: "--") + " ms")
                        }
                    }, fontSize = pingSp.sp, fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum"), maxLines = 1, softWrap = false,
                        modifier = Modifier.widthIn(min = pingCol))
                    Spacer(Modifier.width(6.dp))
                    Text(buildAnnotatedString {
                        withStyle(SpanStyle(color = Muted, fontSize = pingLabSp.sp, fontWeight = FontWeight.Normal)) {
                            append(tr("抖动 ", "Jitter "))
                        }
                        withStyle(SpanStyle(color = gradeColor(en.jitter?.let { jitterGrade(it.toFloat()) }))) {
                            append((en.jitter?.toString() ?: "--") + " ms")
                        }
                    }, fontSize = pingSp.sp, fontWeight = FontWeight.Bold,
                        style = TextStyle(fontFeatureSettings = "tnum"), maxLines = 1, softWrap = false, textAlign = TextAlign.End,
                        modifier = Modifier.widthIn(min = pingCol))
                }
            }
            if (index < entries.lastIndex)
                Box(Modifier.fillMaxWidth().height(1.dp).background(divider))
        }
    }
    }
}

// v4 折线图：Y 轴只留 10/100/500；上传浅紫蓝、下载绿；无渐变填充，
// 只画最新/最高/游标选中点；最高点标数值；X 轴首尾时间；点/拖游标与描出动画保留。
@Composable fun HistoryChart(text: String, breath: Breath) {
    val entries = remember(text) { parseHistory(text).reversed() } // 旧→新
    val max = entries.flatMap { listOfNotNull(it.down, it.up) }.maxOrNull() ?: 0f
    var selected by remember(text) { mutableStateOf<Int?>(null) }
    val reveal = remember(text) { Animatable(0f) }
    LaunchedEffect(text) {
        reveal.snapTo(0f)
        reveal.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
    }
    val paint = remember {
        android.graphics.Paint().apply { isAntiAlias = true }
    }
    Column {
        Row {
            Text(S.dashDownload, color = Accent, fontSize = 12.sp); Spacer(Modifier.width(16.dp)) // 天蓝v2记录图下载跟主题
            Text(S.dashUpload, color = cardUploadColor(), fontSize = 12.sp); Spacer(Modifier.weight(1f))
            if (max > 0) Text((if (LangEn) "Max " else "最高 ") + String.format(java.util.Locale.US, "%.1f", max) + " Mbps", color = Muted, fontSize = 12.sp)
        }
        if (entries.size < 2 || max <= 0) {
            Text(S.historyTrendHint, color = Muted, fontSize = 12.sp,
                modifier = Modifier.padding(top = 8.dp))
            return@Column
        }
        BoxWithConstraints(Modifier.fillMaxWidth().height(132.dp).padding(top = 6.dp)) { // 沉浸试版v6 图区限高收紧
            val density = androidx.compose.ui.platform.LocalDensity.current
            val plotLeftDp = 8f; val plotRightDp = maxWidth.value - 38f // 右侧留刻度字
            fun indexAt(xDp: Float): Int {
                val f = ((xDp - plotLeftDp) / (plotRightDp - plotLeftDp)).coerceIn(0f, 1f)
                return (f * (entries.size - 1)).roundToInt().coerceIn(0, entries.size - 1)
            }
            Canvas(Modifier.fillMaxSize()
                .pointerInput(entries.size, maxWidth) {
                    detectTapGestures { off ->
                        selected = indexAt(with(density) { off.x.toDp().value })
                    }
                }
                .pointerInput(entries.size, maxWidth) {
                    detectHorizontalDragGestures(
                        onDragStart = { off -> selected = indexAt(with(density) { off.x.toDp().value }) },
                        onHorizontalDrag = { change, _ ->
                            selected = indexAt(with(density) { change.position.x.toDp().value })
                            change.consume()
                        })
                }) {
                val left = plotLeftDp.dp.toPx(); val right = plotRightDp.dp.toPx()
                val top = 20.dp.toPx(); val bottom = size.height - 20.dp.toPx() // 沉浸试版v6 标签不压线留顶距
                val plotW = right - left; val plotH = bottom - top
                fun xAt(i: Int) = left + plotW * i / (entries.size - 1)
                // v137 低峰值动态纵轴让曲线饱满；高峰值保留非线性刻度
                val axisTop = when {
                    max < 100f -> 120f
                    max <= 150f -> 180f
                    else -> 0f
                }
                fun yAt(v: Float) = if (axisTop > 0f)
                    bottom - plotH * (v / axisTop).coerceIn(0f, 1f)
                    else bottom - plotH * speedToFrac(v)
                val gridVals = when {
                    axisTop == 120f -> listOf(10f, 50f, 100f)
                    axisTop == 180f -> listOf(50f, 100f, 150f)
                    else -> listOf(10f, 100f, 500f)
                }
                paint.textSize = 11.sp.toPx(); paint.textAlign = android.graphics.Paint.Align.LEFT
                for (gv in gridVals) {
                    val gy = yAt(gv)
                    drawLine(Overlay.copy(alpha = if (LightMode) 0.07f else 0.12f), Offset(left, gy), Offset(right, gy), 1.dp.toPx())
                    paint.color = if (LightMode) android.graphics.Color.argb(150, 100, 113, 132) else android.graphics.Color.argb(150, 167, 176, 200)
                    drawContext.canvas.nativeCanvas.drawText(gv.toInt().toString(),
                        right + 6.dp.toPx(), gy + 3.5.dp.toPx(), paint)
                }
                // X 轴首尾时间
                paint.textSize = 11.sp.toPx()
                paint.color = if (LightMode) android.graphics.Color.argb(170, 100, 113, 132) else android.graphics.Color.argb(170, 167, 176, 200)
                paint.textAlign = android.graphics.Paint.Align.LEFT
                drawContext.canvas.nativeCanvas.drawText(entries.first().time, left, size.height - 4.dp.toPx(), paint)
                paint.textAlign = android.graphics.Paint.Align.RIGHT
                drawContext.canvas.nativeCanvas.drawText(entries.last().time, right, size.height - 4.dp.toPx(), paint)

                val prog = reveal.value
                val bp = breath.pulse.value
                // 游标竖线（在曲线之下）
                selected?.let { si ->
                    drawLine(Overlay.copy(alpha = if (LightMode) 0.20f else 0.35f), Offset(xAt(si), top),
                        Offset(xAt(si), bottom), 1.dp.toPx())
                }
                // 全局最高点（标注数值）
                var maxIdx = -1; var maxIsDown = true
                entries.forEachIndexed { i, en ->
                    if ((en.down ?: -1f) >= max && maxIdx < 0) { maxIdx = i; maxIsDown = true }
                    if ((en.up ?: -1f) >= max && maxIdx < 0) { maxIdx = i; maxIsDown = false }
                }
                listOf(true to Accent, false to cardUploadColor()).forEach { (isDown, col) ->
                    val pts = entries.mapIndexedNotNull { i, en ->
                        (if (isDown) en.down else en.up)?.let { i to Offset(xAt(i), yAt(it)) }
                    }
                    if (pts.size < 2) return@forEach
                    // 平滑曲线：cubicTo 控制点取相邻点中点
                    val path = Path().apply {
                        moveTo(pts[0].second.x, pts[0].second.y)
                        for (k in 1 until pts.size) {
                            val prev = pts[k - 1].second; val cur = pts[k].second
                            val mid = Offset((prev.x + cur.x) / 2f, (prev.y + cur.y) / 2f)
                            cubicTo(mid.x, mid.y, mid.x, mid.y, cur.x, cur.y)
                        }
                    }
                    // 沉浸试版v6 幕色填充：曲线下渐变溶到底
                    val fillPath = Path().apply {
                        addPath(path)
                        lineTo(pts.last().second.x, bottom); lineTo(pts.first().second.x, bottom); close()
                    }
                    drawPath(fillPath, Brush.verticalGradient(
                        listOf(col.copy(alpha = if (LightMode) 0.20f else 0.28f),
                            col.copy(alpha = 0.06f), Color.Transparent),
                        startY = top, endY = bottom))
                    // trimPath 700ms 从左到右描出
                    val measure = PathMeasure(); measure.setPath(path, false)
                    val seg = Path()
                    if (measure.length > 0f && prog > 0f) {
                        measure.getSegment(0f, measure.length * prog, seg, true)
                        drawPath(seg, col, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round,
                            join = StrokeJoin.Round))
                    }
                    // 数据点 4dp 实心 + 2dp 白芯；仅最新一点与最高点保留光晕
                    pts.forEach { (i, pt) ->
                        if (pt.x > left + plotW * prog + 1f) return@forEach
                        val isLatest = i == entries.size - 1
                        val isMaxPt = i == maxIdx && isDown == maxIsDown
                        if (isLatest || isMaxPt || i == selected) {
                            drawCircle(col.copy(alpha = (0.16f + 0.14f * bp) * if (LightMode) 0.45f else 1f),
                                (7f + 2f * bp).dp.toPx(), pt)
                            drawCircle(col, 2.dp.toPx(), pt)
                            drawCircle(Color.White, 1.dp.toPx(), pt)
                        }
                        if (isMaxPt) {
                            paint.textSize = 11.sp.toPx()
                            paint.color = android.graphics.Color.argb(255,
                                (col.red * 255).toInt(), (col.green * 255).toInt(), (col.blue * 255).toInt())
                            paint.textAlign = when {
                                pt.x < left + 30.dp.toPx() -> android.graphics.Paint.Align.LEFT
                                pt.x > right - 30.dp.toPx() -> android.graphics.Paint.Align.RIGHT
                                else -> android.graphics.Paint.Align.CENTER
                            }
                            // v137 峰值标签避网格线：上下候选选离网格线更远者，同距优先上方
                            val aboveY = pt.y - 14.dp.toPx(); val belowY = pt.y + 18.dp.toPx() // 沉浸试版v6 标签离线
                            fun gridDist(y: Float) = gridVals.minOf { kotlin.math.abs(y - yAt(it)) }
                            val labelY = if (gridDist(aboveY) >= 8.dp.toPx() ||
                                gridDist(aboveY) >= gridDist(belowY)) aboveY else belowY
                            drawContext.canvas.nativeCanvas.drawText(
                                String.format(java.util.Locale.US, "%.1f", max),
                                pt.x, labelY.coerceIn(12.dp.toPx(), maxOf(12.dp.toPx(), bottom - 4.dp.toPx())), paint)
                        }
                    }
                }
            }
            // v5 游标浮窗：加宽 172dp 三行单行，节点去前缀，箭头按下载绿/上传浅紫蓝着色
            selected?.let { si ->
                val en = entries[si]
                val xDp = plotLeftDp + (plotRightDp - plotLeftDp) * si / (entries.size - 1)
                val boxWDp = 172f * androidx.compose.ui.platform.LocalDensity.current.fontScale // v103 浮窗宽随字体缩放，数值不溢出裁切
                val offX = (xDp - boxWDp / 2f).coerceIn(0f, (maxWidth.value - boxWDp).coerceAtLeast(0f))
                val nodeShort = en.node.substringAfter(" · ", en.node)
                Column(Modifier.offset(x = offX.dp, y = 0.dp).width(boxWDp.dp)
                    .clip(RoundedCornerShape(10.dp)).background(PopupBg).border(0.5.dp, BorderC, RoundedCornerShape(10.dp)) // v141 浮窗不透明零阴影
                    .padding(horizontal = 10.dp, vertical = 7.dp)) {
                    Text(en.time + " · " + L(nodeShort), fontSize = 11.sp, fontWeight = FontWeight.Bold,
                        color = OnS, maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                    Text(buildAnnotatedString {
                        withStyle(SpanStyle(color = Accent)) { append("↓") }
                        withStyle(SpanStyle(color = OnS)) {
                            append(en.down?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: "--")
                        }
                        append("  ")
                        withStyle(SpanStyle(color = cardUploadColor())) { append("↑") }
                        withStyle(SpanStyle(color = OnS)) {
                            append(en.up?.let { String.format(java.util.Locale.US, "%.1f", it) } ?: S.notSupported)
                        }
                        withStyle(SpanStyle(color = Muted)) { append(" Mbps") }
                    }, fontSize = 11.sp, fontFamily = FontFamily.Monospace,
                        maxLines = 1, softWrap = false)
                    Text(buildAnnotatedString {
                        withStyle(SpanStyle(color = Muted)) { append(tr("延迟 ", "Latency ")) }
                        withStyle(SpanStyle(color = OnS)) { append((en.ping?.toString() ?: "--") + " ms") }
                        withStyle(SpanStyle(color = Muted)) { append(S.jitterSep) }
                        withStyle(SpanStyle(color = OnS)) { append((en.jitter?.toString() ?: "--") + " ms") }
                    }, fontSize = 11.sp, fontFamily = FontFamily.Monospace,
                        maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

// v28 IP 页卡片依次从下往上淡入（间隔50ms）
@Composable fun FadeIn(index: Int, content: @Composable () -> Unit) {
    val anim = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(index * 50L)
        anim.animateTo(1f, tween(420, easing = FastOutSlowInEasing))
    }
    Box(Modifier.graphicsLayer {
        alpha = anim.value
        translationY = (1f - anim.value) * 18.dp.toPx()
    }) { content() }
}


// 沉浸试版v5 C：六项 Lucide 裸图标（route/lock/eye/server/flag/ban，
// lucide ISC License，https://lucide.dev）统一线宽1.5去圆角方块容器
@Composable fun RiskIcon(kind: String, col: Color) {
    val paths = remember(kind) {
        when (kind) {
            "detour" -> listOf("M9 19h8.5a3.5 3.5 0 0 0 0-7h-11a3.5 3.5 0 0 1 0-7H15")
            "lock" -> listOf("M7 11V7a5 5 0 0 1 10 0v4")
            "key" -> listOf("M10.4 10.4 20 20", "M16.2 16.2l-2.6 2.6", "M19 19l-2.2 2.2") // v172 Lucide key：左上圆环+斜杆+两齿（候选图朝向），圆环下方画
            "eye" -> listOf("M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0")
            "onion" -> listOf("M12 6.6C11.8 4.5 10.4 3 8.2 2.4", "M12 6.6C12.2 4.5 13.6 3 15.8 2.4", "M12 6.6C16.2 8.2 21 11.2 21 15.1C21 18.9 17 21.6 12 21.6C7 21.6 3 18.9 3 15.1C3 11.2 7.8 8.2 12 6.6Z", "M12 9.4C9.6 11.1 7.7 13 7.7 15.4C7.7 18 9.3 20 12 20.7", "M12 9.4C14.4 11.1 16.3 13 16.3 15.4C16.3 18 14.7 20 12 20.7") // v170 洋葱加宽撑满框（本体x3–21与锁同宽，v169 x5–19显小）；芽+外层+内层双弧
            "flag" -> listOf("M4 15s1-1 4-1 5 2 8 2 4-1 4-1V3s-1 1-4 1-5-2-8-2-4 1-4 1z", "M4 22v-7")
            "banlist" -> listOf("m4.9 4.9 14.2 14.2")
            else -> emptyList() // server 纯矩形下方画
        }.map { PathParser().parsePathString(it).toPath() }
    }
    Canvas(Modifier.size(22.dp)) {
        val u = size.width / 24f
        val st = Stroke(1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        withTransform({ scale(u, u, Offset.Zero) }) {
            when (kind) {
                "detour" -> { drawCircle(col, 3f, Offset(6f, 19f), style = st); drawCircle(col, 3f, Offset(18f, 5f), style = st) }
                "key" -> drawCircle(col, 4.8f, Offset(7.2f, 7.2f), style = st) // v172 钥匙圆环
                "lock" -> drawRoundRect(col, Offset(3f, 11f), Size(18f, 11f), androidx.compose.ui.geometry.CornerRadius(2f), style = st)
                "eye" -> drawCircle(col, 3f, Offset(12f, 12f), style = st)
                "server" -> { drawRoundRect(col, Offset(2f, 2f), Size(20f, 8f), androidx.compose.ui.geometry.CornerRadius(2f), style = st)
                    drawRoundRect(col, Offset(2f, 14f), Size(20f, 8f), androidx.compose.ui.geometry.CornerRadius(2f), style = st)
                    drawLine(col, Offset(6f, 6f), Offset(6.01f, 6f), 1.5f, StrokeCap.Round)
                    drawLine(col, Offset(6f, 18f), Offset(6.01f, 18f), 1.5f, StrokeCap.Round) }
                "banlist" -> drawCircle(col, 10f, Offset(12f, 12f), style = st)
            }
            paths.forEach { drawPath(it, col, style = st) }
        }
    }
}

@Composable fun IpPage(e: Engine, breath: Breath, extScroll: ScrollState? = null, dialog: (Pair<String, String>) -> Unit) {
    val ipScroll = extScroll ?: rememberScrollState() // v130 顶栏收起需读滚动值
    val ipScope = rememberCoroutineScope()
    var detailOpen by remember { mutableStateOf(false) } // v64 评分不一致小字点击也要能展开详情，状态上提
    // v86 展开动画未结束时 maxValue 还是旧值，按旧值滚会把来源行留在按钮下半截；
    // 等内容高度稳定后再滚到新底，来源行完整露出
    fun scrollIpToBottom() {
        ipScope.launch {
            var lastMax = -1
            repeat(20) {
                delay(100)
                val m = ipScroll.maxValue
                if (m == lastMax && m > 0) {
                    ipScroll.animateScrollTo(m)
                    return@launch
                }
                lastMax = m
            }
            ipScroll.animateScrollTo(ipScroll.maxValue)
        }
    }
    // v139 检测结束若小屏/大字体仍溢出一点，自动滚一小段让 IP 详情完整露出（溢出大/展开态不抢滚动）
    // v142 检测结束不再自动滚动定位（跳动来源）；四段式下IP详情滑到底完整露出
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) { Column(Modifier.fillMaxHeight().widthIn(max = 800.dp).scrollFade(ipScroll).verticalScroll(ipScroll).padding(top = 8.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(CardGap)) { // v103 卡列纵距统一 CardGap（原5dp，首屏露出预览核）
        FadeIn(0) { CardBox(breath, glow = true, padDp = 7, radial = true) { // 沉浸试版v5 C 首卡径向幕色 // v87 内边距收1dp
            // v117 首卡「出口IP（经代理）」标签整行删除
            // v157 位置/类型上提到首卡层，胶囊与人话总结共用同一口径
            val locRaw = e.ipLocBig.text
            val locPart = locRaw.substringAfter(" ", locRaw)
            val detected = locRaw.isNotEmpty() || e.publicIp != null
            val typeBadge = e.ipTypeBadge.text
            val isResidential = e.ipResRow.text == "是" || typeBadge.contains("住宅")
            val typeLabel = when {
                !detected || (typeBadge.isEmpty() && e.ipResRow.text.isEmpty()) -> ""
                isResidential -> "住宅"
                typeBadge.contains("机房") -> "机房"
                typeBadge.isNotEmpty() && typeBadge != "未知" -> typeBadge
                else -> ""
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                // v136 Hero：28dp圆角方框翠绿线条地球，替亮蓝地球emoji
                Box(Modifier.size(28.dp).clip(RoundedCornerShape(8.dp))
                    .background(Accent.copy(alpha = 0.12f))
                    .border(0.5.dp, Accent.copy(alpha = 0.20f), RoundedCornerShape(8.dp)),
                    contentAlignment = Alignment.Center) {
                    // v147 检测后图标换出口国家国旗（locRaw首token现成flagEmoji，未知🌐/未检测保持地球）
                    val flagTok = locRaw.substringBefore(" ", "")
                    if (detected && flagTok.isNotEmpty() && flagTok.codePointAt(0) in 0x1F1E6..0x1F1FF)
                        Text(flagTok, fontSize = 17.sp, lineHeight = 20.sp)
                    else Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) { LineIcon("globe", Accent) }
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(if (detected && locPart.isNotEmpty()) L(locPart) else if (e.ipDetecting()) S.querying else S.exitIpPending,
                        fontSize = 15.sp, fontWeight = FontWeight.Medium, color = OnS,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val subParts = listOfNotNull(maskExitIp(e.publicIp), // v147 首卡出口打码
                        e.ipOrgRow.text.ifEmpty { null }, e.ipAsnRow.text.ifEmpty { null })
                    Text(if (subParts.isNotEmpty()) subParts.joinToString(" · ") { L(it) } // v162 运营商/ASN动态值走L()
                         else S.tapCheckExitRisk, // v168 空态占位不再重复风险分说法，行高保留防跳动
                        fontSize = 12.sp, color = Muted, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        style = TextStyle(fontFeatureSettings = "tnum"))
                }
                // 沉浸试版v6 首卡类型胶囊恢复常显：住宅绿亮突出、机房琥珀淡显不抢、未检测不显
                if (typeLabel.isNotEmpty()) {
                    val pillCol = when (typeLabel) {
                        "住宅" -> CyberGreen
                        "机房" -> Amber
                        else -> Muted
                    }
                    Box(Modifier.clip(RoundedCornerShape(50))
                        .background(pillCol.copy(alpha = when (typeLabel) {
                            "住宅" -> if (LightMode) 0.16f else 0.20f
                            "机房" -> if (LightMode) 0.08f else 0.07f
                            else -> 0.08f
                        }))
                        .border(0.5.dp, pillCol.copy(alpha = if (typeLabel == "住宅") 0.55f else 0.28f), RoundedCornerShape(50))
                        .padding(horizontal = 9.dp, vertical = 3.dp)) {
                        Text(L(typeLabel), fontSize = 11.sp,
                            fontWeight = if (typeLabel == "住宅") FontWeight.Bold else FontWeight.Normal,
                            color = pillCol,
                            maxLines = 1)
                    }
                }
            }
            Spacer(Modifier.height(2.dp)) // v139 收紧让完成态装下
            // v112 「数据库位置，仅供参考」与「综合风险分 · 越低越好 ?」两行全删
            // v67 结论由评分+风险标记共同生成（风险顺序：代理/VPN/Tor/机房/blackbox 标记/黑名单；blackbox Y 是代理/机房标记，非黑名单）
            val riskHas = e.riskStatus.map { it.text.contains("有") }
            // v89 综合分：三家算术平均，缺源按可用家数平均（与 Engine 摘要/复制报告同公式，手算对得上）
            val ippureScore = e.purityRing.score
            val proxyScore = parseScore(e.ipRiskRow.text)
            val localScore = parseScore(e.ipEstimateRow.text)
            val compScores = listOfNotNull(ippureScore, proxyScore, localScore)
            val composite = if (compScores.isEmpty()) null
                else kotlin.math.round(compScores.average()).toInt()
            // v89 有机房标记时评语封顶「一般」，不与下方黄色机房结论矛盾
            val compositeWord = when { // v137 风险分分级直白化，方向越低越纯净
                composite == null -> "" // v127 环内不重复暂无分数，只留环下结论一处
                composite <= 30 && !riskHas.getOrElse(3) { false } -> S.riskLow
                composite <= 45 -> S.riskLowMid
                composite <= 60 -> S.riskHighish; else -> S.riskHigh
            }
            // v157 人话总结+分档解释：出口位置/类型/标记项一句话，不只给分数
            val markedNames = listOf(S.proxy, S.exitIpType, "Tor", S.datacenterIp, S.riskControl, S.blacklist)
                .filterIndexed { i, _ -> riskHas.getOrElse(i) { false } }
            // v172 总结地名只留城市（顶行已有完整地名），消窄列折行孤字；无城市/格式异常兜底用全称
            val cityPart = locPart.substringAfterLast(" · ").trim().ifEmpty { locPart }
            val humanSummary = if (composite == null) "" else buildString {
                append(if (detected && locPart.isNotEmpty())
                    if (LangEn) "Exit in ${L(cityPart)}" else "出口在$cityPart" else S.exitLocUnknown)
                if (markedNames.isEmpty()) append(S.noRiskFlagsSuffix)
                else if (!LangEn) append("，被${markedNames.joinToString("、")}标记")
                else {
                    // v159 英文结论按来源数量组织：flagged as a datacenter IP by 1 risk-control source
                    val asPhrases = mutableListOf<String>()
                    if (riskHas.getOrElse(0) { false }) asPhrases += "a proxy"
                    if (riskHas.getOrElse(1) { false }) asPhrases += "a VPN"
                    if (riskHas.getOrElse(2) { false }) asPhrases += "Tor"
                    if (riskHas.getOrElse(3) { false }) asPhrases += "a datacenter IP"
                    val byParts = mutableListOf<String>()
                    if (riskHas.getOrElse(4) { false }) byParts += "1 risk-control source"
                    if (riskHas.getOrElse(5) { false }) {
                        val hits = e.dnsblHits.coerceAtLeast(1)
                        byParts += if (hits == 1) "1 blacklist source" else "$hits blacklist sources"
                    }
                    append(", flagged")
                    if (asPhrases.isNotEmpty()) append(" as " + asPhrases.joinToString(" and "))
                    if (byParts.isNotEmpty()) append(" by " + byParts.joinToString(" and "))
                }
            }
            PurityRing(composite, compositeWord, breath, summary = humanSummary, typeLabel = typeLabel,
                blacklist = riskHas.getOrElse(5) { false },
                blackbox = riskHas.getOrElse(4) { false },
                proxyLike = riskHas.take(3).any { it },
                hosting = riskHas.getOrElse(3) { false })
            // v87 两行灰字并一行，省高让 IP 详情标题首屏完整露出；缺源交代保留，失败原因仍在详情未知行下
            val srcCount = listOf(ippureScore, proxyScore, localScore).count { it != null }
            val srcLine = when {
                ippureScore == null && composite != null ->
                    if (LangEn) "Risk score from $srcCount sources (IPPure unavailable) · raw scores in IP details" else "风险分基于${srcCount}个来源（IPPure暂不可用）· 原始分见 IP 详情"
                composite != null -> S.rawScoresInDetails
                e.ippureDetail.text.isNotEmpty() -> e.ippureDetail.text
                else -> ""
            }
            // v142 评分卡自适应高度：来源行空态不渲染不留空白带，有数据自然撑开（四段式下撑开只增滚动量，不遮挡）
            if (srcLine.isNotEmpty()) Text(L(srcLine), fontSize = 11.sp, fontWeight = FontWeight.Normal,
                color = Muted, // v3 来源说明略调淡拉层级 maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp).clip(RoundedCornerShape(8.dp))
                    .clickable { detailOpen = true; scrollIpToBottom() })
        } }
        FadeIn(1) { CardBox(padDp = 0) { Column { // 沉浸试版v5 C：六小卡合并一张清单卡六行
            // 沉浸试版v6 六项按标题短到长排（Tor/VPN/代理/黑名单/机房IP/风控标记），状态按原下标映射不串
            val riskItems = listOf(S.proxy to "detour", S.exitIpType to "key", "Tor" to "onion", // v169 Tor眼睛换洋葱 // v157 VPN行改名，与顶部本机VPN状态区分
                S.datacenterIp to "server", S.riskFlags to "flag", S.blacklist to "banlist")
                .mapIndexed { i, (name, icon) -> Triple(name, icon, e.riskStatus[i].text) }
                .filter { it.first != S.datacenterIp } // 沉浸试版v6 机房行取消，首卡胶囊已显类型不重复
                .sortedBy { listOf("Tor", S.exitIpType, S.proxy, S.blacklist, S.riskFlags).indexOf(it.first) }
            riskItems.forEachIndexed { idx, (name, icon, txt) ->
                val has = txt.contains("有"); val none = txt.contains("无")
                val hasCol = if (name == S.riskFlags || name == S.datacenterIp || name == S.exitIpType) Amber else RedC
                val stateCol = when { has -> hasCol; none -> CyberGreen; else -> Muted }
                if (idx > 0) Box(Modifier.fillMaxWidth().padding(start = 46.dp, end = 14.dp).height(1.dp)
                    .background(if (LightMode) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.06f)))
                Row(Modifier.fillMaxWidth()
                    // 天蓝v3异常行状态色8%纯色高亮，不用渐变
                    .background(if (has) hasCol.copy(alpha = 0.08f) else Color.Transparent)
                    .padding(horizontal = 14.dp, vertical = 10.5.dp), // 沉浸试版v6 少一行行高恢复舒适
                    verticalAlignment = Alignment.CenterVertically) {
                    RiskIcon(icon, if (has) hasCol else Muted) // 天蓝v3图标默认灰
                    Spacer(Modifier.width(10.dp))
                    Text(name, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = OnS, maxLines = 1)
                    Spacer(Modifier.weight(1f))
                    // v159 黑名单/风控标记补数量口径（真实源数：DNSBL 4 源、blackbox 1 源）
                    val countSuffix = when {
                        name == S.blacklist && (has || none) && e.dnsblAnsweredCount > 0 ->
                            if (LangEn) " · ${e.dnsblHits.coerceAtLeast(0)}/${e.dnsblAnsweredCount} sources"
                            else " · ${e.dnsblHits.coerceAtLeast(0)}/${e.dnsblAnsweredCount} 源命中"
                        name == S.riskFlags && (has || none) ->
                            if (LangEn) " · ${if (has) 1 else 0}/1 source" else " · ${if (has) 1 else 0}/1 源命中"
                        else -> ""
                    }
                    Text((if (has) S.flagged else if (none) S.notFlagged else if (txt.contains("未知")) L("未知") else "—") + countSuffix, // v157 空状态值列—
                        fontSize = 13.sp, color = if (has || none) stateCol else Muted, maxLines = 1)
                }
            }
        } } }
        // v136 底部四项合并单卡片分组，细分割线分隔
        FadeIn(2) { CardBox(padDp = 0) {
          Column {
            LeakSection(e, breath)
            Box(Modifier.fillMaxWidth().padding(start = 46.dp, end = 14.dp).height(1.dp) // v168 分割线统一从文字左边起
                .background(if (LightMode) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.06f)))
          Column(Modifier.animateContentSize()) {
            Row(Modifier.fillMaxWidth().expandHeaderClick(detailOpen) {
                    detailOpen = !detailOpen
                    // v86 展开后等高度稳定再滚到底，来源行完整露出不被下方按钮压边
                    if (detailOpen) scrollIpToBottom()
                }.padding(horizontal = 14.dp, vertical = 10.5.dp), // v168 与风险清单行高统一约43dp
                verticalAlignment = Alignment.CenterVertically) {
                LeakIcon("info", Muted) // 沉浸试版v6 Lucide裸图标去方块
                Spacer(Modifier.width(10.dp))
                Text(S.ipDetails, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = OnS, maxLines = 1)
                // v129 空态不显示「未检测」；检测后运营商·ASN 保留，检测中显示查询中
                val org = e.ipOrgRow.text
                val asn = e.ipAsnRow.text
                val orgLine = when {
                    e.ipDetecting() && org.isEmpty() -> S.querying
                    org.isNotEmpty() -> if (asn.isEmpty() || asn == "未知") org else "$org · $asn"
                    e.publicIp != null -> S.viewDetails
                    else -> "—" // v157 空状态值列—，引导交顶部卡与开始检测按钮
                }
                if (orgLine.isNotEmpty()) {
                    Spacer(Modifier.width(10.dp))
                    Text(L(orgLine), fontSize = if (orgLine == "—") 14.sp else 12.sp, color = Muted, maxLines = 1, // v168 横杠字号颜色与上三行对齐
                        overflow = TextOverflow.Ellipsis, textAlign = TextAlign.End, modifier = Modifier.weight(1f))
                } else Spacer(Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Text(if (detailOpen) "▾" else "›", fontSize = 16.sp, color = Muted)
            }
            if (detailOpen) {
            Column(Modifier.padding(start = 8.dp, end = 8.dp, bottom = 8.dp)) {
            Spacer(Modifier.height(12.dp))
            // v24 详情分组：网络 / 评分 / 类型，行图标 + 1dp 分隔线，不用大间距撑开
            GroupTitle(S.networkGroup)
            DetailRow("globe", S.exitIpv4, maskExitIp(e.publicIp) ?: "") // v147 // v142加项5 网络区同时展示IPv4/IPv6，消IPPure困惑
            val v6Exit = e.ipV6Row.text.lines().firstOrNull()?.trim().orEmpty()
            if (v6Exit.contains(":")) { DetailDivider(); DetailRow("v6", S.exitIpv6, maskExitIp(v6Exit) ?: v6Exit) } // v147
            DetailDivider()
            DetailRow("building", S.isp, e.ipOrgRow.text)
            DetailDivider()
            DetailRow("nodes", "ASN", e.ipAsnRow.text)
            // v74 IPv6 不属于网络归属，挪到泄露页 IPv6 项；详情只留运营商和 ASN
            Spacer(Modifier.height(14.dp))
            // v85 三家口径一致：标题只写一次越低越好，三行同结构同评语阈值（v90 图标区分）
            GroupTitle(S.riskScoreLower) // v157 统一风险分说法
            ScoreBarRow("IPPure", e.purityRing.score, "my.ippure.com", icon = "gauge") // v169 地球与出口IPv4撞形，换仪表
            if (e.purityRing.score == null && e.ippureDetail.text.isNotEmpty())
                Text(L(e.ippureDetail.text.replace("出口为 IPv6，IPPure 不给 IPv6 打分", S.ippureV6)), fontSize = 11.sp, color = Muted, lineHeight = 15.sp, // v142加项5
                    modifier = Modifier.padding(start = 32.dp, bottom = 8.dp)) // v86 失败原因放未知行下
            DetailDivider()
            ScoreBarRow("proxycheck", parseScore(e.ipRiskRow.text), "proxycheck.io", icon = "search") // v121 放大镜检查，与底栏检测盾牌区分
            DetailDivider()
            ScoreBarRow(S.localEstimate, parseScore(e.ipEstimateRow.text), S.computedLocally, icon = "calc") // v121 计算器，房子留给住宅类型
            // v86 加分明细常显在进度条下（如机房 +30 · blackbox +10），不用点开
            val algo = e.ipEstimateRow.text.substringAfter("\n", "").replace("blackbox +10", S.riskFlagsPlus10) // v142加项5
            if (parseScore(e.ipEstimateRow.text) != null)
                Text(if (algo.isNotEmpty()) L(algo) else S.algoBase,
                    fontSize = 11.sp, color = Muted, lineHeight = 16.sp,
                    modifier = Modifier.padding(start = 32.dp, bottom = 8.dp))
            Spacer(Modifier.height(14.dp))
            GroupTitle(S.typeGroup)
            // v74 类型直接说一行；广播换原生 IP 并解释
            val typeTxt = e.ipTypeBadge.text
            val typeLine = when {
                e.ipResRow.text == "是" -> S.residentialFull
                typeTxt.contains("机房") -> S.datacenterIp // v142加项5 值统一机房IP
                typeTxt.contains("住宅") -> S.residentialFull
                typeTxt.contains("商用") -> S.businessFull
                typeTxt.contains("移动") -> S.mobileFull
                typeTxt.contains("VPN") -> "VPN"
                typeTxt.contains("Tor") -> "Tor"
                e.ipResRow.text == "否" -> "非住宅"
                else -> "未知"
            }
            // v121 类型行图标随值变：住宅房子、机房服务器，其余按语义
            val typeIcon = when {
                typeLine.startsWith("住宅") || typeLine.startsWith("Residential") -> "home"
                typeLine.startsWith("机房") || typeLine.startsWith("Datacenter") -> "server"
                typeLine.startsWith("商用") || typeLine.startsWith("Business") -> "building"
                typeLine.startsWith("移动") || typeLine.startsWith("Mobile") -> "wave"
                typeLine == "VPN" -> "key" // v172 VPN图标统一钥匙
                typeLine == "Tor" -> "onion" // v169
                typeLine == "非住宅" -> "server"
                else -> "gauge"
            }
            DetailRow(typeIcon, S.ipType, L(typeLine)) // v142加项5
            DetailDivider()
            DetailRow("wave", tr("原生 IP", "Native IP"), L(when (e.ipBcastRow.text) {
                    "否" -> "是"; "是" -> S.noBroadcast; else -> "未知" }),
                sub = if (e.ipBcastRow.text == "是") S.broadcastNote else "")
            if (e.riskStatus[1].text.contains("无")) { // v120 原 VPN 小卡小字移此；顶部 VPN 已开与此处不矛盾，这是数据库识别结果
                DetailDivider()
                DetailRow("key", S.exitIpType, S.dbNotVpn) // v172 锁换钥匙与清单一致
            }
            // v40 删除解锁组（解锁摘要/AI 出口与测速页服务检测重复），只留住宅/广播
            if (e.ipInfoText.text.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                // v169 来源行均衡两行，避免末尾✓孤行（源数变化时按半数断行）
                val srcTxt = L(e.ipInfoText.text).let { if (LangEn) it.replace("proxycheck.io", "proxycheck").replace("ipapi.is", "ipapi").replace("ipwho.is", "ipwho") else it }
                val srcParts = srcTxt.split(" · ")
                val srcShown = if (srcParts.size >= 4) {
                    val half = (srcParts.size + 1) / 2
                    srcParts.take(half).joinToString(" · ") + "\n" + srcParts.drop(half).joinToString(" · ")
                } else srcTxt
                Text(srcShown, fontSize = 12.sp, color = Muted, lineHeight = 18.sp, softWrap = true, modifier = Modifier.fillMaxWidth()) // v89 来源行完整显示不截断
            }
            }
            } // detailOpen
          } // animateContentSize
          } // v136 合并单卡 Column
        } }
    } }
}

fun parseScore(text: String): Int? =
    Regex("""\d+""").find(text)?.value?.toIntOrNull()?.coerceIn(0, 100)


@Composable fun GroupTitle(name: String, note: String = "") {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 2.dp)) {
        Text(L(name), fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Muted) // 沉浸试版v6 分组标题降重
        if (note.isNotEmpty()) {
            Spacer(Modifier.width(8.dp))
            Text(L(note), fontSize = 11.sp, color = Muted)
        }
    }
}

@Composable fun DetailDivider() {
    // 墨绿试版v2 去分隔线，靠行距分层
    Spacer(Modifier.height(2.dp))
}

// v26 统一线框图标：24dp、描边 1.5dp、青色低透明度（风险卡按状态色），无实心圆/# 号
@Composable fun LineIcon(kind: String, tint: Color = Accent) {
    Canvas(Modifier.size(24.dp)) {
        val st = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        val c = center; val u = size.minDimension / 24f
        fun o(x: Float, y: Float) = Offset(x * u, y * u)
        when (kind) {
            "pin" -> { // v171 Lucide map-pin：水滴形+中心圆，天蓝同线宽
                val pth = Path().apply {
                    arcTo(androidx.compose.ui.geometry.Rect(o(4f,2f), Size(16f*u,16f*u)), 180f, 180f, false)
                    cubicTo(20f*u,16f*u,12f*u,21.5f*u,12f*u,21.5f*u)
                    cubicTo(12f*u,21.5f*u,4f*u,16f*u,4f*u,10f*u); close() }
                drawPath(pth, tint, style = st); drawCircle(tint, 3f*u, o(12f,10f), style = st) }
            "globe" -> { drawCircle(tint, 8f * u, c, style = st)
                drawLine(tint, o(4f,12f), o(20f,12f), 1.5.dp.toPx(), StrokeCap.Round)
                drawArc(tint, -90f, 360f, false, o(8f,4f), Size(8f*u,16f*u), style = st) }
            "nodes" -> { drawCircle(tint, 3f*u, o(6f,6f), style = st); drawCircle(tint, 3f*u, o(18f,9f), style = st)
                drawCircle(tint, 3f*u, o(9f,18f), style = st)
                drawLine(tint, o(8.5f,7.5f), o(15.5f,8.5f), 1.5.dp.toPx(), StrokeCap.Round)
                drawLine(tint, o(7f,9f), o(8f,15f), 1.5.dp.toPx(), StrokeCap.Round)
                drawLine(tint, o(16f,11.5f), o(11.5f,16f), 1.5.dp.toPx(), StrokeCap.Round) }
            "v6" -> { drawRoundRect(tint, o(3f,6f), Size(18f*u,12f*u), androidx.compose.ui.geometry.CornerRadius(3f*u), style = st)
                drawLine(tint, o(7f,10f), o(10f,14f), 1.5.dp.toPx(), StrokeCap.Round)
                drawLine(tint, o(10f,10f), o(7f,14f), 1.5.dp.toPx(), StrokeCap.Round)
                drawLine(tint, o(13f,14f), o(17f,10f), 1.5.dp.toPx(), StrokeCap.Round) }
            "warn" -> { val pth = Path().apply { moveTo(12f*u,4f*u); lineTo(20f*u,19f*u); lineTo(4f*u,19f*u); close() }
                drawPath(pth, tint, style = st)
                drawLine(tint, o(12f,10f), o(12f,14.5f), 1.5.dp.toPx(), StrokeCap.Round)
                drawCircle(tint, 1f*u, o(12f,16.8f)) }
            "gauge" -> { drawArc(tint, 135f, 270f, false, o(4f,4f), Size(16f*u,16f*u), style = st)
                drawLine(tint, c, o(16f,8f), 1.5.dp.toPx(), StrokeCap.Round); drawCircle(tint, 1.4f*u, c) }
            "home" -> { val pth = Path().apply { moveTo(4f*u,11f*u); lineTo(12f*u,4f*u); lineTo(20f*u,11f*u)
                    moveTo(6f*u,9.5f*u); lineTo(6f*u,20f*u); lineTo(18f*u,20f*u); lineTo(18f*u,9.5f*u) }
                drawPath(pth, tint, style = st) }
            "wave" -> { drawCircle(tint, 1.6f*u, c)
                drawArc(tint, -60f, 120f, false, o(7f,7f), Size(10f*u,10f*u), style = st)
                drawArc(tint, 120f, 120f, false, o(7f,7f), Size(10f*u,10f*u), style = st)
                drawArc(tint, -60f, 120f, false, o(3.5f,3.5f), Size(17f*u,17f*u), style = st)
                drawArc(tint, 120f, 120f, false, o(3.5f,3.5f), Size(17f*u,17f*u), style = st) }
            "shield" -> { val pth = Path().apply { moveTo(12f*u,3f*u)
                    cubicTo(15f*u,5f*u,18f*u,5.5f*u,19f*u,5.5f*u)
                    cubicTo(19f*u,14f*u,16f*u,18f*u,12f*u,21f*u)
                    cubicTo(8f*u,18f*u,5f*u,14f*u,5f*u,5.5f*u)
                    cubicTo(6f*u,5.5f*u,9f*u,5f*u,12f*u,3f*u); close() }
                drawPath(pth, tint, style = st) }
            "detour" -> { // v118 绕路转发：虚线弯路+两端点，与底栏盾牌区分
                val pth = Path().apply { moveTo(5f*u,19f*u)
                    cubicTo(5f*u,8f*u,19f*u,16f*u,19f*u,5f*u) }
                drawPath(pth, tint, style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(3.2f*u, 2.6f*u))))
                drawCircle(tint, 2.3f*u, o(5f,19f), style = st)
                drawCircle(tint, 2.3f*u, o(19f,5f), style = st)
                drawCircle(tint, 0.9f*u, o(5f,19f)); drawCircle(tint, 0.9f*u, o(19f,5f)) }
            "lock" -> { drawRoundRect(tint, o(5f,10f), Size(14f*u,10f*u), androidx.compose.ui.geometry.CornerRadius(2f*u), style = st)
                drawArc(tint, 180f, 180f, false, o(8f,4f), Size(8f*u,10f*u), style = st)
                drawCircle(tint, 1.4f*u, o(12f,15f)) }
            "eye" -> { val pth = Path().apply { moveTo(3f*u,12f*u)
                    cubicTo(7f*u,6f*u,17f*u,6f*u,21f*u,12f*u)
                    cubicTo(17f*u,18f*u,7f*u,18f*u,3f*u,12f*u); close() }
                drawPath(pth, tint, style = st); drawCircle(tint, 3f*u, c, style = st) }
            "camera" -> { drawRoundRect(tint, o(3f,7f), Size(18f*u,13f*u), androidx.compose.ui.geometry.CornerRadius(3f*u), style = st)
                drawCircle(tint, 3.5f*u, o(12f,13.5f), style = st)
                drawLine(tint, o(8f,7f), o(10f,4f), 1.5.dp.toPx(), StrokeCap.Round)
                drawLine(tint, o(10f,4f), o(14f,4f), 1.5.dp.toPx(), StrokeCap.Round)
                drawLine(tint, o(14f,4f), o(16f,7f), 1.5.dp.toPx(), StrokeCap.Round) }
            "building" -> { drawRoundRect(tint, o(6f,3f), Size(12f*u,18f*u), androidx.compose.ui.geometry.CornerRadius(1.5f*u), style = st)
                drawLine(tint, o(3f,21f), o(21f,21f), 1.5.dp.toPx(), StrokeCap.Round)
                listOf(9f,12f,15f).forEach { x -> listOf(7f,11f,15f).forEach { y ->
                    drawCircle(tint, 0.9f*u, o(x,y)) } } }
            "server" -> { drawRoundRect(tint, o(4f,4f), Size(16f*u,7f*u), androidx.compose.ui.geometry.CornerRadius(2f*u), style = st)
                drawRoundRect(tint, o(4f,13f), Size(16f*u,7f*u), androidx.compose.ui.geometry.CornerRadius(2f*u), style = st)
                drawCircle(tint, 1.2f*u, o(7.5f,7.5f)); drawCircle(tint, 1.2f*u, o(7.5f,16.5f)) }
            "calc" -> { // v121 计算器：本地估算
                drawRoundRect(tint, o(6f,3f), Size(12f*u,18f*u), androidx.compose.ui.geometry.CornerRadius(2f*u), style = st)
                drawLine(tint, o(9f,7.5f), o(15f,7.5f), 1.5.dp.toPx(), StrokeCap.Round)
                listOf(9.5f,12f,14.5f).forEach { x -> listOf(12f,15.5f).forEach { y ->
                    drawCircle(tint, 0.9f*u, o(x,y)) } } }
            "search" -> { // v121 放大镜检查：proxycheck
                drawCircle(tint, 6.5f*u, o(10.5f,10.5f), style = st)
                drawLine(tint, o(15.5f,15.5f), o(20.5f,20.5f), 1.5.dp.toPx(), StrokeCap.Round)
                val pth = Path().apply { moveTo(7.8f*u,10.5f*u); lineTo(9.8f*u,12.5f*u); lineTo(13.5f*u,8.2f*u) }
                drawPath(pth, tint, style = st) }
            "gear" -> { // v130 标准线性齿轮：中心圆+八齿，线宽同底栏 1.5dp
                drawCircle(tint, 7.2f*u, c, style = st)
                drawCircle(tint, 3f*u, c, style = st)
                for (i in 0 until 8) {
                    val a = i * PI.toFloat() / 4f
                    drawLine(tint,
                        Offset(c.x + cos(a) * 7.2f * u, c.y + sin(a) * 7.2f * u),
                        Offset(c.x + cos(a) * 9.6f * u, c.y + sin(a) * 9.6f * u),
                        2.2f*u, StrokeCap.Round)
                } }
            "clock" -> { drawCircle(tint, 8f*u, c, style = st)
                drawLine(tint, c, o(12f,7.5f), 1.5.dp.toPx(), StrokeCap.Round)
                drawLine(tint, c, o(15.5f,14f), 1.5.dp.toPx(), StrokeCap.Round) }
            "activity" -> { val pth = Path().apply { moveTo(3f*u,12f*u); lineTo(8f*u,12f*u)
                    lineTo(10.5f*u,6f*u); lineTo(14f*u,18f*u); lineTo(16.5f*u,12f*u); lineTo(21f*u,12f*u) }
                drawPath(pth, tint, style = st) }
            "grid" -> { // v136 IPv6 网络网格
                drawRoundRect(tint, o(4f,4f), Size(16f*u,16f*u), androidx.compose.ui.geometry.CornerRadius(3f*u), style = st)
                drawLine(tint, o(12f,4f), o(12f,20f), 1.5.dp.toPx(), StrokeCap.Round)
                drawLine(tint, o(4f,12f), o(20f,12f), 1.5.dp.toPx(), StrokeCap.Round) }
            "info" -> { // v129 IP详情：圆圈 i
                drawCircle(tint, 8f*u, c, style = st)
                drawCircle(tint, 1.3f*u, o(12f, 8f))
                drawLine(tint, o(12f, 11f), o(12f, 16.5f), 1.8f*u, StrokeCap.Round) }
            "banlist" -> { // v119 禁止名单：名单文档+禁止圆斜线，简化小尺寸可辨
                drawRoundRect(tint, o(8f,6.5f), Size(8f*u,11f*u), androidx.compose.ui.geometry.CornerRadius(1.2f*u), style = st)
                drawLine(tint, o(10f,10f), o(14f,10f), 1.5.dp.toPx(), StrokeCap.Round)
                drawLine(tint, o(10f,13.5f), o(14f,13.5f), 1.5.dp.toPx(), StrokeCap.Round)
                drawCircle(tint, 9f*u, c, style = st)
                drawLine(tint, o(5.6f,5.6f), o(18.4f,18.4f), 1.5.dp.toPx(), StrokeCap.Round) }
            else -> { // flag
                drawLine(tint, o(6f,21f), o(6f,3f), 1.5.dp.toPx(), StrokeCap.Round)
                val pth = Path().apply { moveTo(6f*u,4f*u); lineTo(18f*u,7.5f*u); lineTo(6f*u,11f*u) }
                drawPath(pth, tint, style = st) }
        }
    }
}

// 键值行：左线框图标 + 标签 + 值（sub 灰小字第二行）；v53 取消逐行复制，值占满整行
@Composable fun DetailRow(icon: String, label: String, value: String, sub: String = "") {
    val shown = value.ifEmpty { "—" }
    Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        LeakIcon(icon, Muted) // v169 详情图标改灰与列表一致
        Spacer(Modifier.width(10.dp))
        Text(L(label), fontSize = 14.sp, color = Muted, maxLines = 1, softWrap = false, modifier = Modifier.widthIn(min = 72.dp)) // v162 标签值统一走L() // v103 标签不被固定宽裁/折
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) { // v159 长值多行右对齐，不单字悬挂
            Text(L(shown), fontSize = 14.sp, color = OnS, textAlign = TextAlign.End)
            if (sub.isNotEmpty()) Text(L(sub), fontSize = 11.sp, color = Muted, lineHeight = 15.sp, textAlign = TextAlign.End)
        }
    }
}

// v85 风险分小条 0-100 三家同口径：越低越好，条长=风险分（短即好），评语颜色同阈值
@Composable fun ScoreBarRow(label: String, score: Int?, source: String, icon: String = "gauge",
                         onClick: (() -> Unit)? = null) {
    val col = when {
        score == null -> Muted
        score <= 30 -> Green; score <= 60 -> Amber; else -> RedC
    }
    val word = when { // v137 与首卡同分级
        score == null -> ""
        score <= 30 -> S.riskLow; score <= 45 -> S.riskLowMid; score <= 60 -> S.riskHighish; else -> S.riskHigh
    }
    val frac by animateFloatAsState((score ?: 0) / 100f, tween(600), label = "scoreBar")
    Column(Modifier.fillMaxWidth()
        .then(if (onClick != null) Modifier.clip(RoundedCornerShape(10.dp)).clickable { onClick() } else Modifier)
        .padding(vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LeakIcon(icon, Muted); Spacer(Modifier.width(10.dp)) // v169 详情图标改灰与列表一致
            Text(L(label), fontSize = 14.sp, color = Muted)
            Spacer(Modifier.width(8.dp))
            Text(L(source), fontSize = 10.sp, color = Muted, maxLines = 1) // 沉浸试版v6 来源药丸改淡字
            Text(if (score == null) L("未知") else "$score / 100 · $word",
                fontSize = 14.sp, fontWeight = FontWeight.Light, color = col, // v87 右边分数细体
                textAlign = TextAlign.End, maxLines = 1, softWrap = false, modifier = Modifier.weight(1f)) // v159 值区占满右对齐不折悬挂
        }
        // 沉浸试版v6 未知状态去空进度条；有分才画条，长度=风险分
        if (score != null) {
            Spacer(Modifier.height(7.dp))
            Box(Modifier.fillMaxWidth().padding(start = 32.dp).height(8.dp)
                .clip(RoundedCornerShape(4.dp)).background(Track)) {
                Box(Modifier.fillMaxWidth(frac.coerceIn(0.02f, 1f))
                    .fillMaxHeight().clip(RoundedCornerShape(4.dp)).background(col))
            }
        }
    }
}

// 是 = 青色实心 Chip，否 = 灰色描边 Chip，未知 = 弱描边
@Composable fun ChipRow(icon: String, label: String, value: String) {
    val v = value.ifEmpty { "未知" }
    Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        LeakIcon(icon, Muted); Spacer(Modifier.width(10.dp)) // v169 详情图标改灰与列表一致
        Text(L(label), fontSize = 14.sp, color = Muted, modifier = Modifier.weight(1f))
        Box(Modifier.clip(RoundedCornerShape(50))
            .background(if (v == "是") Accent.copy(alpha = if (LightMode) 0.14f else 0.24f) else ChipBg)
            .padding(horizontal = 14.dp, vertical = 4.dp)) {
            Text(L(v), fontSize = 13.sp, fontWeight = FontWeight.Bold,
                color = if (v == "是") Accent else Muted)
        }
    }
}

@Composable fun PurityRing(score: Int?, word: String, breath: Breath,
                            blacklist: Boolean = false, blackbox: Boolean = false, proxyLike: Boolean = false, hosting: Boolean = false,
                            summary: String = "", typeLabel: String = "") { // v157 summary人话总结/typeLabel分档解释
    // v26 进入页面/分数到达时从 0 弹簧涨到当前值（0-100 填充，8 分=绿色短弧+辉光）
    val anim = remember { Animatable(0f) }
    LaunchedEffect(score) {
        anim.snapTo(0f)
        anim.animateTo(if (score == null) 0f else (score / 100f).coerceIn(0f, 1f),
            spring(dampingRatio = 0.65f, stiffness = 55f))
    }
    val frac = anim.value
    // v88 环内评语恢复：纯净/一般/高危照常显示（v79 删的是环内「机房 IP」与右上角标签重复，
    // 不能连评语一起吞；机房/blackbox 状态由结论句与风险卡交代）
    val shownWord = word
    // v68 结论优先级：真黑名单（仅此橙红）> 代理/VPN/Tor > 机房（黄）> 评分；
    // blackbox 有时在原结论后追加「，且被 blackbox 标记」，绿色结论降黄
    val orangeRed = if (LightMode) Color(0xFFC2410C) else if (AmoledMode) Color(0xFFE07A5A) else Color(0xFFFF7043) // v163 纯黑降饱和
    // v75 blackbox 本身就是识别为机房/代理，不与「干净」并存；未上黑名单与已被识别分开说
    val (conclusion, conclusionCol) = when {
        blacklist -> S.blacklistedLimited to orangeRed
        proxyLike -> S.notBlacklistedProxy to Amber
        // v86 结论对上机房+blackbox 两黄标记，统一说机房/代理类
        hosting || blackbox -> S.notBlacklistedDc to Amber
        score == null -> S.noScoreYet to Muted
        score <= 30 -> S.fitDaily to Green
        score <= 60 -> S.usableWatchFlags to Amber
        else -> S.notForDaily to RedC
    }
    // v75 环色与下方结论句统一：有已标记项时低分环绿黄之间（黑名单橙红），不再绿环配黄句；分数本身不叠加扣分
    val marked = blacklist || blackbox || proxyLike || hosting
    val ringGreen = Green // v136 翠绿
    val col = when {
        score == null -> Muted
        blacklist -> orangeRed
        hosting && score <= 30 -> lerp(ringGreen, Amber, 0.55f) // v89 机房低分评语封顶一般，环色黄绿偏黄与结论句一致
        marked && score <= 30 -> lerp(ringGreen, Amber, 0.35f) // v88 有标记低分绿黄之间，与结论句同源
        score <= 30 -> ringGreen; score <= 60 -> Amber; else -> RedC
    }
    // v136 评分环左 + 含义说明右（分数语义保持越低越纯净，不反转）
    Row(Modifier.fillMaxWidth().padding(vertical = 0.dp), verticalAlignment = Alignment.CenterVertically) { // 沉浸试版v6
    Box(Modifier.size(68.dp), contentAlignment = Alignment.Center) { // 沉浸试版v6 首卡收一点
        Canvas(Modifier.size(68.dp)) {
            val c = center
            val r = size.minDimension / 2 - 8.dp.toPx() // 无外圈刻度，只留光珠/辉光边距
            val start = -90f // 弧从顶部顺时针按综合分比例
            val displayFrac = frac.coerceIn(0f, 1f)
            // 整圆轨道（同主页表盘：深色宽轨、浅色窄轨）
            val ringW = 4.5f // 沉浸试版v5 C：轨道收细
            drawCircle(Track, r, c, style = Stroke(ringW.dp.toPx()))
            if (score != null && displayFrac > 0.003f) {
                // v170 去光晕：单层干净实色弧与轨道同宽，删10/6.5dp低透明光晕层与白芯线
                drawArc(col, start, 360f * displayFrac, false,
                    Offset(c.x - r, c.y - r), Size(r * 2, r * 2),
                    style = Stroke(ringW.dp.toPx(), cap = StrokeCap.Round))
            }
            // 弧端圆点：实色珠身落轨道（v170 删柔光晕与白芯）
            if (score != null) {
                val ha = Math.toRadians((start + 360f * displayFrac).toDouble())
                val head = Offset(c.x + r * cos(ha).toFloat(), c.y + r * sin(ha).toFloat())
                drawCircle(col, 2.6f.dp.toPx(), head)
            }
        }
        // 中心：分数居中 + /100，标记小字在下（机房仍不写，与右上角标签不重复）
        Column(Modifier.offset(y = (-2).dp), horizontalAlignment = Alignment.CenterHorizontally) { // v168 整列上移2dp，环内风险分字角不再蹭线
            Text(score?.toString() ?: "—", fontSize = 24.sp, lineHeight = 26.sp,
                fontWeight = FontWeight.Bold, color = if (score == null) Color(0xFF64748B) else col,
                letterSpacing = (-0.5).sp, style = TextStyle(fontFeatureSettings = "tnum"))
            Text(S.riskScore, fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.Light, color = Muted, maxLines = 1, softWrap = false) // v169 环内标签缩一号，英文更宽再缩一号，中英留边距不贴环
        }
    }
    Spacer(Modifier.width(14.dp))
    Column(Modifier.weight(1f)) {
        Text(when {
                score == null -> S.riskScorePending // v157 统一风险分，不再纯净度/风险分两说法
                blacklist -> S.blacklisted
                shownWord.isNotEmpty() -> if (typeLabel.isNotEmpty()) if (LangEn) "$shownWord · ${L(typeLabel)} network" else "$shownWord · ${typeLabel}网络" else shownWord // v157 分档解释
                else -> conclusion
            }, fontSize = 16.sp, fontWeight = FontWeight.Bold,
            color = if (score == null) OnS else conclusionCol, maxLines = 1)
        Spacer(Modifier.height(4.dp))
        Text(when {
                score == null -> S.riskScoreExplain
                summary.isNotEmpty() -> summary // v157 人话总结：出口位置·类型·标记
                else -> if (LangEn) "$conclusion · lower risk score is cleaner" else "$conclusion · 风险分越低越纯净"
            }, fontSize = 12.sp, lineHeight = 17.sp, color = Muted)
    }
    }
}

data class LeakItem(val key: String, val short: String, val title: String, val desc: String,
                    val state: Int, val verdict: Engine.BindText, val body: String)

@Composable fun LeakSection(e: Engine, breath: Breath) { // v114 整合进 IP 与安全页
    var dnsOpen by remember { mutableStateOf(false) }
    // v99 对比并入每张卡：当前代理开→卡内显示代理关基线行；当前代理关→显示代理开对比行
    var vpnOn by remember { mutableStateOf(e.isVpnOn()) }
    LaunchedEffect(Unit) { while (true) { vpnOn = e.isVpnOn(); delay(1000) } }
    val baselineJson = if (vpnOn) e.leakCompareOff else e.leakCompareOn
    val baselineLabel = if (vpnOn) S.baselineOff else S.baselineOn
    val states = listOf(e.dnsShield.state, e.rtcShield.state, e.ipv6Shield.state)
    val items = listOf(
        LeakItem("dns", "DNS", "DNS", S.dnsDesc, e.dnsShield.state, e.dnsVerdictText, e.leakDnsText.text),
        LeakItem("rtc", "WebRTC", "WebRTC", S.rtcDesc, e.rtcShield.state, e.rtcVerdictText, e.leakWebrtcText.text),
        LeakItem("ipv6", "IPv6", "IPv6", S.ipv6Desc, e.ipv6Shield.state, e.ipv6VerdictText, e.leakIpv6Text.text) // v136 名称规范
    ) // v114 固定 DNS/WebRTC/IPv6 顺序
    val doneN = states.count { it != 0 && it != 4 }
    Column {
        items.forEachIndexed { idx, item ->
            if (idx > 0) Box(Modifier.fillMaxWidth().padding(start = 46.dp, end = 14.dp).height(1.dp) // v168 分割线统一从文字左边起
                .background(if (LightMode) Color.Black.copy(alpha = 0.06f) else Color.White.copy(alpha = 0.06f))) // v136 分组分割线
            Box {
                LeakCard(item.key, item.title, item.desc, item.state, item.verdict, item.body, breath) {
                    if (item.state != 0 && item.state != 4)
                        LeakBaselineRow(baselineLabel, baselineJson, item.key)
                    if (item.key == "dns" && e.dnsListToggle.vis == android.view.View.VISIBLE && e.dnsListToggle.text.isNotEmpty()) {
                        val resolverCount = Regex("""(\d+)\s*台""").find(e.dnsListToggle.text)?.groupValues?.get(1)
                            ?: e.leakDnsList.text.lines().count { it.isNotBlank() }.toString()
                        Column(Modifier.padding(top = 8.dp)) {
                            Box(Modifier.fillMaxWidth().height(1.dp).background(
                                if (LightMode) Color.Black.copy(alpha = 0.06f)
                                else Color.White.copy(alpha = 0.06f)))
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { dnsOpen = !dnsOpen }
                                .padding(vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically) {
                                Text(if (LangEn) "Resolver list ($resolverCount)" else "解析器列表（$resolverCount 台）", fontSize = 14.sp, color = OnS,
                                    modifier = Modifier.weight(1f))
                                Text(if (dnsOpen) tr("收起 ▴", "Collapse ▴") else S.expand,
                                    fontSize = 12.sp, color = Muted)
                            }
                        }
                        if (dnsOpen) DnsResolverList(e.leakDnsList.text)
                    }
                    // v142加项4 删除与公网IPv6/地区/运营商重复的出口IPv6总结行
                }
            }
        }
        // v116 「什么是泄露」整卡删除
    }
}

// v63 检测前代理状态提示：每秒复查，开关代理回来即更新；未开代理黄色基线提示
// v80 并进「什么是泄露」说明卡一行，不再单独成条
@Composable fun LeakProxyTip(e: Engine) {
    var vpnOn by remember { mutableStateOf(e.isVpnOn()) }
    LaunchedEffect(Unit) { while (true) { vpnOn = e.isVpnOn(); delay(1000) } }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("ⓘ", fontSize = 14.sp, color = if (vpnOn) Accent else Amber)
        Spacer(Modifier.width(8.dp))
        Text(if (vpnOn) S.proxyOnCompare
            else S.noProxyBaseline,
            fontSize = 12.sp, color = if (vpnOn) Muted else Amber)
    }
}

// v6 DNS 解析器表格：删地区列（国旗已表达），运营商靠右，IP 与运营商间距 12dp，行距收紧；
// v5 browserleaks 表格：汇总行 + 表头 + 每行国旗 IP/运营商/地区，
// 国内（⚠）行置顶整行红色，无法解析行原样保留，IPv6 长地址 IP 列放宽不截断。
private data class DnsResolverEntry(
    val warn: Boolean, val flag: String, val ip: String,
    val country: String, val operator: String, val operatorKey: String, val raw: String? = null
)

@Composable fun DnsResolverList(text: String) {
    val entries = text.lines().filter { it.isNotBlank() }.map { rawLine ->
        val line = rawLine.trim()
        val m = Regex("""^(⚠\s*)?(\S+)\s+(\S+)（(.*)）$""").find(line)
        if (m == null) {
            DnsResolverEntry(line.startsWith("⚠"), "", "", "", "", "", raw = line)
        } else {
            val group = m.groupValues[4]
            val country = group.substringBefore(" · ", group)
            val rest = group.substringAfter(" · ", "")
            // 运营商去掉 AS 编号前缀只留组织名；无 ASN 时显示归属原文
            val operator = if (rest.isEmpty()) group
                else rest.replace(Regex("""^AS\d+\s+"""), "")
            DnsResolverEntry(
                warn = m.groupValues[1].isNotEmpty(),
                flag = m.groupValues[2], ip = m.groupValues[3],
                country = country, operator = operator,
                operatorKey = rest.ifEmpty { group })
        }
    }
    // v114 按国家+ASN 分组、双列纯 IP 网格；国内警告组红色置顶
    val parsed = entries.filter { it.raw == null }
    val operatorCount = parsed.map { it.operatorKey }.distinct().size
    val regionCount = parsed.map { it.country }.distinct().size
    val warnCol = if (LightMode) RedC else RedC
    val groups = parsed.groupBy { Triple(it.warn, it.flag + " " + it.country, it.operatorKey) }
        .entries.sortedByDescending { it.key.first }
    Column(Modifier.padding(bottom = 4.dp)) {
        Text(if (LangEn) "${entries.size} resolvers · $operatorCount ISPs · $regionCount regions" else "${entries.size} 台 · $operatorCount 家运营商 · $regionCount 个地区",
            fontSize = 12.sp, color = Muted, modifier = Modifier.padding(bottom = 6.dp))
        entries.filter { it.raw != null }.forEach { en ->
            Text(L(en.raw!!), fontSize = 13.sp, // v162 解析器原始行走L() lineHeight = 19.sp,
                color = if (en.warn) warnCol else Muted,
                modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp))
        }
        groups.forEach { (key, list) ->
            val (warn, country, opKey) = key
            val headCol = if (warn) warnCol else Muted
            Text(L((if (warn) "⚠ " else "") + country + " · " + opKey), // v162 分组头国家/运营商走L()
                fontSize = 12.sp, fontWeight = FontWeight.Medium, color = headCol,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
            // v142加项2 IPv4双列、IPv6单列完整显示（不再双列截断成重复前缀）
            val v4s = list.filter { !it.ip.contains(":") }
            val v6s = list.filter { it.ip.contains(":") }
            v4s.chunked(2).forEach { pair ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    pair.forEach { en ->
                        Text(en.ip, fontSize = 12.sp, fontFamily = FontFamily.Monospace,
                            color = if (warn) warnCol else OnS, maxLines = 1, softWrap = false,
                            overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    }
                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                }
            }
            v6s.forEach { en ->
                Text(en.ip, fontSize = 11.sp, fontFamily = FontFamily.Monospace,
                    color = if (warn) warnCol else OnS, maxLines = 1, softWrap = false,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp))
            }
        }
    }
}

@Composable fun SmallChip(text: String, col: Color) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(col.copy(alpha = if (LightMode) 0.12f else 0.20f))
        .padding(horizontal = 7.dp, vertical = 2.dp)) {
        Text(L(text), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = col, maxLines = 1)
    }
}

// v28 泄露详情两列排版：标签灰小字 + 值等宽白字；局域网逐行接口 Chip，ICE 类型 Chip；v53 取消逐行复制
@Composable fun LeakDetail(body: String) {
    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
        body.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { line ->
            val ice = Regex("""^(host|srflx|relay|prflx)\s+(\S+)\s+(\S+)$""").find(line)
            val cand = Regex("""^候选\s+(\S+)：(.*)$""").find(line)
            when {
                ice != null -> {
                    val type = ice.groupValues[1]; val addr = ice.groupValues[2]
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SmallChip(type, when (type) {
                            "srflx" -> Accent; "relay" -> CyberPurple; else -> Muted })
                        Spacer(Modifier.width(8.dp))
                        Text(addr, fontSize = 13.sp, fontFamily = FontFamily.Monospace,
                            color = OnS, modifier = Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        Text(ice.groupValues[3], fontSize = 11.sp, color = Muted)
                    }
                }
                cand != null -> LeakRow(S.candidate, cand.groupValues[1],
                    sub = cand.groupValues[2])
                line.startsWith("技术详情：") -> {
                    var techOpen by remember(line) { mutableStateOf(false) }
                    Column {
                        Text(if (techOpen) S.techDetailsOpen else S.techDetailsClosed, fontSize = 12.sp, color = Muted,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).clickable { techOpen = !techOpen }.padding(vertical = 2.dp))
                        if (techOpen) Text(L(line.removePrefix("技术详情：")), // v162 技术详情展开走L() fontSize = 11.sp, color = Muted,
                            lineHeight = 15.sp, fontFamily = FontFamily.Monospace)
                    }
                }
                line.startsWith("本机 IPv6：") || line.startsWith("本机有 IPv6：") -> {
                    // v142加项4 本机IPv6结构化行：左完整地址，右接口胶囊，去逗号空格列表
                    Text(S.localIpv6, fontSize = 12.sp, color = Muted)
                    line.substringAfter("：").split(",").map { it.trim() }
                        .filter { it.isNotEmpty() }.forEach { entry ->
                            val m = Regex("""^(.+?)（(.+)）$""").find(entry)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(m?.groupValues?.get(1) ?: entry, fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace, color = OnS, maxLines = 1,
                                    softWrap = false, modifier = Modifier.weight(1f))
                                if (m != null) { Spacer(Modifier.width(8.dp)); SmallChip(L(m.groupValues[2]), Tertiary) } // v163 走色板变量纯黑降饱和
                            }
                        }
                }
                line.startsWith("本机网卡（仅供参考）：") -> {
                    Text(S.localNic, fontSize = 12.sp, color = Muted)
                    line.removePrefix("本机网卡（仅供参考）：").split(",").map { it.trim() }
                        .filter { it.isNotEmpty() }.forEach { entry ->
                            val m = Regex("""^(.+?)（(.+)）$""").find(entry)
                            Row(verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(start = 92.dp)) {
                                Text(m?.groupValues?.get(1) ?: entry, fontSize = 13.sp,
                                    fontFamily = FontFamily.Monospace, color = OnS,
                                    modifier = Modifier.weight(1f))
                                if (m != null) { Spacer(Modifier.width(8.dp)); SmallChip(L(m.groupValues[2]), Tertiary) } // v163 走色板变量纯黑降饱和
                            }
                        }
                }
                Regex("""^检测到解析器[:：]?\s*(\d+)\s*台(.*)$""").matches(line) -> {
                    val m = Regex("""^检测到解析器[:：]?\s*(\d+)\s*台(.*)$""").find(line)!!
                    LeakSummaryRow(S.resolversFound, m.groupValues[1] + S.resolversUnit,
                        sub = m.groupValues[2].trim().removeSurrounding("（", "）"))
                }
                line.startsWith("抽样一台解析器：") -> {
                    val rest = line.removePrefix("抽样一台解析器：")
                    val ips = rest.substringBefore("（").trim()
                    val sub = rest.substringAfter("（", "").removeSuffix("）")
                        .replaceFirst(" · ", " ")
                    LeakSummaryRow(S.sampleResolver, // v142加项2 抽样一台改示例解析器
                        if (sub.isEmpty()) ips else "$ips · $sub")
                }
                line.startsWith("系统 DNS：") -> {
                    LeakSummaryRow(S.systemDns, line.removePrefix("系统 DNS：").trim())
                }
                (line.contains("：") || Regex("""^[A-Za-z\u4e00-\u9fff ]{1,12}:\s""").containsMatchIn(line)) &&
                    line.substringBefore("：").substringBefore(":").length <= 12 &&
                    !line.substringBefore("：").substringBefore(":").contains("  ") -> {
                    // v142加项6 中英文冒号统一左标签右值
                    val sepIdx = listOf(line.indexOf("："), line.indexOf(":")).filter { it >= 0 }.min()
                    val label = line.substring(0, sepIdx).trim()
                    var value = line.substring(sepIdx + 1).trim()
                    var sub = ""
                    if (value.contains("（来源")) {
                        sub = S.sourcePrefix + value.substringAfter("（来源").trim().removeSuffix("）")
                        value = value.substringBefore("（").trim()
                    }
                    // v144 IPv4出口行严格只显IPv4：publicIp为IPv6出口时显示未获取，不把IPv6填进来
                    LeakRow(label, if (label == S.ipv4Exit && value.contains(":")) S.notObtained else if (label == S.ipv4Exit || label == S.publicIpv6) maskExitIp(value) ?: value else value, sub = sub) // v147 出口行打码，本机/DNS/WebRTC不动
                }
                else -> Text(L(line), fontSize = 13.sp, color = Muted, lineHeight = 19.sp,
                    fontFamily = if (line.any { it.isDigit() }) FontFamily.Monospace else FontFamily.Default)
            }
        }
    }
}

@Composable fun LeakRow(label: String, value: String, sub: String = "") {
    Row(verticalAlignment = Alignment.Top) {
        Text(L(label), fontSize = 12.sp, color = Muted, maxLines = 1, softWrap = false, lineHeight = 18.sp, modifier = Modifier.widthIn(min = 92.dp)) // v144 标签与右侧值第一行顶部对齐（公网IPv6多行地址）
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) { // v159 长值多行右对齐
            // v142加项4 来源已单独浅色小字行；地区/运营商短值不词中断行
            Text(L(value), fontSize = 13.sp, fontFamily = FontFamily.Monospace, color = OnS, lineHeight = 18.sp,
                textAlign = TextAlign.End,
                maxLines = if (label in listOf(S.region, S.isp)) 1 else Int.MAX_VALUE,
                overflow = TextOverflow.Ellipsis)
            if (sub.isNotEmpty()) Text(L(sub), fontSize = 11.sp, color = Muted, lineHeight = 15.sp, textAlign = TextAlign.End)
        }
    }
}

// v4 DNS 概要行：左标签、右数值对齐（只用于检测到解析器/抽样一台/系统 DNS 三行）
@Composable fun LeakSummaryRow(label: String, value: String, sub: String = "") {
    Row(verticalAlignment = Alignment.Top) {
        Text(L(label), fontSize = 12.sp, color = Muted, maxLines = 1, softWrap = false,
            modifier = Modifier.widthIn(min = 92.dp).padding(top = 2.dp)) // v103 标签列随缩放长
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Text(L(value), fontSize = 13.sp, fontFamily = FontFamily.Monospace, color = OnS,
                lineHeight = 18.sp, textAlign = TextAlign.End)
            if (sub.isNotEmpty()) Text(L(sub), fontSize = 11.sp, color = Muted,
                lineHeight = 15.sp, textAlign = TextAlign.End)
        }
    }
}

// v38 状态映射唯一出处：顶部汇总/盾牌/三卡徽章/圆环全走这里，杜绝全绿却提示需留意
// state：0未检测 1安全 2泄露 3警告 4检测中 5无法判定
// v63 待检测中性灰蓝 alpha 0.6（不冒充安全绿）；检测中青；完成才按结果绿/黄/红
fun leakPendingColor(): Color = Muted // 天蓝v3未知/待检测#94A3B8
fun leakRunningColor(): Color = Muted // 天蓝v3检测中#94A3B8，黄色只用于风险结果
fun leakStateColor(state: Int): Color = when (state) {
    1 -> Green; 2 -> RedC; 3 -> Amber; 4 -> leakRunningColor(); 5 -> Muted; else -> leakPendingColor() // 天蓝v3未知灰 // v90 三项图标与右侧文字同色随真实结果
}
// 天蓝v3列表图标默认#94A3B8，仅警告/危险跟随状态色
fun leakIconColor(state: Int): Color = when (state) { 2 -> RedC; 3 -> Amber; else -> Muted }
fun leakStateLabel(state: Int): String = when (state) {
    1 -> S.noLeakSeen; 2 -> S.leakWord; 3 -> S.warning; 4 -> tr("检测中…", "Checking…"); 5 -> S.cannotTell; else -> "—" // v157 空状态值列— // v144 警告去Emoji，改琥珀线条图标（LeakCard渲染）
}

// v24 盾牌雷达主视觉：同心圆扩散（2.4s，检测中加速）+ 扫描线；全安全绿、泄露红并抖一次
@Composable fun ShieldRadar(states: List<Int>, running: Boolean, reducedMotion: Boolean = false, viewLabel: String? = null, onView: () -> Unit = {}) {
    val leaks = states.count { it == 2 }
    val attentionN = states.count { it == 3 || it == 5 }
    val doneN = states.count { it != 0 && it != 4 }
    val allSafe = doneN == 3 && states.all { it == 1 } // v75 只看当前三项，running 残留不缓存上次结论
    // v90 大盾牌主页色调动态：待检测灰盾、未发现泄露主页绿（Accent）、有泄露/需留意/检测中琥珀
    val col = when {
        leaks > 0 -> Amber
        allSafe -> Green
        attentionN > 0 && !running -> Amber
        running -> leakRunningColor()
        else -> leakPendingColor()
    }
    // v99 删盾牌下总结结论行（与三张卡状态重复）；只保留进度小字：检测中/待检测/部分完成
    val progress = when {
        running -> if (LangEn) "Checking… $doneN/3 done" else "检测中… 已完成 $doneN/3"
        doneN == 0 -> S.threePending
        doneN < 3 -> if (LangEn) "$doneN/3 done" else "已完成 $doneN/3"
        else -> null
    }
    // v43 减少动态：雷达扩散/扫描静止（固定一圈淡环），不起无限动画
    val waveState: State<Float>; val scanState: State<Float>
    if (reducedMotion) {
        waveState = remember { mutableFloatStateOf(0.35f) }
        scanState = remember { mutableFloatStateOf(0f) }
    } else {
        val tr = rememberInfiniteTransition(label = "radar")
        val period = if (running) LeakFx.RADAR_PERIOD_RUNNING_MS else LeakFx.RADAR_PERIOD_MS
        waveState = tr.animateFloat(0f, 1f,
            infiniteRepeatable(tween(period, easing = LinearEasing), RepeatMode.Restart), label = "wave")
        scanState = tr.animateFloat(0f, 360f,
            infiniteRepeatable(tween(LeakFx.SCAN_PERIOD_MS, easing = LinearEasing), RepeatMode.Restart), label = "scan")
    }
    val wave = waveState.value; val scan = scanState.value
    // 泄露结果出现时轻微抖动一次
    val shake = remember { Animatable(0f) }
    LaunchedEffect(leaks > 0 && !running, reducedMotion) {
        if (leaks > 0 && !running && !reducedMotion) {
            shake.animateTo(0f, keyframes {
                durationMillis = 420
                0f at 0; -6f at 70; 6f at 140; -4f at 210; 4f at 280; 0f at 420
            })
        }
    }
    Column(Modifier.fillMaxWidth().graphicsLayer { translationX = shake.value },
        horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(Modifier.size(108.dp)) { // v82 雷达120→108dp，说明卡 DoH 行首屏完整露出不被按钮压
            val c = center
            val maxR = size.minDimension / 2 - 6.dp.toPx()
            if (LeakFx.ENABLE_RADAR) {
                for (i in 0 until LeakFx.RADAR_RINGS) {
                    val t = (wave + i.toFloat() / LeakFx.RADAR_RINGS) % 1f
                    val r = maxR * (0.34f + 0.66f * t)
                    drawCircle(col.copy(alpha = (if (LightMode) 0.13f else 0.28f) * (1f - t) * col.alpha), r, c,
                        style = Stroke(1.5.dp.toPx()))
                }
                drawCircle(col.copy(alpha = (if (LightMode) 0.04f else 0.10f) * col.alpha), maxR * 0.34f, c)
            }
            if (running && LeakFx.ENABLE_SCAN && !reducedMotion) {
                // 旋转扫描线 + 尾随扇形淡影
                drawArc(Brush.sweepGradient(listOf(Color.Transparent, col.copy(alpha = if (LightMode) 0f else 0.14f), Color.Transparent), c),
                    scan - 70f, 70f, true, Offset(c.x - maxR, c.y - maxR), Size(maxR * 2, maxR * 2))
                val a = Math.toRadians(scan.toDouble())
                drawLine(col.copy(alpha = if (LightMode) 0.55f else 0.85f), c,
                    Offset(c.x + (maxR * cos(a)).toFloat(), c.y + (maxR * sin(a)).toFloat()),
                    strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            }
            // 盾牌：描边 + 半透明填充，内标随状态（✓ / ! / 点）；v90 原暗色波纹保留，只变色不换图形不加新动画
            val w = 44.dp.toPx(); val h = 52.dp.toPx()
            val shield = Path().apply {
                moveTo(c.x, c.y - h / 2)
                cubicTo(c.x + w * 0.32f, c.y - h * 0.40f, c.x + w / 2, c.y - h * 0.38f, c.x + w / 2, c.y - h * 0.30f)
                cubicTo(c.x + w / 2, c.y + h * 0.18f, c.x + w * 0.30f, c.y + h * 0.38f, c.x, c.y + h / 2)
                cubicTo(c.x - w * 0.30f, c.y + h * 0.38f, c.x - w / 2, c.y + h * 0.18f, c.x - w / 2, c.y - h * 0.30f)
                cubicTo(c.x - w / 2, c.y - h * 0.38f, c.x - w * 0.32f, c.y - h * 0.40f, c.x, c.y - h / 2)
                close()
            }
            drawPath(shield, col.copy(alpha = (if (LightMode) 0.07f else 0.14f) * col.alpha))
            drawPath(shield, col, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
            // v91 大盾牌勾去除，只留盾牌波纹变色，无内标
        }
        if (progress != null)
            Text(progress, fontSize = 12.sp, fontWeight = FontWeight.Normal, color = Muted)
        if (viewLabel != null && !running) {
            Spacer(Modifier.height(6.dp))
            Box(Modifier.clip(RoundedCornerShape(50)).background(col.copy(alpha = if (LightMode) 0.12f else 0.20f))
                .clickable { onView() }.padding(horizontal = 14.dp, vertical = 9.dp)) {
                Text("$viewLabel ▾", fontSize = 12.sp, fontWeight = FontWeight.Normal, color = col)
            }
        }
        Spacer(Modifier.height(2.dp))
    }
}

// v99 对比基线行：并入每张泄露卡展开区，只补对侧结果（当前结果整卡已是，不重复）
@Composable fun LeakBaselineRow(label: String, json: String, key: String) {
    if (json.isEmpty()) return
    val item = remember(json, key) {
        try { org.json.JSONObject(json).optJSONObject(key) } catch (e: Exception) { null }
    } ?: return
    val state = item.optInt("s", 5)
    val text = (if (key == "ipv6") maskIpsInText(item.optString("t", "")) else item.optString("t", "")).ifEmpty { leakStateLabel(state) }.replace("泄露", S.leakWord).replace("⚠️ ", "") // v137 用词统一；v144 旧基线警告Emoji一并去掉
    val ipRaw = item.optString("ip", "")
    val ip = if (key == "ipv6") maskExitIp(ipRaw) ?: ipRaw else ipRaw // v147 对比基线出口v6打码，DNS/WebRTC不动
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Box(Modifier.fillMaxWidth().height(1.dp).background(
            if (LightMode) Color.Black.copy(alpha = 0.06f)
            else Color.White.copy(alpha = 0.06f)))
        Row(Modifier.fillMaxWidth().padding(top = 8.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(L(label), fontSize = 13.sp, color = Muted, modifier = Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(L(text), fontSize = 13.sp, color = leakStateColor(state)) // v162 对比基线动态文案走L()
                if (ip.isNotEmpty())
                    Text(ip, fontSize = 11.sp, fontFamily = FontFamily.Monospace,
                        color = Muted, lineHeight = 15.sp)
            }
        }
    }
}

@Composable fun LeakCard(key: String, title: String, desc: String, state: Int, verdict: Engine.BindText, body: String,
                     breath: Breath, extra: @Composable () -> Unit) {
    // v24 每张完成时短暂缩放弹跳 1.0→1.03→1.0（只在检测中→完成跳变时）
    val scale = remember { Animatable(1f) }
    var prev by remember { mutableIntStateOf(state) }
    LaunchedEffect(state) {
        if (LeakFx.ENABLE_CARD_BOUNCE && !breath.reducedMotion && prev == 4 && state != 4) {
            scale.animateTo(1.03f, tween(140))
            scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 320f))
        }
        prev = state
    }
    val shortVerdict = leakStateLabel(state) // v38 与顶部汇总/盾牌同源
    val shortCol = leakStateColor(state)
    // v26 安全卡默认折叠成一行点击展开；留意/泄露默认展开
    var expanded by remember(title) { mutableStateOf(false) } // v114 默认收起紧凑行
    if (!expanded) {
        Row(Modifier.fillMaxWidth()
            .background(if (state == 2 || state == 3) leakStateColor(state).copy(alpha = 0.08f) else Color.Transparent) // 天蓝v3异常行8%纯色
            .clickable { expanded = true }.padding(horizontal = 14.dp, vertical = 10.5.dp), // v168 与风险清单行高统一约43dp
            verticalAlignment = Alignment.CenterVertically) {
            LeakIcon(when (key) { "rtc" -> "arrows"; "ipv6" -> "grid"; else -> "server" },
                leakIconColor(state)) // 天蓝v3图标默认灰，警告/危险跟状态
            Spacer(Modifier.width(10.dp))
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium, color = OnS, // v168 标题字号与风险清单对齐
                modifier = Modifier.weight(1f))
            if (state == 3) { Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) { LineIcon("warn", Amber) }; Spacer(Modifier.width(4.dp)) } // v144 琥珀线条警告图标替Emoji
            Text(shortVerdict, fontSize = 14.sp, fontWeight = FontWeight.Normal, color = shortCol)
            Spacer(Modifier.width(8.dp))
            Text("›", fontSize = 16.sp, color = Muted)
        }
        return
    }
    // v90 只图标+右侧文字按结果变色，卡片底色不变（去掉泄露/留意整卡染色）
    Box(Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }) {
    Column(Modifier.fillMaxWidth()) { // v136 合并单卡内展开，不再独立卡片
        Row(Modifier.fillMaxWidth()
            .background(if (state == 2 || state == 3) leakStateColor(state).copy(alpha = 0.08f) else Color.Transparent)
            .clickable { expanded = false }
            .padding(start = 14.dp, end = 14.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            ShieldRing(state, breath, key)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(title,
                    fontSize = 15.sp, fontWeight = FontWeight.Normal,
                    color = if (state == 3) Amber else OnS,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(desc, fontSize = 12.sp, fontWeight = FontWeight.Normal, color = Muted,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(12.dp))
            if (state == 3) { Box(Modifier.size(16.dp), contentAlignment = Alignment.Center) { LineIcon("warn", Amber) }; Spacer(Modifier.width(4.dp)) } // v144 琥珀线条警告图标替Emoji
            if (state != 0) // v73 未检测不在右侧重复写，等有结果再显示安全/泄露
                Text(shortVerdict, fontSize = 14.sp, fontWeight = FontWeight.Normal,
                    color = shortCol, textAlign = TextAlign.End)
            Spacer(Modifier.width(6.dp)); Text("▴", fontSize = 16.sp, color = Muted)
        }
        Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 12.dp)) {
        // 完整结论保留在卡内（右侧只放短状态）
        if (state != 0 && state != 4 && verdict.text.isNotEmpty())
            Text(L(maskIpsInText(verdict.text).replace("泄露", S.leakWord).replace("看抽样一台", S.viewSampleResolver)), fontSize = 14.sp, fontWeight = FontWeight.Normal,
                color = shortCol, // v38 结论色与徽章一致，不再各算各的
                modifier = Modifier.padding(top = 8.dp))
        if (state == 2) {
            // 泄露详情展开区：红底框（v53 取消复制详情按钮）
            if (body.isNotEmpty() && body != "检测中…") {
                Column(Modifier.fillMaxWidth().padding(top = 8.dp).clip(RoundedCornerShape(12.dp))
                    .background(RedC.copy(alpha = 0.08f))
                    .padding(12.dp)) {
                    LeakDetail(body)
                }
            }
        } else if (body.isNotEmpty() && body != "检测中…")
            Box(Modifier.padding(top = 8.dp)) { LeakDetail(body) }
        if (state == 2) { // v76 修复建议只在真泄露时出现，警告/未见泄露不出现
            val fix = when (key) {
                "dns" -> S.fixDns
                "rtc" -> S.fixRtc
                else -> S.fixIpv6
            }
            Text(fix, fontSize = 13.sp, color = RedC,
                lineHeight = 19.sp, modifier = Modifier.padding(top = 8.dp))
        }
        extra() // v80 extra 自带上边距，无内容不占高，三卡同高
        }
    }
    }
}


// 沉浸试版v6：泄漏/IP详情行 Lucide 裸图标（server/arrows/layout-grid/info，v156 DNS照相机换server叠层，v168 WebRTC盾牌换双向箭头，
// lucide ISC License，https://lucide.dev）统一线宽1.5去圆角方块容器，与清单六行同语言
@Composable fun LeakIcon(kind: String, col: Color) {
    val paths = remember(kind) {
        when (kind) {
            "camera" -> listOf("M14.5 4h-5L7 7H4a2 2 0 0 0-2 2v9a2 2 0 0 0 2 2h16a2 2 0 0 0 2-2V9a2 2 0 0 0-2-2h-3l-2.5-3z")
            "shield" -> listOf("M20 13c0 5-3.5 7.5-7.66 8.95a1 1 0 0 1-.67-.01C7.5 20.5 4 18 4 13V6a1 1 0 0 1 1-1c2 0 4.5-1.2 6.24-2.72a1.17 1.17 0 0 1 1.52 0C14.51 3.81 17 5 19 5a1 1 0 0 1 1 1z")
            "arrows" -> listOf("M8 3 4 7l4 4", "M4 7h16", "m16 21 4-4-4-4", "M20 17H4") // v168 Lucide arrow-left-right
            "info" -> emptyList() // v170 ⓘ加粗重画见下方（圆+实心点+粗竖线，v169细线小点显糊）
            "globe" -> listOf("M12 2a14.5 14.5 0 0 0 0 20 14.5 14.5 0 0 0 0-20", "M2 12h20")
            "building" -> listOf("M6 22V4a2 2 0 0 1 2-2h8a2 2 0 0 1 2 2v18Z", "M6 12H4a2 2 0 0 0-2 2v6a2 2 0 0 0 2 2h2", "M18 9h2a2 2 0 0 1 2 2v9a2 2 0 0 1-2 2h-2", "M2 22h20")
            "search" -> listOf("m21 21-4.34-4.34", "m9 11 2 2 4-4")
            "calc" -> listOf("M8 7h8")
            "home" -> listOf("m3 9 9-7 9 7v11a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z", "M9 22V12h6v10")
            "server" -> listOf("M6 6h.01", "M6 18h.01")
            "wave" -> listOf("M4.9 19.1C1 15.2 1 8.8 4.9 4.9", "M7.8 16.2c-2.3-2.3-2.3-6.1 0-8.5", "M16.2 7.8c2.3 2.3 2.3 6.1 0 8.5", "M19.1 4.9C23 8.8 23 15.2 19.1 19.1")
            "lock" -> listOf("M7 11V7a5 5 0 0 1 10 0v4")
            "key" -> listOf("M10.4 10.4 20 20", "M16.2 16.2l-2.6 2.6", "M19 19l-2.2 2.2") // v172 Lucide key：左上圆环+斜杆+两齿（候选图朝向），圆环下方画
            "eye" -> listOf("M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0")
            "onion" -> listOf("M12 6.6C11.8 4.5 10.4 3 8.2 2.4", "M12 6.6C12.2 4.5 13.6 3 15.8 2.4", "M12 6.6C16.2 8.2 21 11.2 21 15.1C21 18.9 17 21.6 12 21.6C7 21.6 3 18.9 3 15.1C3 11.2 7.8 8.2 12 6.6Z", "M12 9.4C9.6 11.1 7.7 13 7.7 15.4C7.7 18 9.3 20 12 20.7", "M12 9.4C14.4 11.1 16.3 13 16.3 15.4C16.3 18 14.7 20 12 20.7") // v170 洋葱加宽撑满框（本体x3–21与锁同宽，v169 x5–19显小）；芽+外层+内层双弧
            "gauge" -> listOf("m12 14 4-4", "M3.34 19a10 10 0 1 1 17.32 0")
            else -> emptyList() // grid 纯矩形下方画
        }.map { PathParser().parsePathString(it).toPath() }
    }
    Canvas(Modifier.size(22.dp)) {
        val u = size.width / 24f
        val st = Stroke(1.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
        withTransform({ scale(u, u, Offset.Zero) }) {
            when (kind) {
                "camera" -> drawCircle(col, 3f, Offset(12f, 13f), style = st)
                "info" -> { val st2 = Stroke(1.9f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    drawCircle(col, 9.6f, Offset(12f, 12f), style = st2)
                    drawCircle(col, 1.15f, Offset(12f, 7.9f))
                    drawLine(col, Offset(12f, 11.2f), Offset(12f, 16.4f), 1.9f, StrokeCap.Round) }
                "grid" -> for ((x, y) in listOf(3f to 3f, 14f to 3f, 14f to 14f, 3f to 14f))
                    drawRoundRect(col, Offset(x, y), Size(7f, 7f),
                        androidx.compose.ui.geometry.CornerRadius(1f), style = st)
                "globe" -> drawCircle(col, 10f, Offset(12f, 12f), style = st)
                "search" -> drawCircle(col, 8f, Offset(11f, 11f), style = st)
                "calc" -> { drawRoundRect(col, Offset(4f, 2f), Size(16f, 20f), androidx.compose.ui.geometry.CornerRadius(2f), style = st)
                    for (x in listOf(8f, 12f, 16f)) for (y in listOf(14f, 18f))
                        drawLine(col, Offset(x, y), Offset(x + 0.01f, y), 1.5f, StrokeCap.Round) }
                "server" -> { drawRoundRect(col, Offset(2f, 2f), Size(20f, 8f), androidx.compose.ui.geometry.CornerRadius(2f), style = st)
                    drawRoundRect(col, Offset(2f, 14f), Size(20f, 8f), androidx.compose.ui.geometry.CornerRadius(2f), style = st) }
                "wave" -> drawCircle(col, 1f, Offset(12f, 12f), style = st)
                "key" -> drawCircle(col, 4.8f, Offset(7.2f, 7.2f), style = st) // v172 钥匙圆环
                "lock" -> drawRoundRect(col, Offset(3f, 11f), Size(18f, 11f), androidx.compose.ui.geometry.CornerRadius(2f), style = st)
                "eye" -> drawCircle(col, 3f, Offset(12f, 12f), style = st)
                "v6" -> { drawRoundRect(col, Offset(3f, 6f), Size(18f, 12f), androidx.compose.ui.geometry.CornerRadius(3f), style = st)
                    drawLine(col, Offset(7f, 10f), Offset(10f, 14f), 1.5f, StrokeCap.Round)
                    drawLine(col, Offset(10f, 10f), Offset(7f, 14f), 1.5f, StrokeCap.Round)
                    drawLine(col, Offset(13f, 14f), Offset(17f, 10f), 1.5f, StrokeCap.Round) }
                "nodes" -> { drawCircle(col, 3f, Offset(5f, 5f), style = st)
                    drawCircle(col, 3f, Offset(19f, 9f), style = st)
                    drawCircle(col, 3f, Offset(9f, 19f), style = st)
                    drawLine(col, Offset(7.5f, 6.5f), Offset(16.5f, 8f), 1.5f, StrokeCap.Round)
                    drawLine(col, Offset(6f, 8f), Offset(8f, 16f), 1.5f, StrokeCap.Round)
                    drawLine(col, Offset(17f, 11.5f), Offset(11.5f, 17f), 1.5f, StrokeCap.Round) }
            }
            paths.forEach { drawPath(it, col, style = st) }
        }
    }
}

@Composable fun ShieldRing(state: Int, breath: Breath, key: String = "dns") {
    // v91 展开与未展开一致：26dp 圆底+类型图标，只变色；检测中不变成省略号、泄露不变成感叹号
    val col = leakIconColor(state)
    LeakIcon(when (key) { "rtc" -> "arrows"; "ipv6" -> "grid"; else -> "server" }, col) // 沉浸试版v6 裸图标
}

const val SETTINGS = """版本：FreePing v173（英文措辞：抖动副标题Good stability改Stable，更合英文网络工具习惯，中文稳定性良好不变、分档梯度不变。其余保持 v172）。以下为v172说明——（三处小修：风险清单「出口 IP 类型」行改名「出口 VPN」——该行查的是出口被识别为 VPN 的标记、不是 IP 类型，机房/住宅类型仍看首卡胶囊，清单/IP详情/人话总结三处同步、值未标记不变；顶卡人话总结地名只留城市，消窄列折行孤字；该行图标锁换钥匙，清单与详情一致。以下为v171说明——三处小修：测速记录行英文不再挤爆——延迟标签Latency改短Ping、抖动保留Jitter全称、延迟/抖动改比例字体等宽数字、Mbps与延迟间保底间距，Jitter数值完整不被右边缘裁掉，中文记录不变；节点胶囊图标地球换定位针，不与场景第一个网页地球图标撞形，场景图标不变；网站测通卡降高——卡头内边距与刷新钮收紧、16站格子图标32→28dp与上下内边距收紧，展开整卡约418→350dp、折叠约72→56dp，16站完整可读。其余保持 v170）。以下为v170说明——（三处小修：Tor洋葱图标本体加宽撑满22dp框与同排锁/代理视觉尺寸齐、内层双弧不糊；IP详情ⓘ图标加粗重画（圆线加粗、i改实心点+粗竖线）不再显糊；风险分圆环去光晕——删低透明光晕层/白芯线/端点柔晕，单层干净实色弧与轨道同宽、弧端实色圆点，分数与环内标签不动。其余保持 v169）。以下为v169说明——（三处小修：风险圆环内「风险分」标签缩一号、英文改短为Risk，中英左右留边距不再贴环、弧端圆点不压字，分数与圆环不动；Tor图标眼睛换手画洋葱（芽+外层+内层双弧同线宽，22dp可认），风险清单与IP详情类型行一致；IP详情展开区来源行均衡两行不再末尾✓孤行，详情图标蓝色改灰与列表一致，IPPure图标地球换仪表不再与出口IPv4撞形。其余保持 v168）。以下为v168说明——（检测页五项小修：DNS/WebRTC/IPv6/IP详情分割线统一从文字左边起与风险清单一致；两组行高统一约43dp、标题字号对齐，IP详情空态横杠字号颜色与上三行对齐；风险圆环中心列上移2dp，环内「风险分」字角不再蹭线；空态首卡第二行占位换「点开始检测查看出口与风险」不再重复风险分说法，检测后IP·运营商·ASN不变；WebRTC图标盾牌换双向箭头，不与底栏「检测」撞形。其余保持 v167）。以下为v167说明——（场景图标点按气泡拼入档位词：网页极快/流畅、游戏流畅/卡顿、视频4K/1080p/720p、通话清晰等，如「视频 4/5 · 4K · 下载 113.9 Mbps · 抖动 31 ms」，英文长气泡限宽换行不溢出；评分口径不变。胶囊只标单线程/多线程不带数字保持。其余保持 v165）。以下为v165说明——（发布前三修：关闭应用数据备份，测速历史与检测基线不再随云备份或换机带走；设置页说明按现版重写（天蓝配色、指针表盘、两页、外观四档、中英双语、网站测通 16 项、抖动不剔慢样本），删零调用的液态玻璃与预览依赖；清除检测基线时文件与内存一起清，展开区立即不再显示旧对比基线。其余保持 v164）。以下为v164说明——（换蓝色箭头桌面图标：蓝底#0255FE+白色速度箭头，自适应图标前景按安全区缩放、圆形与旧版图标同步生成，界面与测速检测逻辑不变。其余保持v163）。以下为v163说明——（纯黑AMOLED特调：背景#000000像素全关省电，表面近黑阶梯分层低面#070708/卡面#0E0F11/弹窗#15171A靠明度差分层、滚动内容不在纯黑上直滚减黑色拖影；主文字降灰白#E6E9EE、次文字去蓝#98A2B0防纯白在纯黑上发晕；主色天蓝/上传紫/状态绿黄红降饱和约一成纯黑上不刺眼，表盘弧带压暗、指针银白与刻度灰白压一档、描边去蓝中性化。只动纯黑档，深色/浅色与测速检测逻辑不变。其余保持v162）。以下为v162说明——（英文残留全排查：胶囊智能选站中尾字修复，Engine全部动态模板——选站/探速/切站/错误提示/网站测通详情/泄露详情与技术详情/对比基线/解析器分组/场景气泡/弹窗/地名与国内运营商——英文界面经显示层字典与正则全译，地名反向还原英文原名，中文界面与Engine协议串不动。其余保持v161）。以下为v161说明——（修本地胶囊英文残留：英文界面下本地测速胶囊与国内站名经显示层字典翻译——本地测速Local test、清华TUNA/腾讯云/阿里云/华为云/南大镜像及上传站南航/同济/广工全译，阶段文案与历史记录同口径，中文界面不变、Engine协议串不动。其余保持v160）。以下为v160说明——（动态多路对齐主流：默认下载4路起步、单路还快就加路最高12路，上传4路起步按速度阶梯扩6/8路，与Ookla最少4路动态扩展同口径；设置新增单线程模式开关，开启后探速与正式测下载/上传全程各1路看单连接实际速度，阶段文案标单线程，历史与好站缓存按单/多路分开不混比，默认关、记住选择。平板横屏修复：节点胶囊与表盘弧带补40dp确定性间距不再压住胶囊文字，说明行移左列表盘下方不再被按钮栏切半截；平板竖屏胶囊间距44dp保持。其余保持v159）。以下为v159说明——（英文残留全排查：设置页说明段落英文版整段替换、算法行与WebRTC详情经字符串表/字典翻译、历史标签与泄露详情标签值全走L()；Jitter状态改档位序号绑定切语言不再误显Pending；Latency weak改High latency；检测结论英文按来源数量组织flagged as a datacenter IP by 1 risk-control source；折行统一长值多行右对齐、Exit IP type与Local estimate与网站测通汇总压缩不单字悬挂；黑名单/风控标记补数量口径按真实源数DNSBL 4源/blackbox 1源。其余保持v158）。以下为v158说明——（外观四档：跟随/浅色/深色/纯黑AMOLED，纯黑背景#000000卡面近黑省电、描边勾形，窗口与底栏同步纯黑；中英双语：UI显示字符串抽离Strings.kt字符串表，设置里语言跟随系统/中文/English切换即时生效并记住，Engine内部中文协议串不动、动态文案显示层字典翻译，节点名/站名/国家运营商等数据与长诊断段落英文模式保持原文。其余保持v157）。以下为v157说明——（八项：延迟分档收紧<20极佳/20–50良好/50–100一般/>100偏弱、颜色与场景评分同阈值，40ms不再称低延迟；检测页空状态值列显示—不再每行待检测；纯净度与风险分统一为风险分·越低越纯净；VPN行改名出口IP类型与顶部本机VPN状态区分；风险分旁加分档解释如低风险·住宅网络；检测结果顶部加人话总结出口位置·类型·标记项；表盘量程自适应超900扩到2000不顶格、回零恢复1000；测速完成震动一次、取消失败不震。其余保持v156）。以下为v156说明——（Mbps上下间距对等：居中于读数数字底与状态行顶之间、上下留白相等，数字与状态行位置不变；检测页DNS图标由照相机换Lucide server服务器叠层两横框，折叠行与展开头一致、图标状态色口径不变；其余保持v155）。以下为v155说明——（表盘读数数字上调、其下加灰色Mbps小字居中恒灰不随阶段染色，状态行位置不变；其余保持v154）。以下为v154说明——（合并天蓝试版v1–v13定型：天蓝配色#38BDF8/上传紫#A78BFA、背景#0B0F14卡片#141A22去绿渐变、主按钮淡底无边框、活跃卡细边框随数据色、检测页与网站测通状态色口径、图标色跟主题；指针式表盘：深蓝粗弧带底轨+起点到指针阶段色25%填充下载蓝上传紫、银白细长指针后宽前尖无尾空心小轴心抗锯齿、刻度数字贴弧统一径向全圈可读、读数去Mbps放大居中、状态行行高放松、四场景图标恒灰不染色5点表分、上次灰字提亮；平板节点胶囊与弧带间距拉开不贴。测速口径与v153真实化不变）。以下为天蓝试版v13说明——（成品级细节三处：刻度数字统一径向对齐——倒置区标签翻转180°全圈可读、0/1000不再倒置斜排，标签半径外移约4dp拉开相邻弧长间距、字号11.5→11sp右半侧100/250/500/1000不再挤，角度映射与指针指向不变；下载/上传卡「上次」灰字提亮深色#B6C2D2浅色#475569字重Normal、涨跌绿红语义色不变；表盘状态行「测速完成」行高15sp、与读数间距4→9dp不再紧贴。其余保持v12）。以下为天蓝试版v12说明——（指针按截图长短缩短、后段宽前段针尖：尖端半径内收约13dp与刻度数字内缘留约13dp间隙不压字、零位不再压到「0」，后段约6.6dp宽肩部约4dp前段渐收针尖，两边曲线平滑抗锯齿放大不毛边；角度映射、空心小轴心、弧带阶段色填充、四标恒灰保持v11）。以下为天蓝试版v11说明——（指针照截图形状精修：银白细长楔形、根部约5.2dp渐收至小圆尖贴刻度数字内侧、无尾巴，中心改空心小轴心银白圆环镂空透底与针根比例协调，边缘细描边圆角连接平滑抗锯齿放大不毛边；表盘读数去除Mbps单位、数字放大居中；粗弧带阶段色填充与四标恒灰保持v10）。以下为天蓝试版v10说明——（恢复细长指针精修：根部约4.6dp渐收至小圆尖、尖端贴刻度数字内侧、短尾配重，中心点改实心小轴心银盘+阶段色芯点与针根协调；粗弧带从起点到指针角度填阶段色alpha0.25低透明度，下载蓝、上传自然变紫，填充末端与指针同位；指针抗锯齿细描边平滑斜边放大不毛边，刻度数字统一字号同半径等距对齐，节点胶囊与表圈间距拉开；指针运动去抖与四标恒灰保持v9）。以下为天蓝试版v9说明——（指针钝尖：尖端约3.6dp宽圆钝收尾不尖、根部约10dp宽圆头收尾，中心点去除无轴心圆点；指针运动去抖：改animateFloatAsState临界阻尼1.0刚度140重定向保留速度，旧每帧重启animateTo打断速度是抖动主因，真实跟随不毛刺无过冲；四标图标恒灰不染色测完依然灰色、5点表分保持不变；表盘其余保持v8）。以下为天蓝试版v8说明——（表盘照参考图：深蓝粗弧带底轨约28dp平头收尾、无进度弧无刻度线，刻度数字贴弧带内缘沿弧切线旋转固定浅灰，银白楔形长指针根部粗圆尖端收细银白渐变不随阶段变色+小空心轴心，读数与Mbps仍在底部缺口随阶段蓝/紫，四场景图标保持v7正版表达）。以下为天蓝试版v7说明——（四场景图标恢复正版v153表达：图标中性灰白、瓶颈才轻染——>=4灰白/3琥珀/<=2红浅色加深，未测全暗alpha0.32、测速中中性半亮0.70、测完0.92；5点点亮数=分数同档色压暗，测速中流动波不变）。以下为天蓝试版v6说明——（指针式仪表盘：删进度弧/底轨/末端圆点/上次下载三角/测延迟彗星弧，刻度线与刻度数字固定灰不点亮不随阶段变色；中心楔形指针根部约3dp宽尖端收细+空心轴心圆环中心镂空透底，下载天蓝#38BDF8/上传紫#A78BFA浅色用主题加深色，测延迟指针回零保持下载蓝、完成态指下载终值蓝，指针独立弹簧阻尼1.0刚度190无过冲、由同一展示值经非线性刻度映射、减少动态快速到位；读数与Mbps等宽移表盘底部缺口随阶段蓝/紫，阶段文字合并单行在读数下方，下载完选站期指针回零、正式上传切紫200ms过渡再扫向上传值；主按钮改淡底无边框：深色#38BDF8 alpha0.16底蓝字、浅色#0284C7 alpha0.12底#0369A1字，测速中描边样式不变）。以下为天蓝试版v5说明——（活跃卡边框随数据配色一致：下载天蓝、上传紫、延迟/抖动边框跟数值状态色细线1dp极淡，无值跟主题、变档平滑过渡）。以下为天蓝试版v4说明——（只改浅色深色不动：主按钮#0284C7白字、状态绿#15803D、下载/上传卡先clip卡片shape再画背景曲线消除圆角外直角）。以下为天蓝试版v3说明——（完成态表盘数值/弧/单位统一下载结果与下载色、恢复刻度线数字已达#F1F5F9未达#64748B、上次下载三角尖端贴弧外缘指圆心、检测按钮进度填充直角矩形容器圆角裁剪、检测中文字图标#94A3B8黄色只风险、检测列表图标默认灰警告危险跟状态结果色正常绿警告黄危险红未知灰异常行8%纯色高亮、网站测通可访问✓绿文字灰常规不可访问红字8%底未知汇总灰品牌图标不改）。以下为天蓝试版v2说明——（活跃卡边框改1dp极淡细线、延迟抖动准备启动跟主题、Mbps只蓝/紫、弧渐变起点alpha0.5不发白绿、盘内状态小字提亮、刻度线全删数字低调不点亮、全状态扫残留：设置选中纯主色/记录下载图例跟主题/标题v2、按钮测速中1dp极淡细边+淡底与四卡一致）。以下为天蓝试版v1说明——（基线正版 v153，只换配色：背景#0B0F14去绿渐变、卡片#141A22描边#232B36、主色#38BDF8、上传#A78BFA、状态色仅状态、主按钮纯色测速中透明1.5dp描边、弧宽70% sweep alpha0.25→1指针不发光、刻度已达白未达#64748B、文字alpha1）。以下为v153说明——（测速真实化，真实优先：上传终值只算服务器响应确认的预热后字节、截止后等在途请求确认且分母含等待、在途缓冲与失败请求不计；抖动不剔慢样本全部相邻差平均、卡顿如实拉高；延迟复用连接免握手偏差、首样本弃作预热；下载终值截止快照实际时间窗、截止后字节不计。以下为v152说明——波纹C：历史段因果平滑保留不回改、末端三点渐入实时值、末点严格落当前值，过渡不跳不锯齿；指针弹簧放活：阻尼0.95→0.82、刚度160→320，指针跟真实采样微抖有物理感、过冲约1%不乱跳，启动/下载完回落/上传起步/完成滑回全程自然、圆心=卡片=弧同源、回落负值钳零。以下为v151说明——合并沉浸试版v1–v8定型：下载/上传整卡幕色波形顶边硬切断边幕一体限高不压字、顶部渐变溶黑底、检测页沉浸清单五项短标题靠上+类型胶囊住宅绿亮机房淡显+下卡去泄漏、IP详情与第二屏同语言精修、Lucide图标、5评分点压暗、表盘去光晕、指针弹簧物理动态启动回落上传完成全程自然。以下为沉浸试版v8说明——指针动态真实化：表盘与两卡统一弹簧阻尼0.95刚度160、重定向保留速度，启动/选站/延迟滑回0、下载完回落自然、上传从0起步、完成平滑滑回下载终值严格落定，活跃阶段圆心=卡片=弧同源。其他保持v7。以下为沉浸试版v7说明——表盘去光晕：弧轨幕色光晕层与端点呼吸晕全删，只留7.5dp细弧+端点色珠白芯，盘内径向渐变保留。其他保持v6。以下为沉浸试版v6说明——检测页一屏放下：机房行取消少一行、行高保持舒适、首卡收紧，850整页全露不被按钮切；下卡DNS/WebRTC/IPv6去泄漏只留名称；DNS/WebRTC/IPv6/IP详情图标改Lucide裸图标camera/shield/layout-grid/info去方块统一；IP详情展开A：未知去空进度条、来源药丸改淡字、分组标题降重、详情图标Lucide裸放统一绿度；第二屏A：网站测通格子去底块裸图标、去问号只留未检测、延迟提示条幕色微亮不整块黄、记录曲线幕色填充+图区限高标签不压线；清单取消机房IP行剩五项按标题短到长排Tor/VPN/代理/黑名单/风控标记，首卡类型胶囊恢复常显（住宅绿亮、机房琥珀淡显、未检测不显），详情内部不动。其他保持v5。以下为沉浸试版v5说明——顶部绿晕拉长淡出：半径1.55屏宽多停靠点平滑衰减，顶栏与页底同一圆心连续绘制、去顶栏分割线，自然溶进黑底无分界；浅色极淡续接；检测页C沉浸重做：首卡径向幕色渐变+风险环幕色光晕细弧端点收小、六小卡合并清单卡六行（Lucide裸图标route/lock/eye/server/flag/ban、已标记行幕色微亮染色不整块黄底）、删首卡机房重复药丸，语义数据遮蔽国旗不变。其他保持v4。以下为沉浸试版v4说明——四场景图标改Lucide矢量图标（globe/gamepad-2/monitor-play/video，ISC许可）统一线宽小尺寸清晰、颜色只随分数档染默认中性、裸放无框；场景5评分点缩小压暗：直径4.5→3.5dp、点亮alpha0.95→0.55、测速流动峰0.90→0.55、未亮点再压暗，图标主角点配角不抢戏，三态语义保留；其他保持v3。以下为沉浸试版v3说明——（B沉浸表盘：弧轨收细7.5dp+幕色光晕两层与四卡波形同语言、盘内极淡径向渐变中心微亮向外淡出、端点白芯收小且幽灵三角径向外移拉开不挤、刻度数字与暗轨提亮、圆心数字与Mbps收紧；表盘比例/位置、状态小字红线位、数值同源、弧刻度校准、测延迟彗星残影、四卡整卡波形均保持v2。以下为沉浸试版v2说明——去两头淡化：波形顶边硬切断铺满整卡，幕色纵向渐变加强，波纹真感靠幕色与边缘切断体现。以下为沉浸试版v1说明——下载/上传整卡背景波形、幕色加强、两端渐隐8dp。以下为正版 v150 说明（波形顶边+端部渐隐：下载/上传波形改回左右顶卡边全幅，线条与填充左右末端约16dp alpha渐隐淡出，视觉断开不连成一条、线头不生硬裁切；填充底部渐隐到0去色块感。以下为 v149 说明——四卡打磨：延迟文案与颜色统一80/200阈值（203红=延迟较高）；抖动阈值放宽20/40（16ms良好绿）；波形区加高54dp、yMax收紧、曲线抬离卡底占满高度；上次行间距拉开、波形上移上下均衡。波形贴边修：下载/上传卡波形左右各内缩14dp对齐卡内文字左距，线头线尾完整露出、填充同步收进、底部贴边保留，两卡波形隔缝断开不再连成一条。以下为 v148 说明——修波形切页消失与滑动重影：下载/上传采样曲线状态上提持有、两页预组合不回收，测完滑到检测页再滑回波形保留，重测清零不变；滑动中途不再首次组合相邻页，过渡无双份残影。以下为 v147 说明——修遮蔽出口IP假开关：检测页首卡/IP详情出口IPv4·IPv6/IPv6面板公网与IPv4出口行/判定与对比基线出口地址按开关打码，IPv4保留前两段、IPv6保留前两组，切换立即生效；复制报告保留完整；检测后首卡地球图标换出口国家国旗；删波形45%参考虚线与空态虚线底轨；测延迟扫描弧改彗星残影拖尾。以下为 v146 说明——合并曲线试版v9定型：实时波形曲线、4场景图标+5评分点三态、圆心下载大数字、状态小字表盘内圈底部、表盘放大、数值同源、弧对数校准、幽灵三角、DNS照相机图标、延迟色80/200。以下为试版v9说明——状态小字下移至表盘内圈底部0/1000刻度数字下方居中，其他保持v8。以下为试版v8说明——状态小字移入表盘内圈Mbps下方极淡居中，表盘外原行去掉、场景图标条上移收紧，表盘比例保持v7。以下为试版v7说明——表盘放大、场景5点三态、未测清旧曲线。以下为试版 v6（弧端点圆点收至与9dp弧轨同宽居中贴轨、表盘圆心上移状态小字与弧尾分离不穿字、下载/上传曲线末点严格落当前/最终展示值且阶段收尾衰减样本修剪、场景图标条测速中常显上次/中性不留空、图标下5评分点点亮数=分数、幽灵三角恒绿贴弧。以下为试版v5说明——数值同源圆心/卡片/弧同一展示值完成态吸附最终值、弧刻度段内对数插值校准、三角去绿晕底、场景评分加权对齐延迟色档、活跃卡去泛绿底、空态去蓝线残留、表盘放大间距收紧状态小字收窄。以下为试版v4说明——（完成态弧严格落最终下载值+翠绿渐变、圆心改最终下载大数字、新增4场景评分条、波形中值+滑动平均去毛刺、延迟色统一80/200、DNS泄漏行图标换照相机；最终打磨删中心脉冲环、场景图标去文字点击气泡、波形线宽1.4dp、活跃卡描边弱化非活跃0.65。以下为试版v3说明——脉冲环/幽灵三角/波形定稿A。以下为试版 v2（基线 v145；修 v1 无历史看不到曲线：下载/上传卡曲线改测速中实时采样（区间速率平滑、每150ms一点保留36点、纵轴峰值平滑扩展），测完保留本次曲线，未测速有历史显示历史、无历史极淡网格+虚线底轨；整宽平滑曲线+细网格+渐变填充，下载翠绿上传蓝紫；其余与 v145 相同。以下为试版 v1 说明——只改下载/上传卡曲线：整宽平滑曲线+细网格+曲线下渐变填充，下载翠绿上传蓝紫，空态只留虚线底轨。以下为 v145 说明——开源收尾：设置页外观/隐私/数据/关于4组真实功能；浅色顶带与空态Mbps/指针红色残留修复；黑名单已检测未查到显示未知；空态卡片不残留历史曲线。以下为 v144 说明——修IPv6泄漏面板IPv4出口错显IPv6地址：该行严格只显IPv4、出口为IPv6时显示未获取；公网IPv6标签与右侧地址第一行顶部对齐；警告状态彩色Emoji换琥珀线条警告图标。以下为 v143 说明——表盘动态优化：单条平滑主渐变弧轨+贴合弧轨中心发光端点，去多余细亮线/多层同心光圈/分段环/内弧/拖尾/指针，刻度不被压；移除表盘中央本次曲线，中央数字与完成结论留呼吸空间且结论淡入；阶段色统一——延迟琥珀、下载翠绿渐变、上传表盘与上传卡边框/图标/折线同蓝紫渐变；指针/弧轨/中央数值300ms缓动同步、扫过刻度提亮、测速中端点呼吸、阶段色300ms过渡、实时进度等宽数字防抖；下载/上传卡已出结果不再误显待测量（已完成/测量中），非活跃卡压暗回调更可读。以下为 v142 说明——四段式布局重构根治遮挡+检测页细节：顶栏与状态栏无缝统一微光、DNS解析器IPv4双列IPv6单列完整显示且抽样一台改示例解析器、检测进度内嵌按钮翠绿填充、IPv6面板本机地址结构化行+接口胶囊且删重复出口总结行、IP详情网络区同显IPv4/IPv6与IPPure走IPv6说明及风控标记+10与IP类型机房IP及风险分实心填充条、键值冒号统一与胶囊字提亮、Hero空态去留白；四段式：顶栏实色恒定高+分割线不随滚动收起、中间滚动区weight占满剩余空间下边界停在主按钮栏上方、主按钮栏与底栏各为独立实色占位行且底栏处理手势条安全区；移除浮层环境光、页底羽化与滚动渐变遮罩，不再估算paddingBottom；检测评分卡来源行空态不预留高度自适应、表盘待测光环收小且占位改细短横。测速页首屏锁定：测速页手机竖屏首屏区精确锁定视口高，表盘区权重吸收高度差——空间紧时表盘等比收缩、四卡永远锚定固定按钮上方完整露出，下一张卡恒在折叠线下不露边；不再靠 heightIn 保底与像素推算，真机视口偏矮或大字体四卡长高也不再被按钮区压出残边。以下为 v141 说明——全界面卡片阴影残留清理：删未使用的液态玻璃阴影/高光描边死代码，卡片光晕、上下羽化与呼吸染色叠层全部去掉；四卡激活、六卡、网站小卡描边改单层统一 0.5dp 细线，不再双描边或描边被底色盖出毛边；半透明卡面（顶栏齿轮、节点胶囊、六卡语义底、网站封堵底、弹窗）落成不透明实色，弹窗与根 Surface 阴影/色调高度归零；环境光收弱、浅色光晕改顶部居中并删底部两圈光斑，底栏去整块底色只留选中胶囊，页底羽化与滚动遮罩收短收淡，浅深两色卡边干净统一。以下为 v140 说明——修两页左上角裁剪残留白边：页底改全宽贴边、上下边缘羽化渐入融回顶部环境光晕，不再内缩硬切形成左上角亮边，内容边距与滑动防穿透不变；检测页首卡光晕改在描边之下绘制，左上描边不再被刷亮。以下为 v139 说明——修检测完成态 IP 详情被主按钮遮挡：首卡来源行高度常驻预留，完成态不再跳高顶出半行；六卡与泄漏/IP 详情行距收紧，完成态整页装下 IP 详情完整露出；小屏/大字体仍溢出时检测结束自动滚一小段定位到底。以下为 v138 说明——换装新图标：声波箭头图标颜色与工具翠绿统一、自适应图标背景 #0B1110；修滑动重叠：每页加不透明渐变底并裁剪到页界、主按钮改按 settledPage 切换滑动中不中途翻字，两页不再穿透叠字按钮字叠。以下为 v137 说明——收尾细节打磨：检测页未见泄漏用词统一、IPv6泄漏标题、风险分分级改低风险/中低风险/风险偏高/高风险并标风险分；测速上次变化0%改持平中性灰、去状态绿点、主按钮绿饱和收敛；网站测通未知统一琥珀、不可访问玻璃红底细描边；记录数值单位间距统一、折线低峰值动态纵轴且峰值标签避网格线；滚动底部留白、主按钮上方渐变遮罩、顶栏滚动细分割线；逻辑不变。以下为 v136 说明——完整UI改版、表盘不动：深空暗色渐变+顶部翠绿微光、卡片细描边、两页主按钮统一底栏上方48dp圆角16三态、底栏轻量图标胶囊、节点胶囊居中常显、四卡收紧88/80dp卡底折线与时钟/波形图标、检测页Hero评分环说明（分数越低越纯净不反转）、六宫格纯中文命名待检测、四项合并单卡分割线、WebRTC盾牌/IPv6网格图标、顶栏本机VPN已连接；功能逻辑不变。以下为 v135 说明——表盘借 nPerf 光晕刻度思路：刻度逐根点亮带光晕、内弧光珠、细指针，尺寸布局冻结；整体配色深青薄荷：深色底 #062B2E、卡 #0B3D40、主色下载 #3DFFB8、上传 #38D6E8，浅色独立设计底 #EFFAF6 白卡深青字主色压深；名称图标功能不变。以下为 v134 说明——断开测速与检测页首卡关联：测速 startTest 不再 fetchIp，只点开始检测才查 IP；顶栏 VPN 状态行字体 14→12sp。以下为 v133 说明——DNS 检测修 fake-ip 冲突：bash.ws 子域名改 TXT 原始查询绕过 fake-ip 拦截、整轮为空换新 ID 重测、失败兜底 dnsleak.dev；六卡与首卡间距与下方一致：六卡首行去掉叠加的顶距，外层列距 CardGap 即为首卡到六卡间距，与六卡行距及下方卡距统一 6dp。以下为 v132 说明——六卡未测前参考首页四卡改白卡面、撤掉 v131 加的边框，浅色未知态不再灰绿看不清，已标记/未标记语义色保留；检测页遮挡改整体上移：卡片大小不变，收顶栏与按钮区空档、进度条收进按钮下方间隙不再预留撑高，内容整体上移约34dp，检测后 IP 详情完整露出不被按钮压；滑动过渡修重叠穿透：撤两页缩放半透明淡入、页与按钮区裁剪到界、检测按钮常驻组合随滑动淡入不中途突然出现、顶栏收放改 settledPage、底栏选中色只归一侧且撤选中放大，滑动中不再两页叠字与选中态叠。以下为 v131 说明——修检测页遮挡与六卡顺序：检测中进度条高度常驻预留、按钮区预留高同步加大，按钮不再压住 IP 详情卡只露上半截，布局不跳；六卡恢复固定原顺序代理/VPN/Tor/机房/blackbox/黑名单，不再按已标记排序把 blackbox 顶到第一；浅色六卡底色加深并加语义色描边，与浅背景区分。以下为 v130 说明——顶栏改版测速/检测通用：去掉单独网络状态卡片与🙈表情，标题区两行——第一行 FreePing+标准线性齿轮（24dp，线宽同底栏），第二行 14sp 灰白小字只显示网络状态不显示检测/测速结果，圆点 VPN 已开绿、未开灰、无网红；标题区上下内边距各 12dp、与第一块内容留 16dp，下方内容上移填补原状态卡；页面滚动时标题区收成一行只留 FreePing+设置，背景半透明深色；出口 IP 显示放检测页首卡与 IP 详情，顶栏不放；顶栏与手机状态栏分界线取消（状态栏透明、背景延展过渡），底栏不动。以下为 v129 说明——顶栏复制按钮取消，小猴子保留；IP 详情行改与 DNS/WebRTC/IPv6 三行同图形：圆形图标底+标题+右侧箭头，空态不显示「未检测」，检测后运营商·ASN 保留。以下为 v128 说明——代理测速无胶囊底只灰字显示，只在测速进行时出现，静止/完成淡出消失，行高占位保留布局不跳动。以下为 v127 说明——未检测空态语义修正：首卡左上与 IP 详情显示「未检测」、两页共用顶栏不显示「获取中…/检测中…」、主页网站测通空态显示「未检测」，检测进行中才显示查询/获取中；「暂无分数」只留环下一处，环内不再重复；「本次曲线」文字与折线波峰固定 8dp 间距，波峰最高不碰字。以下为 v126 说明——关闭首卡自动检测：打开 app/进检测页不自动 fetchIp，只点开始检测按钮才检测；顶栏状态与记录刷新保留。以下为 v125 说明——修可展开卡按压内卡边：网站测通/测速记录/DNS·WebRTC·IPv6三行/IP详情全部可点击展开卡，卡头贴齐卡边、水波裁剪到卡片圆角（折叠四角、展开上两角），不再透出内缩直角矩形；解析器列表/技术详情等子行水波同样裁圆角。以下为 v124 说明——首卡圆圈撤回正式版修改前 v121 状态，v122/v123 圆圈改动全部撤回，其余保持 v121。以下为 v121 说明——IP详情类型行图标随值变：住宅房子、机房服务器，商用大楼、移动波纹、VPN锁、Tor眼睛、未知仪表；本地估算房子换计算器，proxycheck盾牌换放大镜检查，与底栏检测盾牌不重复。以下为 v120 说明——六卡 VPN 小卡小字「数据库未识别为 VPN」删除，移入 IP 详情展开区「类型」组显示，语义保留。以下为 v119 说明——六卡「黑名单」小旗换禁止名单图标（名单文档+禁止圆斜线），与 blackbox 小旗不重复，blackbox 不动；三条泄露行标题去「泄露」二字，只留 DNS / WebRTC / IPv6。以下为 v118 说明——六卡「代理 Proxy」小盾牌换绕路转发图标（虚线弯路+两端点），与底栏「检测」盾牌不重复，底栏不动。以下为 v117 说明——首卡「出口IP（经代理）」标签整行删除。以下为 v116 说明——检测页删「泄露检测」标题行，三条泄露行保留；首卡保持 v115 原样，右上角复制图标取消，出口IP行只留标签不显示IP数字，顶栏状态卡复制图标调小，「什么是泄露」整卡删除。以下为 v115 说明——修 v114 滑动闪退：底栏按钮区高度插值在两 Tab 下数组越界，改线性插值。以下为 v114 说明——大整合：IP信息+泄露检测合并为「IP 与安全」单页，底栏精简2 Tab（测速/IP与安全）；单页纵向滚动：IP纯净度概览（复制报告精简为概览卡右上角图标）→风险标记2×3网格压矮→泄露检测区（标题+DNS/WebRTC/IPv6三条紧凑可展开行默认收起，DNS展开按国家+ASN分组双列纯IP网格，什么是泄露入口）→IP详情；底部通栏单主按钮开始/重新检测同时刷新IP与三项泄露，移除双按钮。以下为 v113 说明——表盘内「本次曲线」折线收窄至内圆直径约一半、左右居中，两端与刻度0/1000各留空隙不触碰；文字与折线整体上移8dp，保持间距互不压线，测试中与完成态同位。以下为 v112 说明——修测试中「本次曲线」被绿折线遮挡穿字：仅测试中折线下移14dp、标签上移12dp，合计拉开26dp；完成态保持 v111 原样不破坏；IP页六卡上方标题行整行删除，综合风险分下方黄字「未上黑名单，但已被识别为机房/代理类 IP」删除（灰字来源行保留），「数据库位置，仅供参考」与「综合风险分 · 越低越好 ?」两行全删。以下为 v111 说明——测完黄色提示条移出首屏四卡、放折叠线下方与测速记录相邻，出现不再顶动首屏布局与顶部节点胶囊；文案精简单行「延迟偏高，可关闭代理后对比测速」；表盘折线下移收高，与「本次曲线」文字留足间距不穿字。以下为 v110 说明——修四卡下方仍露细边：改确定性布局：首屏区高度钉死为视口高、权重填充把四卡底边钉在底栏上方，下一张卡完全在折叠线下，任何高度都不露边，不再靠推算公式。以下为 v109 说明——四卡再下移 22dp。以下为 v108 说明——撤回 v103 基线再改：v104–v107 的表盘收缩/记录上移/按钮腾位/表盘上移全部撤销，回到 v103 布局；只改一处——竖屏测速页四卡整体下移，首屏完整露到四卡为止，下方网站测通与测速记录推到折叠线下不露边、不被底栏压半截，滚动查看；下移量按视口高动态计算，真机高度不同也成立，大字体自动扣减；表盘尺寸恒定、按钮与底栏按 v103 原样；IP 页风险标记六卡去掉外层大框，六卡直接放、标题行保留；泄露页「什么是泄露」卡改默认收起只露标题行，点开展开全文。以下为 v103 说明——修字体缩放裁数值：测速记录小数/延迟在平板大字体下被固定列宽裁掉，现列宽随缩放长、整行超宽字号等比缩小兜底，数值完整；卡片间隙全界面统一 6dp 细缝，六卡/四卡/网站网格横竖同距、等宽等高，外角圆弧内角四方拼合成整块；网站测通补 Instagram 与 Reddit，14→16 项补满 4×4。以下为 v102 说明——小屏不横屏、大屏横屏自适应：手机锁竖屏，平板可横竖旋转进横屏布局；旋转不重建页面，测速状态不丢。以下为 v101 说明——修复横屏不生效：删除竖屏锁定，手机和平板旋转即可进入横屏布局。以下为 v100 说明——横屏适配：平板/手机横屏测速页左右分栏，左芯片+表盘+按钮、右四卡+网站测通+测速记录可滚动，表盘按高度缩放不截断；IP 页与泄露页横屏限宽 800dp 居中不拉伸，底栏横屏限宽居中；竖屏布局冻结不变。以下为 v99 说明——泄露页对比改版：删总结下方「对比：代理开 vs 代理关」药丸，对比并入 DNS/WebRTC/IPv6 每张卡展开区多一行对侧基线（代理开时显示代理关基线、代理关时显示代理开对比），无基线数据不显示，状态不再与卡片重复；盾牌下总结结论行删除（与三卡重复），只留检测中/待检测/部分完成的进度小字。以下为 v98 说明——合并字号试版 v1–v6 全部改动：全界面字号字阶统一、卡标题同号、展开不跳字号；网站测通删重复徽章汇总分段点亮；删顶部提示行保大表盘、中心结论 15sp、本次曲线下挪、涨幅超 300% 改差值；测速记录去卡片胶囊化、上传浅紫蓝、折线去填充 Y 轴去 50、延迟抖动按主页面阈值着色，记录列表日期灰与节点同色、下载上传各带 Mbps 小数点对齐；DNS 解析器表格每行国旗 IP+运营商靠右、删地区列、IPv6 间距拉开、国内警告行红色置顶、概要右对齐。以下为 v97 说明——只改上传态顶部环境暗光：橄榄绿随上传切换极淡靛灰蓝、900ms 与表盘同速渐变，下载态保持绿；其他全不动。以下为 v96 说明——上传主色换浅紫蓝，表盘指针/曲线/上传卡同步，与偏高黄/较差红分开；激活卡改暗底+1dp亮色描边+10%微染色，不整块实色；停止按钮深炭灰底+红字红点；图标换绿到浅紫蓝声波图，与下载绿/上传浅紫蓝呼应，居中裁剪入圆形安全区；比例布局全不动。以下为 v95 说明——换声波箭头图标，主体居中裁剪；界面比例布局全不动。以下为 v94 说明——按键去玻璃边缘改实色，主按钮深绿实色渐变、次级按钮实色卡面、停止态实色浅红/暗红；比例布局表盘卡片全不动。以下为 v93 说明——三页卡片去玻璃改实色卡面，卡片边缘不再透色折射；比例大小布局表盘按钮全不动。以下为 v92 说明——底栏选中态改深绿实底融进墨绿页，不再暖灰褐跑色；IP 信息图标放大与测速/泄露视觉统一尺寸；去掉导航栏外边框，IP/泄露页按钮与导航不再叠成两条厚块。以下为 v91 说明——大盾牌勾去除只留波纹变色；泄露展开图标与未展开一致26dp类型图标只变色，检测中不变成省略号、泄露不变成感叹号；说明卡底垫修完整露出；风险分三行图标颜色与分数一致；主页表盘下载测完选站阶段指针自然回位停顿、颜色绿到浅紫蓝900ms渐变、上传从0对应起步；四卡下载/上传/延迟/抖动与表盘同步真实值不滞后。以下为 v90 说明——图标改：大盾牌原暗色波纹保留只变色，待检测灰盾、未发现泄露主页绿、有泄露琥珀、检测中琥珀，不换图形不加新动画；三行卡片绿勾换各自类型图标 DNS 地球/WebRTC 摄像头/IPv6，图标与右侧文字同色随真实结果（未见泄露绿、需留意/检测中琥珀、泄露红、未检测灰）；IP 详情风险分三行小图标不再重复，IPPure 地球/proxycheck 盾牌/本地估算房子，结构仍一致。以下为 v89 说明——综合分改三家算术平均，缺源按可用家数平均，问号与复制报告同公式手算对得上；有机房标记时评语最高只显示一般，环色黄绿偏黄与结论一致；来源行换行完整显示；地名去重如新加坡不再重复；测速页按钮上移约40px上下均衡。以下为 v88 说明——修 v87 两处：VPN 卡小字「数据库未识别为 VPN」被裁——六卡50→56dp、行高收紧，环高110→102dp 与行距让位，IP 详情标题首屏仍完整露出；圆环下评语恢复，机房/blackbox 时也显示纯净/一般/高危；有标记低分环色绿黄之间收到不偏黄。交付前按手机尺寸渲染预览截图逐项核对裁切/遮挡/评语/颜色。以下为 v87 说明——IP 页遮挡根治：主卡两行灰字并一行、圆环高120→110dp、风险六卡54→50dp、主卡与风险卡内边距收1dp，IP 详情标题首屏完整露出不被按钮区裁半截，展开后来源行完整露出；详情风险分进度条改三线式与圆环一致，中间主线亮两边细线暗白芯压主线弧端小光珠，长度=风险分颜色阈值不变；右边分数改细体。以下为 v86 说明——IP 页收尾：详情展开等内容高度稳定后再自动滚到底，底部余量加大，来源行完整露出不被复制报告/刷新按钮压半截，来源列全六源含失败的 IPPure；主卡报错收一行灰字「综合分基于N个来源（IPPure暂不可用）」，失败原因放详情 IPPure 未知行下；机房定位加小字「数据库位置，仅供参考」；结论句改「未上黑名单，但已被识别为机房/代理类 IP」对上机房+blackbox 两黄标记，圆环保留不改光谱条；本地估算进度条下常显加分明细，原始数据行收进复制报告。以下为 v85 说明——IP 详情评分区三家口径一致：标题「风险分 · 越低越好」只写一次；本地估算改风险分，基础 0 分按标记加分（机房+30、代理+35、VPN+25、Tor+45、黑名单+40、滥用标记+20、blackbox+10，无标记 0/100），算法点开列每项；三行同结构同中性图标，右「分数/100 · 评语」，评语颜色统一 0–30 纯净绿/30–60 一般黄/60–100 高危红，条长=风险分；综合分改三家加权平均 IPPure×2+proxycheck×1+本地估算×1，问号说明与三行对得上，主卡评语不再「极度纯净」；类型统一只用「住宅」，徽章与详情一致；详情展开自动滚到底，来源行不被按钮压。以下为 v84 说明——IP 页下方遮挡修：卡间/圆环高/风险六卡高/详情卡内边距收紧，IP 详情行首屏完整露出不被复制报告/刷新按钮压；综合分圆环去掉外延刻度，显示条改三线原理参考主页表盘——中间主线亮、两边细线暗，弧长仍按分数/100、颜色随分数柔和变化、光珠在弧端、分数居中。以下为 v83 说明——IP 页综合分圆环改方案三：整圆环 360°、弧从顶部顺时针按综合分比例、弧端光珠白芯、外圈窄刻度环贴近主环、短细刻度点亮随弧、分数居中加 /100；弧长与刻度点亮长度=分数/100整圆比例、光珠在弧端，色彩随分数0–30绿/30–60黄/60+红柔和版，刷新动画到新分数，环放大保持；颜色控制不用饱和亮黄绿，沿用现有柔和色与结论句同源，发光克制，浅深两色。以下为 v82 说明——泄露检测中状态色改用第一页上传琥珀（深#FFA726/浅#B45309）：盾牌、检测中文字、三卡检测中、进度条统一琥珀，不再青色；IP 页综合分圆环改与第一页仪表同语言：270°细弧轨道、虚线外圈、分段环、刻度、三条细线、光珠标记，分数色与结论一致；顺手修泄露检测中 IPv6 出口行仍露（只检测完成后详情露）、说明卡 DoH 行被按钮压（雷达与说明卡压缩）；IP 圆环放大、主卡出口 IP/地区/综合风险分等字迹按比例缩小，风险标记卡行距与六卡高度收紧，卡底完整露出不与复制报告/刷新按钮重叠。以下为 v81 说明——修 IP 页风险六卡高度不一致：六卡固定同高，VPN 小字保留不撑高，图标统一对齐；其他不动。以下为 v80 说明——泄露页下方布局收拾：代理提示与 DoH 一行并进「什么是泄露」说明卡，IPv6 出口行收进检测后详情，三卡内边距收紧同高对齐；其他页、判定、语义不动。以下为 v79 说明——v76 定版 + 两处语义修改：IP 主卡地区上方加出口 IP 行，标经代理/直连真实出口，默认遮蔽并与顶部猴子联动记住状态；删圆环内「机房 IP」，与右上角机房标签不重复。以下为 v76 说明——修 DNS 判定跳变：没基线也没见国内解析器判绿色「未见泄露」；国内/基线解析器占多数才直接判泄露，少数台命中复测一轮再现才判，抽样偶发不翻转；基线取出现最多的运营商不被随机首台覆盖；修复建议只在真泄露时出现）

检测结论：首卡结论由 IPPure 评分与风险标记共同生成，优先级真黑名单（仅此橙红）> 代理/VPN/Tor > 机房（黄）> 评分≤20 适合日常使用（绿）；blackbox 标记本身即识别为机房/代理，结论写未上黑名单但已被识别。风险清单五项（Tor/出口 IP 类型/代理/黑名单/风控标记），出口类型以首卡胶囊显示（住宅/机房等）；黑名单走公开 DNSBL（SpamCop/Barracuda/PSBL/blocklist.de）经 DoH 真查并显示命中源数，任一源命中=已标记，至少两源未命中=未标记，查不到=未知不假判；blackbox 来自 blackbox.ipinfo.app，Y 表示代理/机房标记、不是黑名单，同样显示源数。住宅/广播/机房分类：机房/住宅是类型、广播是属性，冲突以 IPPure 为准。风险分越低越纯净，综合分三家算术平均（缺源按可用家数平均），首卡有人话总结（出口位置·类型·标记）与分档解释，详情三行同口径。

泄漏语义：DNS/WebRTC/IPv6 三行未检测时值列显示「—」、图标中性灰，不冒充安全；检测中显示进度，完成后再按结果变色（未见泄漏/警告/泄漏/无法判定）。每次完成按代理开/关保存结果，对侧结果并入每张卡展开区一行基线对比（状态与关键 IP，已按遮蔽开关打码），无对侧数据不显示；设置里清除检测基线后立即消失。

阈值：延迟 <20ms 极佳、20–50ms 良好、50–100ms 一般、>100ms 偏弱，表盘状态行与延迟卡共用同一阈值函数、颜色随等级同步；抖动 <20ms 良好、20–40ms 偏高、>40ms 较差，数值颜色与标签同阈值。

数值同源：测速中与完成时表盘读数、指针位置、下载/上传卡同值；下载/上传卡整卡幕色波形为真实采样（平滑去毛刺、末点落当前/最终值），完成保留本次曲线，切页再滑回不丢。

界面：天蓝配色（主色 #38BDF8、上传紫 #A78BFA、背景 #0B0F14、卡片 #141A22 实色细描边，无玻璃折射）；两页（测速/检测）底栏切换，主按钮淡底无边框、活跃卡细边框随数据色；四场景图标恒灰不染色、下方 5 点表分（未测全暗、测速中流动、测完点亮）；网站测通 16 项、测速记录最近 10 次。桌面图标蓝底白箭头。

按钮：两页主按钮统一全宽、独立占位在底栏上方，不用下滑就能点，滚动内容不被遮挡；测速记录与网站测通整卡点击展开/收起。测速完成震动一次，取消/失败不震。

表盘：指针式仪表，深蓝粗弧带底轨、起点到指针填阶段色（下载蓝、上传紫），银白细长指针后宽前尖无尾、空心小轴心，刻度数字贴弧统一径向全圈可读；读数放大居中、下方灰色 Mbps 小字；量程自适应，超 900 扩到 2000 不顶格、回零恢复 1000。指针弹簧跟随真实采样，圆心=卡片=弧同源。系统开启减少动态效果时装饰动画停，只保留真实数据变化。

外观与语言：设置里外观四档（跟随系统/浅色/深色/纯黑 AMOLED）、语言三档（跟随系统/中文/English），切换即时生效并记住。纯黑档针对 AMOLED 特调：背景 #000000 像素全关省电，表面近黑阶梯分层，文字灰白防发晕，主色与状态色降饱和约一成。

测速节点：智能选站并行探速选最快——开代理在 Cloudflare/Clouvider/Sharktech 等站中选，关代理测本地宽带（清华 TUNA/腾讯云/阿里云/华为云/南大镜像等国内站）；正式测报错或明显变慢自动切下一名；上次好站缓存优先短验，界面标注实际选用站与单/多线程。

口径：真实优先，不做欢乐表。延迟多次 HEAD 取中位数（首样本弃作预热、复用连接）；抖动为相邻延迟差的平均、不剔慢样本，卡顿如实拉高。默认动态多线对齐主流工具：下载 4 线起步、单线还快就加线最高 12 线，上传 4 线起步按速度阶梯扩 6/8 线；设置可开单线程模式（下载/上传各 1 线，看单连接日常速度，历史与好站缓存单/多线分开）。上传终值只算服务器确认的预热后字节（含等待在途确认的时间），下载按实际时间窗，速度=实际字节×8÷时间，无系数、不取峰值。

IP 信息：IPPure 分数来自 my.ippure.com 公开接口（越低越纯净，只能查自身出口，IPv6 无分）；本地估算为本机按标记加分的风险分（基础 0 分：机房+30、代理+35、VPN+25、Tor+45、黑名单+40、滥用标记+20、blackbox+10，无标记 0/100），与外部源同口径并入综合。网站测通 16 项在测速页：从当前出口真发请求到 ChatGPT/Claude/Gemini/Netflix/YouTube/PipePipe/Spotify/Prime Video/TikTok/Google/Wikipedia/Steam/X/Telegram/Instagram/Reddit，逐项显示可访问/不可访问/未知并标经代理或直连；只认明确标记判封堵，403/429 人机墙判未知不硬凑；YouTube 为官方口径，PipePipe 为播放级真取流检测，证据不足判未知。

泄漏检测：DNS 用 bash.ws 随机子域名 TXT 原始查询真测（绕过 fake-ip），判定以关代理存下的真实运营商基线为准，没基线且没见国内解析器判未见泄漏，国内/基线解析器占多数才判泄漏、少数命中复测再现才判；WebRTC 用内嵌 WebView 收集 ICE 候选加原生 STUN，本机网卡仅供参考非暴露，App 内结果与浏览器可能不同；IPv6 先查本机全局地址，无则未见泄漏、有而探测不通为被代理拦截、出口不属代理才判泄漏。检测只在点击按钮时联网，打开不自动检测；出口 IP 默认遮蔽（设置可关），应用数据不参与系统备份。"""
