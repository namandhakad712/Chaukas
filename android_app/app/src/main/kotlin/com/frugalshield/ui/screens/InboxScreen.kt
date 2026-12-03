package com.frugalshield.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.frugalshield.context.RecentActivityStore
import com.frugalshield.online.KeyStoreHelper
import com.frugalshield.ui.kit.*
import com.frugalshield.ui.theme.Signals
import com.frugalshield.ui.theme.MonoText
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.delay

/**
 * S-NEW · INBOX — "WHAT THE SHIELD SAW" (SPEC-v2.3 §3, lite).
 * The 20-row Home ring becomes a 200-row ledger with provenance chips and
 * the user's final word: NOT A SCAM (30-day silence + unblock) and UNDO
 * BLOCK (24h window). Title metadata lives in a separate store (never body
 * content — the row contract is untouched), gated by pref "inbox_ledger".
 */
@Composable
fun InboxScreen(go: (String) -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(10_000); tick++ } }
    val now = remember(tick) { System.currentTimeMillis() }
    val entries = remember(tick) {
        RecentActivityStore.readAll(ctx).sortedByDescending { it.timestampMs }
    }
    val titles = remember(tick) { RecentActivityStore.readTitles(ctx) }
    val undoable = remember(tick) { RecentActivityStore.recentBlocks(ctx) }
    var filter by remember { mutableStateOf("ALL") }
    val shown = remember(tick, filter) {
        when (filter) {
            "FLAGGED" -> entries.filter { it.isScam }
            else -> entries
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StatusBar()
        ScreenHead(
            kicker = "INBOX · WHAT THE SHIELD SAW",
            title = "Har verdict,\nek jagah pe.",
        )
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp).padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("ALL", "FLAGGED").forEach { f ->
                    Pill(f, tone = if (filter == f) PillTone.PRIMARY else PillTone.GHOST, size = PillSize.SM) { filter = f }
                }
                Spacer(Modifier.weight(1f))
                Pill("BACK →", tone = PillTone.GHOST, size = PillSize.SM) { go("feed") }
            }

            if (undoable.isNotEmpty()) {
                MonoText("RECENTLY BLOCKED · 24H UNDO WINDOW", size = 9,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                undoable.forEach { (addr, ts) ->
                    HairRow(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            MonoText(addr, size = 10, weight = androidx.compose.ui.text.font.FontWeight.SemiBold)
                            SubText("blocked ${relTime(ts, System.currentTimeMillis())} ago")
                        }
                        Pill("UNDO", tone = PillTone.DANGER, size = PillSize.SM) {
                            RecentActivityStore.undoRecentBlock(ctx, addr)
                            tick++
                        }
                    }
                }
            }

            if (shown.isEmpty()) {
                Term(lines = listOf(
                    if (filter == "FLAGGED") "> NO FLAGGED VERDICTS YET"
                    else "> LEDGER EMPTY — THE SHIELD HAS NOT SEEN ANYTHING YET",
                    "> TITLES (IF SHOWN) ARE METADATA ONLY — CONTENT IS NEVER STORED",
                ), modifier = Modifier.fillMaxWidth())
            } else {
                shown.forEach { e ->
                    val ts = e.timestampMs.toString()
                    val title = titles[ts]
                    // QA round-3 P1-4: a correction without a stored sender
                    // can never work — it must not show, not bump counters,
                    // not pretend. (The undo window lives in RECENTLY BLOCKED.)
                    val correctable = !title.isNullOrBlank()
                    HairRow(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(Modifier.size(6.dp).clip(CircleShape)
                                    .background(if (e.isScam) Signals.dan else Signals.safe))
                                MonoText(
                                    (titles[ts] ?: e.category).uppercase(),
                                    size = 10, weight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                )
                            }
                            Spacer(Modifier.height(2.dp))
                            SubText("${clockTime(e.timestampMs)} · ${e.source} · ${relTime(e.timestampMs, now)}")
                        }
                        if (e.isScam && correctable) {
                            Pill("NOT A SCAM", tone = PillTone.GHOST, size = PillSize.SM) {
                                RecentActivityStore.addCorrection(ctx, title!!)
                                com.frugalshield.filter.BlockSenderStore.unblock(ctx, null, title)
                                KeyStoreHelper.bumpCounter(ctx, "stat_corrected")
                                tick++
                            }
                        }
                    }
                }
            }
            SubText("Ledger: ${entries.size}/200 rows · on-device only · uninstall wipes everything")
        }
    }
}
