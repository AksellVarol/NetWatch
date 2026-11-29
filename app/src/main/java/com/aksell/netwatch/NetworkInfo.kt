package com.aksell.netwatch

import android.content.Context
import android.net.ConnectivityManager
import android.net.LinkProperties
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import android.telephony.TelephonyManager
import android.util.Log
import java.net.Inet4Address
import java.net.Inet6Address
import java.net.NetworkInterface

// NetworkInfo (v2.6): local addresses come from ConnectivityManager /
// LinkProperties of the ACTIVE network — not from WifiManager.dhcpInfo,
// which is Wi-Fi-only and returns "—" on mobile data. Wi-Fi and mobile
// details are reported separately. API 21-34 compatible.
object NetworkInfo {
    private fun linkProps(ctx: Context): LinkProperties? {
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            // activeNetwork فقط از API 23 به بعد وجود دارد؛ روی API 21/22
            // خواندن آن NoSuchMethodError (از نوع Error، نه Exception)
            // می‌دهد، پس بیرون از گارد نرود. روی API پایین‌تر null
            // برمی‌گردد و فراخواننده‌ها به NetworkInterface/dhcpInfo
            // می‌افتند.
            if (Build.VERSION.SDK_INT < 23) return null
            val net = cm.activeNetwork ?: return null
            cm.getLinkProperties(net)
        } catch (e: Exception) { null }
    }

    private fun dhcpIp(ctx: Context): String {
        return try {
            @Suppress("DEPRECATION")
            val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val n = wm.dhcpInfo.ipAddress
            if (n == 0) "—" else "${n and 0xff}.${(n shr 8) and 0xff}.${(n shr 16) and 0xff}.${(n shr 24) and 0xff}"
        } catch (e: Exception) { "—" }
    }

    fun localIp(ctx: Context): String {
        val lp = linkProps(ctx)
        val v4 = lp?.linkAddresses?.firstOrNull { it.address is Inet4Address && !it.address.isLoopbackAddress }?.address?.hostAddress
        if (v4 != null) return v4
        // NWA-31: skip link-local (fe80::) — not a usable local address.
        val v6 = lp?.linkAddresses?.firstOrNull { it.address is Inet6Address && !it.address.isLoopbackAddress && !it.address.isLinkLocalAddress }?.address?.hostAddress
        if (v6 != null) return v6
        // Fallback: network interfaces (works without an active network object).
        try {
            val ips = NetworkInterface.getNetworkInterfaces()?.toList()
                ?.flatMap { it.inetAddresses.toList() }
                ?.filter { !it.isLoopbackAddress && it is Inet4Address }
                ?.map { it.hostAddress ?: "" } ?: emptyList()
            if (ips.isNotEmpty()) return ips.first()
        } catch (e: Exception) {
            // شمارش NetworkInterfaceها ناموفق بود — به dhcpIp می‌افتیم که پایین‌تر صدا زده می‌شود.
            Log.w("NetworkInfo", "NetworkInterface enumeration failed, falling back to dhcpIp: ${e.javaClass.simpleName}", e)
        }
        return dhcpIp(ctx)
    }

    fun gateway(ctx: Context): String {
        val lp = linkProps(ctx)
        val gw = lp?.routes?.firstOrNull { it.isDefaultRoute }?.gateway?.hostAddress
        if (gw != null) return gw
        return try {
            @Suppress("DEPRECATION")
            val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val n = wm.dhcpInfo.gateway
            if (n == 0) "—" else "${n and 0xff}.${(n shr 8) and 0xff}.${(n shr 16) and 0xff}.${(n shr 24) and 0xff}"
        } catch (e: Exception) { "—" }
    }

    fun dns(ctx: Context): String {
        val lp = linkProps(ctx)
        val list = lp?.dnsServers?.mapNotNull { it.hostAddress } ?: emptyList()
        if (list.isNotEmpty()) return list.joinToString(" ، ")
        return try {
            @Suppress("DEPRECATION")
            val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val n = wm.dhcpInfo.dns1
            if (n != 0) "${n and 0xff}.${(n shr 8) and 0xff}.${(n shr 16) and 0xff}.${(n shr 24) and 0xff}" else "—"
        } catch (e: Exception) { "—" }
    }

    fun wifiInfo(ctx: Context): String {
        return try {
            @Suppress("DEPRECATION")
            val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            @Suppress("DEPRECATION")
            val info = wm.connectionInfo ?: return "Wi-Fi متصل نیست"
            val freq = info.frequency
            val band = Geo.wifiBand(freq) ?: "$freq MHz"
            // NW-A11 (v2.12.1): the SSID is written as `SSID: "name"` so
            // Bridge.sanitize (SSID_Q) always redacts it if this text is
            // ever exported/shared. Invalid rssi (-127) / linkSpeed (-1) are
            // shown as unknown instead of raw sentinel values.
            val ssid = Geo.cleanSsid(info.ssid)?.let { "SSID: \"$it\"" } ?: "نام شبکه در دسترس نیست"
            val rssi = if (info.rssi <= -127 || info.rssi >= 0) "نامشخص" else "${info.rssi} dBm"
            val link = if (info.linkSpeed <= 0) "نامشخص" else "${info.linkSpeed} Mbps"
            "Wi-Fi • $ssid • باند $band • سیگنال $rssi • سرعت لینک $link"
        } catch (e: Exception) { "Wi-Fi در دسترس نیست" }
    }

    fun mobileInfo(ctx: Context): String {
        return try {
            val tm = ctx.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager ?: return "موبایل در دسترس نیست"
            val gen = Geo.cellularLabel(ctx) // NWA-03: shared mapping, no SecurityException leak
            "موبایل: $gen • اپراتور: ${try { tm.networkOperatorName } catch (e: Exception) { "—" }}"
        } catch (e: Exception) { "موبایل در دسترس نیست" }
    }

    // NW-A18 (v2.12.1): the transport is an enum, not a substring of the
    // display label (a translated label used to drop the Wi-Fi/mobile rows).
    enum class Kind { WIFI, CELLULAR, ETHERNET, VPN, NONE }
    fun kind(ctx: Context): Kind {
        return try {
            val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            if (Build.VERSION.SDK_INT >= 23) {
                val caps = cm.activeNetwork?.let { cm.getNetworkCapabilities(it) } ?: return Kind.NONE
                when {
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> Kind.WIFI
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> Kind.CELLULAR
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> Kind.ETHERNET
                    caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) -> Kind.VPN
                    else -> Kind.NONE
                }
            } else {
                @Suppress("DEPRECATION")
                when (cm.activeNetworkInfo?.takeIf { it.isConnected }?.type) {
                    ConnectivityManager.TYPE_WIFI -> Kind.WIFI
                    ConnectivityManager.TYPE_MOBILE -> Kind.CELLULAR
                    ConnectivityManager.TYPE_ETHERNET -> Kind.ETHERNET
                    ConnectivityManager.TYPE_VPN -> Kind.VPN
                    else -> Kind.NONE
                }
            }
        } catch (e: Exception) { Kind.NONE }
    }

    // NW-A06 (v2.12.1): network-change fingerprint from STABLE values only
    // (transport, VPN, gateway, DNS servers, SSID) — never rssi / link
    // speed, which change on almost every reading.
    fun fingerprint(ctx: Context): String {
        val k = kind(ctx)
        val ssid = if (k == Kind.WIFI) try {
            @Suppress("DEPRECATION")
            Geo.cleanSsid((ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager).connectionInfo?.ssid) ?: ""
        } catch (e: Exception) { "" } else ""
        return stableFingerprint(k.name, Geo.vpnOn(ctx), gateway(ctx), dns(ctx), ssid)
    }
    /** Pure, tested. */
    fun stableFingerprint(kind: String, vpn: Boolean, gateway: String, dns: String, ssid: String): String =
        "$kind|vpn=$vpn|gw=$gateway|dns=$dns|ssid=$ssid"

    fun summary(ctx: Context): String {
        val sb = StringBuilder()
        val lp = linkProps(ctx)
        val v4 = lp?.linkAddresses?.filter { it.address is Inet4Address && !it.address.isLoopbackAddress }?.map { it.address.hostAddress ?: "" } ?: emptyList()
        val v6 = lp?.linkAddresses?.filter { it.address is Inet6Address && !it.address.isLoopbackAddress && !it.address.isLinkLocalAddress }?.map { it.address.hostAddress ?: "" } ?: emptyList()
        if (v4.isNotEmpty()) sb.append("آی‌پی خصوصی (IPv4): ${v4.joinToString(", ")}\n")
        if (v6.isNotEmpty()) sb.append("آی‌پی خصوصی (IPv6): ${v6.joinToString(", ")}\n")
        val gw = gateway(ctx)
        if (gw != "—") sb.append("گیت‌وی: $gw\n")
        val dns = dns(ctx)
        if (dns != "—") sb.append("DNS فعال: $dns\n")
        val type = Geo.connectionType(ctx)
        sb.append("نوع اتصال: $type\n")
        when (kind(ctx)) {
            Kind.WIFI -> sb.append(wifiInfo(ctx)).append("\n")
            Kind.CELLULAR -> sb.append(mobileInfo(ctx)).append("\n")
            else -> { }
        }
        val vpn = Geo.vpnOn(ctx)
        sb.append(if (vpn) "VPN: روشن" else "VPN: خاموش")
        if (sb.isEmpty()) sb.append("اطلاعات شبکه محلی در دسترس نیست.")
        return sb.toString().trim()
    }
}
