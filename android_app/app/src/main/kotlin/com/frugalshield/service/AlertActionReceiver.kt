package com.frugalshield.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import com.frugalshield.filter.BlockSenderStore
import com.frugalshield.ui.VernacularAlertOverlay

/** Handles one-tap notification actions: Block & Alert Family. */
class AlertActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            VernacularAlertOverlay.ACTION_ALERT_FAMILY -> {
                // Opens the messaging app with a pre-filled alert SMS to the
                // saved emergency contact — no SEND_SMS permission needed, the
                // user just taps Send. Fail-safe: nothing is sent silently.
                val number = context.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
                    .getString("family_contact", null)
                if (number.isNullOrBlank()) {
                    Log.w(TAG, "family alert: no contact saved — opening app")
                    // m9 (audit): the branch used to no-op; actually open the app
                    // so the user lands on FAMILY to save a contact
                    // QA re-audit: explicit intent — Class.forName only worked
                    // because R8 kept manifest classes
                    val open = Intent(context, com.frugalshield.ui.MainActivity::class.java)
                    open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(open)
                    return
                }
                val sms = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number")).apply {
                    // i18n: draft text resolves in the app language (res key,
                    // localized via the per-app locale — application-context
                    // wrap on API<33, platform LocaleManager on 33+)
                    putExtra(
                        "sms_body",
                        context.getString(com.frugalshield.R.string.notif_family_alert_text),
                    )
                }
                sms.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(sms)
                Log.i(TAG, "family alert draft opened (contact stored, not logged)")  // m9: no PII in logcat
            }
            VernacularAlertOverlay.ACTION_BLOCK_SENDER -> {
                val pkg = intent.getStringExtra(VernacularAlertOverlay.EXTRA_PKG)
                val address = intent.getStringExtra(VernacularAlertOverlay.EXTRA_ADDR)
                BlockSenderStore.block(context, pkg, address)
                if (!address.isNullOrBlank()) {
                    // inbox-lite: undoable for 24h from the Bharosa screen
                    context.getSharedPreferences("frugalshield", Context.MODE_PRIVATE).edit()
                        .putLong("recent_block_" + address.lowercase(), System.currentTimeMillis()).apply()
                }
                Log.i(TAG, "sender blocked locally (pkg=${pkg?.take(30)}, addr set=${address != null})")
            }
        }
    }
    companion object { private const val TAG = "AlertActionReceiver" }
}
