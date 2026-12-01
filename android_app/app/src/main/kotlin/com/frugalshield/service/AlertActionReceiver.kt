package com.frugalshield.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.frugalshield.ui.VernacularAlertOverlay

/** Handles one-tap notification actions: Block & Alert Family. */
class AlertActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            VernacularAlertOverlay.ACTION_ALERT_FAMILY -> {
                val body = intent.getStringExtra(VernacularAlertOverlay.EXTRA_BODY) ?: ""
                VernacularAlertOverlay(context).alertFamilyContact(body)
                Log.i(TAG, "family alert dispatched (offline SMS)")
            }
            VernacularAlertOverlay.ACTION_BLOCK_SENDER -> {
                // Blocking via NotificationListener: cancel further posts are handled by
                // the guard; we record the sender locally for the rule engine blacklist.
                context.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
                    .edit().putBoolean("block_${intent.getStringExtra(VernacularAlertOverlay.EXTRA_PKG)}", true)
                    .apply()
                Log.i(TAG, "sender blocked locally")
            }
        }
    }
    companion object { private const val TAG = "AlertActionReceiver" }
}
