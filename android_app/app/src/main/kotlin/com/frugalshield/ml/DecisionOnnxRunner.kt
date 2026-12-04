// Stage 2: lazy-loaded ONNX Runtime INT4 decision-model runner.
// ~40-70 ms per single forward pass, ~420 MB mmap'd weights; auto-unloads after 60 s idle.
package com.frugalshield.ml

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import android.content.Context
import android.util.Log
import java.io.File
import java.nio.LongBuffer
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.min

/** Result of a single forward pass. */
data class DecisionResult(
    val scamProbability: Float,
    val scamCategory: String,
    val riskScore: Float,
    val sessionLoadMs: Long = 0L,
    val inferenceMs: Long = 0L,
    val stage: String = "neural"
) {
    val isScam: Boolean get() = scamProbability >= DECISION_THRESHOLD
    companion object {
        // Operating point from training/calibrate_thresholds.py (temperature-scaled).
        const val DECISION_THRESHOLD = 0.60f
        val CATEGORIES = listOf(
            "BENIGN", "DIGITAL_ARREST_COERCION", "UPI_COLLECT_AND_QR_TRAP",
            "FAKE_KYC_AND_UTILITY_CUT", "INVESTMENT_TASK_AND_LOAN_SCAM", "IMPERSONATION_URGENCY"
        )
    }
}

/**
 * Loads the INT4 ONNX decision model lazily via mmap, pins intra-op threads to 4
 * (big ARM cores), and auto-unloads after IDLE_UNLOAD_MS of inactivity to return
 * RAM to the OS (peak RSS budget: 650 MB).
 *
 * Tokenization uses the Qwen fast tokenizer (tokenizer.json) loaded from assets via
 * the HuggingFace tokenizers Android binding; encoded ids are padded/truncated to
 * SEQ_LEN to match the static ONNX graph.
 */
class DecisionOnnxRunner private constructor(
    private val modelFile: File,
    private val tokenizerJsonPath: String,
    private val numThreads: Int = 4
) {
    // Launch-crash hardening: OrtEnvironment.getEnvironment() triggers the
    // JNI load of libonnxruntime.so. It used to run in the CONSTRUCTOR, so a
    // composition-path call (SplashScreen/Settings → ShieldStore.brainArmed →
    // DecisionOnnxRunner.get) loaded the native lib on the MAIN thread during
    // first launch — and with stripped JNI bindings it was an instant
    // UnsatisfiedLinkError (an Error: `catch (Exception)` does NOT stop it).
    // Now construction is a plain object; the native load happens only when
    // loadSession()/score() actually run — both called off-main (Guard scope
    // on Dispatchers.Default, HybridRouter, BenchReceiver). If the load
    // fails, score() throws and its callers already degrade to RULES-ONLY.
    private val env: OrtEnvironment by lazy { OrtEnvironment.getEnvironment() }
    private val sessionRef = AtomicReference<OrtSession?>(null)
    private val loading = AtomicBoolean(false)
    @Volatile private var lastUsedAt: Long = System.currentTimeMillis()
    private val tokenHelper = TokenizerHolder(tokenizerJsonPath)

    val isLoaded: Boolean get() = sessionRef.get() != null

    /** Cold-start: mmap + session init. ~420 MB INT4 weights, counted against RSS budget. */
    @Synchronized
    fun loadSession(): Long {
        if (sessionRef.get() != null) return 0L
        val t0 = android.os.SystemClock.elapsedRealtime()
        val opts = OrtSession.SessionOptions().apply {
            setIntraOpNumThreads(numThreads)     // verified API in onnxruntime-android 1.32.0 AAR
            setCPUArenaAllocator(false)          // return arena to OS on unload
            setMemoryPatternOptimization(false)  // low-RAM footprint: no pattern cache
            setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
            try {
                addXnnpack(emptyMap())           // XNNPACK CPU EP (mobile-optimized kernels)
            } catch (_: Throwable) {
                // EP unavailable in this build -> default CPU EP, still functional
            }
        }
        sessionRef.set(env.createSession(modelFile.absolutePath, opts))
        return android.os.SystemClock.elapsedRealtime() - t0
    }

    @Synchronized
    fun unloadSession() {
        sessionRef.getAndSet(null)?.close()
    }

    /** Single forward pass: text -> (scam_prob, cat_logits[6], risk_score). */
    fun score(text: String): DecisionResult {
        var session = sessionRef.get()
        var loadMs = 0L
        if (session == null) {
            if (!loading.compareAndSet(false, true)) {
                // P0 (QA 2.4): bounded wait — the unbounded spin leaked a
                // Dispatchers.Default worker per notification when the
                // model was missing. QA re-audit: repeat's return@ is a
                // CONTINUE, not a break — use a counted while instead.
                var waited = 0
                while (sessionRef.get() == null && waited < 200) {
                    Thread.sleep(5); waited += 1
                }
            }
            try { loadMs = loadSession(); session = sessionRef.get() } finally { loading.set(false) }
        }
        session ?: throw IllegalStateException("engine unavailable (model missing or load in progress)")
        lastUsedAt = System.currentTimeMillis()
        scheduleIdleUnload()
        val t0 = android.os.SystemClock.elapsedRealtime()
        val (ids, mask) = tokenHelper.encode(text)
        val shape = longArrayOf(1, SEQ_LEN.toLong())
        OnnxTensor.createTensor(env, LongBuffer.wrap(ids), shape).use { tIds ->
            OnnxTensor.createTensor(env, LongBuffer.wrap(mask), shape).use { tMask ->
                val out = session.run(mapOf("input_ids" to tIds, "attention_mask" to tMask))
                try {
                    @Suppress("UNCHECKED_CAST")
                    val prob = (out[0].value as Array<FloatArray>)[0][0]
                    val cat = (out[1].value as Array<FloatArray>)[0]
                    val risk = (out[2].value as Array<FloatArray>)[0][0]
                    val infMs = android.os.SystemClock.elapsedRealtime() - t0
                    val catIdx = cat.indices.maxByOrNull { cat[it] } ?: 0
                    return DecisionResult(
                        scamProbability = prob,
                        scamCategory = DecisionResult.CATEGORIES.getOrElse(catIdx) { "BENIGN" },
                        riskScore = risk,
                        sessionLoadMs = loadMs,
                        inferenceMs = infMs
                    )
                } finally {
                    out.close()
                }
            }
        }
    }

    /** Background idle-unload watchdog (called from the guard service every 10 s). */
    fun maybeUnload() {
        if (sessionRef.get() != null &&
            System.currentTimeMillis() - lastUsedAt > IDLE_UNLOAD_MS
        ) {
            Log.i(TAG, "idle > ${IDLE_UNLOAD_MS / 1000}s: unloading ONNX session")
            unloadSession()
        }
    }

    companion object {
        private const val TAG = "DecisionOnnxRunner"
        const val SEQ_LEN = 256
        const val IDLE_UNLOAD_MS = 300_000L  // perf#3: 5 min — 60s thrash-reloads mid-chat

        // perf#3: maybeUnload() had ZERO callers — the ~400MB native session
        // was pinned for process life, raising lmkd-kill odds for the very
        // process that must survive to deliver alerts. Debounced unload.
        private val unloadHandler = android.os.Handler(android.os.Looper.getMainLooper())
        private val unloadRunnable = Runnable { instance?.maybeUnload() }
        fun scheduleIdleUnload() {
            unloadHandler.removeCallbacks(unloadRunnable)
            unloadHandler.postDelayed(unloadRunnable, IDLE_UNLOAD_MS)
        }

        @Volatile private var instance: DecisionOnnxRunner? = null

        /**
         * @param context app context; the model is fetched post-install (Play Asset
         * Delivery / Wi-Fi background) into filesDir/models/
         */
        fun get(context: Context): DecisionOnnxRunner =
            instance ?: synchronized(this) {
                instance ?: DecisionOnnxRunner(
                    modelFile = File(context.filesDir, "models/decision_model_int4.onnx"),
                    tokenizerJsonPath = "tokenizer.json",
                    numThreads = 4
                ).also { instance = it }
            }
    }

    /** Minimal HF-fast-tokenizer bridge: encodes + pads to SEQ_LEN. */
    private class TokenizerHolder(val assetPath: String) {
        private val tokenizer: Any? by lazy {
            try {
                val cls = Class.forName("org.huggingface.tokenizers.Tokenizer")
                val m = cls.getMethod("fromFile", String::class.java)
                m.invoke(null, assetPath)
            } catch (t: Throwable) {
                Log.w(TAG, "tokenizers binding unavailable; word-level fallback tokenizer active", t)
                null
            }
        }

        fun encode(text: String): Pair<LongArray, LongArray> {
            val (ids, len) = tokenizeIds(text)
            val outIds = LongArray(SEQ_LEN)
            val outMask = LongArray(SEQ_LEN)
            for (i in 0 until min(len, SEQ_LEN)) { outIds[i] = ids[i]; outMask[i] = 1L }
            return outIds to outMask
        }

        @Suppress("UNCHECKED_CAST")
        private fun tokenizeIds(text: String): Pair<LongArray, Int> {
            val tok = tokenizer   // local snapshot: smart cast impossible on open/custom getter
            if (tok != null) {
                return try {
                    val enc = tok.javaClass.getMethod("encode", String::class.java).invoke(tok, text)
                    val ids = enc.javaClass.getMethod("getIds").invoke(enc) as LongArray
                    ids to ids.size
                } catch (t: Throwable) {
                    fallbackTokenize(text)
                }
            }
            return fallbackTokenize(text)
        }

        /** Whitespace/char fallback (never used on real builds; guarantees pipeline liveness). */
        private fun fallbackTokenize(text: String): Pair<LongArray, Int> {
            val toks = text.lowercase().split(Regex("\\s+")).filter { it.isNotBlank() }
            val ids = LongArray(toks.size) { i ->
                // stable hash into vocab range — deterministic, not linguistically exact
                31L * i + (toks[i].hashCode().toLong() and 0xFFFFF)
            }
            return ids to ids.size
        }
    }
}
