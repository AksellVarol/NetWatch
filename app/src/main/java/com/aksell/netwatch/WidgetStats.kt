package com.aksell.netwatch

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Build

// Live Network Statistics for the home-screen widget (v2.9.6, Scope B).
// Everything here is read from real sources; nothing is estimated or
// invented:
// - Connection type: NetworkCapabilities TRANSPORT only (Wi-Fi / Mobile
//   Data / VPN / Ethernet). No TelephonyManager, no READ_PHONE_STATE.
// - Speeds: TrafficStats deltas across the widget's EXISTING refresh
//   cadence (the previous rx/tx + timestamp live in prefs "widget_net").
//   The first run has no previous sample and shows "—", never a fake 0,
//   and the value is always labelled with its measured window.
// - Data usage: TrafficStats device totals since boot, labelled as such.
// - DNS / gateway / public IP: cached (value + timestamp) and refreshed
//   ONLY by MonitorService's cycle via refreshNetworkStats() — never by
//   the widget itself, so the widget never does network I/O. Public IP
//   additionally needs the user's Geo consent (v2.11.3, ایراد ۱۱): without
//   it no request is made and the tile shows "—".
// - When offline, whatever is still extractable (local IP, connection
//   type, data usage, speeds) is still shown; unknown values are "—".
object WidgetStats {
    private const val PREFS = "widget_net"
    private const val PUBLIC_IP_MAX_AGE_MS = 10 * 60 * 1000L

    // ---- Pure formatters ----

    // Bytes/sec -> "12.0 Mbps" / "800 Kbps" / "800 bps". Negative or NaN
    // (no measurement) is "—"; a measured 0 is honestly "0 bps".
    fun formatSpeed(bytesPerSec: Double): String {
        if (bytesPerSec.isNaN() || bytesPerSec < 0) return "—"
        val bps = bytesPerSec * 8.0
        return when {
            bps >= 1_000_000 -> "${"%.1f".format(java.util.Locale.US, bps / 1_000_000)} Mbps"
            bps >= 1_000 -> "${"%.0f".format(java.util.Locale.US, bps / 1_000)} Kbps"
            else -> "${"%.0f".format(java.util.Locale.US, bps)} bps"
        }
    }

    // Device total bytes -> "3.2 GB" / "2.5 MB" / "1.5 KB" / "0 B".
    // Negative (TrafficStats unsupported) is "—".
    fun formatBytes(totalBytes: Long): String {
        if (totalBytes < 0) return "—"
        return when {
            totalBytes >= 1_000_000_000L -> "${"%.1f".format(java.util.Locale.US, totalBytes / 1e9)} GB"
            totalBytes >= 1_000_000L -> "${"%.1f".format(java.util.Locale.US, totalBytes / 1e6)} MB"
            totalBytes >= 1_000L -> "${"%.1f".format(java.util.Locale.US, totalBytes / 1e3)} KB"
            else -> "$totalBytes B"
        }
    }

    // Milliseconds -> "42 ms"; a failed/unknown measurement (< 0) is "—".
    fun formatMs(ms: Long): String = if (ms < 0) "—" else "$ms ms"

    // Persian relative age ("۵ دقیقه پیش", "همین حالا"). Pure.
    fun ageFa(ts: Long, nowMs: Long): String {
        if (ts <= 0) return "نامشخص"
        val m = (nowMs - ts) / 60000
        val fa = { n: Long -> n.toString().map { c -> "۰۱۲۳۴۵۶۷۸۹".getOrNull(c - '0') ?: c }.joinToString("") }
        return when {
            m < 1 -> "همین حالا"
            m < 60 -> "${fa(m)} دقیقه پیش"
            m < 1440 -> "${fa(m / 60)} ساعت پیش"
            else -> "${fa(m / 1440)} روز پیش"
        }
    }

    // Bufferbloat tile display (grade, sub, colour), pure. Four distinct
    // states, never a fake value:
    // - Testing wins over any stored result (a re-test is in progress).
    // - null stored result -> Not Tested ("اندازه‌گیری نشده", "—", gray).
    // - valid=false -> Failed ("ناموفق", "—", red; the reason lives in
    //   GamingActivity, which shows bb.note in full).
    // - valid -> grade A–F coloured + "idle→loaded ms • age".
    fun bufferbloatDisplay(bb: Gaming.Bufferbloat?, measuredAtMs: Long, testing: Boolean, nowMs: Long): Triple<String, String, String> {
        if (testing) return Triple("…", "در حال اندازه‌گیری", "#F59E0B")
        if (bb == null) return Triple("—", "اندازه‌گیری نشده", "#94A3B8")
        if (!bb.valid) return Triple("—", "ناموفق", "#EF4444")
        val color = when (bb.grade) {
            "A" -> "#22C55E"
            "B" -> "#4ADE80"
            "C" -> "#F59E0B"
            "D" -> "#F97316"
            else -> "#EF4444"
        }
        val sub = "${"%.0f".format(java.util.Locale.US, bb.idleMs)}→${"%.0f".format(java.util.Locale.US, bb.loadedMs)}ms • ${ageFa(measuredAtMs, nowMs)}"
        return Triple(bb.grade, sub, color)
    }

    // ---- Connection type: transports only ----

    fun transportType(ctx: Context): String {
        return try {
            if (Build.VERSION.SDK_INT < 23) return "—"
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val net = cm.activeNetwork ?: return "—"
            val caps = cm.getNetworkCapabilities(net) ?: return "—"
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> "VPN"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile Data"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "—"
            }
        } catch (e: Exception) { "—" }
    }

    // ---- Cached network stats (refreshed by MonitorService only) ----

    private fun prefs(ctx: Context) = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun fetchPublicIp(ctx: Context): String? {
        // v2.11.3 (ایراد ۱۱): آی‌پی عمومی به سرویس ثالث (Cloudflare trace)
        // فرستاده می‌شود، پس بدون رضایت Geo هیچ درخواستی نمی‌رود و
        // مقدار خالی برمی‌گردد — مثل Geo.fetch که بدون رضایت شبکه نمی‌زند.
        if (!Geo.isConsentGiven(ctx)) return null
        // NW-A13 (v2.12.1): api.ipify.org replaced by the Cloudflare trace
        // endpoint Geo already uses (one third-party service less), through
        // Geo.httpGetCapped: HTTP status check, 8192-char cap, User-Agent,
        // disconnect.
        return try { Geo.publicIpFromTrace() } catch (e: Exception) { null }
    }

    // Called ONLY from MonitorService's existing cycle (background thread).
    // Bounded: system DNS ≤5s (Diagnostics.resolveTimed), gateway ping is one bounded 3-packet burst,
    // public IP only when the cached value is older than 10 min. Never
    // throws and never breaks the cycle: every item is guarded on its own.
    fun refreshNetworkStats(ctx: Context) {
        try {
            val now = System.currentTimeMillis()
            val p = prefs(ctx)
            try {
                // Issue 22: the widget's "DNS" tile must measure the SYSTEM
                // resolver, not 1.1.1.1 — NetworkEngine.dns() always asks
                // Cloudflare, which is a different measurement.
                val t = Diagnostics.systemDnsTime("google.com")
                p.edit().putLong("dns_ms", if (t.ok) t.ms else -1L).putLong("dns_ts", now).apply()
            } catch (e: Exception) {}
            try {
                val gw = NetworkInfo.gateway(ctx)
                if (gw != "—" && gw.isNotBlank()) {
                    val s = NetworkEngine.pingStats(gw, 3)
                    p.edit().putLong("gw_ms", if (s.ok) s.avgMs.toLong() else -1L).putLong("gw_ts", now).apply()
                }
            } catch (e: Exception) {}
            try {
                val lastPub = p.getLong("pub_ts", 0L)
                if (!Geo.isConsentGiven(ctx)) {
                    // بدون رضایت، آی‌پی عمومی خوانده نمی‌شود و مقدار
                    // قدیمیِ کش‌شده هم پاک می‌شود تا ویجت آن را نشان ندهد.
                    if (p.contains("pub_ip") || p.contains("pub_ts")) p.edit().remove("pub_ip").remove("pub_ts").apply()
                } else if (now - lastPub > PUBLIC_IP_MAX_AGE_MS) {
                    val ip = fetchPublicIp(ctx)
                    if (ip != null) p.edit().putString("pub_ip", ip).putLong("pub_ts", now).apply()
                    // A failed fetch leaves pub_ts untouched: next cycle
                    // retries instead of stamping a failure as fresh.
                }
            } catch (e: Exception) {}
            try { p.edit().putLong("net_ts", now).apply() } catch (e: Exception) {}
        } catch (e: Exception) {}
    }

    // ---- Snapshot for the widget (no network I/O here) ----

    data class NetSnapshot(
        val down: String, val up: String,
        val dns: String, val gateway: String,
        val localIp: String, val publicIp: String,
        val connType: String, val usage: String,
        val dnsOk: Boolean?, val gwOk: Boolean?,
        val speedWindowSec: Long, val updatedAtMs: Long
    )

    fun snapshot(ctx: Context): NetSnapshot {
        return try {
            val now = System.currentTimeMillis()
            val p = prefs(ctx)
            // Speeds from TrafficStats deltas over the widget's own refresh
            // cadence. First run (or a counter reset, e.g. reboot) stores
            // the baseline and reports "—" — never a fake 0.
            var downText = "—"
            var upText = "—"
            var windowSec = 0L
            try {
                val rx = TrafficStats.getTotalRxBytes()
                val tx = TrafficStats.getTotalTxBytes()
                if (rx >= 0 && tx >= 0) {
                    val prevRx = p.getLong("prev_rx", -1L)
                    val prevTx = p.getLong("prev_tx", -1L)
                    val prevTs = p.getLong("prev_ts", 0L)
                    val dtSec = (now - prevTs) / 1000.0
                    if (prevRx >= 0 && prevTx >= 0 && prevTs > 0 && dtSec >= 1.0) {
                        val dRx = rx - prevRx
                        val dTx = tx - prevTx
                        if (dRx >= 0 && dTx >= 0) {
                            windowSec = (now - prevTs) / 1000
                            downText = "${formatSpeed(dRx / dtSec)} (${windowSec}s)"
                            upText = "${formatSpeed(dTx / dtSec)} (${windowSec}s)"
                        }
                    }
                    p.edit().putLong("prev_rx", rx).putLong("prev_tx", tx).putLong("prev_ts", now).apply()
                }
            } catch (e: Exception) {}
            // Cached DNS / gateway: ms < 0 means the last attempt failed
            // ("ناموفق"), absent means never measured ("—").
            val dnsMs = if (p.contains("dns_ms")) p.getLong("dns_ms", -1L) else Long.MIN_VALUE
            val gwMs = if (p.contains("gw_ms")) p.getLong("gw_ms", -1L) else Long.MIN_VALUE
            val dnsText = when {
                dnsMs == Long.MIN_VALUE -> "—"
                dnsMs < 0 -> "ناموفق"
                else -> formatMs(dnsMs)
            }
            val gwText = when {
                gwMs == Long.MIN_VALUE -> "—"
                gwMs < 0 -> "ناموفق"
                else -> formatMs(gwMs)
            }
            val dnsOk: Boolean? = when {
                dnsMs == Long.MIN_VALUE -> null
                dnsMs < 0 -> false
                else -> true
            }
            val gwOk: Boolean? = when {
                gwMs == Long.MIN_VALUE -> null
                gwMs < 0 -> false
                else -> true
            }
            val localIp = try { NetworkInfo.localIp(ctx) } catch (e: Exception) { "—" }
            // v2.11.3 (ایراد ۱۱): آی‌پی عمومی فقط با رضایت Geo نشان داده
            // می‌شود؛ بدون رضایت «—» است حتی اگر مقدار قدیمی در کش مانده باشد.
            val publicIp = if (!Geo.isConsentGiven(ctx)) "" else p.getString("pub_ip", "") ?: ""
            val usage = try {
                val rx = TrafficStats.getTotalRxBytes()
                val tx = TrafficStats.getTotalTxBytes()
                if (rx < 0 || tx < 0) "—" else formatBytes(rx + tx)
            } catch (e: Exception) { "—" }
            val updatedAt = maxOf(p.getLong("dns_ts", 0L), p.getLong("gw_ts", 0L), p.getLong("pub_ts", 0L))
            NetSnapshot(
                downText, upText, dnsText, gwText,
                localIp, if (publicIp.isBlank()) "—" else publicIp,
                transportType(ctx), usage, dnsOk, gwOk, windowSec, updatedAt
            )
        } catch (e: Exception) {
            NetSnapshot("—", "—", "—", "—", "—", "—", "—", "—", null, null, 0L, 0L)
        }
    }
}
