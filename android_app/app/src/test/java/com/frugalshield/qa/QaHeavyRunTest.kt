// ============================================================
// CHAUKAS · QA STRESS-SWARM — HEAVY RUN (12,000 deterministic SMS)
// ============================================================
// The v2.7 acceptance workload: the FULL offline pipeline —
// Stage-1 rules -> HybridRouter (OFFLINE mode: no model file on
// disk, so the neural floor degrades to deterministic rules-priors,
// exactly the shipped default install) -> Honest counters -> the
// Guard's store rides (ledger ring, titles ring, DayStats ring,
// inference-run and ₹ receipt counters) — for 12,000 messages.
//
// Result law pinned from the code's ACTUAL semantics (prior-run
// alignment lessons):
//   · low-signal text exits via Stage1-Benign at probability 0.02
//     (NOT the rules-only 0.15 — that one belongs to NeedsNeural
//     messages with <2 priors);
//   · hard rule hits: 0.99, path RULES;
//   · natural-language pressure (>=2 priors): rules-only SUSPECT
//     0.72 with a real scam family category;
//   · stat_scanned bumps exactly once per evaluate() — 12000 total.
// ============================================================
package com.frugalshield.qa

import com.frugalshield.context.DayStats
import com.frugalshield.context.RecentActivityStore
import com.frugalshield.context.ShieldStore
import com.frugalshield.filter.Stage1RuleEngine
import com.frugalshield.online.HybridRouter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** One heavy run, executed at most once and shared by all four tests. */
object QaHeavyRunState {

    const val N = 12_000

    data class Row(
        val bucket: QaCorpus.Bucket,
        val templateId: String,
        val isScam: Boolean,
        val probability: Float,
        val category: String,
        val path: HybridRouter.Path,
        val source: String,
    )

    data class RunResult(
        val rows: List<Row>,
        val evaluateWallMs: Long,   // 12k evaluate loop, AFTER warmup
        val storesWallMs: Long,     // guard-mirror store rides + appends, same loop
        val totalWallMs: Long,
        val scanned: Int,
        val blocked: Int,
        val inferenceRuns: Int,
        val rupeesFlagged: Int,
        val ledgerRows: Int,
        val titleRows: Int,
        val dayRows: Int,
        val dayScanned: Int,
        val dayBlocked: Int,
        val dayRupees: Int,
    )

    val run: RunResult by lazy { execute() }

    private fun execute(): RunResult {
        QaInfra.resetShieldStore()
        val ctx = QaInfra.fakeContext()
        QaInfra.bootShieldStore(ctx)

        val corpus = QaCorpus.smsCorpus(N)
        val rows = ArrayList<Row>(N)

        // JIT warmup on the same templates (excluded from every wall clock),
        // then a FULL reset so the measured run starts from a clean install
        repeat(300) { i ->
            val m = corpus[i % corpus.size]
            HybridRouter.evaluate(ctx, m.text, m.pkg, m.sender)
        }
        QaInfra.resetShieldStore()
        QaInfra.bootShieldStore(ctx)

        val t0 = System.nanoTime()
        var storeNanos = 0L
        for (i in 0 until N) {
            val m = corpus[i]
            val v = HybridRouter.evaluate(ctx, m.text, m.pkg, m.sender)
            // ── the Guard's mirror: ScamNotificationGuard.onNotificationPosted ──
            val s0 = System.nanoTime()
            when {
                m.bucket == QaCorpus.Bucket.SCAM_HARD -> {
                    // S1 Malicious branch: record receipt + append + alert
                    val rupee = ScamNotificationGuardShim.RUPEE.find(m.text)
                    if (rupee != null) ShieldStore.addRupees(rupee.groupValues[1].replace(",", "").toInt())
                    RecentActivityStore.append(ctx, v.category, v.source, true, m.sender ?: "chat-$i")
                }
                // the neural arm runs ONLY for messages the engine routed to
                // Stage-2 (on this offline install: source "rules-only"). A
                // Stage1-Benign junk verdict (source "rules", 0.02) never
                // reaches the Guard's NeedsNeural scope — no bump, no append.
                v.source == "rules-only" -> {
                    ShieldStore.bumpInferenceRuns()
                    if (v.isScam) {
                        val rupee = ScamNotificationGuardShim.RUPEE.find(m.text)
                        if (rupee != null) ShieldStore.addRupees(rupee.groupValues[1].replace(",", "").toInt())
                    }
                    RecentActivityStore.append(ctx, v.category, v.source, v.isScam, m.sender ?: "chat-$i")
                }
                // Stage1-Benign (0.02): scanned was already counted by the
                // router; the Guard does nothing further
            }
            storeNanos += System.nanoTime() - s0
            rows.add(Row(m.bucket, m.id, v.isScam, v.probability, v.category, v.path, v.source))
        }
        val totalNanos = System.nanoTime() - t0

        val scanned = KeyStoreCounter.read(ctx, "stat_scanned")
        val blocked = KeyStoreCounter.read(ctx, "stat_blocked")
        val day = DayStats.last(ctx, 1)
        return RunResult(
            rows = rows,
            evaluateWallMs = (totalNanos - storeNanos) / 1_000_000,
            storesWallMs = storeNanos / 1_000_000,
            totalWallMs = totalNanos / 1_000_000,
            scanned = scanned,
            blocked = blocked,
            inferenceRuns = ShieldStore.infRuns,
            rupeesFlagged = ShieldStore.rupeesFlagged,
            ledgerRows = RecentActivityStore.readAll(ctx).size,
            titleRows = RecentActivityStore.readTitles(ctx).size,
            dayRows = DayStats.read(ctx).size,
            dayScanned = day.scanned,
            dayBlocked = day.blocked,
            dayRupees = day.rupees,
        )
    }
}

/** The Guard's rupee extractor, copied verbatim (regex is a public companion val there). */
object ScamNotificationGuardShim {
    val RUPEE = com.frugalshield.service.ScamNotificationGuard.RUPEE_REGEX
}

object KeyStoreCounter {
    fun read(ctx: android.content.Context, key: String): Int =
        com.frugalshield.online.KeyStoreHelper.counter(ctx, key)
}

class QaHeavyRunTest {

    private val run: QaHeavyRunState.RunResult get() = QaHeavyRunState.run

    // ── 1. the 12k pipeline run itself: no throw, sane law, wall-time bar ──

    @Test
    fun heavy_run_12k_pipeline_no_throw_and_wall_under_2s() {
        assertEquals("every message produced exactly one verdict", 12_000, run.rows.size)
        // prior-run result bar: 12k messages green in <2s wall on the JVM
        assertTrue(
            "evaluate loop too slow: ${run.evaluateWallMs}ms (stores: ${run.storesWallMs}ms, total: ${run.totalWallMs}ms)",
            run.evaluateWallMs < 2_000
        )
        assertTrue("total run too slow: ${run.totalWallMs}ms", run.totalWallMs < 3_000)
    }

    // ── 2. verdict LAW per corpus bucket (the 0.02 / 0.15 / 0.72 / 0.99 alignment) ──

    @Test
    fun heavy_run_verdict_law_matches_stage1_semantics() {
        val rows = run.rows
        // Stage1-Benign exits at 0.02, source "rules" (NOT rules-only 0.15)
        rows.filter { it.bucket == QaCorpus.Bucket.BENIGN_TXN || it.bucket == QaCorpus.Bucket.BENIGN_CHAT }
            .forEach {
                assertFalse("benign must never flag: ${it.templateId}", it.isScam)
                assertEquals("Stage1-Benign law (0.02) violated by ${it.templateId}", 0.02f, it.probability)
                assertEquals("Stage1-Benign source law violated by ${it.templateId}", "rules", it.source)
                assertEquals(HybridRouter.Path.RULES, it.path)
            }
        // hard-malicious: instant 0.99 rule hit
        rows.filter { it.bucket == QaCorpus.Bucket.SCAM_HARD }.forEach {
            assertTrue(it.isScam)
            assertEquals("hard-malicious 0.99 law violated by ${it.templateId}", 0.99f, it.probability)
            assertEquals(HybridRouter.Path.RULES, it.path)
        }
        // natural-language pressure (>=2 priors): rules-only SUSPECT 0.72, real family
        rows.filter { it.bucket == QaCorpus.Bucket.SCAM_PRESSURE }.forEach {
            assertTrue("pressure must suspect: ${it.templateId}", it.isScam)
            assertEquals("rules-only SUSPECT law (0.72) violated by ${it.templateId}", 0.72f, it.probability)
            assertEquals("rules-only", it.source)
            assertTrue("suspect needs a real family: ${it.category}", it.category != "BENIGN")
        }
        // neural-mild (<2 priors): rules-only benign at 0.15 — the OTHER benign exit
        rows.filter { it.bucket == QaCorpus.Bucket.NEURAL_MILD }.forEach {
            assertFalse("mild must not flag: ${it.templateId}", it.isScam)
            assertEquals("rules-only benign law (0.15) violated by ${it.templateId}", 0.15f, it.probability)
            assertEquals("rules-only", it.source)
        }
        // junk: defined verdict, never hard-flagged, no fabricated neural provenance
        rows.filter { it.bucket == QaCorpus.Bucket.JUNK }.forEach {
            assertTrue("probability must be in [0,1]", it.probability in 0f..1f)
            assertTrue("junk must stay RULES-routed", it.path == HybridRouter.Path.RULES)
        }
    }

    // ── 3. sane distribution + honest counters ──

    @Test
    fun heavy_run_distribution_and_honest_counters() {
        val rows = run.rows
        val benign = rows.count { !it.isScam }
        val scam = rows.count { it.isScam }
        assertTrue("sane distribution needs mostly benign traffic", benign > 6_000)
        assertTrue("sane distribution must still catch scams", scam in 1_000..4_000)

        // counters: stat_scanned bumps exactly ONCE per evaluate — 12000
        assertEquals("stat_scanned drift", 12_000, run.scanned)
        assertEquals("stat_blocked drift", scam, run.blocked)
        // inference runs = exactly the traffic routed to Stage-2
        val routedToStage2 = run.rows.count { it.source == "rules-only" }
        assertEquals("inference runs = routed-to-Stage-2 only", routedToStage2, run.inferenceRuns)
        assertTrue("sane stage-2 share", routedToStage2 in 3_000..6_000)

        // the ₹ receipt law: 480 pressure-hinglish msgs × Rs.15000
        assertEquals("₹ receipt total", 7_200_000, run.rupeesFlagged)
        assertEquals("DayStats ₹ for today", 7_200_000, run.dayRupees)
    }

    // ── 4. store rings stay bounded under load ──

    @Test
    fun heavy_run_store_rings_stay_bounded() {
        assertEquals("ledger ring capped at 200", 200, run.ledgerRows)
        assertTrue("titles ring capped at 200", run.titleRows <= 200)
        assertTrue("DayStats ring stays inside the date window", run.dayRows <= 31)
        assertEquals("DayStats scanned = traffic", 12_000, run.dayScanned)
        assertEquals("DayStats blocked = flagged", run.blocked, run.dayBlocked)
        // pure Stage-1 scale latency law (12k classify, sub-2ms per message)
        val engine = Stage1RuleEngine()
        repeat(500) { engine.classify("warmup text for the latency law") }
        val t0 = System.nanoTime()
        repeat(1_000) { engine.classify("HDFCBK: Rs.4,500 debited from a/c XX1234 towards UPI/ZOMATO. Ref no 123456789012.") }
        val perMs = (System.nanoTime() - t0) / 1_000.0 / 1e6
        assertTrue("stage1 latency law broken: $perMs ms/msg", perMs < 2.0)
    }
}
