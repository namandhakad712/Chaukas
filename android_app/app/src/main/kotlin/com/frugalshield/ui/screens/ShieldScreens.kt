// CHAUKAS · SHIELD SCREENS — Compose port of 04-COMPONENTS/screens.tsx (S06–S12)
// One component per kit screen; threat state comes from the REAL activity ledger
// (RecentActivityStore), never from showcase numbers. The kit corpus rows are kept
// verbatim but always live under a mono "DEMO CORPUS" label — honesty law.
//
// Exports:
//   HomeScreen(go)            S06+S07 — one component, threat from live state
//   FeedScreen(go)            S08     — real day-grouped ledger + demo corpus
//   VerdictDemoScreen(id, go) S09/S10/S11 — kit VERDICTS corpus, labeled DEMO
//   VerdictEntryScreen(json, go)      — real verdict view from a stored Entry
//   PanicScreen(go)           S12     — alarm-ramp red on the SAME grounds (v2 §2.3)
//
// Route strings emitted via `go`: "home" "feed" "family" "more" "verdict/arrest"
// "verdict/upi" "verdict/otp" "panic" "entry/<ts,category,source,isScam>"
package com.frugalshield.ui.screens

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.ActivityCompat
import com.frugalshield.context.RecentActivityStore
import com.frugalshield.context.ShieldStore
import com.frugalshield.context.TrustedSenderStore
import com.frugalshield.online.KeyStoreHelper
import com.frugalshield.ui.dither.DitherScene
import com.frugalshield.ui.dither.SceneId
import com.frugalshield.ui.kit.HairRow
import com.frugalshield.ui.kit.Pill
import com.frugalshield.ui.kit.PillSize
import com.frugalshield.ui.kit.PillTone
import com.frugalshield.ui.kit.RiskBadge
import com.frugalshield.ui.kit.RiskLevel
import com.frugalshield.ui.kit.ScreenHead
import com.frugalshield.ui.kit.StatusBar
import com.frugalshield.ui.kit.Tab
import com.frugalshield.ui.kit.TabBar
import com.frugalshield.ui.kit.Term
import com.frugalshield.ui.theme.BodyStyle
import com.frugalshield.ui.theme.BrandGround
import com.frugalshield.ui.theme.Chrome
import com.frugalshield.ui.theme.MonoText
import com.frugalshield.ui.theme.PlexMono
import com.frugalshield.ui.theme.Serif
import com.frugalshield.ui.theme.Signals
import com.frugalshield.ui.theme.isDarkPolarity
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// ------------------------------------------------------------------
// DATA — kit corpus kept verbatim (demo-labeled), routes to demo verdicts
// ------------------------------------------------------------------

/** One message row (kit Msg). [route] is the `go` target when the row is tapped. */
private data class RowMsg(
    val from: String,
    val text: String,
    val level: RiskLevel,
    val time: String,
    val route: String,
    val verified: Boolean = false,
)

/** Kit HOME_MSGS (S06/S07 stream) — exact copy, each row routed to its demo verdict. */
private val HOME_MSGS: List<RowMsg> = listOf(
    RowMsg(
        "BP-ESCO BILL",
        "Electricity off tonight 9:30 PM. Pay via app to reconnect: bit.ly/bpesco-now",
        RiskLevel.CRITICAL, "21:04", "verdict/arrest",
    ),
    RowMsg(
        "+91 99311",
        "Collect request ₹9,999 from 'rblbank.refund@ybl'. Enter UPI PIN to receive refund.",
        RiskLevel.CRITICAL, "20:58", "verdict/upi",
    ),
    RowMsg(
        "HDFC-BNK · verified",
        "OTP 483920 for ₹1,500 txn at Amazon. Never share this OTP. -HDFC Bank",
        RiskLevel.SAFE, "20:41", "verdict/otp",
    verified = true,
    ),
    RowMsg(
        "PK-DELIVERY",
        "Parcel held at Mumbai customs. Pay ₹2,500 clearance fee: upi://pay?cu=INR…",
        RiskLevel.SUSPECT, "19:12", "verdict/upi",
    ),
    RowMsg(
        "+91 61002",
        "Congratulations! KBC lucky draw ₹25,00,000. Send ₹5,000 registration fee first.",
        RiskLevel.CRITICAL, "18:33", "verdict/arrest",
    ),
    RowMsg(
        "SWIGGY",
        "Order dispatched. Arriving in 24 min. Track live in app.",
        RiskLevel.SAFE, "18:02", "verdict/otp",
    verified = true,
    ),
)

private data class FeedDay(val day: String, val count: String, val msgs: List<RowMsg>)

/** Kit FEED_DAYS (S08) — exact copy, demo-labeled section. */
private val FEED_DAYS: List<FeedDay> = listOf(
    FeedDay(
        "AAJ", "14 SCANNED · 2 BLOCKED",
        listOf(
            RowMsg(
                "LOAN-BHARO",
                "₹2L instant loan! Install APK: tinyurl/loan-bharo No CIBIL check.",
                RiskLevel.CRITICAL, "21:04", "verdict/arrest",
            ),
            RowMsg(
                "JIO-CARE · verified",
                "Recharge of ₹239 successful. Valid till 02 Jan. -Jio",
                RiskLevel.SAFE, "16:20", "verdict/otp",
            verified = true,
            ),
        ),
    ),
    FeedDay(
        "KAL", "22 SCANNED · 3 BLOCKED",
        listOf(
            RowMsg(
                "+91 41900",
                "TRAI: Illegal activities on your SIM. Press 1 to speak to officer, else SIM blocked in 2 hrs.",
                RiskLevel.CRITICAL, "20:44", "verdict/arrest",
            ),
            RowMsg(
                "BP-ESCO BILL",
                "Final notice: bill ₹1,240 overdue. Pay now bit.ly/bpesco-now",
                RiskLevel.SUSPECT, "14:03", "verdict/upi",
            ),
            RowMsg(
                "GPAY · verified",
                "₹500 received from Ramesh K. Balance ₹4,120.",
                RiskLevel.SAFE, "11:31", "verdict/otp",
            verified = true,
            ),
        ),
    ),
    FeedDay(
        "12 DEC", "19 SCANNED · 1 BLOCKED",
        listOf(
            RowMsg(
                "UIDAI-FK",
                "Your Aadhaar-PAN link expired. Update KYC: bit.ly/aadhaar-pan2",
                RiskLevel.CRITICAL, "18:47", "verdict/arrest",
            ),
            RowMsg(
                "SWIGGY",
                "Priya delivered your order. Rate and get ₹30.",
                RiskLevel.SAFE, "13:09", "verdict/otp",
            verified = true,
            ),
        ),
    ),
)

private data class VerdictData(
    val kicker: String,
    val level: RiskLevel,
    val from: String,
    val via: String,
    val body: String,
    val head0: String,
    val head1: String,
    val rules: List<Pair<String, String>>,
    val verdict: String,
    val model: String,
)

/** Kit VERDICTS (S09 arrest / S10 upi / S11 otp) — exact copy. */
private val VERDICTS: Map<String, VerdictData> = mapOf(
    "arrest" to VerdictData(
        "VERDICT · DIGITAL ARREST · 21:06",
        RiskLevel.CRITICAL,
        "UNKNOWN · +91 78420",
        "SMS · sender never seen before",
        "CBI officer Rohan speaking. FIR 2026/881 filed against your Aadhaar. " +
            "A police video call starts in 10 minutes. Stay on the line. Do NOT tell family. " +
            "Deposit ₹2,40,000 into the RBI verification account to cancel the arrest.",
        "Police video call ka", "scene hai — jhooth.",
        listOf(
            "AUTHORITY_IMPERSONATION" to "CBI · RBI claims",
            "ISOLATION_TACTIC" to "\u201cdo not tell family\u201d",
            "LIVE_CALL_PRESSURE" to "video call in 10 min",
            "PAYMENT_TO_PERSONAL_ACC" to "₹2,40,000",
        ),
        "VERDICT: SCAM — 0.97",
        "shield-core v1.3 · int4 · conf 0.97 · 58 ms · on-device",
    ),
    "upi" to VerdictData(
        "VERDICT · UPI COLLECT · 20:59",
        RiskLevel.CRITICAL,
        "+91 99311",
        "SMS · lookalike UPI handle",
        "You have received a collect request of ₹9,999 from 'rblbank.refund@ybl'. " +
            "Enter your UPI PIN to APPROVE the refund credited to your account. " +
            "Request expires in 5 minutes.",
        "PIN maang raha hai.", "Paise nahi aa rahe.",
        listOf(
            "UPI_COLLECT_REQUEST" to "₹9,999 debit in disguise",
            "PIN_FOR_CREDIT_MYTH" to "PIN never receives money",
            "LOOKALIKE_HANDLE" to "rblbank.refund@ybl",
            "EXPIRY_URGENCY" to "expires in 5 minutes",
        ),
        "VERDICT: SCAM — 0.94",
        "shield-core v1.3 · int4 · conf 0.94 · 61 ms · on-device",
    ),
    "otp" to VerdictData(
        "VERDICT · SAFE OTP · 20:41",
        RiskLevel.SAFE,
        "HDFC-BNK · 140-px verified",
        "SMS · verified sender ID",
        "OTP 483920 for ₹1,500 txn at Amazon. Never share this OTP with anyone. -HDFC Bank",
        "Ye message bilkul theek hai.", "Kuch mat karo.",
        listOf(
            "VERIFIED_SENDER_ID" to "HDFC-BNK · trusted list",
            "OTP_CONTEXT_MATCH" to "₹1,500 txn matches spend",
            "NO_LINK" to "zero URLs detected",
            "NO_PAYMENT_DEMAND" to "nothing to pay",
        ),
        "VERDICT: SAFE — 0.02",
        "shield-core v1.3 · int4 · conf 0.02 · 54 ms · on-device",
    ),
)

// ------------------------------------------------------------------
// SMALL HELPERS — time, routes, entry serialization, intents
// ------------------------------------------------------------------

private val HOME_FILTERS = listOf("ALL", "THREATS", "SAFE")   // kit FILTERS
private val FEED_FILTERS = listOf("ALL", "RISKY", "SAFE")     // feed labels per brief
private const val LIVE_WINDOW_MS = 15 * 60_000L               // "LIVE" = scam in last 15 min

private fun tabRoute(t: Tab): String = when (t) {
    Tab.SHIELD -> "home"
    Tab.FEED -> "feed"
    Tab.FAMILY -> "family"
    Tab.MORE -> "more"
}

/** Filter semantics per kit: THREATS/RISKY = anything not SAFE. */
private fun passes(filter: String, level: RiskLevel): Boolean = when (filter) {
    "THREATS", "RISKY" -> level != RiskLevel.SAFE
    "SAFE" -> level == RiskLevel.SAFE
    else -> true
}

internal fun relTime(ts: Long, now: Long): String {
    val d = (now - ts).coerceAtLeast(0)
    return when {
        d < 60_000L -> "NOW"
        d < 3_600_000L -> "${d / 60_000L}M AGO"
        d < 86_400_000L -> "${d / 3_600_000L}H AGO"
        else -> SimpleDateFormat("dd MMM", Locale.US).format(Date(ts)).uppercase(Locale.US)
    }
}

internal fun clockTime(ts: Long): String = SimpleDateFormat("HH:mm", Locale.US).format(Date(ts))

private fun serializeEntry(e: RecentActivityStore.Entry): String =
    "${e.timestampMs},${e.category},${e.source},${if (e.isScam) 1 else 0}"

private fun parseEntry(json: String): RecentActivityStore.Entry? {
    val p = json.trim().split(",")
    if (p.size < 4) return null
    val ts = p[0].trim().toLongOrNull() ?: return null
    val scam = p[3].trim() == "1" || p[3].trim().equals("true", ignoreCase = true)
    return RecentActivityStore.Entry(ts, p[1].trim(), p[2].trim(), scam)
}

/** Real category → honest Hinglish headline (no content is stored; judgment only). */
private fun categoryHeadline(category: String): String = when (category) {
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
    "RULE_FALLBACK" -> "Shak hai — kuch mat karo."
    "BENIGN" -> "Ye message bilkul theek hai. Kuch mat karo."
    else -> category
}

/** Split a headline sentence at " — " into the kit's two serif lines. */
private fun splitHeadline(sentence: String): Pair<String, String> {
    val idx = sentence.indexOf(" — ")
    return if (idx > 0) {
        sentence.substring(0, idx) to sentence.substring(idx + 3)
    } else {
        sentence to ""
    }
}

// ---------- real Android actions (all try/catch-guarded) ----------

/** v2.7 perf: true when the system allows animation — the OS "remove
 *  animations" switch (or developer zero-scale) freezes every spring here. */
@Composable
private fun rememberAnimEnabled(): Boolean {
    val ctx = LocalContext.current
    return remember {
        Settings.Global.getFloat(
            ctx.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f,
        ) > 0f
    }
}

/** v2.7 perf: one medium spring spec for the whole file — damping 0.8f
 *  (gentle, no bouncy overshoot), medium stiffness; "design medium". */
private val RevealSpec = spring<Float>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)
private val RevealColorSpec = spring<Color>(dampingRatio = 0.8f, stiffness = Spring.StiffnessMedium)

/** BLOCK & REPORT — opens the dialer on 1930 (cyber helpline). Returns true if fired. */
private fun dial1930(ctx: Context): Boolean = try {
    ctx.startActivity(
        Intent(Intent.ACTION_DIAL, Uri.parse("tel:1930"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )
    true
} catch (_: Throwable) {
    false
}

/** Prefilled SMS to the family contact (blank number → chooser; user picks). */
private fun sendFamilySms(ctx: Context, body: String): Boolean = try {    val number = ctx.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
        .getString("family_contact", "")?.trim().orEmpty()
    val sms = Intent(Intent.ACTION_SENDTO, Uri.parse(if (number.isEmpty()) "smsto:" else "smsto:$number"))
        .putExtra("sms_body", body)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    ctx.startActivity(Intent.createChooser(sms, null))
    true
} catch (_: Throwable) {
    false
}

/** Panic step 01 — real endCall attempt, MODIFY_PHONE_STATE-guarded. */
private fun tryEndCall(ctx: Context): Boolean = try {
    val granted = ctx.checkSelfPermission(android.Manifest.permission.MODIFY_PHONE_STATE) ==
        PackageManager.PERMISSION_GRANTED
    val tm = ctx.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
    granted && tm != null && tm.endCall()
} catch (_: Throwable) {
    false
}

// v2.7 perf: single-tap permission affordances from Home (bilingual rows).
// No NEW permission surface: the listener deep-link already exists in
// Settings, and POST_NOTIFICATIONS is the same platform dialog the app
// already requests at boot — fired only ON TAP (nag-once law, never a
// prompt loop).

/** Home single-tap → the system notification-listener access screen. */
internal fun openListenerSettings(ctx: Context) {
    try {
        ctx.startActivity(
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
    } catch (_: Exception) {
    }
}

/**
 * Home single-tap → POST_NOTIFICATIONS prompt (API 33+, activity context
 * only). Returns false when it cannot fire (no activity / pre-33) so the
 * caller falls back to routing into Settings.
 */
internal fun requestPostNotif(ctx: Context): Boolean {
    if (android.os.Build.VERSION.SDK_INT < 33) return false
    val act = ctx as? android.app.Activity ?: return false
    return try {
        ActivityCompat.requestPermissions(
            act, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 4001,
        )
        true
    } catch (_: Throwable) {
        false
    }
}

// ------------------------------------------------------------------
// PRIVATE ATOMS — MessageRow / FilterRow / StatTile / PulseDot (kit 1:1)
// ------------------------------------------------------------------

@Composable
private fun PulseDot(color: Color, dotSize: Int = 4) {
    val pulse by rememberInfiniteTransition(label = "pulseDot").animateFloat(
        initialValue = 1f, targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Reverse),
        label = "pulseDot",
    )
    Box(
        Modifier.size(dotSize.dp).alpha(pulse).clip(CircleShape).background(color),
    )
}

/** Kit MessageRow — kit-exact card per row (screens.tsx:178-202: hairline
 *  rounded-xl bg-card p-3, space-y-2; live row = full red border). Mono
 *  sender 9px (+ cobalt verified check), 2-line body, verdict badge.
 *  Note: the caller supplies the 20dp column padding + 8dp row gaps. */
@Composable
private fun MessageRow(m: RowMsg, live: Boolean = false, onOpen: () -> Unit) {
    // v2.7 perf: medium entrance (fade + 12dp rise) on a single spring —
    // rows settling into the stream, not a showcase. Frozen when the system
    // "remove animations" switch is on.
    val animOk = rememberAnimEnabled()
    val appear = remember(animOk) { Animatable(if (animOk) 0f else 1f) }
    LaunchedEffect(animOk) {
        if (animOk) appear.animateTo(1f, RevealSpec) else appear.snapTo(1f)
    }
    Column(
        Modifier.fillMaxWidth()
            .graphicsLayer {
                alpha = appear.value
                translationY = (1f - appear.value) * 12.dp.toPx()
            }
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (live) Signals.dan.copy(alpha = 0.6f) else Chrome.line,
                RoundedCornerShape(12.dp),
            )
            .clickable { onOpen() }
            .padding(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                MonoText(
                    m.from, size = 9, tracking = 0.08f, weight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onBackground, maxLines = 1,
                )
                if (m.verified) {
                    MonoText(
                        "✓", size = 9, weight = FontWeight.SemiBold,
                        color = Signals.cobalt,
                    )
                }
            }
            MonoText(m.time, size = 8, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            m.text,
            style = BodyStyle(MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f)),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            RiskBadge(m.level)
            if (live) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    PulseDot(Signals.dan, 4)
                    MonoText("LIVE", size = 8, tracking = 0.16f, color = Signals.dan)
                }
            }
        }
    }
}

/** Kit FilterRow — h-7 rounded-full segs; selected inverted chip.
 *  v2.7 perf: chip ink animates on the same medium spring instead of an
 *  instant color swap (a quiet verdict-reveal grammar across the app). */
@Composable
private fun FilterRow(labels: List<String>, value: String, onChange: (String) -> Unit) {
    val animOk = rememberAnimEnabled()
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        labels.forEach { f ->
            val on = f == value
            val chipBg = if (animOk) {
                animateColorAsState(
                    if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
                    animationSpec = RevealColorSpec, label = "filterChip",
                ).value
            } else {
                if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
            }
            Box(
                Modifier.height(28.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(chipBg)
                    .then(if (!on) Modifier.border(1.dp, Chrome.line, RoundedCornerShape(999.dp)) else Modifier)
                    .clickable { onChange(f) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                MonoText(
                    f, size = 8, tracking = 0.14f,
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Kit stat tile (k/v hairline card, Brain/weekly pattern) — real values only. */
@Composable
private fun StatTile(k: String, v: String, modifier: Modifier = Modifier) {
    HairRow(modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoText(k, size = 8, color = MaterialTheme.colorScheme.onSurfaceVariant)
            MonoText(v, size = 11, weight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.onBackground)
        }
    }
}

// ------------------------------------------------------------------
// S06 + S07 — SHIELD HOME (safe / threat from the live ledger)
// ------------------------------------------------------------------

@Composable
fun HomeScreen(go: (String) -> Unit) {
    val ctx = LocalContext.current
    // v2.7 perf: resume tick re-queries grants the moment the user returns
    // from system settings — the "SHIELD BAND HAI" row flips without waiting
    // for the next 10s tick.
    val resumeTick = onResumeTick()
    // re-read the real ledger + counters on a 10s tick (keeps NOW / LIVE honest)
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(10_000); tick++ } }
    val now = remember(tick) { System.currentTimeMillis() }
    // v2.7 perf (ready-to-use state): Home renders instantly from the cached
    // ledger — every read below is prefs/file-backed, nothing blocks on
    // network or the ML engine before first frame.
    val entries = remember(tick) {
        RecentActivityStore.readAll(ctx).sortedByDescending { it.timestampMs }
    }

    // THE real threat signal: newest scam verdict inside the last 15 minutes
    val liveScam = entries.firstOrNull { it.isScam && now - it.timestampMs < LIVE_WINDOW_MS }
    val threat = liveScam != null

    var filter by remember { mutableStateOf("ALL") }
    val scanned = remember(tick) { KeyStoreHelper.counter(ctx, "stat_scanned") }
    val blocked = remember(tick) { KeyStoreHelper.counter(ctx, "stat_blocked") }
    val rupees = ShieldStore.rupeesFlagged   // compose-observable, real ₹ sum

    // risk index — real math: blocked/scanned ratio 0..99; "--" until first scan
    val safeIndex = if (scanned == 0) "--" else (((blocked * 100) / scanned).coerceIn(0, 99)).toString()

    // v2.7 perf: system-state reads memoised once per tick/resume (they used
    // to re-run on EVERY recomposition: Secure-settings string, crash-file
    // list, listener query, prefs, prefs, prefs).
    val alertsOn = remember(tick, resumeTick) {
        androidx.core.content.ContextCompat.checkSelfPermission(
            ctx, android.Manifest.permission.POST_NOTIFICATIONS
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED || android.os.Build.VERSION.SDK_INT < 33
    }
    val unreadCrashes = remember(tick, resumeTick) { com.frugalshield.sys.CrashLog.unreadCount(ctx) }
    val granted = remember(tick, resumeTick) { ShieldStore.listenerGranted(ctx) }
    val hbAgeH = remember(tick, resumeTick) {
        val hb = ctx.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
            .getLong("heartbeat_last_ok", 0L)
        if (hb == 0L) -1L else (System.currentTimeMillis() - hb) / 3_600_000L
    }
    // QA re-audit P2-12: the kit showcase fires REAL intents from inside the
    // production stream — the user can now turn the corpus off (Settings).
    // v2.7 perf: prefs read memoised (was per recomposition).
    val demoOn = remember(tick, resumeTick) {
        ctx.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
            .getBoolean("show_demo_corpus", true)
    }

    val liveRow = remember(tick, liveScam) { liveScam?.let { e ->
        RowMsg(
            e.category, "${e.source} · ${relTime(e.timestampMs, now)}",
            RiskLevel.CRITICAL, "NOW", "entry/${android.net.Uri.encode(serializeEntry(e))}",
        )
    } }
    val realRows = remember(tick, entries, now) { entries.take(5).map { e ->
        RowMsg(
            e.category, "${e.source} · ${relTime(e.timestampMs, now)}",
            if (e.isScam) RiskLevel.CRITICAL else RiskLevel.SAFE,
            clockTime(e.timestampMs), "entry/${android.net.Uri.encode(serializeEntry(e))}",
        )
    } }

    // QA round-3 P2: a prefs write inside composition on every
    // recomposition — side effects belong in an effect
    LaunchedEffect(alertsOn, granted) {
        if (alertsOn && granted &&
            com.frugalshield.context.ShieldStore.batteryExempt(ctx)
        ) {
            com.frugalshield.sys.ShieldHeartbeat.stampOk(ctx)
        }
    }

    // v2.7 perf: the stream list is rebuilt only when an input changes — it
    // used to be re-allocated on every recomposition, including filter taps.
    val stream = remember(liveRow, realRows, alertsOn, unreadCrashes, granted, hbAgeH) {
        buildList {
            // v2.2.0 — the ledger doubles as the system status surface:
            // crash ledger surfacing (QA 4.3) + POST_NOTIFICATIONS honesty chip (QA 1.1)
            if (unreadCrashes > 0) add(
                RowMsg("CRASH LEDGER · $unreadCrashes NEW", "debug bench — review or send", RiskLevel.SUSPECT, "SYS", "debug")
            )
            if (!alertsOn) add(
                // v2.7 perf: bilingual single-tap affordance (EN + हिन्दी) —
                // taps request the SAME POST_NOTIFICATIONS prompt the app
                // already uses; once per open, never a nag loop.
                RowMsg(
                    "ALERTS OFF · अलर्ट बंद",
                    "Scam alerts dark — tap to grant notifications. / स्कैम अलर्ट बंद — सूचनाएँ चालू करने के लिए टैप करें →",
                    RiskLevel.SUSPECT, "SYS", "sys/alerts",
                )
            )
            // UX-REVIEW-v2.5 MUST-1: no listener = the shield catches NOTHING.
            // The green VERIFIED row used to print over a disarmed shield — a
            // first-timer reads calm green and believes they are protected.
            if (!granted) add(
                RowMsg(
                    "ENABLE SHIELD · शील्ड चालू करें",
                    "Notification access off — nothing is caught right now. One tap to fix. / सूचना एक्सेस बंद — अभी कुछ पकड़ा नहीं जा रहा. ठीक करने के लिए टैप करें →",
                    RiskLevel.CRITICAL, "SYS", "sys/listener",
                )
            ) else when {
                hbAgeH < 0L -> add(
                    RowMsg("HEARTBEAT · NO DATA YET", "6h vitals worker arms after onboarding", RiskLevel.SAFE, "SYS", "more")
                )
                hbAgeH >= 7L -> add(
                    RowMsg("SHIELD STATUS UNKNOWN · ${hbAgeH}H", "vitals check lost — OEM kill? open SHIELD STATUS", RiskLevel.SUSPECT, "SYS", "more")
                )
                else -> add(
                    RowMsg("HEARTBEAT · VERIFIED ${hbAgeH}H AGO", "all vitals green — 6h worker on watch", RiskLevel.SAFE, "SYS", "more")
                )
            }
            // v2.7.0 — MESSAGES affordance (owner brief: "view like a simple
            // messaging app"): one SYS-styled row beside the ENABLE SHIELD set
            // → the chat-style verdict ledger. Same RowMsg styling as above.
            add(
                RowMsg(
                    "MESSAGES · संदेश",
                    "Every scan as a chat bubble — colour + risk %. / हर scan एक chat bubble में — रंग + रिस्क % →",
                    RiskLevel.SAFE, "SYS", "messages",
                )
            )
            if (liveRow != null) add(liveRow)
            realRows.forEach { if (liveRow == null || it.route != liveRow.route) add(it) }
        }
    }
    // v2.7 perf: filter projection is derived state — recomputes only when
    // the filter flips or the stream changes, never on unrelated recomposition.
    val streamShown by remember(stream) { derivedStateOf { stream.filter { passes(filter, it.level) } } }
    val demoShown = remember(demoOn, filter) { if (demoOn) HOME_MSGS.filter { passes(filter, it.level) } else emptyList() }

    // v2.7 perf: single-tap affordance — sys/* rows act in place instead of
    // the old two-hop (row → Settings → grant).
    val openHomeRow: (RowMsg) -> Unit = { m ->
        when (m.route) {
            "sys/listener" -> openListenerSettings(ctx)
            "sys/alerts" -> if (!requestPostNotif(ctx)) go("more")
            else -> go(m.route)
        }
    }
    // v2.7 perf: verdict reveal — shield/threat ink cross-fades on the same
    // medium spring; frozen entirely when the system removes animations.
    val animOk = rememberAnimEnabled()
    val sig = if (threat) Signals.dan else Signals.safe
    val sigReveal = if (animOk) {
        animateColorAsState(sig, animationSpec = RevealColorSpec, label = "shieldSig").value
    } else sig
    val riskInk = if (animOk) {
        animateColorAsState(
            if (threat) Signals.dan else MaterialTheme.colorScheme.onBackground,
            animationSpec = RevealColorSpec, label = "riskInk",
        ).value
    } else if (threat) Signals.dan else MaterialTheme.colorScheme.onBackground

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StatusBar(threat = threat)

        // header — Devanagari wordmark serif + state chip (kit S06/S07)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // kit S06 header: serif-display Latin wordmark ("Chaukas") — Instrument
            // Serif has no Devanagari glyphs, so the चौकस lockup lives on Splash
            // only (which uses the Noto Devanagari family, law §2.5)
            Text("Chaukas", style = Serif.Display(24, MaterialTheme.colorScheme.onBackground))
            Row(
                // MUST-3: the THREAT chip was a dead status light — now it is
                // the fastest door to panic from ANY screen state
                Modifier.clip(RoundedCornerShape(999.dp))
                    .border(1.dp, sigReveal.copy(alpha = 0.5f), RoundedCornerShape(999.dp))
                    .clickable(enabled = threat) { go("panic") }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                PulseDot(sigReveal, 6)
                MonoText(if (threat) "THREAT ACTIVE → PANIC" else "SHIELD UP", size = 8, tracking = 0.16f, color = sigReveal)
            }
        }

        // stats row — hard counters only (₹ labeled FLAGGED unless 0)
        val money = if (rupees == 0) "₹0 LOST" else "₹$rupees FLAGGED"
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // SPEC-v2.4 §1: TODAY means today — the date-keyed ring, not the
            // since-install counters this line used to mislabel
            val today = remember(tick) { com.frugalshield.context.DayStats.last(ctx, 1) }
            MonoText(
                "TODAY · ${today.scanned} SCANNED · ${today.blocked} BLOCKED · ${formatRupeesLakh(today.rupees)}",
                size = 9, tracking = 0.12f,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            // kit meta right slot — live truth, never a fake simulate (§2.3:
            // on a threat screen everything is an action)
            if (liveScam != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.clickable { go("entry/${android.net.Uri.encode(serializeEntry(liveScam))}") },
                ) {
                    PulseDot(Signals.dan, 4)
                    MonoText("LIVE · ${liveScam.category}", size = 8, tracking = 0.14f, color = Signals.dan)
                }
            } else {
                MonoText(
                    "VIEW LEDGER →", size = 8, tracking = 0.14f,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.clickable { go("feed") },
                )
            }
        }

        // risk index card — dither orb (safe) / alarm (threat)
        Row(
            Modifier.padding(horizontal = 20.dp)
                .fillMaxWidth()
                .height(92.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surface)
                .border(1.dp, Chrome.line, RoundedCornerShape(12.dp)),
        ) {
            Box(Modifier.fillMaxHeight().weight(0.46f)) {
                DitherScene(
                    scene = if (threat) SceneId.ALARM else SceneId.ORB,
                    modifier = Modifier.fillMaxSize(),
                    fps = if (threat) 24 else 20,
                    offscreenWidth = 140,
                    dark = isDarkPolarity(),
                )
            }
            Box(Modifier.fillMaxHeight().width(1.dp).background(Chrome.line))
            Column(
                Modifier.fillMaxHeight().weight(0.54f).padding(12.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                MonoText("RISK INDEX", size = 8, color = MaterialTheme.colorScheme.onSurfaceVariant)
                // honesty law: the SAME real ratio math in both polarities —
                // threat just tints it red (never an invented constant)
                Text(
                    safeIndex,
                    style = Serif.Display(30, riskInk),
                    modifier = Modifier.padding(top = 4.dp),
                )
                MonoText(
                    if (threat) "CRITICAL — LIVE SCAM DETECTED · ${liveScam?.category ?: ""}"
                    else if (scanned == 0) "ARMED — NO SCANS YET"
                    else if (blocked > 0) "ELEVATED — $blocked/$scanned BLOCKED"
                    else "STEADY — $scanned SCANNED · NO LIVE THREAT",
                    size = 8, tracking = 0.08f,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }

        // filter
        Box(Modifier.padding(horizontal = 20.dp).padding(top = 12.dp)) {
            FilterRow(HOME_FILTERS, filter) { filter = it }
        }

        // stream — real rows first, demo corpus below under a mono label
        Column(
            Modifier.weight(1f).fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            streamShown.forEach { m ->
                MessageRow(m, live = liveRow != null && m.route == liveRow.route) { openHomeRow(m) }
            }
            if (streamShown.isEmpty()) {
                MonoText(
                    "NO REAL SCANS MATCH THIS FILTER YET",
                    size = 8, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.height(8.dp))
            MonoText(
                "DEMO CORPUS · KIT SHOWCASE — TAP FOR DEMO VERDICTS",
                size = 8, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            demoShown.forEach { m -> MessageRow(m) { go(m.route) } }
        }

        TabBar(active = Tab.SHIELD) { t -> go(tabRoute(t)) }
    }
}

// ------------------------------------------------------------------
// S08 — SCAN FEED (real day ledger + demo corpus)
// ------------------------------------------------------------------

private data class DayGroup(val label: String, val count: String, val entries: List<RecentActivityStore.Entry>)

private fun dayGroups(entries: List<RecentActivityStore.Entry>, now: Long): List<DayGroup> {
    if (entries.isEmpty()) return emptyList()
    val cal = Calendar.getInstance()
    cal.timeInMillis = now
    val todayKey = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    cal.add(Calendar.DAY_OF_YEAR, -1)
    val yesterdayKey = cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    val fmt = SimpleDateFormat("dd MMM", Locale.US)
    return entries
        .groupBy { e ->
            val c = Calendar.getInstance()
            c.timeInMillis = e.timestampMs
            c.get(Calendar.YEAR) * 1000 + c.get(Calendar.DAY_OF_YEAR)
        }
        .entries
        .sortedByDescending { it.key }
        .map { (key, list) ->
            val label = when (key) {
                todayKey -> "AAJ"
                yesterdayKey -> "KAL"
                else -> fmt.format(Date(list.maxOf { it.timestampMs })).uppercase(Locale.US)
            }
            DayGroup(
                label,
                "${list.size} SCANNED · ${list.count { it.isScam }} BLOCKED",
                list.sortedByDescending { it.timestampMs },
            )
        }
}

@Composable
fun FeedScreen(go: (String) -> Unit) {
    val ctx = LocalContext.current
    var tick by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(15_000); tick++ } }
    val now = remember(tick) { System.currentTimeMillis() }
    val entries = remember(tick) {
        val e = RecentActivityStore.readAll(ctx).sortedByDescending { it.timestampMs }
        // inbox-lite hygiene: prune title metadata for evicted rows
        RecentActivityStore.pruneTitles(ctx, e.map { it.timestampMs.toString() }.toSet())
        e
    }
    var filter by remember { mutableStateOf("ALL") }
    val groups = remember(tick) { dayGroups(entries, now) }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StatusBar()
        ScreenHead(
            kicker = "LEDGER · INBOX →",
            title = "Har scan ka\nrecord.",
            sub = "Trust = receipts. Har verdict, har din, ek jagah.",
        )
        Box(Modifier.padding(horizontal = 20.dp).padding(bottom = 8.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Pill("INBOX →", tone = PillTone.PRIMARY, size = PillSize.SM) { go("inbox") }
            }
            FilterRow(FEED_FILTERS, filter) { filter = it }
        }

        Column(
            Modifier.weight(1f).fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 8.dp, bottom = 16.dp),
        ) {
            // real ledger — day-grouped, honest counts
            groups.forEach { g ->
                val shown = g.entries
                    .filter { passes(filter, if (it.isScam) RiskLevel.CRITICAL else RiskLevel.SAFE) }
                    .map { e ->
                        RowMsg(
                            e.category, "${e.source} · ${relTime(e.timestampMs, now)}",
                            if (e.isScam) RiskLevel.CRITICAL else RiskLevel.SAFE,
                            clockTime(e.timestampMs), "entry/${android.net.Uri.encode(serializeEntry(e))}",
                        )
                    }
                if (shown.isEmpty()) return@forEach
                Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MonoText(g.label, size = 9, tracking = 0.18f, weight = FontWeight.SemiBold)
                        MonoText(g.count, size = 8, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Chrome.line))
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        shown.forEach { m -> MessageRow(m) { go(m.route) } }
                    }
                }
            }
            if (entries.isEmpty()) {
                MonoText(
                    "NO REAL SCANS ON THIS DEVICE YET — SHIELD ARMED",
                    size = 8, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp),
                )
            }

            // demo corpus — kit showcase data, clearly labeled
            MonoText(
                "DEMO CORPUS — KIT SHOWCASE · NOT YOUR LOG",
                size = 8, color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp),
            )
            FEED_DAYS.forEach { d ->
                val msgs = d.msgs.filter { passes(filter, it.level) }
                if (msgs.isEmpty()) return@forEach
                Column(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(bottom = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MonoText(d.day, size = 9, tracking = 0.18f, weight = FontWeight.SemiBold)
                        MonoText(d.count, size = 8, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Box(Modifier.fillMaxWidth().height(1.dp).background(Chrome.line))
                    Spacer(Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        msgs.forEach { m -> MessageRow(m) { go(m.route) } }
                    }
                }
            }
        }

        TabBar(active = Tab.FEED) { t -> go(tabRoute(t)) }
    }
}

// ------------------------------------------------------------------
// S09 / S10 / S11 — VERDICTS (shared layout, kit VerdictScreen 1:1)
// ------------------------------------------------------------------

@Composable
private fun VerdictLayout(
    kicker: String,
    level: RiskLevel,
    evidence: String,
    from: String,
    via: String,
    body: String,
    head0: String,
    head1: String,
    termLines: List<String>,
    termHighlight: Map<Int, Color>,
    go: (String) -> Unit,
    actions: @Composable ColumnScope.() -> Unit,   // LAST — call sites use a trailing lambda
) {
    val safe = level == RiskLevel.SAFE
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StatusBar(threat = !safe)
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(top = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            MonoText(
                "← SHIELD", size = 9, tracking = 0.16f,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clickable { go("home") },
            )
            MonoText(evidence, size = 8, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(
            Modifier.weight(1f).fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 20.dp),
        ) {
            MonoText(
                kicker, size = 9, tracking = 0.16f, weight = FontWeight.SemiBold,
                color = if (safe) Signals.safe else Signals.dan,
                modifier = Modifier.padding(horizontal = 20.dp).padding(top = 12.dp),
            )
            HairRow(Modifier.padding(horizontal = 20.dp).padding(top = 12.dp)) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MonoText(from, size = 10, tracking = 0.06f, weight = FontWeight.SemiBold)
                    RiskBadge(level)
                }
                MonoText(
                    via, size = 8, tracking = 0.1f,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Spacer(Modifier.height(10.dp))
                Box(Modifier.fillMaxWidth().height(1.dp).background(Chrome.line))
                Spacer(Modifier.height(10.dp))
                Text(
                    body,
                    style = TextStyle(
                        fontFamily = PlexMono,
                        fontSize = 10.sp,
                        lineHeight = 10.sp * 1.65f,
                        color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.85f),
                    ),
                )
            }
            Column(Modifier.padding(horizontal = 20.dp).padding(top = 16.dp)) {
                Text(head0, style = Serif.Display(25, MaterialTheme.colorScheme.onBackground))
                if (head1.isNotEmpty()) {
                    Text(
                        head1,
                        style = Serif.Display(
                            25,
                            if (safe) MaterialTheme.colorScheme.onBackground else Signals.dan,
                        ),
                    )
                }
            }
            Term(
                lines = termLines,
                modifier = Modifier.padding(horizontal = 20.dp).padding(top = 16.dp),
                highlight = termHighlight,
            )
            Column(
                Modifier.padding(horizontal = 20.dp).padding(top = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = actions,
            )
        }
    }
}

// ------------------------------------------------------------------
// S09 / S10 / S11 — DEMO VERDICTS (kit corpus, labeled DEMO)
// ------------------------------------------------------------------

@Composable
fun VerdictDemoScreen(verdictId: String, go: (String) -> Unit) {
    val ctx = LocalContext.current
    val v = VERDICTS[verdictId]
    if (v == null) {
        FallbackScreen("UNKNOWN VERDICT ID · $verdictId", go)
        return
    }
    var reported by remember { mutableStateOf(false) }
    var familySent by remember { mutableStateOf(false) }
    var trusted by remember { mutableStateOf(TrustedSenderStore.isTrusted(ctx, "HDFC-BNK")) }
    val safe = v.level == RiskLevel.SAFE

    // rule trace — kit ├/└ lines with padEnd alignment
    // v2.7 perf: trace built once per verdict (was rebuilt every recomposition)
    val termLines = remember(v) {
        buildList {
            add(v.verdict)
            v.rules.forEachIndexed { i, r ->
                val branch = if (i == v.rules.lastIndex) "└" else "├"
                add("$branch ${r.first.padEnd(26)} ${r.second}")
            }
            add(v.model)
        }
    }

    VerdictLayout(
        kicker = "DEMO · ${v.kicker}",
        level = v.level,
        evidence = "DEMO · EVIDENCE #CH-8841",
        from = v.from,
        via = v.via,
        body = v.body,
        head0 = v.head0,
        head1 = v.head1,
        termLines = termLines,
        termHighlight = mapOf(0 to if (safe) Signals.safe else Signals.dan),
        go = go,
    ) {
        if (safe) {
            Pill("OK, GOT IT — DO NOTHING", Modifier.fillMaxWidth(), PillTone.SUCCESS) { go("home") }
            // HDFC-BNK is already in the kit seed defaults → honest read-back state
            Pill(
                if (trusted) "IN BHAROSA LIST ✓" else "ALWAYS TRUST HDFC-BNK",
                Modifier.fillMaxWidth(), PillTone.GHOST, enabled = !trusted,
            ) {
                TrustedSenderStore.add(ctx, "HDFC-BNK")
                trusted = TrustedSenderStore.isTrusted(ctx, "HDFC-BNK")
            }
        } else {
            Pill(
                // QA re-audit blocker-1: opening the dialer is NOT a report —
                // no fabricated REF. The honest receipt states what happened.
                if (reported) "DIALLED 1930 · REPORT IT, STAY ON LINE" else "BLOCK & REPORT TO 1930",
                Modifier.fillMaxWidth(), PillTone.DANGER, enabled = !reported,
            ) { if (dial1930(ctx)) reported = true }
            val familyLabel = when {
                familySent -> "SMS DRAFT READY — PRESS SEND"
                !ShieldStore.notifFamily -> "FAMILY ALERTS OFF"
                else -> "ASK FAMILY FIRST"
            }
            Pill(
                familyLabel, Modifier.fillMaxWidth(), PillTone.GHOST,
                enabled = ShieldStore.notifFamily && !familySent,
            ) {
                // UX-REVIEW-v2.5 MUST-2: Maa reads this, not an engineer —
                // warm Hinglish voice, ends in the one instruction that matters
                val body = "${v.head0} ${v.head1} — ye message Chaukas ne pakda hai. Paisa ya OTP maangna = scam. Shak ho to turant 1930 dial karein. Koi bhi message ka content share nahi hota."
                if (sendFamilySms(ctx, body)) familySent = true
            }
            // UX-REVIEW-v2.5 MUST-3: panic was gated to digital-arrest only —
            // a UPI-scam victim mid-call had no panic path. Any live scam opens it.
            if (verdictId == "arrest" || !safe) {
                Pill(
                    if (verdictId == "arrest") "LIVE CALL → OPEN PANIC SHIELD" else "SCAM JARI HAI? → PANIC SHIELD",
                    Modifier.fillMaxWidth(), PillTone.OUTLINE_DANGER,
                ) { go("panic") }
            }
        }
    }
}

// ------------------------------------------------------------------
// REAL VERDICT — built from a RecentActivityStore.Entry ("ts,category,source,isScam")
// ------------------------------------------------------------------

@Composable
fun VerdictEntryScreen(entryJson: String, go: (String) -> Unit) {
    val ctx = LocalContext.current
    val e = parseEntry(entryJson)
    if (e == null) {
        FallbackScreen("ENTRY UNREADABLE — JUDGMENT NOT STORED", go)
        return
    }
    val now = remember { System.currentTimeMillis() }
    val safe = !e.isScam
    val level = if (e.isScam) RiskLevel.CRITICAL else RiskLevel.SAFE
    val (head0, head1) = splitHeadline(categoryHeadline(e.category))
    val showModel = e.source.trim().lowercase(Locale.US) != "rules"

    // QA re-audit blocker-2: provenance is printed AS STORED — a rules-only
    // fail-safe verdict or a cloud verdict must never wear the int4 badge
    // v2.7 perf: provenance trace remembered per entry (was per recomposition)
    val rulePairs = remember(e) {
        buildList {
            add("SOURCE" to e.source)
            add("CATEGORY" to e.category)
            if (showModel) add("MODEL" to e.source)
        }
    }
    val termLines = remember(e, rulePairs) {
        buildList {
            add(if (e.isScam) "VERDICT: SCAM" else "VERDICT: SAFE")
            rulePairs.forEachIndexed { i, r ->
                val branch = if (i == rulePairs.lastIndex) "└" else "├"
                add("$branch ${r.first.padEnd(26)} ${r.second}")
            }
        }
    }

    var reported by remember { mutableStateOf(false) }
    var familySent by remember { mutableStateOf(false) }

    VerdictLayout(
        kicker = "VERDICT · ${e.category} · ${clockTime(e.timestampMs)}",
        level = level,
        evidence = "EVIDENCE #CH-${(e.timestampMs % 100_000L).toString().padStart(5, '0')}",
        from = "NOTIFICATION · ${e.source.uppercase(Locale.US)}",
        via = "SHIELD SCAN · ${relTime(e.timestampMs, now)}",
        body = "Content is never stored — judgment only (privacy by architecture)",
        head0 = head0,
        head1 = head1,
        termLines = termLines,
        termHighlight = mapOf(0 to if (safe) Signals.safe else Signals.dan),
        go = go,
    ) {
        if (safe) {
            // no sender token is stored (privacy by architecture) → nothing to whitelist
            Pill("OK, GOT IT — DO NOTHING", Modifier.fillMaxWidth(), PillTone.SUCCESS) { go("home") }
        } else {
            Pill(
                // QA re-audit blocker-1: opening the dialer is NOT a report —
                // no fabricated REF. The honest receipt states what happened.
                if (reported) "DIALLED 1930 · REPORT IT, STAY ON LINE" else "BLOCK & REPORT TO 1930",
                Modifier.fillMaxWidth(), PillTone.DANGER, enabled = !reported,
            ) { if (dial1930(ctx)) reported = true }
            val familyLabel = when {
                familySent -> "SMS DRAFT READY — PRESS SEND"
                !ShieldStore.notifFamily -> "FAMILY ALERTS OFF"
                else -> "ASK FAMILY FIRST"
            }
            Pill(
                familyLabel, Modifier.fillMaxWidth(), PillTone.GHOST,
                enabled = ShieldStore.notifFamily && !familySent,
            ) {
                val body = "$head0 ${if (head1.isNotEmpty()) "$head1 " else ""}— ye message Chaukas ne pakda hai. Paisa ya OTP maangna = scam. Shak ho to turant 1930 dial karein. Koi bhi message ka content share nahi hota."
                if (sendFamilySms(ctx, body)) familySent = true
            }
            if (e.category == "DIGITAL_ARREST_COERCION" || e.isScam) {
                Pill(
                    if (e.category == "DIGITAL_ARREST_COERCION") "LIVE CALL → OPEN PANIC SHIELD" else "SCAM JARI HAI? → PANIC SHIELD",
                    Modifier.fillMaxWidth(), PillTone.OUTLINE_DANGER,
                ) { go("panic") }
            }
        }
        // real receipt tiles — hard values only
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { StatTile("SCANNED", clockTime(e.timestampMs)) }
            Box(Modifier.weight(1f)) { StatTile("ENGINE", e.source.uppercase(Locale.US)) }
        }
    }
}

/** Honest minimal screen for malformed input / unknown ids. */
@Composable
private fun FallbackScreen(reason: String, go: (String) -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StatusBar()
        ScreenHead(
            kicker = "LEDGER · INBOX →",
            title = "Kuch dikh nahi raha.",
            sub = "The verdict reference could not be read on this device. Nothing was invented to fill the gap.",
        )
        Term(
            lines = listOf("> $reason", "> no fabricated verdict will be shown"),
            modifier = Modifier.padding(horizontal = 20.dp),
        )
        Box(Modifier.padding(horizontal = 20.dp).padding(top = 16.dp)) {
            Pill("← BACK TO SHIELD", Modifier.fillMaxWidth()) { go("home") }
        }
    }
}

// ------------------------------------------------------------------
// S12 — PANIC LOCK (v2: alarm-ramp red on the same grounds — no separate panic ground)
// ------------------------------------------------------------------

@Composable
private fun PanicStep(
    n: String,
    title: String,
    desc: String,
    done: Boolean,
    cta: String,
    doneCta: String,
    onAction: () -> Unit,
) {
    // kit panic cards: bg-card/90 — the alarm dither glows through (s12)
    Column(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.9f))
            .border(1.dp, Chrome.line, RoundedCornerShape(12.dp))
            .padding(12.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                MonoText(
                    n, size = 11, weight = FontWeight.SemiBold,
                    color = if (isDarkPolarity()) BrandGround.amberDark else BrandGround.amberLight,
                )
                MonoText(title, size = 10, tracking = 0.14f, weight = FontWeight.SemiBold)
            }
            Pill(
                if (done) doneCta else cta,
                tone = if (done) PillTone.SUCCESS else PillTone.DANGER,
                size = PillSize.SM,
                enabled = !done,
                onClick = onAction,
            )
        }
        Text(
            desc,
            style = BodyStyle(MaterialTheme.colorScheme.onSurfaceVariant),
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

@Composable
fun PanicScreen(go: (String) -> Unit) {
    val ctx = LocalContext.current
    val bg = MaterialTheme.colorScheme.background

    // hold-to-dismiss — real fill: 40ms tick, +3.5 while holding, −6 decay (kit exact)
    var hold by remember { mutableStateOf(0f) }
    var holding by remember { mutableStateOf(false) }
    var held by remember { mutableStateOf(false) }
    var callEnded by remember { mutableStateOf<String?>(null) }
    var alerted by remember { mutableStateOf(false) }
    var dialing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        while (true) {
            // perf R5: 25Hz forever — including while idle. Adaptive cadence:
            // 40ms only while holding/draining, 250ms parked; and the drain
            // no longer writes the same value every tick (structural
            // equality already suppresses recomposition, but the write
            // itself churned the coroutine 25x/s on the worst screen).
            if (held) { delay(250); continue }
            delay(if (holding || hold > 0f) 40 else 250)
            hold = if (holding) (hold + 3.5f).coerceAtMost(100f) else (hold - 6f).coerceAtLeast(0f)
            if (hold >= 100f) {
                holding = false
                held = true
            }
        }
    }
    LaunchedEffect(held) {
        if (held) {
            delay(1600)
            go("home")
        }
    }

    Column(Modifier.fillMaxSize()) {
        // v2 render (s12): the ALARM dither is FULL-BLEED — status bar floats
        // on the art, no flat band above it
        Box(Modifier.weight(1f).fillMaxWidth()) {
            DitherScene(
                scene = SceneId.ALARM,
                modifier = Modifier.fillMaxSize(),
                fps = 26,
                offscreenWidth = 190,
                dark = isDarkPolarity(),
            )
            StatusBar(threat = true)
            // directional scrims — the ONLY gradients allowed by the spec
            Box(
                Modifier.fillMaxWidth().height(64.dp)
                    .align(Alignment.TopCenter)
                    .background(Brush.verticalGradient(listOf(bg.copy(alpha = 0.9f), Color.Transparent))),
            )
            Box(
                Modifier.fillMaxWidth().height(160.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(bg, bg.copy(alpha = 0.85f), Color.Transparent),
                        ),
                    ),
            )

            Column(
                Modifier.fillMaxSize()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp),
            ) {
                MonoText(
                    "PANIC SHIELD · ACTIVE", size = 9, color = Signals.dan,
                    modifier = Modifier.padding(top = 4.dp),
                )
                Text(
                    buildAnnotatedString {
                        append("Sab theek hoga.\nBas ")
                        withStyle(SpanStyle(color = Signals.dan)) { append("3 kaam") }
                        append(".")
                    },
                    style = Serif.Display(30, MaterialTheme.colorScheme.onBackground),
                    modifier = Modifier.padding(top = 8.dp),
                )

                Column(Modifier.padding(top = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    PanicStep(
                        n = "01", title = "CALL KATDO",
                        desc = "Video call band. Police aise nahi aati.",
                        done = callEnded != null,
                        cta = "END THE CALL",
                        doneCta = callEnded ?: "CALL ENDED ✓",
                    ) {
                        // real attempt; honest fallback text when Android refuses
                        callEnded = if (tryEndCall(ctx)) "CALL ENDED ✓"
                        else "SWITCH TO BANK APP — CALL SE HAT JAO ✓"
                    }
                    PanicStep(
                        n = "02", title = "FAMILY KO BATAO",
                        desc = "Isolation hi hathiyar hai. Bata do.",
                        done = alerted,
                        cta = "ALERT MAA + PAPA",
                        doneCta = "ALERTED ✓",
                    ) {
                        val body = "Digital arrest ka call aaya hai — Chaukas panic shield. " +
                            "Paisa mat bhejo, mere saath baat karo."
                        if (sendFamilySms(ctx, body)) alerted = true
                    }
                    PanicStep(
                        n = "03", title = "1930 DIAL",
                        desc = "Cyber helpline — national scam control.",
                        done = dialing,
                        cta = "DIAL 1930",
                        doneCta = "DIALING…",
                    ) {
                        if (dial1930(ctx)) dialing = true
                    }
                }

                Spacer(Modifier.weight(1f))

                MonoText(
                    "SCAMMERS SAY: “TAP THE WHITE BUTTON.” ISLIYE — DISMISS SIRF 2 SECOND HOLD SE.",
                    size = 9, tracking = 0.1f,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 16.dp),
                )
                // hold pill — real fill fraction, dismiss only at 100
                Box(
                    Modifier.fillMaxWidth().padding(top = 8.dp)
                        .height(56.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .border(1.dp, Signals.dan.copy(alpha = 0.6f), RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.8f))
                        .pointerInput(held) {
                            detectTapGestures(
                                onPress = {
                                    if (!held) {
                                        holding = true
                                        tryAwaitRelease()
                                        holding = false
                                    }
                                },
                            )
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        Modifier.fillMaxHeight()
                            .fillMaxWidth(hold / 100f)
                            .background(Signals.dan.copy(alpha = 0.25f)),
                    )
                    MonoText(
                        when {
                            held -> "SHIELD DISMISSED ✓"
                            hold > 8f -> "KEEP HOLDING… ${hold.toInt()}%"
                            else -> "HOLD 2s TO DISMISS"
                        },
                        size = 10, tracking = 0.16f, weight = FontWeight.Medium,
                        color = if (held) Signals.safe else Signals.dan,
                    )
                }
            }
        }
    }
}
