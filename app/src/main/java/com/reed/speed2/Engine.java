package com.reed.speed2;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.SharedPreferences;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.DnsResolver;
import android.net.LinkProperties;
import android.os.Build;
import android.os.CancellationSignal;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.text.*;
import android.text.style.*;
import android.webkit.WebView;
import java.io.*;
import java.net.*;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;
import org.json.JSONArray;
import org.json.JSONObject;
public class Engine extends ContextWrapper {
    public interface Listener { void onUi(String key); void onDialog(String t,String m); }
    Listener listener;
    public Engine(Context base, Listener l) { super(base); listener=l;
        statusText=new BindText(this,"status"); modeText=new BindText(this,"mode"); phaseText=new BindText(this,"phase");
        downText=new BindText(this,"down"); upText=new BindText(this,"up"); pingText=new BindText(this,"ping"); jitterText=new BindText(this,"jitter");
        ipEyeBtn=new BindText(this,"status"); ipInfoText=new BindText(this,"ipinfo"); historyText=new BindText(this,"history");
        errorText=new BindText(this,"error"); leakDnsText=new BindText(this,"leak"); leakDnsList=new BindText(this,"leak");
        leakWebrtcText=new BindText(this,"leak"); leakIpv6Text=new BindText(this,"leak"); dnsListToggle=new BindText(this,"leak"); dnsListToggle.vis=View.GONE;
        leakBtn=new BindText(this,"buttons"); startBtn=new BindText(this,"buttons"); copyBtn=new BindText(this,"buttons"); ipCopyBtn=new BindText(this,"ipinfo");
        ipLocBig=new BindText(this,"ipinfo"); ipTypeBadge=new BindText(this,"ipinfo"); ipOrgRow=new BindText(this,"ipinfo");
        ipAsnRow=new BindText(this,"ipinfo"); ipRiskRow=new BindText(this,"ipinfo"); ipV6Row=new BindText(this,"ipinfo");
        ippureDetail=new BindText(this,"ipinfo"); ipResRow=new BindText(this,"ipinfo"); ipBcastRow=new BindText(this,"ipinfo"); ipEstimateRow=new BindText(this,"ipinfo");
        svcSummaryText=new BindText(this,"svc"); dnsVerdictText=new BindText(this,"leak"); rtcVerdictText=new BindText(this,"leak"); ipv6VerdictText=new BindText(this,"leak");
        for(int i=0;i<riskStatus.length;i++) riskStatus[i]=new BindText(this,"ipinfo");
        for(int i=0;i<svcStatus.length;i++){ svcStatus[i]=new BindText(this,"svc"); svcDetail[i]="等待检测…"; }
        ipHidden=getSharedPreferences("ui",MODE_PRIVATE).getBoolean("ip_hidden",true); // v79 默认遮蔽，猴子切换后记住
        singleThread=getSharedPreferences("ui",MODE_PRIVATE).getBoolean("single_thread",false); // v160 单线程开关记住选择
        // v63 泄露对比：代理开/关各存一份最近结果（状态+关键IP），重启后仍可对比
        SharedPreferences lc=getSharedPreferences("leak_compare",MODE_PRIVATE);
        String co=lc.getString("on",""); leakCompareOn=co==null?"":co;
        String cf=lc.getString("off",""); leakCompareOff=cf==null?"":cf;
    }
    void refreshCopyIcons(){ notifyUi("buttons"); }
    // v165 清除基线：文件与内存一起清，展开区立即不再显示旧对比基线（此前只清文件、重启前仍显旧值）
    void clearBaselines() {
        leakCompareOn = ""; leakCompareOff = "";
        for (String name : new String[]{"dns_baseline", "leak_compare", "station_cache"})
            getSharedPreferences(name, MODE_PRIVATE).edit().clear().apply();
        notifyUi("leak");
    }
    void notifyUi(String k){ ui.post(()->{ if(listener!=null) listener.onUi(k); }); }
    public void init(){ refreshNet(); refreshHistory(); fetchIp(); }
    public static class BindText { String text=""; int color=0; int vis=View.VISIBLE; boolean enabled=true; final Engine eng; final String key;
        BindText(Engine e,String k){eng=e;key=k;}
        void setText(CharSequence s){ text=s==null?"":s.toString(); eng.notifyUi(key); }
        String getText(){ return text; }
        void setTextColor(int c){ color=c; eng.notifyUi(key); }
        void setVisibility(int v){ vis=v; eng.notifyUi(key); }
        void setEnabled(boolean b){ enabled=b; eng.notifyUi(key); }
        void setContentDescription(CharSequence s){}
    }
    class GaugeStub { double speed=-1; boolean testing=false; volatile double mb=0;
        void setSpeed(double v){ speed=v; notifyUi("gauge"); }
        void setTesting(boolean t){ testing=t; notifyUi("gauge"); }
        void finish(){ notifyUi("gauge"); } }
    class ShieldStub { int state=0; void setState(int s){ state=s; notifyUi("leak"); } }
    class PurityStub { Integer score=null; String word=""; void setIppure(Integer s,String w){ score=s; word=w; notifyUi("ipinfo"); } }
    class HistoryStub { String data=""; void setData(String s){ data=s==null?"":s; notifyUi("history"); } }


    static class Node {
        final String name, shortName, latencyUrl, downloadUrl, uploadUrl;
        Node(String n, String s, String l, String d, String u) {
            name = n; shortName = s; latencyUrl = l; downloadUrl = d; uploadUrl = u;
        }
    }

    // 国内上传候选站（LibreSpeed 公开站 empty.php）：测前逐个短探速选最快的正式测。
    // 南航 2026-12-18 VM curl 实测 POST 200；同济路径出自 pace 项目源码
    // （dev.tongji.edu.cn/speedtest + /backend/empty.php）；南大 test 为校外公开站；
    // 广工路径出自其开源仓库 speedtest_worker.js（backend/empty.php）；
    // CERNET 为教育网官方站（pace 注明当前可能不可达，探不通自动跳过）。
    // 中科大 empty.php 实测回 500「not ustc」需网页验证，不纳入；浙大为校内站，不纳入。
    // VM 出口探其余站多超时（境外出口），不代表手机直连不通，以手机探速结果为准。
    static final String[][] DOMESTIC_UPLOAD_CANDIDATES = {
        {"南航", "https://speed.nuaa.edu.cn/backend/empty.php"},
        {"同济", "https://dev.tongji.edu.cn/speedtest/backend/empty.php"},
        {"南大", "https://test.nju.edu.cn/backend/empty.php"},
        {"广工", "https://speed.gdut.edu.cn/backend/empty.php"},
        {"CERNET", "https://speedtest.sec.edu.cn/backend/empty.php"},
    };
    static final String DOMESTIC_UPLOAD_URL = DOMESTIC_UPLOAD_CANDIDATES[0][1];

    // 代理备用站（并列两个）：洛杉矶 LibreSpeed 公开站 Clouvider + Sharktech，
    // 均为 librespeed.org 官方服务器列表在册（Clouvider id 54、Sharktech id 91）。
    // 开代理时 Cloudflare 测速站探不通（如 AT&T 家宽出口连 speed.cloudflare.com 超时），
    // 并行探两个备用站选延迟低的；上传持续不可用时按 Clouvider → Sharktech 顺序切。
    // Clouvider 2026-12-18 VM 出口 curl 实测 empty.php HEAD 200、garbage.php 下载通；
    // Sharktech 2026-12-19 VM 出口 curl 实测 backend/empty.php GET/POST 200、
    // backend/garbage.php?ckSize=4 回 4MiB。真实速度以手机出口实测为准。
    static final Node[] FALLBACK_NODES = {
        new Node("备用站 · 洛杉矶 Clouvider", "备用站（洛杉矶 Clouvider）",
            "https://la.speedtest.clouvider.net/backend/empty.php",
            "https://la.speedtest.clouvider.net/backend/garbage.php?ckSize=100",
            "https://la.speedtest.clouvider.net/backend/empty.php"),
        new Node("备用站 · 洛杉矶 Sharktech", "备用站（洛杉矶 Sharktech）",
            "https://laxspeed.sharktech.net/backend/empty.php",
            "https://laxspeed.sharktech.net/backend/garbage.php?ckSize=100",
            "https://laxspeed.sharktech.net/backend/empty.php"),
    };
    static final Node FALLBACK_NODE = FALLBACK_NODES[0];

    static boolean isFallback(Node node) {
        for (Node n : FALLBACK_NODES) if (node == n) return true;
        return false;
    }

    // 国内节点全部 https 大文件直下，不用 Range、不用 http（v1 阿里 http + Range 在手机上失败）
    static final Node[] NODES = {
        new Node("Cloudflare 智能节点", "Cloudflare",
            "https://speed.cloudflare.com/__down?bytes=0",
            "https://speed.cloudflare.com/__down?bytes=100000000",
            "https://speed.cloudflare.com/__up"),
        new Node("腾讯云镜像", "腾讯云",
            "https://mirrors.cloud.tencent.com/",
            "https://mirrors.cloud.tencent.com/debian-cd/current/amd64/iso-dvd/debian-12.7.0-amd64-DVD-1.iso",
            DOMESTIC_UPLOAD_URL),
        new Node("阿里云镜像", "阿里云",
            "https://mirrors.aliyun.com/",
            "https://mirrors.aliyun.com/pytorch-wheels/cu121/torch-2.3.0%2Bcu121-cp312-cp312-linux_x86_64.whl",
            DOMESTIC_UPLOAD_URL),
        new Node("清华 TUNA 镜像", "清华 TUNA",
            "https://mirrors.tuna.tsinghua.edu.cn/",
            "https://mirrors.tuna.tsinghua.edu.cn/ubuntu-releases/24.04/ubuntu-24.04.4-desktop-amd64.iso",
            DOMESTIC_UPLOAD_URL),
        new Node("华为云镜像", "华为云",
            "https://repo.huaweicloud.com/",
            "https://repo.huaweicloud.com/ubuntu-releases/24.04/ubuntu-24.04.4-desktop-amd64.iso",
            DOMESTIC_UPLOAD_URL),
        new Node("南京大学镜像", "南大镜像",
            "https://mirrors.nju.edu.cn/",
            "https://mirrors.nju.edu.cn/ubuntu-releases/24.04/ubuntu-24.04.4-desktop-amd64.iso",
            DOMESTIC_UPLOAD_URL),
    };

    // v20 时尚配色：深海军蓝底 + 青→靛蓝渐变主色（M3 tonal 分层，60/30/10）
    static final int BG = 0xFF0A0E17,               // surface 深海军蓝
            CARD = 0xFF141A2B,                      // surfaceContainer
            CARD_LOW = 0xFF101625,                  // surfaceContainerLow
            CARD_HIGH = 0xFF1E2740,                 // surfaceContainerHigh
            ON_SURFACE = 0xFFF2F5FF,                // onSurface
            MUTED = 0xFFA7B0C8,                     // onSurfaceVariant
            ACCENT = 0xFF67E8F9,                    // primary 青
            ON_PRIMARY = 0xFF062A33,                // onPrimary
            PRIMARY_CONTAINER = 0xFF1E2A5A,         // primaryContainer 靛蓝
            ON_PRIMARY_CONTAINER = 0xFFD6E4FF,      // onPrimaryContainer
            SECONDARY_CONTAINER = 0xFF232C47,       // secondaryContainer
            ON_SECONDARY_CONTAINER = 0xFFDCE6FF,    // onSecondaryContainer
            TERTIARY = 0xFFC4B5FD,                  // tertiary 紫罗兰
            OUTLINE_VARIANT = 0x0FFFFFFF,           // 极细低对比描边 rgba(255,255,255,0.06)
            GREEN = 0xFF81C784,                     // 语义：安全/纯净/低延迟
            AMBER = 0xFFFFCA28,                     // 语义：提醒/一般/延迟偏高
            RED = 0xFFFF8A80,                       // 语义：风险/泄露
            TRACK = 0xFF232B45,                     // 仪表/圆环轨道
            ERROR_CONTAINER = 0xFF93000A,           // errorContainer
            ON_ERROR_CONTAINER = 0xFFFFDAD6,        // onErrorContainer
            GRAD_A = 0xFF67B7C4,                    // 主渐变起 低饱和青（v22 降饱和，不荧光）
            GRAD_B = 0xFF8B94C4,                    // 主渐变止 低饱和靛蓝
            ON_GRAD = 0xFF07131F,                   // 渐变上深色字
            PILL_A = 0xFF155E75,                    // 提示 pill 渐变起 深青
            PILL_B = 0xFF3730A3,                    // 提示 pill 渐变止 靛
            ON_PILL = 0xFFE6F4FF;                   // pill 上浅色字

    final Handler ui = new Handler(Looper.getMainLooper());
    GaugeStub gauge = new GaugeStub();
    BindText statusText, modeText, phaseText, downText, upText, pingText, jitterText;
    String netLabel = "检测中…", ipLabel = "获取中…", ipSource = "";
    boolean ipHidden = false;
    public volatile boolean singleThread = false; // v160 单线程模式：下载/上传各 1 路（设置开关，默认关=动态多路）
    volatile int lastDownLanes = 0, lastUpLanes = 0; // v166 本次正式测实际峰值路数，进结果详情/历史，胶囊不带数字
    BindText ipEyeBtn;
    boolean speedDone = false, leakDone = false;
    BindText ipInfoText;
    volatile String ipRawDetail = ""; // v86 原始数据行不占详情界面，只进复制报告
    volatile String ipInfoSummary = "";
    volatile boolean ipInfoRunning = false;
    BindText historyText, errorText;
    HistoryStub historyChart = new HistoryStub();
    BindText leakDnsText, leakDnsList, leakWebrtcText, leakIpv6Text;
    BindText dnsListToggle;
    WebView rtcWebView;
    volatile CountDownLatch rtcLatch;
    volatile String rtcResultJson;
    BindText leakBtn;
    // v8 视觉化控件
    BindText[] tabViews = new BindText[3];
    Object pager;
    int pageWidth = 0;
    PurityStub purityRing = new PurityStub();
    BindText ipLocBig, ipTypeBadge, ipOrgRow, ipAsnRow, ipRiskRow, ipV6Row;
    BindText ippureDetail, ipResRow, ipBcastRow, ipEstimateRow;
    BindText[] riskStatus = new BindText[6];
    public volatile int dnsblHits = -1, dnsblAnsweredCount = 0; // v159 黑名单数量口径（命中/已答源数）
    // 服务检测（v103 共 16 项，4×4 补满 Instagram/Reddit）：真实接口真测，YouTube 拆官方/PipePipe，图标打包本地
    static final String[][] SERVICES = {
        {"ChatGPT", "https://api.openai.com/v1/models", "svc_chatgpt"},
        {"Claude", "https://api.anthropic.com/v1/models", "svc_claude"},
        {"Gemini", "https://gemini.google.com/app", "svc_gemini"},
        {"Netflix", "https://www.netflix.com/title/81280792", "svc_netflix"},
        {"YouTube", "https://www.youtube.com/", "svc_youtube"},
        {"PipePipe", "https://www.youtube.com/youtubei/v1/player", "svc_pipepipe"},
        {"Spotify", "https://open.spotify.com/", "svc_spotify"},
        {"Prime Video", "https://www.primevideo.com/", "svc_prime"},
        {"TikTok", "https://www.tiktok.com/", "svc_tiktok"},
        {"Google", "https://www.google.com/search?q=test&hl=en", "svc_google"},
        {"Wikipedia", "https://en.wikipedia.org/", "svc_wikipedia"},
        {"Steam", "https://api.steampowered.com/ISteamWebAPIUtil/GetServerInfo/v1/", "svc_steam"},
        {"X", "https://api.x.com/2/users/by/username/x", "svc_x"},
        {"Telegram", "https://api.telegram.org/bot123/getMe", "svc_telegram"},
        {"Instagram", "https://www.instagram.com/", "svc_instagram"},
        {"Reddit", "https://www.reddit.com/", "svc_reddit"},
    };
    BindText[] svcStatus = new BindText[SERVICES.length];
    String[] svcDetail = new String[SERVICES.length];
    BindText svcSummaryText;
    volatile String googleSummary = "";
    volatile int googleGen = 0;
    ShieldStub dnsShield=new ShieldStub(), rtcShield=new ShieldStub(), ipv6Shield=new ShieldStub();
    BindText dnsVerdictText, rtcVerdictText, ipv6VerdictText;
    volatile String publicIpv6 = null;
    volatile boolean ipv6RowRunning = false;
    volatile boolean leakRunning = false;
    volatile String leakCompareOn = "", leakCompareOff = ""; // v63 对比数据 JSON
    volatile String publicCountryCode = null;
    volatile String leakSummary = "";
    BindText startBtn, copyBtn, ipCopyBtn;
    volatile boolean running = false;
    volatile boolean cancelled = false;
    final ConcurrentLinkedQueue<HttpURLConnection> activeConns = new ConcurrentLinkedQueue<>();
    String lastResult = "";
    String publicIp = null;

    void setStartRunning(boolean isRunning) {
        startBtn.setText(isRunning ? "测速中… · 取消" : speedDone ? "重新测速" : "开始测速");
        notifyUi("buttons");
    }

    // 泄露按钮状态闭环：开始检测 → 检测中… → 重新检测
    void setLeakRunning(boolean isRunning) {
        leakBtn.setText(isRunning ? "检测中…" : leakDone ? "重新检测" : "开始检测");
        leakBtn.setEnabled(!isRunning);
        notifyUi("buttons");
    }

    // v62 与 UI latencyGrade/jitterGrade 同阈值，颜色随等级：延迟 <150 良好、150–300 偏高、>300 较差；抖动 <15 良好、15–30 偏高、>30 较差
    int latencyColor(double ms) { return ms < 150 ? GREEN : ms <= 300 ? AMBER : RED; }
    int jitterColor(double ms) { return ms < 15 ? GREEN : ms <= 30 ? AMBER : RED; }

    void updateStatus() { notifyUi("status"); }

    void showInfo(String title, String msg) { if (listener!=null) listener.onDialog(title,msg); }
    void setRisk(int idx, Boolean bad) {
        ui.post(() -> {
            if (bad == null) {
                riskStatus[idx].setText("？ 未知");
                riskStatus[idx].setTextColor(MUTED);
            } else if (bad) {
                riskStatus[idx].setText("✗ 有");
                riskStatus[idx].setTextColor(RED);
            } else {
                riskStatus[idx].setText("✓ 无");
                riskStatus[idx].setTextColor(GREEN);
            }
        });
    }

    // 服务检测格子：官方图标 + 名称 + 状态，点开看详情
    void setGoogle(int idx, int state, String detail) {
        svcDetail[idx] = detail;
        ui.post(() -> {
            if (state == 1) {
                svcStatus[idx].setText("✓ 可访问");
                svcStatus[idx].setTextColor(GREEN);
            } else if (state == 2) {
                svcStatus[idx].setText("✗ 不可访问");
                svcStatus[idx].setTextColor(RED);
            } else if (state == -1) {
                svcStatus[idx].setText("… 检测中");
                svcStatus[idx].setTextColor(AMBER);
            } else {
                svcStatus[idx].setText("？ 未知");
                svcStatus[idx].setTextColor(MUTED);
            }
        });
    }

    static class Probe {
        int code = -1;
        String finalUrl = "";
        String body = "";
        long ms = 0;
        String error = null;
    }

    // 真发请求探活：浏览器 UA，手动跟重定向（看清落点是不是 /sorry），正文只读前 96KB 判标记
    Probe probeGoogle(String url) {
        Probe pr = new Probe();
        long t0 = System.currentTimeMillis();
        String cur = url;
        try {
            for (int hop = 0; hop < 6; hop++) {
                HttpURLConnection c = (HttpURLConnection) new URL(cur).openConnection();
                c.setConnectTimeout(8000);
                c.setReadTimeout(8000);
                c.setInstanceFollowRedirects(false);
                c.setRequestProperty("User-Agent", cur.contains("netflix.com")
                        ? "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                          + "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
                        : "Mozilla/5.0 (Linux; Android 14; Pixel 7 Pro) AppleWebKit/537.36 "
                          + "(KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36");
                c.setRequestProperty("Accept", "text/html,application/xhtml+xml,*/*;q=0.8");
                c.setRequestProperty("Accept-Language", "en-US,en;q=0.9");
                c.setRequestProperty("Accept-Encoding", "identity");
                c.setUseCaches(false);
                activeConns.add(c);
                try {
                    pr.code = c.getResponseCode();
                    pr.finalUrl = cur;
                    String loc = c.getHeaderField("Location");
                    if (pr.code >= 300 && pr.code < 400 && loc != null && !loc.isEmpty()) {
                        cur = new URL(new URL(cur), loc).toString();
                        continue;
                    }
                    InputStream in = pr.code >= 400 ? c.getErrorStream() : c.getInputStream();
                    if (in != null) {
                        ByteArrayOutputStream bos = new ByteArrayOutputStream();
                        byte[] buf = new byte[8192];
                        int n;
                        while (bos.size() < 96 * 1024 && (n = in.read(buf)) > 0)
                            bos.write(buf, 0, Math.min(n, 96 * 1024 - bos.size()));
                        in.close();
                        pr.body = new String(bos.toByteArray(), "UTF-8");
                    }
                    break;
                } finally {
                    activeConns.remove(c);
                    c.disconnect();
                }
            }
        } catch (Exception e) {
            pr.error = e.getClass().getSimpleName() + ": " + e.getMessage();
        }
        pr.ms = System.currentTimeMillis() - t0;
        return pr;
    }

    static String probeMeta(Probe pr) {
        String hostPath = pr.finalUrl;
        try {
            URL u = new URL(pr.finalUrl);
            hostPath = u.getHost() + u.getPath();
        } catch (Exception ignored) {}
        return "HTTP " + pr.code + " · " + hostPath + " · " + pr.ms + "ms";
    }

    // 返回 {state, detail, summaryWord}；v38 全项审计口径：只认明确地区/机器人/
    // 代理标记判封堵，403/429 人机墙一律未知（误判教训），放行须有正向证据
    String[] classifyGoogle(int idx, Probe pr) {
        if (pr.error != null) return new String[]{"0", "请求失败：" + pr.error, "未知"};
        String body = pr.body.toLowerCase(Locale.US);
        String meta = probeMeta(pr);
        String name = SERVICES[idx][0];
        boolean regionBlock = body.contains("not available in your country")
                || body.contains("not available in your region")
                || body.contains("unavailable in your country")
                || body.contains("unsupported country") || body.contains("unsupported region")
                || body.contains("not supported in your country")
                || body.contains("isn't currently supported in your country");
        if (name.equals("ChatGPT")) {
            if (body.contains("country, region, or territory not supported")
                    || body.contains("not available in your country") || regionBlock)
                return new String[]{"2", "地区不支持（OpenAI 接口）· " + meta, "封堵"};
            if (pr.code == 401 || pr.code == 200)
                return new String[]{"1", "OpenAI 接口可达（401 需密钥=地区放行）· " + meta, "放行"};
            return new String[]{"0", "接口返回非预期，未判封堵 · " + meta, "未知"};
        }
        if (name.equals("Claude")) {
            if (regionBlock) return new String[]{"2", "地区不可用 · " + meta, "封堵"};
            if (pr.code == 401 || pr.code == 200)
                return new String[]{"1", "Anthropic 接口可达（401 需密钥=地区放行）· " + meta, "放行"};
            return new String[]{"0", "接口返回非预期，未判封堵 · " + meta, "未知"};
        }
        if (name.equals("Google")) {
            if (pr.finalUrl.contains("/sorry/") || body.contains("unusual traffic")
                    || body.contains("our systems have detected"))
                return new String[]{"2", "验证码封堵（/sorry）· " + meta, "封堵"};
            if (pr.code == 200 && body.contains("google search"))
                return new String[]{"1", "搜索结果正常 · " + meta, "放行"};
            return new String[]{"0", "未拿到搜索结果，未判封堵 · " + meta, "未知"};
        }
        if (name.equals("YouTube")) {
            if (body.contains("not a bot") || body.contains("sign in to confirm"))
                return new String[]{"2", "机器人验证封堵 · " + meta, "封堵"};
            if (pr.code == 200 && (body.contains("ytinitialdata") || body.contains("youtube")))
                return new String[]{"1", "官方页面可正常访问 · " + meta, "放行"};
            return new String[]{"0", "未拿到官方页面，未判封堵 · " + meta, "未知"};
        }
        if (name.equals("Netflix")) {
            if (body.contains("unblocker or proxy") || body.contains("using a proxy")
                    || body.contains("vpn or proxy"))
                return new String[]{"2", "代理/VPN 被识别封堵 · " + meta, "封堵"};
            if (pr.code == 404)
                return new String[]{"2", "片库受限（非自制剧标题 404，仅自制/被封）· " + meta, "封堵"};
            if (pr.code == 200 && body.contains("netflix"))
                return new String[]{"1", "非自制剧标题页可达（完整片库口径）· " + meta, "放行"};
            return new String[]{"0", "标题页返回非预期，未判封堵 · " + meta, "未知"};
        }
        if (name.equals("Gemini")) {
            if (body.contains("gemini isn't available") || regionBlock)
                return new String[]{"2", "地区不可用 · " + meta, "封堵"};
            if (pr.finalUrl.contains("accounts.google.com") || (pr.code == 200 && body.contains("gemini")))
                return new String[]{"1", "Gemini 页面可达 · " + meta, "放行"};
            return new String[]{"0", "未拿到 Gemini 页面，未判封堵 · " + meta, "未知"};
        }
        if (name.equals("Spotify")) {
            if (body.contains("spotify is currently not available") || regionBlock)
                return new String[]{"2", "地区不可用 · " + meta, "封堵"};
            if (pr.code == 200 && body.contains("spotify"))
                return new String[]{"1", "播放器页面可达 · " + meta, "放行"};
            return new String[]{"0", "人机/限流墙，未判封堵 · " + meta, "未知"};
        }
        if (name.equals("Prime Video")) {
            if (body.contains("not available in your location")
                    || body.contains("prime video is not available") || regionBlock)
                return new String[]{"2", "地区不可用 · " + meta, "封堵"};
            if (pr.code == 200)
                return new String[]{"1", "Prime Video 页面可达 · " + meta, "放行"};
            return new String[]{"0", "人机/限流墙，未判封堵 · " + meta, "未知"};
        }
        if (name.equals("TikTok")) {
            if (body.contains("tiktok is not available") || regionBlock)
                return new String[]{"2", "地区不可用 · " + meta, "封堵"};
            if (pr.code == 200 && body.contains("tiktok"))
                return new String[]{"1", "可正常访问 · " + meta, "放行"};
            return new String[]{"0", "人机/限流墙，未判封堵 · " + meta, "未知"};
        }
        if (name.equals("Wikipedia")) {
            if (pr.code == 200 && body.contains("wikipedia"))
                return new String[]{"1", "维基百科可达 · " + meta, "放行"};
            return new String[]{"0", "未拿到页面，未判封堵 · " + meta, "未知"};
        }
        if (name.equals("X")) {
            if (regionBlock) return new String[]{"2", "地区不可用 · " + meta, "封堵"};
            if (pr.code == 401 || pr.code == 200)
                return new String[]{"1", "X 官方接口可达（401 需密钥=地区放行）· " + meta, "放行"};
            return new String[]{"0", "接口返回非预期，未判封堵 · " + meta, "未知"};
        }
        if (name.equals("Telegram")) {
            if (regionBlock) return new String[]{"2", "地区不可用 · " + meta, "封堵"};
            if (body.contains("\"ok\":false") || body.contains("\"ok\": false")
                    || pr.code == 200)
                return new String[]{"1", "Telegram Bot API 可达（返回 JSON）· " + meta, "放行"};
            return new String[]{"0", "接口返回非预期，未判封堵 · " + meta, "未知"};
        }
        if (name.equals("Steam")) {
            if (pr.code == 200 && body.contains("servertime"))
                return new String[]{"1", "Steam 接口可达 · " + meta, "放行"};
            return new String[]{"0", "接口返回非预期，未判封堵 · " + meta, "未知"};
        }
        if (name.equals("Instagram")) {
            if (regionBlock) return new String[]{"2", "地区不可用 · " + meta, "封堵"};
            if (pr.code == 200 && body.contains("instagram"))
                return new String[]{"1", "Instagram 页面可达 · " + meta, "放行"};
            return new String[]{"0", "人机/限流墙，未判封堵 · " + meta, "未知"};
        }
        if (name.equals("Reddit")) {
            if (body.contains("blocked by network policy") || body.contains("whoa there, pardner"))
                return new String[]{"2", "Reddit 网络策略封堵 · " + meta, "封堵"};
            if (pr.code == 200 && body.contains("reddit"))
                return new String[]{"1", "Reddit 页面可达 · " + meta, "放行"};
            return new String[]{"0", "人机/限流墙，未判封堵 · " + meta, "未知"};
        }
        return new String[]{"0", meta, "未知"};
    }


    // PipePipe 播放级检测（新版 v37，三博主最新普通视频）：
    // 频道 ID 2026-12-20 由 youtube.com/@handle 页面 externalId 核实，并以
    // feeds/videos.xml?channel_id= RSS 复核频道名/最新条目。运行时先用
    // Innertube browse 的频道「视频」页取最新普通上传（避开直播/Shorts 页），
    // browse 失败才回退 RSS 候选并靠 player 的 videoDetails 再验普通视频。
    // 客户端对齐 PipePipe 现行提取端点：VisionOS（未登录默认）/TVHTML5
    // Samsung/MWEB(SABR)，Android 作 PipePipe 的 Reel 回退类兜底。任一博主
    // 拿到直连格式且流地址 Range 小请求成功=放行；三博主全部客户端都给出
    // 明确机器人/地区证据才封堵；拿到 SABR/加密格式但直连流未验、网络失败、
    // 会员/年龄/单视频不可用等证据不足一律未知，避免旧版固定视频误判封堵。
    static final String[][] PP_CHANNELS = {
        {"三个水枪手", "UCayZLdYtL3aknSWPLKTZgHA"},
        {"王剑每日观察", "UC8UCbiPrm2zN9nZHKdTevZA"},
        {"徒步的骑手", "UCETfu038u78m_aOzpZ8EIcQ"},
    };
    // name, version, clientId, UA, context extra JSON, endpoint host path
    static final String[][] PP_CLIENTS = {
        {"VISIONOS", "1.02", "101",
         "com.google.visionos.youtube/1.02(RealityDevice14,1; U; CPU visionOS 25_6_0 like Mac OS X; US)",
         "\"clientScreen\":\"WATCH\",\"platform\":\"MOBILE\",\"deviceMake\":\"Apple\","
         + "\"deviceModel\":\"RealityDevice14,1\",\"osName\":\"visionOS\","
         + "\"osVersion\":\"25.6.0.23O471\",\"utcOffsetMinutes\":0",
         "https://youtubei.googleapis.com/youtubei/v1/player?prettyPrint=false"},
        {"TVHTML5", "5.20260707", "7",
         "Mozilla/5.0 (SMART-TV; Linux; Tizen 2.4.0) AppleWebKit/538.1 "
         + "(KHTML, like Gecko) Version/2.4.0 TV Safari/538.1",
         "\"deviceMake\":\"Samsung\",\"deviceModel\":\"UKS9800\",\"osName\":\"Tizen\","
         + "\"osVersion\":\"2.4.0\",\"utcOffsetMinutes\":0,\"timeZone\":\"UTC\"",
         "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"},
        {"MWEB", "2.20260708.05.00", "2",
         "Mozilla/5.0 (iPad; CPU OS 16_7_10 like Mac OS X) AppleWebKit/605.1.15 "
         + "(KHTML, like Gecko) Version/16.6 Mobile/15E148 Safari/604.1,gzip(gfe)",
         "\"utcOffsetMinutes\":0,\"timeZone\":\"UTC\"",
         "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"},
        {"ANDROID", "21.03.36", "3",
         "com.google.android.youtube/21.03.36 (Linux; U; Android 15; US) gzip",
         "\"clientScreen\":\"WATCH\",\"platform\":\"MOBILE\",\"osName\":\"Android\","
         + "\"osVersion\":\"16\",\"androidSdkVersion\":36,\"utcOffsetMinutes\":0",
         "https://www.youtube.com/youtubei/v1/player?prettyPrint=false"},
    };

    static class PpOutcome {
        int state = 0;              // 1 放行 / 2 明确封堵 / 0 未知
        String detail = "";
        boolean positiveFormats = false;
    }

    static volatile String ppVisitorData = null;
    static volatile long ppVisitorAt = 0;

    String ppReadBody(HttpURLConnection c, int code, int maxBytes) throws Exception {
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        if (in == null) return "";
        ByteArrayOutputStream bos = new ByteArrayOutputStream();
        byte[] buf = new byte[16384];
        int n;
        while (bos.size() < maxBytes && (n = in.read(buf)) > 0)
            bos.write(buf, 0, Math.min(n, maxBytes - bos.size()));
        in.close();
        return new String(bos.toByteArray(), "UTF-8");
    }

    JSONObject ppPostJson(String url, JSONObject payload, String ua,
                          String clientId, String clientVersion) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(7000);
        c.setReadTimeout(10000);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("User-Agent", ua);
        c.setRequestProperty("Accept-Language", "en-US,en;q=0.9");
        c.setRequestProperty("Accept-Encoding", "identity");
        c.setRequestProperty("X-Goog-Api-Format-Version", "2");
        if (clientId != null) c.setRequestProperty("X-YouTube-Client-Name", clientId);
        if (clientVersion != null)
            c.setRequestProperty("X-Youtube-Client-Version", clientVersion);
        c.setUseCaches(false);
        activeConns.add(c);
        try {
            OutputStream os = c.getOutputStream();
            os.write(payload.toString().getBytes("UTF-8"));
            os.close();
            int code = c.getResponseCode();
            String body = ppReadBody(c, code, 2 * 1024 * 1024);
            if (body.isEmpty()) throw new IOException("HTTP " + code + " 空响应");
            JSONObject root = new JSONObject(body);
            root.put("_httpCode", code);
            return root;
        } finally {
            activeConns.remove(c);
            c.disconnect();
        }
    }

    JSONObject ppClientContext(String[] cl) throws Exception {
        JSONObject client = new JSONObject();
        client.put("clientName", cl[0]);
        client.put("clientVersion", cl[1]);
        client.put("hl", "en");
        client.put("gl", "US");
        JSONObject extra = new JSONObject("{" + cl[4] + "}");
        Iterator<String> keys = extra.keys();
        while (keys.hasNext()) {
            String k = keys.next();
            client.put(k, extra.get(k));
        }
        if (cl[0].equals("MWEB") || cl[0].equals("TVHTML5"))
            client.put("userAgent", cl[3]);
        JSONObject context = new JSONObject();
        context.put("client", client);
        JSONObject request = new JSONObject();
        request.put("internalExperimentFlags", new JSONArray());
        request.put("useSsl", true);
        context.put("request", request);
        JSONObject user = new JSONObject();
        user.put("lockedSafetyMode", false);
        context.put("user", user);
        return context;
    }

    String ppVisitorData() {
        long now = System.currentTimeMillis();
        if (ppVisitorData != null && now - ppVisitorAt < 10 * 60 * 1000)
            return ppVisitorData;
        synchronized (Engine.class) {
            now = System.currentTimeMillis();
            if (ppVisitorData != null && now - ppVisitorAt < 10 * 60 * 1000)
                return ppVisitorData;
            try {
                String[] cl = PP_CLIENTS[0];
                JSONObject payload = new JSONObject();
                payload.put("context", ppClientContext(cl));
                JSONObject root = ppPostJson(
                        "https://youtubei.googleapis.com/youtubei/v1/visitor_id?prettyPrint=false",
                        payload, cl[3], cl[2], cl[1]);
                String vd = root.optJSONObject("responseContext") == null ? ""
                        : root.optJSONObject("responseContext").optString("visitorData", "");
                if (!vd.isEmpty()) {
                    ppVisitorData = vd;
                    ppVisitorAt = now;
                }
            } catch (Exception ignored) {}
            return ppVisitorData;
        }
    }

    static String ppCpn() {
        String chars = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_";
        StringBuilder sb = new StringBuilder();
        java.util.Random r = new java.util.Random();
        for (int i = 0; i < 16; i++) sb.append(chars.charAt(r.nextInt(chars.length())));
        return sb.toString();
    }

    static int ppDurationSec(String text) {
        if (text == null) return -1;
        String[] p = text.trim().split(":");
        if (p.length < 2 || p.length > 3) return -1;
        try {
            int sec = 0;
            for (String s : p) sec = sec * 60 + Integer.parseInt(s);
            return sec;
        } catch (Exception e) { return -1; }
    }

    static String ppFindBadge(Object node) {
        if (node instanceof JSONObject) {
            JSONObject o = (JSONObject) node;
            JSONObject badge = o.optJSONObject("thumbnailBadgeViewModel");
            if (badge != null && badge.has("text")) return badge.optString("text", "");
            Iterator<String> keys = o.keys();
            while (keys.hasNext()) {
                String v = ppFindBadge(o.opt(keys.next()));
                if (v != null) return v;
            }
        } else if (node instanceof JSONArray) {
            JSONArray a = (JSONArray) node;
            for (int i = 0; i < a.length(); i++) {
                String v = ppFindBadge(a.opt(i));
                if (v != null) return v;
            }
        }
        return null;
    }

    static String ppLockupTitle(JSONObject lockup) {
        try {
            return lockup.getJSONObject("metadata")
                    .getJSONObject("lockupMetadataViewModel")
                    .getJSONObject("title").optString("content", "");
        } catch (Exception e) { return ""; }
    }

    static void ppCollectLockups(Object node, List<String[]> out) {
        if (out.size() >= 3) return;
        if (node instanceof JSONObject) {
            JSONObject o = (JSONObject) node;
            JSONObject lockup = o.optJSONObject("lockupViewModel");
            if (lockup != null) {
                String id = lockup.optString("contentId", "");
                String type = lockup.optString("contentType", "");
                String title = ppLockupTitle(lockup);
                String low = (title + " " + lockup.toString()).toLowerCase(Locale.US);
                int dur = ppDurationSec(ppFindBadge(lockup));
                // 视频页本身避开直播/Shorts 页；再要求时长>3分钟，排除 Shorts/直播徽章，
                // 标题或徽章带会员/年龄标记的跳过。trusted=1 表示已确认普通视频。
                if (id.matches("[A-Za-z0-9_-]{11}")
                        && type.equals("LOCKUP_CONTENT_TYPE_VIDEO") && dur > 180
                        && !low.contains("#short") && !low.contains("members only")
                        && !low.contains("members-only") && !low.contains("会员专属")
                        && !low.contains("age-restricted") && !low.contains("年龄限制")) {
                    boolean dup = false;
                    for (String[] x : out) if (x[0].equals(id)) dup = true;
                    if (!dup) out.add(new String[]{id, title, "1"});
                }
                return;
            }
            Iterator<String> keys = o.keys();
            while (keys.hasNext() && out.size() < 3) ppCollectLockups(o.opt(keys.next()), out);
        } else if (node instanceof JSONArray) {
            JSONArray a = (JSONArray) node;
            for (int i = 0; i < a.length() && out.size() < 3; i++)
                ppCollectLockups(a.opt(i), out);
        }
    }

    List<String[]> ppLatestOrdinary(String channelId) {
        List<String[]> out = new ArrayList<>();
        try {
            JSONObject client = new JSONObject();
            client.put("clientName", "WEB");
            client.put("clientVersion", "2.20250122.04.00");
            client.put("hl", "en");
            client.put("gl", "US");
            JSONObject context = new JSONObject();
            context.put("client", client);
            JSONObject payload = new JSONObject();
            payload.put("context", context);
            payload.put("browseId", channelId);
            payload.put("params", "EgZ2aWRlb3PyBgQKAjoA"); // 频道「视频」页
            JSONObject root = ppPostJson(
                    "https://www.youtube.com/youtubei/v1/browse?prettyPrint=false",
                    payload,
                    "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 "
                    + "(KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36",
                    "1", "2.20250122.04.00");
            ppCollectLockups(root, out);
            if (!out.isEmpty()) return out;
        } catch (Exception ignored) {}
        // browse 失败回退官方 RSS；RSS 含直播回放/Shorts，只作候选，
        // trusted=0，后面必须由 videoDetails 验明普通视频才计封堵证据。
        try {
            String url = "https://www.youtube.com/feeds/videos.xml?channel_id=" + channelId;
            HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(7000);
            c.setReadTimeout(10000);
            c.setRequestProperty("User-Agent", "Mozilla/5.0");
            c.setRequestProperty("Accept-Encoding", "identity");
            c.setUseCaches(false);
            activeConns.add(c);
            try {
                int code = c.getResponseCode();
                String body = ppReadBody(c, code, 512 * 1024);
                java.util.regex.Matcher m = java.util.regex.Pattern.compile(
                        "<yt:videoId>([A-Za-z0-9_-]{11})</yt:videoId>\\s*"
                        + "<yt:channelId>[^<]+</yt:channelId>\\s*<title>([^<]*)</title>")
                        .matcher(body);
                while (m.find() && out.size() < 5) {
                    String title = m.group(2).replace("&amp;", "&")
                            .replace("&quot;", "\"").replace("&#39;", "'");
                    if (!title.toLowerCase(Locale.US).contains("#short"))
                        out.add(new String[]{m.group(1), title, "0"});
                }
            } finally {
                activeConns.remove(c);
                c.disconnect();
            }
        } catch (Exception ignored) {}
        return out;
    }

    // 对直连流地址做 64KB Range 小请求；成功返回说明，失败返回 null。
    String ppRangeCheck(String streamUrl, String ua) {
        String url = streamUrl;
        if (!url.contains("range="))
            url += (url.contains("?") ? "&" : "?") + "range=0-65535";
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(url).openConnection();
            c.setConnectTimeout(7000);
            c.setReadTimeout(10000);
            c.setRequestProperty("User-Agent", ua);
            c.setRequestProperty("Range", "bytes=0-65535");
            c.setRequestProperty("Accept-Encoding", "identity");
            c.setUseCaches(false);
            activeConns.add(c);
            int code = c.getResponseCode();
            if (code != 200 && code != 206) return null;
            InputStream in = c.getInputStream();
            byte[] buf = new byte[8192];
            int total = 0, n;
            while (total < 65536 && (n = in.read(buf)) > 0) total += n;
            in.close();
            if (total <= 0) return null;
            return "Range HTTP " + code + " 读到 " + total + "B";
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) {
                activeConns.remove(c);
                c.disconnect();
            }
        }
    }

    PpOutcome ppProbeChannel(String[] channel) {
        PpOutcome outcome = new PpOutcome();
        StringBuilder details = new StringBuilder(channel[0]).append("：");
        List<String[]> candidates = ppLatestOrdinary(channel[1]);
        if (candidates.isEmpty()) {
            outcome.detail = details + "未取到最新普通视频（browse/RSS 均失败）";
            return outcome;
        }
        for (String[] cand : candidates) {
            String videoId = cand[0], title = cand[1];
            boolean trusted = cand[2].equals("1");
            int explicit = 0, attempted = 0;
            boolean videoSpecific = false, nonOrdinary = false, sawDetails = false;
            StringBuilder candDetail = new StringBuilder();
            for (String[] cl : PP_CLIENTS) {
                attempted++;
                String verdict;
                try {
                    JSONObject context = ppClientContext(cl);
                    if (cl[0].equals("VISIONOS")) {
                        String vd = ppVisitorData();
                        if (vd != null && !vd.isEmpty())
                            context.getJSONObject("client").put("visitorData", vd);
                    }
                    JSONObject payload = new JSONObject();
                    payload.put("context", context);
                    JSONObject playback = new JSONObject();
                    JSONObject cpc = new JSONObject();
                    cpc.put("html5Preference", "HTML5_PREF_WANTS");
                    playback.put("contentPlaybackContext", cpc);
                    payload.put("playbackContext", playback);
                    payload.put("cpn", ppCpn());
                    payload.put("videoId", videoId);
                    payload.put("contentCheckOk", true);
                    payload.put("racyCheckOk", true);
                    String url = cl[5] + (cl[0].equals("VISIONOS") ? "&id=" + videoId : "");
                    JSONObject root = ppPostJson(url, payload, cl[3], cl[2], cl[1]);
                    JSONObject ps = root.optJSONObject("playabilityStatus");
                    String status = ps == null ? "" : ps.optString("status", "");
                    String psText = ps == null ? "" : ps.toString().toLowerCase(Locale.US);
                    JSONObject vd = root.optJSONObject("videoDetails");
                    if (vd != null && videoId.equals(vd.optString("videoId", ""))) {
                        sawDetails = true;
                        int len = 0;
                        try { len = Integer.parseInt(vd.optString("lengthSeconds", "0")); }
                        catch (Exception ignored) {}
                        if (vd.optBoolean("isLiveContent", false) || (len > 0 && len <= 180))
                            nonOrdinary = true;
                    }
                    JSONObject sd = root.optJSONObject("streamingData");
                    List<String[]> direct = new ArrayList<>(); // url, height, muxed
                    int formats = 0;
                    boolean sabr = false;
                    if (sd != null) {
                        sabr = !sd.optString("serverAbrStreamingUrl", "").isEmpty();
                        for (String key : new String[]{"formats", "adaptiveFormats"}) {
                            JSONArray arr = sd.optJSONArray(key);
                            if (arr == null) continue;
                            formats += arr.length();
                            for (int i = 0; i < arr.length(); i++) {
                                JSONObject f = arr.optJSONObject(i);
                                if (f == null) continue;
                                String u = f.optString("url", "");
                                if (!u.isEmpty())
                                    direct.add(new String[]{u,
                                            String.valueOf(f.optInt("height", 9999)),
                                            key.equals("formats") ? "1" : "0"});
                            }
                        }
                    }
                    direct.sort((a, b) -> {
                        int mux = b[2].compareTo(a[2]);
                        if (mux != 0) return mux;
                        return Integer.compare(Integer.parseInt(a[1]),
                                Integer.parseInt(b[1]));
                    });
                    if (nonOrdinary) {
                        verdict = "非普通视频跳过";
                    } else if (status.equals("OK") && formats > 0) {
                        outcome.positiveFormats = true;
                        String range = null;
                        for (int i = 0; i < Math.min(3, direct.size()) && range == null; i++)
                            range = ppRangeCheck(direct.get(i)[0], cl[3]);
                        if (range != null) {
                            outcome.state = 1;
                            String shortTitle = title.length() > 36
                                    ? title.substring(0, 36) + "…" : title;
                            outcome.detail = details + "「" + shortTitle + "」"
                                    + cl[0] + " 拿到 " + formats + " 格式，"
                                    + range + "，真取流成功";
                            return outcome;
                        }
                        verdict = direct.isEmpty()
                                ? "OK " + formats + "格式(SABR/加密，无直连流)"
                                : "OK " + formats + "格式(直连流Range未验通)";
                    } else if (psText.contains("members-only")
                            || psText.contains("members only")
                            || psText.contains("join this channel")
                            || psText.contains("age-restricted")
                            || psText.contains("confirm your age")
                            || psText.contains("private video")
                            || psText.contains("video has been removed")
                            || psText.contains("live event will begin")
                            || psText.contains("premieres in")) {
                        videoSpecific = true;
                        verdict = "单视频不可用(" + status + ")跳过";
                    } else if ((status.equals("LOGIN_REQUIRED")
                            && (psText.contains("not a bot")
                                || psText.contains("sign in to confirm")))
                            || psText.contains("not available in your country")
                            || psText.contains("not available in your region")
                            || psText.contains("unavailable in your country")
                            || psText.contains("blocked in your country")
                            || psText.contains("not made available in your country")) {
                        explicit++;
                        verdict = psText.contains("country") || psText.contains("region")
                                ? "地区封堵" : "机器人验证";
                    } else {
                        verdict = status.isEmpty()
                                ? "HTTP " + root.optInt("_httpCode", -1) : status;
                    }
                } catch (Exception e) {
                    verdict = "失败(" + e.getClass().getSimpleName() + ")";
                }
                if (candDetail.length() > 0) candDetail.append("；");
                candDetail.append(cl[0]).append("=").append(verdict);
                if (videoSpecific || nonOrdinary) break;
            }
            if (details.length() > channel[0].length() + 1) details.append(" | ");
            details.append(candDetail);
            if (outcome.positiveFormats) {
                outcome.detail = details + "（已拿到格式但直连流未验通，不判封堵）";
                return outcome;
            }
            if (explicit == attempted && attempted > 0 && (trusted || sawDetails)) {
                outcome.state = 2;
                outcome.detail = details.toString();
                return outcome;
            }
            if (videoSpecific || nonOrdinary) continue; // 换下一条普通视频
            outcome.detail = details.toString();
            return outcome; // 证据不足，未知
        }
        outcome.detail = details + "（候选均为单视频不可用/非普通视频）";
        return outcome;
    }

    String[] probeYouTubeMulti() {
        long t0 = System.currentTimeMillis();
        PpOutcome[] results = new PpOutcome[PP_CHANNELS.length];
        Thread[] threads = new Thread[PP_CHANNELS.length];
        for (int i = 0; i < PP_CHANNELS.length; i++) {
            final int idx = i;
            threads[i] = new Thread(() -> results[idx] = ppProbeChannel(PP_CHANNELS[idx]));
            threads[i].start();
        }
        for (Thread t : threads) {
            try { t.join(60000); } catch (Exception ignored) {}
        }
        StringBuilder details = new StringBuilder();
        int blocked = 0;
        for (int i = 0; i < results.length; i++) {
            PpOutcome r = results[i];
            if (r == null) {
                r = new PpOutcome();
                r.detail = PP_CHANNELS[i][0] + "：检测超时";
            }
            if (details.length() > 0) details.append("\n");
            details.append(r.detail);
            if (r.state == 1)
                return new String[]{"1", "PipePipe 放行（三博主最新普通视频任一真取流成功）\n"
                        + details + "\n· " + (System.currentTimeMillis() - t0) + "ms", "放行"};
            if (r.state == 2) blocked++;
        }
        String meta = details + "\n· " + (System.currentTimeMillis() - t0) + "ms";
        if (blocked == PP_CHANNELS.length)
            return new String[]{"2", "PipePipe 封堵（三博主最新普通视频、全部客户端均明确"
                    + "机器人/地区封堵）\n" + meta, "封堵"};
        return new String[]{"0", "PipePipe 未知（证据不足，不判封堵）\n" + meta, "未知"};
    }

    // Gemini 多路检测（v40）：单路 /app 偶发重置/超时/同意页会误判未知
    // （Spectrum 家宽实测）。依次试 /app（失败重试一次）、站点根、AI Studio
    // （与 Gemini 同地区可用范围）、Generative Language 接口；任一路拿到
    // 正向证据=放行，/app 明确地区标记=封堵，全无证据才未知
    String[] probeGeminiMulti() {
        String[][] routes = {
            {"app", "https://gemini.google.com/app"},
            {"app重试", "https://gemini.google.com/app"},
            {"根", "https://gemini.google.com/"},
            {"AI Studio", "https://aistudio.google.com/"},
            {"接口", "https://generativelanguage.googleapis.com/v1beta/models"},
        };
        StringBuilder details = new StringBuilder();
        long t0 = System.currentTimeMillis();
        boolean appRegionBlocked = false;
        boolean appGotPage = false;
        for (String[] rt : routes) {
            if (rt[0].equals("app重试") && appGotPage) continue;
            Probe pr = probeGoogle(rt[1]);
            if (rt[0].equals("app") && pr.error == null) appGotPage = true;
            String body = pr.body.toLowerCase(Locale.US);
            boolean region = body.contains("gemini isn't available")
                    || body.contains("gemini is not available")
                    || body.contains("isn't available in your country")
                    || body.contains("not available in your country")
                    || body.contains("not available in your region")
                    || body.contains("user location is not supported")
                    || body.contains("unsupported country")
                    || body.contains("unsupported region");
            String verdict;
            if (pr.error != null) verdict = "失败(" + pr.error + ")";
            else if (region) verdict = "地区不可用";
            else if (pr.finalUrl.contains("accounts.google.com")) verdict = "跳登录";
            else if (rt[0].equals("AI Studio") && pr.code == 200
                    && (pr.finalUrl.contains("/welcome") || body.contains("ai studio")))
                verdict = "可达";
            else if (rt[0].equals("接口") && body.contains("api key not valid"))
                verdict = "接口可达(需密钥)";
            else if (pr.code == 200 && (body.contains("gemini") || body.contains("bard")))
                verdict = "页面可达";
            else verdict = "HTTP " + pr.code;
            if (details.length() > 0) details.append("；");
            details.append(rt[0]).append("=").append(verdict);
            if (region && rt[0].startsWith("app")) appRegionBlocked = true;
            boolean pass = verdict.equals("跳登录") || verdict.equals("可达")
                    || verdict.equals("接口可达(需密钥)") || verdict.equals("页面可达");
            if (pass && !appRegionBlocked)
                return new String[]{"1", "Gemini 放行（" + rt[0] + " " + verdict + "）· "
                        + details + " · " + (System.currentTimeMillis() - t0) + "ms", "放行"};
        }
        String meta = details + " · " + (System.currentTimeMillis() - t0) + "ms";
        if (appRegionBlocked)
            return new String[]{"2", "Gemini 地区不可用 · " + meta, "封堵"};
        return new String[]{"0", "Gemini 多路均未拿到正向证据，未判封堵 · " + meta, "未知"};
    }

    void checkGoogle() {
        final boolean viaProxy = isVpnOn(); // v75 摘要标明经代理/直连，不把节点可达说成网络未被封
        final int gen = ++googleGen;
        googleSummary = "";
        int n = SERVICES.length;
        String[] words = new String[n];
        CountDownLatch latch = new CountDownLatch(n);
        if (svcSummaryText != null) ui.post(() -> svcSummaryText.setText("检测中…"));
        for (int i = 0; i < n; i++) {
            final int idx = i;
            boolean yt = SERVICES[idx][0].equals("PipePipe");
            boolean gm = SERVICES[idx][0].equals("Gemini");
            setGoogle(idx, -1, yt ? "从当前出口测三博主最新普通视频（PipePipe 提取端点真取流）中…"
                    : gm ? "从当前出口多路检测 Gemini（/app/根/AI Studio/接口）中…"
                    : "从当前出口请求 " + SERVICES[idx][1] + " 中…");
            new Thread(() -> {
                String[] r = yt ? probeYouTubeMulti()
                        : gm ? probeGeminiMulti()
                        : classifyGoogle(idx, probeGoogle(SERVICES[idx][1]));
                words[idx] = r[2];
                if (gen == googleGen) setGoogle(idx, Integer.parseInt(r[0]), r[1]);
                latch.countDown();
            }).start();
        }
        new Thread(() -> {
            try { latch.await(75, TimeUnit.SECONDS); } catch (Exception ignored) {}
            if (gen != googleGen) return;
            int ok = 0, bad = 0, unk = 0;
            StringBuilder sb = new StringBuilder("服务检测：");
            for (int i = 0; i < n; i++) {
                String w = words[i] == null ? "未知" : words[i];
                if (w.equals("放行")) ok++; else if (w.equals("封堵")) bad++; else unk++;
                if (i > 0) sb.append(" · ");
                sb.append(SERVICES[i][0]).append(w);
            }
            googleSummary = sb.toString();
            final String line = ok + "/" + n + " 可访问（" + (viaProxy ? "经代理" : "直连") + "）"
                    + (bad > 0 ? " · " + bad + " 不可访问" : "")
                    + (unk > 0 ? " · " + unk + " 未知" : "") + "（点图标看详情）";
            if (svcSummaryText != null) ui.post(() -> svcSummaryText.setText(line));
        }).start();
    }

    static String flagEmoji(String code) {
        if (code == null || code.length() != 2) return "🌐";
        String c = code.toUpperCase(Locale.US);
        if (!c.matches("[A-Z]{2}")) return "🌐";
        return new String(Character.toChars(0x1F1E6 + c.charAt(0) - 'A'))
                + new String(Character.toChars(0x1F1E6 + c.charAt(1) - 'A'));
    }


    boolean isVpnOn() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            Network n = cm.getActiveNetwork();
            NetworkCapabilities cap = n == null ? null : cm.getNetworkCapabilities(n);
            return cap != null && cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN);
        } catch (Exception e) {
            return false;
        }
    }

    void refreshNet() {
        String s = "未知";
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            Network n = cm.getActiveNetwork();
            NetworkCapabilities cap = n == null ? null : cm.getNetworkCapabilities(n);
            if (cap != null) {
                if (cap.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) s = "Wi-Fi";
                else if (cap.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) s = "移动数据";
                else if (cap.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) s = "有线";
                else if (cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) s = "VPN";
                s += cap.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
                        ? " · VPN 已开" : " · VPN 未开";
            } else s = "无连接";
        } catch (Exception e) {
            s = "网络检测失败";
        }
        netLabel = s;
        updateStatus();
    }

    // 错误去重：同类错误只记一条 + 次数
    static class Err {
        final LinkedHashMap<String, Integer> map = new LinkedHashMap<>();
        synchronized void add(String msg) {
            String key = msg.replaceAll("第\\d+次", "").replaceAll("线程\\d+", "线程");
            map.merge(key, 1, Integer::sum);
        }
        synchronized boolean isEmpty() { return map.isEmpty(); }
        synchronized boolean contains(String sub) {
            for (String k : map.keySet()) if (k.contains(sub)) return true;
            return false;
        }
        public synchronized String toString() {
            StringBuilder sb = new StringBuilder();
            for (Map.Entry<String, Integer> e : map.entrySet()) {
                if (sb.length() > 0) sb.append("\n");
                sb.append(e.getKey());
                if (e.getValue() > 1) sb.append("（×").append(e.getValue()).append("）");
            }
            return sb.toString();
        }
    }

    HttpURLConnection open(String url, int connectMs, int readMs) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(connectMs);
        c.setReadTimeout(readMs);
        c.setRequestProperty("User-Agent", "Wget/1.21.4");
        c.setRequestProperty("Accept", "*/*");
        c.setRequestProperty("Accept-Encoding", "identity");
        try {
            java.net.URL u = new java.net.URL(url);
            c.setRequestProperty("Referer", u.getProtocol() + "://" + u.getHost() + "/");
        } catch (Exception ignored) {}
        c.setUseCaches(false);
        activeConns.add(c);
        return c;
    }

    // 错误页正文只留一句话：Cloudflare 人机验证页是整页 HTML，原样抛出来会把界面撑满
    static String httpErrorText(int code, String body) {
        String b = body == null ? "" : body;
        if (b.contains("Just a moment") || b.contains("challenges.cloudflare.com"))
            return "HTTP " + code + "（被 Cloudflare 人机验证拦，这个出口触发了验证，换个出口或稍后再试）";
        String t = b.replaceAll("<[^>]+>", " ").replaceAll("\\s+", " ").trim();
        if (t.length() > 120) t = t.substring(0, 120) + "…";
        return "HTTP " + code + (t.isEmpty() ? "" : " " + t);
    }

    String httpGetText(String url) throws Exception {
        HttpURLConnection c = open(url, 6000, 6000);
        try {
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            StringBuilder sb = new StringBuilder();
            if (in != null) {
                BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
                String line;
                while ((line = r.readLine()) != null) sb.append(line).append('\n');
                r.close();
            }
            if (code >= 400) throw new Exception(httpErrorText(code, sb.toString()));
            return sb.toString();
        } finally {
            activeConns.remove(c);
            c.disconnect();
        }
    }

    void fetchIp() {
        fetchIpv6Row();
        checkGoogle();
        new Thread(() -> {
            String[][] sources = {
                {"https://speed.cloudflare.com/cdn-cgi/trace", "Cloudflare trace"},
                {"https://api.ipify.org?format=json", "ipify"},
                {"https://ipinfo.io/json", "ipinfo"},
            };
            StringBuilder errors = new StringBuilder();
            for (String[] src : sources) {
                try {
                    String body = httpGetText(src[0]);
                    String ip = parseIp(body);
                    if (ip != null) {
                        publicIp = ip;
                        String extra = "";
                        if (src[1].equals("ipinfo")) {
                            String org = jsonField(body, "org");
                            String city = jsonField(body, "city");
                            String country = jsonField(body, "country");
                            if (org != null) extra += " · " + org;
                            if (city != null) extra += " · " + city;
                            if (country != null) extra += " " + country;
                        }
                        ipLabel = ip;
                        ipSource = src[1] + extra;
                        ui.post(this::updateStatus);
                        fetchIpInfo(ip);
                        return;
                    }
                    errors.append(src[1]).append(": 返回无 IP; ");
                } catch (Exception e) {
                    errors.append(src[1]).append(": ").append(e).append("; ");
                }
            }
            ipLabel = publicIp != null ? publicIp : "IP 获取失败";
            if (publicIp == null) ipSource = errors.toString().trim();
            ui.post(this::updateStatus);
        }).start();
    }

    String parseIp(String body) {
        for (String line : body.split("\n")) {
            if (line.startsWith("ip=")) return line.substring(3).trim();
        }
        String ip = jsonField(body, "ip");
        if (ip != null) return ip;
        String t = body.trim();
        if (t.matches("[0-9a-fA-F:.]+") && t.contains(".")) return t;
        return null;
    }

    String jsonField(String body, String key) {
        String pat = "\"" + key + "\"";
        int i = body.indexOf(pat);
        if (i < 0) return null;
        int colon = body.indexOf(':', i + pat.length());
        if (colon < 0) return null;
        int q1 = body.indexOf('"', colon);
        if (q1 < 0) return null;
        int q2 = body.indexOf('"', q1 + 1);
        if (q2 < 0) return null;
        return body.substring(q1 + 1, q2);
    }


    // ---- IP 属性查询：proxycheck（类型/风险/代理）+ ipapi.is（运营商/地区）
    //      + ipwho.is（ASN/国家）+ blackbox（代理标记）四源交叉，全部 https ----
    String getTextPlain(String url) throws Exception { return getTextAccept(url, "*/*"); }
    String getTextAccept(String url, String accept) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        c.setConnectTimeout(8000);
        c.setReadTimeout(8000);
        c.setRequestProperty("User-Agent", "Wget/1.21.4");
        c.setRequestProperty("Accept", accept);
        c.setUseCaches(false);
        try {
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            StringBuilder sb = new StringBuilder();
            if (in != null) {
                BufferedReader r = new BufferedReader(new InputStreamReader(in, "UTF-8"));
                String line;
                while ((line = r.readLine()) != null) sb.append(line).append('\n');
                r.close();
            }
            if (code >= 400) throw new Exception(httpErrorText(code, sb.toString()));
            return sb.toString();
        } finally {
            c.disconnect();
        }
    }

    static String jstr(JSONObject o, String k) {
        if (o == null || o.isNull(k)) return null;
        String v = o.optString(k, null);
        return (v == null || v.isEmpty() || v.equals("null")) ? null : v;
    }

    static String countryCN(String code, String name) {
        if (code != null) {
            switch (code.toUpperCase(Locale.US)) {
                case "CN": return "中国"; case "US": return "美国"; case "JP": return "日本";
                case "KR": return "韩国"; case "HK": return "香港"; case "TW": return "台湾";
                case "SG": return "新加坡"; case "DE": return "德国"; case "GB": return "英国";
                case "FR": return "法国"; case "CA": return "加拿大"; case "AU": return "澳大利亚";
                case "NL": return "荷兰"; case "CH": return "瑞士"; case "SE": return "瑞典";
                case "FI": return "芬兰"; case "NO": return "挪威"; case "DK": return "丹麦";
                case "ES": return "西班牙"; case "IT": return "意大利"; case "PL": return "波兰";
                case "RU": return "俄罗斯"; case "IN": return "印度"; case "BR": return "巴西";
                case "MX": return "墨西哥"; case "NZ": return "新西兰"; case "IE": return "爱尔兰";
                case "AT": return "奥地利"; case "BE": return "比利时"; case "CZ": return "捷克";
                case "RO": return "罗马尼亚"; case "UA": return "乌克兰"; case "TR": return "土耳其";
                case "AE": return "阿联酋"; case "TH": return "泰国"; case "VN": return "越南";
                case "MY": return "马来西亚"; case "ID": return "印度尼西亚"; case "PH": return "菲律宾";
                case "ZA": return "南非"; case "AR": return "阿根廷"; case "CL": return "智利";
                case "IS": return "冰岛"; case "LU": return "卢森堡"; case "PT": return "葡萄牙";
                case "GR": return "希腊"; case "HU": return "匈牙利"; case "BG": return "保加利亚";
                case "HR": return "克罗地亚"; case "SK": return "斯洛伐克"; case "SI": return "斯洛文尼亚";
                case "EE": return "爱沙尼亚"; case "LV": return "拉脱维亚"; case "LT": return "立陶宛";
            }
        }
        return name;
    }

    static String regionCN(String region) {
        if (region == null) return null;
        switch (region) {
            case "California": return "加利福尼亚"; case "Texas": return "得克萨斯";
            case "New York": return "纽约州"; case "Washington": return "华盛顿州";
            case "Oregon": return "俄勒冈"; case "Arizona": return "亚利桑那";
            case "Nevada": return "内华达"; case "Florida": return "佛罗里达";
            case "Illinois": return "伊利诺伊"; case "Virginia": return "弗吉尼亚";
            case "Georgia": return "佐治亚"; case "Colorado": return "科罗拉多";
            case "Ohio": return "俄亥俄"; case "Michigan": return "密歇根";
            case "Pennsylvania": return "宾夕法尼亚"; case "North Carolina": return "北卡罗来纳";
            case "South Carolina": return "南卡罗来纳"; case "Utah": return "犹他";
            case "Minnesota": return "明尼苏达"; case "Wisconsin": return "威斯康星";
            case "Missouri": return "密苏里"; case "Tennessee": return "田纳西";
            case "Indiana": return "印第安纳"; case "Maryland": return "马里兰";
            case "Massachusetts": return "马萨诸塞"; case "New Jersey": return "新泽西";
            case "Hawaii": return "夏威夷"; case "Alaska": return "阿拉斯加";
            case "Ontario": return "安大略"; case "Quebec": return "魁北克";
            case "British Columbia": return "不列颠哥伦比亚"; case "Alberta": return "艾伯塔";
            case "Bavaria": return "巴伐利亚"; case "Hesse": return "黑森";
            case "North Rhine-Westphalia": return "北莱茵-威斯特法伦";
            case "England": return "英格兰"; case "Scotland": return "苏格兰";
            case "Wales": return "威尔士"; case "New South Wales": return "新南威尔士";
            case "Victoria": return "维多利亚"; case "Queensland": return "昆士兰";
            case "Tokyo": return "东京"; case "Osaka": return "大阪";
            case "Kyoto": return "京都"; case "Hokkaido": return "北海道";
            case "Fukuoka": return "福冈"; case "Aichi": return "爱知";
            case "Kanagawa": return "神奈川"; case "Chiba": return "千叶";
            case "Saitama": return "埼玉"; case "Hyogo": return "兵库";
            default: return region;
        }
    }

    static String cityCN(String city) {
        if (city == null) return null;
        switch (city) {
            case "Los Angeles": return "洛杉矶"; case "San Jose": return "圣何塞";
            case "San Francisco": return "旧金山"; case "New York": return "纽约";
            case "Seattle": return "西雅图"; case "Chicago": return "芝加哥";
            case "Dallas": return "达拉斯"; case "Miami": return "迈阿密";
            case "London": return "伦敦"; case "Frankfurt": return "法兰克福";
            case "Tokyo": return "东京"; case "Osaka": return "大阪";
            case "Seoul": return "首尔"; case "Singapore": return "新加坡";
            case "Hong Kong": return "香港"; case "Taipei": return "台北";
            case "Sydney": return "悉尼"; case "Toronto": return "多伦多";
            case "Vancouver": return "温哥华"; case "Amsterdam": return "阿姆斯特丹";
            case "Paris": return "巴黎"; case "Beijing": return "北京";
            case "Shanghai": return "上海"; case "Guangzhou": return "广州";
            case "Shenzhen": return "深圳"; case "Nanjing": return "南京";
            case "Shibuya": case "Shibuya City": return "涩谷区";
            case "Shinjuku": case "Shinjuku City": return "新宿区";
            case "Nagoya": return "名古屋"; case "Yokohama": return "横滨";
            case "Kobe": return "神户"; case "Sapporo": return "札幌";
            case "Kyoto": return "京都"; case "Fukuoka": return "福冈";
            default: return city.endsWith(" City") ? cityCN(city.substring(0, city.length() - 5)) : city;
        }
    }


    // ---- IPv6 真测：纯 IPv6 接口，拿到地址即说明 IPv6 通道存在 ----
    static class Ipv6Result {
        String addr, source, error;
        IpBrief brief;
    }

    Ipv6Result fetchPublicIpv6() {
        Ipv6Result r = new Ipv6Result();
        String[][] sources = {
            {"https://api6.ipify.org", "api6.ipify.org"},
            {"https://v6.ident.me", "v6.ident.me"},
            {"https://ipv6.icanhazip.com", "ipv6.icanhazip.com"},
        };
        StringBuilder errors = new StringBuilder();
        for (String[] src : sources) {
            try {
                String body = getTextPlain(src[0]).trim();
                String addr = body.split("\\s+")[0];
                InetAddress ia = InetAddress.getByName(addr);
                if (!(ia instanceof java.net.Inet6Address)
                        || ia.isLoopbackAddress() || ia.isLinkLocalAddress()
                        || ia.isSiteLocalAddress())
                    throw new Exception("返回不是公网 IPv6：" + body);
                r.addr = ia.getHostAddress();
                r.source = src[1];
                publicIpv6 = r.addr;
                r.brief = queryIpBrief(r.addr);
                return r;
            } catch (Exception e) {
                errors.append(src[1]).append(": ").append(e).append("; ");
            }
        }
        publicIpv6 = null;
        r.error = errors.toString().trim();
        return r;
    }

    void updateIpv6Row(Ipv6Result r) {
        final String text;
        if (r.addr == null) {
            text = "无（纯 IPv6 接口不可达）";
        } else {
            String cs = r.brief == null ? null
                    : countryCN(r.brief.countryCode, r.brief.country);
            text = r.addr + (cs == null ? "" : "\n" + flagEmoji(
                    r.brief == null ? null : r.brief.countryCode) + " " + cs
                    + (r.brief.city == null || cityCN(r.brief.city).equals(cs) ? "" : " · " + cityCN(r.brief.city)) // v89 地名去重
                    + (r.brief.org == null ? "" : " · " + r.brief.org));
        }
        ui.post(() -> { if (ipV6Row != null) ipV6Row.setText(text); });
    }

    void fetchIpv6Row() {
        if (ipv6RowRunning) return;
        ipv6RowRunning = true;
        new Thread(() -> {
            try { updateIpv6Row(fetchPublicIpv6()); }
            finally { ipv6RowRunning = false; }
        }).start();
    }

    static String ippureDetailText(Integer score, String ippureIp, String queriedIp,
            Boolean residential, Boolean broadcast, String error) {
        // v86 失败原因全文只放详情 IPPure 未知行下；主卡只显示缺源一行灰字
        if (error != null) return "IPPure 查询失败："
                + error.replaceFirst("^java\\.lang\\.Exception: ", "");
        if (score == null) {
            return ippureIp != null && ippureIp.contains(":")
                    ? "出口为 IPv6，IPPure 不给 IPv6 打分"
                    : "IPPure 未返回分数";
        }
        if (ippureIp != null && queriedIp != null && !ippureIp.equals(queriedIp))
            return "IPPure 出口与上方公网 IP 不同，以 IPPure 出口为准";
        return "";
    }

    // v85 评语三家统一阈值：0–30 纯净、30–60 一般、60–100 高危
    static String riskWord(Integer score) {
        if (score == null) return "暂无分数";
        return score <= 30 ? "纯净" : score <= 60 ? "一般" : "高危";
    }

    void updateIppureView(Integer score, String detail,
            Boolean residential, Boolean broadcast, int estimate, String estimateWord, String estimateAlgo) {
        if (purityRing != null) purityRing.setIppure(score, riskWord(score));
        if (ippureDetail != null) {
            ippureDetail.setText(detail);
            ippureDetail.setVisibility(detail.isEmpty() ? View.GONE : View.VISIBLE);
        }
        if (ipResRow != null) ipResRow.setText(residential == null ? "未知" : residential ? "是" : "否");
        if (ipBcastRow != null) ipBcastRow.setText(broadcast == null ? "未知" : broadcast ? "是" : "否");
        if (ipEstimateRow != null) ipEstimateRow.setText(estimate < 0 ? "未知"
                : estimate + " / 100 · " + estimateWord
                + (estimateAlgo == null || estimateAlgo.isEmpty() ? "" : "\n" + estimateAlgo));
        refreshCopyIcons();
    }

    // v67 真黑名单：公开 DNSBL 经 DoH JSON 真查（系统 DNS 可能被 fake-ip/本地解析污染，不用）。
    // 源经 VM 实测：127.0.0.2 测试点四源均返回 127.0.0.2，干净 IP 均 NXDOMAIN；
    // Spamhaus zen 经公共 DoH 连测试点都 NXDOMAIN（公共解析被拒），不用。
    // 返回：任一源命中=true；至少两源明确未命中=false；其余（查不到/IPv6）=null 未知，不假判。
    static final String[][] DNSBL_ZONES = {
        {"SpamCop", "bl.spamcop.net"},
        {"Barracuda", "b.barracudacentral.org"},
        {"PSBL", "psbl.surriel.com"},
        {"blocklist.de", "bl.blocklist.de"},
    };
    Boolean queryDnsbl(String ip, StringBuilder hitSrc, int[] answeredOut) {
        String[] p = ip == null ? new String[0] : ip.split("\\.");
        if (p.length != 4) return null;
        for (String part : p) {
            try { int v = Integer.parseInt(part); if (v < 0 || v > 255) return null; }
            catch (Exception e) { return null; }
        }
        String rev = p[3] + "." + p[2] + "." + p[1] + "." + p[0];
        Boolean[] listed = new Boolean[DNSBL_ZONES.length];
        Thread[] ts = new Thread[DNSBL_ZONES.length];
        for (int i = 0; i < DNSBL_ZONES.length; i++) {
            final int idx = i;
            ts[i] = new Thread(() -> {
                String host = rev + "." + DNSBL_ZONES[idx][1];
                String[] urls = {
                    "https://dns.google/resolve?name=" + host + "&type=A",
                    "https://cloudflare-dns.com/dns-query?name=" + host + "&type=A"};
                for (int u = 0; u < urls.length && listed[idx] == null; u++) {
                    try {
                        JSONObject o = new JSONObject(getTextAccept(urls[u], "application/dns-json"));
                        int status = o.optInt("Status", -1);
                        if (status == 3) listed[idx] = Boolean.FALSE; // NXDOMAIN 未命中
                        else if (status == 0) {
                            JSONArray ans = o.optJSONArray("Answer");
                            boolean hit = false;
                            if (ans != null) for (int a = 0; a < ans.length(); a++) {
                                String d = ans.optJSONObject(a) == null ? ""
                                        : ans.optJSONObject(a).optString("data", "");
                                if (d.startsWith("127.")) hit = true;
                            }
                            listed[idx] = hit;
                        }
                        // 其他 Status（SERVFAIL 等）视为没查到，试下一 DoH
                    } catch (Exception ignored) { }
                }
            });
            ts[i].start();
        }
        for (Thread t : ts) { try { t.join(12000); } catch (Exception ignored) { } }
        int answered = 0;
        for (int i = 0; i < listed.length; i++) {
            if (listed[i] == null) continue;
            answered++;
            if (listed[i]) {
                if (hitSrc.length() > 0) hitSrc.append("、");
                hitSrc.append(DNSBL_ZONES[i][0]);
            }
        }
        answeredOut[0] = answered;
        if (hitSrc.length() > 0) return Boolean.TRUE;
        return answered >= 2 ? Boolean.FALSE : null;
    }

    // v86 来源行列全六源，成功打勾、失败标失败（含 IPPure 被验证拦时）
    static String sourceLine(List<String> okSrc) {
        String[] all = {"proxycheck.io", "ipapi.is", "ipwho.is", "blackbox", "IPPure", "DNSBL"};
        StringBuilder sb = new StringBuilder("来源：");
        for (int i = 0; i < all.length; i++) {
            if (i > 0) sb.append(" · ");
            sb.append(all[i]).append(okSrc.contains(all[i]) ? " ✓" : " 失败");
        }
        return sb.toString();
    }

    void fetchIpInfo(String ip) {
        if (ipInfoRunning) return;
        ipInfoRunning = true;
        ui.post(() -> {
            ipInfoText.setText("查询中…（" + ip + "）");
            ipLocBig.setText("🌐 查询中…");
            if (ipCopyBtn != null) ipCopyBtn.setVisibility(View.INVISIBLE);
        });
        new Thread(() -> {
            String typeRaw = null, org = null, asn = null, country = null, countryCode = null;
            String city = null, region = null;
            Boolean proxyYes = null, blackboxY = null;
            Boolean fDatacenter = null, fVpn = null, fTor = null, fAbuser = null, fProxy = null;
            int risk = -1;
            Integer ippureScore = null;
            Boolean ippureResidential = null, ippureBroadcast = null;
            Boolean blacklist = null; StringBuilder blacklistSrc = new StringBuilder(); int[] dnsblAnswered = {0};
            String ippureIp = null, ippureError = null;
            List<String> okSrc = new ArrayList<>();
            StringBuilder errors = new StringBuilder();

            // 1) proxycheck.io：type / proxy / risk
            try {
                String body = getTextPlain("https://proxycheck.io/v2/" + ip + "?vpn=1&asn=1&risk=1");
                JSONObject root = new JSONObject(body);
                String status = jstr(root, "status");
                if ("ok".equals(status) && root.has(ip)) {
                    JSONObject o = root.getJSONObject(ip);
                    typeRaw = jstr(o, "type");
                    String px = jstr(o, "proxy");
                    if (px != null) proxyYes = px.equalsIgnoreCase("yes");
                    if (o.has("risk")) risk = o.optInt("risk", -1);
                    org = jstr(o, "provider");
                    if (org == null) org = jstr(o, "organisation");
                    asn = jstr(o, "asn");
                    country = jstr(o, "country");
                    countryCode = jstr(o, "isocode");
                    city = jstr(o, "city");
                    region = jstr(o, "region");
                    okSrc.add("proxycheck.io");
                } else {
                    errors.append("proxycheck.io: ").append(jstr(root, "message") != null
                            ? jstr(root, "message") : body.trim()).append("\n");
                }
            } catch (Exception e) { errors.append("proxycheck.io: ").append(e).append("\n"); }

            // 2) ipapi.is：运营商/地区（免费版实测无 is_datacenter 等字段，有则解析）
            try {
                String body = getTextPlain("https://api.ipapi.is/?q=" + ip);
                JSONObject o = new JSONObject(body);
                if (org == null) org = jstr(o, "company");
                if (asn == null) asn = jstr(o, "asn");
                if (country == null) country = jstr(o, "country");
                if (city == null) city = jstr(o, "city");
                if (region == null) region = jstr(o, "region");
                if (o.has("is_datacenter")) fDatacenter = o.optBoolean("is_datacenter");
                if (o.has("is_vpn")) fVpn = o.optBoolean("is_vpn");
                if (o.has("is_tor")) fTor = o.optBoolean("is_tor");
                if (o.has("is_abuser")) fAbuser = o.optBoolean("is_abuser");
                if (o.has("is_proxy")) fProxy = o.optBoolean("is_proxy");
                okSrc.add("ipapi.is");
            } catch (Exception e) { errors.append("ipapi.is: ").append(e).append("\n"); }

            // 3) ipwho.is：ASN/国家代码/运营商
            try {
                String body = getTextPlain("https://ipwho.is/" + ip);
                JSONObject o = new JSONObject(body);
                if (o.optBoolean("success", false)) {
                    JSONObject conn = o.optJSONObject("connection");
                    if (conn != null) {
                        if (org == null) org = jstr(conn, "isp");
                        if (org == null) org = jstr(conn, "org");
                        if (asn == null && conn.has("asn")) asn = "AS" + conn.optInt("asn");
                    }
                    if (country == null) country = jstr(o, "country");
                    if (countryCode == null) countryCode = jstr(o, "country_code");
                    if (city == null) city = jstr(o, "city");
                    if (region == null) region = jstr(o, "region");
                    okSrc.add("ipwho.is");
                } else {
                    errors.append("ipwho.is: ").append(body.trim()).append("\n");
                }
            } catch (Exception e) { errors.append("ipwho.is: ").append(e).append("\n"); }

            // 4) blackbox：代理/机房标记 Y/N
            try {
                String body = getTextPlain("https://blackbox.ipinfo.app/lookup/" + ip).trim();
                if (body.equals("Y") || body.equals("N")) {
                    blackboxY = body.equals("Y");
                    okSrc.add("blackbox");
                } else errors.append("blackbox: 返回异常 ").append(body).append("\n");
            } catch (Exception e) { errors.append("blackbox: ").append(e).append("\n"); }

            // 5) IPPure 公开接口：只能查自身出口，fraudScore 越低越纯净；IPv6 出口无分
            try {
                String body = getTextPlain("https://my.ippure.com/v1/info");
                JSONObject o = new JSONObject(body);
                ippureIp = jstr(o, "ip");
                if (o.has("fraudScore") && !o.isNull("fraudScore"))
                    ippureScore = o.optInt("fraudScore");
                if (o.has("isResidential")) ippureResidential = o.optBoolean("isResidential");
                if (o.has("isBroadcast")) ippureBroadcast = o.optBoolean("isBroadcast");
                okSrc.add("IPPure");
            } catch (Exception e) {
                ippureError = String.valueOf(e);
                errors.append("IPPure: ").append(e).append("\n");
            }

            // 6) v67 真黑名单：公开 DNSBL（SpamCop/Barracuda/PSBL/blocklist.de）DoH 真查
            blacklist = queryDnsbl(ip, blacklistSrc, dnsblAnswered);
            if (dnsblAnswered[0] > 0) okSrc.add("DNSBL");
            else errors.append("DNSBL: 未查到（DoH 不通或非 IPv4）\n");

            ipInfoRunning = false;
            publicCountryCode = countryCode;
            if (okSrc.isEmpty()) {
                ipInfoSummary = "";
                final Integer fIpScore0 = ippureScore;
                final String fIpDetail0 = ippureDetailText(ippureScore, ippureIp, ip,
                        ippureResidential, ippureBroadcast, ippureError);
                ipRawDetail = "IP 信息查询失败（" + ip + "）：\n" + errors.toString().trim();
                final String msg = sourceLine(okSrc); // v86 来源列全，失败也列；原始错误只进复制报告
                final Boolean fRes0 = ippureResidential, fBcast0 = ippureBroadcast;
                ui.post(() -> {
                    ipInfoText.setText(msg);
                    ipLocBig.setText("🌐 查询失败");
                    ipTypeBadge.setText("类型未知");
                    updateIppureView(fIpScore0, fIpDetail0, fRes0, fBcast0, -1, "", "");
                });
                for (int i = 0; i < 6; i++) setRisk(i, null);
                return;
            }

            // 类型判定
            String typeCN;
            boolean isHosting = false, isVpnType = false, isTorType = false;
            String t = typeRaw == null ? "" : typeRaw.toLowerCase(Locale.US);
            if (t.contains("residential")) typeCN = "住宅";
            else if (t.contains("business")) typeCN = "商用宽带";
            else if (t.contains("hosting") || t.contains("datacenter") || t.contains("data center")) {
                typeCN = "机房"; isHosting = true;
            } else if (t.contains("vpn")) { typeCN = "VPN"; isVpnType = true; }
            else if (t.contains("tor")) { typeCN = "Tor"; isTorType = true; }
            else if (t.contains("mobile") || t.contains("cellular")) typeCN = "移动网络";
            else if (Boolean.TRUE.equals(fDatacenter)) { typeCN = "机房"; isHosting = true; }
            else if (Boolean.TRUE.equals(fVpn)) { typeCN = "VPN"; isVpnType = true; }
            else if (Boolean.TRUE.equals(fTor)) { typeCN = "Tor"; isTorType = true; }
            else {
                String o2 = org == null ? "" : org.toLowerCase(Locale.US);
                if (o2.contains("hosting") || o2.contains("cloud") || o2.contains("server")
                        || o2.contains("datacenter") || o2.contains("data center") || o2.contains("vps")
                        || o2.contains("hostpapa") || o2.contains("digitalocean") || o2.contains("linode")
                        || o2.contains("vultr") || o2.contains("hetzner") || o2.contains("ovh")
                        || o2.contains("amazon") || o2.contains("azure")) {
                    typeCN = "机房（推断）"; isHosting = true;
                } else if (o2.contains("telecom") || o2.contains("unicom") || o2.contains("broadband")
                        || o2.contains("cable") || o2.contains("fiber") || o2.contains("communications")) {
                    typeCN = "住宅（推断）";
                } else typeCN = "未知";
            }

            // v67 分类统一不打架：机房/住宅是类型，广播只是属性（不改类型）；
            // 冲突以 IPPure residential 为准，出口类型跟随。
            if (Boolean.TRUE.equals(ippureResidential)) {
                typeCN = "住宅"; isHosting = false;
            } else if (Boolean.FALSE.equals(ippureResidential) && typeCN.startsWith("住宅")) {
                if (Boolean.TRUE.equals(fDatacenter)) { typeCN = "机房"; isHosting = true; }
                else typeCN = "非住宅";
            }

            // v85 本地估算改风险分口径（与 IPPure/proxycheck 一致，越低越好）：
            // 基础 0 分按标记加分，无标记 0/100；不再掺 proxycheck 分数，避免与综合重复计
            int localRisk = 0;
            StringBuilder algo = new StringBuilder("算法：基础 0 分");
            if (isHosting) { localRisk += 30; algo.append(" · 机房 +30"); }
            if (Boolean.TRUE.equals(proxyYes) || Boolean.TRUE.equals(fProxy)) { localRisk += 35; algo.append(" · 代理 +35"); }
            if (isVpnType || Boolean.TRUE.equals(fVpn)) { localRisk += 25; algo.append(" · VPN +25"); }
            if (isTorType || Boolean.TRUE.equals(fTor)) { localRisk += 45; algo.append(" · Tor +45"); }
            if (Boolean.TRUE.equals(blacklist)) { localRisk += 40; algo.append(" · 黑名单 +40"); }
            if (Boolean.TRUE.equals(fAbuser)) { localRisk += 20; algo.append(" · 滥用标记 +20"); }
            if (Boolean.TRUE.equals(blackboxY)) { localRisk += 10; algo.append(" · blackbox +10"); }
            if (algo.toString().equals("算法：基础 0 分")) algo.append(" · 无加分项");
            if (localRisk > 100) localRisk = 100;
            String localWord = riskWord(localRisk);

            // v89 地名去重：译名相同只留一次（如新加坡·Central Singapore·新加坡去掉末尾重复）
            String countryShow = countryCN(countryCode, country);
            java.util.List<String> locParts = new java.util.ArrayList<>();
            if (countryShow != null && !countryShow.isEmpty()) locParts.add(countryShow);
            if (region != null) {
                String r = regionCN(region);
                if (r != null && !r.isEmpty() && !locParts.contains(r)) locParts.add(r);
            }
            if (city != null) {
                String c = cityCN(city);
                if (c != null && !c.isEmpty() && !locParts.contains(c)) locParts.add(c);
            }
            StringBuilder loc = new StringBuilder(String.join(" · ", locParts));

            StringBuilder marks = new StringBuilder();
            if (proxyYes != null) marks.append("代理：").append(proxyYes ? "是" : "否");
            if (risk >= 0) {
                if (marks.length() > 0) marks.append(" · ");
                marks.append("风险值：").append(risk);
            }
            if (blackboxY != null) {
                if (marks.length() > 0) marks.append(" · ");
                marks.append("blackbox 标记：").append(blackboxY ? "Y" : "N");
            }
            if (marks.length() > 0) marks.append(" · ");
            marks.append("黑名单：").append(blacklist == null ? "未知（DNSBL 未查到）"
                    : blacklist ? "有（" + blacklistSrc + "）"
                    : "无（DNSBL " + dnsblAnswered[0] + "/4 源未命中）");

            // v89 综合风险分：三家算术平均，缺源按可用家数平均，与主卡问号和详情三行手算对得上
            int compSum = localRisk, compCount = 1;
            if (ippureScore != null) { compSum += ippureScore; compCount += 1; }
            if (risk >= 0) { compSum += risk; compCount += 1; }
            Integer composite = Math.round(compSum / (float) compCount);
            ipInfoSummary = "IP 类型 " + typeCN
                    + " · 综合风险分 " + composite + "（越低越好）"
                    + (ippureScore != null ? " · IPPure " + ippureScore : "")
                    + (risk >= 0 ? " · proxycheck " + risk : "")
                    + " · 本地估算风险分 " + localRisk + "/100"
                    + (org == null ? "" : " · " + org)
                    + (loc.length() == 0 ? "" : " · " + loc);
            // v86 详情只留来源行（列全，含失败的 IPPure）；原始数据行收进复制报告
            ipRawDetail = marks.toString()
                    + (errors.length() > 0 ? (marks.length() > 0 ? "\n" : "")
                            + "部分来源失败：\n" + errors.toString().trim() : "");
            final String detail = sourceLine(okSrc);
            final String locShow = flagEmoji(countryCode) + " "
                    + (loc.length() == 0 ? "地区未知" : loc.toString());
            final int fLocalRisk = localRisk;
            final String fWord = localWord, fType = typeCN, fAlgo = algo.toString();
            final String fOrg = org == null ? "未知" : org;
            final String fAsn = asn == null ? "未知" : (asn.startsWith("AS") ? asn : "AS" + asn);
            final String fRisk = risk >= 0 ? String.valueOf(risk) : "未知";
            final Integer fIppure = ippureScore;
            final Boolean fRes = ippureResidential, fBcast = ippureBroadcast;
            final String fIppureDetail = ippureDetailText(ippureScore, ippureIp, ip,
                    ippureResidential, ippureBroadcast, ippureError);
            ui.post(() -> {
                ipLocBig.setText(locShow);
                ipTypeBadge.setText(fType);
                // 主圆环只显示 IPPure，估算降为信息行参考
                ipOrgRow.setText(fOrg);
                ipAsnRow.setText(fAsn);
                ipRiskRow.setText(fRisk);
                ipInfoText.setText(detail);
                updateIppureView(fIppure, fIppureDetail, fRes, fBcast, fLocalRisk, fWord, fAlgo);
            });
            // 风险行：代理 / VPN / Tor / 机房 / blackbox 标记（Y=代理/机房，非黑名单）
            setRisk(0, (proxyYes != null || fProxy != null)
                    ? (Boolean.TRUE.equals(proxyYes) || Boolean.TRUE.equals(fProxy)) : null);
            setRisk(1, (isVpnType || Boolean.TRUE.equals(fVpn)) ? Boolean.TRUE
                    : (typeRaw != null || fVpn != null) ? Boolean.FALSE : null);
            setRisk(2, (isTorType || Boolean.TRUE.equals(fTor)) ? Boolean.TRUE
                    : (typeRaw != null || fTor != null) ? Boolean.FALSE : null);
            setRisk(3, isHosting ? Boolean.TRUE
                    : (typeRaw != null || fDatacenter != null) ? Boolean.FALSE : null);
            setRisk(4, blackboxY);
            dnsblAnsweredCount = dnsblAnswered[0];
            dnsblHits = blacklistSrc.length() == 0 ? 0 : blacklistSrc.toString().split("、").length;
            setRisk(5, blacklist); // v67 第六项真黑名单（DNSBL）
        }).start();
    }

    // ---- 泄露检测：DNS 解析器出口 + STUN 映射（WebRTC 等价）----
    static class IpBrief {
        String countryCode, country, org, city, error;
    }

    // 轻量 IP 属性查询（ipwho.is + ipapi.is，不占 proxycheck 额度）
    IpBrief queryIpBrief(String ip) {
        IpBrief b = new IpBrief();
        StringBuilder err = new StringBuilder();
        try {
            JSONObject o = new JSONObject(getTextPlain("https://ipwho.is/" + ip));
            if (o.optBoolean("success", false)) {
                b.countryCode = jstr(o, "country_code");
                b.country = jstr(o, "country");
                b.city = jstr(o, "city");
                JSONObject conn = o.optJSONObject("connection");
                if (conn != null) {
                    b.org = jstr(conn, "isp");
                    if (b.org == null) b.org = jstr(conn, "org");
                }
            } else err.append("ipwho.is: ").append(o.toString()).append(" ");
        } catch (Exception e) { err.append("ipwho.is: ").append(e).append(" "); }
        if (b.countryCode == null || b.org == null) {
            try {
                JSONObject o = new JSONObject(getTextPlain("https://api.ipapi.is/?q=" + ip));
                if (b.org == null) b.org = jstr(o, "company");
                if (b.country == null) b.country = jstr(o, "country");
                if (b.city == null) b.city = jstr(o, "city");
            } catch (Exception e) { err.append("ipapi.is: ").append(e).append(" "); }
        }
        if (b.countryCode == null && b.country == null && b.org == null)
            b.error = err.toString().trim();
        return b;
    }

    static boolean isCnCarrier(String org) {
        if (org == null) return false;
        String o = org.toLowerCase(Locale.US);
        return o.contains("china mobile") || o.contains("china telecom")
                || o.contains("china unicom") || o.contains("cmcc")
                || o.contains("移动") || o.contains("电信") || o.contains("联通");
    }

    List<String> systemDnsServers() {
        List<String> out = new ArrayList<>();
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            Network n = cm.getActiveNetwork();
            LinkProperties lp = n == null ? null : cm.getLinkProperties(n);
            if (lp != null) for (InetAddress a : lp.getDnsServers()) out.add(a.getHostAddress());
        } catch (Exception ignored) {}
        return out;
    }

    // DNS TXT 查询 o-o.myaddr.l.google.com，返回解析器出口 IP（可多个）
    List<String> queryResolverIps() throws Exception {
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                return queryTxtDnsResolver();
            } catch (Exception e) {
                // DnsResolver 失败时回退手工 DNS 查询，并把原因带上
                try {
                    return queryTxtManual();
                } catch (Exception e2) {
                    throw new Exception("DnsResolver: " + e + "；手工查询: " + e2);
                }
            }
        }
        return queryTxtManual();
    }

    List<String> queryTxtDnsResolver() throws Exception {
        // DnsResolver 公开 API 只有 TYPE_A/AAAA，TXT 用 rawQuery 传 type=16，拿原始响应包自己解析
        final List<String> result = new ArrayList<>();
        final String[] error = new String[1];
        CountDownLatch latch = new CountDownLatch(1);
        DnsResolver.getInstance().rawQuery(null, "o-o.myaddr.l.google.com",
                DnsResolver.CLASS_IN, 16, DnsResolver.FLAG_EMPTY,
                r -> new Thread(r).start(), new CancellationSignal(),
                new DnsResolver.Callback<byte[]>() {
                    @Override public void onAnswer(byte[] answer, int rcode) {
                        try {
                            if (rcode != 0) error[0] = "DNS rcode=" + rcode;
                            else result.addAll(parseDnsTxt(answer, answer.length));
                        } catch (Exception e) { error[0] = String.valueOf(e); }
                        latch.countDown();
                    }
                    @Override public void onError(DnsResolver.DnsException e) {
                        error[0] = String.valueOf(e);
                        latch.countDown();
                    }
                });
        if (!latch.await(8, TimeUnit.SECONDS)) throw new Exception("DNS TXT 查询超时（8 秒）");
        if (result.isEmpty())
            throw new Exception(error[0] != null ? error[0] : "TXT 返回为空");
        return result;
    }

    // API <29 或 DnsResolver 失败时：向系统 DNS 服务器手工发 DNS TXT 查询包
    List<String> queryTxtManual() throws Exception {
        List<String> servers = systemDnsServers();
        if (servers.isEmpty()) throw new Exception("拿不到系统 DNS 服务器地址");
        Exception last = null;
        for (String server : servers) {
            DatagramSocket sock = null;
            try {
                byte[] q = buildDnsQuery("o-o.myaddr.l.google.com", 16);
                InetAddress addr = InetAddress.getByName(server);
                sock = new DatagramSocket();
                sock.setSoTimeout(4000);
                sock.send(new DatagramPacket(q, q.length, addr, 53));
                byte[] buf = new byte[2048];
                DatagramPacket resp = new DatagramPacket(buf, buf.length);
                sock.receive(resp);
                List<String> ips = parseDnsTxt(resp.getData(), resp.getLength());
                if (!ips.isEmpty()) return ips;
                last = new Exception("DNS " + server + " 返回无 TXT");
            } catch (Exception e) {
                last = new Exception("DNS " + server + ": " + e);
            } finally {
                if (sock != null) sock.close();
            }
        }
        throw last != null ? last : new Exception("手工 DNS 查询失败");
    }

    static byte[] buildDnsQuery(String name, int type) {
        java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
        int id = (int) (Math.random() * 65535);
        out.write(id >> 8); out.write(id & 0xFF);
        out.write(0x01); out.write(0x00); // RD
        out.write(0); out.write(1);       // QDCOUNT
        out.write(0); out.write(0);
        out.write(0); out.write(0);
        out.write(0); out.write(0);
        for (String label : name.split("\\.")) {
            out.write(label.length());
            for (char c : label.toCharArray()) out.write(c);
        }
        out.write(0);
        out.write(type >> 8); out.write(type & 0xFF);
        out.write(0); out.write(1); // CLASS IN
        return out.toByteArray();
    }

    static int skipDnsName(byte[] d, int pos) {
        while (pos < d.length) {
            int len = d[pos] & 0xFF;
            if (len == 0) return pos + 1;
            if ((len & 0xC0) == 0xC0) return pos + 2; // 压缩指针
            pos += 1 + len;
        }
        return pos;
    }

    static List<String> parseDnsTxt(byte[] d, int len) throws Exception {
        if (len < 12) throw new Exception("DNS 响应太短");
        int qd = ((d[4] & 0xFF) << 8) | (d[5] & 0xFF);
        int an = ((d[6] & 0xFF) << 8) | (d[7] & 0xFF);
        int pos = 12;
        for (int i = 0; i < qd; i++) {
            pos = skipDnsName(d, pos);
            pos += 4;
        }
        List<String> out = new ArrayList<>();
        for (int i = 0; i < an && pos < len; i++) {
            pos = skipDnsName(d, pos);
            if (pos + 10 > len) break;
            int type = ((d[pos] & 0xFF) << 8) | (d[pos + 1] & 0xFF);
            int rdlen = ((d[pos + 8] & 0xFF) << 8) | (d[pos + 9] & 0xFF);
            pos += 10;
            if (type == 16) {
                int end = Math.min(len, pos + rdlen);
                int j = pos;
                while (j < end) {
                    int slen = d[j] & 0xFF;
                    if (j + 1 + slen > end) break;
                    String txt = new String(d, j + 1, slen, "UTF-8").trim();
                    if (txt.matches("[0-9a-fA-F:.]+")) out.add(txt);
                    j += 1 + slen;
                }
            }
            pos += rdlen;
        }
        return out;
    }

    // STUN Binding 请求，返回映射地址 IP:port；自己实现，不引库
    String stunMappedAddress() throws Exception {
        String[][] servers = {
            {"stun.l.google.com", "19302"},
            {"stun1.l.google.com", "19302"},
            {"stun.cloudflare.com", "3478"},
            {"global.stun.twilio.com", "3478"},
            {"stun.nextcloud.com", "443"},
            {"stun.sipgate.net", "3478"},
            {"stun.l.google.com", "5349"},
            {"stun.cloudflare.com", "5349"},
            {"global.stun.twilio.com", "5349"},
        };
        StringBuilder errors = new StringBuilder();
        for (String[] sv : servers) {
            for (int attempt = 0; attempt < 1; attempt++) {
                DatagramSocket sock = null;
                try {
                    byte[] req = new byte[20];
                    req[0] = 0; req[1] = 1;          // Binding Request
                    req[2] = 0; req[3] = 0;          // length
                    req[4] = 0x21; req[5] = 0x12;    // magic cookie
                    req[6] = (byte) 0xA4; req[7] = 0x42;
                    new java.security.SecureRandom().nextBytes(req);
                    // nextBytes 覆盖了头部，重新写回
                    req[0] = 0; req[1] = 1; req[2] = 0; req[3] = 0;
                    req[4] = 0x21; req[5] = 0x12; req[6] = (byte) 0xA4; req[7] = 0x42;
                    InetAddress addr = InetAddress.getByName(sv[0]);
                    sock = new DatagramSocket();
                    sock.setSoTimeout(1800);
                    sock.send(new DatagramPacket(req, req.length, addr, Integer.parseInt(sv[1])));
                    byte[] buf = new byte[1024];
                    DatagramPacket resp = new DatagramPacket(buf, buf.length);
                    sock.receive(resp);
                    String mapped = parseStun(resp.getData(), resp.getLength());
                    if (mapped != null) return mapped;
                    errors.append(sv[0]).append(": 响应无映射地址; ");
                    break;
                } catch (SocketTimeoutException e) {
                    errors.append(sv[0]).append(": 超时; ");
                } catch (Exception e) {
                    errors.append(sv[0]).append(": ").append(e).append("; ");
                    break;
                } finally {
                    if (sock != null) sock.close();
                }
            }
        }
        throw new Exception(errors.toString().trim());
    }

    static String parseStun(byte[] d, int len) {
        if (len < 20) return null;
        int msgLen = ((d[2] & 0xFF) << 8) | (d[3] & 0xFF);
        int pos = 20;
        int end = Math.min(len, 20 + msgLen);
        String fallback = null;
        while (pos + 4 <= end) {
            int type = ((d[pos] & 0xFF) << 8) | (d[pos + 1] & 0xFF);
            int alen = ((d[pos + 2] & 0xFF) << 8) | (d[pos + 3] & 0xFF);
            int v = pos + 4;
            if (v + alen > len) break;
            if ((type == 0x0020 || type == 0x0001) && alen >= 8) {
                int family = d[v + 1] & 0xFF;
                int port = ((d[v + 2] & 0xFF) << 8) | (d[v + 3] & 0xFF);
                if (family == 0x01) { // IPv4
                    int[] ip = new int[4];
                    for (int i = 0; i < 4; i++) ip[i] = d[v + 4 + i] & 0xFF;
                    if (type == 0x0020) { // XOR-MAPPED-ADDRESS
                        port ^= 0x2112;
                        ip[0] ^= 0x21; ip[1] ^= 0x12; ip[2] ^= 0xA4; ip[3] ^= 0x42;
                        return ip[0] + "." + ip[1] + "." + ip[2] + "." + ip[3] + ":" + port;
                    }
                    fallback = ip[0] + "." + ip[1] + "." + ip[2] + "." + ip[3] + ":" + port;
                } else if (family == 0x02 && alen >= 20) { // IPv6
                    byte[] raw = Arrays.copyOfRange(d, v + 4, v + 20);
                    if (type == 0x0020) {
                        byte[] mask = {0x21, 0x12, (byte) 0xA4, 0x42};
                        for (int i = 0; i < 16; i++)
                            raw[i] = (byte) (raw[i] ^ (i < 4 ? mask[i] : d[8 + i - 4]));
                        port ^= 0x2112;
                    }
                    try {
                        return "[" + InetAddress.getByAddress(raw).getHostAddress() + "]:" + port;
                    } catch (Exception ignored) {}
                }
            }
            pos = v + ((alen + 3) / 4) * 4;
        }
        return fallback;
    }

    List<String> localIps() {
        List<String> out = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> ifs = NetworkInterface.getNetworkInterfaces();
            while (ifs.hasMoreElements()) {
                NetworkInterface ni = ifs.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress a = addrs.nextElement();
                    if (a instanceof Inet4Address && !a.isLoopbackAddress())
                        out.add(a.getHostAddress() + "（" + ni.getName() + "）");
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    // v74 本机网卡全局 IPv6（2000::/3）：先看本机有没有，再判泄露
    List<String> localGlobalIpv6() {
        List<String> out = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> ifs = NetworkInterface.getNetworkInterfaces();
            while (ifs.hasMoreElements()) {
                NetworkInterface ni = ifs.nextElement();
                if (!ni.isUp() || ni.isLoopback()) continue;
                Enumeration<InetAddress> addrs = ni.getInetAddresses();
                while (addrs.hasMoreElements()) {
                    InetAddress a = addrs.nextElement();
                    byte[] b = a.getAddress();
                    if (b.length == 16 && (b[0] & 0xE0) == 0x20) // 2000::/3 全局单播
                        out.add(a.getHostAddress() + "（" + ni.getName() + "）");
                }
            }
        } catch (Exception ignored) {}
        return out;
    }

    // v74 DNS 基线：关代理测到的解析器运营商/国家存下，开代理时以「不属于真实运营商」为安全标准
    void saveDnsBaseline(String org, String cc) {
        if (org == null && cc == null) return;
        getSharedPreferences("dns_baseline", MODE_PRIVATE).edit()
                .putString("org", org == null ? "" : org)
                .putString("cc", cc == null ? "" : cc).apply();
    }
    String[] loadDnsBaseline() {
        android.content.SharedPreferences sp = getSharedPreferences("dns_baseline", MODE_PRIVATE);
        String org = sp.getString("org", ""), cc = sp.getString("cc", "");
        return (org.isEmpty() && cc.isEmpty()) ? null : new String[]{org, cc};
    }
    static boolean orgMatches(String a, String b) {
        if (a == null || b == null || a.isEmpty() || b.isEmpty()) return false;
        String x = a.toLowerCase(Locale.US), y = b.toLowerCase(Locale.US);
        return x.contains(y) || y.contains(x)
                || (isCnCarrier(a) && isCnCarrier(b));
    }
    boolean resolverIsCn(String cc, String cname, String asn) {
        return "CN".equalsIgnoreCase(cc == null ? "" : cc)
                || "中国".equals(countryCN(cc, cname)) || isCnCarrier(asn);
    }
    boolean resolverHitsBaseline(String cc, String cname, String asn, String[] baseline) {
        return baseline != null && (orgMatches(asn, baseline[0])
                || (baseline[1].equalsIgnoreCase(cc == null ? "" : cc)
                    && resolverIsCn(cc, cname, asn)));
    }
    boolean singleCnAgain() {
        try {
            IpBrief b = queryIpBrief(queryResolverIps().get(0));
            return resolverIsCn(b.countryCode, b.country, b.org);
        } catch (Exception e) { return false; }
    }
    // v76 少数台命中先复测一轮确认，单轮抽样偶发不翻转结论；复测失败返回 null
    Boolean confirmDnsHit(String[] baseline) {
        DnsLeakResult again = dnsLeakRealTest();
        if (again.resolvers.isEmpty()) return null;
        for (String[] rv : again.resolvers) {
            String cc = rv[1], cname = rv[2], asn = rv[3];
            if (cc == null || asn == null) {
                IpBrief b = queryIpBrief(rv[0]);
                if (cc == null) cc = b.countryCode;
                if (cname == null) cname = b.country;
                if (asn == null) asn = b.org;
            }
            if (baseline != null ? resolverHitsBaseline(cc, cname, asn, baseline)
                    : resolverIsCn(cc, cname, asn)) return Boolean.TRUE;
        }
        return Boolean.FALSE;
    }

    // ---- DNS 真测：bash.ws（唯一 ID + 随机子域名 TXT 原始查询 + 拉解析器列表）----
    // v133 修 fake-ip 冲突：A/AAAA 查询被代理核心本地合成假 IP 拦截、不到权威，
    // bash.ws 只能回 No DNS servers found；TXT(type=16) 不被 fake-ip 拦截，会转发到
    // 真实解析路径。整轮为空换新 ID 重测一轮；仍失败兜底 dnsleak.dev API。
    static class DnsLeakResult {
        List<String[]> resolvers = new ArrayList<>(); // ip, countryCode, countryName, asn/org
        String error;
        String raw;
    }

    // 对一个主机名发 TXT 原始查询，只为触发解析器去权威登记，结果/失败都忽略
    void triggerTxtQuery(String host) {
        if (Build.VERSION.SDK_INT >= 29) {
            try {
                CountDownLatch latch = new CountDownLatch(1);
                DnsResolver.getInstance().rawQuery(null, host,
                        DnsResolver.CLASS_IN, 16, DnsResolver.FLAG_EMPTY,
                        r -> new Thread(r).start(), new CancellationSignal(),
                        new DnsResolver.Callback<byte[]>() {
                            @Override public void onAnswer(byte[] a, int rcode) { latch.countDown(); }
                            @Override public void onError(DnsResolver.DnsException e) { latch.countDown(); }
                        });
                latch.await(6, TimeUnit.SECONDS);
                return;
            } catch (Exception ignored) {}
        }
        // 回退：手工 UDP TXT 到系统 DNS 服务器
        for (String server : systemDnsServers()) {
            DatagramSocket sock = null;
            try {
                byte[] q = buildDnsQuery(host, 16);
                sock = new DatagramSocket();
                sock.setSoTimeout(4000);
                sock.send(new DatagramPacket(q, q.length, InetAddress.getByName(server), 53));
                byte[] buf = new byte[2048];
                sock.receive(new DatagramPacket(buf, buf.length));
                return;
            } catch (Exception ignored) {
            } finally { if (sock != null) sock.close(); }
        }
    }

    void triggerTxtQueries(List<String> hosts) {
        List<Thread> ts = new ArrayList<>();
        for (String host : hosts) {
            Thread t = new Thread(() -> triggerTxtQuery(host));
            t.setDaemon(true);
            ts.add(t);
            t.start();
        }
        for (Thread t : ts) {
            try { t.join(7000); } catch (Exception ignored) {}
        }
    }

    DnsLeakResult dnsLeakBashWs() {
        DnsLeakResult r = new DnsLeakResult();
        try {
            String id = getTextPlain("https://bash.ws/id").trim();
            if (!id.matches("[0-9a-zA-Z]{6,64}"))
                throw new Exception("bash.ws/id 返回异常：" + id);
            // 12 个随机子域名并行 TXT 查询走系统解析路径（绕 fake-ip）
            List<String> hosts = new ArrayList<>();
            java.security.SecureRandom rnd = new java.security.SecureRandom();
            for (int i = 0; i < 12; i++)
                hosts.add((1000000000L + rnd.nextInt(900000000)) + "." + id + ".bash.ws");
            triggerTxtQueries(hosts);
            String body = null;
            for (int k = 0; k < 4; k++) {
                Thread.sleep(k == 0 ? 2000 : 2500);
                body = getTextPlain("https://bash.ws/dnsleak/test/" + id + "?json").trim();
                if (body.startsWith("[")) break;
            }
            r.raw = body;
            if (body == null || !body.startsWith("[")) {
                String msg = body;
                try { msg = new JSONObject(body).optString("error", body); }
                catch (Exception ignored) {}
                r.error = "bash.ws 无结果：" + msg;
                return r;
            }
            JSONArray arr = new JSONArray(body);
            java.util.Set<String> seen = new java.util.LinkedHashSet<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String type = jstr(o, "type");
                if (type != null && !type.equalsIgnoreCase("dns")) continue;
                String ip = jstr(o, "ip");
                if (ip == null || !seen.add(ip)) continue;
                r.resolvers.add(new String[]{ip, jstr(o, "country"),
                        jstr(o, "country_name"), jstr(o, "asn")});
            }
            if (r.resolvers.isEmpty())
                r.error = "bash.ws 返回空解析器列表：" + body;
        } catch (Exception e) {
            r.error = String.valueOf(e);
        }
        return r;
    }

    // 兜底：dnsleak.dev API（/api/new 拿一次性主机名 → TXT 查询 → /api/result）
    DnsLeakResult dnsLeakDev() {
        DnsLeakResult r = new DnsLeakResult();
        try {
            String body = getTextAccept("https://dnsleak.dev/api/new", "application/json").trim();
            List<String> hosts = new ArrayList<>();
            String resultUrl = null;
            if (body.startsWith("{")) {
                JSONObject o = new JSONObject(body);
                JSONArray hs = o.optJSONArray("hostnames");
                if (hs != null) for (int i = 0; i < hs.length(); i++)
                    hosts.add(hs.optString(i));
                resultUrl = jstr(o, "resultUrl");
                if (resultUrl == null && jstr(o, "testId") != null)
                    resultUrl = "https://dnsleak.dev/api/result/" + jstr(o, "testId");
            } else {
                // 纯文本格式兜底解析
                java.util.regex.Matcher m = java.util.regex.Pattern
                        .compile("[\\w-]+\\.t\\.dnsleak\\.dev").matcher(body);
                while (m.find()) hosts.add(m.group());
                m = java.util.regex.Pattern
                        .compile("https://dnsleak\\.dev/api/result/[\\w-]+").matcher(body);
                if (m.find()) resultUrl = m.group();
            }
            hosts.removeIf(h -> h == null || h.isEmpty());
            if (hosts.isEmpty() || resultUrl == null)
                throw new Exception("dnsleak.dev /api/new 返回异常：" + body);
            triggerTxtQueries(hosts);
            String rb = null;
            JSONArray arr = null;
            for (int k = 0; k < 4; k++) {
                Thread.sleep(k == 0 ? 2000 : 2500);
                rb = getTextAccept(resultUrl, "application/json").trim();
                try {
                    arr = rb.startsWith("[") ? new JSONArray(rb)
                            : new JSONObject(rb).optJSONArray("resolvers");
                } catch (Exception ignored) { arr = null; }
                if (arr != null && arr.length() > 0) break;
            }
            r.raw = rb;
            if (arr == null || arr.length() == 0) {
                r.error = "dnsleak.dev 无结果：" + rb;
                return r;
            }
            java.util.Set<String> seen = new java.util.LinkedHashSet<>();
            for (int i = 0; i < arr.length(); i++) {
                JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                String ip = jstr(o, "ip");
                if (ip == null || !seen.add(ip)) continue;
                String org = jstr(o, "org");
                long asnNum = o.optLong("asn", 0);
                String asn = asnNum > 0
                        ? "AS" + asnNum + (org != null ? " " + org : "") : org;
                r.resolvers.add(new String[]{ip, jstr(o, "countryCode"),
                        jstr(o, "country"), asn});
            }
            if (r.resolvers.isEmpty())
                r.error = "dnsleak.dev 返回空解析器列表：" + rb;
        } catch (Exception e) {
            r.error = String.valueOf(e);
        }
        return r;
    }

    DnsLeakResult dnsLeakRealTest() {
        DnsLeakResult r = dnsLeakBashWs();
        if (!r.resolvers.isEmpty()) return r;
        // 整轮为空：换新 ID 重测一轮
        DnsLeakResult again = dnsLeakBashWs();
        if (!again.resolvers.isEmpty()) return again;
        // bash.ws 仍失败：dnsleak.dev 兜底
        DnsLeakResult fb = dnsLeakDev();
        if (!fb.resolvers.isEmpty()) return fb;
        r.error = (r.error == null ? "bash.ws 失败" : r.error)
                + "；备用 dnsleak.dev：" + (fb.error == null ? "无结果" : fb.error);
        return r;
    }

    // ---- WebRTC 真测：内嵌 WebView RTCPeerConnection 收集 ICE candidate ----
    static class RtcCand {
        String type, ip, port, proto, raw;
    }

    List<RtcCand> collectWebRtcCandidates() throws Exception {
        final String html = "<!DOCTYPE html><html><head><meta charset='utf-8'></head><body><script>"
            + "var cands=[],done=false;"
            + "function finish(){if(done)return;done=true;"
            + "try{AndroidRtc.onResult(JSON.stringify(cands));}catch(e){}}"
            + "try{"
            + "var pc=new RTCPeerConnection({iceServers:["
            + "{urls:['stun:stun.l.google.com:19302','stun:stun1.l.google.com:19302',"
            + "'stun:stun2.l.google.com:19302','stun:stun.cloudflare.com:3478',"
            + "'stun:global.stun.twilio.com:3478','stun:stun.nextcloud.com:443',"
            + "'stun:stun.sipgate.net:3478','stun:stun.l.google.com:5349',"
            + "'stun:stun.cloudflare.com:5349']}],iceCandidatePoolSize:4});"
            + "pc.createDataChannel('x');"
            + "pc.onicecandidate=function(e){"
            + "if(!e.candidate){finish();return;}"
            + "var c=e.candidate.candidate||'';"
            + "var p=c.split(' ');"
            + "if(p.length>=8)cands.push({type:p[7],ip:p[4],port:p[5],proto:p[2],raw:c});"
            + "};"
            + "pc.onicegatheringstatechange=function(){"
            + "if(pc.iceGatheringState==='complete')finish();};"
            + "pc.createOffer().then(function(o){return pc.setLocalDescription(o);})"
            + ".catch(function(e){cands.push({type:'error',ip:String(e),port:'',proto:'',raw:''});finish();});"
            + "}catch(e){cands.push({type:'error',ip:String(e),port:'',proto:'',raw:''});finish();}"
            + "setTimeout(finish,7000);"
            + "</script></body></html>";
        rtcResultJson = null;
        rtcLatch = new CountDownLatch(1);
        final CountDownLatch latch = rtcLatch;
        ui.post(() -> {
            try {
                rtcWebView.loadDataWithBaseURL("https://localhost/", html,
                        "text/html", "UTF-8", null);
            } catch (Exception e) {
                rtcResultJson = "[{\"type\":\"error\",\"ip\":\"" + e + "\"}]";
                latch.countDown();
            }
        });
        if (!latch.await(11, TimeUnit.SECONDS))
            throw new Exception("WebView WebRTC 收集超时（11 秒）");
        ui.post(() -> { try { rtcWebView.loadUrl("about:blank"); } catch (Exception ignored) {} });
        List<RtcCand> out = new ArrayList<>();
        if (rtcResultJson == null) return out;
        JSONArray arr = new JSONArray(rtcResultJson);
        java.util.Set<String> seen = new java.util.LinkedHashSet<>();
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.optJSONObject(i);
            if (o == null) continue;
            RtcCand c = new RtcCand();
            c.type = o.optString("type", "?");
            c.ip = o.optString("ip", "");
            c.port = o.optString("port", "");
            c.proto = o.optString("proto", "");
            c.raw = o.optString("raw", "");
            String key = c.type + "|" + c.ip + "|" + c.port + "|" + c.proto;
            if (seen.add(key)) out.add(c);
        }
        return out;
    }

    // 私网/假 IP/CGNAT/mDNS 不算公网泄露地址
    static boolean isPrivateOrFake(String ip) {
        if (ip == null || ip.isEmpty()) return true;
        String s = ip.trim().toLowerCase(Locale.US);
        if (s.endsWith(".local")) return true;
        if (s.startsWith("::ffff:")) s = s.substring(7);
        if (s.contains(":")) { // IPv6
            return s.equals("::1") || s.startsWith("fe8") || s.startsWith("fe9")
                    || s.startsWith("fea") || s.startsWith("feb")
                    || s.startsWith("fc") || s.startsWith("fd") || s.startsWith("::");
        }
        String[] p = s.split("\\.");
        if (p.length != 4) return true;
        try {
            int a = Integer.parseInt(p[0]), b = Integer.parseInt(p[1]);
            if (a == 10 || a == 127 || a == 0) return true;
            if (a == 172 && b >= 16 && b <= 31) return true;
            if (a == 192 && b == 168) return true;
            if (a == 169 && b == 254) return true;
            if (a == 198 && (b == 18 || b == 19)) return true; // fake-ip 198.18.0.0/15
            if (a == 100 && b >= 64 && b <= 127) return true;  // CGNAT
            if (a >= 240) return true;
        } catch (Exception e) { return true; }
        return false;
    }

    // v63 每次检测完成按代理开/关保存本次结果（状态+关键IP），供泄露页两列对比
    void saveLeakCompare(boolean vpn, int dnsState, String dnsIp,
                         int rtcState, String rtcIp, int ipv6State, String ipv6Ip) {
        try {
            JSONObject root = new JSONObject();
            root.put("dns", leakCompareItem(vpn, dnsState, dnsIp));
            root.put("rtc", leakCompareItem(vpn, rtcState, rtcIp));
            root.put("ipv6", leakCompareItem(vpn, ipv6State, ipv6Ip));
            String json = root.toString();
            if (vpn) leakCompareOn = json; else leakCompareOff = json;
            getSharedPreferences("leak_compare", MODE_PRIVATE).edit()
                    .putString(vpn ? "on" : "off", json).apply();
            notifyUi("leak");
        } catch (Exception ignored) {}
    }
    JSONObject leakCompareItem(boolean vpn, int state, String ip) throws Exception {
        JSONObject o = new JSONObject();
        o.put("s", state);
        o.put("ip", ip == null ? "" : ip);
        // 未开代理的无法判定本质是基线，不写成警告
        o.put("t", !vpn && state == 5 ? "基线"
                : state == 1 ? "未见泄露" : state == 2 ? "泄露"
                : state == 3 ? "警告" : "无法判定");
        return o;
    }

    void runLeakCheck() {
        if (leakRunning) return;
        leakRunning = true;
        setLeakRunning(true);
        dnsShield.setState(4);
        rtcShield.setState(4);
        ipv6Shield.setState(4);
        dnsVerdictText.setText("检测中…");
        dnsVerdictText.setTextColor(MUTED);
        rtcVerdictText.setText("检测中…");
        rtcVerdictText.setTextColor(MUTED);
        leakDnsText.setText("检测中…");
        leakDnsList.setText("");
        leakDnsList.setVisibility(View.GONE);
        dnsListToggle.setVisibility(View.GONE);
        leakWebrtcText.setText("检测中…");
        ipv6VerdictText.setText("检测中…");
        ipv6VerdictText.setTextColor(MUTED);
        leakIpv6Text.setText("检测中…");
        final boolean vpn = isVpnOn();
        new Thread(() -> {
            String dnsVerdict = "未知", rtcVerdict = "未知", ipv6Verdict = "未知";
            // v63 对比保存用：三项状态与关键 IP
            int dnsState = 5, rtcState = 5, ipv6State = 5;
            String dnsKeyIp = "", rtcKeyIp = "", ipv6KeyIp = "";
            // ---- DNS 真测（bash.ws）+ o-o.myaddr 抽样一台 ----
            {
                DnsLeakResult real = dnsLeakRealTest();
                // 抽样一台（原有）
                String singleInfo = "";
                boolean singleCn = false;
                try {
                    List<String> resolvers = queryResolverIps();
                    String rip = resolvers.get(0);
                    if (dnsKeyIp.isEmpty()) dnsKeyIp = rip;
                    IpBrief b = queryIpBrief(rip);
                    String countryShow = countryCN(b.countryCode, b.country);
                    singleCn = "CN".equalsIgnoreCase(b.countryCode == null ? "" : b.countryCode)
                            || "中国".equals(countryShow) || isCnCarrier(b.org);
                    singleInfo = "\n抽样一台解析器：" + String.join(", ", resolvers)
                            + "（" + (countryShow == null ? "未知" : countryShow)
                            + " · " + (b.org == null ? "运营商未知" : b.org) + "）";
                } catch (Exception e) {
                    singleInfo = "\n抽样一台失败：" + e;
                }

                int color;
                StringBuilder sb = new StringBuilder();
                CharSequence dnsListText = "";
                if (!real.resolvers.isEmpty()) {
                    dnsKeyIp = real.resolvers.get(0)[0];
                    int cnCount = 0, baselineCount = 0;
                    List<String[]> orgPairs = new ArrayList<>();
                    String[] baseline = loadDnsBaseline();
                    List<String> lines = new ArrayList<>();
                    List<Boolean> lineCn = new ArrayList<>();
                    for (String[] rv : real.resolvers) {
                        String ip = rv[0];
                        String cc = rv[1], cname = rv[2], asn = rv[3];
                        IpBrief b = null;
                        if (cc == null || asn == null) {
                            b = queryIpBrief(ip);
                            if (cc == null) cc = b.countryCode;
                            if (cname == null) cname = b.country;
                            if (asn == null) asn = b.org;
                        }
                        boolean cn = resolverIsCn(cc, cname, asn);
                        if (cn) cnCount++;
                        if (asn != null && !asn.isEmpty())
                            orgPairs.add(new String[]{asn, cc});
                        if (resolverHitsBaseline(cc, cname, asn, baseline))
                            baselineCount++;
                        String cs = countryCN(cc, cname);
                        String flag = (cc != null && cc.length() == 2
                                && cc.toUpperCase(Locale.US).matches("[A-Z]{2}"))
                                ? flagEmoji(cc) : "❓";
                        lines.add((cn ? "⚠ " : "") + flag + " " + ip + "（"
                                + (cs == null ? "国家未知" : cs)
                                + (asn == null ? "" : " · " + asn) + "）");
                        lineCn.add(cn);
                    }
                    sb.append("检测到解析器 ").append(real.resolvers.size()).append(" 台");
                    SpannableStringBuilder ssb = new SpannableStringBuilder();
                    for (int i = 0; i < lines.size(); i++) {
                        int start = ssb.length();
                        if (i > 0) ssb.append("\n");
                        ssb.append(lines.get(i));
                        if (lineCn.get(i)) ssb.setSpan(
                                new ForegroundColorSpan(RED), start, ssb.length(),
                                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                    dnsListText = ssb;
                    if (!vpn) {
                        // v76 基线取出现最多的运营商，不再被随机排第一的解析器覆盖
                        String modeOrg = null, modeCc = null; int modeN = 0;
                        for (String[] p : orgPairs) {
                            int n = 0;
                            for (String[] q : orgPairs)
                                if (orgMatches(p[0], q[0])) n++;
                            if (n > modeN) { modeN = n; modeOrg = p[0]; modeCc = p[1]; }
                        }
                        if (modeOrg != null) saveDnsBaseline(modeOrg, modeCc);
                        dnsVerdict = "未开代理，已存真实运营商基线";
                        color = 0xFFC7D3E0;
                    } else {
                        // v76 定死规则：命中占多数直接判泄露；少数台命中复测一轮，
                        // 复测再现才判泄露，偶发不翻转；没基线也没见国内解析器就是未见泄露
                        int total = real.resolvers.size();
                        int hit = baseline != null ? baselineCount : cnCount;
                        Boolean confirmed = hit == 0 ? Boolean.FALSE
                                : hit * 2 > total ? Boolean.TRUE
                                : confirmDnsHit(baseline);
                        if (confirmed == null) {
                            dnsVerdict = "无法判定（抽样见国内解析器，复测失败）";
                            color = 0xFFC7D3E0;
                        } else if (confirmed) {
                            dnsVerdict = baseline != null
                                    ? "DNS 泄露（解析器属于真实运营商）"
                                    : "DNS 泄露（国内解析器）";
                            color = RED;
                        } else {
                            if (hit > 0) sb.append("（抽样见 ").append(hit)
                                    .append(" 台国内解析器，复测未再现）");
                            dnsVerdict = baseline != null
                                    ? "解析器不属于真实运营商"
                                    : "未见国内解析器";
                            color = GREEN;
                        }
                    }
                } else {
                    // 真测服务不可用：显示完整错误，退回单点判定，不编
                    sb.append("DNS 检测失败：").append(real.error == null ? "未知错误" : real.error);
                    if (!vpn) {
                        dnsVerdict = "未开代理，DNS 走国内属正常";
                        color = 0xFFC7D3E0;
                    } else if (singleCn && singleCnAgain()) {
                        // v76 单台抽样连测两次都在国内才判泄露，一次偶发不翻转
                        dnsVerdict = "DNS 泄露（抽样解析器在国内）";
                        color = RED;
                    } else {
                        dnsVerdict = "无法判定（检测失败，看抽样一台）";
                        color = 0xFFC7D3E0;
                    }
                }
                sb.append(singleInfo);
                List<String> sys = systemDnsServers();
                if (!sys.isEmpty()) sb.append("\n系统 DNS：").append(String.join(", ", sys));
                final String text = sb.toString();
                final CharSequence listText = dnsListText;
                final int resolverCount = real.resolvers.size();
                final int c = color;
                final String verdict = dnsVerdict;
                final int state = c == RED ? 2 : c == GREEN ? 1
                        : c == AMBER ? 3 : 5;
                dnsState = state;
                ui.post(() -> {
                    leakDnsText.setText(text);
                    leakDnsList.setText(listText);
                    leakDnsList.setVisibility(View.GONE);
                    if (listText.length() == 0) {
                        dnsListToggle.setVisibility(View.GONE);
                    } else {
                        dnsListToggle.setText("展开解析器（" + resolverCount + " 台）▾");
                        dnsListToggle.setVisibility(View.VISIBLE);
                    }
                    dnsVerdictText.setText(verdict);
                    dnsVerdictText.setTextColor(c);
                    dnsShield.setState(state);
                });
            }

            // ---- WebRTC 真测（WebView ICE）+ 原生 STUN 并行补充 ----
            {
                final String[] nativeMapped = new String[1];
                final String[] nativeError = new String[1];
                Thread nativeThread = new Thread(() -> {
                    try { nativeMapped[0] = stunMappedAddress(); }
                    catch (Exception e) { nativeError[0] = String.valueOf(e); }
                });
                nativeThread.setDaemon(true);
                nativeThread.start();

                List<RtcCand> cands = null;
                String rtcError = null;
                try {
                    cands = collectWebRtcCandidates();
                } catch (Exception e) {
                    rtcError = String.valueOf(e);
                }
                try { nativeThread.join(20000); } catch (Exception ignored) {}

                // 收集公网候选地址（srflx/relay/host 里的公网 IP）
                java.util.Set<String> publicCands = new java.util.LinkedHashSet<>();
                List<String> candLines = new ArrayList<>();
                String jsError = null;
                if (cands != null) {
                    for (RtcCand cd : cands) {
                        if ("error".equals(cd.type)) { jsError = cd.ip; continue; }
                        candLines.add(cd.type + " " + cd.ip + ":" + cd.port
                                + " " + cd.proto);
                        if (!isPrivateOrFake(cd.ip)) publicCands.add(cd.ip);
                    }
                }
                // 原生 STUN 映射也算一个公网候选来源
                String nativeIp = null;
                if (nativeMapped[0] != null) {
                    String m = nativeMapped[0];
                    nativeIp = m.contains("]:")
                            ? m.substring(1, m.indexOf("]:"))
                            : m.substring(0, m.lastIndexOf(':'));
                    if (!isPrivateOrFake(nativeIp)) publicCands.add(nativeIp);
                }

                int color;
                List<String> cnIps = new ArrayList<>();
                List<String> otherForeign = new ArrayList<>();
                StringBuilder detail = new StringBuilder();
                for (String ip : publicCands) {
                    if (ip.equals(publicIp)) continue;
                    IpBrief b = queryIpBrief(ip);
                    boolean cn = "CN".equalsIgnoreCase(b.countryCode == null ? "" : b.countryCode)
                            || isCnCarrier(b.org);
                    String cs = countryCN(b.countryCode, b.country);
                    detail.append("\n候选 ").append(ip).append("：")
                          .append(cs == null ? "国家未知" : cs)
                          .append(" · ").append(b.org == null ? "运营商未知" : b.org)
                          .append(b.error != null ? "（属性查询失败：" + b.error + "）" : "");
                    if (cn) cnIps.add(ip); else otherForeign.add(ip);
                }

                boolean hasAnyCand = !candLines.isEmpty() || nativeMapped[0] != null;
                if (!vpn) {
                    rtcVerdict = hasAnyCand
                            ? "未开代理，候选地址即自家网络"
                            : "未开代理，无 ICE 候选";
                    color = 0xFFC7D3E0;
                } else if (!cnIps.isEmpty()) {
                    rtcVerdict = "WebRTC 泄露（真实 IP " + String.join(", ", cnIps) + "）";
                    color = RED;
                } else if (!hasAnyCand) {
                    rtcVerdict = "无 ICE 候选（UDP 可能被拦）";
                    color = 0xFFC7D3E0;
                } else if (!otherForeign.isEmpty()) {
                    rtcVerdict = "候选与代理出口不同，但不在国内";
                    color = AMBER;
                } else {
                    rtcVerdict = "只有代理出口/假 IP，未暴露";
                    color = GREEN;
                }

                StringBuilder sb = new StringBuilder();
                if (!candLines.isEmpty())
                    sb.append("ICE 候选 ").append(candLines.size()).append(" 个：\n")
                      .append(String.join("\n", candLines));
                else
                    sb.append("ICE 候选：无");
                if (rtcError != null) sb.append("\nWebView 检测失败：").append(rtcError);
                if (jsError != null) sb.append("\nWebView JS 错误：").append(jsError);
                sb.append("\n原生 STUN：").append(nativeMapped[0] != null
                        ? nativeMapped[0]
                        : "无响应（" + nativeError[0] + "）");
                if (publicIp != null) sb.append("\n公网出口：").append(publicIp);
                sb.append(detail);
                List<String> locals = localIps();
                if (!locals.isEmpty()) // v74 本机网卡是 App 读网卡，非 WebRTC 暴露
                    sb.append("\n本机网卡（仅供参考）：").append(String.join(", ", locals));
                sb.append("\n说明：App 内 WebRTC 与浏览器结果可能不同，浏览器需另测。");
                final String text = sb.toString();
                final int c = color;
                final String verdict = rtcVerdict;
                final int state = c == RED ? 2 : c == GREEN ? 1
                        : c == AMBER ? 3 : 5;
                rtcState = state;
                rtcKeyIp = !cnIps.isEmpty() ? cnIps.get(0)
                        : !publicCands.isEmpty() ? publicCands.iterator().next()
                        : nativeIp != null ? nativeIp : "";
                ui.post(() -> {
                    leakWebrtcText.setText(text);
                    rtcVerdictText.setText(verdict);
                    rtcVerdictText.setTextColor(c);
                    rtcShield.setState(state);
                });
            }


            // ---- IPv6 判定 v74：先查本机网卡全局 IPv6，再看出口 ----
            {
                List<String> localV6 = localGlobalIpv6();
                Ipv6Result r = fetchPublicIpv6();
                updateIpv6Row(r);
                int color;
                StringBuilder sb = new StringBuilder();
                if (localV6.isEmpty()) {
                    ipv6Verdict = "本机无 IPv6";
                    color = GREEN;
                    sb.append("本机网卡无全局 IPv6（2000::/3），无从泄露");
                    if (r.error != null) sb.append("\n技术详情：").append(r.error);
                } else if (r.addr == null) {
                    sb.append("本机有 IPv6：").append(String.join(", ", localV6));
                    if (vpn) {
                        ipv6Verdict = "IPv6 被代理拦截";
                        color = GREEN;
                        sb.append("\n纯 IPv6 出口探测不通，已被代理拦截");
                    } else {
                        ipv6Verdict = "无法判定（探测出错）";
                        color = AMBER;
                        sb.append("\n纯 IPv6 出口探测不通");
                    }
                    if (r.error != null) sb.append("\n技术详情：").append(r.error);
                } else {
                    IpBrief b = r.brief;
                    String cs = b == null ? null : countryCN(b.countryCode, b.country);
                    boolean cn = b != null && ("CN".equalsIgnoreCase(
                            b.countryCode == null ? "" : b.countryCode)
                            || "中国".equals(cs) || isCnCarrier(b.org));
                    sb.append("本机 IPv6：").append(String.join(", ", localV6));
                    sb.append("\n公网 IPv6：").append(r.addr)
                      .append("（来源 ").append(r.source).append("）");
                    sb.append("\n地区：").append(cs == null ? "未知" : cs)
                      .append(b != null && b.city != null ? " · " + cityCN(b.city) : "");
                    sb.append("\n运营商：").append(b == null || b.org == null ? "未知" : b.org);
                    if (publicIp != null) sb.append("\nIPv4 出口：").append(publicIp);
                    if (b != null && b.error != null)
                        sb.append("\n技术详情：属性查询 ").append(b.error);
                    if (!vpn) {
                        ipv6Verdict = "未开代理，IPv6 属自家网络";
                        color = 0xFFC7D3E0;
                    } else if (b == null || b.countryCode == null) {
                        ipv6Verdict = "无法判定（探测出错）";
                        color = AMBER;
                    } else if (publicCountryCode != null
                            && b.countryCode.equalsIgnoreCase(publicCountryCode) && !cn) {
                        ipv6Verdict = "IPv6 与代理出口同国";
                        color = GREEN;
                    } else {
                        ipv6Verdict = "IPv6 泄露（出口不属代理：" + r.addr + "）";
                        color = RED;
                    }
                }
                final String text = sb.toString();
                final int c = color;
                final String verdict = ipv6Verdict;
                final int state = c == RED ? 2 : c == GREEN ? 1
                        : c == AMBER ? 3 : 5;
                ipv6State = state;
                ipv6KeyIp = r.addr == null ? "无" : r.addr;
                ui.post(() -> {
                    leakIpv6Text.setText(text);
                    ipv6VerdictText.setText(verdict);
                    ipv6VerdictText.setTextColor(c);
                    ipv6Shield.setState(state);
                });
            }

            leakSummary = "泄露检测 DNS：" + dnsVerdict + " · WebRTC：" + rtcVerdict
                    + " · IPv6：" + ipv6Verdict;
            saveLeakCompare(vpn, dnsState, dnsKeyIp, rtcState, rtcKeyIp, ipv6State, ipv6KeyIp);
            leakRunning = false;
            leakDone = true;
            notifyUi("leak"); // v75 完成即按当前三项重算顶部结论，不留上次
            ui.post(() -> setLeakRunning(false));
        }).start();
    }

    void setPhase(String s) { ui.post(() -> phaseText.setText(s)); }
    void setGauge(double mbps) { ui.post(() -> gauge.setSpeed(mbps)); }
    void showError(String s) { ui.post(() -> errorText.setText(s)); }

    void cancelTest() {
        if (!running || cancelled) return; // v43 防重复取消
        cancelled = true;
        for (HttpURLConnection c : activeConns) {
            try { c.disconnect(); } catch (Exception ignored) {}
        }
        setPhase("正在取消…");
    }

    synchronized void startTest() {
        if (running) return; // v43 防重复启动：连点不重复开轮、不误取消
        running = true;
        cancelled = false;
        final boolean vpn = isVpnOn();
        setStartRunning(true);
        errorText.setText("");
        gauge.setSpeed(-1); gauge.mb = 0;
        gauge.setTesting(true);
        lastResult = "";
        refreshCopyIcons();
        downText.setText("--"); upText.setText("--");
        pingText.setText("--"); jitterText.setText("--");
        pingText.setTextColor(ON_SURFACE); jitterText.setTextColor(ON_SURFACE);
        refreshNet(); // v134 测速不触发 IP 检测，断开与检测页首卡关联
        new Thread(() -> runSmart(vpn)).start();
    }

    double median(List<Double> list) {
        List<Double> s = new ArrayList<>(list);
        Collections.sort(s);
        int n = s.size();
        if (n == 0) return -1;
        return n % 2 == 1 ? s.get(n / 2) : (s.get(n / 2 - 1) + s.get(n / 2)) / 2.0;
    }

    // v153 真实化（Reed 定真实优先）：抖动不剔慢样本，全部相邻差平均。
    // 偶发卡顿的 800ms+ 样本如实拉高抖动，不再藏掉；旧 v74 剔除口径偏乐观已废。
    double jitterOf(List<Double> samples) {
        if (samples.size() < 2) return -1;
        double sum = 0;
        for (int i = 1; i < samples.size(); i++)
            sum += Math.abs(samples.get(i) - samples.get(i - 1));
        return sum / (samples.size() - 1);
    }

    // 延迟：HEAD 请求，不读 body，2xx/3xx 都算通；单次失败不中断整轮
    double[] measureLatency(Node node, Err errors) throws Exception {
        List<Double> samples = new ArrayList<>();
        int fails = 0;
        for (int i = 0; i < 21 && !cancelled; i++) {
            HttpURLConnection c = null;
            try {
                long t0 = System.nanoTime();
                c = open(node.latencyUrl, 5000, 5000);
                c.setRequestMethod("HEAD");
                c.setInstanceFollowRedirects(false);
                int code = c.getResponseCode();
                double ms = (System.nanoTime() - t0) / 1e6;
                if (code >= 400) throw new Exception("HTTP " + code);
                if (i > 0) samples.add(ms);
            } catch (Exception e) {
                if (cancelled) break;
                fails++;
                errors.add("延迟请求失败: " + e);
                if (fails >= 5 && samples.size() < 3)
                    throw new Exception("延迟请求连续失败。" + errors);
            } finally {
                // v153 延迟复用连接：不 disconnect，读尽响应回连接池，
                // 后续样本免 TCP/TLS 握手偏差（首样本本就弃掉作预热）。
                // 服务器主动关连接时下一样本新建连接、握手如实计入。
                if (c != null) {
                    activeConns.remove(c);
                    try { InputStream in = c.getInputStream(); byte[] b = new byte[1024];
                          while (in.read(b) > 0) {} in.close(); }
                    catch (Exception ignored) { c.disconnect(); }
                }
            }
            if (!samples.isEmpty()) {
                final double cur = median(samples);
                // v16 抖动跟延迟同批样本实时算；v153 相邻差平均不剔慢样本
                final double curJitter = jitterOf(samples);
                ui.post(() -> {
                    pingText.setText(String.format(Locale.US, "%.0f", cur));
                    pingText.setTextColor(latencyColor(cur));
                    if (curJitter >= 0) {
                        jitterText.setText(String.format(Locale.US, "%.0f", curJitter));
                        jitterText.setTextColor(jitterColor(curJitter));
                    }
                });
            }
        }
        if (cancelled) throw new InterruptedException("已取消");
        if (samples.size() < 5) throw new Exception("延迟样本太少：" + samples.size() + "。" + errors);
        double ping = median(samples);
        return new double[]{ping, jitterOf(samples)}; // v153 相邻差平均不剔慢样本
    }

    // v71 四条路径智能选站：下载/上传 × 国内/代理，全部多站并行探速选最快，
    // 正式测慢站自动切下一名，不钉死单站。旧逻辑根源：国内下载串行探 3 站选一站后
    // 正式测只在报错时切站，站限速（如 TUNA 对江苏移动 6.4 Mbps）整轮低分；
    // 国内上传串行探 5 站每站 2 秒+超时，上传要等很久；代理只探 Cloudflare 通不通，
    // 通了就钉死它慢也不切。
    static class Ranked {
        final Node node; final String name; final String url; final double mbps;
        Ranked(Node n, double m) { node = n; name = n.shortName; url = n.downloadUrl; mbps = m; }
        Ranked(String n, String u, double m) { node = null; name = n; url = u; mbps = m; }
    }

    String stationLabel(Node n) {
        return n.shortName.replace("备用站（", "").replace("）", "");
    }

    // v160 动态多路对齐主流（Ookla 最少 4 路动态扩展、保留单连接模式）：
    // 默认下载 4 路起步按单路速度加路最高 12、上传 4 路起步按速度阶梯扩 6/8；
    // 单线程模式探速与正式测全程 1 路，对比单连接实际速度。好站缓存按模式分开存，
    // 单/多路速度口径不同不混用。
    int threadsFor(int maxThreads) { return singleThread ? 1 : maxThreads; }
    String cacheSuffix() { return singleThread ? "_single" : ""; }
    String modeLabel(String base, Node node) {
        return base + " · " + stationLabel(node) + (singleThread ? " · 单线程" : " · 多线程"); // v166 胶囊只标模式不带数字
    }

    // 并行探下载：所有候选站同时短测 2.5 秒（预热 0.7 秒不计，每站最高 4 路），按速度排序。
    // 并行会分带宽，探速绝对值偏低，但排名反映各站当前快慢；正式测再用慢站切站兜底。
    // 上次好站缓存：正式测成功的站记下（站名|速度|时间），7 天内优先短验，
    // 验过仍快就直接用（省全量探速），验不过再全量并行探——准优先，快靠探站优化。
    void saveStationCache(String key, String name, double mbps) {
        getSharedPreferences("station_cache", MODE_PRIVATE).edit()
                .putString(key, name + "|" + mbps + "|" + System.currentTimeMillis()).apply();
    }

    String[] loadStationCache(String key) {
        String v = getSharedPreferences("station_cache", MODE_PRIVATE).getString(key, "");
        if (v.isEmpty()) return null;
        String[] parts = v.split("\\|");
        if (parts.length != 3) return null;
        try {
            if (System.currentTimeMillis() - Long.parseLong(parts[2]) > 7L * 24 * 3600 * 1000)
                return null;
        } catch (NumberFormatException e) { return null; }
        return parts;
    }

    List<Ranked> probeDownloadParallel(Node[] cands, Err errors, String cacheKey) throws Exception {
        String[] cache = loadStationCache(cacheKey);
        if (cache != null) {
            for (Node cand : cands) {
                if (!stationLabel(cand).equals(cache[0])) continue;
                setPhase("智能选站中（优先验上次好站 " + cache[0] + "）…");
                try {
                    double mbps = measureDownload(cand, new Err(), threadsFor(4), 2000, 500, null);
                    double cachedMbps = Double.parseDouble(cache[1]);
                    if (mbps >= Math.max(80, cachedMbps * 0.6)) {
                        List<Ranked> ranked = new ArrayList<>();
                        ranked.add(new Ranked(cand, mbps));
                        // 其余站作慢站切站备选（未探速，正式测切过去再真测）
                        for (Node other : cands)
                            if (other != cand) ranked.add(new Ranked(other, mbps * 0.4));
                        return ranked;
                    }
                } catch (Exception ignored) {
                    if (cancelled) throw new InterruptedException("已取消");
                }
                break;
            }
        }
        setPhase("智能选站中（并行探速 " + cands.length + " 个下载站，约 4 秒选最快）…");
        final Ranked[] results = new Ranked[cands.length];
        Thread[] ts = new Thread[cands.length];
        for (int i = 0; i < cands.length; i++) {
            final int idx = i;
            ts[i] = new Thread(() -> {
                try {
                    double mbps = measureDownload(cands[idx], new Err(), threadsFor(4), 4000, 1000, null);
                    results[idx] = new Ranked(cands[idx], mbps);
                } catch (Exception e) {
                    if (!cancelled) errors.add(stationLabel(cands[idx]) + " 下载探速失败: " + e);
                }
            });
            ts[i].setDaemon(true);
            ts[i].start();
        }
        for (Thread t : ts) t.join(6000);
        if (cancelled) throw new InterruptedException("已取消");
        List<Ranked> ranked = new ArrayList<>();
        for (Ranked r : results) if (r != null) ranked.add(r);
        ranked.sort((a, b) -> Double.compare(b.mbps, a.mbps));
        return ranked;
    }

    // 并行探上传：所有候选站同时短测 2 秒（预热 0.5 秒不计，每站最高 4 路），按速度排序。
    List<Ranked> probeUploadParallel(String[][] cands, Err errors, String cacheKey) throws Exception {
        String[] cache = loadStationCache(cacheKey);
        if (cache != null) {
            for (String[] cand : cands) {
                if (!cand[0].equals(cache[0])) continue;
                setPhase("智能选站中（优先验上次好站 " + cache[0] + "站）…");
                try {
                    double mbps = measureUpload(cand[1], threadsFor(4), 1800, 400, false, true, null);
                    double cachedMbps = Double.parseDouble(cache[1]);
                    if (mbps >= Math.max(25, cachedMbps * 0.6)) {
                        List<Ranked> ranked = new ArrayList<>();
                        ranked.add(new Ranked(cand[0], cand[1], mbps));
                        for (String[] other : cands)
                            if (other != cand) ranked.add(new Ranked(other[0], other[1], mbps * 0.4));
                        return ranked;
                    }
                } catch (Exception ignored) {
                    if (cancelled) throw new InterruptedException("已取消");
                }
                break;
            }
        }
        setPhase("智能选站中（并行探速 " + cands.length + " 个上传站，约 4 秒选最快）…");
        final Ranked[] results = new Ranked[cands.length];
        Thread[] ts = new Thread[cands.length];
        for (int i = 0; i < cands.length; i++) {
            final int idx = i;
            ts[i] = new Thread(() -> {
                try {
                    double mbps = measureUpload(cands[idx][1], threadsFor(4), 3500, 800, false, true, null);
                    results[idx] = new Ranked(cands[idx][0], cands[idx][1], mbps);
                } catch (Exception e) {
                    if (!cancelled) errors.add(cands[idx][0] + " 上传探速失败: " + e);
                }
            });
            ts[i].setDaemon(true);
            ts[i].start();
        }
        for (Thread t : ts) t.join(6000);
        if (cancelled) throw new InterruptedException("已取消");
        List<Ranked> ranked = new ArrayList<>();
        for (Ranked r : results) if (r != null) ranked.add(r);
        ranked.sort((a, b) -> Double.compare(b.mbps, a.mbps));
        return ranked;
    }

    // 慢站切站阈值：正式测前段平均速度低于探速的 45%（且下一名探速明显更快）判站变慢切站；
    // 探速本身就慢（全站都慢）时不切，避免无谓重测浪费时间。返回 0 = 不启用。
    double slowAbortThreshold(List<Ranked> ranked, int idx) {
        if (idx + 1 >= ranked.size()) return 0;
        double cur = ranked.get(idx).mbps, next = ranked.get(idx + 1).mbps;
        if (cur < 30 || next < 20) return 0;
        return Math.min(cur * 0.45, next * 0.75);
    }

    void runSmart(boolean vpn) {
        try {
            Node[] cands;
            String base;
            if (vpn) {
                // 代理下载：Cloudflare 与两个洛杉矶备用站并行探速选最快，不再通了就钉死
                cands = new Node[]{NODES[0], FALLBACK_NODES[0], FALLBACK_NODES[1]};
                base = "代理测速";
            } else {
                // 国内下载：腾讯/阿里/清华/华为/南大镜像并行探速选最快
                cands = new Node[NODES.length - 1];
                System.arraycopy(NODES, 1, cands, 0, cands.length);
                base = "本地测速";
            }
            ui.post(() -> modeText.setText(base + " · 智能选站中"));
            Err probeErr = new Err();
            List<Ranked> ranked = probeDownloadParallel(cands, probeErr,
                    vpn ? "down_proxy" + cacheSuffix() : "down_domestic" + cacheSuffix());
            if (ranked.isEmpty())
                throw new Exception((vpn ? "代理" : "本地") + "下载站都探不通。" + probeErr);
            runTest(ranked, vpn, base);
        } catch (InterruptedException e) {
            running = false;
            setPhase("已取消");
            ui.post(() -> { gauge.setTesting(false); setStartRunning(false); });
        } catch (Exception e) {
            running = false;
            setPhase("测速失败");
            showError("错误：" + e);
            ui.post(() -> { gauge.setTesting(false); setStartRunning(false); });
        }
    }

    void runTest(List<Ranked> ranked, boolean vpn, String base) {
        lastDownLanes = 0; lastUpLanes = 0; // v166 新一轮清旧路数，切站重测以成功轮为准
        Err errors = new Err();
        double ping = -1, jitter = -1, down = -1, up = -1;
        Node node = ranked.get(0).node;
        String mode = modeLabel(base, node);
        try {
            // 延迟在选中的下载站上测；该站延迟测不通就顺位换下一名
            Exception lastPingErr = null;
            for (int i = 0; i < ranked.size(); i++) {
                node = ranked.get(i).node;
                mode = modeLabel(base, node);
                final String m0 = mode;
                ui.post(() -> modeText.setText(m0));
                setPhase("测延迟中（" + node.name + "）…");
                try {
                    double[] pj = measureLatency(node, errors);
                    ping = pj[0]; jitter = pj[1];
                    lastPingErr = null;
                    break;
                } catch (Exception e) {
                    if (cancelled) throw e;
                    lastPingErr = e;
                    errors.add(stationLabel(node) + " 延迟测不通，换下一站: " + e);
                }
            }
            if (lastPingErr != null) throw lastPingErr;
            final double fp = ping, fj = jitter;
            ui.post(() -> {
                pingText.setText(String.format(Locale.US, "%.0f", fp));
                pingText.setTextColor(latencyColor(fp));
                jitterText.setText(String.format(Locale.US, "%.0f", fj));
                jitterText.setTextColor(jitterColor(fj));
            });

            // 下载正式测：按探速排名依次试，报错或明显变慢（低于探速 45%）自动切下一名，
            // 最多试 3 个站，不让单站限速拖完整轮。
            Exception lastDownErr = null;
            int downAttempts = Math.min(3, ranked.size());
            for (int i = 0; i < downAttempts; i++) {
                node = ranked.get(i).node;
                mode = modeLabel(base, node);
                final String m1 = mode;
                ui.post(() -> modeText.setText(m1));
                setPhase("测下载中（" + stationLabel(node) + "，自适应并发，约 10 秒）…");
                try {
                    down = measureDownload(node, errors, threadsFor(12), 10000, 1000,
                            "测下载中（" + stationLabel(node) + (singleThread ? "，单线程，约 10 秒）…" : "，自适应 %d 路，约 10 秒）…"),
                            slowAbortThreshold(ranked, i));
                    lastDownErr = null;
                    break;
                } catch (Exception e) {
                    if (cancelled) throw e;
                    lastDownErr = e;
                    if (i + 1 < downAttempts)
                        errors.add(stationLabel(node) + " 下载不可用/过慢，切"
                                + stationLabel(ranked.get(i + 1).node) + "重测: " + e);
                }
            }
            if (lastDownErr != null) throw lastDownErr;
            saveStationCache(vpn ? "down_proxy" + cacheSuffix() : "down_domestic" + cacheSuffix(), stationLabel(node), down);
            if (cancelled) throw new InterruptedException("已取消");
            final double fd = down;
            ui.post(() -> {
                downText.setText(String.format(Locale.US, "%.1f", fd));
                gauge.setSpeed(fd);
            });

            // 上传智能选站：国内 5 个 LibreSpeed 站 / 代理 Cloudflare+Clouvider+Sharktech，
            // 全部并行探速选最快，正式测报错或变慢自动切下一名，最多试 3 个站。
            String[][] upCands = vpn
                    ? new String[][]{
                        {"Cloudflare", NODES[0].uploadUrl},
                        {"Clouvider", FALLBACK_NODES[0].uploadUrl},
                        {"Sharktech", FALLBACK_NODES[1].uploadUrl}}
                    : DOMESTIC_UPLOAD_CANDIDATES;
            Err upProbeErr = new Err();
            List<Ranked> upRanked = probeUploadParallel(upCands, upProbeErr,
                    vpn ? "up_proxy" + cacheSuffix() : "up_domestic" + cacheSuffix());
            boolean upProbeFallback = upRanked.isEmpty();
            if (upProbeFallback) {
                // 都探不通仍拿第一候选正式测（正式测时长更长还有机会通），标注仅供参考
                errors.add("上传站都探不通，改用" + upCands[0][0] + "正式测（仅供参考）: " + upProbeErr);
                upRanked.add(new Ranked(upCands[0][0], upCands[0][1], -1));
            }
            String uploadNote = "";
            String upStationName = "";
            Exception lastUpErr = null;
            int upAttempts = Math.min(3, upRanked.size());
            for (int i = 0; i < upAttempts; i++) {
                Ranked station = upRanked.get(i);
                uploadNote = station.name + "站"
                        + (i > 0 ? "（已切备用）" : "")
                        + (upProbeFallback ? "，仅供参考" : "");
                setPhase("测上传中（" + station.name + "站，自适应并发，约 "
                        + (vpn ? 8 : 10) + " 秒）…");
                try {
                    up = measureUpload(station.url, threadsFor(8), vpn ? 8000 : 10000, vpn ? 500 : 1500,
                            true, true,
                            "测上传中（" + station.name + "站，" + (singleThread ? "单线程" : "自适应 %d 路") + "，约 "
                                    + (vpn ? 8 : 10) + " 秒）…",
                            slowAbortThreshold(upRanked, i));
                    upStationName = station.name;
                    lastUpErr = null;
                    break;
                } catch (Exception e) {
                    if (cancelled) throw e;
                    lastUpErr = e;
                    if (i + 1 < upAttempts)
                        errors.add(station.name + "站上传不可用/过慢，切下一备用站: " + e);
                }
            }
            if (lastUpErr != null) throw lastUpErr;
            saveStationCache(vpn ? "up_proxy" + cacheSuffix() : "up_domestic" + cacheSuffix(), upStationName, up);
            if (cancelled) throw new InterruptedException("已取消");
            final double fu = up;
            ui.post(() -> {
                upText.setText(String.format(Locale.US, "%.1f", fu));
                gauge.setSpeed(fd);
            });

            speedDone = true;
            // v62 与 UI latencyGrade 同阈值：<150 良好、150–300 偏高、>300 较差
            setPhase((ping > 300 ? "测速完成 · 延迟较差"
                    : ping >= 150 ? "测速完成 · 延迟偏高" : "测速完成 · 延迟良好")
                    + " · 上传" + uploadNote);
            ui.post(() -> gauge.finish());
            String time = new SimpleDateFormat("MM-dd HH:mm", Locale.US).format(new Date());
            lastResult = "Reed测速 " + time + " · " + mode
                    + "\n下载 " + fmt(down) + " Mbps"
                    + "\n上传 " + fmt(up) + " Mbps（" + uploadNote + "）"
                    + "\n延迟 " + fmt0(ping) + " ms · 抖动 " + fmt0(jitter) + " ms"
                    + "\n公网 IP " + (publicIp == null ? "未知" : publicIp)
                    + (ipInfoSummary.isEmpty() ? "" : "\n" + ipInfoSummary)
                    + (leakSummary.isEmpty() ? "" : "\n" + leakSummary);
            saveHistory(time + " " + mode + " ↓" + fmt(down)
                    + " ↑" + fmt(up) + "（" + uploadNote + "）"
                    + " 延迟" + fmt0(ping) + "ms 抖动" + fmt0(jitter) + "ms");
            if (!errors.isEmpty()) showError("部分请求出错：\n" + errors + hint403(!vpn, errors));
        } catch (InterruptedException e) {
            setPhase("已取消");
        } catch (Exception e) {
            setPhase("测速失败");
            showError("错误：" + e + (!errors.isEmpty() ? "\n" + errors : "") + hint403(!vpn, errors));
        } finally {
            running = false;
            ui.post(() -> {
                gauge.setTesting(false);
                setStartRunning(false);
                refreshHistory();
                refreshCopyIcons();
            });
        }
    }

    String hint403(boolean domestic, Err errors) {
        if (domestic && errors.contains("403"))
            return "\n提示：国内节点请关代理或确认该域名走直连再测（走美国出口访问国内镜像会被拦 403）。";
        return "";
    }

    String fmt(double v) { return v < 0 ? "--" : String.format(Locale.US, "%.1f", v); }
    String fmt0(double v) { return v < 0 ? "--" : String.format(Locale.US, "%.0f", v); }


    // 下载动态自适应并发：先少路探速，每 300ms 看单路平均速度。
    // 单路还很快 = 线路没被打满（多半是单连接限速），加路；单路已慢 = 线路饱和，
    // 再加路也没用，停在当前路数。千兆下载单路轻松过 90 Mbps，两轮内拉满 12 路；
    // 50 Mbps 慢网 4 路单路只有约 12 Mbps，不再加路。
    // 上传并发另走 4→6→8 速度阶梯（见 measureUpload），不用这个。
    // 返回本轮要新增的路数（0 = 不加）。
    int rampAdd(double intervalMbps, int active, int maxThreads) {
        if (active >= maxThreads) return 0;
        double per = intervalMbps / active;
        int add = per >= 90 ? 4 : per >= 35 ? 2 : 0;
        return Math.min(add, maxThreads - active);
    }

    // 起始路数：正式测（最高 12 路）先开 4 路探速，短探速（最高 4/6 路）先开 2 路
    int initialThreads(int maxThreads) { return maxThreads <= 1 ? 1 : maxThreads >= 8 ? 4 : 2; } // v160 单线程只开 1 路

    // 加路窗口：预热后 2.5 秒内加完，之后不再加，避免尾段加路扰动结果；
    // 短探速总共 2 秒，窗口收到结束前 1 秒
    long rampWindowMs(long durationMs, long warmupMs) {
        return Math.min(durationMs - 1000, warmupMs + 2500);
    }

    // 总等待上限内逐个 join，避免死站线程把探速/正式测拖长
    void joinAll(List<Thread> ts, long maxWaitMs) throws InterruptedException {
        long until = System.currentTimeMillis() + maxWaitMs;
        for (Thread t : ts) {
            long left = until - System.currentTimeMillis();
            if (left <= 0) break;
            t.join(left);
        }
    }

    // 下载：自适应并发直下大文件，不用 Range，读满时间即停；单路出错重试不中断。
    // 先少路探速，单路速度还高就加路，最高 maxThreads 路（正式测 12 路/10 秒/预热 1 秒，
    // 探速最高 6 路/2 秒/预热 0.5 秒）。前 warmupMs 毫秒为预热，字节不计入结果。
    // phaseFmt 非空时加路同步更新界面路数（如 "测下载中（自适应 %d 路…）"）
    // 站点持续不可用早停抛错（调用方切备用站重测）：开测 2.5 秒还没下到字节且
    // 多路报错（域名解析失败/连接中止等），或中途断流 3 秒无新字节且多路报错。
    // 单路偶发出错重试恢复的不往 errors 里报，避免部分出错刷屏；整站失败只抛
    // 首个错误，由调用方记一行切站说明。
    double measureDownload(Node node, Err errors, int maxThreads, long durationMs, long warmupMs,
            String phaseFmt) throws Exception {
        return measureDownload(node, errors, maxThreads, durationMs, warmupMs, phaseFmt, 0);
    }

    // slowAbortMbps > 0 时：预热后 2.5 秒平均速度低于该值判站变慢，提前断开抛错切站
    double measureDownload(Node node, Err errors, int maxThreads, long durationMs, long warmupMs,
            String phaseFmt, double slowAbortMbps) throws Exception {
        final AtomicLong total = new AtomicLong(0);
        final AtomicLong lastByteAt = new AtomicLong(System.currentTimeMillis());
        final AtomicInteger failCount = new AtomicInteger(0);
        final AtomicInteger failsSinceByte = new AtomicInteger(0);
        final AtomicBoolean stationDown = new AtomicBoolean(false);
        final String[] firstErr = {null};
        final java.util.Set<HttpURLConnection> conns =
                java.util.Collections.newSetFromMap(new java.util.concurrent.ConcurrentHashMap<>());
        final long start = System.currentTimeMillis();
        final long deadline = start + durationMs;
        final List<Thread> ts = new ArrayList<>();
        final Runnable worker = () -> {
                byte[] buf = new byte[65536];
                while (!cancelled && !stationDown.get()
                        && System.currentTimeMillis() < deadline) {
                    HttpURLConnection c = null;
                    try {
                        c = open(node.downloadUrl, durationMs <= 4500 ? 3000 : 8000,
                                durationMs <= 4500 ? 3000 : 8000);
                        conns.add(c);
                        int code = c.getResponseCode();
                        if (code >= 400) throw new Exception("HTTP " + code);
                        InputStream in = c.getInputStream();
                        int n;
                        while (!cancelled && !stationDown.get()
                                && System.currentTimeMillis() < deadline
                                && (n = in.read(buf)) > 0) {
                            total.addAndGet(n);
                            lastByteAt.set(System.currentTimeMillis());
                            failsSinceByte.set(0);
                        }
                        in.close();
                    } catch (Exception e) {
                        if (!cancelled && !stationDown.get()
                                && System.currentTimeMillis() < deadline) {
                            synchronized (firstErr) {
                                if (firstErr[0] == null) firstErr[0] = String.valueOf(e);
                            }
                            failCount.incrementAndGet();
                            failsSinceByte.incrementAndGet();
                            try { Thread.sleep(500); } catch (InterruptedException ignored) {}
                        }
                    } finally {
                        if (c != null) {
                            conns.remove(c);
                            activeConns.remove(c);
                            c.disconnect();
                        }
                    }
                }
        };
        int active = initialThreads(maxThreads);
        for (int i = 0; i < active; i++) { Thread t = new Thread(worker); t.setDaemon(true); ts.add(t); t.start(); }
        if (phaseFmt != null) gauge.mb = 0; // 正式下载/切站重测从 0 计，不串探速或上一站的 MB
        if (phaseFmt != null) { lastDownLanes = active; setPhase(String.format(Locale.US, phaseFmt, active)); }
        long warmupBytes = -1;
        long warmupAt = start + warmupMs;
        long lastEvalAt = start, lastEvalBytes = 0;
        while (System.currentTimeMillis() < deadline && !cancelled) {
            Thread.sleep(100);
            long now = System.currentTimeMillis();
            long elapsedMs = now - start;
            if (durationMs >= 5000 && failCount.get() >= 2
                    && ((total.get() == 0 && elapsedMs > 2500)
                        || (now - lastByteAt.get() > 3000
                            && failsSinceByte.get() >= 2))) {
                stationDown.set(true);
                for (HttpURLConnection c : conns) c.disconnect();
                break;
            }
            if (warmupBytes < 0 && elapsedMs >= warmupMs) { warmupBytes = total.get(); warmupAt = now; } // v153 记实际快照时刻
            if (slowAbortMbps > 0 && warmupBytes >= 0 && elapsedMs >= warmupMs + 2500) {
                double avg = (total.get() - warmupBytes) * 8.0
                        / ((elapsedMs - warmupMs) / 1000.0) / 1e6;
                if (avg < slowAbortMbps) {
                    stationDown.set(true);
                    synchronized (firstErr) {
                        if (firstErr[0] == null)
                            firstErr[0] = String.format(Locale.US,
                                    "速度过慢（约 %.1f Mbps）", avg);
                    }
                    for (HttpURLConnection c : conns) c.disconnect();
                    break;
                }
            }
            // 自适应加路：每 300ms 按区间速度评估一次
            if (active < maxThreads && elapsedMs < rampWindowMs(durationMs, warmupMs)
                    && now - lastEvalAt >= 300) {
                double intervalMbps = (total.get() - lastEvalBytes) * 8.0
                        / ((now - lastEvalAt) / 1000.0) / 1e6;
                lastEvalAt = now; lastEvalBytes = total.get();
                int add = rampAdd(intervalMbps, active, maxThreads);
                for (int i = 0; i < add; i++) {
                    Thread t = new Thread(worker); ts.add(t); t.start(); active++;
                }
                if (add > 0 && phaseFmt != null) {
                    lastDownLanes = active; // v166 下载只加路，当前即峰值
                    setPhase(String.format(Locale.US, phaseFmt, active));
                }
            }
            if (phaseFmt != null) gauge.mb = total.get() / 1e6;
            if (phaseFmt != null && elapsedMs > 500) {
                final double mbps;
                if (warmupBytes >= 0 && elapsedMs > warmupMs) {
                    double secs = (elapsedMs - warmupMs) / 1000.0;
                    mbps = (total.get() - warmupBytes) * 8.0 / secs / 1e6;
                } else {
                    mbps = total.get() * 8.0 / (elapsedMs / 1000.0) / 1e6;
                }
                setGauge(mbps);
                // v16 下载卡跟表盘同一实时值（正式测才写，探速 phaseFmt=null 不污染卡片）
                if (phaseFmt != null)
                    ui.post(() -> downText.setText(String.format(Locale.US, "%.1f", mbps)));
            }
        }
        // v153 下载终值真实化：截止时刻先快照字节与时间，join 期间
        // 截止后读到的字节不计入；分母用实际时间窗（快照时刻-预热快照时刻），
        // 不用固定时长，消除轮询粒度与收尾读的偏差。
        long endBytes = total.get();
        long endAt = System.currentTimeMillis();
        for (HttpURLConnection c : conns) c.disconnect();
        joinAll(ts, durationMs <= 4500 ? 2000 : 3000);
        if (stationDown.get())
            throw new Exception(node.shortName + " 下载站不可用（"
                    + (firstErr[0] == null ? "无数据" : firstErr[0]) + "）");
        if (warmupBytes < 0) { warmupBytes = 0; warmupAt = start; }
        long counted = endBytes - warmupBytes;
        double secs = Math.max(0.1, (endAt - warmupAt) / 1000.0);
        if (counted <= 0) throw new Exception("下载 0 字节"
                + (firstErr[0] == null ? "" : "（" + firstErr[0] + "）"));
        return counted * 8.0 / secs / 1e6;
    }

    // 上传 v28 三条：
    // 1) 并发阶梯：正式测 4 路起步，按实时（平滑）上行速度扩容，<30 Mbps 保持 4 路、
    //    30~80 扩至 6 路、≥80 扩至 8 路封顶（家宽上行普遍 30~100 且多为跨境线路，
    //    12 路易丢包/重传/限流）；只扩不缩，降路只由限流触发。短探速最高 4 路。
    // 2) 限流熔断：遇 403/429 先把当前并发减半并退避（默认 0.8 秒，429 带 Retry-After
    //    时按它退避、封顶 3 秒），不直接中断；退避后有成功请求则逐步恢复路数；
    //    连续限流且已降到 1 路仍被拒，判当前线路持续不可用，抛错由调用方切备用线路。
    // 3) 分块放大：单请求 1MB 起步保证采样及时，速度 ≥30 Mbps 后切 2MB 减少请求头
    //    开销与握手频率，跌回 <15 Mbps 切回 1MB（迟滞防抖）。
    // 前 warmupMs 预热字节不计入结果。validateEmpty 时要求响应正文近乎为空
    // （LibreSpeed empty.php 本应空响应），回整页验证/拦截页的站判无效。
    // phaseFmt 非空时路数变化同步更新界面（如 "测上传中（自适应 %d 路…）"）
    double measureUpload(String url, int maxThreads, long durationMs, long warmupMs,
            boolean showGauge, boolean validateEmpty, String phaseFmt) throws Exception {
        return measureUpload(url, maxThreads, durationMs, warmupMs, showGauge, validateEmpty,
                phaseFmt, 0);
    }

    // slowAbortMbps > 0 时：预热后 2.5 秒平均速度低于该值判站变慢，提前断开抛错切站
    double measureUpload(String url, int maxThreads, long durationMs, long warmupMs,
            boolean showGauge, boolean validateEmpty, String phaseFmt,
            double slowAbortMbps) throws Exception {
        final Err upErrors = new Err();
        final AtomicLong total = new AtomicLong(0);
        // v153 上传真实化：终值只算服务器已响应确认的、且在预热后写出的字节；
        // 在途缓冲/失败请求字节不计。lastConfirmAt 为最后一次确认时刻。
        final AtomicLong confirmedPostWarmup = new AtomicLong(0);
        final AtomicLong lastConfirmAt = new AtomicLong(0);
        
        final AtomicLong okReqs = new AtomicLong(0);
        final AtomicLong httpErrReqs = new AtomicLong(0);
        final AtomicInteger allowedThreads = new AtomicInteger(Math.min(4, maxThreads));
        final AtomicInteger rateCap = new AtomicInteger(maxThreads);
        final AtomicLong backoffUntil = new AtomicLong(0);
        final AtomicLong blockBytes = new AtomicLong(1_000_000L);
        final AtomicBoolean circuitOpen = new AtomicBoolean(false);
        final AtomicBoolean slowAbortHit = new AtomicBoolean(false);
        final AtomicLong lastOkAt = new AtomicLong(0);
        final Object rateLock = new Object();
        final int[] consecutiveRateEpisodes = {0};   // 以下三项由 rateLock 保护
        final long[] okAtFirstRateEpisode = {-1};
        final long[] lastRateEpisodeAt = {0};
        final ConcurrentLinkedQueue<HttpURLConnection> localConns =
                new ConcurrentLinkedQueue<>();
        final long start = System.currentTimeMillis();
        final long deadline = start + durationMs;
        final long warmupEndAt = start + warmupMs;
        final byte[] chunk = new byte[65536];
        Arrays.fill(chunk, (byte) 'x');
        final List<Thread> ts = new ArrayList<>();
        final java.util.function.IntFunction<Runnable> workerFactory = workerId -> () -> {
                while (!cancelled && !circuitOpen.get()
                        && System.currentTimeMillis() < deadline) {
                    // 超出当前允许路数（阶梯未扩到/限流已减半）或退避中：先停着，不开新请求
                    if (workerId >= allowedThreads.get()
                            || System.currentTimeMillis() < backoffUntil.get()) {
                        try { Thread.sleep(50); } catch (InterruptedException ignored) {}
                        continue;
                    }
                    HttpURLConnection c = null;
                    try {
                        c = open(url, durationMs <= 4500 ? 3000 : 8000,
                                durationMs <= 4500 ? 3000 : 8000);
                        localConns.add(c);
                        c.setRequestMethod("POST");
                        c.setDoOutput(true);
                        c.setRequestProperty("Content-Type", "application/octet-stream");
                        c.setChunkedStreamingMode(65536);
                        OutputStream out = c.getOutputStream();
                        long blockCap = blockBytes.get();  // 本请求分块大小，下个请求用新值
                        long sentThisReq = 0;
                        long sentPostWarmup = 0; // v153 本请求预热后写出字节
                        while (!cancelled && !circuitOpen.get()
                                && System.currentTimeMillis() < deadline
                                && sentThisReq < blockCap) {
                            // 限流减半/退避对进行中的请求也生效：多余路暂停写入
                            if (workerId >= allowedThreads.get()
                                    || System.currentTimeMillis() < backoffUntil.get()) {
                                Thread.sleep(50);
                                continue;
                            }
                            int writeLen = (int) Math.min(chunk.length, blockCap - sentThisReq);
                            out.write(chunk, 0, writeLen);
                            sentThisReq += writeLen;
                            total.addAndGet(writeLen);
                            if (System.currentTimeMillis() >= warmupEndAt)
                                sentPostWarmup += writeLen;
                        }
                        out.flush();
                        out.close();
                        int code = c.getResponseCode();
                        if (code == 403 || code == 429) {
                            httpErrReqs.incrementAndGet();
                            long retryAfterMs = 800;
                            String ra = c.getHeaderField("Retry-After");
                            if (ra != null) {
                                try {
                                    retryAfterMs = Math.max(800,
                                            Math.min(3000, Long.parseLong(ra.trim()) * 1000));
                                } catch (NumberFormatException ignored) {}
                            }
                            synchronized (rateLock) {
                                long now = System.currentTimeMillis();
                                // 同一退避期内的重复 403/429 算同一轮，不重复减半
                                if (now >= backoffUntil.get() && !circuitOpen.get()) {
                                    if (consecutiveRateEpisodes[0] == 0)
                                        okAtFirstRateEpisode[0] = okReqs.get();
                                    consecutiveRateEpisodes[0]++;
                                    lastRateEpisodeAt[0] = now;
                                    if (consecutiveRateEpisodes[0] >= 3
                                            && rateCap.get() <= 1
                                            && okReqs.get() == okAtFirstRateEpisode[0]) {
                                        // 已降到 1 路退避重试仍被拒且期间无成功：线路持续不可用
                                        circuitOpen.set(true);
                                    } else {
                                        int halved = Math.max(1, allowedThreads.get() / 2);
                                        rateCap.set(halved);
                                        allowedThreads.set(Math.min(allowedThreads.get(), halved));
                                        backoffUntil.set(now + retryAfterMs);
                                    }
                                }
                            }
                            if (circuitOpen.get()) {
                                for (HttpURLConnection conn : localConns) {
                                    try { conn.disconnect(); } catch (Exception ignored) {}
                                }
                            }
                            throw new Exception("HTTP " + code + "（已降路退避）");
                        }
                        if (code >= 400) {
                            httpErrReqs.incrementAndGet();
                            throw new Exception("HTTP " + code);
                        }
                        InputStream in = c.getInputStream();
                        byte[] buf = new byte[4096];
                        long bodyBytes = 0;
                        int n;
                        while ((n = in.read(buf)) > 0) bodyBytes += n;
                        in.close();
                        if (validateEmpty && bodyBytes > 4096) {
                            httpErrReqs.incrementAndGet();
                            throw new Exception("响应非空（" + bodyBytes + " 字节，疑似验证/拦截页）");
                        }
                        okReqs.incrementAndGet();
                        lastOkAt.set(System.currentTimeMillis());
                        // v153 服务器响应确认后才计入终值字节
                        if (sentPostWarmup > 0) {
                            confirmedPostWarmup.addAndGet(sentPostWarmup);
                            lastConfirmAt.set(System.currentTimeMillis());
                        }
                        synchronized (rateLock) {
                            consecutiveRateEpisodes[0] = 0;
                            okAtFirstRateEpisode[0] = -1;
                        }
                    } catch (Exception e) {
                        // 单路断了（如 unexpected end of stream）不立刻报错，稍等重试补路
                        if (!cancelled && !circuitOpen.get()
                                && System.currentTimeMillis() < deadline) {
                            upErrors.add("上传失败: " + e);
                            try { Thread.sleep(300); } catch (InterruptedException ignored) {}
                        }
                    } finally {
                        if (c != null) {
                            localConns.remove(c);
                            activeConns.remove(c);
                            c.disconnect();
                        }
                    }
                }
        };
        int spawned = 0;
        int initial = Math.min(4, maxThreads);
        for (int i = 0; i < initial; i++) {
            Thread t = new Thread(workerFactory.apply(spawned++));
            t.setDaemon(true); ts.add(t); t.start();
        }
        if (showGauge) gauge.mb = 0; // 正式上传/切站重测从 0 计，不串下载阶段的 MB
        if (phaseFmt != null) {
            lastUpLanes = allowedThreads.get();
            setPhase(String.format(Locale.US, phaseFmt, allowedThreads.get()));
        }
        int lastShownAllowed = allowedThreads.get();
        long warmupBytes = -1;
        long lastEvalAt = start, lastEvalBytes = 0;
        double smoothedMbps = -1;
        while (System.currentTimeMillis() < deadline && !cancelled && !circuitOpen.get()) {
            Thread.sleep(100);
            long now = System.currentTimeMillis();
            long elapsedMs = now - start;
            if (warmupBytes < 0 && elapsedMs >= warmupMs) warmupBytes = total.get();
            if (slowAbortMbps > 0 && warmupBytes >= 0 && elapsedMs >= warmupMs + 2500) {
                double avg = (total.get() - warmupBytes) * 8.0
                        / ((elapsedMs - warmupMs) / 1000.0) / 1e6;
                if (avg < slowAbortMbps) {
                    slowAbortHit.set(true);
                    circuitOpen.set(true);
                    for (HttpURLConnection conn : localConns) {
                        try { conn.disconnect(); } catch (Exception ignored) {}
                    }
                    break;
                }
            }
            // 每 300ms 评估一次：分块大小、限流恢复、并发阶梯
            if (now - lastEvalAt >= 300) {
                double intervalMbps = (total.get() - lastEvalBytes) * 8.0
                        / ((now - lastEvalAt) / 1000.0) / 1e6;
                lastEvalAt = now; lastEvalBytes = total.get();
                smoothedMbps = smoothedMbps < 0 ? intervalMbps
                        : 0.5 * smoothedMbps + 0.5 * intervalMbps;
                // 分块：≥30 Mbps 切 2MB，<15 切回 1MB
                if (smoothedMbps >= 30) blockBytes.set(2_000_000L);
                else if (smoothedMbps < 15) blockBytes.set(1_000_000L);
                // 限流恢复：退避后 2.5 秒无新限流且已有成功请求，路数上限逐步放回
                synchronized (rateLock) {
                    if (rateCap.get() < maxThreads && lastRateEpisodeAt[0] > 0
                            && now - lastRateEpisodeAt[0] >= 2500
                            && lastOkAt.get() > lastRateEpisodeAt[0]
                            && now >= backoffUntil.get()) {
                        rateCap.set(Math.min(maxThreads,
                                Math.max(rateCap.get() * 2, rateCap.get() + 2)));
                        lastRateEpisodeAt[0] = now;  // 下一档恢复再等 2.5 秒
                    }
                }
                // 并发阶梯（尾段 1.5 秒不再扩，避免扰动结果）：只扩不缩，
                // 且不超过限流减半后的上限
                if (elapsedMs < durationMs - 1500) {
                    int target = maxThreads >= 8
                            ? (smoothedMbps >= 80 ? 8 : smoothedMbps >= 30 ? 6 : 4)
                            : Math.min(4, maxThreads);
                    int newAllowed = Math.max(allowedThreads.get(),
                            Math.min(Math.min(target, maxThreads), rateCap.get()));
                    allowedThreads.set(newAllowed);
                    while (spawned < newAllowed) {
                        Thread t = new Thread(workerFactory.apply(spawned++));
                        t.setDaemon(true); ts.add(t); t.start();
                    }
                }
            }
            if (phaseFmt != null && allowedThreads.get() != lastShownAllowed) {
                lastShownAllowed = allowedThreads.get();
                lastUpLanes = Math.max(lastUpLanes, lastShownAllowed); // v166 上传峰值路数（限流降路后仍报实际用过的峰值）
                setPhase(String.format(Locale.US, phaseFmt, lastShownAllowed));
            }
            // 短探速 1.5 秒仍 0 字节判不通，提前断开不干等满时长
            if (durationMs <= 4500 && elapsedMs > 2000 && total.get() == 0) {
                for (HttpURLConnection c : localConns) {
                    try { c.disconnect(); } catch (Exception ignored) {}
                }
                break;
            }
            if (showGauge) gauge.mb = total.get() / 1e6;
            if (showGauge && elapsedMs > 500) {
                final double mbps;
                if (warmupBytes >= 0 && elapsedMs > warmupMs) {
                    double secs = (elapsedMs - warmupMs) / 1000.0;
                    mbps = (total.get() - warmupBytes) * 8.0 / secs / 1e6;
                } else {
                    mbps = total.get() * 8.0 / (elapsedMs / 1000.0) / 1e6;
                }
                setGauge(mbps);
                // v16 上传卡跟表盘同一实时值（正式测才写，探站 showGauge=false 不污染卡片）
                ui.post(() -> upText.setText(String.format(Locale.US, "%.1f", mbps)));
            }
        }
        // v153 截止后不立刻断开：等在途请求完成响应确认（正式测宽限3秒、
        // 探速1.5秒），确认字节全计、分母含等待时间，吞吐不虚高也不虚低；
        // 宽限内未确认的字节不计入终值。取消/熔断时立即断开不等。
        if (!cancelled && !circuitOpen.get())
            joinAll(ts, durationMs <= 4500 ? 1500 : 3000);
        for (HttpURLConnection c : localConns) {
            try { c.disconnect(); } catch (Exception ignored) {}
        }
        joinAll(ts, 2000);
        if (slowAbortHit.get())
            throw new Exception("上传站速度过慢，切站重测");
        if (circuitOpen.get())
            throw new Exception("上传线路持续返回 HTTP 403/429，降路退避后仍不可用。" + upErrors);
        if (warmupBytes < 0) warmupBytes = 0;
        // v153 终值=服务器确认的预热后字节 ÷ (最后确认时刻-预热结束时刻)
        long counted = confirmedPostWarmup.get();
        double secs = lastConfirmAt.get() > warmupEndAt
                ? (lastConfirmAt.get() - warmupEndAt) / 1000.0
                : (durationMs - warmupMs) / 1000.0;
        if (counted <= 0) {
            // 极慢链路整轮无一请求完成确认：退回写出字节扣每路在途缓冲估算，
            // 不拿 0 判死站；此分支为估算口径，已在说明中标注。
            long written = total.get() - warmupBytes;
            counted = Math.max(0, written - (long) maxThreads * 131072L);
            secs = (durationMs - warmupMs) / 1000.0;
        }
        if (counted <= 0) throw new Exception("上传 0 字节。" + upErrors);
        // 字节写出去了但每个完成请求都回错误码/拦截页：站无效，不拿这个数当速度
        if (okReqs.get() == 0 && httpErrReqs.get() > 0)
            throw new Exception("上传站响应无效。" + upErrors);
        return counted * 8.0 / secs / 1e6;
    }

    void saveHistory(String line) {
        SharedPreferences sp = getSharedPreferences("history", MODE_PRIVATE);
        String old = sp.getString("lines", "");
        List<String> lines = new ArrayList<>();
        lines.add(line);
        if (!old.isEmpty()) lines.addAll(Arrays.asList(old.split("\n")));
        if (lines.size() > 10) lines = lines.subList(0, 10);
        sp.edit().putString("lines", String.join("\n", lines)).apply();
    }

    void refreshHistory() {
        String s = getSharedPreferences("history", MODE_PRIVATE).getString("lines", "");
        historyText.setText(s.isEmpty() ? "暂无" : s);
        if (historyChart != null) historyChart.setData(s);
    }

    // 测速历史趋势图（v47）：解析历史行 ↓下载 ↑上传，旧→新两条折线
}
