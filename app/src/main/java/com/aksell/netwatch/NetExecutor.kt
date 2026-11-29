package com.aksell.netwatch

import android.os.Handler
import android.os.Looper
import android.util.Log
import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future

// One managed executor for ALL network and heavy work in the app (v2.6).
// - Fixed small pool (4 threads): no unbounded thread creation and no new
//   Thread per 5-second tick anywhere in the app.
// - Every task runs off the main thread; results come back via runOnMain.
// - Callers keep the returned Future to cancel a running check (Stop button,
//   leaving a screen, starting a new check while one runs).
object NetExecutor {
    // NW-A25 (v2.12.1): ~29 core threads used to live forever. Every pool
    // now lets idle core threads die after 60 s (keep-alive must be > 0
    // before allowCoreThreadTimeOut, so it is set first).
    private fun idle(e: ExecutorService): ExecutorService {
        (e as? java.util.concurrent.ThreadPoolExecutor)?.let { it.setKeepAliveTime(60L, java.util.concurrent.TimeUnit.SECONDS); it.allowCoreThreadTimeOut(true) }
        return e
    }
    private const val TAG = "NetExecutor"
    private val pool: ExecutorService = idle(Executors.newFixedThreadPool(4) { r ->
        Thread(r, "netwatch-net").apply { isDaemon = true }
    })
    // Dedicated single-thread pool for backup/restore file I/O + parsing
    // (v2.9.4, P0-2): a long restore must never starve the 4 network
    // threads or run on the main thread. Serialises restores by construction.
    private val restorePool: ExecutorService = idle(Executors.newFixedThreadPool(1) { r ->
        Thread(r, "netwatch-restore").apply { isDaemon = true }
    })
    // Dedicated probe pool (v2.11.2, issue 4): probe fan-out runs here (8
    // threads), NOT on the shared 4-thread pool. The old code submitted 41
    // probes to the 4-thread pool and blocked the calling thread (itself a
    // pool thread) in awaitProbes, so only ~3 threads were left for 41
    // probes and the tail of the queue timed out spuriously. The caller
    // still blocks in awaitProbes, but it no longer holds a probe-pool
    // thread while doing so, and the pool is wide enough for the fan-out.
    private val probePool: ExecutorService = idle(Executors.newFixedThreadPool(8) { r ->
        Thread(r, "netwatch-probe").apply { isDaemon = true }
    })
    // Dedicated pools (v2.11.4, NW-008): long, user-triggered jobs must
    // never sit on the shared 4-thread pool and starve MonitorService.
    // - labPool (2 threads, LAB only): one LAB section can hold a thread
    //   for up to 720s; it must not eat the network pool. Every LAB entry
    //   point (runSection, RUN ALL and, since v2.11.5 / NW-101, the
    //   per-test rerunSingle) uses submitLab.
    // - benchPool (1 thread, DNS benchmark only): serial by construction,
    //   so two benchmark taps can never run in parallel.
    // - speedPool (3 threads, SpeedTest only): the caller holds 1 thread
    //   while the 2 parallel Range/POST halves hold the other 2, so the
    //   nested get(30s) can never block against the 4-thread pool.
    private val labPool: ExecutorService = idle(Executors.newFixedThreadPool(2) { r ->
        Thread(r, "netwatch-lab").apply { isDaemon = true }
    })
    private val benchPool: ExecutorService = idle(Executors.newFixedThreadPool(1) { r ->
        Thread(r, "netwatch-bench").apply { isDaemon = true }
    })
    private val speedPool: ExecutorService = idle(Executors.newFixedThreadPool(3) { r ->
        Thread(r, "netwatch-speed").apply { isDaemon = true }
    })
    // Dedicated pools (v2.11.5, NW-102): the remaining multi-minute jobs
    // left the shared 4-thread pool, so MonitorService's background check
    // (MonitoringEngine.runCheck -> NetworkEngine.submitSingle -> execute)
    // can no longer queue behind them.
    // - gamingPool (3 threads): Gaming screen stability test (up to 300s),
    //   Bufferbloat measurement, advanced diagnostics, and the
    //   MonitorService gaming-session loop.
    // - loadPool (2 threads): the Bufferbloat download-load loop. Kept
    //   separate from gamingPool so the measuring caller (on gamingPool)
    //   never waits for its own load task to get a thread.
    // - aiPool (1 thread): MonitorService AI analysis round (network +
    //   file build + share). Serial by construction (aiBusy guards it too).
    // - ioPool (1 thread): short synchronous SharedPreferences commits
    //   that must not run on the main thread (LAB result saves).
    private val gamingPool: ExecutorService = idle(Executors.newFixedThreadPool(3) { r ->
        Thread(r, "netwatch-gaming").apply { isDaemon = true }
    })
    private val loadPool: ExecutorService = idle(Executors.newFixedThreadPool(2) { r ->
        Thread(r, "netwatch-load").apply { isDaemon = true }
    })
    private val aiPool: ExecutorService = idle(Executors.newFixedThreadPool(1) { r ->
        Thread(r, "netwatch-ai").apply { isDaemon = true }
    })
    private val ioPool: ExecutorService = idle(Executors.newFixedThreadPool(1) { r ->
        Thread(r, "netwatch-io").apply { isDaemon = true }
    })
    fun submitGaming(task: () -> Unit): Future<*> = gamingPool.submit(wrap(task))
    fun submitLoad(task: () -> Unit): Future<*> = loadPool.submit(wrap(task))
    fun submitAi(task: () -> Unit): Future<*> = aiPool.submit(wrap(task))
    fun submitIo(task: () -> Unit): Future<*> = ioPool.submit(wrap(task))
    fun submitLab(task: () -> Unit): Future<*> = labPool.submit(wrap(task))
    fun submitBench(task: () -> Unit): Future<*> = benchPool.submit(wrap(task))
    fun submitSpeed(task: () -> Unit): Future<*> = speedPool.submit(wrap(task))
    fun <T> submitSpeedCallable(task: () -> T): Future<T> = speedPool.submit(wrapCallable(task))
    fun submitRestore(task: () -> Unit): Future<*> = restorePool.submit(wrap(task))
    // Lazy: creating the main-thread Handler touches Looper.getMainLooper(),
    // which must only happen on a real device. Background-only callers
    // (submit/cancel) never pay for it, and JVM unit tests can use the pool.
    private val mainHandler by lazy { Handler(Looper.getMainLooper()) }

    // Issue 16: a task that throws used to vanish silently inside its
    // Future — the crash handler never saw it. Every task is wrapped so
    // the failure is logged (android.util.Log, NOT Bridge — Bridge would
    // recurse back here) and then rethrown, so the Future still holds it.
    // NWA-27 (v2.12.0): the task boundary catches Throwable (an Error such
    // as NoSuchMethodError used to slip past every `catch (e: Exception)`)
    // and records it in Bridge, because nobody calls get() on most of these
    // Futures and the exception would otherwise vanish. Cancellation
    // (InterruptedException) is not an error and is not recorded.
    private fun report(t: Throwable) {
        Log.e(TAG, "background task failed", t)
        if (t is InterruptedException) return
        try { Bridge.recordThrowable(t) } catch (_: Throwable) { }
    }
    private fun wrap(task: () -> Unit): () -> Unit = {
        try { task() } catch (e: Throwable) { report(e); throw e }
    }
    private fun <T> wrapCallable(task: () -> T): Callable<T> = Callable {
        try { task() } catch (e: Throwable) { report(e); throw e }
    }
    private fun wrapRunnable(r: Runnable): Runnable = Runnable {
        try { r.run() } catch (e: Throwable) { report(e); throw e }
    }

    // NWA-24 (v2.12.0): DNS resolution runs on its own small BOUNDED pool
    // (4 threads, queue 32). A caller waits at most its timeout and moves
    // on; a hung getaddrinfo holds a dns thread, never a probe/net thread.
    // When the pool is saturated the lookup is rejected immediately.
    private val dnsPool = java.util.concurrent.ThreadPoolExecutor(4, 4, 30L, java.util.concurrent.TimeUnit.SECONDS,
        java.util.concurrent.ArrayBlockingQueue<Runnable>(32)) { r -> Thread(r, "netwatch-dns").apply { isDaemon = true } }.apply { allowCoreThreadTimeOut(true) }
    fun <T> submitDns(task: () -> T): Future<T> = dnsPool.submit(Callable { task() })

    fun submit(task: () -> Unit): Future<*> = pool.submit(wrap(task))
    // Execute a pre-built Runnable (e.g. a FutureTask whose identity must be
    // known BEFORE it is submitted — see NetworkEngine.submitSingle). The
    // pool still owns the thread; nothing here creates a new thread.
    fun execute(r: Runnable) { pool.execute(wrapRunnable(r)) }
    fun <T> submitCallable(task: () -> T): Future<T> = pool.submit(wrapCallable(task))
    fun runOnMain(task: () -> Unit) { mainHandler.post(task) }
    fun cancel(f: Future<*>?) { try { f?.cancel(true) } catch (e: Exception) {} }

    // Probe fan-out (issue 4): probes go to the dedicated 8-thread pool.
    // Returns null only if the pool rejected the task (e.g. shut down);
    // callers treat a null/missing result as a "تایم‌اوت" entry.
    fun submitProbe(task: () -> Unit): Future<*>? {
        return try { probePool.submit(wrap(task)) } catch (e: Exception) { Log.e(TAG, "probe submit failed", e); null }
    }
    fun cancelProbe(f: Future<*>?) { try { f?.cancel(true) } catch (e: Exception) {} }
}
