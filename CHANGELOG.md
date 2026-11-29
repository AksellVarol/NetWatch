# Changelog — NetWatch

All notable changes to NetWatch, in release order. Only information that is
verified from the repository or from the fix work itself is listed; anything
unknown is marked «در دسترس نیست» rather than invented.

## v2.12.1 — 2026-11-29 (versionCode 43)

دور رفع ایرادهای گزارش «بررسی کد NetWatch v2.12.0» (۲۵ مورد NW-A01 تا NW-A25: ۳ بالا، ۹ متوسط، ۱۳ کم).
Fix round for the "NetWatch v2.12.0 source code review" (25 items NW-A01–NW-A25: 3 high, 9 medium, 13 low).

وضعیت / Status: ۱۸ رفع شد / fixed، ۴ جزئی / partial (NW-A10، A17، A24، A25)، ۲ به خواست مالک کنار گذاشته شد / skipped by owner's decision (NW-A02، NW-A03 — فقط اندروید ۵ و ۶)، ۱ انجام نشد / not done (NW-A09).
تأیید / Verification: کامپایل واقعی Kotlin 1.9.24 روی android-34 (debug و release-بدون-src/debug: ۰ خطا) و ۷۸ تست JUnit4 روی JVM: OK (۶ تست تازه در V2121Tests). بیلد Gradle، lint و اجرا روی گوشی در دسترس نیست.
Real Kotlin 1.9.24 compile against android-34 (debug and release-only sources: 0 errors) and 78 JUnit4 tests: OK. Gradle build, lint and on-device run: not available.

### بالا / High
- **NW-A01 — رفع شد / fixed:** دیالوگ خروجی دیگر setMessage و setItems را با هم ندارد؛ «باز کردن پوشه» و «اشتراک‌گذاری» دکمه‌های واقعی‌اند (با چند فایل، یک دیالوگ دوم برای انتخاب فایل).
  Export dialog: Open folder / Share are real buttons now (setMessage hid the item list).
- **NW-A02 — کنار گذاشته شد / skipped:** فقط روی اندروید ۵ و ۶ (API 21–23) اثر دارد؛ به تصمیم مالک پروژه رفع نشد. lint ‏NewApi در CI این را خطا می‌گیرد.
  Affects API 21–23 only; skipped by owner's decision. Lint NewApi in CI will flag it.
- **NW-A03 — کنار گذاشته شد / skipped:** الگوی `XXX` فقط روی API 21–23 می‌شکند؛ به تصمیم مالک رفع نشد.
  `XXX` date pattern breaks only on API 21–23; skipped by owner's decision.

### متوسط / Medium
- **NW-A04 — رفع شد / fixed:** crash handler همه‌جا Throwable می‌گیرد، handler قبلی (کشتن پروسه) در finally اجرا می‌شود و برای OutOfMemoryError ضبط کرش رد می‌شود.
  Crash handler catches Throwable, always chains to the previous handler, skips recording on OOM.
- **NW-A05 — رفع شد / fixed:** تنظیمات هنگام خواندن و هنگام Restore محدود می‌شوند (فاصله ۶۰ تا ۳۶۰۰ ثانیه، آستانه ۱ تا ۱۰۰، دور DNS ۱ تا ۲۰، مقصد اختصاصی با isSafeHost)؛ حلقهٔ پایش حداقل ۵ ثانیه تأخیر دارد.
  Settings range-checked on read and on restore; monitor loop delay floor 5 s.
- **NW-A06 — رفع شد / fixed:** اثر انگشت شبکه فقط از مقادیر پایدار (نوع اتصال، VPN، گیت‌وی، DNS، SSID) ساخته می‌شود، نه rssi و سرعت لینک.
  Network-change fingerprint uses stable values only.
- **NW-A07 — رفع شد / fixed:** ACCESS_COARSE_LOCATION اعلام و همراه FINE درخواست می‌شود؛ اگر موقعیت دستگاه خاموش باشد یا فقط «تقریبی» داده شود، پیام صریح نشان داده می‌شود. خواندن SSID از transportInfo انجام نشد.
  COARSE declared and requested with FINE; clear message when location services are off or only approximate was granted.
- **NW-A08 — رفع شد / fixed:** همهٔ resolveهای باقی‌مانده (dnsProbe، systemDnsTime، QUIC، UDP DNS) از Diagnostics.resolveTimed با مهلت ۵ ثانیه می‌گذرند؛ کامنت قدیمی ویجت اصلاح شد.
  All remaining DNS resolutions go through the bounded resolveTimed.
- **NW-A09 — انجام نشد / not done:** ارتقای compileSdk/targetSdk به ۳۵ نیاز به AGP ≥ 8.6، تست edge-to-edge و اجرا روی اندروید ۱۵ دارد و بدون بیلد Gradle قابل‌تأیید نیست. اگر انتشار در Google Play هدف است، باید جدا انجام شود.
  targetSdk 35 needs AGP ≥ 8.6 and an Android 15 test run; not verifiable here.
- **NW-A10 — جزئی / partial:** CI حالا wrapper-validation دارد و push فقط روی main اجرا می‌شود. lint/assemble محلی اجرا نشد و job شبیه‌ساز اضافه نشد. با minSdk 21، lint ‏NewApi به‌خاطر NW-A02 احتمالاً خطا می‌دهد.
  Wrapper validation added, push limited to main; lint/assemble not run; emulator job not added.
- **NW-A11 — رفع شد / fixed:** sanitize حالا شکل‌های JSON و فاصله‌دار رمز/توکن، IPv6 تماماً-عددی (۸ گروه) و IPv4 فقط در بازهٔ ۰ تا ۲۵۵ را می‌گیرد؛ SSID در wifiInfo به شکل `SSID: "…"` نوشته می‌شود تا همیشه حذف شود.
  Sanitizer covers JSON/spaced credentials, all-digit IPv6, valid-range IPv4; SSID always redacted.
- **NW-A12 — رفع شد / fixed:** Gaming.tcpPing و حلقهٔ دانلود بافربلوت با interrupt متوقف می‌شوند و پرچم interrupt برگردانده می‌شود.
  tcpPing and the bufferbloat loop stop on cancel.

### کم / Low
- **NW-A13 — رفع شد / fixed:** api.ipify.org حذف شد؛ IP عمومی ویجت و LAB از Cloudflare trace از طریق Geo.httpGetCapped خوانده می‌شود و در متن حریم خصوصی آمده است.
- **NW-A14 — رفع شد / fixed:** پروب HTTP اگر به میزبان دیگری هدایت شود، 3xx به سایت دیگر بدهد، یا example.com متن «Example Domain» نداشته باشد، مشکوک/ناموفق است.
- **NW-A15 — رفع شد / fixed:** runCmdDetailed همهٔ استریم‌های پروسه را در finally می‌بندد و پروسه را destroy می‌کند.
- **NW-A16 — رفع شد / fixed:** تصمیم fallback به TCP و برچسب «ping در دسترس نیست» از نتیجهٔ همان فراخوانی (binaryMissing) گرفته می‌شود، نه پرچم سراسری.
- **NW-A17 — جزئی / partial:** مقادیر نامعتبر rssi ‏(-127) و linkSpeed ‏(-1) «نامشخص» نمایش داده می‌شوند. بخش API 21/22 به تصمیم مالک کنار گذاشته شد.
- **NW-A18 — رفع شد / fixed:** نوع اتصال در summary با enum ‏NetworkInfo.Kind تشخیص داده می‌شود.
- **NW-A19 — رفع شد / fixed:** تایم‌لاین، لاگ، اسپایک‌ها، blackbox و پایان اختلال تاریخ + ساعت دارند؛ خط‌های قدیمی همچنان خوانده می‌شوند.
- **NW-A20 — رفع شد / fixed:** مصرف داده شامل warm-up و تلاش موازی ناموفق است؛ متن هشدار «معمولاً ~۷۰، حداکثر ~۱۲۰ مگابایت» شد؛ بودجهٔ زمانی هر دو نیمه با هم ۳۰ ثانیه است.
- **NW-A21 — رفع شد / fixed:** مسیر share مرده در AiActivity و کامنت‌های قدیمی حذف شد؛ متن کلیپ‌بورد اول بریده و بعد روی ترد پس‌زمینه بررسی می‌شود؛ برش UTF-8 مشترک (`Bridge.capUtf8`) خطی است و جفت surrogate را نمی‌شکند (AiCore هم از آن استفاده می‌کند).
- **NW-A22 — رفع شد / fixed:** کامنت شمارنده‌های MonitorService اصلاح شد، شاخهٔ تکراری حلقه حذف شد، و خطای داخلی AiGateway کد «internal» و بدون تکرار دارد (فقط IOException «network» است).
- **NW-A23 — رفع شد / fixed:** پاسخ DoT باید کامل برسد، بیت QR داشته باشد و بخش Question آن با پرسش یکی باشد.
- **NW-A24 — جزئی / partial:** ۵ رشتهٔ بی‌استفاده حذف شد، نام کانال‌های اعلان از strings.xml می‌آید (fa/en)، دکمهٔ «⋮» ویجت contentDescription دارد و «›»ها برای TalkBack نادیده گرفته می‌شوند. انتقال متن‌های هاردکد Kotlin انجام نشد.
- **NW-A25 — جزئی / partial:** متن About نسخه و SDK را از PackageInfo/ApplicationInfo می‌خواند؛ کامنت «Shared ping table» سر جایش رفت؛ قلاب‌های تست RestoreStream و History ‏internal شدند؛ همهٔ استخرهای NetExecutor ترد بیکار را بعد از ۶۰ ثانیه آزاد می‌کنند. ساده‌سازی README/CHANGELOG انجام نشد.

## v2.12.0 — 2026-11-29 (versionCode 42)

دور رفع ایرادهای گزارش «NetWatch v2.11.5 — code review & design» (۳۷ مورد NWA-01 تا NWA-37: ۲ بالا، ۱۶ متوسط، ۱۷ کم، ۲ اطلاعاتی) و اعمال بخشی از سیستم طراحی همان گزارش.
Fix round for the "NetWatch v2.11.5 — code review & design" report (37 items NWA-01–NWA-37: 2 high, 16 medium, 17 low, 2 info) plus the parts of its design system listed below.

وضعیت / Status: ۲۷ رفع شد / fixed، ۱۰ جزئی / partial (NWA-04، NWA-10، NWA-11، NWA-16، NWA-20، NWA-23، NWA-25، NWA-26، NWA-28، NWA-30). هیچ موردی کنار گذاشته نشد / nothing was skipped.
تأیید / Verification: کامپایل واقعی Kotlin 1.9.24 روی android-34 (هر دو حالت debug و release-بدون-src/debug: ۰ خطا) و ۷۲ تست JUnit4 روی JVM: OK. بیلد Gradle/APK، lint و اجرا روی گوشی در دسترس نبود (در دسترس نیست).
Real Kotlin 1.9.24 compile against android-34 (debug sources and release-only sources: 0 errors) and 72 JUnit4 tests on the JVM: OK. A Gradle/APK build, lint and an on-device run were not available.

### بالا / High
- **NWA-01 — رفع شد / fixed:** `Process.waitFor(long, TimeUnit)` و `destroyForcibly()` (API 26) با `Diagnostics.waitForCompat` (polling روی `exitValue()`) و `destroy()` جایگزین شد؛ روی اندروید ۵ تا ۷ دیگر NoSuchMethodError رخ نمی‌دهد. lint ‏NewApi در build.gradle.kts خطا است و در CI اجرا می‌شود.
  API-26-only process calls replaced with API-1 polling; lint NewApi fails the build.
- **NWA-02 — رفع شد / fixed:** «اندازه‌گیری نشد» از «۱۰۰٪ loss» جداست. وقتی ICMP هیچ پاسخی نمی‌دهد یا باینری ping نیست، `pingStats` و `Gaming.pingHost` به TCP :443 برمی‌گردند؛ فقط اگر TCP هم شکست بخورد loss واقعی است. `PingStats.method` (ICMP/TCP) در صفحهٔ شبکه برچسب می‌خورد.
  ICMP silence / missing ping binary now falls back to TCP :443 and the method is labelled.

### متوسط / Medium
- **NWA-03 — رفع شد / fixed:** یک تابع مشترک `Geo.cellularGen` (2G/3G/4G/5G با UMTS، HSDPA، HSUPA، EDGE…)؛ بدون مجوز، برچسب صادقانهٔ «داده همراه» بدون حدس نسل.
  One shared cellular mapping; without READ_PHONE_STATE the label is an honest "mobile data".
- **NWA-04 — جزئی / partial:** `onTimeout(startId)` و `onTimeout(startId, fgsType)` پیاده شد (توقف تمیز + اعلان). targetSdk روی ۳۴ ماند، چون ارتقا به ۳۵ بدون بیلد Gradle قابل‌تأیید نیست؛ با targetSdk ۳۴ سقف ۶ ساعتهٔ dataSync اعمال نمی‌شود.
  onTimeout implemented; targetSdk stays 34 (raising it could not be verified without a Gradle build).
- **NWA-05 — رفع شد / fixed:** AiActivity دیگر share target نیست (exported=false، بدون ACTION_SEND). پاسخ با دکمهٔ «چسباندن پاسخ Muse» از کلیپ‌بورد، با پیش‌نمایش و تأیید کاربر، و فقط با request_id دقیق (nonce تصادفی ۳۲ بیتی) پذیرفته می‌شود؛ fallback «جدیدترین round» حذف شد.
  No share target; clipboard paste with confirmation and exact request-id (nonce) match only.
- **NWA-06 — رفع شد / fixed:** ارقام فارسی/عربی پیش از sanitize به ASCII نرمال می‌شوند؛ متن بسته به «تلاش شده … حذف شود (بهترین تلاش — نه تضمین)» تغییر کرد. ترتیب sanitize/parse تغییر نکرد.
  Persian/Arabic digits normalized before redaction; the packet text no longer claims a guarantee.
- **NWA-07 — رفع شد / fixed:** فاصلهٔ پیش‌فرض ۵ دقیقه (گزینه‌ها ۱/۵/۱۵ دقیقه؛ مقدار قبلی کاربر حفظ می‌شود)، backoff تا ×۴ هنگام قطعی کامل، و کلید «پیام‌رسان‌ها در بررسی دوره‌ای» (پیش‌فرض خاموش؛ بررسی دستی همچنان همه را می‌سنجد).
  Default interval 5 min, outage backoff, messenger probes in periodic checks are opt-in.
- **NWA-08 — رفع شد / fixed:** fallback لوکیشن از `http://ip-api.com` به `https://www.cloudflare.com/cdn-cgi/trace` رفت و ip-api.com از network_security_config حذف شد.
  Geo fallback is HTTPS; ip-api.com removed from the cleartext allow-list.
- **NWA-09 — رفع شد / fixed:** آمار ساعتی واقعی: هر ساعت یک سطل `yyyyMMddHH:ok:total` با upsert، تا ۳۰ روز؛ میانگین = مجموع ok / مجموع total. (در SharedPreferences، نه جدول SQLite، تا فرمت پشتیبان عوض نشود.)
  Real per-hour buckets (30 days), stored in prefs to keep the backup format.
- **NWA-10 — جزئی / partial:** بازیابی یک‌باره در `NetWatchApp.onCreate` روی ترد I/O اجرا می‌شود تا اولین `withGate` از UI منتظر آن نماند. قفل سراسری و ذخیرهٔ log/timeline در prefs تغییر نکرد (بازطراحی بزرگ و بدون تست روی دستگاه پرریسک است).
  Recovery moved to app start on the I/O thread; the global gate itself is unchanged.
- **NWA-11 — جزئی / partial:** همهٔ ۱۲۸ فراخوانی `"%…".format(...)` حالا `Locale.US` دارند؛ values-fa تکراری حذف شد؛ رشته‌های جدید در XML (fa + en). انتقال ~۱٬۲۰۰ متن هاردکد Kotlin به strings.xml انجام نشد.
  All 128 format calls use Locale.US; duplicate values-fa removed; moving ~1,200 hard-coded strings is not done.
- **NWA-12 — رفع شد / fixed:** آیکون اعلان وکتور تک‌رنگ `ic_stat_netwatch`؛ آیکون لانچر در mipmap (۵ تراکم) + Adaptive Icon با لایهٔ monochrome (Themed Icon اندروید ۱۳+).
  Monochrome status icon; adaptive + themed launcher icon.
- **NWA-13 — رفع شد / fixed:** وقتی MonitorService روشن است فقط سرویس زمان‌بندی می‌کند و صفحهٔ اصلی فقط شمارش معکوس آن را نشان می‌دهد؛ tick در onPause برداشته و در onResume برمی‌گردد.
  Single scheduler; the UI tick stops in onPause.
- **NWA-14 — رفع شد / fixed:** هر round هوش مصنوعی یک token دارد؛ finally یا لغوِ round قدیمی وضعیت round جدید را پاک نمی‌کند.
  AI rounds carry a token; stale finally/cancel cannot clear a newer round.
- **NWA-15 — رفع شد / fixed:** ویجت با `goAsync()` و `finish()` در finally.
- **NWA-16 — جزئی / partial:** `LabActivity` و `activity_lab.xml` به `src/debug` رفتند (APK release شامل صفحهٔ Lab نیست؛ باز شدن با نام کلاس، دکمه در release پنهان). `Lab.kt` و قلاب‌های تست History/NetworkEngine در main ماندند چون AiCore/Bridge/AnalyticsEngine از آن استفاده می‌کنند.
  LAB screen is debug-only; Lab.kt and test hooks stay in main (used by other code).
- **NWA-17 — رفع شد / fixed:** pingStats پیش‌فرض ۱۰ بسته (پینگ gateway ۳، پینگ دوم ۴)؛ برچسب اعتماد (کم/متوسط/زیاد) بر اساس تعداد نمونه کنار نتیجه.
  10 samples by default and a confidence label.
- **NWA-18 — رفع شد / fixed:** نتایج پروب در `AtomicReferenceArray`؛ خروجی پروسه در `StringBuffer`.

### کم و اطلاعاتی / Low & info
- **NWA-19 — رفع شد / fixed:** تست QUIC یک بستهٔ long-header با نسخهٔ رزرو ‎0x1a2a3a4a‎ و طول ۱۲۰۰ بایت می‌فرستد تا سرور Version Negotiation بدهد.
- **NWA-20 — جزئی / partial:** پیام MTU حالا ۱۴۲۸ بایت (payload ۱۴۰۰ + هدر ۲۸) را می‌گوید و traceroute «ردیابی مسیر (۴ hop، IPv4؛ RTT با ping جداگانه)» نام گرفت. پیاده‌سازی با سوکت ICMP واقعی انجام نشد.
- **NWA-21 — رفع شد / fixed:** یک تعریف jitter همه‌جا (`Diagnostics.rfc3550Jitter`)؛ mdev دیگر در امتیاز نیست.
- **NWA-22 — رفع شد / fixed:** اسپایک = بیشتر از max(150ms، ۲× میانهٔ ۲۰ نمونهٔ قبلی).
- **NWA-23 — جزئی / partial:** پیش از تست سرعت، روی شبکهٔ حجمی یا Data Saver هشدار صریح داده می‌شود. روش اندازه‌گیری (Range، سقف ۵۰MB) تغییر نکرد.
- **NWA-24 — رفع شد / fixed:** resolve DNS در tcp/tls/پروب TCP با timeout روی استخر جدا و محدود (`netwatch-dns`، ۴ ترد، صف ۳۲).
- **NWA-25 — جزئی / partial:** gaming_sessions/gaming_samples با همان نگهداری ۳۰ روزه هرس می‌شوند؛ DB با نسخهٔ جدیدتر پیش از downgrade به `.bak` منتقل می‌شود. WAL روشن نشد چون مسیر Restore به rename فایل‌ها و sidecarها وابسته است و بدون تست روی دستگاه پرریسک است.
- **NWA-26 — جزئی / partial:** `Geo.readCapped` مشترک و `httpGetCapped` اضافه شد؛ تقسیم History و حذف همهٔ کدهای تکراری انجام نشد.
- **NWA-27 — رفع شد / fixed:** مرز تسک‌های NetExecutor حالا Throwable را می‌گیرد و در Bridge ثبت می‌کند (`Bridge.recordThrowable`).
- **NWA-28 — جزئی / partial:** توکن‌های رنگ، تم روشن/تیره/سیستم، حداقل ۱۲sp و ناوبری ۴ تب (بخش طراحی پایین). Fragment/Navigation و Activity Result API انجام نشد.
- **NWA-29 — رفع شد / fixed:** `distributionSha256Sum` (‎544c35d6…961d‎، از services.gradle.org)، `android.useAndroidX=false`، workflow ‏GitHub Actions ‏(lint، تست، assemble)، User-Agent ‏NetWatch/2.12، README به‌روز. امضای release همچنان در دسترس نیست (بدون secret).
- **NWA-30 — جزئی / partial:** پیام خطای خروجی عمومی شد (بدون e.message)، `FLAG_GRANT_PREFIX_URI_PERMISSION` حذف شد، فایل‌های AI بعد از ۲۴ ساعت (نه ۷ روز) پاک می‌شوند. ACTION_CREATE_DOCUMENT و رمزگذاری بکاپ انجام نشد.
- **NWA-31 — رفع شد / fixed:** SSID بدون کوتیشن، باندهای ۲.۴/۵/۶ گیگاهرتز بدون هم‌پوشانی، حذف fallback بر اساس وضعیت SIM، فیلتر fe80::.
- **NWA-32 — رفع شد / fixed:** هشدار با hysteresis (دو بررسی پیاپی؛ بازگشت از آستانه+۱۰)؛ کانال اعلان یک‌بار ساخته می‌شود.
- **NWA-33 — رفع شد / fixed:** پروب جدید `cfdns-ip` (DoH مستقیم به 1.1.1.1) کنار پروب با نام دامنه، تا «DNS مسدود» از «DoH مسدود» جدا شود (پروب‌ها: ۴۱ → ۴۲). شمردن 3xx به‌عنوان موفق تغییر نکرد.
- **NWA-34 — رفع شد / fixed:** Geo همیشه disconnect و کد پاسخ را بررسی می‌کند.
- **NWA-35 — رفع شد / fixed:** NAT و Reordering برچسب «به‌زودی» دارند؛ «مقصد دلخواه…» با ورودی آزاد و اعتبارسنجی.
- **NWA-36 — رفع شد / fixed:** `Diagnostics.isSafeHost` پیش از هر ping؛ hostی که با «-» شروع شود رد می‌شود.
- **NWA-37 — رفع شد / fixed:** شناسهٔ DNS از SecureRandom در کل بازهٔ 0..0xFFFF؛ `DatagramSocket.connect` فقط پاسخ مبدأ درست را می‌پذیرد.

### طراحی / Design
- توکن‌های رنگ طراحی (تیره در `values/`، روشن در `values-notnight/`) با نام‌های قدیمی به‌عنوان alias؛ ۱۹۷ رنگ هاردکد layout/drawable به توکن تبدیل شد؛ رنگ‌های کد از `Ui.color` (نگاشت روشن).
- تم `Theme.NetWatch` و تنظیم «ظاهر»: تیره (پیش‌فرض) / روشن / سیستم (`ThemeMode.wrap` در همهٔ Activityها، API 21+ بدون AndroidX).
- ناوبری پایین ۴ تب: وضعیت / ابزارها / تاریخچه / تنظیمات؛ تب ابزارها: تشخیص شبکه، دستیار هوشمند، گیمینگ.
- حداقل اندازهٔ متن ۱۲sp در صفحه‌ها (ویجت تغییر نکرد).
- آنچه انجام نشد: بازطراحی کامل صفحهٔ اصلی (Health Ring، Metric Tile، Probe Group Chip)، فونت Vazirmatn، Consent Sheet، و ظاهر ویجت.
  Design tokens, light/dark/system theme, 4-tab navigation and 12sp minimum are in; the full Home redesign, Vazirmatn font, consent sheet and widget restyle are not.

## v2.11.5 — 2026-11-29 (versionCode 41)

Fix round for NW-101–NW-108 from the v2.11.4 review
(`AUDIT-NetWatch-v2.11.4.md`, 2026-11-28; 2 serious, 3 medium, 3 low/info).
Status: 7 رفع شد (NW-101، NW-102، NW-103، NW-104، NW-105، NW-106، NW-107)؛
NW-108 جزئی (کامپایل واقعی Kotlin + اجرای ۵۸ تست JVM انجام شد؛ بیلد کامل
Gradle/APK و تست روی گوشی نه). With NW-101 + NW-102 + NW-107, the partial
items NW-008 and NW-009 from the v2.11.3 review are now closed too.

- **Build fix (found by a real compile, not in the audit) — رفع شد:**
  v2.11.4 did **not** compile. `MainActivity` used
  `Diagnostics.Timed(...)` in 8 places, but `Timed` is a top-level class
  in `Diagnostics.kt` (not nested in the `Diagnostics` object) → now
  `Timed(...)`. `Bridge.persistEvent`: the `try` is the value of
  `synchronized(fileLock) { }` and ended on an `if` without `else`
  ("'if' must have both main and 'else' branches") → ends on `Unit`.
- **Test compile fix — رفع شد:** `LabPureTests.gamingScore_bad` smart-cast
  `sc2.total` (a property from the main compilation) → local `val total`.
- **NW-101 (p1) — رفع شد:** `LabActivity.rerunSingle` now runs on
  `NetExecutor.submitLab` (not the shared pool), its Future is added to
  `sectionFutures` (so `onDestroy` cancels it), its `runOnMain` returns early
  when `isFinishing || isDestroyed`, and `Lab.save` / `Lab.saveRun` (two
  synchronous `commit()`s) run on a new single-thread `ioPool`, not on the UI
  thread. The same move off the main thread was applied to `runSection`
  (commits now happen on the LAB thread before posting to main; `showResults`
  no longer saves) and to the end of RUN ALL (snapshot on main → commit on
  `ioPool` → toast on main).
- **NW-102 (p1) — رفع شد:** new dedicated pools in `NetExecutor`:
  `gamingPool` (3) for the Gaming stability test (≤300 s), Bufferbloat and
  advanced diagnostics in `GamingActivity`, and the `MonitorService`
  gaming-session loop; `loadPool` (2) for the Bufferbloat download-load loop
  in `Gaming.bufferbloat` (separate so the measuring caller never waits on
  its own load task); `aiPool` (1) for the `MonitorService` AI round. The
  shared 4-thread pool now carries only short jobs, so the background check
  (`MonitoringEngine.runCheck` → `NetworkEngine.submitSingle` →
  `NetExecutor.execute`) can no longer queue behind them.
- **NW-103 (p2) — رفع شد:** `Quality.multiHost(shouldStop)`,
  `Diagnostics.mtuTest(host, shouldStop)` and
  `Diagnostics.traceroute(host, shouldStop)` (+ `NetworkEngine` wrappers)
  take an optional stop check; the full check passes `::budgetExpired`.
  multiHost checks before each host and between its ICMP/TCP/DNS steps,
  mtuTest before each probe pair, traceroute before each hop, so overshoot
  past the 90 s budget is one in-flight step (≤ ~8 s) instead of up to
  ~75 s. A stopped multiHost returns only finished hosts with an explicit
  «ناتمام» verdict, and the dashboard line shows «بررسی‌نشده n/5». Other
  callers (LAB, Gaming) keep the old behaviour (default `null`).
- **NW-104 (doc) — رفع شد:** the v2.11.4 CHANGELOG entry and the README
  wrapper note now give the history as the repository shows it: the
  original v2.11.3 zip had no jar; it was added by a later re-upload of
  the same v2.11.3 zip (commit c5f1962) whose README/CHANGELOG were not
  updated; v2.11.4 is the first release whose files and docs agree. (The
  review's «added in v2.11.4» was based on the original v2.11.3 zip; the
  old «already fixed in v2.11.3, no change needed» was also inaccurate.)
- **NW-105 (low/privacy) — رفع شد:** the `ipv4` probe (in the light
  ~30 s cycle, no consent check) now targets
  `https://1.1.1.1/cdn-cgi/trace` (Cloudflare IP literal, forces IPv4)
  instead of the IP-lookup service `api.ipify.org`, and reports
  «IPv4 OK» instead of the public IP. `api.ipify.org` is now only called
  behind `Geo.isConsentGiven` (LabActivity, WidgetStats), so the v2.11.4
  claim about it is true. Light check stays at 8 probes.
- **NW-106 (low) — رفع شد:** stale TODO comment in `NetExecutor`
  («LabActivity … still calls submit()») replaced; all LAB entry points
  use `submitLab`.
- **NW-107 (p2) — رفع شد:** `runGroup` and `runTimed` catch
  `InterruptedException` separately: cancel the inner future, restore the
  interrupt flag, rethrow. `runSectionAll` and RUN ALL check the interrupt
  flag between groups/sections, and RUN ALL's per-section crash guard
  rethrows `InterruptedException` instead of recording it as a crash. So
  `onDestroy` now stops the whole run (no next group/section starts); what
  finished is still saved, and a cancelled RUN ALL says «لغو شد». The Unit
  Tests LAB-row cleanup moved into `finally` so it also runs on cancel.
- **NW-108 (info) — جزئی:** verified in this environment (Linux arm64):
  all 39 main Kotlin files compile with **kotlinc 1.9.24**
  (`-jvm-target 1.8`) against **android-34 `android.jar`** with an `R`
  class generated from `res/` — 0 errors (this is what found the two
  build errors above); the 2 test files compile, and all **58 JUnit4
  tests pass** (JUnitCore, JDK 17). **Not run:** the real Gradle/AGP build
  (`assembleDebug` / `assembleRelease`: aapt2 resource linking, manifest
  merge, R8; AGP's aapt2 could not run on this arm64 environment) and no on-device LAB
  run. Run `./gradlew :app:assembleDebug testDebugUnitTest` in Android
  Studio before releasing an APK.
- **Version bump:** `app/build.gradle.kts` only — versionCode 40 → 41,
  versionName 2.11.4 → 2.11.5.

## v2.11.4 — 2026-11-28 (versionCode 40)

Fix round for the 16 issues NW-001–NW-016 from the v2.11.3 review
(`AUDIT-NetWatch-v2.11.3.md`, 2026-11-28; 2 critical, 7 serious,
7 medium). Status: 14 رفع شد، 2 جزئی (NW-009، NW-012)؛ NW-002 رفع شد (متن اصلاح‌شده در v2.11.5 — NW-104).

> **Correction (v2.11.5, NW-104):** the original text of this entry said
> NW-002 had already been fixed in the v2.11.3 rebuild and that "no change
> was needed". The accurate history, checked against the repository: the
> first `NetWatch-source-v2.11.3.zip` (commit e5670d2) had no
> `gradle-wrapper.jar`, and its README/CHANGELOG said so. The jar was added
> by re-uploading the same v2.11.3 zip (commit c5f1962, «add gradle
> wrapper», 2026-11-28) without updating that zip's README/CHANGELOG, which
> still say the jar is missing. v2.11.4 is the first release whose files
> and documentation agree that the jar is included.

- **NW-001 (p0, build) — رفع شد:** `package="com.aksell.netwatch"`,
  `<uses-sdk …/>`, `android:versionCode` and `android:versionName`
  removed from `app/src/main/AndroidManifest.xml` (only
  `xmlns:android` remains on the `<manifest>` tag). Namespace
  (`com.aksell.netwatch`), compileSdk 34, minSdk 21, targetSdk 34 and
  the version live only in `app/build.gradle.kts` (verified correct
  there before the edit).
- **NW-002 (p0, build) — رفع شد:**
  `gradle/wrapper/gradle-wrapper.jar` (official Gradle 8.7,
  tag v8.7.0) is included next to `gradlew` / `gradlew.bat`;
  verified intact with `unzip -t` (no errors). History: see the
  correction note at the top of this entry.
- **NW-003 (p1, privacy) — رفع شد:** `Geo.fetch(ctx: Context?)`
  became `Geo.fetch(ctx: Context)` (no-arg overload removed);
  `Quality.detectChange(ctx)` and `GamingActivity` use `Geo.fetch(ctx)`
  and show «—» when `geo.ok == false`; the single real `api.ipify.org`
  call in `LabActivity.fetchPublicIp()` is gated on
  `Geo.isConsentGiven(this)` (the audit's second cited line was a
  descriptive string, not a call).
- **NW-004 (p1, concurrency) — رفع شد:** `runCmdDetailed` now
  separates `InterruptedException` (restores the flag, destroys the
  process, returns cancel/timeout not startFailed); only an
  `IOException` containing «Cannot run program» means startFailed;
  `resetPingMissing()` runs at the start of `runAll()`/`runLight()`.
- **NW-005 (p1, ANR) — رفع شد:** `NetWatchWidget.refreshAll`
  moved off `runOnMain` to `NetExecutor.submit` (also widget
  `onUpdate`); `paintDashboard` now takes precomputed `graphPoints`
  and `connInfo`; widget uses new `History.lastSample()` (`LIMIT 1`)
  instead of `samplesFull()`; `onCreate`/`refreshHistory` reads moved
  to a background thread.
- **NW-006 (p1, battery/docs) — رفع شد:** `onCreate` now calls
  `lightCheck()` only; the full check runs only from the «بررسی»
  button. The About text already described this behaviour, so it
  needed no change.
- **NW-007 (p1, responsiveness) — رفع شد:** a 90-second overall
  deadline (`System.nanoTime()`) for `doCheck`, checked at stage
  boundaries; later stages are skipped with «در دسترس نیست — بودجه
  زمان»; `traceroute` reduced from 8 to 4 hops.
- **NW-008 (p1, resources) — رفع شد:** dedicated pools
  `labPool` (2 threads), `benchPool` (1 thread) and `speedPool`
  (3 threads); DNS benchmark capped at 20 rounds with
  `shouldStop` and tap-again-to-cancel; SpeedTest runs entirely
  on `speedPool`.
- **NW-009 (p1, tests/architecture) — جزئی:** `isFinishing ||
  isDestroyed` guard added in `runSection`'s `runOnMain`;
  `sectionFutures` are cancelled in `onDestroy`; `runSection`/RUN ALL
  moved to `labPool`. Full cancellation is not achieved
  (`runGroup`/`runTimed` swallow `InterruptedException`) and moving
  Lab to `src/debug` is impossible without breaking the release
  build (MainActivity, AiCore, Bridge reference it directly).
- **NW-010 (p2, UI honesty) — رفع شد:** the dialog now says
  «تا حدود ۷۰ مگابایت (۵۰ دانلود + ۲۰ آپلود + ~۱ warmup)».
  A «fast (10MB)» option was deliberately not added.
- **NW-011 (p2, minSdk) — رفع شد:** pre-API-23 branches with
  `@Suppress("DEPRECATION") cm.activeNetworkInfo` added in
  `Geo.kt` (connectionType, vpnOn, connectionInfo); minSdk stays 21.
- **NW-012 (p2, storage) — جزئی:** the write-side claim was
  **not confirmed** — caps already existed (`addLog` take(200),
  timeline 100 lines, blackbox 20 lines, hourly takeLast(96));
  no new cap was added. The Main-thread reads were fixed as
  part of NW-005.
- **NW-013 (p2, dead config) — رفع شد:** `res/xml/file_paths.xml`
  deleted; the `ExportFileProvider` comment now says the paths
  are hard-coded in `fileFor()`.
- **NW-014 (p2, dead config) — رفع شد:** the ineffective ProGuard
  rule `-keepclassmembers class com.aksell.netwatch.* { public void
  *(android.view.View); }` was removed from `app/proguard-rules.pro`
  (replaced by a NOTE explaining why). Verified first: no
  `android:onClick` exists in any of the 6 layouts — all clicks are
  set in Kotlin — so the rule, which only serves XML `onClick`
  handlers, was dead.
- **NW-015 (p2, sharing/permission) — رفع شد:** `ClipData.newUri`
  + `FLAG_GRANT_READ_URI_PERMISSION |
  FLAG_GRANT_PREFIX_URI_PERMISSION` in `ExportHelper`,
  `BridgeActivity` (both shares) and `AiActivity`.
- **NW-016 (p2, stability) — رفع شد:** the same
  `while (total < 8192)` loop as `Diagnostics.dohIps` /
  `Probes.httpProbe` copied into `Geo.fetchIpApi` and
  `Geo.fetchIpapiCo` (8,192-character cap).
- **Version bump:** `app/build.gradle.kts` only — versionCode 39 → 40,
  versionName 2.11.3 → 2.11.4. The Manifest no longer carries any
  version attributes (see NW-001).
- **Not verified in this environment:** no full Gradle compile was run
  (no Gradle/JDK/Android SDK in this environment) — build in Android
  Studio before releasing an APK (`./gradlew :app:assembleDebug`
  and `./gradlew testDebugUnitTest`) and run the in-app LAB tests.

## v2.11.3 — 2026-11-28 (versionCode 39)

Fix round for the 22-issue v2.11.2 audit (3 critical, 9 serious,
10 medium). All 22 were verified against the real code; 21 fixed,
1 partial (03 — LAB stays in the release binary, see below).

- **Build system (01, p0):** the archive now contains a complete
  Gradle project — `settings.gradle.kts`, root `build.gradle.kts`
  (AGP 8.5.2, Kotlin 1.9.24), `app/build.gradle.kts` (namespace
  `com.aksell.netwatch`, compileSdk 34, minSdk 21, targetSdk 34,
  versionCode 39, versionName 2.11.3), `gradle.properties`,
  `gradle/wrapper/gradle-wrapper.properties` (Gradle 8.7),
  `app/proguard-rules.pro` (minimal R8 keep rules) and a minimal
  `.gitignore`. Zero third-party runtime dependencies, as before;
  test-only JUnit 4.13.2 for `src/test`.
  `gradle/wrapper/gradle-wrapper.jar` is **not** included: it must be
  generated once with `gradle wrapper --gradle-version 8.7` or by opening
  the project in Android Studio.
- **RTL (02, p0):** `android:supportsRtl="true"` in the Manifest;
  the manual `layoutDirection="rtl"` on sectionHome was removed.
- **LAB tests (03, p0) — partial:** 58 pure JVM unit tests added in
  `app/src/test` (LabPureTests 47, LabProbesRestoreTests 11).
  `LabActivity` stays in `src/main`: `MainActivity` calls it directly
  and the Manifest registers it, so moving it to `src/debug` would
  break the release build. `Lab.kt` also stays: its APIs are used by
  the production code (AnalyticsEngine, Bridge, AiCore).
- **Hourly percent (04, p1):** `addHourly` denominator is now
  `scored.size`, not `results.size`.
- **Probe waiting (05–07, p1):** `InterruptedException` restores the
  interrupt flag and breaks; Timeout/Execution/Cancellation are
  separated; a zero-timeout sweep over remaining futures fixes the
  visibility race; the deadline is now `ceil(n/8) × 10s` with
  cheapest probes first (full run 60s, light run 10s).
- **Monotonic clock (08, p1):** gaming end and Live freshness use
  `SystemClock.elapsedRealtime()`; wall-clock stays only for
  calendar history dates.
- **Notifications (09, p1):** separate IDs — monitor 1, alert 2,
  AI 3, gaming 4 (new); gaming notification is cancelled when a
  session ends.
- **Location permission (10, p1):** no longer requested
  unconditionally at startup; only on demand from the network-details
  view, with an explicit explanation dialog. Kept in the Manifest:
  SSID really is read via `WifiManager` and is unavailable without it.
- **Geo consent (11, p1):** public-IP fetch in WidgetStats is now
  gated on `Geo.isConsentGiven`; without consent no request is made
  and cached values are cleared.
- **AI share spoofing (12, p1):** 32KB cap on shared text, sender
  recorded, replies accepted only while a Pending round exists;
  `exported=true` kept on purpose — the Muse share flow needs it.
- **Strings & i18n (13, 15, p2):** `res/values/strings.xml` created
  (255 keys, mirrored in `values-fa` and `values-en`); layout texts
  moved to `@string`; English labels (Ping, Packet Loss, Download,
  Upload, Live, Connected, …) are now Persian; widget language follows
  `Locale.getDefault()`.
- **Accessibility (14, p2):** all 51 ImageViews now have a
  `contentDescription` (47) or `importantForAccessibility="no"` (4
  decorative widget items); was 4/51.
- **Empty catches (16, p2):** empty catches in the swept files went
  from 47 to 0 (21 now log, 26 kept empty with a reason comment);
  `lightCheck` failures are now logged via `History.addLog`.
- **CSV export (17, p2):** numbers with `Locale.US`, UTF-8 BOM
  prefix, quoted text fields.
- **DoH parsing (18, p2):** `parseDohJson` now uses `org.json`;
  the regex parser remains only as fallback (JVM test stubs).
- **Non-null assertions (19, p2):** both flagged `!!` removed
  (`History.kt:812`, `BridgeActivity.kt:262`).
- **Widget size (20, p2):** compact 4×3 widget — `minHeight` 780dp
  → 220dp, `targetCellHeight` 12 → 3; tall layout stays available
  via resize.
- **Docs (21, p2):** `README.md` and this `CHANGELOG.md` added at
  the archive root (build instructions, project structure, version table).
- **Backup errors (22, p2):** `History.backupToUriReason` returns the
  exact Persian reason (disk full / not writable / permission
  revoked); the backup Toast in MainActivity shows it.
- **Version bump:** `AndroidManifest.xml` versionCode 38 → 39,
  versionName 2.11.2 → 2.11.3.
- **Not verified in this environment:** no full Gradle compile was run
  (no Gradle/JDK in this environment) — build in Android Studio before
  releasing an APK and run the in-app LAB tests.

## v2.11.2 — 2026-11-28 (versionCode 38)

Fix round for 26 audited issues (v2.11.1 → v2.11.2; source commit
27 Nov 2026). Source zip: 456,866 bytes, 108 files. APK / SHA-256:
در دسترس نیست.

- Cleartext traffic limited to three domains (`ip-api.com`,
  `example.com`, `connectivitycheck.gstatic.com`) via
  `network_security_config.xml`; Geo tries HTTPS `ipapi.co` first.
- Runtime permission requests added (notifications on Android 13+,
  storage on API ≤ 28, location for SSID).
- AI Share no longer fails the whole round when writing to Downloads
  fails (falls back to text-only share); old AI files older than 7 days
  are cleaned up.
- Separate 8-thread probe pool (no more thread starvation); probe
  timeout handling fixed.
- Restore now preserves the AI tables (`ai_analyses`, `ai_chats`).
- AI reply routing fixed (no attaching to the wrong round; stale
  Pending rounds expire after 24 h); share Intent is processed once.
- `onDestroy` no longer cancels the service background check.
- API 26/23 calls guarded by `SDK_INT` branches (minSdk stays 21).
- `TelephonyManager.networkType` wrapped against `SecurityException`;
  no `READ_PHONE_STATE` permission added.
- Ping loss/jitter/burst recomputed from `icmp_seq` (not from printed
  text); informational probes excluded from the health percentage.
- Bufferbloat download loop, service `startForeground` ordering,
  reconnect threshold, separate AI notification ID, DB migration to
  version 4 with `onDowngrade`, Bridge persist throttling, binary
  Quad9 DoH (RFC 8484), TLS hostname verification, VPN-aware gateway
  classification, balanced-JSON reply parsing, `allowBackup=false`,
  Geo JSON parsing + user consent, SpeedTest timing fixes, dead code
  removed (AiGateway caps, 9 `selfTests()` functions), `clearAll`
  no longer wipes settings.
- One UI spelling fix («تاریخه» → «تاریخچه»); no other Persian UI
  strings changed.

## v2.11.1 (versionCode 37)

Last repo source before the v2.11.2 fix round (commit 27 Nov 2026).
No changelog details available for this version. APK / SHA-256:
در دسترس نیست.

## v2.9.9

Session-based background gaming monitoring (gaming session loop moved
to `MonitorService`). Details from code comments only. APK / SHA-256:
در دسترس نیست.

## v2.9.8

Restore path: sidecar reconcile / fresh recovery for restore
(`History.kt`). Details from code comments only. APK / SHA-256:
در دسترس نیست.

## v2.9.7

Chart time-axis labels with second resolution; packet-loss strip
(`ChartData.kt`, `GraphView.kt`). Details from code comments only.
APK / SHA-256: در دسترس نیست.
