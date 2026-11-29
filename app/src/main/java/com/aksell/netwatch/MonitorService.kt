package com.aksell.netwatch

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.Future

// Background monitoring (v2.6): foreground service so Android does not kill
// it immediately. NOTE (honest Android limit): on Android 6+ Doze/App Standby
// can still delay background work; foreground service + notification is the
// reliable route, and the widget updates on each check.
//
// v2.6 changes:
// - Background cycles run a LIGHT check (8 probes, ~2-3s) instead of the full
//   40+ probe run every 30s — far less battery and data.
// - The user-set interval is re-read on EVERY cycle, so changing it in
//   Settings applies to the running service immediately.
// - Live Ping shares the one managed executor (no new Thread per 5s tick)
//   and is skipped while a check is running — no duplicate ping measurements.
// - The widget's Live state is based on a heartbeat timestamp (written on
//   every successful refresh), not on a static boolean.
//
// v2.9.9 — session-based background gaming monitoring (the user's decision
// 2026-11-10): the gaming session loop lives HERE, not in GamingActivity.
// The activity only starts/stops a session (Intent actions) and renders
// state from the DB. Leaving the Gaming screen, switching apps, or the
// activity being reclaimed no longer stops the session: it pings every 5s
// for the chosen duration (1/5/15/30 min), persists every sample, and can
// be stopped from the Gaming screen or from the notification. A session
// left unfinished by a killed process is closed from its recorded samples
// on the next service start (interrupted, data preserved — never resumed,
// never deleted). Starting a gaming session starts this service (so the
// light check runs too); stopping a session never stops the service —
// background monitoring keeps the state the user set from Home.
class MonitorService : Service() {
    companion object {
        @Volatile var running = false

        const val ACTION_START_GAMING = "START_GAMING"
        const val ACTION_STOP_GAMING = "STOP_GAMING"

        // Intelligence Core (Phase 1): analysis rounds are service-owned,
        // exactly like the gaming loop — one round at a time.
        const val ACTION_AI_ANALYZE = "AI_ANALYZE"
        const val ACTION_AI_CANCEL = "AI_CANCEL"
        @Volatile var aiBusy = false
        @Volatile var aiFuture: Future<*>? = null
        @Volatile var aiRoundId: String? = null
        // NWA-14 (v2.12.0): every AI round gets a token; a cancelled round's
        // finally only clears state if its token is still the current one.
        val aiToken = java.util.concurrent.atomic.AtomicLong(0)

        // v2.11.3 (ایراد ۰۹): هر اعلان ID خودش را دارد — monitor=1،
        // alert=2، ai=3، gaming=4. قبلاً gaming هم 1 بود و روی اعلان
        // مانیتور می‌نوشت (و restoreMonitor هم اعلان گیمینگ را پاک
        // می‌کرد). AI از قبل 3 و alert از قبل 2 بود و همان می‌مانند.
        const val NOTIF_ID_MONITOR = 1
        const val NOTIF_ID_ALERT = 2
        const val NOTIF_ID_AI = 3
        const val NOTIF_ID_GAMING = 4

        // Gaming session state (service-owned). Only ONE session can run:
        // START_GAMING is ignored while gamingActive is true.
        @Volatile var gamingActive = false
        @Volatile var gamingSessionId = -1L
        @Volatile var gamingFuture: Future<*>? = null
        // v2.11.3 (ایراد ۰۸): پایان جلسه با ساعت monotonic
        // (SystemClock.elapsedRealtime) نگه داشته می‌شود، نه wall-clock —
        // تغییر ساعت گوشی/همگام‌سازی NTP وسط جلسه، جلسه را کوتاه یا
        // بلند نمی‌کند. فقط در حافظه است و هرگز ذخیره نمی‌شود.
        @Volatile var gamingEndsAtElapsedMs = 0L
        @Volatile var gamingProfile = ""
        @Volatile var gamingRegion = ""
        @Volatile var gamingHost = ""
        @Volatile var gamingDurationMin = 1
        @Volatile var gamingStopRequested = false
        // Sessions currently being finished (loop task vs recovery vs
        // onDestroy) — a session is finished by exactly one path.
        private val finishingIds = HashSet<Long>()
        fun tryBeginFinish(id: Long): Boolean = synchronized(finishingIds) { finishingIds.add(id) }
        fun endFinish(id: Long) { synchronized(finishingIds) { finishingIds.remove(id) } }
    }
    private val handler = Handler(Looper.getMainLooper())
    // No local futures or flags: the single shared guard lives in
    // MonitoringEngine/NetworkEngine.submitSingle. This service only owns its
    // Handler loops, which Android requires to live here. Cancellation goes
    // through MonitoringEngine.cancelCheck()/cancelLivePing().

    // NWA-32 / NWA-07 (NW-A22 v2.12.1): written ONLY by the check task, which the single-flight guard runs one at a time on a pool thread (not the main thread). Single writer, so @Volatile reads are enough.
    @Volatile private var belowStreak = 0
    @Volatile private var aboveStreak = 0
    @Volatile private var failStreak = 0

    private val loop = object : Runnable {
        override fun run() {
            val iv = History.intervalSec(this@MonitorService)
            HistoryEngine.setLastAttempt(this@MonitorService)
            // If a manual check is running, this cycle is skipped — the ONE
            // shared guard refuses a duplicate run. No finally is needed:
            // submitSingle removes the registry entry on completion.
            MonitoringEngine.runCheck {
                try {
                    val results = NetworkEngine.runProbes(true, History.bgSocialProbes(this@MonitorService))
                    // v2.11.2 (ایراد ۱۲): پروب‌های اطلاعاتی (ipv4 در چرخه سبک)
                    // از شمارش سلامت و آستانه هشدار حذف شده‌اند — مثل MainActivity.
                    val scored = Probes.scored(results)
                    val ok = scored.count { it.ok }
                    val pct = if (scored.isEmpty()) 0 else ok * 100 / scored.size
                    val pingBg = NetworkEngine.pingStats("1.1.1.1")
                    HistoryEngine.recordPing(this@MonitorService, pingBg)
                    val intl = scored.filter { !it.domestic }; val dom = scored.filter { it.domestic }
                    val intlPct = if (intl.isEmpty()) 0 else intl.count { it.ok } * 100 / intl.size
                    val domPct = if (dom.isEmpty()) 0 else dom.count { it.ok } * 100 / dom.size
                    History.addHourly(this@MonitorService, ok, scored.size) // v2.11.3 (ایراد ۰۴): مخرج scored.size است، نه results.size — پروب‌های اطلاعاتی در ok نیستند و نباید در مخرج باشند (خط‌های ۹۳-۹۵ و ۱۱۲ از قبل scored.size داشتند و درست بودند).
                    // The quality score is computed once, and only when the ping
                    // burst completed; a failed cycle still records its sample
                    // but does not overwrite the "last check" summary.
                    val q = if (pingBg.completed) AnalyticsEngine.qualityScore(pingBg.avgMs, pingBg.jitterMs, pingBg.lossPct.toDouble(), pct,
                        pingValid = pingBg.ok && pingBg.avgMs > 0,
                        jitterValid = pingBg.completed && pingBg.lossPct <= 50,
                        lossValid = pingBg.completed, stabValid = results.isNotEmpty()) else null
                    val scoreTotal = when (q) { is Quality.ScoreResult.Complete -> q.total; else -> null }
                    val scoreStatus = when (q) { is Quality.ScoreResult.Complete -> "Complete"; is Quality.ScoreResult.InsufficientData -> "InsufficientData"; Quality.ScoreResult.NotAvailable -> "NotAvailable"; null -> "NotAvailable" }
                    if (pingBg.completed) History.saveConnType(this@MonitorService, Geo.connectionType(this@MonitorService))
                    HistoryEngine.recordCheck(this@MonitorService, ok, scored.size,
                        if (pingBg.ok) pingBg.avgMs else -1.0,
                        if (pingBg.ok) pingBg.jitterMs else -1.0,
                        if (pingBg.ok) pingBg.lossPct.toDouble() else -1.0,
                        intlPct, domPct, scoreTotal, scoreStatus, "background", saveSummary = pingBg.completed)
                    History.blackbox(this@MonitorService, "$ok/${scored.size} ok ($pct%) — light check")
                    val th = History.alertThreshold(this@MonitorService)
                    // NWA-32 (v2.12.0): hysteresis — the state changes only after
                    // 2 consecutive checks on the other side, and recovery needs
                    // th+10 (not th), so a value hovering around th cannot spam.
                    when (Quality.alertTransition(History.alertState(this@MonitorService), pct, th, belowStreak, aboveStreak)) {
                        "down" -> { History.setAlertState(this@MonitorService, "down"); alert("⚠️ قطعی اینترنت", "دسترسی به $pct٪ مقصدها رسید (آستانه هشدار $th٪، دو بررسی پیاپی) — جزئیات در Blackbox ثبت شد.") }
                        "up" -> { History.setAlertState(this@MonitorService, "up"); alert("✅ اتصال برگشت", "اینترنت دوباره سالم شد ($pct٪ مقصدها، دو بررسی پیاپی).") }
                    }
                    if (pct < th) { belowStreak++; aboveStreak = 0 } else if (pct >= minOf(100, th + 10)) { aboveStreak++; belowStreak = 0 } else { belowStreak = 0; aboveStreak = 0 }
                    // NWA-07: backoff while everything fails (no traffic burst during an outage).
                    failStreak = if (ok == 0) failStreak + 1 else 0
                    History.setLastPct(this@MonitorService, pct)
                    HistoryEngine.setLastSuccess(this@MonitorService)
                    // v2.9.6 (Scope B): refresh the widget's cached network
                    // stats (DNS / gateway / public IP) on this cycle only.
                    // Bounded and never throws: a failure here must never
                    // break the monitoring cycle or the widget refresh.
                    try { WidgetStats.refreshNetworkStats(this@MonitorService) } catch (e: Exception) {}
                    NetWatchWidget.refreshAll(this@MonitorService)
                    HistoryEngine.setHeartbeat(this@MonitorService)
                    MonitoringEngine.noteHeartbeatElapsed() // v2.11.3 (ایراد ۰۸): تازگی Live با ساعت monotonic سنجیده می‌شود
                } catch (e: Exception) {
                    // Crash protection: a failed check must never kill the service
                    History.addLog(this@MonitorService, "خطا در بررسی پس‌زمینه: ${e.javaClass.simpleName}")
                }
            }
            // NWA-07: during a total outage the interval grows ×2, ×3, ×4 (max).
            // NW-A05: floor of 5 s even if a bad value slipped through; NW-A22:
            // the duplicate `if (f == null)` branch was identical — removed.
            val delay = maxOf(5_000L, iv * 1000L * (1 + minOf(failStreak, 3)))
            handler.postDelayed(this, delay)
        }
    }

    // Live Ping: one ICMP ping every 5s while this service runs, only when the
    // user enabled it in Settings. A 1-second loop is not used: Android throttles
    // widget updates and it would burn battery for no visible benefit.
    // Skipped while a background check is running (no duplicate measurement).
    private val liveLoop = object : Runnable {
        override fun run() {
            // One live ping at a time: the guard is atomic, so a slow ping can
            // never stack a second one on top of it. Skipped while a check runs.
            if (MonitoringEngine.livePingOn(this@MonitorService) && !MonitoringEngine.isCheckRunning()) {
                MonitoringEngine.runLivePing {
                    try {
                        val ms = NetworkEngine.pingOnce("1.1.1.1")
                        HistoryEngine.recordPingMs(this@MonitorService, ms)
                        if (ms != null) {
                            NetWatchWidget.refreshAll(this@MonitorService)
                            HistoryEngine.setHeartbeat(this@MonitorService)
                            MonitoringEngine.noteHeartbeatElapsed() // v2.11.3 (ایراد ۰۸): تازگی Live با ساعت monotonic سنجیده می‌شود
                        }
                    } catch (e: Exception) {}
                }
            }
            handler.postDelayed(this, 5000)
        }
    }

    // ---- v2.9.9: session-based background gaming monitoring ----

    private fun piFlags(): Int {
        var f = PendingIntent.FLAG_UPDATE_CURRENT
        if (Build.VERSION.SDK_INT >= 23) f = f or PendingIntent.FLAG_IMMUTABLE
        return f
    }

    private fun monitorNotification(): Notification {
        val iv = History.intervalSec(this)
        val open = PendingIntent.getActivity(this, 0,
            Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP }, piFlags())
        return if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "netwatch").setContentTitle("NetWatch در حال بررسی اینترنت است").setContentText("بررسی سبک هر ${if (iv >= 60) "${iv / 60} دقیقه" else "$iv ثانیه"} — برای توقف، از داخل اپ خاموش کن.").setSmallIcon(R.drawable.ic_stat_netwatch).setContentIntent(open).build()
        else Notification.Builder(this).setContentTitle("NetWatch در حال بررسی اینترنت است").setSmallIcon(R.drawable.ic_stat_netwatch).setContentIntent(open).build()
    }

    private fun restoreMonitorNotification() {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIF_ID_MONITOR, monitorNotification())
        } catch (e: Exception) {}
    }

    // v2.11.3 (ایراد ۰۹): با ID جدا، restoreMonitor دیگر اعلان گیمینگ
    // را پاک نمی‌کند — پس اعلان گیمینگ را اینجا صریح کنسل می‌کنیم.
    private fun cancelGamingNotification() {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.cancel(NOTIF_ID_GAMING)
        } catch (e: Exception) {}
    }

    private fun gamingNotification(avgMs: Double, lossPct: Double, remainingMs: Long): Notification {
        val remain = if (remainingMs < 60 * 1000L) "${remainingMs / 1000} ثانیه مانده" else "${remainingMs / 60000} دقیقه مانده"
        val text = "میانگین ${"%.0f".format(java.util.Locale.US, avgMs)}ms • قطعی ${"%.1f".format(java.util.Locale.US, lossPct)}٪ • $remain"
        val open = PendingIntent.getActivity(this, 0,
            Intent(this, GamingActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP }, piFlags())
        val stop = PendingIntent.getService(this, 1,
            Intent(this, MonitorService::class.java).apply { action = ACTION_STOP_GAMING }, piFlags())
        val action = if (Build.VERSION.SDK_INT >= 20) Notification.Action.Builder(android.R.drawable.ic_media_pause, "توقف", stop).build() else null
        return if (Build.VERSION.SDK_INT >= 26) {
            val b = Notification.Builder(this, "netwatch").setContentTitle("🎮 مانیتورینگ گیمینگ — $gamingProfile").setContentText(text).setSmallIcon(R.drawable.ic_stat_netwatch).setContentIntent(open)
            if (action != null) b.addAction(action)
            b.build()
        } else {
            val b = Notification.Builder(this).setContentTitle("🎮 مانیتورینگ گیمینگ — $gamingProfile").setContentText(text).setSmallIcon(R.drawable.ic_stat_netwatch).setContentIntent(open)
            if (action != null) b.addAction(action)
            b.build()
        }
    }

    private fun updateGamingNotification(avgMs: Double, lossPct: Double, remainingMs: Long) {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.notify(NOTIF_ID_GAMING, gamingNotification(avgMs, lossPct, remainingMs))
        } catch (e: Exception) {}
    }

    // Finish one session from its recorded samples (pure stats). Called by
    // the loop task (its own in-memory samples) and by the recovery path
    // (samples re-read from the DB). Exactly one caller wins per session.
    private fun finishSession(sessionId: Long, host: String, profile: String, region: String, samples: List<Double>) {
        if (!tryBeginFinish(sessionId)) return
        try {
            val st = Gaming.sessionStats(samples)
            val r = PingResult(host, st.sent, st.received, st.lossPct, st.minMs, st.avgMs, st.maxMs,
                st.p50, st.p90, st.p95, st.p99, st.jitterMs, st.spikes, st.burst, st.times)
            // NO automatic bufferbloat here (it can use up to 50 MB): the
            // score stays incomplete (total = null) until the user runs it
            // on purpose — same rule as the old activity loop.
            val sc = AnalyticsEngine.gamingScore(r, null)
            HistoryEngine.finishGamingSession(this, sessionId, r.sent, r.received, r.lossPct, r.avgMs, r.minMs, r.maxMs,
                r.jitterMs, r.p95, r.spikes, r.burstLoss, null, "-")
            try { Gaming.saveLast(this, r, null, sc, profile, region, Geo.connectionInfo(this)) } catch (e: Exception) {}
            try { NetWatchWidget.refreshAll(this) } catch (e: Exception) {}
        } catch (e: Exception) {
            try { History.addLog(this, "خطا در پایان جلسه گیمینگ: ${e.javaClass.simpleName}") } catch (_: Exception) {}
        } finally {
            endFinish(sessionId)
            if (sessionId == gamingSessionId) {
                gamingActive = false; gamingSessionId = -1L; gamingFuture = null
                cancelGamingNotification()
                restoreMonitorNotification()
            }
        }
    }

    // Close every session left unfinished (ended == 0) — e.g. the process
    // was killed mid-session. Each is finished from its recorded samples
    // (interrupted, data preserved). Never resumes a session, never deletes
    // one. The newest 50 sessions are enough: a stale session is always
    // the most recently started one.
    private fun finishStaleSessions() {
        try {
            val stale = HistoryEngine.gamingSessions(this).filter { it.ended == 0L }
            for (s in stale) {
                val samples = HistoryEngine.gamingSessionSamples(this, s.id).map { it.second }
                finishSession(s.id, s.host, s.profile, s.region, samples)
                // v2.9.9 — recovery log line (NEW vs the v2.9.9 draft): only
                // when the session was really closed from its recorded
                // samples. Never a delete, never a resume — the row stays
                // in history, finished, with stats from its real samples.
                val closed = try { HistoryEngine.gamingSessions(this).firstOrNull { it.id == s.id }?.ended ?: 0L } catch (e: Exception) { 0L }
                if (closed > 0L) {
                    try { History.addLog(this, "جلسه گیمینگ ناتمام بسته شد") } catch (_: Exception) {}
                }
            }
            // جلسه‌های ناتمام از پروسس قبلی‌اند؛ اعلان گیمینگِ جامانده از
            // آن‌ها (با ID جدا دیگر با restoreMonitor پاک نمی‌شود) اینجا
            // کنسل می‌شود. جلسه‌ی زنده‌ای در این نقطه وجود ندارد.
            cancelGamingNotification()
        } catch (e: Exception) {
            try { History.addLog(this, "خطا در بازیابی جلسه گیمینگ: ${e.javaClass.simpleName}") } catch (_: Exception) {}
        }
    }

    // One monitoring task on the shared executor: a single ping every 5s,
    // samples persisted per tick. Same tick rules as the old activity loop
    // (spike = > 150ms or > 2x running average; burst = consecutive drops).
    // Stop sets the flag and cancels the Future — the bounded ping can
    // never hang the stop. On exit the session is finished from its
    // recorded samples (completed or stopped — the DB row is the same).
    private fun gamingLoopTask(): Runnable = Runnable {
        val host = gamingHost
        val sessionId = gamingSessionId
        val profile = gamingProfile
        val region = gamingRegion
        val endsAt = gamingEndsAtElapsedMs
        val allTimes = mutableListOf<Double>()
        val allSamples = mutableListOf<Double>()
        try {
            while (!gamingStopRequested && SystemClock.elapsedRealtime() < endsAt) {
                val tickStart = SystemClock.elapsedRealtime()
                val p = NetworkEngine.ping(host, 1)
                if (gamingStopRequested) break
                if (p.received == 0) {
                    allSamples.add(-1.0)
                    HistoryEngine.addGamingSample(this@MonitorService, sessionId, -1.0, false)
                } else {
                    for (t in p.times) {
                        // NWA-22: same rule as Gaming.sessionStats — the baseline
                        // is the median of the previous ≤20 replies, not a mean
                        // that already contains this sample.
                        val base = allTimes.takeLast(20)
                        val th = if (base.isEmpty()) 150.0 else maxOf(150.0, Gaming.percentile(base.sorted(), 50.0) * 2)
                        if (t > th) HistoryEngine.addSpike(this@MonitorService, t)
                        allTimes.add(t)
                        allSamples.add(t)
                        HistoryEngine.addGamingSample(this@MonitorService, sessionId, t, true)
                    }
                }
                val st = Gaming.sessionStats(allSamples.toList())
                val remainingMs = (endsAt - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
                updateGamingNotification(st.avgMs, st.lossPct, remainingMs)
                val spent = SystemClock.elapsedRealtime() - tickStart
                if (5000L - spent > 0) {
                    try { Thread.sleep(5000L - spent) } catch (e: InterruptedException) { break }
                }
            }
        } catch (e: Exception) {
            // A failed tick must never kill the service; the session is
            // finished from its recorded samples below.
            try { History.addLog(this@MonitorService, "خطا در مانیتورینگ گیمینگ: ${e.javaClass.simpleName}") } catch (_: Exception) {}
        }
        finishSession(sessionId, host, profile, region, allSamples.toList())
    }

    private fun startGaming(profile: String, region: String, host: String, durationMin: Int) {
        // No duplicate sessions: a start while one runs is ignored. A
        // stale (finished) loop can never leave gamingActive stuck: the
        // loop clears it in finishSession's finally.
        if (gamingActive) {
            if (gamingFuture?.isDone == true) { gamingActive = false; gamingSessionId = -1L; gamingFuture = null } else return
        }
        finishStaleSessions()
        val id = try { HistoryEngine.startGamingSession(this, profile, region, host) } catch (e: Exception) { -1L }
        if (id < 0) return
        gamingProfile = profile; gamingRegion = region; gamingHost = host
        gamingDurationMin = durationMin
        gamingSessionId = id
        gamingEndsAtElapsedMs = SystemClock.elapsedRealtime() + Gaming.durationToMs(durationMin)
        gamingStopRequested = false
        gamingActive = true
        updateGamingNotification(0.0, 0.0, Gaming.durationToMs(durationMin))
        // NW-102 (v2.11.5): dedicated pool, not the shared 4-thread network pool.
        gamingFuture = NetExecutor.submitGaming { gamingLoopTask().run() }
    }

    private fun stopGamingSession() {
        gamingStopRequested = true
        NetExecutor.cancel(gamingFuture)
        // v2.11.3 (ایراد ۰۹): با ID جدا، اعلان گیمینگ با توقف جلسه
        // خودبه‌خود نمی‌رود — صریح کنسل می‌شود (finishSession هم همین
        // کار را می‌کند).
        cancelGamingNotification()
        // The loop task finishes the session from its recorded samples on
        // exit; nothing more to do here (no second finisher).
    }

    // ---- Intelligence Core (Phase 1): service-owned analysis rounds ----

    private fun aiNotification(text: String): Notification {
        val open = PendingIntent.getActivity(this, 0,
            Intent(this, AiActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP }, piFlags())
        return if (Build.VERSION.SDK_INT >= 26) {
            Notification.Builder(this, "netwatch").setContentTitle("NetWatch — هوشمند").setContentText(text).setSmallIcon(R.drawable.ic_stat_netwatch).setContentIntent(open).build()
        } else {
            Notification.Builder(this).setContentTitle("NetWatch — هوشمند").setContentText(text).setSmallIcon(R.drawable.ic_stat_netwatch).setContentIntent(open).build()
        }
    }

    private fun updateAiNotification(text: String) {
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            // ID 3 (NOTIF_ID_AI): the AI notification must not overwrite the
            // monitor notification (ID 1), the alert (ID 2) or the gaming
            // notification (ID 4).
            nm.notify(NOTIF_ID_AI, aiNotification(text))
        } catch (e: Exception) {}
    }

    // One analysis round at a time: a second start while one runs is
    // ignored (the Activity disables its button from MonitorService.aiBusy
    // too). The round runs on the shared executor; leaving any screen
    // never stops it — the result is in AiStore and shows on return.
    private fun startAiRound(kind: String, question: String?, parentRequestId: String?, providerId: String) {
        if (aiBusy) return
        aiBusy = true
        val token = aiToken.incrementAndGet()
        fun current() = aiToken.get() == token
        updateAiNotification("در حال تحلیل…")
        // NW-102 (v2.11.5): dedicated pool, not the shared 4-thread network pool.
        val fut = NetExecutor.submitAi {
            var done = false
            try {
                val k = if (kind == "question") AiCore.AiKind.QUESTION else AiCore.AiKind.ANALYSIS
                val round = AiCore.startRound(this@MonitorService, k, question, parentRequestId, providerId, MonitorService.running)
                if (!current()) return@submitAi
                aiRoundId = round?.requestId
                if (round == null) {
                    updateAiNotification("تحلیل انجام نشد — دوباره تلاش کن.")
                } else if (providerId == AiCore.PROVIDER_LOCAL) {
                    done = true
                    updateAiNotification("تحلیل آماده است — برای دیدن نتیجه ضربه بزن.")
                } else {
                    // Phase 2: the local round goes through the gateway
                    // (Share by default). Pending = the file is ready and
                    // the user sends it from AiActivity.
                    val sent = AiCore.startProviderRound(this@MonitorService, round, providerId)
                    aiRoundId = sent.requestId
                    when (sent.status) {
                        AiCore.STATUS_PENDING -> {
                            done = true
                            updateAiNotification("بسته آماده است — «ارسال به Muse» را در صفحه هوشمند بزن.")
                        }
                        AiCore.STATUS_ANSWERED -> {
                            done = true
                            updateAiNotification("تحلیل آماده است — برای دیدن نتیجه ضربه بزن.")
                        }
                        else -> updateAiNotification("ارسال به Muse ناموفق بود${if (sent.error != null) ": ${sent.error}" else ""} — تحلیل محلی در صفحه هوشمند هست.")
                    }
                }
            } catch (e: Exception) {
                try { History.addLog(this@MonitorService, "خطا در دور AI: ${e.javaClass.simpleName}") } catch (_: Exception) { }
                updateAiNotification("تحلیل انجام نشد — دوباره تلاش کن.")
            } finally {
                // NWA-14: only the round that still owns the token clears the
                // shared flags — a stale (cancelled) round must not wipe a
                // newer round's state.
                if (aiToken.compareAndSet(token, token)) {
                    aiBusy = false; aiFuture = null
                    // On failure/cancel the monitor notification comes back; on
                    // success the "ready" notification stays (see above). A
                    // running gaming session re-posts its own notification on
                    // the next 5s tick either way.
                    if (!done && !gamingActive) restoreMonitorNotification()
                }
            }
        }
        if (current() && aiBusy) aiFuture = fut
    }

    private fun cancelAiRound() {
        aiToken.incrementAndGet() // NWA-14: the cancelled round no longer owns the state
        NetExecutor.cancel(aiFuture)
        aiBusy = false; aiFuture = null; aiRoundId = null
        if (!gamingActive) restoreMonitorNotification()
    }

    override fun onCreate() {
        super.onCreate()
        // startForeground FIRST: no heavy work on the main thread before
        // it (History.ensureRecovered can do DB recovery). The stale
        // gaming sessions are closed on NetExecutor below.
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            nm.createNotificationChannel(NotificationChannel("netwatch", getString(R.string.channel_monitor), NotificationManager.IMPORTANCE_LOW) /* NW-A24: localized */)
            // NWA-32: the alert channel is created once here, not on every alert.
            nm.createNotificationChannel(NotificationChannel("netwatch-alert", getString(R.string.channel_alerts), NotificationManager.IMPORTANCE_DEFAULT))
        }
        startForeground(NOTIF_ID_MONITOR, monitorNotification())
        History.ensureRecovered(this)
        running = true
        MonitoringEngine.setServiceRunning(true)
        handler.post(liveLoop)
        handler.post(loop)
        // v2.9.9 recovery: close any session a killed process left open.
        NetExecutor.submit { try { finishStaleSessions() } catch (e: Exception) { } }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            "STOP" -> { stopSelf(); return START_NOT_STICKY }
            ACTION_START_GAMING -> {
                val profile = intent.getStringExtra("profile") ?: Gaming.profiles[0].name
                val region = intent.getStringExtra("region") ?: Gaming.regions[0].name
                val host = intent.getStringExtra("host") ?: Gaming.regions[0].hosts[0]
                val durationMin = intent.getIntExtra("durationMin", 1)
                startGaming(profile, region, host, durationMin)
                return START_STICKY
            }
            ACTION_STOP_GAMING -> { stopGamingSession(); return START_STICKY }
            ACTION_AI_ANALYZE -> {
                val kind = intent.getStringExtra("kind") ?: "analysis"
                val question = intent.getStringExtra("question")
                val parent = intent.getStringExtra("parentRequestId")
                val provider = intent.getStringExtra("provider") ?: AiCore.PROVIDER_LOCAL
                startAiRound(kind, question, parent, provider)
                return START_STICKY
            }
            ACTION_AI_CANCEL -> { cancelAiRound(); return START_STICKY }
            else -> return START_STICKY
        }
    }

    private fun alert(title: String, text: String) {
        if (!History.alertsOn(this)) return
        try {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val open = PendingIntent.getActivity(this, 0,
                Intent(this, MainActivity::class.java).apply { flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP }, piFlags())
            val n = if (Build.VERSION.SDK_INT >= 26) Notification.Builder(this, "netwatch-alert").setContentTitle(title).setContentText(text).setSmallIcon(R.drawable.ic_stat_netwatch).setContentIntent(open).build()
            else Notification.Builder(this).setContentTitle(title).setContentText(text).setSmallIcon(R.drawable.ic_stat_netwatch).setContentIntent(open).build()
            nm.notify(NOTIF_ID_ALERT, n)
        } catch (e: Exception) {}
    }
    override fun onDestroy() {
        handler.removeCallbacks(loop); handler.removeCallbacks(liveLoop)
        // Intelligence Core: an analysis in flight is cancelled (its
        // NetExecutor task ends); a stored round is never deleted.
        aiToken.incrementAndGet()
        NetExecutor.cancel(aiFuture)
        aiBusy = false; aiFuture = null; aiRoundId = null
        // v2.9.9: an active gaming session is closed from its recorded
        // samples (interrupted), never lost. The loop task is cancelled
        // first; tryBeginFinish guarantees exactly one finisher.
        gamingStopRequested = true
        NetExecutor.cancel(gamingFuture)
        // v2.11.3 (ایراد ۰۹): اعلان گیمینگ دیگر همان اعلان foreground
        // نیست و با مرگ سرویس خودبه‌خود نمی‌رود — صریح کنسل می‌شود.
        cancelGamingNotification()
        // Stale sessions are closed on NetExecutor, not on the main thread.
        NetExecutor.submit { try { finishStaleSessions() } catch (e: Exception) { } }
        gamingActive = false; gamingSessionId = -1L; gamingFuture = null
        MonitoringEngine.cancelCheck(); MonitoringEngine.cancelLivePing()
        MonitoringEngine.setServiceRunning(false)
        running = false; super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null

    // NWA-04 (v2.12.0): Android 15+ limits dataSync foreground services to
    // ~6h per 24h (for apps targeting API 35+) and calls onTimeout. The
    // service then stops cleanly with a notification instead of being
    // killed with ForegroundServiceDidNotStopInTimeException. Declared
    // without `override` because compileSdk 34 does not have the API-35
    // signature; the JVM still dispatches to it on Android 15+.
    @Suppress("unused")
    fun onTimeout(startId: Int, fgsType: Int) { stopForTimeout() }
    // API 34 variant (shortService type); harmless for dataSync.
    override fun onTimeout(startId: Int) { stopForTimeout() }
    private fun stopForTimeout() {
        try { History.addLog(this, "سرویس پایش به سقف زمانی اندروید رسید و متوقف شد.") } catch (_: Exception) { }
        try { alert("⏸ پایش متوقف شد", "اندروید زمان پایش پس‌زمینه را محدود کرد. برای ادامه، اپ را باز کن.") } catch (_: Exception) { }
        stopSelf()
    }
}
