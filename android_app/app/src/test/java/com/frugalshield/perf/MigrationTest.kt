// ============================================================
// CHAUKAS · MIGRATION TEST (v2.7 perf swarm)
// Covers the update-on-top schema migration in ShieldStore:
// old installs (no schema_version → 0) only gain safe defaults;
// current-schema installs are a no-op; nothing user-set is lost.
// Pure JVM — ShieldMigrations.migrate operates on a key map, no
// Android framework required.
// ============================================================
package com.frugalshield.perf

import com.frugalshield.context.ShieldMigrations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MigrationTest {

    private val current = 1  // keep in sync with ShieldStore.SCHEMA_VERSION

    // ---- v0 → v1: pre-versioning install (the "update on top" case) ----

    @Test
    fun `v0 missing keys gain safe defaults`() {
        val kv = mutableMapOf<String, Any?>()
        val result = ShieldMigrations.migrate(0, current, kv)
        assertEquals(current, result)
        assertEquals(true, kv["notif_alarm"])
        assertEquals(false, kv["notif_quiet"])       // elders: quiet hours default OFF
        assertEquals(true, kv["notif_family"])
        assertEquals(0, kv["stat_rs_flagged"])
        assertEquals(0, kv["stat_inf_runs"])
        assertEquals(true, kv["show_demo_corpus"])
        assertEquals(false, kv["brain_was_armed"])
        assertEquals(0L, kv["heartbeat_last_ok"])
    }

    @Test
    fun `v0 user-set values are never overwritten`() {
        val kv = mutableMapOf<String, Any?>(
            "notif_quiet" to true,          // user turned quiet hours ON
            "stat_rs_flagged" to 12450,     // real receipts must survive an update
            "stat_inf_runs" to 331,
            "show_demo_corpus" to false,    // user hid the demo corpus
            "brain_was_armed" to true,      // vitals baseline survives
            "heartbeat_last_ok" to 1764200000000L,
        )
        ShieldMigrations.migrate(0, current, kv)
        assertEquals(true, kv["notif_quiet"])
        assertEquals(12450, kv["stat_rs_flagged"])
        assertEquals(331, kv["stat_inf_runs"])
        assertEquals(false, kv["show_demo_corpus"])
        assertEquals(true, kv["brain_was_armed"])
        assertEquals(1764200000000L, kv["heartbeat_last_ok"])
        // a key the old build never wrote still gets its default
        assertEquals(true, kv["notif_alarm"])
        assertEquals(true, kv["notif_family"])
    }

    @Test
    fun `v0 migration is additive-only — unknown keys untouched`() {
        val kv = mutableMapOf<String, Any?>("polarity" to "DARK", "family_contact" to "+9198XXXXXX21")
        ShieldMigrations.migrate(0, current, kv)
        assertEquals("DARK", kv["polarity"])
        assertEquals("+9198XXXXXX21", kv["family_contact"])
    }

    // ---- steady state: current schema (cost-free no-op) ----

    @Test
    fun `current schema is a no-op`() {
        val kv = mutableMapOf<String, Any?>("notif_alarm" to false)
        val result = ShieldMigrations.migrate(current, current, kv)
        assertEquals(current, result)
        assertTrue(kv.containsKey("notif_alarm"))
        assertEquals(false, kv["notif_alarm"])
        assertFalse(kv.containsKey("notif_quiet"))  // nothing added past the current schema
    }

    @Test
    fun `fresh install enters as v0 and fills the full default schema`() {
        val kv = mutableMapOf<String, Any?>()
        ShieldMigrations.migrate(0, current, kv)
        // every default ShieldStore.init reads must now exist
        listOf(
            "notif_alarm", "notif_quiet", "notif_family",
            "stat_rs_flagged", "stat_inf_runs",
            "show_demo_corpus", "brain_was_armed", "heartbeat_last_ok",
        ).forEach { assertTrue("missing default: $it", kv.containsKey(it)) }
    }
}
