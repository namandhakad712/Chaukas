// ============================================================
// CHAUKAS · DEBUG BENCH — the honest control room
// v2.1.0: env dump, crash ledger (share/clear/force), update state,
// model transfer state, API provider ping. Route: "debug".
// Design laws intact: hairline cards, mono truth, zero blur/shadow.
// ============================================================
package com.frugalshield.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.frugalshield.online.KeyStoreHelper
import com.frugalshield.sys.CrashLog
import com.frugalshield.sys.ModelTransfer
import com.frugalshield.sys.UpdateManager
import com.frugalshield.sys.VllmSr
import com.frugalshield.ui.kit.Pill
import com.frugalshield.ui.kit.PillSize
import com.frugalshield.ui.theme.Chrome
import com.frugalshield.ui.theme.MonoText
import com.frugalshield.ui.theme.Signals
import com.frugalshield.ui.kit.PillTone
import com.frugalshield.ui.kit.ScreenHead
import com.frugalshield.ui.kit.StatusBar
import com.frugalshield.ui.kit.TabBar
import com.frugalshield.ui.kit.Term
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun DebugScreen(go: (String) -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    var ping by remember { mutableStateOf<Pair<Boolean, String>?>(null) }
    val ioScope = androidx.compose.runtime.rememberCoroutineScope()
    var crashes by remember { mutableStateOf(CrashLog.list(ctx)) }

    // M6 (audit): poll only while the bench is VISIBLE — no background ticks
    val owner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    LaunchedEffect(owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                ModelTransfer.poll(ctx)
                crashes = CrashLog.list(ctx)
                tick++
                delay(2_000)
            }
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StatusBar()
        ScreenHead(
            kicker = "SYSTEM · DEBUG BENCH",
            title = "Control room",
            sub = "Everything the shield knows about itself. Nothing here leaves the device unless you send it.",
        )

        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // ── env dump ──
            Term(
                lines = listOf(
                    "> app      ${UpdateManager.installedVersion(ctx)} · compose · dither v2.1",
                    "> device   ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL} · API ${android.os.Build.VERSION.SDK_INT}",
                    "> ram      ${ramClass(ctx)}",
                    "> brain    ${if (ModelTransfer.isInstalled(ctx)) "INSTALLED ${ModelTransfer.installedFile(ctx).length() / (1024 * 1024)}MB" else "rules-only — side-load or download"}",
                    "> updates  ${updateLine(ctx)}",
                    "> crashes  ${crashes.size} on device",
                    "> stats    scans ${com.frugalshield.online.KeyStoreHelper.counter(ctx, "stat_scanned")} · blocked ${com.frugalshield.online.KeyStoreHelper.counter(ctx, "stat_blocked")} · cloud ${com.frugalshield.online.KeyStoreHelper.counter(ctx, "stat_online_used")} · net ${com.frugalshield.online.KeyStoreHelper.counter(ctx, "stat_net_ok")}/${com.frugalshield.online.KeyStoreHelper.counter(ctx, "stat_net_attempt")} · cache-hit ${com.frugalshield.online.KeyStoreHelper.counter(ctx, "stat_net_cache_hit")}",
                ),
                modifier = Modifier.fillMaxWidth(),
                footer = "LOCAL-FIRST · NO TELEMETRY UNLESS SENT BY YOU",
            )

            // ── model transfer ──
            val tp = ModelTransfer.progress
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(12.dp),
            ) {
                MonoText("MODEL TRANSFER", size = 8, tracking = 0.16f, color = Signals.cobalt)
                Spacer(Modifier.height(6.dp))
                MonoText(
                    when (tp.state) {
                        ModelTransfer.State.INSTALLED -> "INSTALLED · sha verified · ${tp.bytesTotal / (1024 * 1024)} MB"
                        ModelTransfer.State.DOWNLOADING -> "DOWNLOADING · ${tp.bytesSoFar / (1024 * 1024)}/${tp.bytesTotal / (1024 * 1024)} MB · RESUMABLE"
                        ModelTransfer.State.VERIFYING -> "VERIFYING SHA-256…"
                        ModelTransfer.State.FAILED -> "FAILED · ${tp.reason ?: "unknown"}"
                        ModelTransfer.State.UNPUBLISHED -> "MODEL NOT PUBLISHED — SHA-256 pin pending · rules engine active"
                        ModelTransfer.State.IDLE -> "IDLE · system DownloadManager · Wi-Fi first"
                    },
                    size = 9, tracking = 0.1f,
                    color = if (tp.state == ModelTransfer.State.FAILED) Signals.dan else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                // hairline progress track — kit law, no shadows
                val frac = if (tp.bytesTotal > 0) tp.bytesSoFar.toFloat() / tp.bytesTotal else 0f
                Box(Modifier.fillMaxWidth().height(4.dp).background(Chrome.line)) {
                    if (frac > 0f) Box(
                        Modifier.fillMaxWidth(frac.coerceIn(0f, 1f)).height(4.dp)
                            .background(Signals.safe),
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill(
                        if (ModelTransfer.isInstalled(ctx)) "RE-DOWNLOAD" else "DOWNLOAD 397 MB",
                        tone = PillTone.PRIMARY, size = PillSize.SM,
                        enabled = ModelTransfer.isPublished || !ModelTransfer.isInstalled(ctx),
                    ) { ModelTransfer.start(ctx, allowMetered = false, force = ModelTransfer.isInstalled(ctx)) }
                    if (tp.state == ModelTransfer.State.DOWNLOADING || tp.state == ModelTransfer.State.FAILED) {
                        Pill("CANCEL + CLEAN", tone = PillTone.GHOST, size = PillSize.SM) {
                            ModelTransfer.cancel(ctx)
                        }
                    }
                }
            }

            // ── API provider ──
            val cfg = KeyStoreHelper.loadOnlineConfig(ctx)
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(12.dp),
            ) {
                MonoText("API PROVIDER · vLLM-SR SYSTEM ONE", size = 8, tracking = 0.16f, color = Signals.cobalt)
                Spacer(Modifier.height(6.dp))
                MonoText(
                    if (cfg == null) "NOT CONFIGURED — paste sk-vsr-… key in SETTINGS → AI PROVIDER"
                    else "${cfg.baseUrl} · ${cfg.model}",
                    size = 9, tracking = 0.08f, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ping?.let { (ok, msg) ->
                    Spacer(Modifier.height(4.dp))
                    MonoText(
                        if (ok) "PING $msg" else "PING FAILED · $msg",
                        size = 9,
                        color = if (ok) Signals.safe else Signals.dan,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("PING /v1/models", tone = PillTone.GHOST, size = PillSize.SM) {
                        if (cfg != null) {
                            ioScope.launch { ping = withContext(kotlinx.coroutines.Dispatchers.IO) { VllmSr.ping(cfg) } }
                        } else {
                            ping = false to "no key configured"
                        }
                    }
                }
            }

            // ── crash ledger ──
            Column(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(12.dp),
            ) {
                MonoText("CRASH LEDGER · LOCAL ONLY", size = 8, tracking = 0.16f, color = Signals.cobalt)
                Spacer(Modifier.height(6.dp))
                if (crashes.isEmpty()) {
                    MonoText("ZERO CRASHES ON DEVICE", size = 9, tracking = 0.1f, color = Signals.safe)
                } else {
                    Column(Modifier.heightIn(max = 160.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        crashes.take(5).forEach { f ->
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                MonoText(f.name.removePrefix("crash-").removeSuffix(".json"),
                                    size = 8, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                Pill("SEND", tone = PillTone.GHOST, size = PillSize.SM) { CrashLog.share(ctx, f) }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Pill("CLEAR ALL", tone = PillTone.OUTLINE_DANGER, size = PillSize.SM) {
                        CrashLog.clear(ctx); crashes = emptyList()
                    }
                    Pill("FORCE CRASH (TEST)", tone = PillTone.OUTLINE_DANGER, size = PillSize.SM) {
                        throw IllegalStateException("debug bench forced crash — crash handler test")
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            TabBar(com.frugalshield.ui.kit.Tab.MORE) { go("more") }
        }
    }
}

private fun ramClass(ctx: android.content.Context): String = runCatching {
    val am = ctx.getSystemService(android.content.Context.ACTIVITY_SERVICE) as android.app.ActivityManager
    "${if (am.isLowRamDevice) "LOW-RAM" else "STANDARD"} · heap class ${am.memoryClass}MB · dither degrades to 220px/12fps on low-ram"
}.getOrDefault("unknown")

private fun updateLine(ctx: android.content.Context): String {
    val info = UpdateManager.cached(ctx)
    return if (info.available) "v${info.latest} AVAILABLE → release page"
    else "up to date (v${UpdateManager.installedVersion(ctx)})"
}
