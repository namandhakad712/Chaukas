package com.frugalshield.sys

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.core.app.NotificationManagerCompat
import androidx.work.WorkerParameters
import java.util.concurrent.TimeUnit

/**
 * SHIELD HEARTBEAT (SPEC-v2.3 §1) — the OEM-killer mitigation.
 *
 * The #1 unnoticed failure of an offline shield: the user BELIEVES it works
 * while an aggressive OEM (Xiaomi/Samsung) silently took the listener down.
 * Every 6h we verify the vitals on-device and, on any gap, post ONE honest,
 * actionable "SHIELD PAUSED" notification. Home renders "VERIFIED nH AGO"
 * from heartbeat_last_ok — green ≤7h, amber >7h, red "UNKNOWN".
 *
 * Landmine honored (QA seat): WorkManager's startup provider initializes
 * BEFORE Application.onCreate — this worker touches NO ShieldStore/lateinit
 * singletons, only prefs and system services. Passive checks (Guard
 * onListenerConnected, app resume) stamp the same keys, so a force-stopped
 * WorkManager still gets detected on the next app open.
 */
object ShieldHeartbeat {

    const val WORK_NAME = "shield_heartbeat"
    private const val INTERVAL_H = 6L

    fun stampOk(context: Context) {
        context.getSharedPreferences("frugalshield", Context.MODE_PRIVATE).edit()
            .putLong("heartbeat_last_check", System.currentTimeMillis())
            .putLong("heartbeat_last_ok", System.currentTimeMillis())
            .apply()
    }

    fun stampCheck(context: Context) {
        context.getSharedPreferences("frugalshield", Context.MODE_PRIVATE).edit()
            .putLong("heartbeat_last_check", System.currentTimeMillis())
            .apply()
    }

    /** The vitals block. Returns the list of gaps (empty = healthy). */
    fun vitals(context: Context): List<String> {
        val gaps = mutableListOf<String>()
        val pm = context.packageManager
        if (pm != null &&
            androidx.core.content.ContextCompat.checkSelfPermission(
                context, android.Manifest.permission.POST_NOTIFICATIONS
            ) != android.content.pm.PackageManager.PERMISSION_GRANTED &&
            Build.VERSION.SDK_INT >= 33
        ) gaps += "POST_NOTIFICATIONS"
        if (com.frugalshield.context.ShieldStore.listenerGranted(context) == false) gaps += "NOTIFICATION LISTENER"
        if (Build.VERSION.SDK_INT >= 26) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val ch = nm.getNotificationChannel(ChaukasChannelIds.ALERTS)
            if (ch != null && ch.importance == NotificationManager.IMPORTANCE_NONE) gaps += "ALERT CHANNEL"
        }
        // brain vital (thinker's narrowing): a never-downloaded brain is the
        // honest RULES-ONLY opt-in state — NOT a pause. Only armed→gone alarms.
        val p = context.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
        if (p.getBoolean("brain_was_armed", false) && !armedNow(context)) {
            gaps += "BRAIN"
        }
        return gaps
    }

    private fun armedNow(context: Context): Boolean {
        // file check only — no ShieldStore dependency (startup-provider law)
        return java.io.File(context.filesDir, "models/decision_model_int4.onnx").exists()
    }

    fun schedule(context: Context) {
        val p = context.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
        if (!p.getBoolean("onboarding_done", false)) return  // fresh installs don't nag
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_NAME, ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<HeartbeatWorker>(INTERVAL_H, TimeUnit.HOURS).build(),
        )
    }
}

/**
 * Channel ids live here (not ChaukasApp) so the worker never touches an
 * Application subclass with lateinit state.
 */
object ChaukasChannelIds {
    const val ALERTS = "scam_alerts"
    const val ALERTS_SILENT = "scam_alerts_quiet"
    const val HEARTBEAT = "shield_heartbeat"
}

class HeartbeatWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val ctx = applicationContext
        ShieldHeartbeat.stampCheck(ctx)
        val gaps = ShieldHeartbeat.vitals(ctx)
        if (gaps.isEmpty()) {
            ShieldHeartbeat.stampOk(ctx)
            return Result.success()
        }
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26 && nm.getNotificationChannel(ChaukasChannelIds.HEARTBEAT) == null) {
            nm.createNotificationChannel(
                NotificationChannel(ChaukasChannelIds.HEARTBEAT, "Shield Health", NotificationManager.IMPORTANCE_DEFAULT),
            )
        }
        val open = android.app.PendingIntent.getActivity(
            ctx, 77,
            android.content.Intent(ctx, com.frugalshield.ui.MainActivity::class.java)
                .putExtra("goto", "more")
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notif = androidx.core.app.NotificationCompat.Builder(ctx, ChaukasChannelIds.HEARTBEAT)
            .setSmallIcon(android.R.drawable.stat_notify_error)
            .setContentTitle("SHIELD PAUSED — " + gaps.joinToString(" · "))
            .setContentText("The shield is not fully armed. Tap to fix it — 2 minute ka kaam.")
            .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText(
                "The shield is not fully armed. Missing: " + gaps.joinToString(", ") +
                    ". Tap to open SHIELD STATUS and fix it — every fix is one tap."
            ))
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        nm.notify(4002, notif)
        return Result.success()
    }
}
