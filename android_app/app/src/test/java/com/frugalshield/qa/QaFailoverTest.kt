// ============================================================
// CHAUKAS · QA STRESS-SWARM — ONNX FAILOVER (7 proofs)
// ============================================================
// The INT4 brain is absent or corrupt on the JVM test surface
// (and on real devices after a failed Play Asset Delivery fetch).
// The LAW (QA 2.3 / v2.5.1 launch-crash history): a missing or
// unloadable engine must NEVER collapse to "not a scam", never
// throw (UnsatisfiedLinkError is an Error — the guards catch
// Throwable on purpose), and never leave a broken singleton pinned.
//
// NOTE on the JVM: DecisionOnnxRunner's companion object carries a
// Handler(Looper.getMainLooper()) static — the stub throws there,
// so the whole companion fails to init (ExceptionInInitializerError,
// then NoClassDefFoundError on later touches). Both are Throwable —
// exactly what brainArmed() must swallow. These tests prove that
// law and, with the Log shadow active, the router-level degrade.
// ============================================================
package com.frugalshield.qa

import com.frugalshield.context.ShieldStore
import com.frugalshield.ml.DecisionOnnxRunner
import com.frugalshield.online.EngineMode
import com.frugalshield.online.HybridRouter
import com.frugalshield.online.KeyStoreHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class QaFailoverTest {

    private val ctx: FakeContext = QaInfra.fakeContext()

    private fun plantCorruptModel(): File {
        val dir = File(ctx.filesDir, "models").apply { mkdirs() }
        return File(dir, "decision_model_int4.onnx").apply {
            writeText("this is not an ONNX protobuf, it is hostile garbage \u0000\u0001\u0002")
        }
    }

    // ── 1. brain absent ──

    @Test
    fun brain_absent_brainArmed_is_false_no_throw() {
        QaInfra.resetShieldStore()
        QaInfra.bootShieldStore(ctx)
        assertFalse("no model file -> brain NOT armed", ShieldStore.brainArmed(ctx))
    }

    // ── 2. brain corrupt on disk ──

    @Test
    fun brain_corrupt_file_brainArmed_is_false_no_throw() {
        QaInfra.resetShieldStore()
        QaInfra.bootShieldStore(ctx)
        plantCorruptModel()
        // get() -> companion init failure (Error) OR session-less runner:
        // brainArmed must swallow BOTH and degrade to rules-only
        assertFalse("corrupt brain file must not arm the shield", ShieldStore.brainArmed(ctx))
    }

    // ── 3. repeated calls: stable, no broken singleton pinned ──

    @Test
    fun brain_repeated_calls_stable_and_never_pin_a_broken_singleton() {
        QaInfra.resetShieldStore()
        QaInfra.bootShieldStore(ctx)
        plantCorruptModel()
        repeat(50) { i ->
            assertFalse("call #$i must keep degrading to rules-only", ShieldStore.brainArmed(ctx))
        }
        // and the runner's lazy singleton must never have been constructed
        // (a pinned broken instance would poison the whole process). When the
        // companion itself failed to initialize, nothing is pinned by
        // definition — the reflective probe returns null either way.
        val pinned = runCatching {
            val companionHolder = QaReflect.staticRead(DecisionOnnxRunner::class.java, "Companion")
                ?: error("companion holder absent")
            QaReflect.readField(companionHolder, "instance")
        }.getOrNull()
        assertTrue("no runner instance may be pinned", pinned == null)
    }

    // ── 4. corrupt brain in the router: verdict degrades to rules-only ──

    @Test
    fun corrupt_model_evaluate_degrades_to_rules_only_verdict() {
        assumeTrue("needs the android.util.Log shadow (runLocal catch logs)", QaInfra.logShadowActive)
        QaInfra.resetShieldStore()
        QaInfra.bootShieldStore(ctx)
        plantCorruptModel()
        val v = HybridRouter.evaluate(ctx, "Beta main papa ka dost bol raha hoon. Rahul hospital mein hai, urgent Rs.15000 bhejo is naye number pe.")
        // the neural floor failed -> deterministic priors adjudicate (2 signals -> SUSPECT)
        assertTrue("rules-only priors must still catch the pressure scam", v.isScam)
        assertEquals(0.72f, v.probability)
        assertEquals("rules-only", v.source)
        assertEquals(HybridRouter.Path.RULES, v.path)
        // and a mild text must NOT collapse to "not a scam" with neural provenance
        val mild = HybridRouter.evaluate(ctx, "bhai 500 gpay kar dena chai ke")
        assertFalse(mild.isScam)
        assertEquals("rules-only", mild.source)
    }

    // ── 5. ONLINE engine mode with NO stored config: the local floor protects ──

    @Test
    fun online_mode_without_config_uses_the_local_floor() {
        // JVM note: MasterKey/EncryptedSharedPreferences CONSTRUCT fine here
        // (no keystore death), so the QA 3.4 wipe path is device-only; what is
        // provable on the JVM is the no-config ONLINE contract: the engine
        // stays ONLINE (nothing to wipe), the online leg is skipped, and the
        // rules-only priors still protect the user.
        QaInfra.resetShieldStore()
        QaInfra.bootShieldStore(ctx)
        KeyStoreHelper.setEngineMode(ctx, EngineMode.ONLINE)
        // NeedsNeural text (a hard rule would exit before the engine mode is
        // even consulted — the degrade contract lives on the neural route)
        val v = HybridRouter.evaluate(
            ctx,
            "Beta main papa ka dost bol raha hoon. Rahul hospital mein hai, urgent Rs.15000 bhejo is naye number pe."
        )
        val p = QaInfra.sharedPrefs()
        assertEquals("mode untouched when there was simply no config", "ONLINE", p.getString("engine_mode", null))
        assertFalse("no wipe for a store that never held a config", p.getBoolean("config_wiped", false))
        // and the verdict still came from the rules-only priors, not silence
        assertTrue("pipeline still protects in ONLINE mode without config", v.isScam)
        assertEquals(0.72f, v.probability)
        assertEquals("rules-only", v.source)
        assertEquals(HybridRouter.Path.RULES, v.path)
        // repeated evaluates stay stable (no config churn)
        repeat(10) {
            val again = HybridRouter.evaluate(ctx, "bhai 500 gpay kar dena chai ke")
            assertFalse(again.isScam)
            assertEquals("rules-only", again.source)
        }
    }

    // ── 6. rules-only mode never fabricates neural provenance ──

    @Test
    fun rules_only_never_fabricates_neural_provenance() {
        QaInfra.resetShieldStore()
        QaInfra.bootShieldStore(ctx)
        val texts = listOf(
            "CBI officer speaking. Join Skype immediately else arrest warrant today.",
            "are we still meeting for chai at 5?",
            "Update your KYC: http://45.13.22.9/sbi-kyc.apk",
            "   ",
        )
        texts.forEach { t ->
            val v = HybridRouter.evaluate(ctx, t)
            assertTrue("provenance law violated for '$t'", v.source in setOf("rules", "rules-only", "none"))
            assertEquals("no neural path without a brain: '$t'", HybridRouter.Path.RULES, v.path)
            assertTrue("probability stays honest", v.probability in 0f..1f)
        }
    }

    // ── 7. hostile engine_mode value: runCatching valueOf falls to OFFLINE ──

    @Test
    fun hostile_engine_mode_value_falls_back_offline_and_pipeline_lives() {
        QaInfra.resetShieldStore()
        QaInfra.bootShieldStore(ctx)
        ctx.getSharedPreferences("frugalshield", 0).edit().putString("engine_mode", "SPEED").apply()
        assertEquals(EngineMode.OFFLINE, KeyStoreHelper.engineMode(ctx))
        // full pipeline still works end-to-end
        val v = HybridRouter.evaluate(ctx, "KYC expire — jaldi http://sbi-kyc.example/updt karo warna account blocked")
        assertTrue(v.isScam)
        assertEquals(0.72f, v.probability)
    }
}
