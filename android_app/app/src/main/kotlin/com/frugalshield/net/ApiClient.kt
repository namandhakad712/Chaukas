// ============================================================
// CHAUKAS · NET — the ONE transport every cloud call shares
// v2.2.0 API-handling architecture (the "system" layer):
//   · ONE entry: post(cfg, path, body, readTimeout) — https-only law
//     enforced centrally (public http:// is refused, LAN opt-in kept)
//   · CONNECTIVITY AWARE: no call is even attempted when the radio
//     is down (ConnectivityManager) — fail-fast instead of 20s timeout
//   · BACKOFF LEDGER: 429 Retry-After + 5xx get a shared exponential
//     backoff window per (host) — the whole app cools down together
//   · DISK VERDICT CACHE: SHA-1(text) keyed, 24h TTL, 256 entries,
//     redaction happens BEFORE the key is computed (privacy first)
//   · COUNTERS: every attempt/success/cache-hit lands in the honest
//     counters the Debug bench renders (stat_net_* keys)
// Fail-safe law: ANY failure → null → caller falls back on-device.
// ============================================================
package com.frugalshield.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

object ApiClient {

    private const val TAG = "ApiClient"
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val MAX_RESPONSE_BYTES = 1 shl 20
    private const val CACHE_DIR = "net_cache"
    private const val CACHE_TTL_MS = 24L * 3600 * 1000
    private const val CACHE_MAX_FILES = 256

    // ── shared backoff ledger (per host) ──
    private val backoffUntil = HashMap<String, Long>()
    private val backoffLock = Any()

    fun hostBackedOff(baseUrl: String): Boolean = synchronized(backoffLock) {
        (backoffUntil[host(baseUrl)] ?: 0L) > System.currentTimeMillis()
    }

    fun resetBackoff(baseUrl: String) = synchronized(backoffLock) { backoffUntil.remove(host(baseUrl)) }

    /** Cache read WITHOUT spending the rate budget (HybridRouter pre-gate). */
    fun peek(context: Context?, cacheKey: String): JSONObject? = cacheGet(context, cacheKey)

    /**
     * QA re-audit P2-20: the private-host law moves INTO the one transport.
     * https is always fine; plaintext http only for loopback/RFC1918 hosts
     * AND with the explicit opt-in — a public http:// endpoint would ship
     * the API key in cleartext.
     */
    private fun transportLawful(url: URL, allowInsecure: Boolean): Boolean {
        if (url.protocol.equals("https", true)) return true
        if (!allowInsecure) return false
        val h = url.host ?: return false
        return h == "localhost" || h == "127.0.0.1" || h == "::1" || h.endsWith(".local") ||
            h.startsWith("10.") || h.startsWith("192.168.") ||
            Regex("^172\\.(1[6-9]|2\\d|3[01])\\.").containsMatchIn(h)
    }

    private fun host(baseUrl: String): String = runCatching { URL(baseUrl).host }.getOrDefault(baseUrl)

    // ── connectivity awareness ──
    fun isOnline(context: Context?): Boolean {
        context ?: return true // caller without context (tests) → attempt anyway
        return runCatching {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
            val caps = cm.getNetworkCapabilities(cm.activeNetwork) ?: return false
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        }.getOrDefault(false)
    }

    // ── the ONE POST every cloud feature uses ──
    fun post(
        context: Context?,
        config: com.frugalshield.online.AiEndpointConfig,
        path: String,
        body: JSONObject,
        readTimeoutMs: Int,
        cacheKey: String? = null, // set → 24h disk cache on success
    ): JSONObject? {
        if (!isOnline(context)) {
            Log.d(TAG, "radio down — $path skipped (fail-fast)")
            context?.let { com.frugalshield.online.KeyStoreHelper.bumpCounter(it, "stat_net_offline") }
            return null
        }
        val host = host(config.baseUrl)
        synchronized(backoffLock) {
            val until = backoffUntil[host] ?: 0L
            if (until > System.currentTimeMillis()) {
                Log.d(TAG, "backoff window — $path skipped (${(until - System.currentTimeMillis()) / 1000}s)")
                return null
            }
        }
        // disk cache (verdict-level; redacted text goes into the key)
        if (cacheKey != null) {
            cacheGet(context, cacheKey)?.let {
                context?.let { c -> com.frugalshield.online.KeyStoreHelper.bumpCounter(c, "stat_net_cache_hit") }
                return it
            }
        }
        context?.let { com.frugalshield.online.KeyStoreHelper.bumpCounter(it, "stat_net_attempt") }

        var conn: HttpURLConnection? = null
        return try {
            val url = URL(config.baseUrl.trimEnd('/') + path)
            if (!transportLawful(url, config.allowInsecure)) {
                Log.w(TAG, "endpoint rejected by transport law (https-only public)")
                return null
            }
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = readTimeoutMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer ${config.apiKey}")
            }
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            when (conn.responseCode) {
                200, 201 -> {
                    resetBackoff(config.baseUrl)
                    val raw = conn.inputStream.use { it.readNBytes(MAX_RESPONSE_BYTES).decodeToString() }
                    val json = JSONObject(raw)
                    if (cacheKey != null) cachePut(context, cacheKey, json)
                    context?.let { com.frugalshield.online.KeyStoreHelper.bumpCounter(it, "stat_net_ok") }
                    json
                }
                429 -> {
                    val retryAfter = conn.getHeaderField("Retry-After")?.toLongOrNull() ?: 60L
                    noteFailure(config.baseUrl, retryAfter * 1000)
                    Log.w(TAG, "429 — host backoff ${retryAfter}s (quota resets daily 00:00 UTC)")
                    null
                }
                in 500..599 -> {
                    noteFailure(config.baseUrl, 15_000) // exponential-ish: fixed 15s for server trouble
                    Log.w(TAG, "$path → HTTP ${conn.responseCode}")
                    null
                }
                else -> {
                    Log.w(TAG, "$path → HTTP ${conn.responseCode}")
                    null
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "$path failed: ${t.javaClass.simpleName}")
            context?.let { com.frugalshield.online.KeyStoreHelper.bumpCounter(it, "stat_net_fail") }
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun noteFailure(baseUrl: String, windowMs: Long) = synchronized(backoffLock) {
        val h = host(baseUrl)
        val prev = backoffUntil[h] ?: 0L
        // exponential: max(remaining, base) — repeated failures stretch the window
        backoffUntil[h] = System.currentTimeMillis() + maxOf(windowMs, if (prev > System.currentTimeMillis()) (prev - System.currentTimeMillis()).coerceAtMost(5 * 60_000L) * 2 else 0L, windowMs)
    }

    // ── disk cache — redacted-key keyed, TTL'd, capped ──
    private fun cacheDir(context: Context?): File? {
        context ?: return null
        return File(context.filesDir, CACHE_DIR).apply { mkdirs() }
    }

    private fun cacheKeyFile(context: Context?, key: String): File? {
        val dir = cacheDir(context) ?: return null
        val sha = MessageDigest.getInstance("SHA-1").digest(key.toByteArray())
        return File(dir, sha.joinToString("") { "%02x".format(it) } + ".json")
    }

    private fun cacheGet(context: Context?, key: String): JSONObject? {
        val f = cacheKeyFile(context, key) ?: return null
        if (!f.exists()) return null
        if (System.currentTimeMillis() - f.lastModified() > CACHE_TTL_MS) {
            f.delete(); return null
        }
        return runCatching { JSONObject(f.readText()) }.getOrNull()
    }

    private fun cachePut(context: Context?, key: String, json: JSONObject) {
        val f = cacheKeyFile(context, key) ?: return
        runCatching {
            f.writeText(json.toString())
            // cap: prune oldest beyond 256
            cacheDir(context)?.listFiles()?.sortedBy { it.lastModified() }?.drop(CACHE_MAX_FILES)?.forEach { it.delete() }
        }
    }
}
