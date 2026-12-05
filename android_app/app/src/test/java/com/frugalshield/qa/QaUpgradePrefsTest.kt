// ============================================================
// CHAUKAS · QA STRESS-SWARM — UPGRADE/PREFS SURVIVAL (7 proofs)
// ============================================================
// Boots the REAL ShieldStore.init against the pref shapes an
// update-on-top can meet in the wild:
//   · fresh install (empty store);
//   · v2.6-shaped (current schema, user-set values) — pure no-op;
//   · v2.5-shaped (pre-versioning → schema 0) — gains ONLY the 8
//     safe defaults via putIfAbsent, nothing user-set is lost;
//   · hostile shapes (negative counters, garbage strings, unknown
//     keys) — parse-safe, never overwritten, never destructive.
// Alignment lesson from the prior run: the hostile DayStats/₹ row
// keeps its seeded −5 (putIfAbsent semantics, not overwrite).
// ============================================================
package com.frugalshield.qa

import com.frugalshield.context.ShieldStore
import com.frugalshield.ml.EngineDial
import com.frugalshield.online.EngineMode
import com.frugalshield.online.KeyStoreHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QaUpgradePrefsTest {

    private val ctx: FakeContext = QaInfra.fakeContext()

    /** A clean install surface: cleared shared prefs + singleton reset + real boot. */
    private fun freshBoot(): FakePrefs {
        QaInfra.resetShieldStore()
        return QaInfra.sharedPrefs().also { QaInfra.bootShieldStore(ctx) }
    }

    /** Seeds a pref shape (after a reset) and boots the real ShieldStore over it. */
    private fun seedBoot(values: Map<String, Any?>): FakePrefs {
        QaInfra.resetShieldStore()
        values.forEach { (k, v) -> QaInfra.sharedPrefs().map[k] = v }
        QaInfra.bootShieldStore(ctx)
        return QaInfra.sharedPrefs()
    }

    // ── 1. fresh install: full default schema stamped on first boot ──

    @Test
    fun fresh_install_fills_full_default_schema() {
        val p = freshBoot()
        assertEquals("schema stamped", 1, p.getInt("schema_version", -1))
        // the 8 defaults the v0→v1 step promises
        assertEquals(true, p.getBoolean("notif_alarm", false))
        assertEquals(false, p.getBoolean("notif_quiet", true))       // elders: default OFF
        assertEquals(true, p.getBoolean("notif_family", false))
        assertEquals(0, p.getInt("stat_rs_flagged", -1))
        assertEquals(0, p.getInt("stat_inf_runs", -1))
        assertEquals(true, p.getBoolean("show_demo_corpus", false))
        assertEquals(false, p.getBoolean("brain_was_armed", true))
        assertEquals(0L, p.getLong("heartbeat_last_ok", -1L))
        // live state mirrors the defaults
        assertEquals(true, ShieldStore.notifAlarm)
        assertEquals(false, ShieldStore.notifQuiet)
        assertEquals(true, ShieldStore.notifFamily)
        assertEquals(0, ShieldStore.rupeesFlagged)
        assertEquals(0, ShieldStore.infRuns)
        assertNull(ShieldStore.polarityDark)
    }

    // ── 2. v2.6-shaped install (current schema): boot is a pure no-op ──

    @Test
    fun v26_shaped_install_is_a_pure_no_op() {
        val user = mapOf<String, Any?>(
            "schema_version" to 1,
            "polarity" to "LIGHT",
            "notif_alarm" to false,          // user turned alerts OFF
            "notif_quiet" to true,
            "notif_family" to false,
            "stat_rs_flagged" to 12450,
            "stat_inf_runs" to 331,
            "engine_mode" to "HYBRID",
            "family_contact" to "+9198XXXXXX21",
        )
        seedBoot(user)
        QaInfra.bootShieldStore(ctx)
        val snapshot = QaInfra.sharedPrefs().map.toMap()
        QaInfra.bootShieldStore(ctx)
        assertEquals("current-schema boot must not write anything", snapshot, QaInfra.sharedPrefs().map.toMap())
        // and the state honestly mirrors the user's choices
        assertEquals(false, ShieldStore.notifAlarm)
        assertEquals(true, ShieldStore.notifQuiet)
        assertEquals(false, ShieldStore.notifFamily)
        assertEquals(12450, ShieldStore.rupeesFlagged)
        assertEquals(false, ShieldStore.polarityDark)
        assertEquals(EngineMode.HYBRID, KeyStoreHelper.engineMode(ctx))
    }

    // ── 3. v2.5-shaped install (schema 0): gains only missing defaults ──

    @Test
    fun v25_shaped_install_gains_only_missing_defaults() {
        val p = seedBoot(
            mapOf(
                "polarity" to "DARK",
                "notif_quiet" to true,          // user choice must survive the update
                "stat_rs_flagged" to 12450,     // real receipts survive
                "stat_inf_runs" to 331,
                "show_demo_corpus" to false,
                "brain_was_armed" to true,
                "heartbeat_last_ok" to 1764200000000L,
            )
        )
        assertEquals("schema bumped 0 → 1", 1, p.getInt("schema_version", -1))
        // user values untouched
        assertEquals(true, p.getBoolean("notif_quiet", false))
        assertEquals(12450, p.getInt("stat_rs_flagged", 0))
        assertEquals(331, p.getInt("stat_inf_runs", 0))
        assertEquals(false, p.getBoolean("show_demo_corpus", true))
        assertEquals(true, p.getBoolean("brain_was_armed", false))
        assertEquals(1764200000000L, p.getLong("heartbeat_last_ok", 0L))
        assertEquals("DARK", p.getString("polarity", null))
        // the keys the old build never wrote gain their safe defaults
        assertEquals(true, p.getBoolean("notif_alarm", false))
        assertEquals(true, p.getBoolean("notif_family", false))
        // state mirrors the user, not the defaults
        assertEquals(true, ShieldStore.notifQuiet)
        assertEquals(12450, ShieldStore.rupeesFlagged)
        assertEquals(true, ShieldStore.polarityDark)
    }

    // ── 4. hostile values: parse-safe, putIfAbsent keeps the seed ──

    @Test
    fun hostile_values_survive_put_if_absent() {
        val p = seedBoot(
            mapOf(
                "stat_rs_flagged" to -5,             // hostile negative counter
                "stat_inf_runs" to -1,
                "polarity" to "SPEED",               // garbage enum string
                "engine_mode" to "SPEED",            // garbage engine mode
                "junk_unknown_key" to "keep-me",     // unknown keys untouched
                "heartbeat_last_ok" to -42L,
            )
        )
        // the hostile seed is PRESERVED, never "repaired" (putIfAbsent law)
        assertEquals(-5, p.getInt("stat_rs_flagged", 0))
        assertEquals(-1, p.getInt("stat_inf_runs", 0))
        assertEquals(-42L, p.getLong("heartbeat_last_ok", 0L))
        assertEquals("keep-me", p.getString("junk_unknown_key", null))
        // state degrades honestly: garbage enum strings fall back to safe values
        assertEquals("hostile ₹ counter stays as seeded", -5, ShieldStore.rupeesFlagged)
        assertNull("garbage polarity falls to follow-system", ShieldStore.polarityDark)
        assertEquals("garbage engine mode falls to OFFLINE", EngineMode.OFFLINE, KeyStoreHelper.engineMode(ctx))
        assertEquals(1, p.getInt("schema_version", -1))
    }

    // ── 5. write-back only touches missing keys (full seed, zero rewrites) ──

    @Test
    fun migration_write_back_only_touches_missing_keys() {
        val user = mapOf<String, Any?>(
            "notif_alarm" to false,
            "notif_quiet" to true,
            "notif_family" to false,
            "stat_rs_flagged" to 999,
            "stat_inf_runs" to 77,
            "show_demo_corpus" to false,
            "brain_was_armed" to true,
            "heartbeat_last_ok" to 5L,
        )
        val p = seedBoot(user)
        QaInfra.bootShieldStore(ctx)
        assertEquals("only schema_version was added", user.keys + "schema_version", p.map.keys)
        // every seeded value byte-identical after migration
        user.forEach { (k, v) ->
            when (v) {
                is Boolean -> assertEquals(v, p.getBoolean(k, !v))
                is Int -> assertEquals(v, p.getInt(k, v + 1))
                is Long -> assertEquals(v, p.getLong(k, v + 1))
                is String -> assertEquals(v, p.getString(k, null))
            }
        }
    }

    // ── 6. double boot: migration runs exactly once ──

    @Test
    fun double_boot_runs_migration_exactly_once() {
        val p1 = seedBoot(mapOf("stat_rs_flagged" to 12450, "notif_quiet" to true))
        val snapshot = p1.map.toMap()
        QaInfra.bootShieldStore(ctx)
        assertEquals("second boot writes nothing", snapshot, p1.map.toMap())
        assertEquals(1, p1.getInt("schema_version", -1))
        assertEquals(12450, p1.getInt("stat_rs_flagged", 0))
    }

    // ── 7. quiet-hours + engine dial laws after a hostile upgrade ──

    @Test
    fun quiet_hours_and_engine_dial_laws_hold_after_hostile_upgrade() {
        seedBoot(mapOf("notif_quiet" to true, "engine_mode" to "SPEED"))
        // SPEC S13: quiet hours = 22:00–07:00 when the switch is ON
        assertTrue(ShieldStore.quietHoursActive(nowHour = 23))
        assertTrue(ShieldStore.quietHoursActive(nowHour = 2))
        assertTrue(ShieldStore.quietHoursActive(nowHour = 22))
        assertTrue(ShieldStore.quietHoursActive(nowHour = 6))
        assertFalse(ShieldStore.quietHoursActive(nowHour = 7))
        assertFalse(ShieldStore.quietHoursActive(nowHour = 21))
        ShieldStore.setNotif(quiet = false)
        assertFalse("switch OFF kills the window", ShieldStore.quietHoursActive(nowHour = 23))
        // the dial is a pure mapping — trim+uppercase then match, garbage
        // resolves to the calibrated 0.60 default (" calm " IS the CALM stop!)
        assertEquals(0.70f, EngineDial.threshold("CALM"))
        assertEquals(0.60f, EngineDial.threshold("BALANCED"))
        assertEquals(0.50f, EngineDial.threshold("TENSE"))
        assertEquals(0.70f, EngineDial.threshold(" calm \n"))
        assertEquals(0.60f, EngineDial.threshold("SPEED"))
        assertEquals(0.60f, EngineDial.threshold(" tense?"))
        assertFalse("honest persist: quiet switch reached prefs", QaInfra.sharedPrefs().getBoolean("notif_quiet", true))
    }
}
