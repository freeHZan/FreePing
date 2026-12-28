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
