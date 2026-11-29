package com.aksell.netwatch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// v2.12.1: JVM tests for the pure helpers added for NW-Axx.
class V2121Tests {
    // NW-A05
    @Test fun settings_clamped() {
        assertEquals(60, History.clampInterval(0)); assertEquals(60, History.clampInterval(-5)); assertEquals(60, History.clampInterval(30))
        assertEquals(300, History.clampInterval(300)); assertEquals(3600, History.clampInterval(99999))
        assertEquals(1, History.clampThreshold(0)); assertEquals(100, History.clampThreshold(500)); assertEquals(40, History.clampThreshold(40))
        assertEquals(1, History.clampDnsRounds(0)); assertEquals(20, History.clampDnsRounds(1000))
        assertEquals("telegram.org", History.cleanCustomTarget(" telegram.org "))
        assertEquals("", History.cleanCustomTarget("-f x")); assertEquals("", History.cleanCustomTarget("localhost"))
        assertEquals("", History.cleanCustomTarget(""))
    }

    // NW-A06
    @Test fun fingerprint_ignoresVolatileValues() {
        val a = NetworkInfo.stableFingerprint("WIFI", false, "192.168.1.1", "192.168.1.1", "Home")
        val b = NetworkInfo.stableFingerprint("WIFI", false, "192.168.1.1", "192.168.1.1", "Home")
        assertEquals(a, b)
        assertFalse(a.contains("dBm")); assertFalse(a.contains("Mbps"))
        assertFalse(a == NetworkInfo.stableFingerprint("CELLULAR", false, "—", "—", ""))
    }

    // NW-A11
    @Test fun sanitize_gaps() {
        assertEquals("\"password\": \"<redacted>\"", Bridge.sanitize("\"password\": \"abc123\""))
        assertEquals("password = <redacted>", Bridge.sanitize("password = abc123"))
        assertEquals("token=<redacted>", Bridge.sanitize("token=abc"))
        assertEquals("<ip6>", Bridge.sanitize("2001:4860:4860:0:0:0:0:8888"))
        assertEquals("12:34:56", Bridge.sanitize("12:34:56"))
        assertEquals("v 3.300.1.2", Bridge.sanitize("v 3.300.1.2"))
        assertEquals("<ip>", Bridge.sanitize("192.168.1.1"))
        val w = Bridge.sanitize("Wi-Fi • SSID: \"MyHome\" • باند")
        assertFalse(w.contains("MyHome")); assertTrue(w.contains("<ssid>"))
    }

    // NW-A14
    @Test fun sameSite() {
        assertTrue(Probes.sameSite("www.instagram.com", "instagram.com"))
        assertTrue(Probes.sameSite("telegram.org", "telegram.org"))
        assertFalse(Probes.sameSite("telegram.org", "10.10.34.36"))
        assertFalse(Probes.sameSite("www.youtube.com", "peyvandha.ir"))
        assertFalse(Probes.sameSite("example.com", ""))
    }

    // NW-A21
    @Test fun capUtf8_neverSplitsSurrogates() {
        assertEquals("abc", Bridge.capUtf8("abc", 100))
        val emoji = "😀".repeat(100) // 4 bytes each, 2 chars each
        val capped = Bridge.capUtf8(emoji, 128, "…")
        assertTrue(capped.endsWith("…"))
        val body = capped.removeSuffix("…")
        assertEquals(0, body.length % 2)
        assertFalse(Character.isHighSurrogate(body.last()) && body.length % 2 == 1)
        assertTrue(body.toByteArray(Charsets.UTF_8).size <= 128 - 64)
        val fa = "سلام".repeat(10000)
        assertTrue(Bridge.capUtf8(fa, 32 * 1024).toByteArray(Charsets.UTF_8).size <= 32 * 1024)
    }

    // NW-A23
    @Test fun dot_questionMatches() {
        val q = Diagnostics.buildDnsQuery("google.com", 0x1234)
        val resp = q.copyOf(q.size + 16)
        resp[2] = 0x81.toByte()
        assertTrue(Diagnostics.questionMatches(q, resp))
        // DNS 0x20 case change is still a match
        val upper = resp.copyOf(); upper[13] = 'G'.code.toByte()
        assertTrue(Diagnostics.questionMatches(q, upper))
        val other = Diagnostics.buildDnsQuery("google.net", 0x1234).copyOf(q.size + 16)
        assertFalse(Diagnostics.questionMatches(q, other))
    }
}
