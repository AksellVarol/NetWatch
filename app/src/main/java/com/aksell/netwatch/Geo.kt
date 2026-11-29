package com.aksell.netwatch

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.telephony.TelephonyManager
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class GeoInfo(val ip: String, val country: String, val countryCode: String, val city: String, val isp: String, val ok: Boolean)

object Geo {
    // ipapi.co (HTTPS) موقعیت آی‌پی فعلی را می‌دهد؛ fallback: Cloudflare trace (HTTPS).
    // اگر VPN روشن باشد، این همان لوکیشن خروجی VPN است؛ اگر خاموش باشد، لوکیشن واقعی اپراتور.
    //
    // رضایت (v2.11.2، ایراد ۲۲؛ NW-003 در v2.11.4): آی‌پی به سرویس‌های
    // ثالث فرستاده می‌شود، پس fetch(ctx) فقط وقتی رضایت داده شده باشد
    // شبکه را صدا می‌زند؛ در غیر این صورت GeoInfo(..., ok=false)
    // برمی‌گرداند. Context اجباری است — نسخهٔ بدون Context حذف شده تا
    // هیچ فراخواننده‌ای نتواند از چتر رضایت بیرون بزند.
    private const val GEO_PREF = "geo"
    private const val KEY_GEO_CONSENT = "geo_consent"
    private const val KEY_GEO_DECIDED = "geo_consent_decided"

    fun isConsentGiven(ctx: Context): Boolean {
        return try { ctx.getSharedPreferences(GEO_PREF, Context.MODE_PRIVATE).getBoolean(KEY_GEO_CONSENT, false) } catch (_: Exception) { false }
    }

    /** True once the user has answered the consent dialog (yes or no). */
    fun isDecisionMade(ctx: Context): Boolean {
        return try { ctx.getSharedPreferences(GEO_PREF, Context.MODE_PRIVATE).getBoolean(KEY_GEO_DECIDED, false) } catch (_: Exception) { false }
    }

    fun setConsent(ctx: Context, consent: Boolean) {
        try {
            ctx.getSharedPreferences(GEO_PREF, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_GEO_CONSENT, consent).putBoolean(KEY_GEO_DECIDED, true).apply()
        } catch (_: Exception) { }
    }

    fun fetch(ctx: Context): GeoInfo {
        // No consent means no lookup at all (never a fake location, and
        // no IP sent to a third party before the user agrees).
        if (!isConsentGiven(ctx)) return GeoInfo("", "", "", "", "", false)
        // Primary: ipapi.co (HTTPS). NWA-08 (v2.12.0): the fallback is now
        // Cloudflare's trace endpoint over HTTPS (IP + country code, no city
        // or ISP) instead of plain-HTTP ip-api.com, which could be spoofed
        // on-path and fooled the public-IP-change detector. ip-api.com is
        // also gone from the cleartext allow-list.
        return fetchIpapiCo() ?: fetchCloudflareTrace() ?: GeoInfo("", "", "", "", "", false)
    }

    // NWA-34 (v2.12.0): every lookup checks the HTTP status (ipapi.co
    // answers 429 with a JSON error body), caps the body at 8192 chars and
    // always disconnects.
    fun httpGetCapped(url: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = URL(url).openConnection() as HttpURLConnection
            conn.connectTimeout = 5000; conn.readTimeout = 5000
            conn.setRequestProperty("User-Agent", "NetWatch/2.12")
            if (conn.responseCode != 200) return null
            BufferedReader(InputStreamReader(conn.inputStream)).use { br -> readCapped(br, 8192) }
        } catch (e: Exception) { null } finally { try { conn?.disconnect() } catch (_: Exception) { } }
    }

    /** NWA-26: one shared "read up to N chars" helper. */
    fun readCapped(br: java.io.Reader, max: Int): String {
        val sb = StringBuilder(); val cbuf = CharArray(2048); var total = 0
        while (total < max) {
            val n = br.read(cbuf, 0, minOf(cbuf.size, max - total))
            if (n < 0) break
            sb.append(cbuf, 0, n); total += n
        }
        return sb.toString()
    }

    /** Public IP only (no geo lookup), via Cloudflare trace. Callers must
     *  check Geo consent first. */
    fun publicIpFromTrace(): String? = httpGetCapped("https://www.cloudflare.com/cdn-cgi/trace")?.let { parseTrace(it)["ip"] }?.takeIf { it.isNotBlank() }

    private fun fetchCloudflareTrace(): GeoInfo? {
        val body = httpGetCapped("https://www.cloudflare.com/cdn-cgi/trace") ?: return null
        val kv = parseTrace(body)
        val ip = kv["ip"] ?: return null
        val cc = kv["loc"] ?: ""
        return GeoInfo(ip, cc, cc, "", "", true)
    }

    /** Pure: parses Cloudflare's "key=value" trace lines. */
    fun parseTrace(body: String): Map<String, String> = body.lines().mapNotNull { l ->
        val i = l.indexOf('='); if (i <= 0) null else l.substring(0, i).trim() to l.substring(i + 1).trim()
    }.toMap()

    private fun fetchIpapiCo(): GeoInfo? {
        return try {
            val body = httpGetCapped("https://ipapi.co/json/") ?: return null
            val o = org.json.JSONObject(body)
            if (o.optBoolean("error", false)) return null
            val ip = o.optString("ip", ""); if (ip.isBlank()) return null
            GeoInfo(ip, o.optString("country_name", ""), o.optString("country_code", ""), o.optString("city", ""), o.optString("org", ""), true)
        } catch (e: Exception) { null }
    }

    fun operatorName(ctx: Context): String {
        return try {
            val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            val op = tm?.networkOperatorName ?: ""
            if (op.isNotBlank()) op else "—"
        } catch (e: Exception) { "—" }
    }

    // TelephonyManager.networkType بدون READ_PHONE_STATE روی API 30+ ممکن
    // است SecurityException بدهد (مجوز اضافه نمی‌شود — به‌جای آن null
    // برمی‌گردد و فراخواننده fallback می‌دهد).
    private fun safeNetworkType(tm: TelephonyManager?): Int? {
        return try { tm?.networkType } catch (e: SecurityException) { null }
    }

    // NWA-03 (v2.12.0): ONE mapping for the cellular generation (was copied
    // three times and missed UMTS/HSDPA/HSUPA/EDGE…). On API 30+ without
    // READ_PHONE_STATE the type is unreadable (null) — then the label is an
    // honest "داده همراه" without a generation, never a guessed 4G.
    fun cellularGen(netType: Int?): String? = when (netType) {
        null -> null
        TelephonyManager.NETWORK_TYPE_NR -> "5G"
        TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
        TelephonyManager.NETWORK_TYPE_HSPAP, TelephonyManager.NETWORK_TYPE_HSPA, TelephonyManager.NETWORK_TYPE_HSDPA,
        TelephonyManager.NETWORK_TYPE_HSUPA, TelephonyManager.NETWORK_TYPE_UMTS, TelephonyManager.NETWORK_TYPE_EVDO_0,
        TelephonyManager.NETWORK_TYPE_EVDO_A, TelephonyManager.NETWORK_TYPE_EVDO_B, TelephonyManager.NETWORK_TYPE_EHRPD,
        TelephonyManager.NETWORK_TYPE_TD_SCDMA -> "3G"
        TelephonyManager.NETWORK_TYPE_GPRS, TelephonyManager.NETWORK_TYPE_EDGE, TelephonyManager.NETWORK_TYPE_CDMA,
        TelephonyManager.NETWORK_TYPE_1xRTT, TelephonyManager.NETWORK_TYPE_IDEN, TelephonyManager.NETWORK_TYPE_GSM -> "2G"
        else -> null
    }
    fun cellularLabel(ctx: Context): String {
        val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        return cellularGen(safeNetworkType(tm)) ?: "داده همراه"
    }

    // NWA-31: 2.4 / 5 / 6 GHz without overlapping ranges.
    fun wifiBand(freq: Int): String? = when (freq) {
        in 2400..2500 -> "2.4 GHz"; in 4900..5895 -> "5 GHz"; in 5925..7125 -> "6 GHz"; else -> null
    }
    // NWA-31: SSID without quotes; "<unknown ssid>" (no location permission) → null.
    fun cleanSsid(raw: String?): String? {
        if (raw == null) return null
        val s = raw.trim().removeSurrounding("\"")
        return if (s.isBlank() || s.equals("<unknown ssid>", true) || s == "0x") null else s
    }

    fun connectionType(ctx: Context): String {
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            // activeNetwork / getNetworkCapabilities فقط از API 23 به بعد
            // وجود دارند؛ روی API 21/22 خواندن آن‌ها NoSuchMethodError
            // (از نوع Error، نه Exception) می‌دهد، پس بیرون از گارد نروند.
            val net = if (Build.VERSION.SDK_INT >= 23) cm.activeNetwork else null
            val caps = if (net != null) cm.getNetworkCapabilities(net) else null
            // NW-011: pre-23 fallback — activeNetwork / getNetworkCapabilities
            // do not exist below API 23, so without this the type was always "—".
            @Suppress("DEPRECATION")
            val legacyType: Int? = if (Build.VERSION.SDK_INT < 23) cm.activeNetworkInfo?.takeIf { it.isConnected }?.type else null
            when {
                caps == null && legacyType == null -> "—"
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true || legacyType == ConnectivityManager.TYPE_WIFI -> {
                    val freq = try {
                        @Suppress("DEPRECATION")
                        (ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as android.net.wifi.WifiManager).connectionInfo.frequency
                    } catch (e: Exception) { 0 }
                    wifiBand(freq)?.let { "Wi-Fi ($it)" } ?: "Wi-Fi"
                }
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true || legacyType == ConnectivityManager.TYPE_MOBILE -> cellularLabel(ctx)
                else -> "—"
            }
        } catch (e: Exception) { "—" }
    }

    fun vpnOn(ctx: Context): Boolean {
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            if (Build.VERSION.SDK_INT >= 23) {
                val net = cm.activeNetwork ?: return false
                val caps = cm.getNetworkCapabilities(net) ?: return false
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
            } else {
                // NW-011: pre-23 fallback — the active network's type
                // reports a VPN tunnel directly.
                @Suppress("DEPRECATION")
                cm.activeNetworkInfo?.type == ConnectivityManager.TYPE_VPN
            }
        } catch (e: Exception) { false }
    }

    fun connectionInfo(ctx: Context): String {
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val net = if (Build.VERSION.SDK_INT >= 23) cm.activeNetwork else null
            val caps = if (net != null) cm.getNetworkCapabilities(net) else null
            // NW-011: pre-23 fallback — Wi-Fi is not visible through
            // NetworkCapabilities below API 23 (mobile already falls back
            // to TelephonyManager below).
            @Suppress("DEPRECATION")
            val legacyWifi = Build.VERSION.SDK_INT < 23 && cm.activeNetworkInfo?.takeIf { it.isConnected }?.type == ConnectivityManager.TYPE_WIFI
            val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
            val netType = safeNetworkType(tm)
            val op = try { tm?.networkOperatorName ?: "" } catch (e: Exception) { "" }
            // Underlying type: from network capabilities when available, otherwise
            // from TelephonyManager — mobile data is still determinable when the
            // active network read returns nothing (e.g. while a VPN tunnel is up).
            val underlying: String? = when {
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true || legacyWifi -> "Wi-Fi"
                caps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> cellularGen(netType) ?: "داده همراه"
                // NWA-31 (v2.12.0): no SIM-state fallback — a ready SIM with
                // no active network is NOT "mobile data". Only a VPN-hidden
                // underlying network still falls back to TelephonyManager.
                vpnOn(ctx) && cellularGen(netType) != null -> cellularGen(netType)
                else -> null
            }
            val vpn = vpnOn(ctx)
            val type = when {
                vpn && underlying != null -> "VPN ($underlying)"
                vpn -> "VPN"
                underlying != null -> underlying
                else -> "نامشخص"
            }
            val opSuffix = if (!vpn && op.isNotBlank()) " • $op" else ""
            val vpnSuffix = if (vpn) " • VPN روشن" else " • VPN خاموش"
            type + opSuffix + vpnSuffix
        } catch (e: Exception) { "نامشخص" }
    }
}
