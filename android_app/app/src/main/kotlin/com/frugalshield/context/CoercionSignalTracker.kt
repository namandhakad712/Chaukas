// Behavioral coercion multiplier: boosts risk when a risky notification coincides with
// an active voice/WhatsApp call + UPI/banking app foreground (live "digital arrest" and
// remote screen-share scams). All detection is local; nothing leaves the device.
package com.frugalshield.context

import android.app.usage.UsageStatsManager
import android.content.ComponentName
import android.content.Context
import android.telecom.TelecomManager
import android.telephony.TelephonyCallback
import android.telephony.TelephonyManager
import android.util.Log
import com.frugalshield.ml.DecisionResult
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

class CoercionSignalTracker(private val context: Context) {

    private val activeCall = AtomicBoolean(false)
    private val screenShareLikely = AtomicBoolean(false)
    private var lastForegroundBankApp: Long = 0L
    private val telecomManager = context.getSystemService(TelecomManager::class.java)

    // ---- foreground UPI/banking app detection (usage stats permission granted at setup) ----
    private val usageStats by lazy { context.getSystemService(UsageStatsManager::class.java) }
    private val bankPackages = setOf(
        "net.one97.paytm", "com.google.android.apps.nbu.paisa.user", "com.phonepe.app",
        "in.org.npci.upiapp", "com.csam.icici.bank.imobile", "com.SBI.in", "com.sbi.lotusintouch",
        "com.snapwork.hdfc", "com.axis.mobile", "com.olacustomer", "com.amazon.mShop.android.shopping"
    )

    init {
        listenCallState()
    }

    // v2.7 QA leak fix: keep the registered callback handles so the Guard can
    // release them in onDestroy — a rebind used to leak a telephony listener
    // (pinned to this service instance) on every destroy/reconnect cycle.
    private var telephonyManager: TelephonyManager? = null
    private var telephonyCallback: TelephonyCallback? = null
    @Suppress("DEPRECATION") private var phoneStateListener: android.telephony.PhoneStateListener? = null

    /** Idempotent release of the telephony listener; safe to call from onDestroy. */
    fun unregister() {
        try {
            val tm = telephonyManager ?: return
            telephonyCallback?.let { tm.unregisterTelephonyCallback(it) }
            @Suppress("DEPRECATION")
            phoneStateListener?.let { tm.listen(it, android.telephony.PhoneStateListener.LISTEN_NONE) }
        } catch (t: Throwable) {
            Log.w(TAG, "telephony unregister skipped", t)
        } finally {
            telephonyCallback = null
            phoneStateListener = null
            telephonyManager = null
        }
    }

    private fun listenCallState() {
        try {
            val tm = context.getSystemService(TelephonyManager::class.java) ?: return
            telephonyManager = tm
            if (android.os.Build.VERSION.SDK_INT >= 31) {
                val cb = object : TelephonyCallback(), TelephonyCallback.CallStateListener {
                    override fun onCallStateChanged(state: Int) {
                        activeCall.set(state != TelephonyManager.CALL_STATE_IDLE)
                    }
                }
                telephonyCallback = cb
                tm.registerTelephonyCallback(context.mainExecutor, cb)
            } else {
                @Suppress("DEPRECATION")
                val l = object : android.telephony.PhoneStateListener() {
                    @Deprecated("deprecated in API 31")
                    override fun onCallStateChanged(state: Int, phoneNumber: String?) {
                        activeCall.set(state != TelephonyManager.CALL_STATE_IDLE)
                    }
                }
                phoneStateListener = l
                tm.listen(l, android.telephony.PhoneStateListener.LISTEN_CALL_STATE)
                activeCall.set(tm.callState != TelephonyManager.CALL_STATE_IDLE)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "telephony callback unavailable", t)
        }
    }

    /**
     * Digital-arrest coercion pattern: scammy notification arriving WHILE the user is on a
     * call and/or a UPI app is coming to the foreground (scammer walking victim through
     * a transfer). Multiplies risk by up to 1.25x and escalates priority.
     */
    fun applyCoercionMultiplier(result: DecisionResult): DecisionResult {
        if (!result.isScam) return result
        val onCall = activeCall.get() || (telecomManager?.isInCall() == true)
        val bankForegroundRecently = isBankAppForegroundRecently()
        var boost = 1.0f
        if (onCall) boost += 0.15f
        if (bankForegroundRecently) boost += 0.10f
        val escalated = (result.scamProbability * boost).coerceAtMost(0.99f)
        val risk = (result.riskScore * boost).coerceAtMost(100f)
        return if (boost > 1.0f) {
            Log.w(TAG, "COERCION CONTEXT: onCall=$onCall bankFg=$bankForegroundRecently " +
                "prob ${result.scamProbability} -> $escalated")
            result.copy(scamProbability = escalated, riskScore = risk)
        } else result
    }

    private fun isBankAppForegroundRecently(windowMs: Long = 30_000): Boolean {
        try {
            val now = System.currentTimeMillis()
            val stats = usageStats?.queryUsageStats(
                UsageStatsManager.INTERVAL_BEST, now - windowMs, now
            ) ?: return false
            return stats.any { it.packageName in bankPackages && it.lastTimeUsed > now - windowMs }
        } catch (t: Throwable) {
            return false
        }
    }

    /** Mark screen-share-likely when a known remote-support app enters foreground. */
    fun onForegroundPackage(pkg: String?) {
        if (pkg == null) return
        if (pkg in bankPackages) lastForegroundBankApp = System.currentTimeMillis()
        if (pkg in SCREEN_SHARE_PACKAGES) screenShareLikely.set(true)
    }

    companion object {
        private const val TAG = "CoercionTracker"
        private val SCREEN_SHARE_PACKAGES = setOf(
            "com.anydesk.anydeskandroid", "com.teamviewer.teamviewer.market.mobile",
            "com.quicken.glance", "com.splashtop.remote.pad"
        )
    }
}
