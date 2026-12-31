package com.reed.speed2

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

// v158 中英双语：UI 显示字符串抽离到本表（S），设置里切换语言即时生效并记住选择。
// Engine 内部中文是 UI 解析用的协议串（phase contains 判定、历史/详情解析），不改 Engine；
// Engine 产出的动态文案在显示层经 L() 字典翻译（精确短语优先、片段替换兜底）。
// 数据类内容（节点名、站名、国家/运营商名、长诊断段落）不在字典内，英文模式下保持原文。
var LangEn by mutableStateOf(false)

fun tr(zh: String, en: String): String = if (LangEn) en else zh

object S {
    val jitterSep get() = tr(" · 抖动 ", " · jitter ")
    val flat get() = tr(" — 持平", " — flat")
    val tooLow get() = tr(" 偏低", " too low")
    val tooHigh get() = tr(" 偏高", " too high")
    val resolversUnit get() = tr(" 台", " resolvers")
    val checkDetails get() = tr(" 检测详情", " check details")
    val threePending get() = tr("3 项待检测", "3 checks pending")
    val aboutLine get() = tr("FreePing v173 · 测速与 IP/泄漏检测。检测只在点击按钮时联网，结果为各数据源当次返回。", "FreePing v173 · speed test and IP/leak checks. Network is used only when you tap a button; results come from each data source at that moment.")
    val ipType get() = tr("IP 类型", "IP type")
    val ipDetails get() = tr("IP 详情", "IP details")
    val ippureV6 get() = tr("IPPure 请求走 IPv6，暂不支持评分", "IPPure request went over IPv6; scoring not supported")
    val ipv4Exit get() = tr("IPv4 出口", "IPv4 exit")
    val dashUpload get() = tr("— 上传", "— Upload")
    val dashDownload get() = tr("— 下载", "— Download")
    val latencyHint get() = tr("ⓘ 延迟偏高，可关闭代理后对比测速", "ⓘ High latency — try again with the proxy off to compare")
    val gradeFair get() = tr("一般", "Fair")
    val uploadSpeed get() = tr("上传速度", "Upload")
    val lastPrefix get() = tr("上次 ", "Last ")
    val downloadSpeed get() = tr("下载速度", "Download")
    val notForDaily get() = tr("不建议日常使用", "Not recommended for daily use")
    val riskLowMid get() = tr("中低风险", "Low-mid risk")
    val proxy get() = tr("代理", "Proxy")
    val baselineOff get() = tr("代理关 · 基线对比", "Proxy off · baseline")
    val baselineOn get() = tr("代理开 · 对比", "Proxy on · comparison")
    val riskLow get() = tr("低风险", "Low risk")
    val residentialFull get() = tr("住宅（Residential）", "Residential")
    val fixIpv6 get() = tr("修复：代理开启 IPv6 转发，或关闭手机/路由器的 IPv6，避免 IPv6 绕过代理直连。", "Fix: enable IPv6 forwarding in your proxy, or turn off IPv6 on the phone/router so IPv6 cannot bypass the proxy.")
    val fixDns get() = tr("修复：代理里开启 FakeIP / 远程 DNS，检查 DNS 是否被直连规则放行；关掉浏览器自带的安全 DNS 或让它走代理。", "Fix: enable FakeIP / remote DNS in your proxy, check DNS is not allowed direct by rules; turn off the browser's built-in secure DNS or route it via the proxy.")
    val fixRtc get() = tr("修复：浏览器关闭 WebRTC，或在代理里阻断 STUN（UDP 3478 / 19302 端口走拒绝规则）。", "Fix: disable WebRTC in the browser, or block STUN in your proxy (reject UDP 3478 / 19302).")
    val choppy get() = tr("偏卡", "Choppy")
    val gradeWeak get() = tr("偏弱", "Weak")
    val slow get() = tr("偏慢", "Slow")
    val gradeHigh get() = tr("偏高", "High")
    val publicIpv6 get() = tr("公网 IPv6", "Public IPv6")
    val about get() = tr("关于", "About")
    val ready get() = tr("准备就绪", "Ready")
    val exitIpPending get() = tr("出口 IP 待检测", "Exit IP not checked yet")
    val exitIpType get() = tr("出口 VPN", "Exit VPN") // v172 行名名实相符：查的是出口VPN识别标记，非IP类型（机房/住宅见首卡胶囊）
    val exitIpv4 get() = tr("出口 IPv4", "Exit IPv4")
    val exitIpv6 get() = tr("出口 IPv6", "Exit IPv6")
    val exitLocUnknown get() = tr("出口位置未知", "Exit location unknown")
    val laggy get() = tr("卡顿", "Laggy")
    val cancelling get() = tr("取消中", "Cancelling")
    val cancellingDots get() = tr("取消中…", "Cancelling…")
    val usableWatchFlags get() = tr("可用，留意风险标记", "Usable — mind the risk flags")
    val rawScoresInDetails get() = tr("各来源原始分见 IP 详情", "Raw scores per source in IP details")
    val noBroadcast get() = tr("否（广播 IP）", "No (broadcast IP)")
    val businessFull get() = tr("商用宽带（Business）", "Business")
    val region get() = tr("地区", "Region")
    val okay get() = tr("尚可", "Okay")
    val expand get() = tr("展开 ▾", "Expand ▾")
    val blacklisted get() = tr("已上黑名单", "Blacklisted")
    val blacklistedLimited get() = tr("已上黑名单，部分服务可能受限", "Blacklisted — some services may be restricted")
    val cancelled get() = tr("已取消", "Cancelled")
    val copied get() = tr("已复制", "Copied")
    val done get() = tr("已完成", "Done")
    val flagged get() = tr("已标记", "Flagged")
    val broadcastNote get() = tr("广播 IP：注册地与实际位置不同", "Broadcast IP: registered location differs from actual location")
    val latencyFair get() = tr("延迟一般", "Latency fair")
    val latencyWeak get() = tr("延迟偏弱", "High latency")
    val latencyExcellent get() = tr("延迟极佳", "Latency excellent")
    val latencyGood get() = tr("延迟良好", "Latency good")
    val speedHint get() = tr("开代理测代理节点，关代理测本地宽带。速度为实际传输速度，详细口径在右上角设置里。", "Proxy on tests the proxy node; proxy off tests your local broadband. Speeds are actual transfer rates — details in Settings (top right).")
    val startCheck get() = tr("开始检测", "Start check")
    val startTest get() = tr("开始测速", "Start test")
    val proxyOnCompare get() = tr("当前：代理已开，建议再关闭代理测一次对比", "Proxy is on — run once more with it off to compare")
    val pendingMeasure get() = tr("待测量", "Pending")
    val techDetailsClosed get() = tr("技术详情 ▸", "Technical details ▸")
    val techDetailsOpen get() = tr("技术详情 ▾", "Technical details ▾")
    val dataGroup get() = tr("数据", "Data")
    val dbNotVpn get() = tr("数据库未识别为 VPN", "Not identified as a VPN")
    val cannotTell get() = tr("无法判定", "Cannot tell")
    val noScoreYet get() = tr("暂无分数", "No score yet")
    val last10 get() = tr("最近10次", "Last 10")
    val notBlacklistedProxy get() = tr("未上黑名单，但已被识别为代理，易触发风控", "Not blacklisted, but identified as a proxy — may trigger risk controls")
    val notBlacklistedDc get() = tr("未上黑名单，但已被识别为机房/代理类 IP", "Not blacklisted, but identified as a datacenter/proxy IP")
    val notFlagged get() = tr("未标记", "Not flagged")
    val noProxyBaseline get() = tr("未检测到代理，结果仅作基线，泄露属正常现象", "No proxy detected — result is a baseline only; leaks are expected")
    val notObtained get() = tr("未获取", "Not obtained")
    val noLeakSeen get() = tr("未见泄漏", "No leak seen")
    val localEstimate get() = tr("本地估算", "Local estimate")
    val localIpv6 get() = tr("本机 IPv6", "Local IPv6")
    val localNic get() = tr("本机网卡（仅供参考）", "Local NIC (reference only)")
    val computedLocally get() = tr("本机计算", "On device")
    val datacenterIp get() = tr("机房 IP", "Datacenter IP")
    val sourcePrefix get() = tr("来源 ", "Source ")
    val gradeExcellent get() = tr("极佳", "Excellent")
    val veryFast get() = tr("极快", "Very fast")
    val viewDetails get() = tr("查看详情", "View details")
    val querying get() = tr("查询中…", "Querying…")
    val checkTab get() = tr("检测", "Check")
    val dnsDesc get() = tr("检测 DNS 请求是否绕过代理", "Checks whether DNS requests bypass the proxy")
    val ipv6Desc get() = tr("检测 IPv6 是否绕过代理暴露", "Checks whether IPv6 bypasses the proxy")
    val baselineCleared get() = tr("检测基线已清除", "Check baselines cleared")
    val rtcDesc get() = tr("检测真实公网或局域网 IP 是否暴露", "Checks if your real IP is exposed")
    val maskDesc get() = tr("检测页默认不显示完整出口 IP", "Check page hides the full exit IP by default")
    val testingUpload get() = tr("正在测上传", "Testing upload")
    val testingDownload get() = tr("正在测下载", "Testing download")
    val leakWord get() = tr("泄漏", "Leak")
    val jitterLarge get() = tr("波动较大", "Large variation")
    val smooth get() = tr("流畅", "Smooth")
    val light get() = tr("浅色", "Light")
    val testingLatency get() = tr("测延迟中", "Testing latency")
    val speedTab get() = tr("测速", "Speed")
    val testingTapStop get() = tr("测速中… · 点击停止", "Testing… · tap to stop")
    val testFailed get() = tr("测速失败", "Test failed")
    val testDone get() = tr("测速完成", "Test complete")
    val history get() = tr("测速记录", "History")
    val historyCleared get() = tr("测速记录已清除", "History cleared")
    val measuring get() = tr("测量中", "Measuring")
    val dark get() = tr("深色", "Dark")
    val clear get() = tr("清晰", "Clear")
    val clearBaselines get() = tr("清除检测基线", "Clear check baselines")
    val clearHistory get() = tr("清除测速记录", "Clear history")
    val game get() = tr("游戏", "Gaming")
    val gameLatencyFair get() = tr("游戏延迟一般", "Gaming latency fair")
    val gameLatencyWeak get() = tr("游戏延迟偏弱", "Gaming latency high")
    val gameLatencyExcellent get() = tr("游戏延迟极佳", "Gaming latency excellent")
    val gameLatencyGood get() = tr("游戏延迟良好", "Gaming latency good")
    val jitterSlight get() = tr("略有波动", "Slight variation")
    val viewSampleResolver get() = tr("看示例解析器", "view sample resolver")
    val gotIt get() = tr("知道了", "Got it")
    val sampleResolver get() = tr("示例解析器", "Sample resolver")
    val mobileFull get() = tr("移动网络（Mobile）", "Mobile")
    val stabilityGood get() = tr("稳定性良好", "Stable")
    val algoBase get() = tr("算法：基础 0 分 · 无加分项", "Algorithm: base 0 · no added points")
    val typeGroup get() = tr("类型", "Type")
    val system get() = tr("系统", "Auto")
    val systemDns get() = tr("系统 DNS", "System DNS")
    val siteReach get() = tr("网站测通", "Site reachability")
    val networkGroup get() = tr("网络", "Network")
    val latency get() = tr("网络延迟", "Latency")
    val jitter get() = tr("网络抖动", "Jitter")
    val networkChecking get() = tr("网络检测中…", "Checking network…")
    val web get() = tr("网页", "Web")
    val appearance get() = tr("背景", "Appearance")
    val autoMatchPrefix get() = tr("自动匹配 · ", "Auto match · ")
    val autoMatchSmart get() = tr("自动匹配 · 智能选站", "Auto match · smart server")
    val gradeGood get() = tr("良好", "Good")
    val video get() = tr("视频", "Video")
    val videoBandwidthLow get() = tr("视频带宽不足", "Not enough bandwidth for video")
    val warning get() = tr("警告", "Warning")
    val historyTrendHint get() = tr("记录不足，测两次后显示趋势", "Not enough history — trend shows after two tests")
    val gradePoor get() = tr("较差", "Poor")
    val isp get() = tr("运营商", "ISP")
    val fit1080 get() = tr("适合 1080p 视频", "Good for 1080p video")
    val fit4k get() = tr("适合 4K 视频", "Good for 4K video")
    val fit720 get() = tr("适合 720p 视频", "Good for 720p video")
    val fitDaily get() = tr("适合日常使用", "Good for daily use")
    val fitSd get() = tr("适合标清视频", "Good for SD video")
    val call get() = tr("通话", "Calls")
    val maskExitIpLabel get() = tr("遮蔽出口 IP", "Mask exit IP")
    val recheck get() = tr("重新检测", "Check again")
    val privacy get() = tr("隐私", "Privacy")
    val riskControl get() = tr("风控", "Risk control")
    val riskFlags get() = tr("风控标记", "Risk flags")
    val riskFlagsPlus10 get() = tr("风控标记 +10", "risk flags +10")
    val riskHighish get() = tr("风险偏高", "Elevated risk")
    val riskScore get() = tr("风险分", "Risk") // v169 环内专用，英文改短留边距（8sp仍贴弧端圆点）
    val riskScoreLower get() = tr("风险分 · 越低越纯净", "Risk score · lower is cleaner")
    val tapCheckExitRisk get() = tr("点开始检测查看出口与风险", "Tap Start check to see exit and risk") // v168 空态占位
    val riskScorePending get() = tr("风险分待评估", "Risk score pending")
    val riskScoreExplain get() = tr("风险分越低越纯净、越接近真实住宅网络", "Lower risk score = cleaner, closer to a real residential network")
    val riskHigh get() = tr("高风险", "High risk")
    val blacklist get() = tr("黑名单", "Blacklist")
    val noRiskFlagsSuffix get() = tr("，未见风险标记", ", no risk flags seen")
    val probing get() = tr("探速中", "Probing speed")
    val selectingServer get() = tr("智能选站中", "Selecting server")
    val stutterProne get() = tr("易卡", "Stutter-prone")
    val pureBlack get() = tr("纯黑", "Black")
    val language get() = tr("语言", "Language")
    val speedMode get() = tr("测速模式", "Speed test mode")
    val singleThreadLabel get() = tr("单线程模式", "Single-thread mode")
    val singleThreadDesc get() = tr("开：下载/上传各 1 路，看单连接实际速度；关：动态多路（4 路起步、按需加路）测线路上限", "On: 1 stream each way, showing single-connection speed. Off: dynamic multi-stream (starts at 4, adds as needed) for line capacity")
    val chinese get() = tr("中文", "中文")
    val english get() = tr("English", "English")
    val noneYet get() = tr("暂无", "None yet")
    val notSupported get() = tr("不支持", "N/A")
    val candidate get() = tr("候选", "Candidate")
    val resolversFound get() = tr("检测到解析器", "Resolvers found")
    // v159 设置页说明段落英文版（与 SETTINGS 中文段落同序同数，英文模式整段替换不再残留中文）
    val settingsParasEn: List<Pair<String, String>> get() = listOf(
        "Verdict" to "The verdict on the check page combines the IPPure score with risk flags. Priority: true blacklist (orange-red only here) > proxy/VPN/Tor > datacenter (yellow) > a score of 20 or below means suitable for daily use (green). A blackbox flag itself means identified as proxy/datacenter, so the verdict says not blacklisted but identified as such. Five risk rows (Tor/exit IP type/proxy/blacklist/risk flags); exit type shows as a capsule on the top card. Blacklist is checked live against public DNSBLs (SpamCop/Barracuda/PSBL/blocklist.de) over DoH with hit counts over sources actually checked: any hit = flagged, at least two clear = not flagged, unchecked = unknown, never guessed. Blackbox (blackbox.ipinfo.app) Y means proxy/datacenter-like, not blacklisted. Datacenter/residential is the type, broadcast is an attribute; on conflict IPPure wins. Lower risk score is cleaner; the composite averages the available sources, with a plain-language summary and grade explanation on the top card. The Exit VPN row shows whether databases flag the exit as a VPN; datacenter/residential type is the badge on the top card.",
        "Leak semantics" to "DNS/WebRTC/IPv6 rows show an em dash and neutral grey icons before checking \u2014 never dressed up as safe. While checking they show progress, then turn by result (no leak seen / warning / leak / cannot tell). Each finished check is saved by proxy on/off, and the other side appears as a baseline row inside each expanded card (status and key IP, masked per the privacy switch); no other-side data, no row. Clearing baselines in Settings removes it immediately.",
        "Thresholds" to "Latency: <20ms excellent, 20\u201350ms good, 50\u2013100ms fair, >100ms weak; the gauge status line and latency card share one threshold function and colour follows the grade. Jitter: <20ms good, 20\u201340ms high, >40ms poor.",
        "One value" to "Gauge reading, pointer position and the download/upload cards always show the same value, during and after a test. The whole-card waveforms are real samples (smoothed, last point on the current/final value), kept after finishing and across page swipes.",
        "Interface" to "Sky-blue theme (primary #38BDF8, upload purple #A78BFA, background #0B0F14, solid cards #141A22 with fine outlines \u2014 no glass refraction). Two pages (Speed / Check); main button is a faint tint with no border; the active card outline follows its data colour. Scenario icons stay grey with five score dots (dark before, flowing during, lit after). Site reachability covers 16 sites in a compact card; history keeps the last 10 tests, with Ping/Jitter labels sized to fit. The server capsule uses a map-pin icon. Launcher icon is a white arrow on blue.",
        "Buttons" to "The main button is full width on both pages in its own row above the tab bar \u2014 reachable without scrolling, never covering content. History and site reachability expand/collapse by tapping the card. One vibration when a test completes; none on cancel or failure.",
        "Gauge" to "Pointer gauge: deep-blue thick arc track, filled from the start to the pointer in phase colour (blue download, purple upload); silver pointer wide at the back, pointed at the front, hollow hub; tick labels radial and readable all around. Reading is large and centred with a small grey Mbps under it. Range adapts: past 900 the scale expands to 2000, back to 1000 at zero. The pointer springs after real samples; centre, cards and arc share one value. Tapping a scene icon shows a bubble with its grade word (e.g. Video 4/5 · 4K · Download 113.9 Mbps · Jitter 31 ms). With system reduce-motion on, decorative animation stops and only real data moves.",
        "Appearance & language" to "Settings: appearance Auto / Light / Dark / pure Black (AMOLED) and language Auto / Chinese / English, applied instantly and remembered. Pure black is tuned for AMOLED: #000000 background with pixels off, near-black surface steps, off-white text against halation, primary and status colours desaturated about a tenth.",
        "Test servers" to "Smart server selection probes in parallel and picks the fastest: with a proxy on, among Cloudflare/Clouvider/Sharktech and similar; with it off, your local broadband via domestic mirrors (Tsinghua TUNA, Tencent/Alibaba/Huawei Cloud, NJU and more). If the formal test errors or slows badly it switches to the next server; the last good server is cached and re-checked first. The capsule names the actual server and single/multi-stream mode (no numbers).",
        "Method" to "Realness over looks: no inflated numbers. Latency is the median of repeated HEAD requests (first sample discarded as warm-up, connection reused); jitter is the mean of adjacent differences with slow samples kept, so stalls count. Default dynamic multi-stream like mainstream tools: download starts at 4 streams and adds up to 12 while one stream is still fast, upload starts at 4 and steps up to 6/8 with speed. Single-thread mode in Settings runs 1 stream each way for single-connection speed, with history and server cache kept separate per mode. Upload counts only server-confirmed bytes after warm-up including the wait for in-flight requests; download uses the actual time window. Speed = bytes x 8 / time, no coefficients, no peak picking.",
        "IP information" to "The IPPure score is from the public my.ippure.com API (lower is cleaner; it can only score your own exit, IPv6 gets no score). The local estimate is an on-device risk score from flags (base 0: datacenter +30, proxy +35, VPN +25, Tor +45, blacklist +40, abuse flag +20, blackbox +10; no flags = 0/100), combined with the external sources on the same scale. Site reachability (16 sites, speed page) sends real requests from the current exit to ChatGPT/Claude/Gemini/Netflix/YouTube/PipePipe/Spotify/Prime Video/TikTok/Google/Wikipedia/Steam/X/Telegram/Instagram/Reddit, showing reachable/unreachable/unknown and via proxy or direct; only explicit markers count as blocked, 403/429 bot walls stay unknown. YouTube uses the official route; PipePipe is a playback-level fetch test, unknown when evidence is short.",
        "Leak checks" to "DNS is really tested with bash.ws random subdomains over raw TXT queries (bypassing fake-ip), judged against the real-ISP baseline saved with the proxy off: no baseline and no domestic resolvers = no leak seen; domestic/baseline resolvers in the majority = leak; a minority hit must reappear on retest. WebRTC collects ICE candidates in an embedded WebView plus native STUN; local interfaces are reference only, not exposure, and in-app results may differ from a browser. IPv6 first checks local global addresses: none = no leak seen; present but unreachable = blocked by proxy; exit not via the proxy = leak. Network is used only when you tap a button; nothing auto-checks on open. Exit IP is masked by default (Settings can turn it off), and app data is excluded from system backup.",

    )
}

// Engine/协议值显示翻译：先精确匹配，再按片段长→短替换（组合句）
private val ENGINE_EXACT = mapOf(
    "检测中…" to "Checking…", "等待检测…" to "Waiting to check…", "获取中…" to "Fetching…",
    "未检测" to "Not checked", "未知" to "Unknown", "暂无" to "None yet", "地区" to "Region",
    "是" to "Yes", "否" to "No", "有" to "Yes", "无" to "No",
    "住宅" to "Residential", "机房" to "Datacenter", "商用" to "Business",
    "移动" to "Mobile", "非住宅" to "Non-residential", "原生 IP" to "Native IP",
    "开始测速" to "Start test", "重新测速" to "Test again",
    "开始检测" to "Start check", "重新检测" to "Check again",
    "测速完成" to "Test complete", "测速失败" to "Test failed",
    "正在测下载" to "Testing download", "正在测上传" to "Testing upload",
    "智能测速" to "Smart test", "自动匹配" to "Auto match",
    "✓ 可访问" to "✓ Reachable", "✗ 不可访问" to "✗ Unreachable", "？ 未知" to "? Unknown",
    "✓ 无" to "✓ No", "✗ 有" to "✗ Yes", "… 检测中" to "… Checking",
)
private val ENGINE_FRAG = listOf(
    "本机 VPN 已连接" to "Local VPN connected", "本机 VPN 未连接" to "Local VPN not connected",
    "VPN 已连接" to "VPN connected", "VPN 未连接" to "VPN not connected",
    "VPN 已开" to "VPN on", "VPN 未开" to "VPN off",
    "无连接" to "No connection", "网络检测中…" to "Checking network…",
    "测速中… · 取消" to "Testing… · Cancel", "测速中" to "Testing",
    "测下载中" to "Testing download", "测上传中" to "Testing upload",
    "单线程" to "single-thread", "多线程" to "multi-thread",
    "正在测下载" to "Testing download", "正在测上传" to "Testing upload",
    "智能选站" to "smart server", "选站中" to "selecting server", "选站" to "server selection",
    "下载站" to "download server", "上传站" to "upload server",
    "探速中" to "Probing speed", "测延迟中" to "Testing latency",
    "延迟偏高" to "high latency", "延迟良好" to "good latency",
    "测速完成" to "Test complete", "测速失败" to "Test failed", "已取消" to "Cancelled",
    "代理测速" to "Proxy test", "智能测速" to "Smart test", "自动匹配" to "Auto match",
    "本地测速" to "Local test", "本地" to "Local ",
    "清华 TUNA 镜像" to "Tsinghua TUNA mirror", "清华 TUNA" to "Tsinghua TUNA",
    "腾讯云镜像" to "Tencent Cloud mirror", "腾讯云" to "Tencent Cloud",
    "阿里云镜像" to "Alibaba Cloud mirror", "阿里云" to "Alibaba Cloud",
    "华为云镜像" to "Huawei Cloud mirror", "华为云" to "Huawei Cloud",
    "南京大学镜像" to "Nanjing University mirror", "南大镜像" to "NJU mirror",
    "Cloudflare 智能节点" to "Cloudflare smart server", "智能节点" to "smart server",
    "南航" to "NUAA", "同济" to "Tongji", "广工" to "GDUT", "南大" to "NJU",
    "仅供参考" to "for reference only", "镜像" to "mirror",
    "备用站" to "Backup server", "洛杉矶" to "Los Angeles", "加利福尼亚" to "California", "美国" to "USA", "香港" to "Hong Kong",
    "日本" to "Japan", "新加坡" to "Singapore", "台湾" to "Taiwan", "美国" to "USA",
    "可访问" to "reachable", "不可访问" to "unreachable",
    "（点图标看详情）" to "(tap an icon for details)", "点图标看详情" to "tap an icon for details",
    "经代理" to "via proxy", "直连" to "direct",
    "检测中…" to "Checking…", "等待检测…" to "Waiting to check…", "获取中…" to "Fetching…",
    "未检测" to "not checked", "未知" to "unknown", "暂无" to "none yet",
    "请求失败" to "Request failed", "失败" to "failed",
    "出口在" to "Exit in ", "，被" to ", flagged by ", "标记" to " flags",
    "未见风险标记" to "no risk flags seen", "风险标记" to "risk flags",
    "机房 IP" to "datacenter IP", "机房" to "datacenter", "住宅" to "residential",
    "代理" to "proxy", "黑名单" to "blacklist", "风控" to "risk control",
    "解析器" to "resolvers", "运营商" to "ISP", "地区" to "region", "系统 DNS" to "System DNS", "风控标记" to "risk flags",
    "抽样一台" to "sample", "示例" to "sample",
    "泄露" to "leak", "泄漏" to "leak", "未见" to "no sign of ",
    "延迟" to "latency", "抖动" to "jitter", "下载" to "download", "上传" to "upload",
    " 台" to " resolvers", "台" to "", " 路" to " streams", "约" to "about ", "秒" to "s ",
    "，" to ", ", "。" to ". ", "：" to ": ", "（" to " (", "）" to ")",
    "算法：" to "Algorithm: ", "基础 0 分" to "base 0", "无加分项" to "no added points",
    "滥用标记" to "abuse flag", "来源：" to "Sources: ", "查询失败" to "query failed",
    "IPPure 未返回分数" to "IPPure returned no score",
    "IPPure 出口与上方公网 IP 不同，以 IPPure 出口为准" to "IPPure exit differs from the public IP above; IPPure exit wins",
    "类型未知" to "Type unknown", "地区未知" to "Region unknown",
    "只有代理出口/假 IP，未暴露" to "Only the proxy exit / a fake IP \u2014 not exposed",
    "只有proxy出口/假 IP, 未暴露" to "Only the proxy exit / a fake IP \u2014 not exposed",
    "无 ICE 候选（UDP 可能被拦）" to "No ICE candidates (UDP may be blocked)",
    "未开代理，无 ICE 候选" to "Proxy off, no ICE candidates",
    "ICE 候选：无" to "ICE candidates: none", "未暴露真实 IP" to "Real IP not exposed",
    "候选与代理出口不同，但不在国内" to "Candidates differ from the proxy exit, but are not domestic",
    "WebRTC 泄露（真实 IP " to "WebRTC leak (real IP ",
    "公网候选" to "Public candidate", "候选" to "Candidate",
    "解析器不属于真实运营商" to "Resolvers do not belong to your real ISP",
    "未见国内解析器" to "No domestic resolvers seen",
    "未开代理，已存真实运营商基线" to "Proxy off \u2014 real-ISP baseline saved",
    "未开代理，DNS 走国内属正常" to "Proxy off \u2014 domestic DNS is expected",
    "DNS 泄露（抽样解析器在国内）" to "DNS leak (sampled resolver is domestic)",
    "无法判定（抽样见国内解析器，复测失败）" to "Cannot tell (domestic resolver sampled, retest failed)",
    "无法判定（检测失败，看抽样一台）" to "Cannot tell (check failed, see sample resolver)",
    "无法判定（探测出错）" to "Cannot tell (probe error)",
    "本机无 IPv6" to "No local IPv6", "IPv6 被代理拦截" to "IPv6 blocked by proxy",
    "未开代理，IPv6 属自家网络" to "Proxy off \u2014 IPv6 is your own network",
    "IPv6 与代理出口同国" to "IPv6 in same country as proxy exit",
    "IPv6 泄露（出口不属代理：" to "IPv6 leak (exit not via proxy: ",
    "检测到解析器" to "Resolvers found", "抽样一台解析器" to "Sample resolver",
    "本机 IPv6" to "Local IPv6", "本机有 IPv6" to "Local IPv6 present",
    "公网 IPv6" to "Public IPv6", "IPv4 出口" to "IPv4 exit",
    "技术详情：" to "Technical details: ",
    "从当前出口请求 " to "Requesting from current exit: ", "从当前出口测三博主最新普通视频（PipePipe 提取端点真取流）中…" to "Fetching latest videos from current exit (PipePipe extraction)…",
    "从当前出口多路检测 Gemini（/app/根/AI Studio/接口）中…" to "Checking Gemini from current exit (/app, root, AI Studio, API)…",
    "放行" to "reachable", "封堵" to "blocked", "未判封堵" to "not judged blocked",
    "接口返回非预期" to "Unexpected API response", "未拿到搜索结果" to "No search results",
    "未拿到官方页面" to "Official page not fetched", "未拿到页面" to "Page not fetched",
    "人机/限流墙" to "Bot/rate-limit wall", "请求失败：" to "Request failed: ",
    "中国" to "China", "国内" to "domestic",
    "地区封堵" to "region block", "地区：" to "Region: ", "个：" to ": ", "或" to " or ", "返回为空" to "returned empty", "返回 JSON" to "returned JSON",
    "错误：" to "Error: ", "错误" to "error", "无（" to "no (", "有（" to "yes (",
    "未拿到" to "did not get", "查询中" to "checking", "来源" to "source",
    // v162 隐藏动态中文全排查：选站/探速/切站/错误/网站详情/泄露详情/地名反向还原
    "智能选站中（优先验上次好站" to "Selecting server (checking last good server first:",
    "智能选站中（并行探速" to "Selecting server (probing in parallel:",
    "智能选站中" to "Selecting server",
    "个上传站，约 4 秒选最快）…" to "upload servers, fastest in about 4s)…",
    "个下载站，约 4 秒选最快）…" to "download servers, fastest in about 4s)…",
    "本地估算风险分" to "local estimated risk score",
    "综合风险分" to "composite risk score",
    "本地估算" to "Local estimate",
    "估算" to "estimate",
    "探速失败" to " probe failed",
    "下载不可用/过慢，切" to "download unavailable/too slow, switching to ",
    "下载站不可用" to "download server unavailable",
    "上传站不可用" to "upload server unavailable",
    "站上传不可用/过慢，切下一备用站" to "upload unavailable/too slow, switching to next backup server",
    "切下一备用站" to "switching to next backup server",
    "切站重测" to "switching server and retesting",
    "重测" to "retest",
    "不可用" to "unavailable",
    "过慢" to "too slow",
    "选最快" to "fastest wins",
    "优先验上次好站" to "checking last good server first",
    "并行探速" to "probing in parallel",
    "探速" to "probing",
    "字节，疑似验证/拦截页" to "bytes, suspected verification/block page",
    "疑似验证/拦截页" to "suspected verification/block page",
    "拦截页" to "block page",
    "延迟测不通，换下一站" to "latency probe failed, trying next server",
    "测不通" to "unreachable",
    "换下一站" to "trying next server",
    "拿到" to "got",
    "空响应" to "empty response",
    "读到" to "read",
    "返回无 TXT" to "returned no TXT",
    "返回无 IP" to "returned no IP",
    "返回空解析器列表" to "returned an empty resolver list",
    "返回空" to "returned empty",
    "返回异常" to "returned an error",
    "返回不是公网 IPv6" to "returned a non-public IPv6",
    "返回非预期" to "unexpected response",
    "跳过" to "skipped",
    "源未命中" to "sources not flagged",
    "源命中" to "sources flagged",
    "响应无映射地址" to "response has no mapped address",
    "映射地址" to "mapped address",
    "查询超时" to "query timed out",
    "收集超时" to "collection timed out",
    "检测超时" to "check timed out",
    "超时" to "timed out",
    "响应太短" to "response too short",
    "响应非空" to "non-empty response",
    "上传站响应无效" to "upload server response invalid",
    "响应无效" to "invalid response",
    "无效" to "invalid",
    "接口可达(需密钥)" to "API reachable (key required)",
    "接口可达" to "API reachable",
    "官方接口可达" to "official API reachable",
    "接口" to "API",
    "可达" to "reachable",
    "需密钥" to "key required",
    "地区放行" to "region allowed",
    "地区不可用" to "region unavailable",
    "地区不支持" to "region not supported",
    "页面可达" to "page reachable",
    "播放器页面" to "player page",
    "官方页面可正常访问" to "official page accessible",
    "可正常访问" to "accessible",
    "搜索结果正常" to "search results normal",
    "搜索结果" to "search results",
    "非自制剧标题页可达（完整片库口径）" to "non-original title page reachable (full-catalog check)",
    "片库受限（非自制剧标题 404，仅自制/被封）" to "catalog restricted (non-original title 404; originals only / blocked)",
    "非自制剧" to "non-original",
    "标题页" to "title page",
    "片库" to "catalog",
    "会员专属" to "members only",
    "年龄限制" to "age-restricted",
    "跳登录" to "login redirect",
    "验证码封堵" to "captcha block",
    "机器人验证封堵" to "bot-verification block",
    "机器人验证" to "bot verification",
    "机器人" to "bot",
    "人机验证" to "human verification",
    "人机" to "bot check",
    "限流墙" to "rate-limit wall",
    "代理/VPN 被识别封堵" to "identified as proxy/VPN and blocked",
    "被识别" to "identified",
    "网络策略封堵" to "network-policy block",
    "网络策略" to "network policy",
    "多路均未拿到正向证据" to "no positive evidence from any route",
    "正向证据" to "positive evidence",
    "未取到最新普通视频（browse/RSS 均失败）" to "could not fetch latest regular videos (browse/RSS both failed)",
    "最新普通视频" to "latest regular videos",
    "普通视频" to "regular video",
    "三博主" to "three channels ",
    "全部客户端均明确" to "all clients clearly indicate ",
    "任一真取流成功" to "one real stream fetch succeeded",
    "真取流成功" to "real stream fetch succeeded",
    "真取流" to "real stream fetch",
    "证据不足" to "insufficient evidence",
    "不判封堵" to "not judged blocked",
    "单视频不可用" to "single video unavailable",
    "非普通视频跳过" to "skipped non-regular video",
    "候选均为单视频不可用/非普通视频" to "all candidates unavailable or non-regular",
    "格式(SABR/加密，无直连流)" to "format (SABR/encrypted, no direct stream)",
    "格式(直连流Range未验通)" to "format (direct stream Range not verified)",
    "已拿到格式但直连流未验通" to "got formats but direct stream not verified",
    "直连流" to "direct stream",
    "加密" to "encrypted",
    "未验通" to "not verified",
    "格式" to "format",
    "三个水枪手" to "San Ge Shui Qiang Shou",
    "王剑每日观察" to "Wang Jian Daily Watch",
    "徒步的骑手" to "Tu Bu De Qi Shou",
    "DNS 泄露（解析器属于真实运营商）" to "DNS leak (resolvers belong to your real ISP)",
    "属于真实运营商" to "belong to your real ISP",
    "真实运营商" to "real ISP",
    "台国内解析器，复测未再现" to "domestic resolvers, retest did not reproduce",
    "国内解析器" to "domestic resolvers",
    "复测未再现" to "retest did not reproduce",
    "复测" to "retest",
    "未再现" to "did not reappear",
    "抽样见" to "sampled",
    "解析器列表" to "resolver list",
    "展开解析器" to "expand resolvers",
    "手工 DNS 查询失败" to "manual DNS query failed",
    "手工查询" to "manual query",
    "手工" to "manual",
    "拿不到系统 DNS 服务器地址" to "could not get system DNS server address",
    "服务器地址" to "server address",
    "服务器" to "server",
    "地址" to "address",
    "未查到" to "not found",
    "不通" to "unreachable",
    "非 IPv4" to "not IPv4",
    "无结果" to "no result",
    "空解析器列表" to "empty resolver list",
    "列表" to "list",
    "IP 信息查询失败" to "IP info query failed",
    "IP 信息" to "IP info",
    "IP 类型" to "IP type",
    "IP 获取失败" to "failed to get IP",
    "获取失败" to "fetch failed",
    "信息" to "info",
    "属性查询失败" to "attribute query failed",
    "属性查询" to "attribute query",
    "属性" to "attribute",
    "公网出口" to "public exit",
    "公网 IP" to "public IP",
    "公网" to "public",
    "原生 STUN" to "native STUN",
    "原生" to "native",
    "技术详情" to "technical details",
    "提示：国内节点请关代理或确认该域名走直连再测（走美国出口访问国内镜像会被拦 403）。" to "Note: domestic servers — turn the proxy off or make sure this domain goes direct before testing (domestic mirrors block US exits with 403).",
    "国内节点" to "domestic servers",
    "请关代理" to "turn the proxy off",
    "域名" to "domain",
    "会被拦" to "will be blocked",
    "本机网卡（仅供参考）" to "Local NIC (reference only)",
    "本机网卡" to "local NIC",
    "网卡" to "NIC",
    "纯 IPv6 出口探测不通，已被代理拦截" to "pure IPv6 exit probe unreachable, blocked by proxy",
    "纯 IPv6 出口探测不通" to "pure IPv6 exit probe unreachable",
    "纯 IPv6" to "pure IPv6",
    "探测不通" to "probe unreachable",
    "探测" to "probe",
    "已被代理拦截" to "blocked by proxy",
    "拦截" to "blocked",
    "说明：App 内 WebRTC 与浏览器结果可能不同，浏览器需另测。" to "Note: in-app WebRTC results may differ from a browser; test in a browser separately.",
    "浏览器需另测" to "test in a browser separately",
    "浏览器" to "browser",
    "另测" to "test separately",
    "app重试" to "app retry",
    "重试" to "retry",
    "一般" to "Fair",
    "纯净" to "Clean",
    "高危" to "High risk",
    "警告" to "Warning",
    "基线" to "baseline",
    "有线" to "Wired",
    "移动数据" to "Mobile data",
    "移动网络" to "Mobile network",
    "中国移动" to "China Mobile",
    "中国电信" to "China Telecom",
    "中国联通" to "China Unicom",
    "电信" to "Telecom",
    "联通" to "Unicom",
    "移动" to "Mobile",
    "商用宽带" to "Business broadband",
    "商用" to "Business",
    "住宅（推断）" to "Residential (inferred)",
    "机房（推断）" to "Datacenter (inferred)",
    "推断" to "inferred",
    "国家未知" to "Country unknown",
    "国家" to "country",
    "暂无分数" to "No score yet",
    "分数" to "score",
    "风险值" to "risk value",
    "越低越好" to "lower is better",
    "上传 0 字节" to "uploaded 0 bytes",
    "下载 0 字节" to "downloaded 0 bytes",
    "字节" to "bytes",
    "上传站速度过慢" to "upload server too slow",
    "速度过慢" to "too slow",
    "上传站都探不通，改用" to "upload servers unreachable, using",
    "下载站都探不通" to "download servers unreachable",
    "都探不通" to "none reachable",
    "改用" to "using",
    "上传线路持续返回 HTTP 403/429，降路退避后仍不可用" to "upload keeps returning HTTP 403/429, still unavailable after reducing streams and backing off",
    "线路" to "connection",
    "持续返回" to "keeps returning",
    "降路退避" to "reducing streams and backing off",
    "已降路退避" to "streams reduced, backing off",
    "仍不可用" to "still unavailable",
    "已切备用" to "switched to backup",
    "备用" to "backup",
    "延迟样本太少" to "too few latency samples",
    "样本" to "samples",
    "太少" to "too few",
    "延迟请求连续失败" to "latency requests failed repeatedly",
    "延迟请求" to "latency request",
    "连续失败" to "failed repeatedly",
    "部分请求出错" to "some requests errored",
    "部分来源失败" to "some sources failed",
    "请求出错" to "request error",
    "部分" to "some",
    "未知错误" to "unknown error",
    "网络检测失败" to "network check failed",
    "检测失败" to "check failed",
    "服务检测" to "service check",
    "泄露检测" to "leak check",
    "开始检测" to "Start check",
    "重新检测" to "Check again",
    "无数据" to "no data",
    "无响应" to "no response",
    "无法判定" to "cannot tell",
    "无（纯 IPv6 接口不可达）" to "no (pure IPv6 API unreachable)",
    "接口不可达" to "API unreachable",
    "不可达" to "unreachable",
    "未知（DNSBL 未查到）" to "unknown (DNSBL not checked)",
    "未开代理，候选地址即自家网络" to "proxy off — candidate address is your own network",
    "未开代理" to "proxy off",
    "候选地址" to "candidate address",
    "自家网络" to "your own network",
    "本机网卡无全局 IPv6" to "local NIC has no global IPv6",
    "无全局" to "no global",
    "全局" to "global",
    "无从泄露" to "nothing to leak",
    "出口为 IPv6，IPPure 不给 IPv6 打分" to "exit is IPv6; IPPure does not score IPv6",
    "出口为" to "exit is",
    "打分" to "score",
    "正在取消" to "Cancelling",
    "正式测" to "formal test",
    "自适应并发" to "adaptive streams",
    "自适应" to "adaptive",
    "并发" to "concurrent streams",
    "测速完成 · 延迟较差" to "Test complete · poor latency",
    "延迟较差" to "poor latency",
    "较差" to "poor",
    "线程" to "thread",
    "维基百科" to "Wikipedia",
    "根" to "root",
    "（被 Cloudflare 人机验证拦，这个出口触发了验证，换个出口或稍后再试）" to "(blocked by Cloudflare human verification; this exit triggered it — switch exit or try later)",
    "这个出口触发了验证" to "this exit triggered verification",
    "换个出口" to "switch exit",
    "稍后再试" to "try later",
    "验证" to "verification",
    "Reed测速" to "Reed Speed Test",
    "展开" to "Expand",
    "收起" to "Collapse",
    "停止测速" to "Stop test",
    "准备就绪" to "Ready",
    "正在测延迟" to "Testing latency",
    "选节点" to "selecting server",
    "下载切" to "download switch",
    "节点" to "node",
    "页面" to "page",
    "官方" to "official",
    "检测" to "check",
    "站" to " server",
    "中…" to "…",
    "；" to "; ",
    "、" to ", ",
    "？" to "?",
    "上海" to "Shanghai",
    "不列颠哥伦比亚" to "British Columbia",
    "东京" to "Tokyo",
    "丹麦" to "Denmark",
    "乌克兰" to "Ukraine",
    "亚利桑那" to "Arizona",
    "京都" to "Kyoto",
    "伊利诺伊" to "Illinois",
    "伦敦" to "London",
    "佐治亚" to "Georgia",
    "佛罗里达" to "Florida",
    "俄亥俄" to "Ohio",
    "俄勒冈" to "Oregon",
    "俄罗斯" to "Russia",
    "保加利亚" to "Bulgaria",
    "克罗地亚" to "Croatia",
    "兵库" to "Hyogo",
    "内华达" to "Nevada",
    "冰岛" to "Iceland",
    "加拿大" to "Canada",
    "匈牙利" to "Hungary",
    "北京" to "Beijing",
    "北卡罗来纳" to "North Carolina",
    "北海道" to "Hokkaido",
    "北莱茵-威斯特法伦" to "North Rhine-Westphalia",
    "千叶" to "Chiba",
    "华盛顿州" to "Washington",
    "南京" to "Nanjing",
    "南卡罗来纳" to "South Carolina",
    "南非" to "South Africa",
    "卢森堡" to "Luxembourg",
    "印度" to "India",
    "印度尼西亚" to "Indonesia",
    "印第安纳" to "Indiana",
    "台北" to "Taipei",
    "名古屋" to "Nagoya",
    "土耳其" to "Turkey",
    "圣何塞" to "San Jose",
    "埼玉" to "Saitama",
    "墨西哥" to "Mexico",
    "夏威夷" to "Hawaii",
    "多伦多" to "Toronto",
    "大阪" to "Osaka",
    "奥地利" to "Austria",
    "威尔士" to "Wales",
    "威斯康星" to "Wisconsin",
    "安大略" to "Ontario",
    "宾夕法尼亚" to "Pennsylvania",
    "密歇根" to "Michigan",
    "密苏里" to "Missouri",
    "巴伐利亚" to "Bavaria",
    "巴西" to "Brazil",
    "巴黎" to "Paris",
    "希腊" to "Greece",
    "广州" to "Guangzhou",
    "弗吉尼亚" to "Virginia",
    "得克萨斯" to "Texas",
    "德国" to "Germany",
    "悉尼" to "Sydney",
    "意大利" to "Italy",
    "拉脱维亚" to "Latvia",
    "挪威" to "Norway",
    "捷克" to "Czechia",
    "斯洛伐克" to "Slovakia",
    "斯洛文尼亚" to "Slovenia",
    "新南威尔士" to "New South Wales",
    "新宿区" to "Shinjuku",
    "新泽西" to "New Jersey",
    "新西兰" to "New Zealand",
    "旧金山" to "San Francisco",
    "昆士兰" to "Queensland",
    "明尼苏达" to "Minnesota",
    "智利" to "Chile",
    "札幌" to "Sapporo",
    "横滨" to "Yokohama",
    "比利时" to "Belgium",
    "法兰克福" to "Frankfurt",
    "法国" to "France",
    "波兰" to "Poland",
    "泰国" to "Thailand",
    "涩谷区" to "Shibuya",
    "深圳" to "Shenzhen",
    "温哥华" to "Vancouver",
    "澳大利亚" to "Australia",
    "爱尔兰" to "Ireland",
    "爱沙尼亚" to "Estonia",
    "爱知" to "Aichi",
    "犹他" to "Utah",
    "瑞典" to "Sweden",
    "瑞士" to "Switzerland",
    "田纳西" to "Tennessee",
    "神奈川" to "Kanagawa",
    "神户" to "Kobe",
    "福冈" to "Fukuoka",
    "科罗拉多" to "Colorado",
    "立陶宛" to "Lithuania",
    "纽约" to "New York",
    "纽约州" to "New York",
    "维多利亚" to "Victoria",
    "罗马尼亚" to "Romania",
    "艾伯塔" to "Alberta",
    "芝加哥" to "Chicago",
    "芬兰" to "Finland",
    "苏格兰" to "Scotland",
    "英国" to "United Kingdom",
    "英格兰" to "England",
    "荷兰" to "Netherlands",
    "菲律宾" to "Philippines",
    "葡萄牙" to "Portugal",
    "西班牙" to "Spain",
    "西雅图" to "Seattle",
    "越南" to "Vietnam",
    "达拉斯" to "Dallas",
    "迈阿密" to "Miami",
    "阿姆斯特丹" to "Amsterdam",
    "阿拉斯加" to "Alaska",
    "阿根廷" to "Argentina",
    "阿联酋" to "UAE",
    "韩国" to "South Korea",
    "首尔" to "Seoul",
    "马来西亚" to "Malaysia",
    "马萨诸塞" to "Massachusetts",
    "马里兰" to "Maryland",
    "魁北克" to "Quebec",
    "黑森" to "Hesse",
).sortedByDescending { it.first.length }

fun L(s: String): String {
    if (!LangEn || s.isEmpty()) return s
    ENGINE_EXACT[s]?.let { return it }
    var out = s
    out = Regex("""ICE 候选 (\d+) 个""").replace(out) { m -> "${m.groupValues[1]} ICE candidates" }
    out = Regex("""第(\d+)次""").replace(out) { m -> "attempt ${m.groupValues[1]}" }
    out = Regex("""线程(\d+)""").replace(out) { m -> "thread ${m.groupValues[1]}" }
    for ((zh, en) in ENGINE_FRAG) if (out.contains(zh)) out = out.replace(zh, en)
    out = Regex("""(\d+)\s*台""").replace(out) { m -> "${m.groupValues[1]} resolvers" }
    out = Regex("""(\d+)\s*个""").replace(out) { m -> m.groupValues[1] }
    // v162 片段拼接后收空格：不留双空格/标点前空格
    out = out.replace(Regex(" {2,}"), " ").replace(" ,", ",").replace(" .", ".")
        .replace(" )", ")").replace("( ", "(").replace(" :", ":")
    return out
}
