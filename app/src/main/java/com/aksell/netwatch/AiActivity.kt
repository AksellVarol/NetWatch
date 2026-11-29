package com.aksell.netwatch

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.Intent
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File

// AiActivity — the "هوشمند" page (Intelligence Core, Phase 1+2).
// Display only: it renders AI rounds from AiStore (SQLite) and sends
// Intents to MonitorService to start/cancel an analysis. It never
// analyses, never measures and never uploads anything itself.
// - The core lives in the service: leaving this page (or any page) never
//   stops an analysis — the result is in the DB and shows on return.
// - 3s DB poll rendering (same pattern as GamingActivity); onDestroy
//   cancels only the UI poll.
// - No Clipboard use anywhere (same rule as the Bridge page).
// - Phase 2 adds: the Share button (send the packet to the Muse app) and
//   the incoming-share reply handling (ACTION_SEND).
class AiActivity : Activity() {
    // v2.12.0 (design): dark / light / system theme for this screen.
    override fun attachBaseContext(newBase: android.content.Context) { super.attachBaseContext(ThemeMode.wrap(newBase)) }
    private lateinit var tvStatus: TextView
    private lateinit var tvLatest: TextView
    private lateinit var findingsContainer: LinearLayout
    private lateinit var tvFindingsEmpty: TextView
    private lateinit var historyContainer: LinearLayout
    private lateinit var tvHistoryEmpty: TextView
    private lateinit var btnAnalyze: Button
    private lateinit var btnShare: Button
    private lateinit var etQuestion: EditText
    private lateinit var btnAsk: Button
    private lateinit var btnRefresh: Button
    private lateinit var btnClear: Button

    private val uiHandler = Handler(Looper.getMainLooper())
    private var latestRound: AiCore.AiRound? = null
    private var pendingRound: AiCore.AiRound? = null
    private var analyzeBusy = false
    // Signature of the last rendered list state (id:status:verdict per
    // round + busy + pending). The 3s poll skips re-rendering when it
    // has not changed — only the buttons are refreshed. Read on the
    // executor thread, written on the main thread.
    @Volatile private var lastRoundsSignature: String? = null

    private val uiPoll = object : Runnable {
        override fun run() {
            loadRounds()
            uiHandler.postDelayed(this, 3000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ai)
        tvStatus = findViewById(R.id.tvAiStatus)
        tvLatest = findViewById(R.id.tvAiLatest)
        findingsContainer = findViewById(R.id.aiFindingsContainer)
        tvFindingsEmpty = findViewById(R.id.tvAiFindingsEmpty)
        historyContainer = findViewById(R.id.aiHistoryContainer)
        tvHistoryEmpty = findViewById(R.id.tvAiHistoryEmpty)
        btnAnalyze = findViewById(R.id.btnAiAnalyze)
        btnShare = findViewById(R.id.btnAiShare)
        etQuestion = findViewById(R.id.etAiQuestion)
        btnAsk = findViewById(R.id.btnAiAsk)
        btnRefresh = findViewById(R.id.btnAiRefresh)
        btnClear = findViewById(R.id.btnAiClear)

        btnAnalyze.setOnClickListener { startAnalysis() }
        btnShare.setOnClickListener { sharePending() }
        btnAsk.setOnClickListener { askQuestion() }
        btnRefresh.setOnClickListener { loadRounds() }
        findViewById<Button>(R.id.btnAiPaste).setOnClickListener { pasteReply() }
        btnClear.setOnClickListener { confirmClear() }
        loadRounds()
    }

    // NW-A21 (v2.12.1): AiActivity is not a share target any more (NWA-05:
    // exported=false, no ACTION_SEND filter), so the old share-intent path
    // (handleSharedText / onNewIntent, callingPackage / referrer logging)
    // was dead code and is removed. The only way in is «چسباندن پاسخ».

    /** Caps text at 32 KB (UTF-8) with a marker. Pure. NW-A21: never cuts
     *  between the two halves of a surrogate pair. Linear, not O(n²). */
    fun capSharedText(text: String): String = Bridge.capUtf8(text, 32 * 1024)

    // NWA-05 (v2.12.0): the user copies Muse's answer and taps «چسباندن
    // پاسخ»; the text is previewed and accepted only after the user
    // confirms, and it is attached only to the round whose request id
    // (32-bit SecureRandom nonce) it contains.
    // NW-A21: the clipboard text is capped FIRST and the regex runs on a
    // background thread, so a multi-MB clipboard cannot stall the UI.
    private fun pasteReply() {
        val cm = getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
        val raw = try { cm.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(this)?.toString() } catch (_: Exception) { null }
        if (raw.isNullOrBlank()) { Toast.makeText(this, "کلیپ‌بورد خالی است — اول پاسخ Muse را کپی کن.", Toast.LENGTH_LONG).show(); return }
        NetExecutor.submit {
            val text = capSharedText(raw)
            val id = try { AiCore.extractRequestId(text) } catch (_: Exception) { null }
            NetExecutor.runOnMain {
                if (isFinishing || isDestroyed) return@runOnMain
                if (id == null) { Toast.makeText(this, "در متن کپی‌شده شناسهٔ درخواست (r_… / q_…) پیدا نشد — پاسخ پذیرفته نشد.", Toast.LENGTH_LONG).show(); return@runOnMain }
                val preview = if (text.length > 400) text.substring(0, if (Character.isHighSurrogate(text[399])) 399 else 400) + "…" else text
                AlertDialog.Builder(this).setTitle("ثبت پاسخ برای $id؟").setMessage(preview)
                    .setPositiveButton("ثبت") { _, _ -> processReplyText(text, raw.length) }
                    .setNegativeButton("لغو", null).show()
            }
        }
    }

    private fun processReplyText(text: String, rawLength: Int) {
        val wasTruncated = text.length < rawLength
        NetExecutor.submit {
            try {
                History.addLog(this, History.dateTimeStr(System.currentTimeMillis()) + " — AiActivity: پاسخ از کلیپ‌بورد ثبت شد (طول: $rawLength کاراکتر${if (wasTruncated) "، بریده شد (سقف 32KB)" else ""})")
            } catch (_: Exception) { }
            val round: AiCore.AiRound? = try {
                // If the text names a round that is no longer pending, it
                // must NOT be attached to any other round — discard it.
                val id = try { AiCore.extractRequestId(text) } catch (_: Exception) { null }
                val byId = if (id != null) try { AiStore.getRound(this, id) } catch (_: Exception) { null } else null
                if (byId == null || byId.status != AiCore.STATUS_PENDING) null
                else try { AiCore.receiveReply(this, text) } catch (_: Exception) { null }
            } catch (_: Exception) { null }
            NetExecutor.runOnMain {
                if (isFinishing || isDestroyed) return@runOnMain
                if (round != null) Toast.makeText(this, "پاسخ Muse ذخیره شد.", Toast.LENGTH_SHORT).show()
                else Toast.makeText(this, "دور در انتظاری با این شناسه نیست — پاسخ ذخیره نشد.", Toast.LENGTH_LONG).show()
                loadRounds()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        loadRounds()
        uiHandler.post(uiPoll)
    }

    override fun onPause() {
        super.onPause()
        uiHandler.removeCallbacks(uiPoll)
    }

    override fun onDestroy() {
        // Only the UI poll dies here — an analysis running in the service
        // keeps going and its result is in the DB on return.
        uiHandler.removeCallbacks(uiPoll)
        super.onDestroy()
    }

    private fun startAnalysis() {
        if (analyzeBusy) return
        analyzeBusy = true
        btnAnalyze.isEnabled = false
        btnAnalyze.text = "در حال تحلیل…"
        try {
            if (!MonitorService.running) {
                val start = Intent(this, MonitorService::class.java)
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(start) else startService(start)
            }
            val i = Intent(this, MonitorService::class.java)
            i.action = MonitorService.ACTION_AI_ANALYZE
            i.putExtra("kind", "analysis")
            // Phase 2: the local round goes through the Share bridge by
            // default (the development-time connection to Muse).
            i.putExtra("provider", AiCore.PROVIDER_SHARE)
            startService(i)
            Toast.makeText(this, "تحلیل شروع شد — نتیجه در همین صفحه می‌آید.", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "شروع تحلیل ممکن نشد: ${e.javaClass.simpleName}", Toast.LENGTH_LONG).show()
            analyzeBusy = false
            btnAnalyze.isEnabled = true
            btnAnalyze.text = "↻ تحلیل تازه"
        }
    }

    // Phase 2 (fixed 2.10.1): sends the pending round to the Muse app.
    // The 2.10.0 bug: the intent carried ONLY the file stream
    // (EXTRA_STREAM, MediaStore Uri) and NO text — the Muse app opens
    // with an empty composer because it reads EXTRA_TEXT. Now the
    // readable summary goes in EXTRA_TEXT alongside the file, and the
    // file is served by our own FileProvider from a cache copy
    // (guaranteed readable on API 29+). The Download/NetWatch file is
    // still written by ShareProvider for the user — only the shared Uri
    // changed. Nothing is sent automatically — the user picks Muse in
    // the chooser and taps Send in the composer. If the cache copy
    // cannot be written, the text alone is still shared (the fix for
    // the empty composer does not depend on the file).
    private fun sharePending() {
        val round = pendingRound
        if (round == null) {
            Toast.makeText(this, "دور در انتظاری نیست.", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            // Exactly the same readable text as the .txt file, rebuilt
            // from the round's stored packet JSON (pure — no I/O).
            val text = ShareProvider.shareTextForRound(round.packetJson)
                ?: "NETWATCH — AI Analysis\nدرخواست: ${round.requestId}\nحکم محلی: ${round.verdict ?: "—"}\n"
            val uri = try {
                val fileName = ShareProvider.shareFileBase(round.requestId) + ".txt"
                val dir = File(cacheDir, "netwatch-share")
                if (!dir.exists()) dir.mkdirs()
                File(dir, fileName).writeText(text, Charsets.UTF_8)
                ExportFileProvider.cacheShareUri(fileName)
            } catch (_: Exception) { null }
            val send = Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, text)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PREFIX_URI_PERMISSION)
            // v2.11.4 (NW-015): grant via ClipData so the receiver gets the URI on API 21-23 too.
            if (uri != null) {
                send.putExtra(Intent.EXTRA_STREAM, uri)
                send.clipData = ClipData.newUri(contentResolver, "NetWatch AI Analysis", uri)
            }
            startActivity(Intent.createChooser(send, "ارسال به Muse"))
        } catch (e: Exception) {
            Toast.makeText(this, "اشتراک‌گذاری ممکن نشد: ${e.javaClass.simpleName}", Toast.LENGTH_LONG).show()
        }
    }

    // Phase 2: a follow-up question — same machinery as an analysis, with
    // kind=question and the latest round as its parent.
    private fun askQuestion() {
        val q = etQuestion.text?.toString()?.trim() ?: ""
        if (q.isBlank()) {
            Toast.makeText(this, "سوال را بنویس.", Toast.LENGTH_SHORT).show()
            return
        }
        if (analyzeBusy) return
        try {
            if (!MonitorService.running) {
                val start = Intent(this, MonitorService::class.java)
                if (Build.VERSION.SDK_INT >= 26) startForegroundService(start) else startService(start)
            }
            val i = Intent(this, MonitorService::class.java)
            i.action = MonitorService.ACTION_AI_ANALYZE
            i.putExtra("kind", "question")
            i.putExtra("question", q)
            i.putExtra("parentRequestId", latestRound?.requestId)
            i.putExtra("provider", AiCore.PROVIDER_SHARE)
            startService(i)
            etQuestion.setText("")
            Toast.makeText(this, "سوال فرستاده شد — پاسخ در همین صفحه می‌آید.", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, "ارسال سوال ممکن نشد: ${e.javaClass.simpleName}", Toast.LENGTH_LONG).show()
        }
    }

    private fun confirmClear() {
        AlertDialog.Builder(this)
            .setTitle("پاک کردن تاریخچه AI")
            .setMessage("همه تحلیل‌ها و گفت‌وگوهای AI پاک می‌شوند. تاریخچه شبکه و بازیابی دست نمی‌خورند. ادامه بدهیم؟")
            .setPositiveButton("پاک کن") { _, _ ->
                NetExecutor.submit {
                    try { AiStore.clearAiHistory(this) } catch (_: Exception) { }
                    NetExecutor.runOnMain {
                        if (isFinishing || isDestroyed) return@runOnMain
                        loadRounds()
                        Toast.makeText(this, "تاریخچه AI پاک شد.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
            .setNegativeButton("لغو", null)
            .show()
    }

    // ---- rendering (DB reads on a background thread) ----
    private fun loadRounds() {
        NetExecutor.submit {
            val rounds = try { AiStore.listRounds(this, 20) } catch (_: Exception) { emptyList<AiCore.AiRound>() }
            val pending = try { AiStore.pendingRound(this) } catch (_: Exception) { null }
            val busy = MonitorService.aiBusy
            // State signature: id:status:verdict per round + busy + pending.
            val sigSb = StringBuilder()
            for (r in rounds) sigSb.append(r.id).append(':').append(r.status).append(':').append(r.verdict).append(';')
            sigSb.append("|busy=").append(busy).append("|pending=").append(pending?.requestId ?: "-")
            val sig = sigSb.toString()
            val changed = sig != lastRoundsSignature
            // The list rows are light (no packet/response JSON): the full
            // latest round is fetched only when something changed.
            val latestFull = if (changed && rounds.isNotEmpty()) {
                try { AiStore.getRound(this, rounds.first().requestId) } catch (_: Exception) { null }
            } else null
            NetExecutor.runOnMain {
                if (isFinishing || isDestroyed) return@runOnMain
                latestRound = latestFull ?: rounds.firstOrNull()
                pendingRound = pending
                analyzeBusy = busy
                btnAnalyze.isEnabled = !busy
                btnAnalyze.text = if (busy) "در حال تحلیل…" else "↻ تحلیل تازه"
                btnShare.visibility = if (pending != null) View.VISIBLE else View.GONE
                // Unchanged state: only the buttons above are refreshed —
                // removeAllViews + rebuilding every card is skipped.
                if (!changed) return@runOnMain
                lastRoundsSignature = sig
                val statusText = when {
                    busy -> "وضعیت: در حال تحلیل… (هسته در سرویس کار می‌کند — خروج از صفحه آن را متوقف نمی‌کند)"
                    pending != null -> "وضعیت: یک دور در انتظار پاسخ Muse است (${pending.requestId})"
                    rounds.isEmpty() -> "وضعیت: هنوز تحلیلی انجام نشده است — «تحلیل تازه» را بزن."
                    else -> "وضعیت: آخرین تحلیل ${Bridge.timeStr(rounds.first().createdMs)} • ارائه‌دهنده: ${rounds.first().provider}"
                }
                tvStatus.text = statusText
                renderLatest(latestFull ?: rounds.firstOrNull())
                renderHistory(rounds)
            }
        }
    }

    private fun renderLatest(round: AiCore.AiRound?) {
        if (round == null) {
            tvLatest.text = "هنوز تحلیلی نیست."
            findingsContainer.removeAllViews()
            tvFindingsEmpty.visibility = View.VISIBLE
            return
        }
        val verdictFa = when (round.verdict) {
            "ok" -> "سالم"
            "degraded" -> "اختلال"
            "outage" -> "قطعی کامل"
            else -> "نامشخص"
        }
        val conf = if (round.confidence >= 0) "اطمینان ${round.confidence}٪" else "اطمینان نامشخص"
        tvLatest.text = "حکم: $verdictFa ($conf) • ${Bridge.timeStr(round.createdMs)}\n\n${round.responseMd ?: "—"}"
        findingsContainer.removeAllViews()
        tvFindingsEmpty.visibility = View.GONE
        // Findings are stored inside the packet JSON (ai.findings) — the
        // exact locations, only with real evidence.
        try {
            val packet = org.json.JSONObject(round.packetJson)
            val fa = packet.optJSONObject("ai")?.optJSONArray("findings")
            if (fa == null || fa.length() == 0) {
                tvFindingsEmpty.visibility = View.VISIBLE
                return
            }
            for (i in 0 until fa.length()) {
                val fo = fa.optJSONObject(i) ?: continue
                val card = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setBackgroundResource(R.drawable.card_bg)
                    setPadding(28, 20, 28, 20)
                    val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                    lp.topMargin = 12; layoutParams = lp
                }
                val l1 = TextView(this).apply {
                    text = "[${fo.optString("module", "—")}] ${fo.optString("title", "—")}"
                    setTextColor(Ui.color("#F1F5F9")); textSize = 14f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                }
                val loc = if (!fo.isNull("file")) "${fo.optString("file")}:${fo.optInt("line", -1)} • ${fo.optString("function", "—")}"
                else "بدون فایل/خط (شواهد فایل ندارد)"
                val l2 = TextView(this).apply {
                    text = "${fo.optString("detail", "—")}\nمکان: $loc\nشواهد: ${fo.optString("evidence", "—")}"
                    setTextColor(Ui.color("#CBD5E1")); textSize = 13f
                }
                card.addView(l1); card.addView(l2)
                findingsContainer.addView(card)
            }
        } catch (_: Exception) {
            tvFindingsEmpty.visibility = View.VISIBLE
        }
    }

    private fun renderHistory(rounds: List<AiCore.AiRound>) {
        historyContainer.removeAllViews()
        tvHistoryEmpty.visibility = if (rounds.isEmpty()) View.VISIBLE else View.GONE
        for (r in rounds) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setBackgroundResource(R.drawable.card_bg)
                setPadding(28, 20, 28, 20)
                val lp = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
                lp.topMargin = 12; layoutParams = lp
                isClickable = true; isFocusable = true
            }
            val verdictFa = when (r.verdict) {
                "ok" -> "سالم"
                "degraded" -> "اختلال"
                "outage" -> "قطعی کامل"
                else -> "نامشخص"
            }
            val l1 = TextView(this).apply {
                text = "${Bridge.timeStr(r.createdMs)} • ${if (r.kind == "question") "سوال" else "تحلیل"} • $verdictFa • ${r.status}"
                setTextColor(Ui.color("#F1F5F9")); textSize = 14f
                setTypeface(null, android.graphics.Typeface.BOLD)
            }
            val l2 = TextView(this).apply {
                text = "${r.requestId} • ارائه‌دهنده: ${r.provider}"
                setTextColor(Ui.color("#CBD5E1")); textSize = 13f
            }
            card.addView(l1); card.addView(l2)
            // History rows are light (no response JSON): fetch the full
            // round before showing its detail.
            card.setOnClickListener {
                NetExecutor.submit {
                    val full = try { AiStore.getRound(this, r.requestId) } catch (_: Exception) { null } ?: r
                    NetExecutor.runOnMain {
                        if (!isFinishing && !isDestroyed) showRoundDetail(full)
                    }
                }
            }
            historyContainer.addView(card)
        }
    }

    private fun showRoundDetail(r: AiCore.AiRound) {
        val text = StringBuilder()
        text.append("درخواست: ${r.requestId}\n")
        text.append("نوع: ${if (r.kind == "question") "سوال" else "تحلیل"} • ارائه‌دهنده: ${r.provider} • وضعیت: ${r.status}\n")
        text.append("حکم: ${r.verdict ?: "—"} • اطمینان: ${if (r.confidence >= 0) "${r.confidence}٪" else "نامشخص"}\n\n")
        text.append(r.responseMd ?: "پاسخی ثبت نشده است.")
        if (r.error != null) text.append("\n\nخطا: ${r.error}")
        AlertDialog.Builder(this)
            .setTitle("جزئیات دور AI")
            .setMessage(text.toString())
            .setPositiveButton("بستن", null)
            .show()
    }
}
