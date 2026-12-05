// ============================================================
// CHAUKAS · QA STRESS-SWARM — CRASH-LOG FLOOD (5 proofs)
// ============================================================
// The Debug bench crash-backlog law from sys/CrashLog.kt:
//   · prune() caps the crash-* backlog at MAX_FILES = 10 — and the
//     prior run's alignment lesson: the retention sort is by
//     lastModified (prune) while the Debug list() renders by NAME
//     descending — two different laws, both pinned here;
//   · files older than MAX_AGE_MS (14 days) die first;
//   · unread/seen counters ride the crash_seen pref set;
//   · clear() empties dir + seen-set atomically for the user.
// The flood is materialized as 1000 real files (CrashLog.write()
// itself is not JVM-reachable: it needs org.json, which the SDK
// stub throws on) and prune() — the actual retention engine — is
// invoked reflectively on the real object.
// ============================================================
package com.frugalshield.qa

import com.frugalshield.sys.CrashLog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class QaCrashLogFloodTest {

    private val ctx: FakeContext = QaInfra.fakeContext()

    private fun crashDir(): File = CrashLog.dir(ctx) // real impl: filesDir/crash + mkdirs

    private fun plant(name: String, ageMs: Long): File {
        val f = File(crashDir(), name)
        f.writeText("{\"ts\":1}")
        f.setLastModified(System.currentTimeMillis() - ageMs)
        return f
    }

    /** Invokes the real private prune(dir) — the retention engine. */
    private fun prune() {
        val m = QaReflect.invokePrivate(CrashLog, "prune", File::class.java)
        m.invoke(CrashLog, crashDir())
    }

    // ── 1. the 1000-file flood: rotation caps at exactly 10 ──

    @Test
    fun flood_1000_caps_backlog_at_10_files() {
        crashDir().deleteRecursively(); crashDir()
        val base = System.currentTimeMillis()
        repeat(1000) { i ->
            // distinct names AND strictly ascending mtimes (i=999 is newest)
            plant("crash-20261204-%04d-000.json".format(i), (1000L - i) * 1_000L)
        }
        assertEquals(1000, crashDir().listFiles()!!.size)
        prune()
        val left = crashDir().listFiles()!!.toList()
        assertEquals("backlog caps at MAX_FILES=10", 10, left.size)
        assertTrue("all survivors are crash reports", left.all { it.name.startsWith("crash-") })
        // the survivors must be the NEWEST ten (prune sorts by mtime, not name)
        val newestNames = (990..999).map { "crash-20261204-%04d-000.json".format(it) }.toSet()
        assertEquals("retention keeps the newest-by-mtime ten", newestNames, left.map { it.name }.toSet())
    }

    // ── 2. two sort laws: prune by mtime, list() by name desc ──

    @Test
    fun prune_keeps_newest_mtime_while_list_renders_name_desc() {
        crashDir().deleteRecursively(); crashDir()
        // names deliberately in anti-alphabetical-vs-mtime order
        plant("crash-20261204-B-aaa.json", 60_000L)   // oldest
        plant("crash-20261204-A-bbb.json", 40_000L)
        plant("crash-20261204-C-ccc.json", 20_000L)   // newest
        plant("crash-20261204-D-ddd.json", 50_000L)
        plant("crash-20261204-E-eee.json", 30_000L)
        prune() // cap 10 — nothing should be dropped here, but age/mtimes decide on floods
        assertEquals(5, CrashLog.count(ctx))
        // Debug list law: sorted by NAME descending
        val names = CrashLog.list(ctx).map { it.name }
        assertEquals(
            listOf("crash-20261204-E-eee.json", "crash-20261204-D-ddd.json", "crash-20261204-C-ccc.json",
                "crash-20261204-B-aaa.json", "crash-20261204-A-bbb.json"),
            names
        )
        // retention law check with a tighter cap: add 8 more (all fresher than B)
        repeat(8) { i -> plant("crash-20261204-F-$i.json", 10_000L + i) }
        prune() // now 13 files, 10 kept: the 3 OLDEST by mtime die (B, D, A)
        val survivors = crashDir().listFiles()!!.map { it.name }
        assertEquals(10, survivors.size)
        assertFalse("oldest mtime (B) evicted", "crash-20261204-B-aaa.json" in survivors)
        assertFalse("second-oldest (D) evicted", "crash-20261204-D-ddd.json" in survivors)
        assertFalse("third-oldest (A) evicted", "crash-20261204-A-bbb.json" in survivors)
        assertTrue("newest mtime (C) survives despite mid-alphabet name", "crash-20261204-C-ccc.json" in survivors)
    }

    // ── 3. the 14-day age law ──

    @Test
    fun crash_files_older_than_14_days_are_evicted_first() {
        crashDir().deleteRecursively(); crashDir()
        plant("crash-20261115-old-1.json", 15L * 24 * 3600 * 1000L) // beyond MAX_AGE
        plant("crash-20261115-old-2.json", 20L * 24 * 3600 * 1000L)
        val edge = plant("crash-20261120-edge.json", 13L * 24 * 3600 * 1000L) // inside the window
        plant("crash-20261201-fresh.json", 3_000L)
        prune()
        assertFalse("15-day-old file evicted by age", File(crashDir(), "crash-20261115-old-1.json").exists())
        assertFalse("20-day-old file evicted by age", File(crashDir(), "crash-20261115-old-2.json").exists())
        assertTrue("13-day-old file stays", edge.exists())
        assertTrue("fresh file stays", File(crashDir(), "crash-20261201-fresh.json").exists())
        assertEquals(2, CrashLog.count(ctx))
    }

    // ── 4. unread/seen counters ──

    @Test
    fun unread_and_seen_counters_are_honest() {
        crashDir().deleteRecursively(); crashDir()
        repeat(12) { i -> plant("crash-20261204-U-$i.json", i * 1_000L) }
        assertEquals(12, CrashLog.count(ctx))
        assertEquals("all 12 unread", 12, CrashLog.unreadCount(ctx))
        CrashLog.markAllSeen(ctx)
        assertEquals("seen law", 0, CrashLog.unreadCount(ctx))
        plant("crash-20261204-U-new.json", 0L)
        assertEquals("exactly the new one is unread", 1, CrashLog.unreadCount(ctx))
    }

    // ── 5. clear(): user's privacy purge ──

    @Test
    fun clear_empties_dir_and_seen_set() {
        crashDir().deleteRecursively(); crashDir()
        repeat(4) { i -> plant("crash-20261204-C-$i.json", i * 1_000L) }
        CrashLog.markAllSeen(ctx)
        assertEquals(4, CrashLog.count(ctx))
        CrashLog.clear(ctx)
        assertEquals("count zero after clear", 0, CrashLog.count(ctx))
        // FINDING (see QA report): clear() deletes the dir but its own
        // markAllSeen() -> list() -> dir() mkdirs() immediately recreates an
        // EMPTY crash/ directory — the purge removes every report, not the
        // folder. Assert the real law: no report remains.
        val raw = File(ctx.filesDir, "crash")
        assertTrue("no crash reports remain after clear", raw.listFiles()?.none() ?: true)
        // and the seen-set still matches reality (no phantom unread later)
        assertEquals(0, CrashLog.unreadCount(ctx))
    }
}
