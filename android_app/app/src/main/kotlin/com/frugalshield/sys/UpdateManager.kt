// ============================================================
// CHAUKAS · UPDATE MANAGER — the app checks its own releases
// v2.1.0: queries GitHub releases/latest (no deps, HttpURLConnection),
// compares against the installed versionName, caches the result in
// prefs. The More screen renders an UPDATE row when one is available.
// Fail-safe: any failure → cached "up to date" state, never a crash.
// ============================================================
package com.frugalshield.sys

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object UpdateManager {

    private const val TAG = "UpdateManager"
    private const val RELEASES_URL = "https://api.github.com/repos/namandhakad712/Chaukas/releases/latest"
    private const val PREFS = "frugalshield"
    private const val K_LATEST = "update_latest_name"
    private const val K_URL = "update_latest_url"
    private const val K_CHECKED_AT = "update_checked_at"
    private const val CHECK_INTERVAL_MS = 6L * 3600 * 1000 // 6h backoff
    // v2.7 perf: failure backoff — an offline/unreachable feed must not be
    // re-dialled on EVERY cold start; a failed attempt blocks retries for 30 min.
    private const val K_LAST_ATTEMPT = "update_last_attempt"
    private const val RETRY_AFTER_FAIL_MS = 30L * 60 * 1000

    data class UpdateInfo(val available: Boolean, val latest: String, val url: String, val checkedEver: Boolean = true)

    fun installedVersion(context: Context): String = try {
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
    } catch (t: Throwable) { "?" }

    /** Cached state — instant, offline-safe; [refresh] fills it in. */
    fun cached(context: Context): UpdateInfo {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val latest = p.getString(K_LATEST, null)
        val url = p.getString(K_URL, "https://github.com/namandhakad712/Chaukas/releases/latest")!!
        val installed = installedVersion(context)
        val available = latest != null && installed != "?" && isNewer(installed, latest)
        return UpdateInfo(available, latest ?: installed, url, checkedEver = latest != null)
    }

    /** Blocking network call — call from a background thread / coroutine IO. */
    fun refresh(context: Context): UpdateInfo {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(RELEASES_URL).openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 12_000
                setRequestProperty("Accept", "application/vnd.github+json")
            }
            if (conn.responseCode != 200) throw IllegalStateException("HTTP ${conn.responseCode}")
            val body = conn.inputStream.use { it.readBytes() }.decodeToString()
            val json = JSONObject(body)
            val latest = json.optString("tag_name", "").removePrefix("v")
            val htmlUrl = json.optString("html_url", "")
            if (latest.isNotBlank()) {
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(K_LATEST, latest)
                    .putString(K_URL, htmlUrl.ifBlank { RELEASES_URL })
                    .putLong(K_CHECKED_AT, System.currentTimeMillis())
                    .apply()
            }
        } catch (t: Throwable) {
            Log.w(TAG, "update check failed: ${t.javaClass.simpleName}")
        } finally {
            conn?.disconnect()
            // v2.7 perf: stamp the attempt regardless of outcome so the
            // failure backoff in [shouldAutoCheck] can gate the next try.
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putLong(K_LAST_ATTEMPT, System.currentTimeMillis()).apply()
        }
        return cached(context)
    }

    fun lastCheckedAt(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(K_CHECKED_AT, 0L)

    fun shouldAutoCheck(context: Context): Boolean =
        // v2.7 perf: 6h cadence on success (checked_at) AND a 30-min cooldown
        // after any attempt — offline boots stop hammering the release feed.
        System.currentTimeMillis() - lastCheckedAt(context) > CHECK_INTERVAL_MS &&
            System.currentTimeMillis() - lastAttemptAt(context) > RETRY_AFTER_FAIL_MS

    private fun lastAttemptAt(context: Context): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(K_LAST_ATTEMPT, 0L)

    fun openRelease(context: Context, url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            })
        }
    }

    /** Semver-ish compare: 2.1.0 > 2.0.11. Pre-release suffixes (-rc1/-beta)
     *  never count as newer than their numeric base (m2). */
    fun isNewer(installed: String, latest: String): Boolean {
        fun nums(v: String): List<Int> = v.substringBefore('-')
            .split('.').map { it.toIntOrNull() ?: 0 }
        val a = nums(installed); val b = nums(latest)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
            if (x != y) return y > x
        }
        return false // equal numeric base — pre-release or same
    }
}
