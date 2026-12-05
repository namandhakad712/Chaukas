// NotificationListenerService: local-only SMS/WhatsApp/Telegram notification inspection.
// No READ_SMS (Play-Store policy safe), 100% on-device, zero network.
package com.frugalshield.service

import android.app.Notification
import android.content.Intent
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.content.Context
import android.util.Log
import com.frugalshield.context.CoercionSignalTracker
import com.frugalshield.context.RecentActivityStore
import com.frugalshield.context.ShieldStore
import com.frugalshield.context.TrustedSenderStore
import com.frugalshield.filter.BlockSenderStore
import com.frugalshield.filter.Stage1RuleEngine
import com.frugalshield.filter.Stage1Verdict
import com.frugalshield.ml.DecisionOnnxRunner
import com.frugalshield.ml.DecisionResult
import com.frugalshield.online.KeyStoreHelper
import com.frugalshield.ui.VernacularAlertOverlay
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ScamNotificationGuard : NotificationListenerService() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private lateinit var ruleEngine: Stage1RuleEngine
    private lateinit var coercionTracker: CoercionSignalTracker
    private lateinit var alertOverlay: VernacularAlertOverlay
    private var blocklistSnapshot: Set<String> = emptySet()

    override fun onCreate() {
        super.onCreate()
        // Personal blocklist snapshot at service start; refreshed when the user
        // blocks/unblocks (see AlertActionReceiver → notifies via same-process
        // re-read; NotificationListenerService is long-lived so this is enough).
        blocklistSnapshot = BlockSenderStore.snapshot(this)
        // heartbeat: armed→gone is the only brain vital — remember "was armed"
        if (java.io.File(filesDir, "models/decision_model_int4.onnx").exists()) {
            getSharedPreferences("frugalshield", MODE_PRIVATE).edit()
                .putBoolean("brain_was_armed", true).apply()
        }
        ruleEngine = Stage1RuleEngine(blocklist = blocklistSnapshot)
        coercionTracker = CoercionSignalTracker(this)
        alertOverlay = VernacularAlertOverlay(this)
    }

    override fun onDestroy() {
        // QA re-audit P1-6: destroy/rebind leaked the in-flight Job forever
        scope.cancel()
        // v2.7 QA leak fix: release the telephony listener pinned by the tracker
        // (a new one is built in onCreate on every rebind — without this each
        // destroy/reconnect cycle leaked a PhoneStateListener registration).
        runCatching { coercionTracker.unregister() }
        super.onDestroy()
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        // heartbeat: a healthy connect IS a vitals pass (works even when
        // WorkManager is dead on OEM-killed devices)
        getSharedPreferences("frugalshield", Context.MODE_PRIVATE).edit()
            .putLong("heartbeat_last_ok", System.currentTimeMillis())
            .putLong("heartbeat_last_check", System.currentTimeMillis()).apply()
        // re-read the blocklist on (re)connect: cheap, catches blocks made
        // while the service was down
        blocklistSnapshot = BlockSenderStore.snapshot(this)
        // heartbeat: armed→gone is the only brain vital — remember "was armed"
        if (java.io.File(filesDir, "models/decision_model_int4.onnx").exists()) {
            getSharedPreferences("frugalshield", MODE_PRIVATE).edit()
                .putBoolean("brain_was_armed", true).apply()
        }
        ruleEngine = Stage1RuleEngine(blocklist = blocklistSnapshot)
        Log.i(TAG, "notification guard connected; watching $WATCHED_PACKAGES")
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        // M5 (audit): blocks made from an alert must reach the RUNNING engine —
        // re-read the snapshot per post (one prefs read) and rebuild on change.
        val current = BlockSenderStore.snapshot(this)
        if (current != blocklistSnapshot) {
            blocklistSnapshot = current
            ruleEngine = Stage1RuleEngine(blocklist = current)
        }
        // Only messaging channels we care about; skip ongoing/foreground noise
        if (sbn.isOngoing) return
        val pkg = sbn.packageName ?: return
        if (pkg !in WATCHED_PACKAGES) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val big = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val body = if (big.length > text.length) big else text
        if (body.isBlank()) return

        // ---- Bharosa list first (design S17): trusted headers bypass
        // engine + model entirely — 0 ms, zero OTP false positives ----
        if (TrustedSenderStore.isTrusted(this, title)) {
            Log.d(TAG, "bharosa bypass: $pkg (${body.length} chars)")
            return
        }

        // ---- Stage 1: deterministic pre-filter (sub-2ms, main thread safe) ----
        val t0 = System.nanoTime()
        val verdict = ruleEngine.classify(body, packageName = pkg, senderHeader = title)
        val stage1Ms = (System.nanoTime() - t0) / 1_000_000.0
        if (stage1Ms > 2) Log.w(TAG, "stage1 slow: ${stage1Ms}ms")

        // inbox-lite: a user correction ("NOT A SCAM") silences this sender
        // for 30 days — the user's final word outranks the engine
        val correctedAt = getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
            .getLong("correction_" + title.lowercase(), 0L)
        if (title.isNotBlank() && correctedAt > 0 &&
            System.currentTimeMillis() - correctedAt < 30L * 24 * 3600 * 1000
        ) {
            KeyStoreHelper.bumpCounter(this, "stat_corrected_suppressed")
            Log.i(TAG, "user-corrected sender — alert suppressed")
            RecentActivityStore.append(this, "USER_CORRECTED", "correction", false)
            return
        }

        when (verdict) {
            is Stage1Verdict.Benign -> {
                KeyStoreHelper.bumpCounter(this, "stat_scanned")  // QA 2.6: benign scans count, or the risk index reads ~99 from day one
                Log.d(TAG, "S1 benign in ${stage1Ms.format(2)}ms (${body.length} chars)")  // no content in logs
            }
            is Stage1Verdict.Malicious -> {
                Log.i(TAG, "S1 malicious: ${verdict.reason}")
                recordRupees(body)
                KeyStoreHelper.bumpCounter(this, "stat_scanned")
                KeyStoreHelper.bumpCounter(this, "stat_blocked")
                RecentActivityStore.append(this, verdict.reason, "rules", true, title)
                if (!ShieldStore.quietHoursActive()) {
                    alertOverlay.show(
                        DecisionResult(
                            // QA 2.6: a rule hit is not a model probability —
                            // surface RULE MATCH, not fabricated precision
                            scamProbability = 0.95f, scamCategory = "MALICIOUS_LINK",
                            riskScore = 95f, inferenceMs = stage1Ms.toLong(), stage = "RULE MATCH"
                        ), reason = verdict.reason + " · rule match (not a model probability)", packageName = pkg, senderAddress = title
                    )
                }
            }
            is Stage1Verdict.NeedsNeural -> {
                scope.launch {
                    // HybridRouter honors the user's engine mode (offline/hybrid/
                    // online) and falls back safely on any failure. Counters are
                    // bumped inside the router (single source of truth).
                    val v = withContext(Dispatchers.Default) {
                        // QA 2.5: the router re-runs rules with the REAL (pkg, header)
                        // pair — block_addr entries now apply on the neural path too
                        com.frugalshield.online.HybridRouter.evaluate(
                            this@ScamNotificationGuard, body, pkg, title,
                        )
                    }
                    ShieldStore.bumpInferenceRuns()
                    if (v.isScam) recordRupees(body)
                    RecentActivityStore.append(this@ScamNotificationGuard, v.category, v.source, v.isScam, title)
                    if (v.isScam && !ShieldStore.quietHoursActive()) {
                        alertOverlay.show(
                            DecisionResult(
                                scamProbability = v.probability,
                                scamCategory = v.category,
                                riskScore = (v.probability * 100f).coerceIn(20f, 99f),
                                inferenceMs = v.latencyMs, stage = v.source,
                            ), reason = v.explanation, packageName = pkg, senderAddress = title
                        )
                    }
                }
            }
        }
    }

    /** Real receipt (S15): ₹ demanded by a flagged message, accumulated as a
     *  counter — the amount itself is never stored with any content. */
    private val rupeeAmount = RUPEE_REGEX

    private fun recordRupees(body: String) {
        val m = rupeeAmount.find(body) ?: return
        val amount = m.groupValues[1].replace(",", "").toIntOrNull() ?: return
        if (amount in 1..100_000_000) ShieldStore.addRupees(amount)
    }

    /** Stage 2: lazy ONNX INT4 single forward pass (off main thread). */
    private fun runStage2(body: String): DecisionResult {
        val runner = DecisionOnnxRunner.get(this)
        return try {
            runner.score(body)
        } catch (t: Throwable) {
            Log.e(TAG, "stage2 inference failed", t)
            // Frugal AI non-AI fallback: revert to rule-only verdict on model failure
            DecisionResult(
                scamProbability = if (Stage1RuleEngine.neuralPriors(body).let { it.threat && it.urgency }) 0.9f else 0.2f,
                scamCategory = "RULE_FALLBACK", riskScore = 60f, stage = "fallback"
            )
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        // track dismissal for telemetry only (on-device, never uploaded)
    }

    private fun Double.format(digits: Int) = "%.${digits}f".format(this)

    companion object {
        /** QA re-audit P2-21: \b before "rs" — "Hears 1000" is not ₹1000. */
        val RUPEE_REGEX = Regex("""(?:₹|\brs\.?)\s?([0-9][0-9,]{0,12})(?:\.[0-9]{1,2})?""", RegexOption.IGNORE_CASE)
        private const val TAG = "ScamGuard"
        val WATCHED_PACKAGES = setOf(
            "com.android.mms", "com.google.android.apps.messaging", "com.samsung.android.messaging",
            "com.whatsapp", "org.telegram.messenger", "com.truecaller", "com.facebook.orca",
            // fintech wallets — the UPI-collect trap surface (roadmap H1.2)
            "net.one97.paytm", "com.phonepe.app", "com.google.android.apps.nbu.paisa.user",
            "com.paytm.self", "com.olacabs.paytm", "net.one97.paytm.jobs",
        )
    }
}
