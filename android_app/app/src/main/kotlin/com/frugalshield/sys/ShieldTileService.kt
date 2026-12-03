package com.frugalshield.sys

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * SPEC-v2.4 §3: SHIELD TILE — the shade shows the SAME two truths Home uses
 * (listener grant + heartbeat_last_ok), without opening the app. No
 * background work, no new permission; the OEM-kill story becomes visible
 * from any screen. ~60 LOC of pure trust surface.
 */
class ShieldTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        render()
    }

    private fun render() {
        val tile = qsTile ?: return
        val p = getSharedPreferences("frugalshield", MODE_PRIVATE)
        val granted = try {
            val enabled = android.provider.Settings.Secure.getString(
                contentResolver, "enabled_notification_listeners",
            )?.contains(packageName) == true
            enabled
        } catch (_: Exception) { false }
        val hb = p.getLong("heartbeat_last_ok", 0L)
        val verified = hb > 0 && System.currentTimeMillis() - hb < 7L * 3_600_000
        tile.state = if (granted && verified) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.subtitle = when {
            !granted -> "PAUSED — listener off"
            !verified -> "STALE — no vitals 7h+"
            else -> "VERIFIED on-device"
        }
        tile.updateTile()
    }

    override fun onClick() {
        super.onClick()
        // one tap = open SHIELD STATUS. API 34 changed the collapse API —
        // branch, don't guess (minSdk 29, targetSdk 34).
        val open = android.content.Intent(this, com.frugalshield.ui.MainActivity::class.java)
            .putExtra("goto", "more")
            .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (android.os.Build.VERSION.SDK_INT >= 34) {
            val pi = android.app.PendingIntent.getActivity(
                this, 79, open,
                android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT,
            )
            startActivityAndCollapse(pi)
        } else @Suppress("DEPRECATION") startActivityAndCollapse(open)
    }
}
