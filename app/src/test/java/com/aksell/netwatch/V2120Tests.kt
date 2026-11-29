package com.aksell.netwatch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// v2.12.0: JVM tests for the pure helpers added for NWA-xx.
class V2120Tests {
    // NWA-09
    @Test fun hourly_upsertAggregatesSameHour() {
        var t = History.upsertHourly("", "2026112910", 7, 8)
        t = History.upsertHourly(t, "2026112910", 8, 8)
        t = History.upsertHourly(t, "2026112911", 0, 8)
        val b = History.parseHourly(t)
        assertEquals(2, b.size)
        assertEquals(15, b[0].ok); assertEquals(16, b[0].total)
        assertEquals(15 * 100.0 / 24, History.hourlyAvgPct(t)!!, 1e-9)
    }
    @Test fun hourly_legacyEntriesDropped() {
        val t = History.upsertHourly("10:80;11:90", "2026112912", 1, 2)
        assertEquals(1, History.parseHourly(t).size)
        assertNull(History.hourlyAvgPct("10:80;11:90"))
    }
    @Test fun hourly_keepsLimit() {
        var t = ""
        for (h in 0 until 30) t = History.upsertHourly(t, "202611%02d10".format(java.util.Locale.US, h + 1), 1, 1, keep = 24)
        assertEquals(24, History.parseHourly(t).size)
        assertEquals("2026113010", History.parseHourly(t).last().key)
    }

    // NWA-32
    @Test fun alert_needsTwoChecksAndHysteresis() {
        assertNull(Quality.alertTransition("up", 30, 40, 0, 0))          // first low check
        assertEquals("down", Quality.alertTransition("up", 30, 40, 1, 0)) // second low check
        assertNull(Quality.alertTransition("down", 45, 40, 0, 0))         // above th but below th+10
        assertNull(Quality.alertTransition("down", 55, 40, 0, 0))         // first recovered check
        assertEquals("up", Quality.alertTransition("down", 55, 40, 0, 1))
        assertEquals("up", Quality.alertTransition("down", 100, 95, 0, 1)) // th+10 capped at 100
    }

    // NWA-22
    @Test fun spikes_medianBaseline() {
        assertEquals(0, Gaming.countSpikes(listOf(40.0, 42.0, 41.0)))
        assertEquals(1, Gaming.countSpikes(listOf(40.0, 42.0, 41.0, 160.0)))
        assertEquals(1, Gaming.countSpikes(listOf(100.0, 100.0, 100.0, 210.0))) // > 2×median
        val st = Gaming.sessionStats(listOf(40.0, 42.0, 200.0, 41.0))
        assertEquals(1, st.spikes)
        // a spike at the start is judged only by the 150ms floor
        assertEquals(0, Gaming.sessionStats(listOf(120.0, 40.0)).spikes)
    }

    // NWA-21
    @Test fun jitter_singleDefinition() {
        assertEquals(7.5, Diagnostics.rfc3550Jitter(listOf(42.0, 48.0, 50.0, 55.0, 72.0)), 1e-9)
        assertEquals(0.0, Diagnostics.rfc3550Jitter(listOf(42.0)), 0.0)
    }

    // NWA-36
    @Test fun host_validation() {
        assertTrue(Diagnostics.isSafeHost("1.1.1.1"))
        assertTrue(Diagnostics.isSafeHost("telegram.org"))
        assertTrue(Diagnostics.isSafeHost("2001:db8::1"))
        assertFalse(Diagnostics.isSafeHost("-f"))
        assertFalse(Diagnostics.isSafeHost("a b"))
        assertFalse(Diagnostics.isSafeHost(""))
        assertFalse(Diagnostics.isSafeHost("a..b"))
    }

    // NWA-19
    @Test fun quic_probeIsLongHeaderWithReservedVersion() {
        val p = Diagnostics.quicVnProbe()
        assertEquals(1200, p.size)
        assertEquals(0xC0, p[0].toInt() and 0xC0)
        assertEquals(0x1a2a3a4a, ((p[1].toInt() and 0xFF) shl 24) or ((p[2].toInt() and 0xFF) shl 16) or ((p[3].toInt() and 0xFF) shl 8) or (p[4].toInt() and 0xFF))
        assertEquals(8, p[5].toInt())
    }

    // NWA-37
    @Test fun dnsId_fullRange() {
        repeat(2000) { val id = Diagnostics.dnsId(); assertTrue(id in 0..0xFFFF) }
    }

    // NWA-06
    @Test fun sanitize_persianDigits() {
        assertEquals("<phone>", Bridge.sanitize("۰۹۱۲۳۴۵۶۷۸۹"))
        assertEquals("<phone>", Bridge.sanitize("٠٩١٢٣٤٥٦٧٨٩"))
        assertEquals("<ip>", Bridge.sanitize("۱۹۲.۱۶۸.۱.۱"))
    }

    // NWA-08 / NWA-31 / NWA-03
    @Test fun geo_pureHelpers() {
        val kv = Geo.parseTrace("fl=1\nip=203.0.113.5\nloc=IR\n")
        assertEquals("203.0.113.5", kv["ip"]); assertEquals("IR", kv["loc"])
        assertEquals("2.4 GHz", Geo.wifiBand(2437)); assertEquals("5 GHz", Geo.wifiBand(5895))
        assertNull(Geo.wifiBand(5900)); assertEquals("6 GHz", Geo.wifiBand(5925))
        assertEquals("Home", Geo.cleanSsid("\"Home\"")); assertNull(Geo.cleanSsid("<unknown ssid>"))
        assertNull(Geo.cellularGen(null))
        assertEquals("3G", Geo.cellularGen(android.telephony.TelephonyManager.NETWORK_TYPE_UMTS))
        assertEquals("2G", Geo.cellularGen(android.telephony.TelephonyManager.NETWORK_TYPE_EDGE))
    }

    // NWA-07
    @Test fun lightProbes_socialOptIn() {
        assertTrue("tls-tg" in Probes.lightIdsFor(true))
        assertFalse(Probes.lightIdsFor(false).any { id -> Probes.defs.first { it.id == id }.category == "social" })
        assertEquals(8, Probes.lightIdsFor(false).size)
    }

    // NWA-17
    @Test fun confidence_bySamples() {
        assertEquals("کم", Quality.confidence(4)); assertEquals("متوسط", Quality.confidence(5)); assertEquals("زیاد", Quality.confidence(10))
    }

    // design
    @Test fun theme_cycle() {
        assertEquals(ThemeMode.LIGHT, ThemeMode.next(ThemeMode.DARK))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.next(ThemeMode.LIGHT))
        assertEquals(ThemeMode.DARK, ThemeMode.next(ThemeMode.SYSTEM))
    }
}
