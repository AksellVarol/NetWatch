package com.aksell.netwatch

import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import org.json.JSONObject
import java.util.concurrent.CancellationException
import java.util.concurrent.ExecutionException
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

data class ProbeDef(val id: String, val name: String, val detail: String, val kind: String, val target: String, val domestic: Boolean = false, val category: String = "intl", val informational: Boolean = false)
data class ProbeResult(val id: String, val name: String, val detail: String, val ok: Boolean, val ms: Long, val note: String, val domestic: Boolean = false, val category: String = "intl", val informational: Boolean = false)

object Probes {
    val defs = listOf(
        // DNS / CDN
        ProbeDef("cf", "کلادفلر", "HTTPS", "HTTPS", "https://www.cloudflare.com/cdn-cgi/trace", false, "cdn"),
        // NWA-33 (v2.12.0): the name-based DoH probe needs the system DNS to
        // resolve cloudflare-dns.com first, so it is labelled as such; the
        // IP-literal twin (1.1.1.1 has an IP SAN in its certificate) tells
        // "system DNS blocked" apart from "DoH blocked".
        ProbeDef("cfdns", "DNS کلادفلر 1.1.1.1 (با نام دامنه)", "DoH", "DoH", "https://cloudflare-dns.com/dns-query?name=google.com&type=A", false, "dns"),
        ProbeDef("cfdns-ip", "DNS کلادفلر (IP مستقیم 1.1.1.1)", "DoH-IP", "DoH", "https://1.1.1.1/dns-query?name=google.com&type=A", false, "dns"),
        ProbeDef("gdns", "DNS گوگل 8.8.8.8", "DoH", "DoH", "https://dns.google/resolve?name=google.com&type=A", false, "dns"),
        ProbeDef("quad9", "DNS کواد۹ 9.9.9.9", "DoH", "DOHBIN", "https://dns.quad9.net/dns-query", false, "dns"),
        ProbeDef("dot-cf", "DoT کلادفلر :853", "DoT", "DOT", "1.1.1.1:853", false, "dns"),
        ProbeDef("dot-gg", "DoT گوگل :853", "DoT", "DOT", "8.8.8.8:853", false, "dns"),
        ProbeDef("dot-q9", "DoT کواد۹ :853", "DoT", "DOT", "9.9.9.9:853", false, "dns"),
        ProbeDef("dns-udp", "DNS معمولی UDP", "UDP DNS", "DNS", "google.com", false, "dns"),
        ProbeDef("udp-cf", "UDP DNS کلادفلر", "UDP :53", "UDPDNS", "1.1.1.1", false, "dns"),
        ProbeDef("udp-gg", "UDP DNS گوگل", "UDP :53", "UDPDNS", "8.8.8.8", false, "dns"),
        ProbeDef("akamai", "Akamai", "HTTPS CDN", "HTTPS", "https://www.akamai.com/", false, "cdn"),
        ProbeDef("fastly", "Fastly", "HTTPS CDN", "HTTPS", "https://www.fastly.com/", false, "cdn"),
        // Search / general intl
        ProbeDef("google", "گوگل", "HTTPS", "HTTPS", "https://www.google.com/generate_204", false, "intl"),
        ProbeDef("tcp-gg", "TCP گوگل :443", "TCP", "TCP", "www.google.com:443", false, "intl"),
        ProbeDef("icmp-cf", "پینگ ICMP کلادفلر", "ICMP 1.1.1.1", "ICMP", "1.1.1.1", false, "intl"),
        ProbeDef("icmp-gg", "پینگ ICMP گوگل", "ICMP 8.8.8.8", "ICMP", "8.8.8.8", false, "intl"),
        ProbeDef("tcp-cf", "TCP کلادفلر :443", "TCP", "TCP", "www.cloudflare.com:443", false, "intl"),
        ProbeDef("http", "HTTP ساده", "HTTP example.com", "HTTP", "http://example.com/", false, "intl", informational = true),
        // v2.11.5 (NW-105): IPv4 reachability goes to Cloudflare's IP literal
        // (1.1.1.1 forces IPv4), not the third-party IP-lookup service
        // IP-lookup endpoint — that one runs only behind Geo consent (LabActivity,
        // WidgetStats). This probe runs every light cycle (~30s) with no
        // consent check, so it must not hit an IP-lookup service; it also no
        // longer shows the public IP, only "IPv4 OK".
        ProbeDef("ipv4", "IPv4", "آی‌پی نسخه ۴", "HTTPS", "https://1.1.1.1/cdn-cgi/trace", false, "ip", informational = true),
        ProbeDef("ipv6", "IPv6", "آی‌پی نسخه ۶", "HTTPS", "https://ipv6.google.com/", false, "ip", informational = true),
        // Messengers / social
        ProbeDef("telegram", "تلگرام", "HTTPS", "HTTPS", "https://telegram.org/", false, "social"),
        ProbeDef("tcp-tg", "TCP تلگرام :443", "TCP", "TCP", "telegram.org:443", false, "social"),
        ProbeDef("tls-tg", "TLS تلگرام", "TLS Handshake", "TLS", "telegram.org", false, "social"),
        ProbeDef("instagram", "اینستاگرام", "HTTPS", "HTTPS", "https://www.instagram.com/", false, "social"),
        ProbeDef("tls-ig", "TLS اینستاگرام", "TLS Handshake", "TLS", "www.instagram.com", false, "social"),
        ProbeDef("whatsapp", "واتس‌اپ", "HTTPS", "HTTPS", "https://web.whatsapp.com/", false, "social"),
        ProbeDef("signal", "سیگنال", "HTTPS", "HTTPS", "https://signal.org/", false, "social"),
        ProbeDef("discord", "دیسکورد", "HTTPS", "HTTPS", "https://discord.com/", false, "social"),
        // Video / dev
        ProbeDef("youtube", "یوتیوب", "HTTPS", "HTTPS", "https://www.youtube.com/generate_204", false, "video"),
        ProbeDef("github", "گیت‌هاب", "HTTPS", "HTTPS", "https://api.github.com/", false, "dev"),
        ProbeDef("gitlab", "گیت‌لب", "HTTPS", "HTTPS", "https://gitlab.com/", false, "dev"),
        ProbeDef("cfmeta", "کلادفلر Meta", "HTTPS", "HTTPS", "https://speed.cloudflare.com/meta", false, "cdn"),
        // Domestic Iran
        ProbeDef("aparat", "آپارات", "HTTPS • داخلی", "HTTPS", "https://www.aparat.com/", true, "domestic"),
        ProbeDef("digikala", "دیجی‌کالا", "HTTPS • داخلی", "HTTPS", "https://www.digikala.com/", true, "domestic"),
        ProbeDef("divar", "دیوار", "HTTPS • داخلی", "HTTPS", "https://divar.ir/", true, "domestic"),
        ProbeDef("telewebion", "تلوبیون", "HTTPS • داخلی", "HTTPS", "https://telewebion.com/", true, "domestic"),
        ProbeDef("irna", "ایرنا", "HTTPS • داخلی", "HTTPS", "https://www.irna.ir/", true, "domestic"),
        ProbeDef("tcp-aparat", "TCP آپارات :443", "TCP • داخلی", "TCP", "www.aparat.com:443", true, "domestic"),
        // Status pages
        ProbeDef("radar", "کلادفلر رادار ایران", "HTTPS", "HTTPS", "https://radar.cloudflare.com/ir", false, "status", informational = true),
        ProbeDef("netblocks", "نت‌بلاکس", "HTTPS", "HTTPS", "https://netblocks.org/", false, "status", informational = true),
        ProbeDef("ooni", "OONI", "HTTPS API", "HTTPS", "https://api.ooni.io/api/v1/measurements?limit=1", false, "status", informational = true)
    )

    // Informational probes (issue 12): http / ipv4 / ipv6 / radar /
    // netblocks / ooni describe the connection or a status page — they are
    // shown in the probe list but must NOT count toward health %, Stability
    // or the disruption classifier (e.g. missing IPv6 is not an outage).
    // scored() is the single place that drops them; summarize() and
    // Quality.classifyDisruption() both go through it.
    fun scored(results: List<ProbeResult>): List<ProbeResult> = results.filter { !it.informational }

    // v2.9.5 — DoH JSON answer (DNS-over-HTTPS JSON API): only Status==0
    // with a non-empty A (type 1) Answer counts as a passed DoH test.
    // An HTTP 200 alone is NOT a pass — same rules as Diagnostics.dohIps.
    // v2.11.3 (ایراد ۱۸): مسیر اصلی پارسر واقعی org.json است — گیومه‌ی
    // گریخته در data و آبجکت‌های تودرتو را خود پارسر باز می‌کند، چیزی که
    // regex نمی‌توانست تضمین کند. اما org.json در android.jar تست‌های JVM
    // فقط یک stub است که throw می‌کند؛ پس هر خطایی در مسیر org.json
    // (JSONException یا همان stub) به همان regex قبلی برمی‌گردد تا
    // تست‌های Lab روی JVM همان نتیجه‌های قبلی را بدهند. روی گوشی مسیر
    // اصلی همیشه org.json است و regex فقط fallback است.
    fun parseDohJson(body: String): DohParse {
        return try {
            parseDohJsonOrgJson(body)
        } catch (e: Exception) {
            parseDohJsonRegex(body)
        }
    }

    // مسیر اصلی (org.json). خطای ساختاری — Status نیست، Answer نیست یا
    // نوعش درست نیست — با JSONException برمی‌گردد تا fallback صدا زده
    // شود؛ نتیجه‌ی معنایی (Status غیرصفر، نبود رکورد A، IP نامعتبر)
    // مستقیم DohParse است و نیازی به fallback ندارد.
    private fun parseDohJsonOrgJson(body: String): DohParse {
        val root = JSONObject(body)
        val status = root.getInt("Status")
        if (status != 0) return DohParse(false, emptyList(), "Status=$status (پاسخ DNS خطا دارد)")
        val answers = root.getJSONArray("Answer")
        if (answers.length() == 0) return DohParse(false, emptyList(), "بدون Answer (پاسخ خالی)")
        val out = mutableListOf<String>()
        for (i in 0 until answers.length()) {
            // optJSONObject: عضو غیرآبجکت (یا تودرتوی غیرمنتظره) رد می‌شود،
            // نه اینکه کل پارس بشکند.
            val obj = answers.optJSONObject(i) ?: continue
            if (obj.optInt("type", -1) != 1) continue
            // optString گیومه‌ی گریخته‌ی داخل data را خود org.json باز
            // می‌کند؛ مقدار غیررشته‌ای هم به‌جای crash خالی برمی‌گردد و
            // پایین با همان خطای IP نامعتبر رد می‌شود.
            val d = obj.optString("data", "")
            if (!isValidIPv4(d)) return DohParse(false, emptyList(), "IP نامعتبر در رکورد A: $d")
            out.add(d)
        }
        return if (out.isEmpty()) DohParse(false, emptyList(), "بدون رکورد A در Answer") else DohParse(true, out, "")
    }

    // v2.9.5 final control — strict IPv4: exactly 4 decimal octets, each
    // 0-255, no leading zeros except a lone "0". Blank, wrong part count,
    // non-numeric parts and out-of-range octets are all invalid.
    fun isValidIPv4(s: String): Boolean {
        if (s.isEmpty()) return false
        val parts = s.split(".")
        if (parts.size != 4) return false
        for (p in parts) {
            if (p.isEmpty() || p.length > 3) return false
            if (p.length > 1 && p[0] == '0') return false
            if (!p.all { it in '0'..'9' }) return false
            val v = p.toIntOrNull() ?: return false
            if (v > 255) return false
        }
        return true
    }

    data class DohParse(val ok: Boolean, val answers: List<String>, val error: String)

    // Fallback regex — همان پیاده‌سازی قبلی parseDohJson. فقط وقتی صدا
    // زده می‌شود که org.json در دسترس نباشد (stub تست‌های JVM) یا JSON
    // خراب باشد.
    private fun parseDohJsonRegex(body: String): DohParse {
        val statusM = Regex("\"Status\"\\s*:\\s*(-?\\d+)").find(body)
            ?: return DohParse(false, emptyList(), "Parse ناموفق: Status پیدا نشد")
        val status = statusM.groupValues[1].toIntOrNull()
            ?: return DohParse(false, emptyList(), "Parse ناموفق: Status عدد نیست")
        if (status != 0) return DohParse(false, emptyList(), "Status=$status (پاسخ DNS خطا دارد)")
        val ansM = Regex("\"Answer\"\\s*:\\s*\\[").find(body)
            ?: return DohParse(false, emptyList(), "بدون Answer (پاسخ خالی)")
        var depth = 1
        var i = ansM.range.last + 1
        var ansEnd = -1
        while (i < body.length && depth > 0) {
            when (body[i]) {
                '[' -> depth++
                ']' -> { depth--; if (depth == 0) ansEnd = i }
            }
            i++
        }
        if (ansEnd < 0) return DohParse(false, emptyList(), "Parse ناموفق: Answer بسته نشد")
        val ansBody = body.substring(ansM.range.last + 1, ansEnd)
        if (ansBody.isBlank()) return DohParse(false, emptyList(), "بدون Answer (پاسخ خالی)")
        val out = mutableListOf<String>()
        for (obj in Regex("\\{[^{}]*\\}").findAll(ansBody)) {
            val chunk = obj.value
            val type = Regex("\"type\"\\s*:\\s*(\\d+)").find(chunk)?.groupValues?.get(1)?.toIntOrNull()
            if (type == 1) {
                val d = Regex("\"data\"\\s*:\\s*\"([^\"]*)\"").find(chunk)?.groupValues?.get(1) ?: ""
                // v2.9.5 final control — an A record must hold a valid
                // IPv4 address; anything else (blank, partial, extra
                // parts, out-of-range, non-numeric, leading zeros)
                // invalidates the whole answer — it is not a DNS answer.
                if (!isValidIPv4(d)) return DohParse(false, emptyList(), "IP نامعتبر در رکورد A: $d")
                out.add(d)
            }
        }
        return if (out.isEmpty()) DohParse(false, emptyList(), "بدون رکورد A در Answer") else DohParse(true, out, "")
    }

    /** NW-A14: same site = same registrable domain (last two labels, or
     *  identical IP literal). Pure, tested. */
    fun sameSite(a: String, b: String): Boolean {
        val x = a.lowercase(java.util.Locale.ROOT).trimEnd('.'); val y = b.lowercase(java.util.Locale.ROOT).trimEnd('.')
        if (x.isEmpty() || y.isEmpty()) return false
        if (x == y) return true
        if (x.all { it.isDigit() || it == '.' || it == ':' } || y.all { it.isDigit() || it == '.' || it == ':' }) return false
        fun base(h: String) = h.split('.').takeLast(2).joinToString(".")
        return base(x) == base(y)
    }

    private fun httpProbe(def: ProbeDef): ProbeResult {
        val start = System.currentTimeMillis()
        var conn: HttpURLConnection? = null
        return try {
            conn = URL(def.target).openConnection() as HttpURLConnection
            conn.connectTimeout = 5000; conn.readTimeout = 5000
            conn.instanceFollowRedirects = true
            conn.setRequestProperty("User-Agent", "NetWatch/2.12") // NWA-29
            if (def.kind == "DoH") conn.setRequestProperty("Accept", "application/dns-json")
            conn.requestMethod = "GET"
            val code = conn.responseCode
            var body = ""
            try {
                // Issue 17: read the body up to 8KB, not just the first 5
                // lines — a multi-line DoH JSON answer was truncated and
                // its "Answer" array lost.
                val br = BufferedReader(InputStreamReader(conn.inputStream))
                val sb = StringBuilder(); val cbuf = CharArray(2048); var total = 0
                while (total < 8192) {
                    val n = br.read(cbuf, 0, minOf(cbuf.size, 8192 - total))
                    if (n < 0) break
                    sb.append(cbuf, 0, n); total += n
                }
                br.close(); body = sb.toString()
            } catch (e: Exception) {}
            val ms = System.currentTimeMillis() - start
            // Captive portal: a generate_204 endpoint MUST answer 204. A 200
            // means a portal or proxy answered instead of the real service —
            // that is NOT a healthy result.
            val is204Endpoint = def.target.contains("generate_204")
            if (is204Endpoint && code == 200) return ProbeResult(def.id, def.name, def.detail, false, ms, "Captive Portal مشکوک (200 به‌جای 204)", def.domestic, def.category, def.informational)
            if (code !in 200..399) return ProbeResult(def.id, def.name, def.detail, false, ms, "کد $code", def.domestic, def.category, def.informational)
            // NW-A14 (v2.12.1): a block page / captive portal often answers
            // 200 or redirects elsewhere. (1) After the redirects the final
            // host must still belong to the target's site; (2) an unfollowed
            // 3xx (e.g. http→https) counts only if Location stays on the same
            // site; (3) the plain-HTTP control (example.com) must carry its
            // known content.
            val targetHost = try { URL(def.target).host } catch (e: Exception) { "" }
            val finalHost = try { conn.url.host } catch (e: Exception) { targetHost }
            if (!sameSite(targetHost, finalHost)) return ProbeResult(def.id, def.name, def.detail, false, ms, "هدایت به میزبان دیگر ($finalHost) — صفحهٔ مسدودسازی/پورتال مشکوک", def.domestic, def.category, def.informational)
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location") ?: ""
                val locHost = try { URL(URL(def.target), loc).host } catch (e: Exception) { "" }
                if (!sameSite(targetHost, locHost)) return ProbeResult(def.id, def.name, def.detail, false, ms, "کد $code به میزبان دیگر — مشکوک", def.domestic, def.category, def.informational)
            }
            if (def.id == "http" && !body.contains("Example Domain")) return ProbeResult(def.id, def.name, def.detail, false, ms, "پاسخ HTTP محتوای مورد انتظار را ندارد — پورتال/پروکسی مشکوک", def.domestic, def.category, def.informational)
            // v2.9.5 — DoH: an HTTP 200 is NOT a passed DNS test. The JSON
            // answer must parse with Status==0 and a non-empty A Answer.
            if (def.kind == "DoH") {
                val parsed = parseDohJson(body)
                return if (parsed.ok) ProbeResult(def.id, def.name, def.detail, true, ms, "DoH OK • ${parsed.answers.size} پاسخ • ${parsed.answers.firstOrNull() ?: ""}", def.domestic, def.category, def.informational)
                else ProbeResult(def.id, def.name, def.detail, false, ms, "DoH: ${parsed.error}", def.domestic, def.category, def.informational)
            }
            return ProbeResult(def.id, def.name, def.detail, true, ms, when (def.id) { "ipv4" -> "IPv4 OK"; "ipv6" -> "IPv6 OK"; "cf" -> body.lines().firstOrNull { it.startsWith("ip=") } ?: ""; else -> "کد $code" }, def.domestic, def.category, def.informational)
        } catch (e: Exception) {
            // v2.9.5 — classify the failure instead of only naming the
            // exception class: DNS resolve / connect timeout / TLS / TCP.
            val note = when (e) {
                is java.net.UnknownHostException -> "DNS resolve ناموفق"
                is java.net.SocketTimeoutException -> "Timeout اتصال/خواندن"
                is javax.net.ssl.SSLHandshakeException -> "TLS Handshake ناموفق"
                is javax.net.ssl.SSLException -> "TLS ناموفق"
                is java.net.ConnectException -> "TCP Connect ناموفق"
                else -> e.javaClass.simpleName
            }
            ProbeResult(def.id, def.name, def.detail, false, System.currentTimeMillis() - start, note, def.domestic, def.category, def.informational)
        } finally { try { conn?.disconnect() } catch (e: Exception) {} }
    }

    private fun tcpProbe(def: ProbeDef): ProbeResult {
        val start = System.currentTimeMillis()
        return try {
            val parts = def.target.split(":")
            // v2.9: `use` closes the socket on EVERY path — success, connect
            // failure, timeout, or any other exception. The old code called
            // close() only after a successful connect.
            Socket().use { sock ->
                sock.connect(Diagnostics.addr(parts[0], parts[1].toInt()), 5000) // NWA-24: bounded DNS
                ProbeResult(def.id, def.name, def.detail, true, System.currentTimeMillis() - start, "پورت باز", def.domestic, def.category, def.informational)
            }
        } catch (e: Exception) {
            val msg = e.message ?: ""
            val note = if (msg.contains("reset", true)) "TCP Reset مشکوک" else if (msg.contains("refused", true)) "Connection refused" else e.javaClass.simpleName
            ProbeResult(def.id, def.name, def.detail, false, System.currentTimeMillis() - start, note, def.domestic, def.category, def.informational)
        }
    }

    private fun icmpProbe(def: ProbeDef): ProbeResult {
        val start = System.currentTimeMillis()
        return try {
            val once = Diagnostics.pingOnceDetailed(def.target) // NW-A16: per-call result, not the shared flag
            val ms = once.ms
            if (ms != null) ProbeResult(def.id, def.name, def.detail, true, System.currentTimeMillis() - start, "ICMP واقعی (system ping) ${"%.0f".format(java.util.Locale.US, ms)}ms", def.domestic, def.category, def.informational)
            else if (once.binaryMissing) ProbeResult(def.id, def.name, def.detail, false, System.currentTimeMillis() - start, "دستور ping در دسترس نیست — نه قطعی اینترنت", def.domestic, def.category, def.informational)
            else ProbeResult(def.id, def.name, def.detail, false, System.currentTimeMillis() - start, "بدون پاسخ ICMP (مسدود یا قطع)", def.domestic, def.category, def.informational)
        } catch (e: Exception) { ProbeResult(def.id, def.name, def.detail, false, System.currentTimeMillis() - start, e.javaClass.simpleName, def.domestic, def.category, def.informational) }
    }

    private fun dnsProbe(def: ProbeDef): ProbeResult {
        val start = System.currentTimeMillis()
        return try {
            val a = Diagnostics.resolveTimed(def.target, 5000) // NW-A08 (v2.12.1)
            ProbeResult(def.id, def.name, def.detail, true, System.currentTimeMillis() - start, a.hostAddress ?: "", def.domestic, def.category, def.informational)
        } catch (e: Exception) { ProbeResult(def.id, def.name, def.detail, false, System.currentTimeMillis() - start, e.javaClass.simpleName, def.domestic, def.category, def.informational) }
    }

    fun runOne(def: ProbeDef): ProbeResult = when (def.kind) {
        "TCP" -> tcpProbe(def)
        "ICMP" -> icmpProbe(def)
        "DNS" -> dnsProbe(def)
        "DOT" -> { val host = def.target.substringBefore(":"); val t = Diagnostics.dotQuery(host); ProbeResult(def.id, def.name, def.detail, t.ok, t.ms, t.note, def.domestic, def.category, def.informational) }
        // Issue 17: Quad9's JSON API on :5053 is retired (5 May 2025);
        // https://dns.quad9.net/dns-query speaks binary DoH (RFC 8484),
        // not JSON — so it goes through dohBinaryIps, never parseDohJson.
        "DOHBIN" -> { val start = System.currentTimeMillis(); val ips = Diagnostics.dohBinaryIps(def.target, "google.com"); val ms = System.currentTimeMillis() - start; if (ips.isNotEmpty()) ProbeResult(def.id, def.name, def.detail, true, ms, "DoH باینری OK • ${ips.size} پاسخ • ${ips.firstOrNull() ?: ""}", def.domestic, def.category, def.informational) else ProbeResult(def.id, def.name, def.detail, false, ms, "DoH باینری: بدون پاسخ A", def.domestic, def.category, def.informational) }
        "TLS" -> { val t = Diagnostics.tlsTime(def.target); ProbeResult(def.id, def.name, def.detail, t.ok, t.ms, t.note, def.domestic, def.category, def.informational) }
        "UDPDNS" -> { val t = Diagnostics.udpDns(def.target); ProbeResult(def.id, def.name, def.detail, t.ok, t.ms, t.note, def.domestic, def.category, def.informational) }
        else -> httpProbe(def)
    }

    // v2.11.3 (ایراد ۰۷): سقف زمانی هر پروب — از تایم‌اوت‌های همین فایل:
    // HTTP/HTTPS تا ۵ ثانیه connect + ۵ ثانیه read، TCP/DoT/TLS هر کدام
    // ۵ ثانیه، UDP DNS ‏۴ ثانیه، ping تکی ~۳ ثانیه. پس هیچ پروبی
    // به‌تنهایی بیش از ۱۰ ثانیه طول نمی‌کشد (بدترین حالت: HTTP با دو فاز
    // جدا). عدد ۱۰ از همین تایم‌اوت‌ها درآمده، نه حدس.
    private const val PER_PROBE_TIMEOUT_SEC = 10L
    // هزینه‌ی تقریبی هر پروب برای ترتیب اجرا: ارزان‌ها (یک اتصال یا یک
    // بسته) اول می‌روند تا زود تمام شوند و نخ pool را آزاد کنند؛ گران‌ها
    // (TLS + HTTP کامل) آخر می‌آیند تا سهمیه‌ی زمان به کندترین‌ها برسد،
    // نه به صفِ پشت آن‌ها.
    private fun probeCost(def: ProbeDef): Int = when (def.kind) {
        "TCP", "UDPDNS", "DNS", "ICMP" -> 0
        "DOT", "TLS" -> 1
        else -> 2 // HTTPS, HTTP, DoH, DOHBIN
    }
    // ددلاین کل از تعداد پروب و سقف هر پروب حساب می‌شود، نه عدد ثابت:
    // ceil(n / threads) موج × PER_PROBE_TIMEOUT_SEC؛ threads همان ۸ نخ
    // pool پروب در NetExecutor است. اجرای کامل ۴۲ پروب: ۶ موج × ۱۰ ثانیه
    // = ۶۰ ثانیه؛ اجرای سبک ۸ پروب: ۱ موج × ۱۰ = ۱۰ ثانیه.
    private fun totalDeadlineSec(n: Int): Long {
        val threads = 8L
        val waves = (n + threads - 1) / threads
        return waves * PER_PROBE_TIMEOUT_SEC
    }

    // Waits for probe futures until a shared deadline. On timeout or on
    // interruption of the waiting thread (Stop button / onDestroy cancels the
    // calling Future), every still-running probe is cancelled so it cannot
    // keep the shared pool busy for the next cycle. Missing results become
    // honest "تایم‌اوت" entries — never silently dropped.
    // Issue 4: one failed Future must NOT stop waiting for the rest (the
    // old `break` abandoned every probe behind it). Awaited Futures each
    // wait only for the time left until the shared deadline; a probe that
    // was still queued when its turn came is indistinguishable from a
    // network timeout, so it keeps the same "تایم‌اوت" entry as before.
    // The overall deadline still bounds the whole wait.
    // v2.11.3 (ایراد ۰۵): InterruptedException جدا گرفته می‌شود — پرچم
    // interrupt برگردانده می‌شود و انتظار قطع می‌شود؛ TimeoutException
    // (همین پروب از سهمش گذشت) و ExecutionException (تسک خودش نتیجه‌ی
    // خطا را گذاشته) هر کدام رفتار خودشان را دارند و انتظار برای بقیه
    // ادامه پیدا می‌کند. دیگر catch کلی Exception که interrupt را
    // می‌بلعید وجود ندارد.
    private fun awaitProbes(futures: List<Future<*>?>, timeoutSec: Long) {
        val deadline = System.nanoTime() + timeoutSec * 1_000_000_000L
        for (f in futures) {
            val rem = deadline - System.nanoTime()
            if (rem <= 0) break
            try {
                f?.get(rem, TimeUnit.NANOSECONDS)
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                break
            } catch (e: TimeoutException) {
                continue
            } catch (e: ExecutionException) {
                continue
            } catch (e: CancellationException) {
                continue
            }
        }
        // v2.11.3 (ایراد ۰۶) — جاروی visibility: برای Futureهایی که در
        // حلقه‌ی بالا get نشدند (break با اتمام ددلاین یا interrupt، یا
        // Timeout در نوبت خودشان) هنوز هیچ happens-before بین نوشتنِ
        // results[i] در نخ pool و خواندنِ آن در این نخ نیست — پروبی که
        // تمام شده بود ممکن بود «تایم‌اوت» گزارش شود. get با مهلت صفر
        // روی هر Future تمام‌شده همان edge را برقرار می‌کند؛ روی Future
        // ناتمام فوراً TimeoutException می‌دهد و آن را کنسل می‌کنیم.
        // به‌جای ConcurrentHashMap همین روش انتخاب شد: اندیس‌گذاری
        // results از قبل درست است و تنها مشکل visibility بود، و
        // Future.get همان تضمین را می‌دهد — بدون تغییر ساختار داده و
        // بدون هزینه‌ی اضافه.
        for (f in futures) {
            if (f == null) continue
            try {
                f.get(0, TimeUnit.NANOSECONDS)
            } catch (e: TimeoutException) {
                NetExecutor.cancelProbe(f)
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
                NetExecutor.cancelProbe(f)
            } catch (e: ExecutionException) {
                // نتیجه‌ی خطا قبلاً در results ثبت شده است.
            } catch (e: CancellationException) {
                // قبلاً کنسل شده؛ چیزی برای صبر کردن نیست.
            }
        }
    }

    fun runAll(): List<ProbeResult> {
        // NW-004 (v2.11.4): پرچم pingMissing مال اجرای قبلی است — پیش از
        // هر اجرا reset می‌شود تا یک لغو/خطای قبلی پروب‌های ICMP این اجرا
        // را «باینری نیست» گزارش ندهد. همهٔ فراخواننده‌ها (doCheck،
        // lightCheck، MonitorService، Lab، AiCore) از همین‌جا می‌گذرند.
        Diagnostics.resetPingMissing()
        val results = java.util.concurrent.atomic.AtomicReferenceArray<ProbeResult?>(defs.size) // NWA-18: safe publication across pool threads
        // v2.11.2 (issue 4): probes fan out on the dedicated probe pool
        // (NetExecutor, 8 threads) instead of the shared 4-thread pool.
        // The calling thread blocks in awaitProbes while the pool works,
        // but it holds no probe-pool thread while waiting.
        // v2.11.3 (issue 7): ارزان‌ها اول — sortedBy پایدار است، پس ترتیب
        // داخل هر رده همان ترتیب defs می‌ماند؛ اندیس اصلی برای نوشتن در
        // results نگه داشته می‌شود تا خروجی همیشه به ترتیب defs برگردد.
        val ordered = defs.mapIndexed { i, def -> i to def }.sortedBy { probeCost(it.second) }
        val futures = ordered.map { (i, def) ->
            NetExecutor.submitProbe {
                try { results.set(i, runOne(def)) } catch (e: Exception) {
                    results.set(i, ProbeResult(def.id, def.name, def.detail, false, 0, e.javaClass.simpleName, def.domestic, def.category, def.informational))
                }
            }
        }
        awaitProbes(futures, totalDeadlineSec(defs.size))
        return (0 until defs.size).map { i -> results.get(i) ?: ProbeResult(defs[i].id, defs[i].name, defs[i].detail, false, 0, "تایم‌اوت", defs[i].domestic, defs[i].category, defs[i].informational) }
    }

    // Light background check: 8 probes that answer "is the internet up and
    // is international traffic flowing" — ICMP, TCP, DoH, HTTPS intl + domestic,
    // UDP DNS, IPv4, TLS. ~2-3s instead of the full 40+ probe run.
    private val lightIds = listOf("icmp-cf", "tcp-gg", "cfdns", "google", "aparat", "udp-cf", "ipv4", "tls-tg")
    // NWA-07 (v2.12.0): when the user has not enabled the messenger/social
    // category for periodic checks, its probe (tls-tg) is swapped for a
    // neutral CDN probe (cf) — still 8 probes, no messenger traffic.
    fun lightIdsFor(includeSocial: Boolean): List<String> =
        if (includeSocial) lightIds else lightIds.map { if (it == "tls-tg") "cf" else it }
    fun runLight(includeSocial: Boolean = true): List<ProbeResult> {
        // NW-004 (v2.11.4): مثل runAll — reset در ابتدای هر اجرا.
        Diagnostics.resetPingMissing()
        val ids = lightIdsFor(includeSocial)
        val light = defs.filter { it.id in ids }
        val results = java.util.concurrent.atomic.AtomicReferenceArray<ProbeResult?>(light.size) // NWA-18
        // v2.11.3 (issue 7): مثل runAll — ارزان‌ها اول، ددلاین محاسبه‌شده
        // (۸ پروب = ۱ موج × ۱۰ ثانیه = ۱۰ ثانیه، مثل قبل).
        val ordered = light.mapIndexed { i, def -> i to def }.sortedBy { probeCost(it.second) }
        val futures = ordered.map { (i, def) ->
            NetExecutor.submitProbe {
                try { results.set(i, runOne(def)) } catch (e: Exception) {
                    results.set(i, ProbeResult(def.id, def.name, def.detail, false, 0, e.javaClass.simpleName, def.domestic, def.category, def.informational))
                }
            }
        }
        awaitProbes(futures, totalDeadlineSec(light.size))
        return (0 until light.size).map { i -> results.get(i) ?: ProbeResult(light[i].id, light[i].name, light[i].detail, false, 0, "تایم‌اوت", light[i].domestic, light[i].category, light[i].informational) }
    }

    data class Summary(val title: String, val sub: String, val color: String, val intlPct: Int, val domPct: Int, val confidence: Int, val cause: String)

    fun summarize(results: List<ProbeResult>, filtering: String): Summary {
        // Issue 12: percentages, title and confidence are computed ONLY
        // over scored (non-informational) probes. The displayed result
        // list itself is untouched — callers still show every probe.
        val results = scored(results)
        val ok = results.count { it.ok }; val total = results.size
        val intl = results.filter { !it.domestic }; val dom = results.filter { it.domestic }
        val intlPct = if (intl.isEmpty()) 0 else intl.count { it.ok } * 100 / intl.size
        val domPct = if (dom.isEmpty()) 0 else dom.count { it.ok } * 100 / dom.size
        val socialFail = results.filter { it.category == "social" && !it.ok }.size
        val intlOk = results.filter { it.id in listOf("cf", "cfdns", "gdns", "google", "github") }.count { it.ok }
        // confidence: filtering only if multiple independent methods fail while controls pass
        val conf = when {
            domPct >= 80 && intlPct < 40 -> 85
            socialFail >= 2 && intlOk >= 4 -> 80
            filtering.contains("TLS") -> 75
            filtering.contains("DNS") -> 70
            ok == total -> 95
            else -> 50
        }
        val cause = when {
            ok == total -> "همه‌ی تست‌ها موفق؛ اختلالی دیده نشد."
            domPct >= 80 && intlPct < 40 -> "علت احتمالی: قطعی اینترنت بین‌الملل در حالی که شبکه‌ی داخلی فعال است (اینترانت). اعتماد $conf٪."
            socialFail >= 2 && intlOk >= 4 -> "علت احتمالی: فیلترینگ پیام‌رسان‌ها/شبکه‌های اجتماعی؛ اینترنت بین‌المللی عمومی وصل است. اعتماد $conf٪."
            filtering.contains("DNS") -> "علت احتمالی: اختلال DNS — پاسخ DNS معمولی با DoH متفاوت است. اعتماد $conf٪."
            filtering.contains("TLS") -> "علت احتمالی: فیلتر SNI/TLS — اتصال TCP برقرار می‌شود ولی هندشیک TLS شکست می‌خورد. اعتماد $conf٪."
            ok == 0 -> "علت احتمالی: قطعی کامل یا بدون اتصال؛ وای‌فای/داده را چک کن."
            else -> "علت احتمالی: اختلال عمومی اینترنت؛ چند منبع هم‌زمان جواب نمی‌دهند."
        }
        val (title, sub, color) = when {
            ok == total -> Triple("سالم", "همه‌ی منبع‌ها جواب دادند.", "#22C55E")
            domPct >= 80 && intlPct < 40 -> Triple("اینترنت داخلی سالم — بین‌الملل قطع", "شبکه‌ی داخلی فعال است ولی دسترسی جهانی قطع شده.", "#F97316")
            ok * 100 / total >= 70 -> Triple("اختلال خفیف", "$ok از $total منبع جواب دادند.", "#F59E0B")
            ok * 100 / total >= 40 -> Triple("اختلال شدید", "فقط $ok از $total منبع جواب دادند.", "#F97316")
            else -> Triple("قطع یا بدون اتصال", "هیچ/کمتر منبعی جواب داد.", "#EF4444")
        }
        return Summary(title, sub, color, intlPct, domPct, conf, cause)
    }
}
