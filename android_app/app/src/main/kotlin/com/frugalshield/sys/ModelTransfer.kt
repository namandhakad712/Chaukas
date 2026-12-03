// ============================================================
// CHAUKAS · MODEL TRANSFER — resumable, verified, fail-safe
// v2.1.0: the 397MB INT4 brain can be pulled over the air.
// Method: the SYSTEM DownloadManager (Android's own aria2) —
//   · resume across app death AND reboot (it is a system job)
//   · retry/backoff built in · notification integration
//   · metered-network consent honoured explicitly (Wi-Fi default)
// After download: STREAMED SHA-256 (never whole-file-in-RAM — 4GB
// devices have 128-256MB heaps) → digest-while-copy into a .tmp →
// ATOMIC rename into filesDir/brain/. Fail-closed: unpinned/placeholder
// checksum refuses install; ANY mismatch → part deleted, job removed.
// HONESTY LAW: until the model asset is actually published (pin set),
// the downloader refuses to start and says so — no fake downloads.
// ============================================================
package com.frugalshield.sys

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.Cursor
import android.net.Uri
import android.util.Log
import androidx.core.content.ContextCompat
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.launch

object ModelTransfer {

    private const val TAG = "ModelTransfer"
    private const val PREFS = "frugalshield"
    private const val K_JOB_ID = "model_dl_id"
    private const val K_EXPECTED_SHA = "model_expected_sha"
    private const val STAGE_DIR = "staging"
    // QA 4.1: must match DecisionOnnxRunner's expected file EXACTLY, or a
    // perfect 397MB install would still leave the app "RULES ONLY" forever.
    private const val FINAL_DIR = "models"
    private const val FINAL_NAME = "decision_model_int4.onnx"

    /** Where the brain ships. Signed GitHub release asset; SHA-256 is pinned
     *  from the release's SHA256SUMS and re-checked on-device before install. */
    const val MODEL_URL =
        "https://github.com/namandhakad712/Chaukas/releases/download/v2.1.0/chaukas-brain-int4.tflite"

    /**
     * Fail-closed pin: 64 zeros = PUBLISHED-PENDING. The downloader refuses to
     * enqueue while the pin is not a real digest — no 397MB burn, no 404, and
     * the UI states it honestly instead of failing after the fact.
     */
    const val SHA_PLACEHOLDER = "0000000000000000000000000000000000000000000000000000000000000000"
    const val EXPECTED_SHA256 = SHA_PLACEHOLDER // pinned at publish (release SHA256SUMS)

    val isPublished: Boolean get() = EXPECTED_SHA256.length == 64 && EXPECTED_SHA256 != SHA_PLACEHOLDER

    const val MODEL_BYTES = 397L * 1024 * 1024

    enum class State { IDLE, UNPUBLISHED, DOWNLOADING, VERIFYING, INSTALLED, FAILED }
    data class Progress(
        val state: State = State.IDLE,
        val bytesSoFar: Long = 0,
        val bytesTotal: Long = MODEL_BYTES,
        val reason: String? = null,
    )

    private val state = androidx.compose.runtime.mutableStateOf(Progress())
    private val receiverHooked = AtomicBoolean(false)

    /** Compose-observable download state (survives process death via re-query). */
    val progress: Progress get() = state.value

    fun installedFile(context: Context): File =
        File(File(context.filesDir, FINAL_DIR), FINAL_NAME)

    fun isInstalled(context: Context): Boolean = installedFile(context).exists()

    /** ONE staging root for start/verify/cancel — internal-first (atomic rename). */
    private fun stagingDir(context: Context): File =
        File(context.filesDir, STAGE_DIR) // internal storage: same volume as final → atomic rename

    fun restore(context: Context) {
        state.value = when {
            isInstalled(context) -> Progress(State.INSTALLED, MODEL_BYTES, MODEL_BYTES)
            activeJobId(context) != null -> {
                // VERIFYING state marker only — the 397MB digest runs off-main (M1)
                val p = queryProgress(context, activeJobId(context)!!, verifyInline = false)
                if (p != null) p else Progress(State.FAILED, reason = "download job lost — tap to restart")
            }
            else -> if (isPublished) Progress(State.IDLE)
                    else Progress(State.UNPUBLISHED, reason = "model asset pending publish — rules engine active")
        }
    }

    /** Enqueue (or re-enqueue after failure). Wi-Fi-first; metered needs explicit consent. */
    fun start(context: Context, allowMetered: Boolean, force: Boolean = false): Boolean {
        if (isInstalled(context) && !force) return true
        if (!isPublished) {
            // honesty law: never start a download that cannot be verified
            state.value = Progress(State.UNPUBLISHED, reason = "MODEL NOT PUBLISHED — SHA-256 pin pending; rules engine protects you now")
            return false
        }
        cancel(context, quiet = true)
        return try {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            stagingDir(context).mkdirs()
            // internal staging: setDestinationUri on app-internal storage needs no
            // external volume (M8: getExternalFilesDir(null) can be null on some devices)
            val part = File(stagingDir(context), "brain-int4.tflite.part")
            val req = DownloadManager.Request(Uri.parse(MODEL_URL)).apply {
                setTitle("Chaukas brain · INT4 (397 MB)")
                setDescription("Checksum-gated on arrival · resumable across reboot")
                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationUri(Uri.fromFile(part))
                setAllowedOverMetered(allowMetered)
                setAllowedOverRoaming(false)
                setRequiresCharging(false)
            }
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

    /** One poll step — call from the Debug bench tick (UI-visible only). */
    fun poll(context: Context) {
        val id = activeJobId(context) ?: return
        if (state.value.state == State.INSTALLED) return
        val p = queryProgress(context, id, verifyInline = false)
        if (p == null) {
            // m5: job vanished mid-session — say so, don't stall on a no-op write
            state.value = Progress(State.FAILED, reason = "download job lost — tap to restart")
            return
        }
        if (p.state != state.value.state || p.bytesSoFar != state.value.bytesSoFar) {
            state.value = p
        }
    }

    private fun queryProgress(context: Context, id: Long, verifyInline: Boolean): Progress? {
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
                    if (verifyInline) verifyAndInstall(context)
                    else {
                        // QA 4.2: the completion broadcast is lost when the
                        // process is dead — poll/restore now recover the
                        // verify+install on IO instead of sticking forever.
                        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                            verifyAndInstall(context)
                        }
                        state.value  // the when-branch must still return Progress
                    }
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

    /**
     * SHA-256 gate → atomic install. Streams the file (B2: a 397MB
     * readBytes() would OOM the very devices this serves), copies into a
     * .tmp while digesting, then ATOMIC-renames (M4: never a half-brain).
     * Fail-CLOSED on any pin doubt (M3). Must run on Dispatchers.IO.
     */
    fun verifyAndInstall(context: Context): Progress {
        val part = File(stagingDir(context), "brain-int4.tflite.part")
        val tmp = installedFile(context).resolveSibling(FINAL_NAME + ".tmp")
        try {
            if (!part.exists()) throw IllegalStateException("staged part missing")
            val expected = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(K_EXPECTED_SHA, EXPECTED_SHA256) ?: EXPECTED_SHA256
            val md = MessageDigest.getInstance("SHA-256")
            tmp.parentFile?.mkdirs()
            val buf = ByteArray(1 shl 20)
            part.inputStream().use { input ->
                tmp.outputStream().use { out ->
                    while (true) {
                        val n = input.read(buf)
                        if (n < 0) break
                        md.update(buf, 0, n)
                        out.write(buf, 0, n)
                    }
                }
            }
            val hex = md.digest().joinToString("") { "%02x".format(it) }
            if (expected.length != 64 || hex.equals(SHA_PLACEHOLDER, ignoreCase = true) ||
                !hex.equals(expected, ignoreCase = true)
            ) {
                Log.e(TAG, "checksum gate refused install (pin valid/real required)")
                tmp.delete(); cancel(context, quiet = true)
                state.value = Progress(State.FAILED, reason = "SHA-256 gate: digest mismatch — download deleted")
                return state.value
            }
            if (!tmp.renameTo(installedFile(context))) {
                throw IllegalStateException("atomic rename failed")
            }
            part.delete()
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong(K_JOB_ID, -1L).apply()
            state.value = Progress(State.INSTALLED, MODEL_BYTES, MODEL_BYTES)
            return state.value
        } catch (t: Throwable) {
            Log.w(TAG, "install failed: ${t.javaClass.simpleName}")
            runCatching { tmp.delete() }
            runCatching { part.delete() }
            state.value = Progress(State.FAILED, reason = "install failed: ${t.message}")
            return state.value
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
        stagingDir(context).listFiles()?.forEach { it.delete() }
        if (!quiet) state.value = if (isPublished) Progress(State.IDLE) else Progress(State.UNPUBLISHED)
    }

    /** Reboot/process-death hook: ACTION_DOWNLOAD_COMPLETE → verify off-main. */
    fun registerCompletionHook(context: Context) {
        if (!receiverHooked.compareAndSet(false, true)) return // m10: no accumulation
        runCatching {
            ContextCompat.registerReceiver(
                context,
                object : BroadcastReceiver() {
                    override fun onReceive(c: Context, intent: Intent) {
                        if (intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) != activeJobId(c)) return
                        val pending = goAsync()
                        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
                            try { verifyAndInstall(c) } finally { pending.finish() }
                        }
                    }
                },
                IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE),
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
        }
    }
}
