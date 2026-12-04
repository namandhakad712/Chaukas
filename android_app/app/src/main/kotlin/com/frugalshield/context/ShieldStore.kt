package com.frugalshield.context

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  ShieldStore — the real ShieldState (kit app-ui.tsx state contract)
 * ─────────────────────────────────────────────────────────────────────────────
 *  Compose-observable mirror of the REAL system state, backed by prefs.
 *  Every screen (S01-S18) reads this — cross-screen truth:
 *    grants on S04 → S16 rows; ALWAYS TRUST on S11 → S17 row; polarity seg on
 *    S16 → the whole app re-renders; threat on S07 → S12 panic.
 *
 *  Honesty law: every value here is a true system state — PAUSED is shown,
 *  not hidden; counters are real counters, never showcase numbers.
 */

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.frugalshield.online.EngineMode
import com.frugalshield.online.KeyStoreHelper

object ShieldStore {

    private const val PREFS = "frugalshield"

    // ---- live app state (kit ShieldState) ----
    var polarityDark by mutableStateOf<Boolean?>(null)   // null = follow system
        private set
    var notifAlarm by mutableStateOf(true)
        private set
    var notifQuiet by mutableStateOf(false)              // elders: default OFF (S13 watch)
        private set
    var notifFamily by mutableStateOf(true)
        private set
    var rupeesFlagged by mutableIntStateOf(0)            // ₹ sum of flagged demand amounts
        private set
    var infRuns by mutableIntStateOf(0)                  // inference runs on this device
        private set

    private lateinit var appCtx: Context

    fun init(context: Context) {
        if (::appCtx.isInitialized && appCtx === context.applicationContext) return  // idempotent (QA 2.2)
        appCtx = context.applicationContext
        val p = appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        polarityDark = when (p.getString("polarity", "SYSTEM")) {
            "DARK" -> true; "LIGHT" -> false; else -> null
        }
        notifAlarm = p.getBoolean("notif_alarm", true)
        notifQuiet = p.getBoolean("notif_quiet", false)
        notifFamily = p.getBoolean("notif_family", true)
        rupeesFlagged = p.getInt("stat_rs_flagged", 0)
        infRuns = p.getInt("stat_inf_runs", 0)
    }

    fun setPolarity(dark: Boolean?) {
        polarityDark = dark
        appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("polarity", when (dark) { true -> "DARK"; false -> "LIGHT"; null -> "SYSTEM" })
            .apply()
    }

    fun setNotif(alarm: Boolean = notifAlarm, quiet: Boolean = notifQuiet, family: Boolean = notifFamily) {
        notifAlarm = alarm; notifQuiet = quiet; notifFamily = family
        appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("notif_alarm", alarm).putBoolean("notif_quiet", quiet)
            .putBoolean("notif_family", family).apply()
    }

    /** Real receipt: ₹ demanded by a flagged message (extracted by the Guard). */
    fun addRupees(amount: Int) {
        DayStats.bumpRupees(appCtx, amount)
        if (amount <= 0) return
        rupeesFlagged += amount
        appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt("stat_rs_flagged", rupeesFlagged).apply()
    }

    fun bumpInferenceRuns() {
        infRuns += 1
        appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putInt("stat_inf_runs", infRuns).apply()
    }

    // ---- derived real system state (queried live, not cached) ----

    fun engineMode(context: Context): EngineMode = KeyStoreHelper.engineMode(context)

    fun setEngineMode(context: Context, mode: EngineMode) = KeyStoreHelper.setEngineMode(context, mode)

    /** Notification-listener grant (S04/S16 live row). */
    fun listenerGranted(context: Context): Boolean {
        val listeners = android.provider.Settings.Secure.getString(
            context.contentResolver, "enabled_notification_listeners"
        ) ?: return false
        return context.packageName in listeners
    }

    /** Battery-optimisation exemption (S04 step 02 / S16 row) — real system check. */
    fun batteryExempt(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? android.os.PowerManager ?: return false
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    /** True when the INT4 brain is present on disk (S05 honest state). */
    fun brainArmed(context: Context): Boolean = try {
        com.frugalshield.ml.DecisionOnnxRunner.get(context).isLoaded
    } catch (_: Throwable) {
        // Throwable, NOT Exception: a failed native-lib load surfaces as
        // UnsatisfiedLinkError (an Error) and previously escaped the guard,
        // crashing the screen that asked. Degrade to RULES-ONLY instead —
        // this runs on the MAIN thread inside composition (S01/S16).
        false
    }

    /** Quiet hours honoured by the Guard: 22:00–07:00 when the switch is ON (S13). */
    fun quietHoursActive(nowHour: Int = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)): Boolean =
        notifQuiet && (nowHour >= 22 || nowHour < 7)
}
