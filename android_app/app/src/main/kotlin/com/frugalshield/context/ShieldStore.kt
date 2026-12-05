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

    // v2.7 perf: single prefs handle cached at init — repeated getSharedPreferences()
    // lookups on every setter/stat-bump are gone; the framework map lookup happens once.
    private val prefs by lazy { appCtx.getSharedPreferences(PREFS, Context.MODE_PRIVATE) }

    // v2.7 perf: update-on-top migration — bump this when a version adds prefs keys.
    // Migration runs ONCE per schema bump on first boot after an app update; old
    // installs (no schema_version key) enter as version 0.
    const val SCHEMA_VERSION = 1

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
        val p = prefs
        // v2.7 perf: update-on-top hardening — migrate BEFORE first read so a
        // fresh install of vN always boots against a complete, defaulted schema.
        migrateSchema(p)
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
        prefs.edit()
            .putString("polarity", when (dark) { true -> "DARK"; false -> "LIGHT"; null -> "SYSTEM" })
            .apply()
    }

    fun setNotif(alarm: Boolean = notifAlarm, quiet: Boolean = notifQuiet, family: Boolean = notifFamily) {
        notifAlarm = alarm; notifQuiet = quiet; notifFamily = family
        prefs.edit()
            .putBoolean("notif_alarm", alarm).putBoolean("notif_quiet", quiet)
            .putBoolean("notif_family", family).apply()
    }

    /** Real receipt: ₹ demanded by a flagged message (extracted by the Guard). */
    fun addRupees(amount: Int) {
        DayStats.bumpRupees(appCtx, amount)
        if (amount <= 0) return
        rupeesFlagged += amount
        prefs.edit()
            .putInt("stat_rs_flagged", rupeesFlagged).apply()
    }

    fun bumpInferenceRuns() {
        infRuns += 1
        prefs.edit()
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

    /**
     * v2.7 perf: update-on-top migration hook.
     *
     * Runs once per schema bump, at ShieldStore.init (before any read). Design:
     *   · `schema_version` int lives in prefs; installs that predate it enter
     *     as version 0 → migration only fills safe defaults, changes nothing.
     *   · Steps are NON-DESTRUCTIVE: putIfAbsent semantics — a key the user
     *     (or an older build) already wrote is never overwritten.
     *   · Steady state (schema_version == current) costs one int read, nothing else.
     * The per-version steps live in [ShieldMigrations.migrate] — pure JVM code,
     * unit-tested in app/src/test/java/com/frugalshield/perf/MigrationTest.kt.
     */
    private fun migrateSchema(p: android.content.SharedPreferences) {
        val from = p.getInt("schema_version", 0)
        if (from >= SCHEMA_VERSION) return
        val kv = HashMap<String, Any?>(p.all)  // small map (~30 keys), once per schema bump
        val to = ShieldMigrations.migrate(from, SCHEMA_VERSION, kv)
        val edits = p.edit()
        var dirty = false
        for ((k, v) in kv) {
            // write-back only what the snapshot says is missing/different —
            // putIfAbsent semantics guarantee existing user values never move
            val changed = when (v) {
                is Boolean -> !p.contains(k) || p.getBoolean(k, v) != v
                is Int -> !p.contains(k) || p.getInt(k, v) != v
                is Long -> !p.contains(k) || p.getLong(k, v) != v
                is String -> p.getString(k, null) != v
                else -> false  // unsupported type in prefs → leave untouched
            }
            if (changed) {
                when (v) {
                    is Boolean -> edits.putBoolean(k, v)
                    is Int -> edits.putInt(k, v)
                    is Long -> edits.putLong(k, v)
                    is String -> edits.putString(k, v)
                    else -> {}
                }
                dirty = true
            }
        }
        if (p.getInt("schema_version", 0) != to) {
            edits.putInt("schema_version", to)
            dirty = true
        }
        if (dirty) edits.apply()
    }
}

/**
 * v2.7 perf: pure migration core — operates on a key/value snapshot so it is
 * unit-testable on the JVM without Android. Add one branch per schema bump;
 * every step is documented and additive-only.
 */
internal object ShieldMigrations {

    /**
     * Migrates [kv] from schema [from] to [to] in place. Returns the final
     * schema version written back.
     *
     * History:
     *  · 0 → 1 (v2.7): keys ShieldStore/its screens read get safe defaults if
     *    absent — notif_alarm=true (alerts on by default), notif_quiet=false
     *    (elders default OFF), notif_family=true, stat_rs_flagged=0,
     *    stat_inf_runs=0, show_demo_corpus=true (kit showcase visible),
     *    brain_was_armed=false (vitals only alarm on armed→gone),
     *    heartbeat_last_ok=0L (Home renders NO DATA YET, never a stale claim).
     *    Nothing is removed or rewritten — a pre-v2.7 install keeps every
     *    value it ever stored.
     */
    fun migrate(from: Int, to: Int, kv: MutableMap<String, Any?>): Int {
        if (from >= to) return to
        if (from < 1) {
            // v0 → v1: additive defaults only (putIfAbsent semantics)
            kv.putIfAbsent("notif_alarm", true)
            kv.putIfAbsent("notif_quiet", false)
            kv.putIfAbsent("notif_family", true)
            kv.putIfAbsent("stat_rs_flagged", 0)
            kv.putIfAbsent("stat_inf_runs", 0)
            kv.putIfAbsent("show_demo_corpus", true)
            kv.putIfAbsent("brain_was_armed", false)
            kv.putIfAbsent("heartbeat_last_ok", 0L)
        }
        // Future migrations: `if (from < 2) { ... v1 → v2 steps ... }` —
        // document each key's default and why it is safe.
        return to
    }
}
