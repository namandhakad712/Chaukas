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
        lateinit var instance: Application
            private set
    }

    // i18n: the AppCompatDelegate per-app-locale backport localizes ACTIVITY
    // contexts; SERVICE / RECEIVER / application contexts (the scam-alert
    // notifications, vernacular overlay, channel strings) resolve through
    // THIS context. Below API 33 nothing else would localize them, so the
    // stored tag is wrapped here. API 33+ is skipped — the platform
    // LocaleManager localizes every context already and must stay authoritative.
    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(wrapWithStoredLocale(base))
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
        instance = this
        CrashLog.install(this)
        // P0 (QA 2.2): the Guard binds at BOOT without any Activity —
        // every store touch downstream crashed the process into a loop.
        com.frugalshield.context.ShieldStore.init(this)
        createChannels()
        ModelTransfer.registerCompletionHook(this)
        // M1: state restore is prefs-only; the 397MB digest path stays off-main
        CoroutineScope(Dispatchers.IO).launch { ModelTransfer.restore(this@ChaukasApp) }
        // SPEC-v2.3 §1: SHIELD HEARTBEAT — 6h vitals worker (schedule only
        // after onboarding; the worker itself touches no lateinit state)
        if (getSharedPreferences("frugalshield", MODE_PRIVATE)
                .getBoolean("onboarding_done", false)
        ) {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching {
                    com.frugalshield.sys.ShieldHeartbeat.schedule(this@ChaukasApp)
                    com.frugalshield.sys.ShieldHeartbeat.scheduleWeeklyDigest(this@ChaukasApp)
                }
            }
        }
        // 6h backoff auto-check on IO; failure is logged and swallowed
        if (UpdateManager.shouldAutoCheck(this)) {
            CoroutineScope(Dispatchers.IO).launch {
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

}
