// ============================================================
// CHAUKAS · Application class — boot-time systems
// v2.1.0: crash handler + notification channels + update auto-check
// + model-transfer state restore. Everything here is fail-safe:
// any throw is contained; the app still boots to the rules engine.
// ============================================================
package com.frugalshield

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import com.frugalshield.sys.CrashLog
import com.frugalshield.sys.ModelTransfer
import com.frugalshield.sys.UpdateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ChaukasApp : Application() {

    companion object {
        private const val TAG = "ChaukasApp"
        // QA re-audit P3-25: ONE channel family. The Guard posts to
        // "scam_alerts"; the quiet variant honors notifAlarm=false.
        const val CHANNEL_ALERTS = "scam_alerts"
        const val CHANNEL_ALERTS_SILENT = "scam_alerts_quiet"

        /**
         * SCAM alert vibration — LONG-SHORT-LONG (owner brief: haptic-grade
         * pattern for the scam_alerts channel). Off/on ms pairs: 480ms pulse,
         * 160ms gap, 120ms pulse, 160ms gap, 480ms pulse — distinct from the
         * system's default ticker, recognisable palm-in-pocket. The quiet
         * variant stays vibration-free. On minSdk 29 the CHANNEL owns this
         * pattern (per-notification setVibrate is ignored on O+); it is also
         * mirrored on the posted notification (VernacularAlertOverlay) as
         * belt-and-braces.
         */
        val SCAM_VIBRATION_PATTERN = longArrayOf(0, 480, 160, 120, 160, 480)

        lateinit var instance: Application
            private set

        /** Set at onCreate; the airbag only escalates crashes within 15 s of this. */
        @Volatile var processStartMs: Long = 0L
    }

    // i18n: the AppCompatDelegate per-app-locale backport localizes ACTIVITY
    // contexts; SERVICE / RECEIVER / application contexts (the scam-alert
    // notifications, vernacular overlay, channel strings) resolve through
    // THIS context. Below API 33 nothing else would localize them, so the
    // stored tag is wrapped here. API 33+ is skipped — the platform
    // LocaleManager localizes every context already and must stay authoritative.
    override fun attachBaseContext(base: Context) {
        // Launch-crash hardening: ANY throw here kills the process before
        // Application.onCreate (and before CrashLog exists) — an instant,
        // silent launch crash. Fail-safe = default locale, log only.
        super.attachBaseContext(
            runCatching { wrapWithStoredLocale(base) }
                .getOrElse {
                    Log.w(TAG, "locale wrap failed; booting with default locale", it)
                    base
                }
        )
    }

    private fun wrapWithStoredLocale(base: Context): Context {
        if (Build.VERSION.SDK_INT >= 33) return base
        return runCatching {
            val tag = com.frugalshield.online.KeyStoreHelper.languageTag(base)
            if (tag.isBlank()) return base
            val config = android.content.res.Configuration(base.resources.configuration)
            config.setLocales(android.os.LocaleList.forLanguageTags(tag))
            base.createConfigurationContext(config)
        }.getOrDefault(base)
    }

    override fun onCreate() {
        super.onCreate()
        processStartMs = android.os.SystemClock.elapsedRealtime()
        instance = this
        CrashLog.install(this)
        installLaunchAirbag()  // wraps CrashLog's handler: log first, then one-shot safe-mode escalation
        // P0 (QA 2.2): the Guard binds at BOOT without any Activity —
        // every store touch downstream crashed the process into a loop.
        // Launch-crash hardening: prefs reads here must never break boot;
        // ShieldStore falls back to its safe defaults (polarity=null, etc.)
        runCatching { com.frugalshield.context.ShieldStore.init(this) }
            .onFailure { Log.e(TAG, "ShieldStore.init failed; safe defaults active", it) }
        runCatching { createChannels() }
            .onFailure { Log.e(TAG, "createChannels failed; alerts may be unrouted", it) }
        ModelTransfer.registerCompletionHook(this)
        // M1: state restore is prefs-only; the 397MB digest path stays off-main
        CoroutineScope(Dispatchers.IO).launch { ModelTransfer.restore(this@ChaukasApp) }
        // SPEC-v2.3 §1: SHIELD HEARTBEAT — 6h vitals worker (schedule only
        // after onboarding; the worker itself touches no lateinit state)
        // v2.7 perf: ONE prefs handle for the whole boot path (no repeated
        // getSharedPreferences lookups during cold start).
        val bootPrefs = getSharedPreferences("frugalshield", MODE_PRIVATE)
        if (bootPrefs.getBoolean("onboarding_done", false)
        ) {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    com.frugalshield.sys.ShieldHeartbeat.schedule(this@ChaukasApp)
                    com.frugalshield.sys.ShieldHeartbeat.scheduleWeeklyDigest(this@ChaukasApp)
                }
            }
        }
        // 6h backoff auto-check on IO; failure is logged and swallowed
        // v2.7 perf: the shouldAutoCheck prefs read moved off the main boot
        // path into the IO coroutine — boot never touches update-check state.
        CoroutineScope(Dispatchers.IO).launch {
            if (UpdateManager.shouldAutoCheck(this@ChaukasApp)) {
                runCatching { UpdateManager.refresh(this@ChaukasApp) }
                    .onFailure { Log.w(TAG, "auto update-check failed: ${it.javaClass.simpleName}") }
            }
        }
    }

    private fun createChannels() {
        val nm = getSystemService(NotificationManager::class.java)
        // QA re-audit P3-25: ONE channel set, created ONCE here. The overlay
        // used to (re)create "scam_alerts" on every show(), and three
        // chaukas_* channels existed that nothing ever posted to.
        if (android.os.Build.VERSION.SDK_INT >= 26) {
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ALERTS, "Scam Alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = getString(R.string.notif_channel_desc)
                    enableVibration(true)
                    // owner brief: haptic-grade SCAM pattern (long-short-long);
                    // importance untouched — only the vibration shape changes
                    vibrationPattern = SCAM_VIBRATION_PATTERN
                })
            nm.createNotificationChannel(
                NotificationChannel(CHANNEL_ALERTS_SILENT, "Scam Alerts (quiet)", NotificationManager.IMPORTANCE_HIGH).apply {
                    description = "Same alerts without full-ringer vibration (notifAlarm off)"
                    enableVibration(false)
                })
        }
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        // perf#3: give the ~400MB native session back under system pressure;
        // next NeedsNeural reloads lazily (race-safe via @Synchronized load)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            com.frugalshield.ml.DecisionOnnxRunner.get(this).maybeUnload()
        }
    }


    /**
     * Launch-path airbag (v2.6): a crash escaping the boot path (composition,
     * init) within 15 s of process start flips the one-shot `safe_mode` flag
     * and restarts the process; SafeModeRoot then renders the zero-resource
     * fallback. Exactly ONE automatic recovery — the second crash reaches the
     * platform dialog honestly, and the fallback screen offers tap-to-retry.
     */
    private fun installLaunchAirbag() {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, e ->
            runCatching { CrashLog.write(applicationContext, thread, e) }
            val prefs = getSharedPreferences("frugalshield", MODE_PRIVATE)
            val launchPath = android.os.SystemClock.elapsedRealtime() - processStartMs < 15_000L
            if (launchPath && !prefs.getBoolean("safe_mode", false)) {
                prefs.edit().putBoolean("safe_mode", true).commit()
                val i = packageManager.getLaunchIntentForPackage(packageName)
                i?.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TASK)
                if (i != null) startActivity(i)
                Runtime.getRuntime().exit(0)
            }
            prev?.uncaughtException(thread, e)
        }
    }
}