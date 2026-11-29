package com.aksell.netwatch

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.ConnectivityManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.MenuItem
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    // v2.12.0 (design): dark / light / system theme for this screen.
    override fun attachBaseContext(newBase: android.content.Context) { super.attachBaseContext(ThemeMode.wrap(newBase)) }
    private lateinit var tvStatus: TextView
    private lateinit var tvStatusSub: TextView
    private lateinit var tvCount: TextView
    private lateinit var tvProbes: TextView
    private lateinit var tvHistory: TextView
    private lateinit var tvChartRange: TextView
    private lateinit var recentContainer: LinearLayout
    private lateinit var timelineContainer: LinearLayout
    private lateinit var tvNetSummary: TextView
    private lateinit var tvDetailsSummary: TextView
    private lateinit var netTechContainer: LinearLayout
    private lateinit var btnNetTechToggle: Button
    private lateinit var tvAlertVal: TextView
    private lateinit var tvAbout: TextView
    private lateinit var tvIntl: TextView
    private lateinit var tvIsp: TextView
    private lateinit var tvFilter: TextView
    private lateinit var tvLatency: TextView
    private lateinit var tvNet: TextView
    private lateinit var graph: GraphView
    private lateinit var sectionHome: LinearLayout
    private lateinit var sectionHistory: LinearLayout
    private lateinit var sectionNetwork: LinearLayout
    private lateinit var sectionGaming: LinearLayout
    private lateinit var sectionSettings: LinearLayout
    private lateinit var tvGamingSum: TextView
    private lateinit var btnBg: Button
    // Dashboard v2.11 (UI only — no logic change)
    private lateinit var radar: RadarView
    private lateinit var ivStatusIcon: ImageView
    private lateinit var tvSpeedDown: TextView
    private lateinit var tvSpeedUp: TextView
    private lateinit var tvSpeedDownSub: TextView
    private lateinit var tvSpeedUpSub: TextView
    private lateinit var tvSpeedStatus: TextView
    private lateinit var tileSpeedDown: LinearLayout
    private lateinit var tileSpeedUp: LinearLayout
    private var speedRunning = false
    private lateinit var tvStatPing: TextView
    private lateinit var tvStatPingSub: TextView
    private lateinit var tvStatLoss: TextView
    private lateinit var tvStatLossSub: TextView
    private lateinit var tvIpLocal: TextView
    private lateinit var tvIpPublic: TextView
    private lateinit var tvDns: TextView
    private lateinit var tvGateway: TextView
    private lateinit var graphHistory: GraphView
        private lateinit var tvAutoTestVal: TextView
    private lateinit var tvStatusNet: TextView
    private lateinit var tvChartStats: TextView
    private lateinit var tvGuidance: TextView
    private lateinit var detailsContainer: LinearLayout
    private lateinit var btnDetailsToggle: Button
    private lateinit var tvScoreValue: TextView
    private lateinit var tvScoreBadge: TextView
    private lateinit var tvScoreCoverage: TextView
    private lateinit var tvScoreParts: TextView
    private lateinit var scoreBar: android.widget.ProgressBar
    private lateinit var navHome: Button
    private lateinit var navGaming: Button
    private lateinit var navHistory: Button
    private lateinit var navLab: Button
    private lateinit var navSettings: Button
    // NetWatch 2026 mockup views (v2.14.0)
    private lateinit var sectionInsights: LinearLayout
    private lateinit var navInsights: Button
    private lateinit var heroRing: GaugeView
    private lateinit var rangeSeg: SegmentedControl
    private lateinit var probeList: LinearLayout
    private lateinit var verdictTitle: TextView
    private lateinit var verdictSub: TextView
    private lateinit var statPing: TextView
    private lateinit var statJitter: TextView
    private lateinit var statLoss: TextView
    private lateinit var speedDial: SpeedDialView
    private lateinit var dialPing: TextView
    private lateinit var dialJitter: TextView
    private lateinit var dialLoss: TextView
    private lateinit var lastTests: LinearLayout
    private lateinit var btnStartTest: Button
    private lateinit var insightDetail: TextView
    private lateinit var assistantText: TextView
    // v2.11.2 (ایراد ۷): فقط Future چکی که خود این Activity ساخته نگه
    // داشته می‌شود تا onDestroy همان را لغو کند — نه چک مشترک سرویس را.
    // cancel کردن Future مستقیم، entry را در finally خود submitSingle
    // پاک می‌کند.
    private var checkFuture: java.util.concurrent.Future<*>? = null
    // NW-008: the DNS benchmark runs on benchPool (see btnDnsBench);
    // tapping the button again cancels it via this flag + Future.
    private var dnsBenchFuture: java.util.concurrent.Future<*>? = null
    @Volatile private var dnsBenchStop = false
    private var lastPublicIp = "—"
    private var auto = true
    private var secondsLeft = History.DEFAULT_INTERVAL_SEC
    // No local `checking` flag any more (v2.8): the single shared guard
    // lives in MonitoringEngine/NetworkEngine.submitSingle, so a manual check
    // and a background cycle can never run at the same time.
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            // NWA-13 (v2.12.0): one scheduler. While MonitorService runs it
            // owns the schedule; this tick only DISPLAYS its next cycle
            // (from the service's last attempt) and never starts a check.
            // The tick is removed in onPause and re-posted in onResume.
            val iv = History.intervalSec(this@MainActivity)
            val ivText = if (iv >= 60) "${iv / 60} دقیقه" else "$iv ثانیه"
            if (MonitorService.running) {
                val last = History.lastAttempt(this@MainActivity)
                val left = if (last <= 0L) iv.toLong() else ((last + iv * 1000L - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
                tvCount.text = "بررسی بعدی (سرویس پایش) تا ${formatLeft(left)} • هر $ivText"
            } else if (auto && !MonitoringEngine.isCheckRunning()) {
                secondsLeft--
                tvCount.text = "بررسی بعدی تا ${formatLeft(secondsLeft.toLong())} • هر $ivText (قابل تنظیم از تنظیمات)"
                if (secondsLeft <= 0) { lightCheck(); secondsLeft = iv }
            }
            handler.postDelayed(this, 1000)
        }
    }

    private fun formatLeft(sec: Long): String = if (sec >= 60) "${sec / 60}:${String.format(java.util.Locale.US, "%02d", sec % 60)} دقیقه" else "$sec ثانیه"

    private fun show(s: LinearLayout) {
        sectionHome.visibility = View.GONE; sectionHistory.visibility = View.GONE; sectionNetwork.visibility = View.GONE; sectionGaming.visibility = View.GONE; sectionSettings.visibility = View.GONE; if (::sectionInsights.isInitialized) sectionInsights.visibility = View.GONE
        s.visibility = View.VISIBLE
        // Bottom nav selected state (UI only). Network is a sub-screen of Home;
        // Gaming and Lab open their own activities, so they never show as selected here.
        // v2.11.1 Phase 1b: flat nav (no pill); active item = blue icon + text.
        // show() only toggles section visibility — it never stops or resets the
        // Monitoring service (no stopService / stopMonitoring anywhere here).
        // NetWatch 2026: active = raised glass pill + full opacity; inactive 38%.
        val sel = Ui.color("#3EE6A8"); val unsel = Ui.color("#9AA3B2")
        val homeSel = s == sectionHome || s == sectionNetwork
        fun navState(btn: Button, selected: Boolean) {
            btn.setTextColor(if (selected) sel else unsel)
            btn.alpha = if (selected) 1f else 0.38f
            btn.setBackgroundResource(if (selected) R.drawable.tab_active_bg else android.R.color.transparent)
            // The top icon is tinted the same colour as the label.
            btn.compoundDrawables[1]?.mutate()?.setTint(if (selected) sel else unsel)
        }
        navState(navHome, homeSel)
        navState(navGaming, s == sectionGaming)
        navState(navHistory, s == sectionHistory)
        navState(navLab, false)
        if (::navInsights.isInitialized) navState(navInsights, ::sectionInsights.isInitialized && s == sectionInsights)
        navState(navSettings, s == sectionSettings)
        animateSectionEntrance(s)
        val last = Gaming.lastSummary(this)
        if (last.isNotBlank()) { val a = last.split("|"); if (a.size > 8) tvGamingSum.text = "🎮 ${a[7]} • ${a[8]}\nپینگ ${a[1]}ms • جیتر ${a[2]}ms • قطعی ${a[3]}٪ • P95 ${a[4]}ms • Bufferbloat ${a[5]} • امتیاز ${if (a[6].isBlank()) "—" else "${a[6]}/100"}" }
    }

    // v2.11.0 Phase 1 — card entrance animation (UI only). Runs once per
    // section display: alpha 0->1 + translationY 12dp->0, 200ms, short stagger.
    // It never runs on data refresh (paintDashboard does not call show()).
    private fun animateSectionEntrance(section: LinearLayout) {
        val density = resources.displayMetrics.density
        var idx = 0
        for (i in 0 until section.childCount) {
            val child = section.getChildAt(i)
            if (child.visibility != View.VISIBLE) continue
            child.alpha = 0f
            child.translationY = 12f * density
            child.animate().alpha(1f).translationY(0f).setDuration(320).setStartDelay((idx * 60).coerceAtMost(480).toLong()).start()
            idx++
        }
    }

    // Radar sweep state (UI only). The sweep runs on the UI thread, only while
    // this activity is visible AND monitoring is on (auto light-check or the
    // background service). It invalidates only the RadarView and never posts
    // to NetExecutor or calls MonitorService — sampling is untouched.
    // (The only MonitorService interaction here is reading the public `running`
    // volatile flag to decide the sweep state — no method call, no start/stop.)
    private fun updateRadarSweep() {
        if (!::radar.isInitialized) return
        radar.setSweeping(auto || MonitorService.running)
    }

    // v2.11.1 Phase 1b: the radar center icon follows the same state as the
    // radar — green check / amber alert / red X / gray (unknown). Never a
    // default green: before any real check the state is UNKNOWN (gray).
    private fun updateStatusIcon(state: Int) {
        if (!::ivStatusIcon.isInitialized) return
        val (res, col) = when (state) {
            RadarView.ONLINE -> R.drawable.ic_w_check to "#22C55E"
            RadarView.WEAK -> R.drawable.ic_w_alert to "#F59E0B"
            RadarView.OFFLINE -> R.drawable.ic_x to "#EF4444"
            else -> R.drawable.ic_w_wifi to "#7C8AA0"
        }
        ivStatusIcon.setImageResource(res)
        ivStatusIcon.setColorFilter(Ui.color(col))
    }

    private var tickStarted = false
    override fun onResume() {
        super.onResume()
        updateRadarSweep()
        // NWA-13: the countdown tick only runs while the screen is visible.
        if (tickStarted) { handler.removeCallbacks(tick); handler.post(tick) }
    }

    override fun onPause() {
        if (::radar.isInitialized) radar.setSweeping(false)
        handler.removeCallbacks(tick)
        super.onPause()
    }

    private fun timeAgo(ts: Long): String {
        val m = ((System.currentTimeMillis() - ts) / 60000).toInt()
        return when {
            m < 1 -> "همین حالا"
            m < 60 -> "$m دقیقه پیش"
            m < 1440 -> "${m / 60} ساعت پیش"
            else -> "${m / 1440} روز پیش"
        }
    }

    // Why is the score low? Name the weakest parts (below 60% of their max);
    // for Stability, count the outages recorded in the timeline.
    private fun scoreWhy(q: Quality.ScoreResult.Complete, pingAvg: Double): String {
        val weak = mutableListOf<String>()
        q.parts.ping?.let { if (it < 24) weak.add("Ping $it/40 (میانگین ${"%.0f".format(java.util.Locale.US, pingAvg)}ms)") }
        q.parts.jitter?.let { if (it < 12) weak.add("Jitter $it/20") }
        q.parts.loss?.let { if (it < 15) weak.add("Loss $it/25") }
        q.parts.stability?.let {
            if (it < 9) {
                val outages = History.timeline(this).lines().count { l -> l.contains("outage-start") }
                weak.add("Stability $it/15" + if (outages > 0) " ($outages قطعی در تاریخچه ثبت‌شده)" else "")
            }
        }
        return if (weak.isEmpty()) "همه بخش‌ها خوب‌اند." else weak.joinToString(" • ")
    }

    private fun refreshHistory(range: History.HistoryRange) {
        // Chips (UI only)
        val selBg = R.drawable.chip_sel; val unselBg = R.drawable.chip_unsel
        findViewById<Button>(R.id.btnH24).setBackgroundResource(if (range == History.HistoryRange.H24) selBg else unselBg)
        findViewById<Button>(R.id.btnH7).setBackgroundResource(if (range == History.HistoryRange.D7) selBg else unselBg)
        findViewById<Button>(R.id.btnH30).setBackgroundResource(if (range == History.HistoryRange.D30) selBg else unselBg)
        // v2.8 fix: the cutoff comes from the range itself (milliseconds).
        // The old code did `range * 3600000` with mixed units, so "7 days"
        // showed only 7 hours and "30 days" only 30 hours. Ping chart,
        // health-% chart, cards and Min/Avg/Max below all use this one cutoff.
        val cutoff = range.cutoff()
        // Both chart series are filtered to the selected range — the old code
        // plotted the unfiltered ping history while the cards were filtered.
        // NW-005/NW-012 (v2.11.4): all DB / log / timeline reads happen on
        // the shared executor; only view assignments run on the Main Thread.
        NetExecutor.submit {
            val pts = History.pingPoints(this, cutoff)
            val full = History.samplesInRange(this, cutoff)
            val events = if (range == History.HistoryRange.H24) History.parseTimeline(History.timeline(this)) else emptyList()
            val hourlyCount = History.hourly(this).split(";").filter { it.isNotBlank() }.size
            val historyText = if (range == History.HistoryRange.H24) History.compareText(this) + "\n\n" + History.log(this)
                else (if (range == History.HistoryRange.D7) "۷ روز: داده ساعتی $hourlyCount نمونه — برای ۷ روز کامل باید اپ یک هفته کار کند.\n\n" else "۳۰ روز: داده ساعتی $hourlyCount نمونه — برای ۳۰ روز کامل باید اپ یک ماه کار کند.\n\n") + History.log(this)
            NetExecutor.runOnMain {
                if (isFinishing || isDestroyed) return@runOnMain
                graphHistory.points = pts
        graphHistory.pctPoints = full.map { it.time to (if (it.total == 0) 0.0 else it.ok * 100.0 / it.total) }
        val st = ChartData.stats(pts)
        tvChartRange.text = if (pts.isEmpty() && full.isEmpty()) "نمودار: هنوز داده‌ای در این بازه نیست."
            else "نمودار ${full.size} بررسی • ${st.valid} نقطه پینگ (${st.failed} ناموفق) • Min ${"%.0f".format(java.util.Locale.US, st.min)} • Avg ${"%.0f".format(java.util.Locale.US, st.avg)} • Max ${"%.0f".format(java.util.Locale.US, st.max)}ms — محور افقی زمان واقعی، محور عمودی میلی‌ثانیه (ms) است."
        // Recent tests as cards: 3 main numbers each, details on tap.
        recentContainer.removeAllViews()
        val recent = full.takeLast(5).reversed()
        if (recent.isEmpty()) {
            val t = TextView(this); t.text = "هنوز تستی در این بازه ثبت نشده."; t.setTextColor(Ui.color("#CBD5E1")); t.textSize = 13f
            recentContainer.addView(t)
        } else for (smp in recent) {
            val pct = if (smp.total == 0) 0 else smp.ok * 100 / smp.total
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.card_bg)
                setPadding(28, 20, 28, 20)
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.topMargin = 12; layoutParams = lp
                isClickable = true; isFocusable = true
            }
            val l1 = TextView(this).apply { text = "${timeAgo(smp.time)} — ${smp.ok} از ${smp.total} منبع سالم ($pct٪)"; setTextColor(Ui.color("#F1F5F9")); textSize = 14f; setTypeface(null, android.graphics.Typeface.BOLD) }
            val l2 = TextView(this).apply {
                text = if (smp.avgMs < 0) "Ping — • Jitter — • Loss — (داده قدیمی — پینگ ثبت نشده)"
                    else "Ping ${"%.0f".format(java.util.Locale.US, smp.avgMs)} ms • Jitter ${"%.1f".format(java.util.Locale.US, smp.jitterMs)} ms • Loss ${"%.1f".format(java.util.Locale.US, smp.lossPct)}٪"
                setTextColor(Ui.color("#CBD5E1")); textSize = 13f
            }
            card.addView(l1); card.addView(l2)
            card.setOnClickListener {
                val detail = "زمان دقیق: ${History.timeStr(smp.time)}\nمنبع‌های سالم: ${smp.ok} از ${smp.total} ($pct٪)\n" +
                    if (smp.avgMs < 0) "Ping/Jitter/Loss: ثبت نشده (تست قدیمی، قبل از نسخه ۲٫۴)"
                    else "Ping: ${"%.0f".format(java.util.Locale.US, smp.avgMs)} ms\nJitter: ${"%.1f".format(java.util.Locale.US, smp.jitterMs)} ms\nLoss: ${"%.1f".format(java.util.Locale.US, smp.lossPct)}٪"
                android.app.AlertDialog.Builder(this).setTitle("جزئیات تست").setMessage(detail).setPositiveButton("بستن", null).show()
            }
            recentContainer.addView(card)
        }
        // Stability Timeline as readable rows — one event per row, wrapped text,
        // time in bold and coloured by kind (no more overlapping dump).
        timelineContainer.removeAllViews()
        if (range == History.HistoryRange.H24) {
            // events were parsed on the background thread above.
            if (events.isEmpty()) {
                val t = TextView(this); t.text = "📈 Stability Timeline: هنوز رویدادی ثبت نشده."; t.setTextColor(Ui.color("#CBD5E1")); t.textSize = 13f
                timelineContainer.addView(t)
            } else for (e in events) {
                val color = when (e.kind) { "outage-start" -> "#EF4444"; "outage-end" -> "#22C55E"; "network-change" -> "#2DD4BF"; else -> "#F59E0B" }
                val label = when (e.kind) { "outage-start" -> "شروع اختلال"; "outage-end" -> "پایان اختلال"; "network-change" -> "تغییر شبکه"; else -> e.kind }
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                    lp.topMargin = 10; layoutParams = lp
                }
                val time = TextView(this).apply { text = e.time; setTextColor(Ui.color(color)); textSize = 12f; setTypeface(null, android.graphics.Typeface.BOLD); val p2 = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT); p2.marginEnd = 16; layoutParams = p2 }
                val body = TextView(this).apply { text = "[$label] ${e.text}"; setTextColor(Ui.color("#CBD5E1")); textSize = 13f; layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f) }
                row.addView(time); row.addView(body)
                timelineContainer.addView(row)
            }
            tvHistory.text = historyText
        }
        show(sectionHistory)
            }
        }
    }

    private fun openUrl(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (e: Exception) { Toast.makeText(this, "نمی‌توانم باز کنم.", Toast.LENGTH_SHORT).show() }
    }

    // Full check (manual button only): 40+ probes + filtering detection.
    // Everything network-related runs on the shared executor. The UI block
    // only assigns precomputed values — no ping, no TLS, no gateway check on
    // the main thread (the old code ran the gateway ping and quicStatus inside
    // runOnUiThread). The shared guard (MonitoringEngine/NetworkEngine)
    // is released by submitSingle itself on completion or cancellation, so
    // a failure can never leave the app stuck in "checking" forever.
    private fun doCheck() {
        // A tap while a check runs cancels it — but v2.9 no longer restarts
        // instantly: the cancelled check keeps its key until it REALLY
        // finishes, so runCheck() below is refused while it winds down
        // (a few seconds at most — every check step has a bounded timeout).
        // The user taps again and it starts. This is the agreed behaviour:
        // a cancel must never let two checks overlap.
        if (MonitoringEngine.isCheckRunning()) MonitoringEngine.cancelCheck()
        tvStatus.text = "در حال بررسی…"
        val f = MonitoringEngine.runCheck {
            try {
                // NW-007 (v2.11.4): بودجهٔ کل ۹۰ ثانیه برای بررسی کامل،
                // با ساعت monotonic (nanoTime). در مرز هر مرحله چک
                // می‌شود؛ مرحله‌ای که بعد از بودجه برسد اجرا نمی‌شود و
                // مقدار «در دسترس نیست — بودجه زمان» می‌گیرد، ولی ثبت
                // تاریخچه و نمایش داشبورد با داده‌های همان‌قدر انجام
                // می‌شود. مرحله‌ای که موقع شروع بودجه داشته، با تایم‌اوتِ
                // خودش می‌تواند کمی از بودجه بگذرد. interrupt هم بودجه
                // را تمام‌شده می‌کند (لغو با NW-004 سازگار است: به‌جای
                // اجرای مراحل بعدی، بررسی سریع جمع می‌شود).
                val checkDeadlineNanos = System.nanoTime() + 90_000_000_000L
                fun budgetExpired(): Boolean = System.nanoTime() >= checkDeadlineNanos || Thread.currentThread().isInterrupted
                val budgetNote = "در دسترس نیست — بودجه زمان"
                val results = NetworkEngine.runProbes(false)
                // پروب‌های اطلاعاتی (Probes.scored) از شمارش سلامت حذف
                // شده‌اند: ok و okPct فقط روی پروب‌های امتیازی حساب می‌شوند.
                val scored = Probes.scored(results)
                val scoredTotal = scored.size
                val ok = scored.count { it.ok }
                val dohCf = if (budgetExpired()) emptyList() else NetworkEngine.dohIps("https://cloudflare-dns.com/dns-query", "telegram.org")
                val dohGg = if (budgetExpired()) emptyList() else NetworkEngine.dohIps("https://dns.google/resolve", "telegram.org")
                val dohQ9 = if (budgetExpired()) emptyList() else Diagnostics.dohBinaryIps("https://dns.quad9.net/dns-query", "telegram.org")
                val udpDns = if (budgetExpired()) Timed(false, 0, budgetNote) else NetworkEngine.dns("telegram.org")
                val dnsMismatch = dohCf.isNotEmpty() && dohGg.isNotEmpty() && dohCf.toSet() != dohGg.toSet()
                val tlsTg = if (budgetExpired()) Timed(false, 0, budgetNote) else NetworkEngine.tls("telegram.org")
                val tlsIg = if (budgetExpired()) Timed(false, 0, budgetNote) else NetworkEngine.tls("www.instagram.com")
                val tcpTg = if (budgetExpired()) Timed(false, 0, budgetNote) else NetworkEngine.tcp("telegram.org", 443)
                val filtering = StringBuilder()
                if (dnsMismatch) filtering.append("DNS Poisoning/Hijacking مشکوک: پاسخ DoH کلادفلر $dohCf با گوگل $dohGg متفاوت است. ")
                if (dohCf.isEmpty() && dohGg.isEmpty() && !udpDns.ok) filtering.append(if (budgetExpired()) "$budgetNote. " else "DNS: هیچ DNSای جواب نداد. ")
                if (tcpTg.ok && !tlsTg.ok) filtering.append("SNI/TLS مشکوک برای تلگرام: TCP وصل شد ولی TLS شکست خورد (${tlsTg.note}). ")
                if (tcpTg.ok && !tlsIg.ok) filtering.append("SNI/TLS مشکوک برای اینستاگرام: TCP وصل شد ولی TLS شکست خورد. ")
                if (!tcpTg.ok && tlsTg.note.contains("Reset")) filtering.append("TCP Reset مشکوک برای تلگرام. ")
                val summary = NetworkEngine.summarize(results, filtering.toString())
                val pingCf = if (budgetExpired()) PingStats("1.1.1.1", false, 0.0, 0.0, 0.0, -1, 0.0, budgetNote, completed = false, burst = 0) else NetworkEngine.pingStats("1.1.1.1")
                val pingGg = if (budgetExpired()) PingStats("8.8.8.8", false, 0.0, 0.0, 0.0, -1, 0.0, budgetNote, completed = false, burst = 0) else NetworkEngine.pingStats("8.8.8.8", 4)
                val dnsT = if (budgetExpired()) Timed(false, 0, budgetNote) else NetworkEngine.dns("google.com")
                val tcpT = if (budgetExpired()) Timed(false, 0, budgetNote) else NetworkEngine.tcp("www.google.com", 443)
                val tlsT = if (budgetExpired()) Timed(false, 0, budgetNote) else NetworkEngine.tls("www.google.com")
                val udpCf = if (budgetExpired()) Timed(false, 0, budgetNote) else NetworkEngine.udpDns("1.1.1.1")
                val quic = if (budgetExpired()) Diagnostics.QuicResult("Unknown", budgetNote) else NetworkEngine.quic("1.1.1.1")
                val mtu = if (budgetExpired()) budgetNote else NetworkEngine.mtuTest(shouldStop = ::budgetExpired)
                val trace = if (budgetExpired()) budgetNote else NetworkEngine.traceroute(shouldStop = ::budgetExpired)
                val geo = if (budgetExpired()) GeoInfo("", "", "", "", "", false) else Geo.fetch(this)
                val changeLine = if (budgetExpired()) budgetNote else Quality.detectChange(this)
                val multi = if (budgetExpired()) Quality.MultiHost(emptyList(), budgetNote, 0, budgetNote) else Quality.multiHost(shouldStop = ::budgetExpired)
                val vpn = if (budgetExpired()) false else Geo.vpnOn(this)
                val connInfo = if (budgetExpired()) budgetNote else Geo.connectionInfo(this)
                val gwIp = NetworkInfo.gateway(this)
                // null = گیت‌وی نامشخص (آی‌پی ندارد یا پینگش خطا داد)؛
                // classifyDisruption با null آن را شاهد نمی‌گیرد.
                val gwOk: Boolean? = if (gwIp == "—" || budgetExpired()) null else try { NetworkEngine.pingStats(gwIp, 3).ok } catch (_: Exception) { null }
                val cls = Quality.classifyDisruption(results, filtering.toString(), gatewayOk = gwOk, dnsOk = udpDns.ok, intlPct = summary.intlPct, domPct = summary.domPct, isVpn = vpn)
                val custom = History.customTarget(this)
                var customLine = ""
                if (custom.isNotBlank() && !budgetExpired()) {
                    val t = NetworkEngine.tls(custom)
                    customLine = "\nمقصد اختصاصی $custom: TLS ${if (t.ok) "موفق ${t.ms}ms" else "ناموفق (${t.note})"}"
                }
                val pingValid = pingCf.completed && pingCf.avgMs > 0
                val jitterValid = pingCf.completed && pingCf.lossPct <= 50
                val lossValid = pingCf.completed
                val stabValid = results.isNotEmpty()
                // Quality Score formula (Quality.compute — math unchanged since v1.9):
                // parts: Ping/40 (avgMs <50ms->40, <80->34, <120->26, <180->16, else 8; null if no valid ping)
                //   + Jitter/20 (<5ms->20, <10->16, <20->11, <40->6, else 2)
                //   + Loss/25 (0%->25, <1%->20, <3%->14, <5%->8, else 2)
                //   + Stability/15 (okPct>=95->15, >=80->12, >=60->8, >=40->4, else 1).
                // total = round(100 * validPoints / validWeights), shown ONLY when coverage
                // (validWeights/100) >= 70%; below that the result is InsufficientData (no total).
                // Inputs here: pingStats("1.1.1.1") for ping/jitter/loss, ok*100/scoredTotal for okPct (scored probes only).
                val q = AnalyticsEngine.qualityScore(if (pingCf.ok) pingCf.avgMs else 0.0, if (pingCf.ok) pingCf.jitterMs else 0.0, if (pingCf.ok) pingCf.lossPct.toDouble() else 100.0, if (scoredTotal == 0) 0 else ok * 100 / scoredTotal, pingValid = pingValid, jitterValid = jitterValid, lossValid = lossValid, stabValid = stabValid)
                val scoreTotal = when (q) { is Quality.ScoreResult.Complete -> q.total; else -> null }
                val scoreStatus = when (q) { is Quality.ScoreResult.Complete -> "Complete"; is Quality.ScoreResult.InsufficientData -> "InsufficientData"; Quality.ScoreResult.NotAvailable -> "NotAvailable" }
                // History writes happen here (background), never in the UI block.
                HistoryEngine.recordPing(this, pingCf)
                val pingHist = History.pingHistory(this)
                val lossHist = History.lossHistory(this)
                HistoryEngine.recordCheck(this, ok, scoredTotal, if (pingCf.ok) pingCf.avgMs else -1.0, if (pingCf.ok) pingCf.jitterMs else -1.0, if (pingCf.ok) pingCf.lossPct.toDouble() else -1.0, summary.intlPct, summary.domPct, scoreTotal, scoreStatus, "full")
                History.saveConnType(this, Geo.connectionType(this))
                History.addLog(this, History.dateTimeStr(System.currentTimeMillis()) + " — ${summary.title} ($ok/$scoredTotal) • بین‌الملل ${summary.intlPct}٪ • داخلی ${summary.domPct}٪ • اطمینان ${summary.confidence}٪")
                val guidanceBase = when (q) {
                    is Quality.ScoreResult.Complete -> when {
                        q.total >= 80 -> "اتصال سالم است."
                        q.total >= 50 -> "کیفیت متوسط است — پینگ یا قطعی بالاتر از حد مطلوب است."
                        else -> "کیفیت پایین است — علت را در جزئیات بررسی ببین."
                    }
                    is Quality.ScoreResult.InsufficientData -> "داده ناکافی است — پوشش فقط ${"%.0f".format(java.util.Locale.US, q.coverage * 100)}٪ است، پس عدد کیفیت نمایش داده نمی‌شود."
                    Quality.ScoreResult.NotAvailable -> "هنوز داده‌ای برای ارزیابی کیفیت نیست."
                }
                val why = if (q is Quality.ScoreResult.Complete) "\nچرا این امتیاز؟ " + scoreWhy(q, if (pingCf.ok) pingCf.avgMs else 0.0) else ""
                // NW-005 (v2.11.4): everything the UI block below needs from
                // the DB is read HERE, on the background check thread —
                // chart points (once, not twice) and the log text — so the
                // Main Thread never blocks behind restoreLock.
                val graphPts = History.pingPoints(this)
                val logText = History.log(this)
                NetExecutor.runOnMain {
                    if (isFinishing || isDestroyed) return@runOnMain
                    paintDashboard(scored, ok, pingCf, summary, q, pingHist, lossHist, guidanceBase + why, graphPts, connInfo)
                    tvIpLocal.text = NetworkInfo.localIp(this)
                    lastPublicIp = if (geo.ok) geo.ip else "—"
                    tvIpPublic.text = lastPublicIp
                    tvDns.text = NetworkInfo.dns(this)
                    tvGateway.text = NetworkInfo.gateway(this)
                    val scoreText = scoreTextFor(q)
                    tvIntl.text = "$scoreText\n${Quality.formulaText()}\n\n" +
                        "خلاصه: ${summary.sub}\nعلت احتمالی: ${summary.cause}\n\n" +
                        "🔍 تشخیص نوع اختلال: ${cls.type} (اطمینان ${cls.confidence}٪)\nشواهد: ${cls.evidence}\nشواهد واقعی تست‌ها: DoH کلادفلر ${if (dohCf.isNotEmpty()) "✅ $dohCf" else "❌"} • DoH گوگل ${if (dohGg.isNotEmpty()) "✅ $dohGg" else "❌"} • TCP تلگرام ${if (tcpTg.ok) "✅ ${tcpTg.ms}ms" else "❌ ${tcpTg.note}"} • TLS تلگرام ${if (tlsTg.ok) "✅" else "❌ ${tlsTg.note}"} • TLS اینستاگرام ${if (tlsIg.ok) "✅" else "❌"} • گیت‌وی ${when (gwOk) { true -> "✅"; false -> "❌"; null -> "نامشخص" }} • داخلی ${summary.domPct}٪ • بین‌الملل ${summary.intlPct}٪\n\n" +
                        "Multi-Host (ICMP + TCP + DNS برای هر مقصد): موفق ${multi.results.count { it.ok }}/5 • ناموفق ${multi.results.count { !it.ok }}/5${if (multi.results.size < 5) " • بررسی‌نشده ${5 - multi.results.size}/5 (بودجه زمان)" else ""}\n${multi.verdict}\nتوجه: شکست هر سه روش برای «یک» مقصد به‌تنهایی به معنی قطعی اینترنت نیست — فقط وقتی همه مقصدها با هر سه روش خراب‌اند، قطعی اینترنت محتمل است.\n" + multi.results.joinToString("\n") { "${it.host}: ICMP ${if (it.icmp) "✅" else "❌"} • TCP ${if (it.tcp) "✅" else "❌"} • DNS ${when (it.dns) { true -> "✅"; false -> "❌"; null -> "N/A" }} — ${if (it.ok) "سالم" else "خراب"}" } + "\n${multi.perfNote}\n$changeLine\n\n" +
                        "بین‌الملل: ${summary.intlPct}٪ سالم\nداخلی (ایران): ${summary.domPct}٪ سالم\n" + if (summary.domPct >= 80 && summary.intlPct < 40) "⚠️ شبکه‌ی داخلی فعال است ولی اینترنت جهانی قطع است." else "تفکیک داخلی/خارجی: داخلی از آپارات، دیجی‌کالا، دیوار، تلوبیون و ایرنا سنجیده می‌شود."
                    tvIsp.text = "اتصال: $connInfo\n" + NetworkInfo.summary(this) + "\n" +
                        if (geo.ok) "آی‌پی فعلی: ${geo.ip}\nلوکیشن آی‌پی: ${geo.city.ifBlank { "شهر در دسترس نیست" }}، ${geo.country} (${geo.countryCode})\nاپراتور/ISP آی‌پی: ${geo.isp.ifBlank { "در دسترس نیست" }}\n" + if (vpn) "✅ VPN روشن است — لوکیشن بالا، لوکیشن خروجی VPN است، نه لوکیشن واقعی تو." else "VPN خاموش است — لوکیشن بالا، لوکیشن واقعی اتصال توست."
                        else "لوکیشن آی‌پی در دسترس نبود (ipapi.co و cloudflare trace جواب ندادند)."
                    tvFilter.text = (if (filtering.isEmpty()) "فیلترینگ مشخصی با چند تست مستقل دیده نشد." else filtering.toString()) +
                        "\nمیزان اطمینان: ${summary.confidence}٪ — این نتیجه فقط از یک سایت گرفته نشده؛ DNS از ۳ منبع DoH مقایسه شد و TCP با TLS جداگانه تست شد." + customLine
                    tvLatency.text = "پینگ 1.1.1.1 [${pingCf.method}${Quality.confidenceLabel(pingCf.samples)}]: ${if (pingCf.ok) "${pingCf.avgMs}ms (min ${pingCf.minMs} / max ${pingCf.maxMs})، جیتر ${pingCf.jitterMs}ms، قطعی ${if (pingCf.completed) "${pingCf.lossPct}٪" else "N/A"}" else "ناموفق"}\n" +
                        "پینگ 8.8.8.8 [${pingGg.method}${Quality.confidenceLabel(pingGg.samples)}]: ${if (pingGg.ok) "${pingGg.avgMs}ms، جیتر ${pingGg.jitterMs}ms، قطعی ${if (pingGg.completed) "${pingGg.lossPct}٪" else "N/A"}" else "ناموفق"}\n" +
                        "زمان DNS: ${dnsT.ms}ms ${if (dnsT.ok) "(${dnsT.note})" else "ناموفق (${dnsT.note})"}\n" +
                        "زمان TCP گوگل: ${tcpT.ms}ms • زمان TLS گوگل: ${tlsT.ms}ms ${if (!tlsT.ok) "(${tlsT.note})" else ""}\n" +
                        "UDP DNS کلادفلر: ${if (udpCf.ok) "${udpCf.ms}ms" else "ناموفق"}\n" +
                        "MTU: $mtu"
                    tvNet.text = NetworkInfo.summary(this) + "\n\n" + "DNS: DoH کلادفلر/گوگل/کواد۹، DoT :853 (TLS واقعی)، UDP :53 — پاسخ تلگرام از DoH: کلادفلر $dohCf ، گوگل $dohGg ، کواد۹ $dohQ9\n" +
                        "IPv4: ${if (results.find { it.id == "ipv4" }?.ok == true) "سالم" else "مشکل"} • IPv6: ${if (results.find { it.id == "ipv6" }?.ok == true) "سالم" else "در دسترس نیست/مشکل"}\n" +
                        "QUIC/UDP 443: ${quic.state} — ${quic.reason}\n" +
                        "Traceroute تا 8.8.8.8:\n$trace"
                    tvNetSummary.text = "خلاصه شبکه: تلگرام ${if (tcpTg.ok && tlsTg.ok) "در دسترس است" else "در دسترس نیست"} • اینستاگرام ${if (tlsIg.ok) "در دسترس است" else "در دسترس نیست"} • DNS ${if (udpDns.ok || dohCf.isNotEmpty()) "سالم است" else "مشکل دارد"} • Multi-Host ${multi.results.count { it.ok }}/5 مقصد سالم • پینگ ۱٫۱٫۱٫۱ ${if (pingCf.ok) "${"%.0f".format(java.util.Locale.US, pingCf.avgMs)}ms" else "ناموفق"}"
                    tvDetailsSummary.text = "خلاصه بررسی: ${summary.title} — ${summary.sub} • امتیاز کیفیت ${when (q) { is Quality.ScoreResult.Complete -> "${q.total}/100"; else -> "—" }} • تشخیص: ${cls.type} (اطمینان ${cls.confidence}٪)"
                    val sb = StringBuilder()
                    for (r in results) {
                        sb.append(if (r.ok) "✅ " else "❌ ").append(r.name).append(" • ").append(r.detail)
                        if (r.ok) sb.append(" • ").append(r.ms).append("ms")
                        if (r.note.isNotBlank() && r.note != "کد 200") sb.append(" • ").append(r.note)
                        sb.append("\n")
                    }
                    tvProbes.text = sb.toString()
                    tvHistory.text = logText
                }
                // NW-005 (v2.11.4): the widget refresh reads the DB behind
                // restoreLock — run it on the shared executor, never inside
                // runOnMain. AppWidgetManager.updateAppWidget is a binder
                // IPC call and is safe off the Main Thread.
                NetExecutor.submit { NetWatchWidget.refreshAll(applicationContext) }
            } catch (e: Exception) {
                // NW-004/NW-007: لغو بررسی (InterruptedException) پرچم
                // interrupt را برمی‌گرداند تا نخِ استخر با پرچم پاک
                // برنگردد؛ نمایش خطا همان قبلی می‌ماند.
                if (e is InterruptedException) Thread.currentThread().interrupt()
                NetExecutor.runOnMain { if (!isFinishing && !isDestroyed) { tvStatus.text = "خطا در بررسی"; tvStatusSub.text = e.javaClass.simpleName } }
            }
            // No finally for the guard: submitSingle removes the registry
            // entry itself when the task finishes or is cancelled.
        }
        if (f != null) checkFuture = f
        if (f == null) {
            // Either a check is running, or the previous one was just
            // cancelled and is still winding down (it still owns the key).
            tvStatus.text = "در حال توقف بررسی قبلی…"
            Toast.makeText(this, "بررسی قبلی در حال توقف است — لحظه‌ای دیگر دوباره بزن", Toast.LENGTH_SHORT).show()
            return
        }
    }

    // Light auto-check (timer + background service cadence): 8 probes + one
    // ping. The full 40+ probe run is manual-only — running it every 30s in
    // the background was wasteful battery and data.
    private fun lightCheck() {
        // The timer skips this tick when any check is running — no duplicate
        // measurement, no queueing. The guard is shared with doCheck and the
        // background service, so at most one check runs in the whole app.
        val f = MonitoringEngine.runCheck {
            try {
                val results = NetworkEngine.runProbes(true)
                // پروب‌های اطلاعاتی از شمارش سلامت حذف شده‌اند (مثل doCheck).
                val scored = Probes.scored(results)
                val scoredTotal = scored.size
                val ok = scored.count { it.ok }
                val summary = NetworkEngine.summarize(results, "")
                val pingCf = NetworkEngine.pingStats("1.1.1.1")
                // Same Quality Score formula as in doCheck (see the comment there) — same inputs, same function.
                val q = AnalyticsEngine.qualityScore(if (pingCf.ok) pingCf.avgMs else 0.0, if (pingCf.ok) pingCf.jitterMs else 0.0, if (pingCf.ok) pingCf.lossPct.toDouble() else 100.0, if (scoredTotal == 0) 0 else ok * 100 / scoredTotal,
                    pingValid = pingCf.completed && pingCf.avgMs > 0,
                    jitterValid = pingCf.completed && pingCf.lossPct <= 50,
                    lossValid = pingCf.completed, stabValid = results.isNotEmpty())
                HistoryEngine.recordPing(this, pingCf)
                val pingHist = History.pingHistory(this)
                val lossHist = History.lossHistory(this)
                val scoreTotal = when (q) { is Quality.ScoreResult.Complete -> q.total; else -> null }
                val scoreStatus = when (q) { is Quality.ScoreResult.Complete -> "Complete"; is Quality.ScoreResult.InsufficientData -> "InsufficientData"; Quality.ScoreResult.NotAvailable -> "NotAvailable" }
                HistoryEngine.recordCheck(this, ok, scoredTotal, if (pingCf.ok) pingCf.avgMs else -1.0, if (pingCf.ok) pingCf.jitterMs else -1.0, if (pingCf.ok) pingCf.lossPct.toDouble() else -1.0, summary.intlPct, summary.domPct, scoreTotal, scoreStatus, "background")
                History.saveConnType(this, Geo.connectionType(this))
                val guidanceBase = when (q) {
                    is Quality.ScoreResult.Complete -> if (q.total >= 80) "اتصال سالم است." else if (q.total >= 50) "کیفیت متوسط است." else "کیفیت پایین است."
                    is Quality.ScoreResult.InsufficientData -> "داده ناکافی است."
                    Quality.ScoreResult.NotAvailable -> "هنوز داده‌ای برای ارزیابی کیفیت نیست."
                }
                // NW-005 (v2.11.4): chart points + connection info are read
                // HERE, on the background check thread, and passed to the
                // pure paintDashboard — never on the Main Thread.
                val graphPts = History.pingPoints(this)
                val connInfo = Geo.connectionInfo(this)
                NetExecutor.runOnMain {
                    if (isFinishing || isDestroyed) return@runOnMain
                    paintDashboard(scored, ok, pingCf, summary, q, pingHist, lossHist, guidanceBase, graphPts, connInfo)
                }
                // NW-005 (v2.11.4): widget refresh off the Main Thread
                // (see doCheck).
                NetExecutor.submit { NetWatchWidget.refreshAll(applicationContext) }
            } catch (e: Exception) {
                // v2.11.3 (ایراد ۱۶): catch خالی قبلی خطا را قورت می‌داد؛
                // حالا با ماژول + زمان + نوع خطا ثبت می‌شود تا علت
                // خرابی بررسی سبک در تاریخچه دیده شود. حلقه تایمر
                // همچنان نمی‌شکند (خطا اینجا تمام می‌شود).
                try { History.addLog(this, History.dateTimeStr(System.currentTimeMillis()) + " — lightCheck: خطا (${e.javaClass.simpleName})") } catch (_: Exception) { }
            }
            // No finally for the guard (see doCheck).
        }
        if (f != null) checkFuture = f
        if (f == null) return // a check is already running — skip this tick
    }

    private fun scoreTextFor(q: Quality.ScoreResult): String {
        fun comp(v: Int?, w: Int) = if (v == null) "N/A" else "$v/$w"
        return when (q) {
            is Quality.ScoreResult.Complete -> "⭐ Network Quality Score: ${q.total}/100 (Complete — پوشش داده ${"%.0f".format(java.util.Locale.US, q.coverage * 100)}٪) — Ping ${comp(q.parts.ping, 40)} • Jitter ${comp(q.parts.jitter, 20)} • Loss ${comp(q.parts.loss, 25)} • Stability ${comp(q.parts.stability, 15)}"
            is Quality.ScoreResult.InsufficientData -> "⭐ Network Quality Score: N/A (Insufficient Data — پوشش داده فقط ${"%.0f".format(java.util.Locale.US, q.coverage * 100)}٪، کمتر از ۷۰٪) — عدد کل نمایش داده نمی‌شود. Ping ${comp(q.parts.ping, 40)} • Jitter ${comp(q.parts.jitter, 20)} • Loss ${comp(q.parts.loss, 25)} • Stability ${comp(q.parts.stability, 15)}"
            Quality.ScoreResult.NotAvailable -> "⭐ Network Quality Score: N/A — هیچ مؤلفه‌ای داده معتبر ندارد."
        }
    }

    private fun missingPartsText(parts: Quality.PartScores): String {
        val m = mutableListOf<String>()
        if (parts.ping == null) m.add("Ping")
        if (parts.jitter == null) m.add("Jitter")
        if (parts.loss == null) m.add("Loss")
        if (parts.stability == null) m.add("Stability")
        return if (m.isEmpty()) "" else " (بدون ${m.joinToString("، ")})"
    }

    // Dashboard painting only: view assignments from precomputed values.
    // Used by both the full check and the light auto-check, so the two can
    // never show different numbers for the same measurement.
    // NW-005 (v2.11.4): pure — the chart points and the connection info are
    // computed on the background check thread and passed in as arguments;
    // this function does NO DB / prefs / system-service read of its own
    // (it used to call History.pingPoints(this) twice on the Main Thread).
    private fun paintDashboard(results: List<ProbeResult>, ok: Int, pingCf: PingStats, summary: Probes.Summary, q: Quality.ScoreResult, pingHist: List<Double>, lossHist: List<Double>, guidance: String, graphPoints: List<Pair<Long, Double>>, connInfo: String) {
        tvStatusSub.text = summary.title
        tvStatus.setTextColor(Ui.color(summary.color))
        // v2.11.0: the radar hero shows the same health % the old gauge did
        // (thresholds match GaugeView: >=70 online, >=40 weak, else offline).
        val okPct = if (results.isEmpty()) -1 else ok * 100 / results.size
        val radarState = when { okPct < 0 -> RadarView.UNKNOWN; okPct >= 70 -> RadarView.ONLINE; okPct >= 40 -> RadarView.WEAK; else -> RadarView.OFFLINE }
        radar.setState(radarState)
        updateStatusIcon(radarState)
        // NetWatch 2026 hero (mockup Overview): ring + verdict + stats + live probes
        try {
            if (::heroRing.isInitialized) heroRing.progress = if (okPct < 0) 0 else okPct
            if (::verdictTitle.isInitialized) verdictTitle.text = qualityWord
            if (::verdictSub.isInitialized) verdictSub.text = "${summary.title} — ${summary.sub}"
            if (::statPing.isInitialized) statPing.text = if (pingCf.ok) "${"%.0f".format(java.util.Locale.US, pingCf.avgMs)}" else "—"
            if (::statJitter.isInitialized) statJitter.text = if (pingCf.ok) "${"%.0f".format(java.util.Locale.US, pingCf.jitterMs)}" else "—"
            if (::statLoss.isInitialized) statLoss.text = if (pingCf.completed) "${pingCf.lossPct}" else "—"
            if (::probeList.isInitialized) {
                probeList.removeAllViews()
                val top = results.take(3)
                for ((idx, r) in top.withIndex()) {
                    val row = LinearLayout(this)
                    row.orientation = LinearLayout.HORIZONTAL
                    row.setBackgroundResource(R.drawable.card_tile)
                    row.setPadding(Ui.dp(this, 11f), Ui.dp(this, 11f), Ui.dp(this, 11f), Ui.dp(this, 11f))
                    val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                    lp.topMargin = if (idx == 0) 0 else Ui.dp(this, 8f)
                    row.layoutParams = lp
                    val dot = View(this)
                    val g = android.graphics.drawable.GradientDrawable()
                    val okRow = r.ok
                    g.setColor(if (okRow) 0x243EE6A8 else 0x24FFB84D)
                    g.cornerRadius = Ui.dp(this, 11f).toFloat()
                    dot.background = g
                    dot.layoutParams = LinearLayout.LayoutParams(Ui.dp(this, 30f), Ui.dp(this, 30f))
                    row.addView(dot)
                    val mid = LinearLayout(this)
                    mid.orientation = LinearLayout.VERTICAL
                    mid.layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                    mid.setPadding(Ui.dp(this, 11f), 0, 0, 0)
                    val title = TextView(this)
                    title.text = r.name
                    title.textSize = 12.5f
                    title.setTextColor(Ui.color("#F6F8FB"))
                    val sub = TextView(this)
                    sub.text = r.detail
                    sub.textSize = 10.5f
                    sub.setTextColor(Ui.color("#9AA3B2"))
                    mid.addView(title); mid.addView(sub)
                    row.addView(mid)
                    val chip = TextView(this)
                    chip.text = r.category.uppercase()
                    chip.textSize = 9f
                    chip.setTextColor(Ui.color("#9AA3B2"))
                    chip.setBackgroundResource(R.drawable.pill_neutral)
                    chip.setPadding(Ui.dp(this, 10f), Ui.dp(this, 6f), Ui.dp(this, 10f), Ui.dp(this, 6f))
                    row.addView(chip)
                    val valTv = TextView(this)
                    valTv.text = if (r.ok) "${r.ms} ms" else "—"
                    valTv.textSize = 12.5f
                    valTv.setTextColor(Ui.color(if (okRow) "#3EE6A8" else "#FFB84D"))
                    valTv.setPadding(Ui.dp(this, 11f), 0, 0, 0)
                    row.addView(valTv)
                    probeList.addView(row)
                }
            }
        } catch (e: Exception) { /* hero is decorative — never break dashboard */ }
        tvStatusNet.text = connInfo + " • $ok از ${results.size} منبع سالم"
        tvStatPing.text = if (pingCf.ok) "${"%.0f".format(java.util.Locale.US, pingCf.avgMs)} ms" else "—"
        tvStatPingSub.text = if (pingCf.ok) "min ${"%.0f".format(java.util.Locale.US, pingCf.minMs)} / max ${"%.0f".format(java.util.Locale.US, pingCf.maxMs)} ms" else "ناموفق"
        tvStatLoss.text = if (pingCf.completed) "${pingCf.lossPct}٪" else "N/A"
        tvStatLossSub.text = if (pingCf.completed) "۴ بسته ICMP" else "داده ناکافی"
        val qualityWord = when (q) {
            is Quality.ScoreResult.Complete -> when { q.total >= 80 -> "عالی"; q.total >= 50 -> "خوب"; else -> "ضعیف" }
            is Quality.ScoreResult.InsufficientData -> "داده ناکافی"
            Quality.ScoreResult.NotAvailable -> "—"
        }
        tvStatus.text = qualityWord
        tvStatusSub.text = "${summary.title} — ${summary.sub}"
        // v2.11.1 Phase 1b: sparklines removed from the Home stat cards; the
        // trend still lives in the 60-second chart below (graph.points).
        when (q) {
            is Quality.ScoreResult.Complete -> {
                tvScoreValue.text = "${q.total}"
                scoreBar.progress = q.total
                tvScoreBadge.text = "Complete"
                tvScoreBadge.setTextColor(Ui.color("#22C55E"))
                tvScoreCoverage.text = "پوشش داده ${"%.0f".format(java.util.Locale.US, q.coverage * 100)}٪ — امتیاز کامل و معتبر است." + missingPartsText(q.parts)
            }
            is Quality.ScoreResult.InsufficientData -> {
                tvScoreValue.text = "—"
                scoreBar.progress = 0
                tvScoreBadge.text = "Insufficient Data"
                tvScoreBadge.setTextColor(Ui.color("#F59E0B"))
                tvScoreCoverage.text = "پوشش داده فقط ${"%.0f".format(java.util.Locale.US, q.coverage * 100)}٪ (کمتر از ۷۰٪) — عدد کل نمایش داده نمی‌شود." + missingPartsText(q.parts)
            }
            Quality.ScoreResult.NotAvailable -> {
                tvScoreValue.text = "—"
                scoreBar.progress = 0
                tvScoreBadge.text = "Not Available"
                tvScoreBadge.setTextColor(Ui.color("#EF4444"))
                tvScoreCoverage.text = "هیچ مؤلفه‌ای داده معتبر ندارد."
            }
        }
        fun comp2(v: Int?, w: Int) = if (v == null) "N/A" else "$v/$w"
        val partsForCard = when (q) {
            is Quality.ScoreResult.Complete -> q.parts
            is Quality.ScoreResult.InsufficientData -> q.parts
            Quality.ScoreResult.NotAvailable -> Quality.PartScores(null, null, null, null)
        }
        tvScoreParts.text = "Ping ${comp2(partsForCard.ping, 40)}  •  Jitter ${comp2(partsForCard.jitter, 20)}  •  Loss ${comp2(partsForCard.loss, 25)}  •  Stability ${comp2(partsForCard.stability, 15)}"
        graph.points = graphPoints
        val st = ChartData.stats(graphPoints)
        tvChartStats.text = if (st.valid == 0) "Min — • Avg — • Max —" else "Min ${"%.0f".format(java.util.Locale.US, st.min)}ms • Avg ${"%.0f".format(java.util.Locale.US, st.avg)}ms • Max ${"%.0f".format(java.util.Locale.US, st.max)}ms"
        tvGuidance.text = guidance
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        History.ensureRecovered(this)
        Bridge.installCrashHandler(this) // Bridge Phase 1: chained handler installed in NetWatchApp; this re-asserts it (idempotent)
        // NetWatch 2026: edge-to-edge over aurora (transparent bars, floating tab).
        window.statusBarColor = 0x00000000
        window.navigationBarColor = 0x00000000
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.setStatusBarContrastEnforced(false)
            window.setNavigationBarContrastEnforced(false)
        }
        setContentView(R.layout.activity_main)
        // Aurora is declared in activity_main.xml (FrameLayout behind content).
        // Do NOT add it programmatically into the LinearLayout — it would push
        // the ScrollView to 0 height (v2.13.0 bug: app showed aurora only).
        requestRuntimePermissions()
        askGeoConsentOnce()
        tvStatus = findViewById(R.id.tvStatus); tvStatusSub = findViewById(R.id.tvStatusSub); tvCount = findViewById(R.id.tvCount)
        tvProbes = findViewById(R.id.tvProbes); tvHistory = findViewById(R.id.tvHistory); tvAbout = findViewById(R.id.tvAbout)
        // About version: dynamic from PackageInfo (never hardcode — v2.14.0 bug showed 2.11.0)
        try {
            val vn = packageManager.getPackageInfo(packageName, 0).versionName
            findViewById<TextView>(R.id.tvAboutVersion).text = "Version $vn"
        } catch (e: Exception) { }
        tvIntl = findViewById(R.id.tvIntl); tvIsp = findViewById(R.id.tvIsp); tvFilter = findViewById(R.id.tvFilter)
        tvLatency = findViewById(R.id.tvLatency); tvNet = findViewById(R.id.tvNet)
        graph = findViewById(R.id.graph)
        sectionHome = findViewById(R.id.sectionHome); sectionHistory = findViewById(R.id.sectionHistory); sectionNetwork = findViewById(R.id.sectionNetwork); sectionGaming = findViewById(R.id.sectionGaming); sectionSettings = findViewById(R.id.sectionSettings)
        tvGamingSum = findViewById(R.id.tvGamingSum)
        btnBg = findViewById(R.id.btnBg)
        radar = findViewById(R.id.radar); ivStatusIcon = findViewById(R.id.ivStatusIcon)
        tvStatPing = findViewById(R.id.tvStatPing); tvStatPingSub = findViewById(R.id.tvStatPingSub)
        tvStatLoss = findViewById(R.id.tvStatLoss); tvStatLossSub = findViewById(R.id.tvStatLossSub)
        tvIpLocal = findViewById(R.id.tvIpLocal); tvIpPublic = findViewById(R.id.tvIpPublic)
        tvIpLocal.text = "— (بعد از اولین تست کامل)"; tvIpPublic.text = "— (بعد از اولین تست کامل)"
        tvDns = findViewById(R.id.tvDns); tvGateway = findViewById(R.id.tvGateway)
        tvDns.text = "— (بعد از اولین تست کامل)"; tvGateway.text = "— (بعد از اولین تست کامل)"
        tvNetSummary = findViewById(R.id.tvNetSummary); tvDetailsSummary = findViewById(R.id.tvDetailsSummary)
        netTechContainer = findViewById(R.id.netTechContainer); btnNetTechToggle = findViewById(R.id.btnNetTechToggle)
        graphHistory = findViewById(R.id.graphHistory); recentContainer = findViewById(R.id.recentContainer); timelineContainer = findViewById(R.id.timelineContainer); tvChartRange = findViewById(R.id.tvChartRange)
        tvAutoTestVal = findViewById(R.id.tvAutoTestVal); tvAlertVal = findViewById(R.id.tvAlertVal)
        tvStatusNet = findViewById(R.id.tvStatusNet); tvChartStats = findViewById(R.id.tvChartStats)
        tvGuidance = findViewById(R.id.tvGuidance); detailsContainer = findViewById(R.id.detailsContainer)
        btnDetailsToggle = findViewById(R.id.btnDetailsToggle)
        tvScoreValue = findViewById(R.id.tvScoreValue); tvScoreBadge = findViewById(R.id.tvScoreBadge)
        tvScoreCoverage = findViewById(R.id.tvScoreCoverage); tvScoreParts = findViewById(R.id.tvScoreParts)
        scoreBar = findViewById(R.id.scoreBar)
        navHome = findViewById(R.id.navHome); navGaming = findViewById(R.id.navGaming); navHistory = findViewById(R.id.navHistory); navLab = findViewById(R.id.navLab); navSettings = findViewById(R.id.navSettings)
        // NetWatch 2026 mockup views
        sectionInsights = findViewById(R.id.sectionInsights); navInsights = findViewById(R.id.navInsights)
        heroRing = findViewById(R.id.heroRing); rangeSeg = findViewById(R.id.rangeSeg); probeList = findViewById(R.id.probeList)
        verdictTitle = findViewById(R.id.verdictTitle); verdictSub = findViewById(R.id.verdictSub)
        statPing = findViewById(R.id.statPing); statJitter = findViewById(R.id.statJitter); statLoss = findViewById(R.id.statLoss)
        speedDial = findViewById(R.id.speedDial); dialPing = findViewById(R.id.dialPing); dialJitter = findViewById(R.id.dialJitter); dialLoss = findViewById(R.id.dialLoss)
        lastTests = findViewById(R.id.lastTests); btnStartTest = findViewById(R.id.btnStartTest)
        insightDetail = findViewById(R.id.insightDetail); assistantText = findViewById(R.id.assistantText)
        tvSpeedDown = findViewById(R.id.tvSpeedDown); tvSpeedUp = findViewById(R.id.tvSpeedUp)
        tvSpeedDownSub = findViewById(R.id.tvSpeedDownSub); tvSpeedUpSub = findViewById(R.id.tvSpeedUpSub)
        tvSpeedStatus = findViewById(R.id.tvSpeedStatus)
        tileSpeedDown = findViewById(R.id.tileSpeedDown); tileSpeedUp = findViewById(R.id.tileSpeedUp)
        loadSavedSpeedResult()
        // v2.11.1 Phase 1b: the speed tiles run the existing test (same
        // warning dialog via askAndRunSpeedTest); the old card button is gone.
        tileSpeedDown.setOnClickListener { askAndRunSpeedTest() }
        tileSpeedUp.setOnClickListener { askAndRunSpeedTest() }

        tvAbout.text = "پروتکل‌ها و مقصدها (v2.6):\n\n" +
            "• ذخیره‌سازی: تاریخچه و نمونه‌های پینگ در پایگاه داده داخلی (SQLite) ذخیره می‌شوند و تا ۳۰ روز نگه داشته می‌شوند؛ بررسی خودکار فقط یک تست سبک (۸ پروب) انجام می‌دهد و تست کامل ۴۰+ پروب فقط با دکمه «بررسی» اجرا می‌شود تا باتری و اینترنت کمتر مصرف شود.\n" +
            "• HTTPS/HTTP: کلادفلر، گوگل، Akamai، Fastly، تلگرام، اینستاگرام، واتس‌اپ، سیگنال، دیسکورد، یوتیوب، گیت‌هاب، گیت‌لب، آپارات، دیجی‌کالا، دیوار، تلوبیون، ایرنا\n" +
            "• DNS: DoH (کلادفلر/گوگل/کواد۹)، DoT :853، UDP :53، DNS معمولی — پاسخ‌ها بین ۳ منبع مقایسه می‌شوند تا DNS Poisoning مشخص شود.\n" +
            "• TLS: هندشیک جداگانه برای تلگرام/اینستاگرام/گوگل؛ اگر TCP وصل شود ولی TLS نه، SNI/TLS مشکوک است.\n" +
            "• TCP/ICMP/UDP/QUIC: پینگ ICMP، TCP :443، UDP DNS واقعی، UDP 443 برای QUIC (بدون هندشیک کامل پاسخی نمی‌رسد، پس «نامشخص» گزارش می‌شود نه شکست).\n" +
            "• MTU با ping -M do و Traceroute با ping -t — در گوشی بدون روت بهترین روش ممکن است؛ اگر ping سیستم در دسترس نباشد، این دو بخش «در دسترس نیست» می‌گویند.\n\n" +
            "محدودیت‌های صادقانه:\n" +
            "• نت‌بلاکس API عمومی رایگان ندارد؛ فقط سایتش چک می‌شود.\n" +
            "• اندروید در پس‌زمینه (Doze) کار را به تاخیر می‌اندازد؛ مانیتورینگ پس‌زمینه با Foreground Service و اعلان انجام می‌شود و فاصله را می‌توانی ۳۰ ثانیه / ۱ دقیقه / ۵ دقیقه بگذاری تا باتری و اینترنت کمتر مصرف شود.\n" +
            "• لوکیشن VPN از آی‌پی فعلی (ipapi.co) خوانده می‌شود؛ اگر VPN روشن باشد، همان کشور/شهر خروجی VPN است."

        findViewById<ImageView>(R.id.btnMenu).setOnClickListener { anchor ->
            val menu = PopupMenu(this, anchor)
            menu.menu.add("فرمول امتیاز")
            menu.menu.add("مانیتورینگ پس‌زمینه")
            menu.menu.add("تنظیمات")
            menu.menu.add("پل Muse")
            menu.menu.add("هوشمند")
            menu.setOnMenuItemClickListener { item ->
                when (item.title.toString()) {
                    "فرمول امتیاز" -> android.app.AlertDialog.Builder(this).setTitle("فرمول Network Quality Score").setMessage(Quality.formulaText()).setPositiveButton("فهمیدم", null).show()
                    "مانیتورینگ پس‌زمینه" -> btnBg.performClick()
                    "تنظیمات" -> show(sectionSettings)
                    // Bridge Phase 2: the independent MUSE BRIDGE page.
                    "پل Muse" -> startActivity(Intent(this, BridgeActivity::class.java))
                    // Intelligence Core (Phase 1): the independent AI page.
                    "هوشمند" -> startActivity(Intent(this, AiActivity::class.java))
                }
                true
            }
            menu.show()
        }
        btnNetTechToggle.setOnClickListener {
            val open = netTechContainer.visibility != View.VISIBLE
            netTechContainer.visibility = if (open) View.VISIBLE else View.GONE
            btnNetTechToggle.text = if (open) "پنهان کردن جزئیات فنی شبکه" else "نمایش جزئیات فنی شبکه"
            // v2.11.3 (ایراد ۱۰): جزئیات فنی شامل نام شبکه Wi-Fi (SSID)
            // است — تنها جایی که مجوز موقعیت لازم می‌شود، همین‌جاست.
            if (open) requestLocationForSsid()
        }
        btnDetailsToggle.setOnClickListener {
            val open = detailsContainer.visibility != View.VISIBLE
            detailsContainer.visibility = if (open) View.VISIBLE else View.GONE
            btnDetailsToggle.text = if (open) "پنهان کردن جزئیات بررسی" else "نمایش جزئیات بررسی"
        }
        findViewById<Button>(R.id.btnCheck).setOnClickListener { doCheck() }
        btnBg.setOnClickListener {
            if (MonitorService.running) {
                val i = Intent(this, MonitorService::class.java); i.action = "STOP"; startService(i)
                btnBg.text = "▶  مانیتورینگ پس‌زمینه (با اعلان)"
                Toast.makeText(this, "مانیتورینگ پس‌زمینه متوقف شد.", Toast.LENGTH_SHORT).show()
                radar.setSweeping(auto)
            } else {
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(Intent(this, MonitorService::class.java)) else startService(Intent(this, MonitorService::class.java))
                btnBg.text = "⏸  توقف مانیتورینگ پس‌زمینه"
                Toast.makeText(this, "مانیتورینگ پس‌زمینه روشن شد؛ ویجت هم به‌روز می‌شود.", Toast.LENGTH_LONG).show()
                radar.setSweeping(true)
            }
        }
        // v2.9.6 — exports go to Downloads/NetWatch/ via ExportHelper and
        // report back with a dialog (exact filename, path, Open folder,
        // Share, exact error cause) instead of a Toast with a private path.
        findViewById<Button>(R.id.btnCsv).setOnClickListener {
            Toast.makeText(this, "گزارش CSV در حال ساخت است…", Toast.LENGTH_SHORT).show()
            NetExecutor.submitRestore {
                val r = History.exportCsv(this)
                NetExecutor.runOnMain { if (!isFinishing && !isDestroyed) ExportHelper.showExportDialog(this, "گزارش CSV", listOf("CSV" to r)) }
            }
        }
        findViewById<Button>(R.id.btnJson).setOnClickListener {
            Toast.makeText(this, "گزارش JSON در حال ساخت است…", Toast.LENGTH_SHORT).show()
            NetExecutor.submitRestore {
                val r = History.exportJson(this)
                NetExecutor.runOnMain { if (!isFinishing && !isDestroyed) ExportHelper.showExportDialog(this, "گزارش JSON", listOf("JSON" to r)) }
            }
        }
        findViewById<Button>(R.id.navHome).setOnClickListener { show(sectionHome) }
        // v2.12.0 (design): 4 tabs — Status / Tools / History / Settings.
        findViewById<Button>(R.id.navGaming).setOnClickListener { show(sectionGaming) }
        findViewById<Button>(R.id.btnToolsNetwork).setOnClickListener { show(sectionNetwork) }
        findViewById<Button>(R.id.btnToolsAi).setOnClickListener { startActivity(Intent(this, AiActivity::class.java)) }
        findViewById<Button>(R.id.navHistory).setOnClickListener { refreshHistory(History.HistoryRange.H24) }
        // NWA-16: LAB lives in src/debug only; the nav entry stays hidden.
        findViewById<Button>(R.id.navLab).visibility = View.GONE
        findViewById<Button>(R.id.navSettings).setOnClickListener { show(sectionSettings) }
        findViewById<Button>(R.id.navInsights).setOnClickListener { show(sectionInsights) }
        btnStartTest.setOnClickListener { askAndRunSpeedTest() }
        rangeSeg.listener = object : SegmentedControl.OnRangeSelected {
            override fun onSelected(range: String) { /* History range filter — wired to refreshHistory */ }
        }
        findViewById<LinearLayout>(R.id.btnOpenNetwork).setOnClickListener { show(sectionNetwork) }
        findViewById<Button>(R.id.btnHistClear).setOnClickListener { findViewById<Button>(R.id.btnClear).performClick() }
        findViewById<Button>(R.id.btnOpenGaming).setOnClickListener { startActivity(Intent(this, GamingActivity::class.java)) }
        // NWA-07 (v2.12.0): 1 / 5 (default) / 15 minutes. 30 s is no longer offered.
        fun intervalLabel(sec: Int) = when { sec <= 60 -> "1 min"; sec <= 300 -> "5 min"; else -> "15 min" }
        tvAutoTestVal.text = intervalLabel(History.intervalSec(this))
        findViewById<LinearLayout>(R.id.btnAutoTestRow).setOnClickListener {
            val cur = History.intervalSec(this)
            val next = when { cur <= 60 -> 300; cur <= 300 -> 900; else -> 60 }
            History.setInterval(this, next); secondsLeft = next
            tvAutoTestVal.text = intervalLabel(next)
            Toast.makeText(this, "فاصله بررسی خودکار: ${intervalLabel(next)}", Toast.LENGTH_SHORT).show()
        }
        tvAlertVal.text = "${History.alertThreshold(this)}٪"
        findViewById<LinearLayout>(R.id.btnAlertRow).setOnClickListener {
            val next = when (History.alertThreshold(this)) { 40 -> 50; 50 -> 70; else -> 40 }
            History.setAlertThreshold(this, next)
            tvAlertVal.text = "$next٪"
            Toast.makeText(this, "هشدار قطعی وقتی دسترسی کمتر از $next٪ شد.", Toast.LENGTH_SHORT).show()
        }
        val swLive = findViewById<android.widget.Switch>(R.id.swLive)
        swLive.isChecked = History.livePingOn(this)
        swLive.setOnCheckedChangeListener { _, on ->
            History.setLivePing(this, on)
            if (on) {
                if (!MonitorService.running) { if (Build.VERSION.SDK_INT >= 26) startForegroundService(Intent(this, MonitorService::class.java)) else startService(Intent(this, MonitorService::class.java)) }
                Toast.makeText(this, "پینگ زنده روشن شد — ویجت هر ۵ ثانیه به‌روز می‌شود. (هر ثانیه ممکن نیست؛ باتری و محدودیت اندروید)", Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, "پینگ زنده خاموش شد.", Toast.LENGTH_SHORT).show()
            }
        }
        val swAuto = findViewById<android.widget.Switch>(R.id.swAuto)
        swAuto.isChecked = auto
        swAuto.setOnCheckedChangeListener { _, on -> auto = on; if (on) secondsLeft = History.intervalSec(this); Toast.makeText(this, if (on) "بررسی خودکار روشن شد." else "بررسی خودکار خاموش شد.", Toast.LENGTH_SHORT).show(); updateRadarSweep() }
        // The app is dark-only: the switch is shown checked and disabled, not
        // a fake control that springs back with a toast. The language row had a
        // "soon" dialog and no real function, so it has no click handler now —
        // the row itself is removed from the layout (see activity_main.xml).
        // v2.12.0 (design): theme mode dark → light → system. The activity
        // is recreated so every screen picks up the new tokens.
        val tvThemeVal = findViewById<TextView>(R.id.tvThemeVal)
        fun themeLabel(m: String) = getString(when (m) { ThemeMode.LIGHT -> R.string.theme_light; ThemeMode.SYSTEM -> R.string.theme_system; else -> R.string.theme_dark })
        tvThemeVal.text = themeLabel(ThemeMode.get(this))
        findViewById<LinearLayout>(R.id.btnThemeRow).setOnClickListener {
            val next = ThemeMode.next(ThemeMode.get(this))
            ThemeMode.set(this, next)
            recreate()
        }
        // NWA-07: messenger/social probes in periodic checks (default off).
        val swBgSocial = findViewById<android.widget.Switch>(R.id.swBgSocial)
        swBgSocial.isChecked = History.bgSocialProbes(this)
        swBgSocial.setOnCheckedChangeListener { _, on -> History.setBgSocialProbes(this, on) }
        findViewById<LinearLayout>(R.id.btnTestOptions).setOnClickListener {
            android.app.AlertDialog.Builder(this).setTitle("Test Options — DNS Benchmark").setItems(arrayOf("۵ دور (P95 کم‌اعتبار)", "۲۰ دور (پیش‌فرض)")) { _, which ->
                // NW-008: 50 rounds is gone — the cap is 20 (see btnDnsBench).
                val rounds = when (which) { 0 -> 5; else -> 20 }
                History.setDnsRounds(this, rounds)
                Toast.makeText(this, "DNS Benchmark: $rounds دور", Toast.LENGTH_SHORT).show()
            }.show()
        }
        findViewById<LinearLayout>(R.id.btnSecurity).setOnClickListener {
            android.app.AlertDialog.Builder(this).setTitle("Security & Privacy").setMessage("همه داده‌ها فقط روی همین گوشی ذخیره می‌شوند؛ هیچ حسابی لازم نیست.\n\nپروتکل‌ها فقط به مقصدهای عمومی وصل می‌شوند (کلادفلر، گوگل، تلگرام و…). لوکیشن آی‌پی فقط پس از رضایت تو و فقط از طریق HTTPS (ipapi.co و در صورت خطا cloudflare.com/cdn-cgi/trace) خوانده می‌شود؛ IP عمومی ویجت هم فقط با همین رضایت از cloudflare.com/cdn-cgi/trace خوانده می‌شود. پروب‌های پیام‌رسان در بررسی دوره‌ای فقط با روشن‌کردن گزینهٔ مربوط در تنظیمات اجرا می‌شوند.\n\nنت‌بلاکس API عمومی رایگان ندارد؛ فقط سایتش چک می‌شود.\n\nسرور واقعی بازی Unknown است؛ اپ به ترافیک بازی دسترسی ندارد.").setPositiveButton("فهمیدم", null).show()
        }
        findViewById<LinearLayout>(R.id.btnAboutRow).setOnClickListener {
            // NW-A25 (v2.12.1): one PackageInfo read; SDK levels from the installed
            // ApplicationInfo instead of fixed text.
            val pi = try { packageManager.getPackageInfo(packageName, 0) } catch (e: Exception) { null }
            @Suppress("DEPRECATION") val code = pi?.versionCode?.toString() ?: "?"
            val ai = applicationInfo
            val minSdk = if (Build.VERSION.SDK_INT >= 24) "API ${ai.minSdkVersion}" else "API 21"
            android.app.AlertDialog.Builder(this).setTitle("About NetWatch").setMessage("NetWatch v${pi?.versionName ?: "?"} (code $code)\nPackage: $packageName\nMin $minSdk • Target API ${ai.targetSdkVersion}\n\nمحدودیت‌های صادقانه: نت‌بلاکس API ندارد؛ تست QUIC فقط بستهٔ Version Negotiation را می‌سنجد؛ سرور واقعی بازی Unknown است؛ مانیتورینگ طولانی و باتری فقط روی گوشی واقعی قابل سنجش است.").setPositiveButton("فهمیدم", null).show()
        }
        findViewById<Button>(R.id.btnCheckUpdates).setOnClickListener { openUrl("https://github.com/AksellVarol/NetWatch/releases") }
        findViewById<Button>(R.id.btnCustomTg).setOnClickListener { History.setCustomTarget(this, "telegram.org"); Toast.makeText(this, "مقصد اختصاصی: telegram.org", Toast.LENGTH_SHORT).show() }
        findViewById<Button>(R.id.btnCustomIg).setOnClickListener { History.setCustomTarget(this, "instagram.com"); Toast.makeText(this, "مقصد اختصاصی: instagram.com", Toast.LENGTH_SHORT).show() }
        // NWA-35/36 (v2.12.0): free-form custom target, validated as a
        // hostname/IP (no leading "-", no spaces, ≤253 chars) before saving.
        findViewById<Button>(R.id.btnCustomFree).setOnClickListener {
            val et = android.widget.EditText(this).apply { setText(History.customTarget(this@MainActivity)); hint = "example.com"; isSingleLine = true }
            android.app.AlertDialog.Builder(this).setTitle("مقصد اختصاصی").setView(et)
                .setPositiveButton("ذخیره") { _, _ ->
                    val h = et.text.toString().trim().lowercase(java.util.Locale.ROOT).removePrefix("https://").removePrefix("http://").trimEnd('/')
                    if (Diagnostics.isSafeHost(h) && h.contains('.')) { History.setCustomTarget(this, h); Toast.makeText(this, "مقصد اختصاصی: $h", Toast.LENGTH_SHORT).show() }
                    else Toast.makeText(this, "نام میزبان نامعتبر است.", Toast.LENGTH_LONG).show()
                }.setNegativeButton("لغو", null).show()
        }
        findViewById<Button>(R.id.btnNetblocks).setOnClickListener { openUrl("https://netblocks.org/") }
        // NWA-16 (v2.12.0): LabActivity exists only in debug builds; it is
        // opened by class name so release code has no reference to it.
        val labClass = try { Class.forName("com.aksell.netwatch.LabActivity") } catch (e: ClassNotFoundException) { null }
        val btnLab = findViewById<Button>(R.id.btnLab)
        if (labClass == null) btnLab.visibility = View.GONE
        else btnLab.setOnClickListener { startActivity(Intent(this, labClass)) }
        findViewById<Button>(R.id.btnDns5).setOnClickListener { History.setDnsRounds(this, 5); Toast.makeText(this, "DNS Benchmark: ۵ دور (P95 اعتبار پایین دارد)", Toast.LENGTH_SHORT).show() }
        findViewById<Button>(R.id.btnDns20).setOnClickListener { History.setDnsRounds(this, 20); Toast.makeText(this, "DNS Benchmark: ۲۰ دور", Toast.LENGTH_SHORT).show() }
        findViewById<Button>(R.id.btnDnsBench).setOnClickListener {
            // NW-008: tapping again while a benchmark runs cancels it —
            // no second button needed. The bench thread polls dnsBenchStop
            // between rounds (Quality.dnsBenchmarkRounds), so the stop
            // lands within one in-flight DNS call (~4-5s). The whole run
            // lives on benchPool, never on the shared 4-thread pool.
            if (dnsBenchFuture?.isDone == false) {
                dnsBenchStop = true
                NetExecutor.cancel(dnsBenchFuture)
                dnsBenchFuture = null
                tvNet.text = "DNS Benchmark متوقف شد."
                return@setOnClickListener
            }
            dnsBenchStop = false
            tvNet.text = "DNS Benchmark در حال اجراست… برای لغو، دوباره دکمه را بزن."
            dnsBenchFuture = NetExecutor.submitBench {
                // NW-008: hard cap 20 — a stale stored value of 50 is
                // clamped here and again inside dnsBenchmarkRounds.
                val rounds = History.dnsRounds(this).coerceIn(1, 20)
                val bench = Quality.dnsBenchmarkRounds(rounds) { dnsBenchStop }
                val stopped = dnsBenchStop
                val best = bench.filter { it.successPct > 0 }.minByOrNull { it.medianMs }
                val txt = if (bench.isEmpty()) "DNS Benchmark متوقف شد — نتیجه‌ای ثبت نشد."
                    else "🔍 DNS Benchmark ($rounds دور برای هر DNS):\n" + bench.joinToString("\n\n") { "${it.name}: Median ${it.medianMs}ms • P95 ${it.p95Ms}ms • موفقیت ${it.successPct}٪ • دورها: ${it.rounds.joinToString(", ")}ms\n${it.cacheNote}" } + "\n\nبهترین (بر اساس Median): ${best?.name ?: "هیچ‌کدام"}" + if (stopped) "\n\n(متوقف شد؛ نتایج ناقص است — فقط DNSهایی که همه دورهایشان تمام شد نشان داده شده‌اند.)" else ""
                NetExecutor.runOnMain { if (!isFinishing && !isDestroyed) { tvNet.text = txt; show(sectionNetwork) } }
            }
        }
        findViewById<Button>(R.id.btnBackupSaf).setOnClickListener {
            val i = Intent(Intent.ACTION_CREATE_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.type = "application/json"; i.putExtra(Intent.EXTRA_TITLE, "netwatch-backup.json"); startActivityForResult(i, 1001)
        }
        findViewById<Button>(R.id.btnRestoreSaf).setOnClickListener {
            val i = Intent(Intent.ACTION_OPEN_DOCUMENT); i.addCategory(Intent.CATEGORY_OPENABLE); i.type = "application/json"; startActivityForResult(i, 1002)
        }
        val sw = findViewById<android.widget.Switch>(R.id.swAlerts)
        sw.isChecked = History.alertsOn(this)
        sw.setOnCheckedChangeListener { _, on -> History.setAlertsOn(this, on); Toast.makeText(this, if (on) "اعلان‌ها روشن شد." else "اعلان‌ها خاموش شد.", Toast.LENGTH_SHORT).show() }
        findViewById<Button>(R.id.btnH24).setOnClickListener { refreshHistory(History.HistoryRange.H24) }
        findViewById<Button>(R.id.btnH7).setOnClickListener { refreshHistory(History.HistoryRange.D7) }
        findViewById<Button>(R.id.btnH30).setOnClickListener { refreshHistory(History.HistoryRange.D30) }
        findViewById<Button>(R.id.btnSelfTest).setOnClickListener {
            tvAbout.text = "🧪 تست خودکار در حال اجراست…"
            NetExecutor.submit {
                val results = NetworkEngine.runProbes(false)
                val g = NetworkEngine.ping("1.1.1.1", 5)
                val pass = results.count { it.ok }
                val txt = "🧪 تست خودکار — ${results.size} پروتکل: $pass موفق، ${results.size - pass} ناموفق\n" +
                    "پینگ 1.1.1.1: ${if (g.received > 0) "✅ ${"%.0f".format(java.util.Locale.US, g.avgMs)}ms" else "❌ بدون پاسخ (ICMP مسدود؟ TCP جایگزین را امتحان کن)"}\n" +
                    "DNS: ${if (results.any { it.name.contains("DoH") && it.ok }) "✅" else "❌" } • TCP:443: ${if (results.any { it.name.contains("TCP") && it.ok }) "✅" else "❌" } • IPv6: ${if (results.any { it.name.contains("IPv6") && it.ok }) "✅" else "❌/در دسترس نیست" }\n" +
                    "تاریخچه ساعتی ISP: " + History.hourlySummary(this)
                NetExecutor.runOnMain { if (!isFinishing && !isDestroyed) tvAbout.text = txt }
            }
        }
        findViewById<Button>(R.id.btnPdf).setOnClickListener {
            Toast.makeText(this, "گزارش PDF در حال ساخت است…", Toast.LENGTH_SHORT).show()
            NetExecutor.submitRestore {
                val r = History.exportPdf(this)
                NetExecutor.runOnMain { if (!isFinishing && !isDestroyed) ExportHelper.showExportDialog(this, "گزارش PDF", listOf("PDF" to r)) }
            }
        }
        findViewById<Button>(R.id.btnBackup).setOnClickListener {
            Toast.makeText(this, "پشتیبان در حال ساخت است…", Toast.LENGTH_SHORT).show()
            NetExecutor.submitRestore {
                val f = History.backup(this)
                NetExecutor.runOnMain { if (!isFinishing && !isDestroyed) Toast.makeText(this, "پشتیبان ذخیره شد: ${f.absolutePath}", Toast.LENGTH_LONG).show() }
            }
        }
        findViewById<Button>(R.id.btnRestore).setOnClickListener {
            Toast.makeText(this, "بازیابی در حال انجام است…", Toast.LENGTH_SHORT).show()
            NetExecutor.submitRestore {
                val reason = History.restoreReason(this)
                NetExecutor.runOnMain {
                    if (!isFinishing && !isDestroyed) Toast.makeText(this, when (reason) {
                        "OK" -> "بازیابی شد."
                        "NOT_FOUND" -> "پشتیبانی پیدا نشد."
                        else -> "بازیابی ناموفق بود — $reason"
                    }, Toast.LENGTH_LONG).show()
                }
            }
        }
        // NW-005 (v2.11.4): the connection-profile log line is written on
        // the background thread below, together with the first history read.
        findViewById<Button>(R.id.btnClear).setOnClickListener {
            android.app.AlertDialog.Builder(this).setTitle("حذف همه تاریخچه؟").setMessage("همه تاریخچه، نمونه‌ها و گزارش‌های گیمینگ پاک می‌شوند. این کار قابل برگشت نیست، مگر اینکه پشتیبان داشته باشی. ادامه می‌دهی؟")
                .setPositiveButton("بله، پاک کن") { _, _ -> History.clearAll(this); tvHistory.text = ""; Toast.makeText(this, "همه تاریخچه حذف شد.", Toast.LENGTH_LONG).show() }
                .setNegativeButton("لغو", null).show()
        }
        findViewById<Button>(R.id.btnRadar).setOnClickListener { openUrl("https://radar.cloudflare.com/ir") }
        findViewById<Button>(R.id.btnIoda).setOnClickListener { openUrl("https://ioda.caida.org/ioda/dashboard#view=inspect&entity=country/IR&last=24") }
        secondsLeft = History.intervalSec(this)
        tvIpLocal.text = NetworkInfo.localIp(this)
        tvIpPublic.text = lastPublicIp
        tvDns.text = NetworkInfo.dns(this)
        tvGateway.text = NetworkInfo.gateway(this)
        // NW-005/NW-012 (v2.11.4): the first history paint (chart points,
        // newest sample, log text) reads the DB / prefs behind restoreLock,
        // so it runs on the shared executor; only the view assignments come
        // back to the Main Thread. The newest sample comes from the LIMIT 1
        // query (History.lastSample), not a full-table scan.
        NetExecutor.submit {
            val op = Geo.connectionInfo(this)
            History.addLog(this, "پروفایل اتصال فعلی: $op — فاصله ${History.intervalSec(this)}s")
            val pts = History.pingPoints(this)
            val lastSample = History.lastSample(this)
            val logText = History.log(this)
            NetExecutor.runOnMain {
                if (isFinishing || isDestroyed) return@runOnMain
                graph.points = pts
                if (lastSample != null && lastSample.third > 0) {
                    val pct = lastSample.second * 100 / lastSample.third
                    val lastState = when { pct >= 70 -> RadarView.ONLINE; pct >= 40 -> RadarView.WEAK; else -> RadarView.OFFLINE }
                    radar.setState(lastState)
                    updateStatusIcon(lastState)
                }
                tvHistory.text = logText
            }
        }
        show(sectionHome)
        tickStarted = true
        handler.post(tick)
        // NW-006 (v2.11.4): launch does a LIGHT check only (8 probes). The
        // full 40+ probe check is manual-only, via the «بررسی» button —
        // this is what the About text already promises.
        lightCheck()
    }

    // ---- Speed Test card (v2.11.0 Phase 1, manual only, real measurement) ----
    private fun loadSavedSpeedResult() {
        // v2.11.1 Phase 1b: the tiles show ONLY the real last saved result;
        // with no valid saved result both values stay "—".
        val r = SpeedTest.loadResult(this)
        tvSpeedDown.text = if (r == null) "—" else SpeedTest.formatSpeed(r.downloadMbps)
        tvSpeedUp.text = if (r == null) "—" else SpeedTest.formatSpeed(r.uploadMbps)
        tvSpeedDownSub.text = if (r == null) "هنوز تستی انجام نشده" else "آخرین تست: ${SpeedTest.formatTestTime(r.timestampMs)}"
        tvSpeedUpSub.text = if (r == null) "—" else SpeedTest.formatDataUsage(r.bytesDownloaded, r.bytesUploaded)
        // NetWatch 2026 dial (mockup Speed Test)
        try {
            if (::speedDial.isInitialized) speedDial.value = if (r == null) 0f else r.downloadMbps.toFloat()
            if (::dialPing.isInitialized && ::statPing.isInitialized) dialPing.text = statPing.text
            if (::dialJitter.isInitialized && ::statJitter.isInitialized) dialJitter.text = statJitter.text
            if (::dialLoss.isInitialized && ::statLoss.isInitialized) dialLoss.text = statLoss.text
        } catch (e: Exception) { }
    }

    private fun askAndRunSpeedTest() {
        if (speedRunning) return
        // NWA-23 (v2.12.0): on a metered network (mobile data) or with Data
        // Saver on, the dialog says so explicitly before anything is used.
        val cm = getSystemService(android.content.Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        val metered = try { cm.isActiveNetworkMetered } catch (_: Exception) { false }
        val saver = Build.VERSION.SDK_INT >= 24 && try { cm.restrictBackgroundStatus == android.net.ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED } catch (_: Exception) { false }
        val warn = when { saver -> "⚠️ صرفه‌جویی داده (Data Saver) روشن است.\n"; metered -> "⚠️ روی شبکهٔ حجمی (داده همراه) هستی.\n"; else -> "" }
        android.app.AlertDialog.Builder(this).setTitle("تست سرعت")
            .setMessage(warn + "این تست معمولاً حدود ۷۰ مگابایت ترافیک بین‌المللی مصرف می‌کند (۵۰ دانلود + ۲۰ آپلود + ۱ گرم‌کردن)؛ اگر دانلود موازی جواب ندهد و تکرار شود، حداکثر تا حدود ۱۲۰ مگابایت. معمولاً ۲۰ تا ۴۰ ثانیه طول می‌کشد. ادامه می‌دهی؟")
            .setPositiveButton("شروع تست") { _, _ -> runSpeedTest() }
            .setNegativeButton("لغو", null).show()
    }

    private fun runSpeedTest() {
        speedRunning = true
        tileSpeedDown.isEnabled = false
        tileSpeedUp.isEnabled = false
        tvSpeedStatus.text = "در حال اندازه‌گیری دانلود…"
        // NW-008: the whole test (this caller + the 2 halves inside
        // runDownload/runUpload) runs on the dedicated 3-thread speedPool,
        // so it never occupies the shared 4-thread pool at all.
        NetExecutor.submitSpeed {
            // v2.11.3 (ایراد ۱۶): این دو catch عمداً null برمی‌گردانند —
            // نتیجه null یعنی «ناموفق» و پایین‌تر در UI همان نشان داده
            // می‌شود؛ چیزی گم نمی‌شود، پس لاگ جداگانه لازم نیست.
            val down = try { SpeedTest.runDownload() } catch (e: Exception) { null }
            NetExecutor.runOnMain { if (!isFinishing && !isDestroyed) tvSpeedStatus.text = "در حال اندازه‌گیری آپلود…" }
            val up = if (down != null) try { SpeedTest.runUpload() } catch (e: Exception) { null } else null
            val result = SpeedTest.buildResult(down, up, SpeedTest.lastDownloadUsedBytes) // NW-A20: real data used
            NetExecutor.runOnMain {
                if (isFinishing || isDestroyed) { speedRunning = false; return@runOnMain }
                speedRunning = false
                tileSpeedDown.isEnabled = true
                tileSpeedUp.isEnabled = true
                if (result == null) {
                    tvSpeedStatus.text = "ناموفق — دوباره تلاش کن"
                } else {
                    SpeedTest.saveResult(this, result)
                    tvSpeedDown.text = SpeedTest.formatSpeed(result.downloadMbps)
                    tvSpeedUp.text = SpeedTest.formatSpeed(result.uploadMbps)
                    tvSpeedDownSub.text = "آخرین تست: ${SpeedTest.formatTestTime(result.timestampMs)}"
                    tvSpeedUpSub.text = SpeedTest.formatDataUsage(result.bytesDownloaded, result.bytesUploaded)
                    tvSpeedStatus.text = ""
                }
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != Activity.RESULT_OK || data?.data == null) return
        val uri = data.data!!
        if (requestCode == 1001) {
            NetExecutor.submitRestore {
                // v2.11.3 (ایراد ۲۲): علت فارسی شکست در Toast، مثل
                // restoreFromUriReason (موفقیت "" است).
                val reason = History.backupToUriReason(this, uri)
                NetExecutor.runOnMain { if (!isFinishing && !isDestroyed) Toast.makeText(this, if (reason == "") "پشتیبان در محل انتخاب‌شده ذخیره شد." else "ذخیره پشتیبان ناموفق بود — $reason", Toast.LENGTH_LONG).show() }
            }
        }
        if (requestCode == 1002) {
            NetExecutor.submitRestore {
                val reason = History.restoreFromUriReason(this, uri)
                NetExecutor.runOnMain { if (!isFinishing && !isDestroyed) Toast.makeText(this, if (reason == "OK") "بازیابی شد." else "بازیابی ناموفق بود — $reason", Toast.LENGTH_LONG).show() }
            }
        }
    }
    // v2.11.2 (ایراد ۲): مجوزهای Runtime که در Manifest هستند ولی هیچ‌وقت
    // درخواست نمی‌شدند. یک requestCode واحد (9001)؛ نتیجه نادیده گرفته
    // می‌شود — اپ بدون مجوز هم کار می‌کند (اعلان دیده نمی‌شود).
    // v2.11.3 (ایراد ۱۰): ACCESS_FINE_LOCATION دیگر اینجا و در onCreate
    // بی‌شرط درخواست نمی‌شود. در کل اپ هیچ LocationManager یا
    // getLastKnownLocation استفاده نمی‌شود؛ تنها مصرف موقعیت، نام شبکه
    // Wi-Fi (SSID) در NetworkInfo.wifiInfo است که اندروید ۱۰+ بدون این
    // مجوز «<unknown ssid>» برمی‌گرداند. پس مجوز فقط وقتی لازم است
    // درخواست می‌شود: وقتی کاربر جزئیات فنی شبکه را باز می‌کند
    // (requestLocationForSsid با توضیح صریح). بدون آن هم بقیه اپ کامل
    // کار می‌کند و SSID فقط «نامشخص» می‌ماند.
    private fun requestRuntimePermissions() {
        if (Build.VERSION.SDK_INT < 23) return
        val wanted = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= 33) wanted.add(Manifest.permission.POST_NOTIFICATIONS)
        if (Build.VERSION.SDK_INT <= 28) wanted.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        val missing = wanted.filter { checkSelfPermission(it) != PackageManager.PERMISSION_GRANTED }
        if (missing.isNotEmpty()) requestPermissions(missing.toTypedArray(), 9001)
    }

    // v2.11.3 (ایراد ۱۰): درخواست تنبل ACCESS_FINE_LOCATION فقط برای SSID.
    // فقط از دکمه «نمایش جزئیات فنی شبکه» صدا می‌شود، فقط وقتی به Wi-Fi
    // وصلیم و مجوز را نداریم، و فقط یک‌بار در عمر Activity (اگر کاربر
    // «نه» بگوید دیگر اصرار نمی‌کنیم). توضیح صریح قبل از درخواست داده
    // می‌شود؛ بدون مجوز SSID «نامشخص» می‌ماند و چیز دیگری نمی‌شکند.
    private var ssidPermissionAsked = false
    private fun requestLocationForSsid() {
        if (Build.VERSION.SDK_INT < 23) return
        if (ssidPermissionAsked) return
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) return
        if (!Geo.connectionType(this).startsWith("Wi-Fi")) return
        ssidPermissionAsked = true
        android.app.AlertDialog.Builder(this)
            .setTitle("نام شبکه Wi-Fi")
            .setMessage("برای نمایش نام شبکه Wi-Fi (SSID) اندروید مجوز موقعیت می‌خواهد؛ بدون آن نام شبکه «نامشخص» می‌ماند. موقعیت تو ذخیره یا فرستاده نمی‌شود و بقیه اپ بدون این مجوز هم کامل کار می‌کند.")
            .setPositiveButton("اجازه بده") { _, _ -> requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 9002) }
            .setNegativeButton("نه، لازم نیست", null)
            .show()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        // اپ بدون مجوز هم کار می‌کند. NW-A07 (v2.12.1): برای 9002 (SSID)
        // اگر مجوز «دقیق» داده شد ولی موقعیت دستگاه خاموش است، اندروید
        // (8.1+) باز هم SSID را نمی‌دهد — پس صریح به کاربر گفته می‌شود.
        // اگر فقط «تقریبی» داده شد، SSID در دسترس نیست و همین گفته می‌شود.
        if (requestCode != 9002) return
        val fine = checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
        val coarse = checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
        when {
            fine && !locationServicesOn() -> Toast.makeText(this, "برای نمایش نام Wi-Fi، «موقعیت مکانی» گوشی را هم از تنظیمات سریع روشن کن.", Toast.LENGTH_LONG).show()
            !fine && coarse -> Toast.makeText(this, "با «موقعیت تقریبی» اندروید نام Wi-Fi را نمی‌دهد؛ برای نمایش آن «دقیق» را انتخاب کن.", Toast.LENGTH_LONG).show()
        }
    }

    private fun locationServicesOn(): Boolean = try {
        if (Build.VERSION.SDK_INT >= 28) (getSystemService(android.content.Context.LOCATION_SERVICE) as android.location.LocationManager).isLocationEnabled
        else @Suppress("DEPRECATION") android.provider.Settings.Secure.getInt(contentResolver, android.provider.Settings.Secure.LOCATION_MODE, 0) != 0
    } catch (e: Exception) { true }

    // v2.11.2 (ایراد ۲۲): رضایت لوکیشن آی‌پی — فقط یک‌بار، وقتی هنوز
    // تصمیمی گرفته نشده. دیالوگ جلوی doCheck را نمی‌گیرد؛ فقط پرچم
    // geo_consent را می‌گذارد (Geo.fetch بدون رضایت چیزی نمی‌خواند).
    private fun askGeoConsentOnce() {
        if (Geo.isDecisionMade(this)) return
        android.app.AlertDialog.Builder(this)
            .setTitle("لوکیشن آی‌پی")
            .setMessage("لوکیشن آی‌پی از سرویس رایگان خوانده می‌شود؛ موافقی؟")
            .setPositiveButton("بله") { _, _ -> Geo.setConsent(this, true) }
            .setNegativeButton("خیر") { _, _ -> Geo.setConsent(this, false) }
            .show()
    }

    override fun onDestroy() { handler.removeCallbacks(tick); checkFuture?.cancel(true); checkFuture = null; NetExecutor.cancel(dnsBenchFuture); dnsBenchFuture = null; super.onDestroy() }
}
