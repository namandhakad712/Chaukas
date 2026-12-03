// ============================================================
// CHAUKAS · Application class — boot-time systems
// v2.1.0: crash handler + notification channels + update auto-check
// + model-transfer state restore. Everything here is fail-safe:
// any throw is contained; the app still boots to the rules engine.
// ============================================================
package com.frugalshield

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import com.frugalshield.sys.CrashLog
import com.frugalshield.sys.ModelTransfer
import com.frugalshield.sys.UpdateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ChaukasApp : Application() {

    companion object {
        private const val TAG = "ChaukasApp"
        const val CHANNEL_ALERTS = "chaukas_alerts"
        const val CHANNEL_CRITICAL = "chaukas_critical"
        const val CHANNEL_TRANSFER = "chaukas_transfer"
        lateinit var instance: Application
            private set
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        CrashLog.install(this)
        // P0 (QA 2.2): the Guard binds at BOOT without any Activity —
        // every store touch downstream crashed the process into a loop.
        com.frugalshield.context.ShieldStore.init(this)
        createChannels()
        ModelTransfer.registerCompletionHook(this)
        // M1: state restore is prefs-only; the 397MB digest path stays off-main
        CoroutineScope(Dispatchers.IO).launch { ModelTransfer.restore(this@ChaukasApp) }
        // 6h backoff auto-check on IO; failure is logged and swallowed
        if (UpdateManager.shouldAutoCheck(this)) {
            CoroutineScope(Dispatchers.IO).launch {
                runCatching { UpdateManager.refresh(this@ChaukasApp) }
                    .onFailure { Log.w(TAG, "auto update-check failed: ${it.javaClass.simpleName}") }
            }
        }
    }

    private fun createChannels() {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(NotificationChannel(
            CHANNEL_ALERTS,
            getString(R.string.notif_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT,
        ))
        nm.createNotificationChannel(NotificationChannel(
            CHANNEL_CRITICAL,
            getString(R.string.notif_channel_critical),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply { enableVibration(true) })
        nm.createNotificationChannel(NotificationChannel(
            CHANNEL_TRANSFER,
            getString(R.string.notif_channel_transfer),
            NotificationManager.IMPORTANCE_LOW,
        ))
    }
}
