// Zero-generation vernacular alert overlay: pre-baked Hindi + English + regional warning
// cards (0 ms generation latency) with one-tap Block & Alert Family Contact.
package com.frugalshield.ui

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.frugalshield.ml.DecisionResult
import com.frugalshield.R

class VernacularAlertOverlay(private val context: Context) {

    /** Pre-baked, high-contrast warnings keyed by category (zero on-device generation). */
    data class AlertCopy(val title: String, val body: String, val action: String)

    private val copies: Map<String, AlertCopy> = mapOf(
        "DIGITAL_ARREST_COERCION" to AlertCopy(
            title = "🚨 साइबर ठगी चेतावनी / CYBER FRAUD ALERT",
            body = "यह 'डिजिटल अरेस्ट' घोटाला है। पुलिस या CBI वीडियो कॉल पर पूछताछ नहीं करती। " +
                "कॉल तुरंत काटें, कोई पैसा न भेजें। राष्ट्रीय साइबर अपराध हेल्पलाइन 1930 पर कॉल करें।\n" +
                "This is a 'Digital Arrest' scam. Police/CBI never interrogate on video calls or ask for money. " +
                "Hang up now and call the national cyber helpline 1930.",
            action = "ब्लॉक करें और परिवार को सूचित करें / Block & Alert Family"
        ),
        "UPI_COLLECT_AND_QR_TRAP" to AlertCopy(
            title = "⚠️ UPI घोटाला चेतावनी / UPI SCAM ALERT",
            body = "पैसे लेने के लिए UPI PIN नहीं डालते! PIN सिर्फ पैसे भेजने के लिए होता है। " +
                "यह 'collect request' घोटाला है — अस्वीकार करें।\n" +
                "You NEVER enter your UPI PIN to RECEIVE money. Reject this collect request — it is a scam.",
            action = "ब्लॉक करें और परिवार को सूचित करें / Block & Alert Family"
        ),
        "FAKE_KYC_AND_UTILITY_CUT" to AlertCopy(
            title = "⚠️ नकली KYC/बिजली बिल चेतावनी / FAKE KYC ALERT",
            body = "बैंक कभी लिंक पर KYC अपडेट नहीं करवाता और बिजली कनेक्शन रात में नहीं काटती। " +
                "इस लिंक पर क्लिक न करें, कोई ऐप न इंस्टॉल करें। बैंक ऐप से ही जाँचें।\n" +
                "Banks never ask you to update KYC via links; electricity is never cut at night over SMS. " +
                "Do not click or install anything. Verify only via the official bank app.",
            action = "ब्लॉक करें और परिवार को सूचित करें / Block & Alert Family"
        ),
        "INVESTMENT_TASK_AND_LOAN_SCAM" to AlertCopy(
            title = "🚨 नौकरी/निवेश घोटाला / TASK-INVESTMENT SCAM",
            body = "'लाइक करके पैसा' और 'गारंटीड रिटर्न' घोटाले हैं। Telegram पर prepaid task मत करें, " +
                "किसी ऐप में पैसे न डालें।\n" +
                "'Earn by liking' and 'guaranteed returns' are scams. Never pay prepaid tasks on Telegram " +
                "or deposit into unknown loan/investment apps.",
            action = "ब्लॉक करें और परिवार को सूचित करें / Block & Alert Family"
        ),
        "IMPERSONATION_URGENCY" to AlertCopy(
            title = "🚨 नकली रिश्तेदार चेतावनी / IMPERSONATION ALERT",
            body = "'पापा का दोस्त' या 'बॉस' हमेशा फोन पर बात नहीं करके पैसे नहीं मांगते। " +
                "नए नंबर से आई तुरंत पैसे की फरियाद पर सीधे उस व्यक्ति के पुराने नंबर पर पुष्टि करें।\n" +
                "A 'relative' or 'boss' demanding urgent money from a new number is a classic scam. " +
                "Always verify on the person's known, saved number first.",
            action = "ब्लॉक करें और परिवार को सूचित करें / Block & Alert Family"
        ),
        "MALICIOUS_LINK" to AlertCopy(
            title = "🚨 खतरनाक लिंक / DANGEROUS LINK",
            body = "इस संदेश में दिया लिंक/APP फ़िशिंग है — न खोलें, न इंस्टॉल करें।\n" +
                "The link or app in this message is phishing. Do not open or install it.",
            action = "ब्लॉक करें और परिवार को सूचित करें / Block & Alert Family"
        ),
        "RULE_FALLBACK" to AlertCopy(
            title = "⚠️ संदिग्ध संदेश / SUSPICIOUS MESSAGE",
            body = "यह संदेश संदिग्ध है। सावधान रहें — कोई OTP/PIN/पैसा साझा न करें।\n" +
                "This message looks suspicious. Do not share OTP/PIN/money.",
            action = "ठीक है / OK"
        )
    )

    private val fallback = AlertCopy(
        title = "🚨 संदिग्ध संदेश / SUSPICIOUS MESSAGE",
        body = "यह संदेश घोटाला हो सकता है। सावधान रहें।\nThis may be a scam. Stay alert.",
        action = "ठीक है / OK"
    )

    fun show(result: DecisionResult, reason: String? = null, packageName: String? = null) {
        show(result, reason, packageName, senderAddress = null)
    }

    /** Full entry: [senderAddress] is the notification title / SMS sender label. */
    fun show(
        result: DecisionResult,
        reason: String? = null,
        packageName: String?,
        senderAddress: String?,
    ) {
        val copy = copies[result.scamCategory] ?: fallback
        // High-priority heads-up notification with one-tap actions; overlay-style card
        // rendered as a heads-up notification keeps us Play-compliant (no SYSTEM_ALERT_WINDOW).
        val nm = context.getSystemService(NotificationManager::class.java)
        // Localized channel description + alert title prefix (app language)
        val res = context.resources
        // QA re-audit P3-25: channels are created ONCE in ChaukasApp — the
        // per-show createNotificationChannel IPC is gone. notifAlarm ("full
        // ringer") is finally CONSULTED: it picks the quiet channel variant.
        val channel = if (com.frugalshield.context.ShieldStore.notifAlarm)
            com.frugalshield.ChaukasApp.CHANNEL_ALERTS else com.frugalshield.ChaukasApp.CHANNEL_ALERTS_SILENT

        // P0 (QA 2.1): implicit action+package intents never reach a filterless
        // manifest receiver — explicit component intents DO.
        val alertFamily = PendingIntent.getBroadcast(
            context, 0,
            Intent(context, com.frugalshield.service.AlertActionReceiver::class.java)
                .setAction(ACTION_ALERT_FAMILY),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val callHelpline = PendingIntent.getActivity(
            context, 1,
            Intent(Intent.ACTION_DIAL, Uri.parse("tel:1930")),
            PendingIntent.FLAG_IMMUTABLE
        )
        // P0 (UX review): block keys on the ADDRESS only — blocking the
        // package would silence the ENTIRE app (e.g. WhatsApp) and there
        // was no unblock path anywhere in the UI.
        // QA re-audit P1-8 + blank-addr guard: block only offered when there
        // IS an address to block (a blank title made the button a silent no-op)
        val block = if (senderAddress.isNullOrBlank()) null else PendingIntent.getBroadcast(
            context, 2,
            Intent(context, com.frugalshield.service.AlertActionReceiver::class.java)
                .setAction(ACTION_BLOCK_SENDER)
                .putExtra(EXTRA_ADDR, senderAddress),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        // QA re-audit blocker-1: the alert BODY was a dead tap — now it opens
        // the shield's own ledger (Feed) where this verdict lives
        val openApp = PendingIntent.getActivity(
            context, 3,
            Intent(context, com.frugalshield.ui.MainActivity::class.java)
                .putExtra("goto", "feed")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notif = androidx.core.app.NotificationCompat.Builder(context, channel)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle(res.getString(R.string.notif_title_prefix) + " · " + copy.title)
            .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText(copy.body))
            .setContentText(if (result.riskScore > 0) "Risk score: ${result.riskScore.toInt()}/100" else "")
            .setContentIntent(openApp)
            .setPriority(androidx.core.app.NotificationCompat.PRIORITY_MAX)
            .setCategory(androidx.core.app.NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .apply { block?.let { addAction(0, "🚫 ${copy.action}", it) } }
            // i18n: action pills are the panic surface's voice layer — they
            // resolve in the app locale (res: notif_action_*; the per-app
            // locale makes every context here speak the S03 choice)
            .addAction(0, res.getString(R.string.notif_action_dial1930), callHelpline)
            .addAction(0, res.getString(R.string.notif_action_family), alertFamily)
            // v2.7.0 belt-and-braces: mirror the channel's long-short-long scam
            // pattern on the posted notification itself. O+ normally takes the
            // CHANNEL's vibrationPattern (per-notification setVibrate is ignored
            // on O+); this line covers OEM skins that drop channel vibration
            // settings. The quiet variant (notifAlarm=false) stays vibration-free.
            .apply {
                if (com.frugalshield.context.ShieldStore.notifAlarm)
                    setVibrate(com.frugalshield.ChaukasApp.SCAM_VIBRATION_PATTERN)
            }
            .build()
        nm.notify(NOTIF_ID, notif)
    }

    companion object {
        const val CHANNEL_ID = "scam_alerts"
        const val NOTIF_ID = 4001
        const val ACTION_ALERT_FAMILY = "com.frugalshield.ACTION_ALERT_FAMILY"
        const val ACTION_BLOCK_SENDER = "com.frugalshield.ACTION_BLOCK_SENDER"
        const val EXTRA_BODY = "body"
        const val EXTRA_PKG = "pkg"
        const val EXTRA_ADDR = "addr"
        // i18n: the family alert SMS draft moved to res (notif_family_alert_text)
        // so the drafted text speaks the app's chosen language — AlertActionReceiver
        // reads it via context.getString (localized by the per-app locale wrap).
    }
}
