package com.reed.speed2

import androidx.compose.ui.graphics.Color

// 天蓝试版统一主题色板：全界面颜色只从这里取，布局/逻辑不动。
object SkyTheme {
    // 深色（规格值）
    val DarkBg = Color(0xFF0B0F14)
    val DarkCard = Color(0xFF141A22)
    val DarkCardLow = Color(0xFF10161E)
    val DarkBorder = Color(0xFF232B36)
    val Primary = Color(0xFF38BDF8)
    val OnPrimary = Color(0xFF04141F)
    val Upload = Color(0xFFA78BFA)
    val StatusGood = Color(0xFF4ADE80)
    val StatusWarn = Color(0xFFFBBF24)
    val StatusBad = Color(0xFFF87171)
    val DarkText = Color(0xFFF1F5F9)
    val DarkMuted = Color(0xFF94A3B8)
    val TickOff = Color(0xFF64748B)
    // v163 纯黑AMOLED特调（v158 只换背景/卡面、其余同深色，现按 OLED 特性全套调）：
    // 背景 #000000 像素全关省电；表面阶梯近黑分层（低面 #070708 / 卡面 #0E0F11 /
    // 弹窗 #15171A）靠明度差分层不用阴影，滚动内容不在纯黑上直滚减黑色拖影；
    // 文字降灰白防纯白在纯黑上发晕（halation），主文字 #E6E9EE、次文字去蓝 #98A2B0；
    // 主色/上传/状态色降饱和约一成，纯黑上不刺眼不振动，色相与语义不变；
    // 描边去蓝中性化 #262A30，表盘弧带/指针/刻度同步压暗降饱和。
    val AmoledBg = Color(0xFF000000)
    val AmoledCard = Color(0xFF0E0F11)
    val AmoledCardLow = Color(0xFF070708)
    val AmoledPopup = Color(0xFF15171A)
    val AmoledBorder = Color(0xFF262A30)
    val AmoledText = Color(0xFFE6E9EE)
    val AmoledMuted = Color(0xFF98A2B0)
    val AmoledPrimary = Color(0xFF55B6E6)
    val AmoledUpload = Color(0xFFAC9BE8)
    val AmoledGood = Color(0xFF5FD68B)
    val AmoledWarn = Color(0xFFE8B84B)
    val AmoledBad = Color(0xFFE87A7A)
    val AmoledGaugeBand = Color(0xFF1A273F)
    val AmoledNeedleSilver = Color(0xFFDDE3EA)
    val AmoledNeedleSilverDim = Color(0xFF8E9AAB)
    val AmoledGaugeLabel = Color(0xFFB4BECB)
    // 天蓝v8表盘（参考图）：深蓝粗弧带底轨 + 银白楔形指针 + 贴弧内刻度数字
    val GaugeBand = Color(0xFF1D2C4E)
    val GaugeBandLight = Color(0xFFC9D9EE)
    val NeedleSilver = Color(0xFFE8EDF2)
    val NeedleSilverDim = Color(0xFF9AA7B8)
    val GaugeLabel = Color(0xFFC3CEDD)
    // 浅色同色相加深保对比
    val LightBg = Color(0xFFF0F7FC)
    val LightCard = Color.White
    val LightCardLow = Color(0xFFE6F0F7)
    val LightBorder = Color(0xFFD8E4EE)
    val LightPrimary = Color(0xFF0284C7)
    val LightPrimaryText = Color(0xFF0369A1) // 天蓝v6浅色主按钮淡底文字
    val LightOnPrimary = Color.White // 天蓝v4浅色主按钮白字
    val LightUpload = Color(0xFF7C3AED)
    val LightGood = Color(0xFF15803D) // 天蓝v4浅色状态绿
    val LightWarn = Color(0xFFB45309)
    val LightBad = Color(0xFFDC2626)
    val LightText = Color(0xFF0F172A)
    val LightMuted = Color(0xFF64748B)
}
