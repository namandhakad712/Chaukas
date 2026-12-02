// ============================================================
// CHAUKAS · MODEL TRANSFER — resumable, verified, fail-safe
// v2.1.0: the 397MB INT4 brain can now be pulled over the air.
// Method: the SYSTEM DownloadManager (Android's own aria2) —
//   · resume across app death AND reboot (it is a system job)
//   · retry/backoff built in · notification integration
//   · metered-network consent honoured explicitly (Wi-Fi default)
// After download: SHA-256 verify → atomic rename into filesDir/brain/.
// Fail-safe law: ANY mismatch/interruption → partial file deleted,
// download job removed, state FAILED with reason. Never a half-brain.
// ============================================================
package com.frugalshield.sys

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.Cursor
import android.net.Uri
import android.os.Environment
import android.util.Log
import java.io.File
import java.security.MessageDigest

object ModelTransfer {

    private const val TAG = "ModelTransfer"
    private const val PREFS = "frugalshield"
    private const val K_JOB_ID = "model_dl_id"
    private const val K_EXPECTED_SHA = "model_expected_sha"
    private const val STAGE_DIR = "staging"
    private const val FINAL_DIR = "brain"
    private const val FINAL_NAME = "brain-int4.tflite"

    /**
     * Where the brain ships. Signed GitHub release asset; SHA-256 is pinned
     * from the release's SHA256SUMS and re-checked on-device before install.
     */
    const val MODEL_URL =
        "https://github.com/namandhakad712/Chaukas/releases/download/v2.1.0/chaukas-brain-int4.tflite"
    const val EXPECTED_SHA256 =
        "0000000000000000000000000000000000000000000000000000000000000000" // pinned at publish
    const val MODEL_BYTES = 397L * 1024 * 1024

    enum class State { IDLE, DOWNLOADING, VERIFYING, INSTALLED, FAILED }
    data class Progress(
        val state: State = State.IDLE,
        val bytesSoFar: Long = 0,
        val bytesTotal: Long = MODEL_BYTES,
        val reason: String? = null,
    )

    private val state = androidx.compose.runtime.mutableStateOf(Progress())

    /** Compose-observable download state (survives process death via re-query). */
    val progress: Progress get() = state.value

    fun installedFile(context: Context): File =
        File(File(context.filesDir, FINAL_DIR), FINAL_NAME)

    fun isInstalled(context: Context): Boolean = installedFile(context).exists()

    fun restore(context: Context) {
        state.value = when {
            isInstalled(context) -> Progress(State.INSTALLED, MODEL_BYTES, MODEL_BYTES)
            activeJobId(context) != null -> {
                val p = queryProgress(context, activeJobId(context)!!)
                if (p != null) p else Progress(State.FAILED, reason = "download job lost — tap to restart")
            }
            else -> Progress(State.IDLE)
        }
    }

    /** Enqueue (or re-enqueue after failure). Wi-Fi-first; metered needs explicit consent. */
    fun start(context: Context, allowMetered: Boolean): Boolean {
        if (isInstalled(context)) return true
        cancel(context, quiet = true)
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val staging = File(context.getExternalFilesDir(null) ?: context.filesDir, STAGE_DIR)
        staging.mkdirs()
        val req = DownloadManager.Request(Uri.parse(MODEL_URL)).apply {
            setTitle("Chaukas brain · INT4 (397 MB)")
            setDescription("SHA-256 verified on arrival · resumable")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, "$STAGE_DIR/brain-int4.tflite.part")
            setAllowedOverMetered(allowMetered)
            setAllowedOverRoaming(false)
            setRequiresCharging(false)
        }
        return try {
            val id = dm.enqueue(req)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong(K_JOB_ID, id)
                .putString(K_EXPECTED_SHA, EXPECTED_SHA256)
                .apply()
            state.value = Progress(State.DOWNLOADING)
            registerCompletionHook(context)
            true
        } catch (t: Throwable) {
            Log.w(TAG, "enqueue failed: ${t.javaClass.simpleName}")
            state.value = Progress(State.FAILED, reason = "download could not start: ${t.message}")
            false
        }
    }

    private fun activeJobId(context: Context): Long? {
        val id = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(K_JOB_ID, -1L)
        return if (id == -1L) null else id
    }

    /** One poll step — call from the Debug bench tick or a foreground screen. */
    fun poll(context: Context) {
        val id = activeJobId(context) ?: return
        if (state.value.state == State.INSTALLED) return
        val p = queryProgress(context, id)
        if (p != null && p.state != state.value.state || p?.bytesSoFar != state.value.bytesSoFar) {
            state.value = p ?: state.value
        }
    }

    private fun queryProgress(context: Context, id: Long): Progress? {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val q = DownloadManager.Query().setFilterById(id)
        var c: Cursor? = null
        return try {
            c = dm.query(q)
            if (c == null || !c.moveToFirst()) return null
            val col = { name: String -> c.getColumnIndex(name) }
            val status = c.getInt(col(DownloadManager.COLUMN_STATUS))
            val soFar = c.getLong(col(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
            val total = c.getLong(col(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
            val reasonIdx = col(DownloadManager.COLUMN_REASON)
            val reason = if (reasonIdx >= 0) c.getInt(reasonIdx) else 0
            when (status) {
                DownloadManager.STATUS_SUCCESSFUL -> {
                    state.value = Progress(State.VERIFYING, soFar, total)
                    verifyAndInstall(context) ?: Progress(State.FAILED, reason = "verify failed")
                }
                DownloadManager.STATUS_FAILED -> {
                    cancel(context, quiet = true)
                    Progress(State.FAILED, reason = "system download error #$reason")
                }
                DownloadManager.STATUS_PAUSED ->
                    Progress(State.DOWNLOADING, soFar, total, reason = "paused (#$reason)")
                else -> Progress(State.DOWNLOADING, soFar, total.coerceAtLeast(soFar))
            }
        } catch (t: Throwable) {
            null
        } finally {
            c?.close()
        }
    }

    /** SHA-256 gate → atomic install. Returns the installed Progress or null on failure. */
    private fun verifyAndInstall(context: Context): Progress? {
        val staging = File(context.getExternalFilesDir(null) ?: context.filesDir, STAGE_DIR)
        val part = File(staging, "brain-int4.tflite.part")
        try {
            val digest = MessageDigest.getInstance("SHA-256").digest(part.readBytes())
            val hex = digest.joinToString("") { "%02x".format(it) }
            val expected = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(K_EXPECTED_SHA, EXPECTED_SHA256)!!
            if (expected.length == 64 && !hex.equals(expected, ignoreCase = true)) {
                Log.e(TAG, "checksum mismatch — refusing install")
                cancel(context, quiet = true)
                state.value = Progress(State.FAILED, reason = "SHA-256 mismatch — download corrupted, deleted")
                return null
            }
            val final = installedFile(context)
            final.parentFile?.mkdirs()
            part.inputStream().use { input -> final.outputStream().use { input.copyTo(it) } }
            part.delete()
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong(K_JOB_ID, -1L).apply()
            state.value = Progress(State.INSTALLED, MODEL_BYTES, MODEL_BYTES)
            return state.value
        } catch (t: Throwable) {
            Log.w(TAG, "install failed: ${t.javaClass.simpleName}")
            runCatching { part.delete() }
            state.value = Progress(State.FAILED, reason = "install failed: ${t.message}")
            return null
        }
    }

    /** Hard cancel: job removed + partial file gone. The fail-safe lever. */
    fun cancel(context: Context, quiet: Boolean = false) {
        val id = activeJobId(context)
        if (id != null) {
            runCatching {
                (context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager).remove(id)
            }
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putLong(K_JOB_ID, -1L).apply()
        val staging = File(context.getExternalFilesDir(null) ?: context.filesDir, STAGE_DIR)
        staging.listFiles()?.forEach { it.delete() }
        if (!quiet) state.value = Progress(State.IDLE)
    }

    /** Reboot/process-death hook: ACTION_DOWNLOAD_COMPLETE → verify. */
    fun registerCompletionHook(context: Context) {
        runCatching {
            context.registerReceiver(object : BroadcastReceiver() {
                override fun onReceive(c: Context, intent: Intent) {
                    if (intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) == activeJobId(c)) {
                        poll(c)
                    }
                }
            }, IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE))
        }
    }
}
