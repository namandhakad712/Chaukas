// ============================================================
// CHAUKAS · MESSAGES — the chat-style verdict ledger (v2.7.0)
// ============================================================
// Owner brief: "user can view this app like simple messaging app, list top
// to down as in simple google messaging app, show each status using colour
// and percentage too." One analyzed SMS/WhatsApp scan = one chat bubble,
// NEWEST AT BOTTOM, colour-coded verdict + bold risk-% chip.
//
// Honesty law (RecentActivityStore contract): NO message content is ever
// stored — only the judgment. A bubble therefore renders the stored sender
// TITLE (inbox-lite metadata, never body text; falls back to the category
// token) plus the verdict's Hinglish judgment line. The footer says it out
// loud: CONTENT IS NEVER STORED — JUDGMENT ONLY.
//
// Risk-% honesty: the ring stores no per-row probability, so every bubble
// shows the pipeline's OWN implied number for its path (MessagesLedger):
//   rules hit 95 · rules-only priors 72 · fallback 60 · engine-unavailable
//   50 · benign/user-corrected 2 · neural verdicts sit at the EngineDial
//   BALANCED decision floor (0.60 → 60) they had to cross. Nothing invented.
//
// Haptics (ui/Haptics.kt): tick on chips/expand, confirm on the FAB,
// alarm (double-tap) on SCAM bubbles only.
package com.frugalshield.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.frugalshield.context.RecentActivityStore
import com.frugalshield.ui.kit.Pill
import com.frugalshield.ui.kit.PillSize
import com.frugalshield.ui.kit.PillTone
import com.frugalshield.ui.kit.RiskBadge
import com.frugalshield.ui.kit.RiskLevel
import com.frugalshield.ui.kit.StatusBar
import com.frugalshield.ui.theme.BodyStyle
import com.frugalshield.ui.theme.Chrome
import com.frugalshield.ui.theme.MonoText
import com.frugalshield.ui.theme.PlexMono
import com.frugalshield.ui.theme.Serif
import com.frugalshield.ui.theme.Signals
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// ------------------------------------------------------------------
// PURE LEDGER LOGIC — no Android in here, unit-tested on the JVM
// (app/src/test/java/com/frugalshield/ui/MessagesScreenLogicTest.kt)
// ------------------------------------------------------------------
object MessagesLedger {

    /** Colour bands for the bold risk-% chip: <25 SAFE · <75 SUSPECT · ≥75 SCAM. */
    enum class Band { SAFE, SUSPECT, SCAM }

    /** One chat bubble = one analyzed message (judgment only, no content). */
    data class Bubble(
        val timestampMs: Long,
        val sender: String,     // stored title (sender header) or category fallback
        val category: String,   // verdict category / rule reason token
        val engine: String,     // "rules" | "rules-only" | "on-device int4" | model | "none" | "correction"
        val isScam: Boolean,
        val score: Int,         // implied pipeline score (see file header)
        val band: Band,         // bandOf(score) → % chip colour
        val verdict: Band,      // verdict truth → badge colour + filter
        val headline: String,   // Hinglish judgment line (bubble "text")
        val basis: String,      // why this score (provenance, expand reveal)
    )

    val FILTERS = listOf("ALL", "SAFE", "SUSPECT", "SCAM")

    /** <25 SAFE · <75 SUSPECT · ≥75 SCAM. Out-of-range input is coerced. */
    fun bandOf(score: Int): Band {
        val s = score.coerceIn(0, 100)
        return when {
            s < 25 -> Band.SAFE
            s < 75 -> Band.SUSPECT
            else -> Band.SCAM
        }
    }

    /**
     * The pipeline's own implied score for a ledger row (no probability is
     * stored — these are the REAL numbers each path already uses):
     *   · USER_CORRECTED / source "correction" → 2  (the user's final word)
     *   · BENIGN → 2                               (rules-benign probability 0.02)
     *   · UNKNOWN (engine unavailable) → 50        (0.50 in HybridRouter.unavailable)
     *   · RULE_FALLBACK → 60                       (riskScore 60f in the fallback path)
     *   · rules hit → 95                           (riskScore 95f in the Guard)
     *   · rules-only priors suspect → 72           (probability 0.72 in rulesPriors)
     *   · any other scam verdict (neural/online) → 60 — the EngineDial BALANCED
     *     threshold (0.60) the verdict HAD to cross to be called scam; the
     *     honest floor, never a fabricated probability.
     *   · anything else benign → 2.
     */
    fun impliedScore(e: RecentActivityStore.Entry): Int = when {
        e.category == "USER_CORRECTED" || e.source == "correction" -> 2
        e.category == "BENIGN" -> 2
        e.category == "UNKNOWN" -> 50
        e.category == "RULE_FALLBACK" -> 60
        e.source == "rules" && e.isScam -> 95
        e.source == "rules-only" && e.isScam -> 72
        e.isScam -> 60
        else -> 2
    }

    /** Why the row carries its score — surfaced on bubble expand. */
    fun scoreBasis(e: RecentActivityStore.Entry): String = when {
        e.category == "USER_CORRECTED" || e.source == "correction" -> "USER CORRECTION"
        e.category == "UNKNOWN" -> "ENGINE UNAVAILABLE"
        e.category == "RULE_FALLBACK" -> "NON-AI FALLBACK"
        e.source == "rules" -> "RULE HIT"
        e.source == "rules-only" -> "RULES-ONLY PRIORS"
        e.source == "on-device int4" -> "NEURAL · DIAL FLOOR"
        e.isScam -> "NEURAL · DIAL FLOOR"
        else -> "BENIGN CONVENTION"
    }

    /** Verdict truth for the badge + filter (independent of the % band). */
    fun verdictOf(e: RecentActivityStore.Entry): Band = when {
        e.isScam -> Band.SCAM
        e.category == "UNKNOWN" || e.category == "RULE_FALLBACK" -> Band.SUSPECT // unjudged
        else -> Band.SAFE
    }

    /** Honest Hinglish judgment line — mirrors the verdict headline law
     *  (categoryHeadline in ShieldScreens); content is never available. */
    fun judgmentHeadline(category: String, isScam: Boolean): String = when (category) {
        "USER_CORRECTED" -> "Aap ne kaha NOT A SCAM — is sender ke alerts 30 din band."
        "UNKNOWN" -> "Engine judge nahi kar paya — savdhani barhe rakh."
        "RULE_FALLBACK" -> "Shak hai — kuch mat karo."
        "apk-link" -> "App-install link — skip karo."
        "blacklisted-domain" -> "Known scam site ka link hai."
        "raw-ip-host" -> "Raw IP link — bharosa mat karo."
        "brand-lookalike-domain" -> "Fake brand site hai."
        "url-shortener" -> "Chhupa hua link hai."
        "sender-blocked-by-user" -> "Blocked sender."
        "DIGITAL_ARREST_COERCION" -> "Police video call ka scene hai — jhooth."
        "UPI_COLLECT_AND_QR_TRAP" -> "PIN maang raha hai. Paise nahi aa rahe."
        "FAKE_KYC_AND_UTILITY_CUT" -> "KYC urgency — jhooth bol raha hai."
        "INVESTMENT_TASK_AND_LOAN_SCAM" -> "Paisa double nahi hota."
        "IMPERSONATION_URGENCY" -> "Parcel/customs pressure — scam."
        "MALICIOUS_LINK" -> "Dangerous link — mat kholo."
        "BENIGN" -> "Ye message bilkul theek hai. Kuch mat karo."
        else -> if (isScam) "Shakkiya message — kuch mat karo." else "Theek lag raha hai."
    }

    /** Bubbles ascending by time — NEWEST AT BOTTOM (defensive sort: the
     *  ring stores oldest-first, but the law must not depend on it). */
    fun bubbles(
        entries: List<RecentActivityStore.Entry>,
        titles: Map<String, String>,
    ): List<Bubble> = entries
        .sortedBy { it.timestampMs }
        .map { e ->
            val score = impliedScore(e)
            Bubble(
                timestampMs = e.timestampMs,
                sender = (titles[e.timestampMs.toString()] ?: e.category).uppercase(Locale.US),
                category = e.category,
                engine = e.source,
                isScam = e.isScam,
                score = score,
                band = bandOf(score),
                verdict = verdictOf(e),
                headline = judgmentHeadline(e.category, e.isScam),
                basis = scoreBasis(e),
            )
        }

    /** Filter semantics: the chips speak the VERDICT language (ALL/SAFE/
     *  SUSPECT/SCAM) — a neural scam shows under SCAM even though its % chip
     *  sits at the dial floor. Unknown filter values pass everything. */
    fun passes(filter: String, verdict: Band): Boolean = when (filter) {
        "SAFE" -> verdict == Band.SAFE
        "SUSPECT" -> verdict == Band.SUSPECT
        "SCAM" -> verdict == Band.SCAM
        else -> true
    }

    fun passes(filter: String, b: Bubble): Boolean = passes(filter, b.verdict)

    /** Top-bar count chip: "shown/total". */
    fun countLabel(shown: Int, total: Int): String = "$shown/$total"

    /** Filter-aware Hinglish empty state (never a bare blank box). */
    fun emptyHeadline(filter: String): String = when (filter) {
        "SCAM" -> "Koi SCAM verdict nahi — shabashi! Pehla scam bubble yahin aayega."
        "SUSPECT" -> "Koi SUSPECT verdict nahi — shak wale scans yahin dikhenge."
        "SAFE" -> "Koi SAFE verdict nahi — benign scans yahin dikhenge."
        else -> "Shield ka pehla scan yahin bubble ban ke aayega."
    }

    /** Bold risk-% label (coerced — junk scores can never render odd). */
    fun pctLabel(score: Int): String = "${score.coerceIn(0, 100)}%"
}

// ------------------------------------------------------------------
// SCREEN — Google-Messages-style chat ledger, newest at bottom
// ------------------------------------------------------------------

@Composable
fun MessagesScreen(go: (String) -> Unit) {
    val ctx = LocalContext.current
    // 10s tick — the ledger stays live while the user sits on it (Home/Inbox idiom)
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(10_000); tick++ } }

    // ledger + title metadata (sender headers only — never body content)
    val entries = remember(tick) { RecentActivityStore.readAll(ctx) }
    val titles = remember(tick) { RecentActivityStore.readTitles(ctx) }
    // v2.7 perf idiom: the ledger projection is built once per tick, not per
    // recomposition (filter taps must not re-read prefs).
    val bubbles = remember(tick) { MessagesLedger.bubbles(entries, titles) }
    var filter by remember { mutableStateOf("ALL") }
    val shown = remember(tick, filter) { bubbles.filter { MessagesLedger.passes(filter, it) } }

    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    // NEWEST AT BOTTOM: land on the newest bubble on open, on filter flip and
    // whenever a fresh scan appends to the ring.
    LaunchedEffect(shown.size, filter) {
        if (shown.isNotEmpty()) listState.animateScrollToItem(shown.lastIndex)
    }
    // FAB shows only when the user scrolled away from the newest bubble
    val atBottom by remember(listState) {
        derivedStateOf {
            val info = listState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: -1
            lastVisible >= info.totalItemsCount - 1
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StatusBar()

        // top bar — "Messages · संदेश" + shown/total count chip + back
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Messages", style = Serif.Display(24, MaterialTheme.colorScheme.onBackground))
                Spacer(Modifier.width(8.dp))
                MonoText("· संदेश", size = 10, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Box(
                    Modifier.clip(RoundedCornerShape(999.dp))
                        .border(1.dp, Chrome.line, RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    MonoText(
                        "SHOWN ${MessagesLedger.countLabel(shown.size, bubbles.size)}",
                        size = 8, tracking = 0.14f,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Pill("← BACK", tone = PillTone.GHOST, size = PillSize.SM) {
                    Haptics.tick(ctx)
                    go("home")
                }
            }
        }

        // ALL / SAFE / SUSPECT / SCAM — mono-caps filter chips (tick haptic)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 4.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MessagesLedger.FILTERS.forEach { f ->
                Pill(
                    f,
                    tone = if (filter == f) PillTone.PRIMARY else PillTone.GHOST,
                    size = PillSize.SM,
                ) {
                    Haptics.tick(ctx)
                    filter = f
                }
            }
            Spacer(Modifier.weight(1f))
            MonoText(
                "NEWEST ↓",
                size = 8, tracking = 0.14f,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        // chat ledger
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (shown.isEmpty()) {
                EmptyLedgerState(filter)
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(
                        start = 20.dp, end = 20.dp, top = 4.dp, bottom = 96.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(shown) { b -> MessageBubble(ctx, b) }
                }
                if (!atBottom) {
                    ScrollToNewestFab(
                        modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                    ) {
                        Haptics.confirm(ctx)
                        scope.launch { listState.animateScrollToItem(shown.lastIndex) }
                    }
                }
            }
        }

        // honesty footer — the privacy law, said out loud
        Box(
            Modifier.fillMaxWidth()
                .navigationBarsPadding()
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.95f))
                .padding(horizontal = 20.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            MonoText(
                "CONTENT IS NEVER STORED — JUDGMENT ONLY",
                size = 8, tracking = 0.16f,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Scroll-to-bottom affordance — kit-styled bordered chip, no drawables. */
@Composable
private fun ScrollToNewestFab(modifier: Modifier = Modifier, onTap: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(999.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, Chrome.line2, RoundedCornerShape(999.dp))
            .clickable { onTap() }
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        MonoText("↓ NEWEST", size = 9, tracking = 0.16f, color = MaterialTheme.colorScheme.onBackground)
    }
}

/** One analyzed message = one chat bubble. Tap toggles 3-line collapse ↔
 *  full reveal with ENGINE/CATEGORY/SCORE provenance. SCAM taps alarm-haptic. */
@Composable
private fun MessageBubble(ctx: android.content.Context, b: MessagesLedger.Bubble) {
    var expanded by remember { mutableStateOf(false) }
    val s = Signals
    // badge colour follows the VERDICT; the % chip follows bandOf(score)
    val (vFg, vBg, vLine) = when (b.verdict) {
        MessagesLedger.Band.SAFE -> Triple(s.safe, s.safeBg, s.safeLine)
        MessagesLedger.Band.SUSPECT -> Triple(s.warn, s.warnBg, s.warnLine)
        MessagesLedger.Band.SCAM -> Triple(s.dan, s.danBg, s.danLine)
    }
    val chipFg = when (b.band) {
        MessagesLedger.Band.SAFE -> s.safe
        MessagesLedger.Band.SUSPECT -> s.warn
        MessagesLedger.Band.SCAM -> s.dan
    }
    val chipBg = chipFg.copy(alpha = 0.10f)
    val chipLine = chipFg.copy(alpha = 0.40f)
    // chat bubble ground: neutral surface for SAFE, tinted for SUSPECT/SCAM
    val bubbleBg = when (b.verdict) {
        MessagesLedger.Band.SAFE -> MaterialTheme.colorScheme.surface
        MessagesLedger.Band.SUSPECT -> s.warnBg
        MessagesLedger.Band.SCAM -> s.danBg
    }

    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 2.dp, topEnd = 14.dp, bottomStart = 14.dp, bottomEnd = 14.dp))
            .background(bubbleBg)
            .border(1.dp, vLine, RoundedCornerShape(topStart = 2.dp, topEnd = 14.dp, bottomStart = 14.dp, bottomEnd = 14.dp))
            .clickable {
                expanded = !expanded
                if (b.verdict == MessagesLedger.Band.SCAM) Haptics.alarm(ctx) else Haptics.tick(ctx)
            }
            .padding(12.dp),
    ) {
        // header — verdict dot + sender/title + HH:mm
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.padding(bottom = 0.dp).width(6.dp).height(6.dp).clip(CircleShape).background(vFg))
            MonoText(
                b.sender, size = 10, weight = FontWeight.SemiBold,
                color = if (b.verdict == MessagesLedger.Band.SAFE) MaterialTheme.colorScheme.onBackground else vFg,
                maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
            MonoText(
                clockLabel(b.timestampMs), size = 8,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(Modifier.height(6.dp))

        // the judgment line — 3 lines collapsed, tap reveals everything
        Text(
            b.headline,
            style = BodyStyle(MaterialTheme.colorScheme.onBackground),
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = TextOverflow.Ellipsis,
        )

        Spacer(Modifier.height(8.dp))

        // verdict badge + bold risk-% chip (colour by band) + expand caret
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            RiskBadge(
                when (b.verdict) {
                    MessagesLedger.Band.SAFE -> RiskLevel.SAFE
                    MessagesLedger.Band.SUSPECT -> RiskLevel.SUSPECT
                    MessagesLedger.Band.SCAM -> RiskLevel.CRITICAL
                }
            )
            Box(
                Modifier.clip(RoundedCornerShape(999.dp))
                    .background(chipBg)
                    .border(1.dp, chipLine, RoundedCornerShape(999.dp))
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
                MonoText(
                    MessagesLedger.pctLabel(b.score), size = 10,
                    weight = FontWeight.Bold, color = chipFg, tracking = 0.06f,
                )
            }
            Spacer(Modifier.weight(1f))
            MonoText(
                if (expanded) "▴ LESS" else "▾ PROVENANCE",
                size = 8, tracking = 0.14f,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        if (expanded) {
            Spacer(Modifier.height(8.dp))
            Box(Modifier.fillMaxWidth().height(1.dp).background(Chrome.line))
            Spacer(Modifier.height(8.dp))
            // provenance — machine truth only (mono micro-labels)
            ProvenanceLine("ENGINE", b.engine)
            ProvenanceLine("CATEGORY", b.category)
            ProvenanceLine("SCORE", "${MessagesLedger.pctLabel(b.score)} · ${b.basis}")
            ProvenanceLine("SEEN", fullStamp(b.timestampMs))
        }
    }
}

@Composable
private fun ProvenanceLine(k: String, v: String) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.Top,
    ) {
        MonoText(k, size = 8, tracking = 0.16f, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.width(76.dp))
        MonoText(v, size = 8, color = MaterialTheme.colorScheme.onBackground, maxLines = 2)
    }
}

/** Filter-aware empty state: bordered ✓ shield glyph (text only — no
 *  drawables) + Hinglish line that changes with the active chip. */
@Composable
private fun EmptyLedgerState(filter: String) {
    Column(
        Modifier.fillMaxSize().padding(horizontal = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.padding(bottom = 0.dp)
                .width(72.dp).height(72.dp)
                .border(1.dp, Chrome.line2, RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center,
        ) {
            MonoText("✓", size = 30, weight = FontWeight.Bold, color = Signals.safe)
        }
        Spacer(Modifier.height(16.dp))
        Text(
            MessagesLedger.emptyHeadline(filter),
            style = TextStyle(
                fontFamily = PlexMono, fontSize = 10.sp, lineHeight = 10.sp * 1.7f,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(8.dp))
        MonoText(
            "LEDGER RING · 200 ROWS · OLDEST EVICTED FIRST",
            size = 8, tracking = 0.14f,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

// ---------- time labels (kit idiom: HH:mm, machine truth) ----------

private fun clockLabel(ts: Long): String =
    SimpleDateFormat("HH:mm", Locale.US).format(Date(ts))

private fun fullStamp(ts: Long): String =
    SimpleDateFormat("dd MMM · HH:mm", Locale.US).format(Date(ts)).uppercase(Locale.US)
