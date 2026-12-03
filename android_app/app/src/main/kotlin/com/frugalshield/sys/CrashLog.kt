// ============================================================
// CHAUKAS · CRASH LOG — local-first, never auto-uploaded
// v2.1.0 debug system: uncaught exceptions land in filesDir/crash/
// as JSON+stacktrace; Debug bench lists, shares and clears them.
// PRIVACY LAW: crash payloads contain NO message content — only
// the exception chain, thread, stack and device class.
// ============================================================
package com.frugalshield.sys

import android.content.Context
import android.content.Intent
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CrashLog {

    private const val MAX_FILES = 10
    private const val MAX_AGE_MS = 14L * 24 * 3600 * 1000

    fun dir(context: Context): File =
        File(context.filesDir, "crash").apply { mkdirs() }

    /** Install as the default handler. Chained so the platform still dies loudly. */
    fun install(context: Context) {
        val platform = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            runCatching { write(context, thread, throwable) }
            platform?.uncaughtException(thread, throwable)
        }
    }

    fun write(context: Context, thread: Thread, throwable: Throwable) {
        val dir = dir(context)
        prune(dir)
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss-SSS", Locale.US).format(Date()) +
            "-" + (System.nanoTime() % 1000)  // m3: no same-second collisions
        val json = JSONObject().apply {
            put("ts", System.currentTimeMillis())
            put("app", try {
                context.packageManager.getPackageInfo(context.packageName, 0).let {
                    "${it.versionName} (${it.longVersionCode})"
                }
            } catch (t: Throwable) { "unknown" })
            put("device", "${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} · API ${android.os.Build.VERSION.SDK_INT}")
            put("lowRam", runCatching {
                val am = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
                am.isLowRamDevice
            }.getOrDefault(false))
            put("thread", thread.name)
            put("type", throwable.javaClass.name)
            put("message", com.frugalshield.sys.VllmSr.redact(throwable.message ?: ""))  // m4 defense-in-depth
            put("stack", throwable.stackTraceToString().take(16_000))
            throwable.cause?.let { c -> put("cause", "${c.javaClass.name}: ${com.frugalshield.sys.VllmSr.redact(c.message ?: "")}") }
        }
        File(dir, "crash-$stamp.json").writeText(json.toString(2))
    }

    fun list(context: Context): List<File> =
        dir(context).listFiles()?.filter { it.name.startsWith("crash-") }?.sortedByDescending { it.name } ?: emptyList()

    /** On-device crash reports currently retained (privacy screen honesty). */
    fun count(context: Context): Int = list(context).size

    fun unreadCount(context: Context): Int {
        val seen = context.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
            .getStringSet("crash_seen", emptySet()) ?: emptySet()
        return list(context).count { it.name !in seen }
    }

    fun markAllSeen(context: Context) {
        context.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
            .edit().putStringSet("crash_seen", list(context).map { it.name }.toSet()).apply()
    }

    /** Share sheet — the user decides where a crash report goes (send = explicit). */
    fun share(context: Context, file: File) {
        val text = buildString {
            append("[Chaukas crash report]\n")
            append(runCatching { file.readText() }.getOrElse { "(report pruned — ${it.javaClass.simpleName})" }) // m3
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Chaukas crash — ${file.name}")
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(Intent.createChooser(intent, "Send crash log").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        })
    }

    fun clear(context: Context) {
        list(context).forEach { it.delete() }
        dir(context).delete()
        markAllSeen(context)
    }

    private fun prune(dir: File) {
        val now = System.currentTimeMillis()
        dir.listFiles()?.filter { it.name.startsWith("crash-") }?.let { files ->
            files.filter { now - it.lastModified() > MAX_AGE_MS }.forEach { it.delete() }
            files.sortedByDescending { it.lastModified() }.drop(MAX_FILES).forEach { it.delete() }
        }
    }
}
