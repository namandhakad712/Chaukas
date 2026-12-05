// ============================================================
// CHAUKAS · QA STRESS-SWARM — LEAK AUDIT (8 proofs)
// ============================================================
// The v2.7 memory-hygiene laws, each proven against the REAL code:
//   · RecentActivityStore ledger ring evicts at 200 rows;
//   · the SEPARATE titles ring evicts at 200, honours the
//     inbox_ledger kill-switch and pruneTitles;
//   · DayStats ring evicts beyond its 30-day date window and
//     preserves hostile seeded rows (parse-soft, never destructive);
//   · HybridRouter single-flight map drains, the rate deque is
//     window-drained and budget-capped at 12/10min;
//   · ShieldStore (process-wide singleton) re-inits idempotently
//     100× — the harness RESET (appCtx null + shared prefs clear)
//     must leave zero residue;
//   · the v2.7 QA fix: CoercionSignalTracker.unregister() releases
//     its telephony handles, swallows unregister failures, and is
//     idempotent (called from ScamNotificationGuard.onDestroy).
// ============================================================
package com.frugalshield.qa

import com.frugalshield.context.DayStats
import com.frugalshield.context.RecentActivityStore
import com.frugalshield.context.ShieldStore
import com.frugalshield.context.TrustedSenderStore
import com.frugalshield.filter.BlockSenderStore
import com.frugalshield.online.HybridRouter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.ConcurrentLinkedDeque

class QaLeakAuditTest {

    private val ctx: FakeContext = QaInfra.fakeContext()

    private fun dayKey(daysAgo: Long): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(System.currentTimeMillis() - daysAgo * 86_400_000L))

    // ── 1. ledger ring: 200-row eviction ──

    @Test
    fun ledger_ring_evicts_beyond_200_rows() {
        QaInfra.resetShieldStore()
        RecentActivityStore.clear(ctx)
        repeat(300) { i -> RecentActivityStore.append(ctx, "CAT_$i", "rules", i % 2 == 0, null) }
        val rows = RecentActivityStore.readAll(ctx)
        assertEquals("ledger ring caps at 200", 200, rows.size)
        // newest-last storage: the OLDEST 100 appends must be gone
        assertNull("oldest rows evicted", rows.firstOrNull { it.category == "CAT_0" })
        assertNotNull("newest rows kept", rows.lastOrNull { it.category == "CAT_299" })
        // and the ring is intact: 200 consecutive tails
        assertEquals("CAT_299", rows.last().category)
        assertEquals("CAT_100", rows.first().category)
    }

    // ── 2. titles ring: cap, kill-switch, prune ──

    @Test
    fun titles_ring_cap_kill_switch_and_prune_titles() {
        QaInfra.resetShieldStore()
        RecentActivityStore.clear(ctx)
        // NOTE: the titles ring is keyed by row timestamp — appends inside the
        // SAME millisecond collapse into one map slot (observed, real code
        // behavior). Space the appends so every row gets its own millisecond.
        repeat(250) { i ->
            RecentActivityStore.append(ctx, "OTP_TRAP", "rules", true, "title-$i")
            Thread.sleep(2)
        }
        assertEquals("titles ring caps at 200", 200, RecentActivityStore.readTitles(ctx).size)
        assertNull("oldest title evicted", RecentActivityStore.readTitles(ctx).entries.firstOrNull { it.value == "title-0" })

        // SPEC-v2.3 kill-switch: inbox_ledger=false silences title capture
        ctx.getSharedPreferences("frugalshield", 0).edit().putBoolean("inbox_ledger", false).apply()
        RecentActivityStore.append(ctx, "OTP_TRAP", "rules", true, "secret-title")
        assertFalse(
            "kill-switch must gate title capture",
            RecentActivityStore.readTitles(ctx).values.any { it.contains("secret-title") }
        )
        ctx.getSharedPreferences("frugalshield", 0).edit().putBoolean("inbox_ledger", true).apply()

        // pruneTitles keeps only the requested ts rows
        val keep = RecentActivityStore.readTitles(ctx).keys.take(5).toSet()
        RecentActivityStore.pruneTitles(ctx, keep)
        assertEquals(5, RecentActivityStore.readTitles(ctx).size)
        RecentActivityStore.clear(ctx)
    }

    // ── 3. DayStats ring: the 30-day date-window eviction law ──

    @Test
    fun daystats_ring_30_day_window_eviction() {
        QaInfra.resetShieldStore()
        // variant A: 30 recent rows WITH today + 10 ancient -> exactly 30 kept
        seedRing((0L..29L).map { dayKey(it) } + (31L..40L).map { dayKey(it) })
        DayStats.bump(ctx, 0)
        var rows = DayStats.read(ctx)
        assertEquals("ring stays at the 30-date law", 30, rows.size)
        assertTrue("ancient rows evicted", rows.none { it.date == dayKey(40L) })
        assertTrue("today still present", rows.any { it.date == dayKey(0L) })

        // variant B: 20 recent rows, no today -> bump adds today -> 21 rows,
        // all inside the window (the date window, not a count cap, is the law)
        QaInfra.clearAllPrefs()
        seedRing((1L..20L).map { dayKey(it) } + (31L..35L).map { dayKey(it) })
        DayStats.bump(ctx, 1)
        rows = DayStats.read(ctx)
        assertEquals("today joined the ring", 21, rows.size)
        assertTrue("window pruning removed the ancient seed", rows.none { it.date == dayKey(31L) })
        assertEquals("bump(field=1) hit today", 1, rows.first { it.date == dayKey(0L) }.blocked)
    }

    // ── 4. hostile DayStats rows: parse-soft, never destructive ──

    @Test
    fun daystats_hostile_rows_parse_and_preserve() {
        QaInfra.resetShieldStore()
        val recent = dayKey(5L)
        // 1-field garbage, 3-field short row, and a NEGATIVE seeded row
        QaInfra.sharedPrefs().map["ds_ring"] = "garbage|short:row|$recent:-5:0:0"
        var rows = DayStats.read(ctx)
        assertEquals("malformed rows dropped", 1, rows.size)
        assertEquals("hostile negative row parses faithfully", -5, rows[0].scanned)
        // a bump must not destroy the hostile row — it only touches today
        DayStats.bump(ctx, 0)
        rows = DayStats.read(ctx)
        assertEquals(2, rows.size)
        assertEquals("seeded -5 survives writes", -5, rows.first { it.date == recent }.scanned)
        assertEquals(1, rows.first { it.date == dayKey(0L) }.scanned)
        // and a legacy row with overlong fields never crashes the reader
        QaInfra.sharedPrefs().map["ds_ring"] = "2026-01-01:1:2:3:4:5:6"
        assertEquals(1, DayStats.read(ctx).size)
    }

    // ── 5. HybridRouter single-flight + rate deque laws ──

    @Test
    fun singleflight_drained_and_rate_deque_window_bounded() {
        // after the 12k heavy run every in-flight sentinel must be drained
        val heavy = QaHeavyRunState.run
        val inFlight = QaReflect.readField(HybridRouter, "inFlight") as ConcurrentHashMap<*, *>
        assertTrue("single-flight map must drain after the run", inFlight.isEmpty())

        val callTimes = QaReflect.readField(HybridRouter, "callTimes") as ConcurrentLinkedDeque<Long>
        val note = QaReflect.invokePrivate(HybridRouter, "noteOnlineCall")
        val allow = QaReflect.invokePrivate(HybridRouter, "allowOnlineCall")

        // 1000 fresh online-call notes -> the 12/10min budget is hard-denied
        repeat(1000) { note.invoke(HybridRouter) }
        assertEquals("budget cap denies call #13..", false, allow.invoke(HybridRouter))

        // stale entries (11 min old) are drained by the window law, not carried
        callTimes.clear()
        repeat(12) { callTimes.add(System.currentTimeMillis() - 11 * 60_000L) }
        assertEquals("window drain revives the budget", true, allow.invoke(HybridRouter))
        assertTrue("drained deque must be empty", callTimes.isEmpty())

        // exactly RATE_MAX_CALLS pass, the next is denied
        repeat(12) { note.invoke(HybridRouter) }
        assertEquals(false, allow.invoke(HybridRouter))
        assertEquals(12, callTimes.size)
        callTimes.clear()
        kotlin.io.println("heavy run walls: eval=${heavy.evaluateWallMs}ms stores=${heavy.storesWallMs}ms")
    }

    // ── 6. ShieldStore 100× re-init idempotence (singleton RESET) ──

    @Test
    fun shieldstore_100x_reinit_idempotence() {
        repeat(100) {
            QaInfra.resetShieldStore()
            QaInfra.bootShieldStore(ctx)
            assertEquals("alarm default", true, ShieldStore.notifAlarm)
            assertEquals("quiet default", false, ShieldStore.notifQuiet)
            assertEquals("rupees default", 0, ShieldStore.rupeesFlagged)
            assertEquals("inference default", 0, ShieldStore.infRuns)
            assertEquals("schema stamped once", 1, QaInfra.sharedPrefs().getInt("schema_version", -1))
        }
        // the idempotence guard (QA 2.2): booting with the SAME context must be
        // a no-op — zero pref writes, zero state drift
        QaInfra.bootShieldStore(ctx)
        val snapshot = QaInfra.sharedPrefs().map.toMap()
        repeat(100) { QaInfra.bootShieldStore(ctx) }
        assertEquals("same-context re-boot writes nothing", snapshot, QaInfra.sharedPrefs().map.toMap())
        assertEquals(true, ShieldStore.notifAlarm)
    }

    // ── 7. counters: single source of truth across the heavy run ──

    @Test
    fun heavy_run_counters_single_source_of_truth() {
        val heavy = QaHeavyRunState.run
        assertEquals("stat_scanned == traffic, no double-count", 12_000, heavy.scanned)
        assertEquals("stat_blocked == flagged verdicts", heavy.rows.count { it.isScam }, heavy.blocked)
        assertEquals("DayStats mirror agrees with lifetime counters", heavy.scanned, heavy.dayScanned)
        assertEquals("ledger ring held the load", 200, heavy.ledgerRows)
        assertTrue("titles ring held the load", heavy.titleRows <= 200)
    }

    // ── 8. the v2.7 fix: tracker unregister releases + idempotent ──

    @Test
    fun coercion_tracker_unregister_releases_and_is_idempotent() {
        // a tracker that "registered" (fabricated handles via naked instances,
        // because stub constructors throw) must release them exactly once and
        // survive repeated unregister calls — ScamNotificationGuard.onDestroy
        // calls this on every rebind cycle
        repeat(50) {
            val tracker = QaUnsafe.naked(com.frugalshield.context.CoercionSignalTracker::class.java)
            QaReflect.writeField(tracker, "context", ctx)
            QaReflect.writeField(tracker, "telephonyManager", QaUnsafe.naked(android.telephony.TelephonyManager::class.java))
            QaReflect.writeField(tracker, "telephonyCallback", QaUnsafe.naked(android.telephony.TelephonyCallback::class.java))
            QaReflect.writeField(tracker, "phoneStateListener", QaUnsafe.naked(android.telephony.PhoneStateListener::class.java))

            // the stub TelephonyManager methods throw "Stub!" — unregister must
            // swallow that (fail-safe law) and still release ALL handles
            tracker.unregister()
            assertNull("telephonyManager released", QaReflect.readField(tracker, "telephonyManager"))
            assertNull("telephonyCallback released", QaReflect.readField(tracker, "telephonyCallback"))
            assertNull("phoneStateListener released", QaReflect.readField(tracker, "phoneStateListener"))

            // idempotent: a second call on the released tracker is a safe no-op
            tracker.unregister()
            assertNull(QaReflect.readField(tracker, "telephonyManager"))
        }
        // never-registered tracker: unregister must not throw either
        val bare = QaUnsafe.naked(com.frugalshield.context.CoercionSignalTracker::class.java)
        QaReflect.writeField(bare, "context", ctx)
        bare.unregister()
        assertNull(QaReflect.readField(bare, "telephonyManager"))
    }

    private fun seedRing(dates: List<String>) {
        QaInfra.sharedPrefs().map["ds_ring"] =
            dates.joinToString("|") { d -> "$d:1:0:0" }
    }
}
