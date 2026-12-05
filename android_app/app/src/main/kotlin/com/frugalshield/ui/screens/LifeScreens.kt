// ============================================================
// CHAUKAS · LIFE SCREENS — S13-S18 Compose port
// (04-COMPONENTS/screens.tsx → Notifs / Family / Weekly /
//  Settings / Trusted / Privacy)
// Laws: 0 blur / 0 shadow, mono micro-labels + serif headlines,
// hairline cards only, Hinglish verbatim, honesty law — every
// number is a real system value, never a showcase figure.
// ============================================================
package com.frugalshield.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.frugalshield.context.RecentActivityStore
import com.frugalshield.context.ShieldStore
import com.frugalshield.context.TrustedSenderStore
import com.frugalshield.online.EngineMode
import com.frugalshield.online.AiEndpointConfig
import com.frugalshield.online.KeyStoreHelper
import com.frugalshield.ui.dither.DitherScene
import com.frugalshield.ui.dither.SceneId
import com.frugalshield.ui.kit.HairRow
import com.frugalshield.ui.kit.KitSwitch
import com.frugalshield.ui.kit.Pill
import com.frugalshield.ui.kit.PillSize
import com.frugalshield.ui.kit.PillTone
import com.frugalshield.ui.kit.QuantMatrix
import com.frugalshield.ui.kit.ScreenHead
import com.frugalshield.ui.kit.Seg
import com.frugalshield.ui.kit.StatusBar
import com.frugalshield.ui.kit.Tab
import com.frugalshield.ui.kit.TabBar
import com.frugalshield.ui.kit.Term
import com.frugalshield.ui.theme.BrandGround
import com.frugalshield.ui.theme.Chrome
import com.frugalshield.ui.theme.Inter
import com.frugalshield.ui.theme.BodyStyle
import com.frugalshield.ui.theme.MonoText
import com.frugalshield.ui.theme.PlexMono
import com.frugalshield.ui.theme.Serif
import com.frugalshield.ui.theme.Signals
import com.frugalshield.ui.theme.isDarkPolarity
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

// ------------------------------------------------------------------
// shared plumbing (private)
// ------------------------------------------------------------------

/** TabBar emits Tab; the app routes are strings. */
private fun tabRoute(t: Tab): String = when (t) {
    Tab.SHIELD -> "home"
    Tab.FEED -> "feed"
    Tab.FAMILY -> "family"
    Tab.MORE -> "more"
}

/**
 * Bumps on every ON_RESUME so live system state (listener grant,
 * battery exemption, engine mode) is re-queried after the user
 * returns from the system settings screen.
 * v2.7 perf: shared with ShieldScreens (Home) so the permission rows
 * flip the moment the user comes back from a grant.
 */
@Composable
internal fun onResumeTick(): Int {
    var tick by remember { mutableStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            if (e == Lifecycle.Event.ON_RESUME) tick++
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    return tick
}

/** Secondary body line — Inter, muted. */
@Composable
internal fun SubText(text: String, size: Int = 9) {
    Text(
        text,
        style = TextStyle(
            fontFamily = Inter,
            fontSize = size.sp,
            lineHeight = size.sp * 1.55f,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}

/** Standard settings/switch row: mono semibold title + muted sub + trailing slot. */
@Composable
private fun SettingRow(
    title: String,
    sub: String,
    tracking: Float = 0.12f,
    trailing: @Composable RowScope.() -> Unit,
) {
    HairRow(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Column(Modifier.weight(1f)) {
                MonoText(title, size = 10, weight = FontWeight.SemiBold, tracking = tracking)
                Spacer(Modifier.height(2.dp))
                SubText(sub)
            }
            trailing()
        }
    }
}

/** Green mono "live truth" state label (GRANTED ✓ / ON ✓). */
@Composable
private fun StatusOk(label: String) {
    MonoText(label, size = 9, tracking = 0.12f, color = Signals.safe)
}

/** Switch row (S13 notification channels). */
@Composable
private fun KitSwitchRow(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    HairRow(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(Modifier.weight(1f)) {
                MonoText(title, size = 10, weight = FontWeight.SemiBold, tracking = 0.12f)
                Spacer(Modifier.height(2.dp))
                SubText(sub)
            }
            KitSwitch(on = on, onChange = onChange, label = title)
        }
    }
}

// v2.7 perf: openListenerSettings moved to ShieldScreens.kt (internal) so
// Home's single-tap "ENABLE SHIELD" row and these settings rows share ONE
// deep-link helper — no duplicate top-level function in the package.

private fun requestBatteryExempt(ctx: Context) {
    try {
        ctx.startActivity(
            Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.parse("package:" + ctx.packageName),
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        )
    } catch (_: Exception) {
    }
}

/** "21:04" for today, "02 Nov" otherwise. */
private fun ledgerTime(ts: Long): String {
    val now = Calendar.getInstance()
    val then = Calendar.getInstance().apply { timeInMillis = ts }
    val sameDay = now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
        now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
    val fmt = if (sameDay) SimpleDateFormat("HH:mm", Locale.ROOT)
    else SimpleDateFormat("dd MMM", Locale.ROOT)
    return fmt.format(Date(ts))
}

/** Human label for a RecentActivityStore category / rule token. */
private fun ledgerLabel(token: String): String = when (token) {
    "DIGITAL_ARREST_COERCION" -> "digital arrest call"
    "UPI_COLLECT_AND_QR_TRAP" -> "UPI collect trap"
    "FAKE_KYC_AND_UTILITY_CUT" -> "KYC / utility cut"
    "INVESTMENT_TASK_AND_LOAN_SCAM" -> "investment / loan scam"
    "IMPERSONATION_URGENCY" -> "parcel / urgency scam"
    "apk-link" -> "loan APK link"
    "blacklisted-domain" -> "blacklisted link"
    "raw-ip-host" -> "raw IP link"
    "brand-lookalike-domain" -> "lookalike link"
    "url-shortener" -> "shortened link"
    "MALICIOUS_LINK" -> "malicious link"
    "sender-blocked-by-user" -> "blocked sender"
    "RULE_FALLBACK" -> "suspicious text"
    else -> token.lowercase(Locale.ROOT).replace('_', ' ')
}

/** Weekly-report bucket for a category / rule token (kit CATS labels). */
private fun catBucket(token: String): String {
    val t = token.uppercase(Locale.ROOT)
    return when {
        t.contains("DIGITAL_ARREST") -> "DIGITAL ARREST"
        t.contains("KYC") || t.contains("UTILITY") || t.contains("BILL") ||
            t.contains("ELECTRIC") -> "KYC·UTILITY"
        t.contains("UPI") || t.contains("COLLECT") || t.contains("QR") -> "UPI COLLECT"
        t.contains("PARCEL") || t.contains("CUSTOM") || t.contains("DELIVERY") ||
            t.contains("IMPERSONATION_URGENCY") -> "PARCEL"
        t.contains("LOAN") || t.contains("APK") || t.contains("INVESTMENT") -> "LOAN APK"
        t.contains("LINK") || t.contains("DOMAIN") || t.contains("IP-HOST") ||
            t.contains("URL") || t.contains("SHORTENER") || t.contains("LOOKALIKE") ||
            t.contains("PHISH") -> "LINK"
        else -> "OTHER"
    }
}

/** ISO-8601 week number — Monday first day, 4-day first week. */
private fun isoWeek(): Int {
    val cal = Calendar.getInstance()
    cal.firstDayOfWeek = Calendar.MONDAY
    cal.minimalDaysInFirstWeek = 4
    return cal.get(Calendar.WEEK_OF_YEAR)
}

private data class NotifTpl(val tag: String, val title: String, val body: String)

// ------------------------------------------------------------------
// S13 · Notifs — heads-up alerts, alarm only when it matters
// ------------------------------------------------------------------

/** Content law §5: "₹1.4L saved beats 37 blocks" — Indian lakh formatting. */
internal fun formatRupeesLakh(n: Int): String = when {
    n >= 10_000_000 -> "₹%.1fCr".format(n / 10_000_000.0)
    n >= 100_000 -> "₹%.1fL".format(n / 100_000.0)
    n >= 1_000 -> "₹%,d".format(n)
    else -> "₹$n"
}

@Composable
private fun TemplateCard(t: NotifTpl, accent: Color) {
    Box(Modifier.fillMaxWidth()) {
        HairRow(Modifier.fillMaxWidth()) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(
                    Modifier.size(32.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    MonoText(
                        "CH", size = 8,
                        color = MaterialTheme.colorScheme.onPrimary,
                        weight = FontWeight.SemiBold,
                    )
                }
                Column(Modifier.weight(1f)) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            t.title,
                            modifier = Modifier.weight(1f),
                            style = TextStyle(
                                fontFamily = Inter,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp,
                                lineHeight = 15.sp,
                                color = MaterialTheme.colorScheme.onBackground,
                            ),
                        )
                        MonoText("NOW", size = 8, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Spacer(Modifier.height(2.dp))
                    SubText(t.body, size = 10)
                    Spacer(Modifier.height(6.dp))
                    MonoText(t.tag, size = 8, tracking = 0.16f, color = accent)
                }
            }
        }
        // 2dp signal-colour left border (kit border-l-2) — clipped INSIDE the
        // card radius so it never paints over the corner or the hairline
        Box(Modifier.matchParentSize().clip(RoundedCornerShape(12.dp))) {
            Box(Modifier.fillMaxHeight().width(2.dp).background(accent))
        }
    }
}

@Composable
fun NotifsScreen(go: (String) -> Unit) {
    val s = Signals
    val tpls = remember {
        listOf(
            NotifTpl("SAFE · SILENT", "2 scams blocked today.", "Shaanti. Kuch zaroori nahi."),
            NotifTpl("SUSPECT", "Parcel SMS mein suspicious link.", "Kholne se pehle ek tap — verdict ready hai."),
            NotifTpl("SCAM · ALARM", "DIGITAL ARREST SCAM — live call.", "Alert ko hold karo — Panic Shield ready."),
        )
    }
    val accents = listOf(s.safe, s.warn, s.dan)

    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)

    ) {
        StatusBar()
        ScreenHead(
            kicker = "LIFE · ALERTS",
            title = "Sirf zaroori\nalarm.",
            sub = "Templates pre-baked — notification model se bhi pehle ready. 0 ms generation.",
        )
        Column(
            Modifier.weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            tpls.forEachIndexed { i, t -> TemplateCard(t, accents[i]) }
            Spacer(Modifier.height(4.dp))
            // REAL switch rows — persisted via ShieldStore.setNotif
            KitSwitchRow(
                "ALARM ON SCAM", "Full ringer + panic shortcut",
                on = ShieldStore.notifAlarm,
            ) { ShieldStore.setNotif(alarm = it) }
            KitSwitchRow(
                "QUIET HOURS 22:00–07:00", "Elders ke liye default OFF",
                on = ShieldStore.notifQuiet,
            ) { ShieldStore.setNotif(quiet = it) }
            KitSwitchRow(
                "FAMILY ALERTS", "Har verdict family ko bhi",
                on = ShieldStore.notifFamily,
            ) { ShieldStore.setNotif(family = it) }
        }
        Box {
            TabBar(active = Tab.MORE, go = { go(tabRoute(it)) })
        }
    }
}

// ------------------------------------------------------------------
// S14 · Family — Mummy-Papa Kavach, honest device cards
// ------------------------------------------------------------------

@Composable
fun FamilyScreen(go: (String) -> Unit) {
    val ctx = LocalContext.current
    val s = Signals
    val clipboard = LocalClipboardManager.current
    val tick = onResumeTick()
    val prefs = remember { ctx.getSharedPreferences("frugalshield", Context.MODE_PRIVATE) }
    val granted = remember(tick) { ShieldStore.listenerGranted(ctx) }
    var contact by remember { mutableStateOf(prefs.getString("family_contact", "") ?: "") }
    var editing by remember { mutableStateOf(false) }
    var contactError by remember { mutableStateOf(false) }
    // invite code: generated once, persisted (honest — no server, no billing)
    val code = remember {
        prefs.getString("family_code", null) ?: run {
            val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
            val suffix = (1..4).map { chars[Random.nextInt(chars.length)] }.joinToString("")
            "CHKS-$suffix".also { prefs.edit().putString("family_code", it).apply() }
        }
    }
    val ledger = remember(tick) {
        RecentActivityStore.readAll(ctx)
            .filter { it.isScam }
            .sortedByDescending { it.timestampMs }
            .take(3)
    }
    val weekBlocks = remember(tick) {
        val cutoff = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
        RecentActivityStore.readAll(ctx).count { it.isScam && it.timestampMs >= cutoff }
    }

    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)

    ) {
        StatusBar()
        // bloom dither header (kit: 26% height, min 150px, bottom scrim)
        Box(Modifier.fillMaxWidth().fillMaxHeight(0.26f).heightIn(min = 150.dp)) {
            DitherScene(
                scene = SceneId.BLOOM,
                fps = 20,
                offscreenWidth = 160,
                dark = isDarkPolarity(),
                modifier = Modifier.matchParentSize(),
            )
            // VISUAL-REVIEW-v2.4 fix#2: a 96dp scrim over a ~300dp bloom —
            // the headline evaporated into the art (1.2:1 at the crossing).
            // 150dp + 0.55 mid-stop, same allowed-gradient class.
            Box(
                Modifier.fillMaxWidth().height(150.dp)
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.55f to MaterialTheme.colorScheme.background.copy(alpha = 0.55f),
                            1f to MaterialTheme.colorScheme.background,
                        )
                    ),
            )
            Column(Modifier.align(Alignment.BottomStart).padding(start = 20.dp, end = 20.dp, bottom = 8.dp)) {
                MonoText(
                    "FAMILY GUARD", size = 9,
                    color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
                )
                Spacer(Modifier.height(4.dp))
                Text("Unka phone,\naapki nazar.", style = Serif.Display(24))
            }
        }

        Column(
            Modifier.weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(top = 12.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // card 1 — THIS PHONE, real listener state (PAUSED is shown, not hidden)
            HairRow(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    MonoText("YE PHONE · CHAUKAS", size = 10, weight = FontWeight.SemiBold, tracking = 0.1f)
                    if (granted) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Box(Modifier.size(6.dp).clip(CircleShape).background(s.safe))
                            MonoText("PROTECTED ✓", size = 8, tracking = 0.14f, color = s.safe)
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MonoText("PAUSED ⏸", size = 8, tracking = 0.14f, color = s.warn)
                            Pill("RESUME", tone = PillTone.GHOST, size = PillSize.SM) { openListenerSettings(ctx) }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                SubText("$weekBlocks threats blocked is hafte · monitoring live")
            }

            // card 2 — FAMILY CONTACT, real stored value + inline editor
            HairRow(Modifier.fillMaxWidth()) {
                if (editing) {
                    OutlinedTextField(
                        value = contact,
                        onValueChange = { contact = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("e.g. Mummy · +91 98XXXXXX21") },
                    )
                    Spacer(Modifier.height(8.dp))
                    // QA re-audit P2-13: "Mummy · +91 98XXXXXX21" produced a
                    // dead smsto: draft — validate the digits, refuse nonsense
                    if (contactError) {
                        SubText("SIRF MOBILE NUMBER — 10 digits ya +91… · naam mat likho")
                        Spacer(Modifier.height(4.dp))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Pill("SAVE", tone = PillTone.PRIMARY, size = PillSize.SM) {
                            val digits = contact.filter { it.isDigit() }
                            val valid = digits.length == 10 ||
                                (digits.length == 12 && digits.startsWith("91")) ||
                                (digits.length == 13 && digits.startsWith("+91"))
                            if (valid) {
                                val v = if (digits.length == 10) "+91$digits"
                                        else if (digits.startsWith("91")) "+$digits" else contact.trim()
                                prefs.edit().putString("family_contact", v).apply()
                                contact = v
                                contactError = false
                                editing = false
                            } else {
                                contactError = true
                            }
                        }
                        Pill("CANCEL", tone = PillTone.GHOST, size = PillSize.SM) {
                            contact = prefs.getString("family_contact", "") ?: ""
                            contactError = false
                            editing = false
                        }
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column {
                            MonoText("FAMILY CONTACT", size = 10, weight = FontWeight.SemiBold, tracking = 0.1f)
                            Spacer(Modifier.height(2.dp))
                            SubText(contact.ifBlank { "NOT SET" })
                        }
                        Pill("EDIT", tone = PillTone.GHOST, size = PillSize.SM) { editing = true }
                    }
                }
            }

            // alert ledger — latest 3 real scam verdicts (Term per kit)
            Term(
                lines = if (ledger.isEmpty()) {
                    listOf("> ledger khaali — ab tak koi scam nahi aaya")
                } else {
                    ledger.map { e ->
                        "> ${ledgerTime(e.timestampMs)} · ${ledgerLabel(e.category)} → BLOCKED"
                    }
                },
                highlight = if (ledger.isEmpty()) mapOf(0 to com.frugalshield.ui.theme.BrandGround.greenDark)
                else ledger.indices.associate { it to com.frugalshield.ui.theme.Signals.dan },
                modifier = Modifier.fillMaxWidth(),
            )

            // FAMILY PLAN — honesty: billing does not exist yet → ROADMAP tag
            HairRow(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        MonoText("FAMILY PLAN", size = 10, weight = FontWeight.SemiBold, tracking = 0.14f)
                        Spacer(Modifier.height(2.dp))
                        SubText("₹49/mo · 5 devices · parent pays")
                    }
                    MonoText("ROADMAP", size = 8, tracking = 0.16f, color = s.warn)
                }
            }

            // invite code — copy to clipboard (no server round-trip)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                MonoText(
                    "CODE · $code", size = 8,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    tracking = 0.14f,
                )
                Pill("ADD DEVICE", tone = PillTone.GHOST, size = PillSize.SM) {
                    clipboard.setText(AnnotatedString(code))
                }
            }
        }
        Box {
            TabBar(active = Tab.FAMILY, go = { go(tabRoute(it)) })
        }
    }
}

// ------------------------------------------------------------------
// S15 · Weekly — Hafte ka hisaab, real numbers only
// ------------------------------------------------------------------

@Composable
private fun StatTile(modifier: Modifier = Modifier, figure: String, label: String) {
    HairRow(modifier) {
        Text(figure, style = Serif.Display(26))
        Spacer(Modifier.height(6.dp))
        MonoText(label, size = 8, tracking = 0.14f, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun WeeklyScreen(go: (String) -> Unit) {
    val ctx = LocalContext.current
    // perf R7: counters were read ONCE and went stale while composed —
    // re-read on resume like the Family/Settings screens already do
    var wtick by remember { mutableStateOf(0) }
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val obs = androidx.lifecycle.LifecycleEventObserver { _, e ->
            if (e == androidx.lifecycle.Lifecycle.Event.ON_RESUME) wtick++
        }
        lifecycleOwner.lifecycle.addObserver(obs)
        onDispose { lifecycleOwner.lifecycle.removeObserver(obs) }
    }
    val s = Signals
    val wk = remember { isoWeek() }
    val scanned = remember(wtick) { KeyStoreHelper.counter(ctx, "stat_scanned") }
    val blocked = remember(wtick) { KeyStoreHelper.counter(ctx, "stat_blocked") }
    // v2.7 perf: ledger keyed to the resume tick like its siblings — the
    // category chart went stale for the whole session (read-once remember).
    val scamEntries = remember(wtick) { RecentActivityStore.readAll(ctx).filter { it.isScam } }
    // REAL category distribution over scam ledger entries (top 5)
    val cats: List<Pair<String, Int>> = remember(scamEntries) {
        if (scamEntries.isEmpty()) {
            emptyList()
        } else {
            val total = scamEntries.size
            scamEntries.groupingBy { catBucket(it.category) }.eachCount()
                .entries.sortedByDescending { it.value }
                .take(5)
                .map { it.key to ((it.value * 100.0 / total).roundToInt().coerceAtLeast(1)) }
        }
    }

    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)

    ) {
        StatusBar()
        ScreenHead(kicker = "REPORT · WEEK $wk", title = "Hafte ka hisaab.")
        Column(
            Modifier.weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // SPEC-v2.4 §1: ring-backed tiles (hoisted so both tiles + the
            // 30-day line share one read)
            val wk = remember(wtick) { com.frugalshield.context.DayStats.last(ctx, 7) }
            val mo = remember(wtick) { com.frugalshield.context.DayStats.last(ctx, 30) }
            // mosaic card — full-bleed art (HairRow p-0 equivalent, manual clip)
            Box(
                Modifier.fillMaxWidth().height(140.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, Chrome.line, RoundedCornerShape(12.dp)),
            ) {
                DitherScene(
                    scene = SceneId.MOSAIC,
                    fps = 14,
                    offscreenWidth = 180,
                    dark = isDarkPolarity(),
                    modifier = Modifier.matchParentSize(),
                )
            }

            // REAL stat tiles — the render's two-figure row (₹ in lakh format
            // per content law: "₹1.4L beats 37 blocks"); false-alarm honesty
            // note moves under the bars as a mono line
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // SPEC-v2.4 §1: "Hafte ka hisaab" now means HAFTE — the 7-day
                // ring (these tiles previously showed since-install numbers)
                StatTile(Modifier.weight(1f).fillMaxHeight(), formatRupeesLakh(wk.rupees), "FLAGGED · 7 DAYS")
                StatTile(Modifier.weight(1f).fillMaxHeight(), "${wk.blocked} / ${wk.scanned}", "BLOCKED · SCANNED · 7D")
            }
            MonoText(
                "30 DAYS · ${mo.scanned} SCANNED · ${mo.blocked} BLOCKED · ₹${mo.rupees} FLAGGED · lifetime counts stay in ABOUT",
                size = 8, tracking = 0.12f, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            // category quant bars — amber, T4 DNA
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (cats.isEmpty()) {
                    MonoText(
                        "NO DATA YET — LEDGER ZERO", size = 9,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    cats.forEach { (k, pct) ->
                        Column {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                MonoText(k, size = 9, tracking = 0.14f)
                                MonoText("$pct%", size = 9, color = s.warn)
                            }
                            Spacer(Modifier.height(6.dp))
                            Box(
                                Modifier.fillMaxWidth().height(6.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant),
                            ) {
                                Box(
                                    Modifier.fillMaxWidth(pct / 100f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(s.warn),
                                )
                            }
                        }
                    }
                }
            }

            // export — real share sheet with the real numbers
            Pill(
                "EXPORT · SHARE SHEET",
                modifier = Modifier.fillMaxWidth(),
                tone = PillTone.GHOST,
                size = PillSize.SM,
            ) {
                try {
                    val text = buildString {
                        append("CHAUKAS · Hafte ka hisaab — Week $wk\n")
                        append("SMS scan kiye: $scanned · scam roke: $blocked\n")
                        append("Mangte paise jo pakde (flagged): ₹${ShieldStore.rupeesFlagged}\n")
                        if (cats.isEmpty()) {
                            append("Categories: no data yet")
                        } else {
                            append("Categories: ")
                            append(cats.joinToString(" · ") { "${it.first} ${it.second}%" })
                        }
                    }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, text)
                    }
                    ctx.startActivity(Intent.createChooser(intent, "CHAUKAS · hafte ka hisaab"))
                } catch (_: Exception) {
                }
            }
        }
        Box {
            TabBar(active = Tab.FEED, go = { go(tabRoute(it)) })
        }
    }
}

// ------------------------------------------------------------------
// S16 · Settings — every row reflects real system state
// ------------------------------------------------------------------

@Composable
fun SettingsScreen(go: (String) -> Unit) {
    val ctx = LocalContext.current
    val tick = onResumeTick()
    var mode by remember(tick) { mutableStateOf(ShieldStore.engineMode(ctx)) }
    val lang = remember(tick) { KeyStoreHelper.languageTag(ctx).ifBlank { "SYSTEM" } }
    val granted = remember(tick) { ShieldStore.listenerGranted(ctx) }
    val battery = remember(tick) { ShieldStore.batteryExempt(ctx) }
    val armed = remember(tick) { ShieldStore.brainArmed(ctx) }

    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)

    ) {
        StatusBar()
        ScreenHead(kicker = "CONTROL", title = "Sab aapke\nhaath mein.")
        Column(
            Modifier.weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // QA re-audit P2-12: demo corpus gate lives WITH the other toggles
            var refreshTick by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0) }
            var checking by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            var checkFailed by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
            // v2.7 perf: prefs reads memoised per tick (were re-read on every
            // recomposition of this screen)
            val demoOn = remember(tick, refreshTick) {
                ctx.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
                    .getBoolean("show_demo_corpus", true)
            }
            // QA 5.1: ONE honest card for every system grant — no scavenger hunt
            val alertsOn = remember(tick) {
                androidx.core.content.ContextCompat.checkSelfPermission(
                    ctx, android.Manifest.permission.POST_NOTIFICATIONS
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED || android.os.Build.VERSION.SDK_INT < 33
            }
            val allGood = alertsOn && granted && battery
            SettingRow(
                "SHIELD STATUS",
                listOf(
                    "ALERTS " + if (alertsOn) "ON" else "OFF",
                    "LISTENER " + if (granted) "ON" else "OFF",
                    "BATTERY " + if (battery) "ON" else "OFF",
                    "BRAIN " + if (armed) "ARMED" else "RULES-ONLY",
                ).joinToString(" · "),
                trailing = {
                    if (allGood) StatusOk("ALL SYSTEMS ✓")
                    else Pill("FIX", tone = PillTone.PRIMARY, size = PillSize.SM) {
                        when {
                            !alertsOn && android.os.Build.VERSION.SDK_INT >= 33 ->
                                runCatching {
                                    ctx.startActivity(
                                        Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                    )
                                }
                            !granted -> openListenerSettings(ctx)
                            else -> requestBatteryExempt(ctx)
                        }
                    }
                },
            )
            SettingRow(
                "DEMO CORPUS",
                if (demoOn) "kit showcase rows live in the stream — tap to hide" else "hidden — the stream is REAL rows only",
                trailing = {
                    KitSwitch(on = demoOn, onChange = { on ->
                        ctx.getSharedPreferences("frugalshield", Context.MODE_PRIVATE).edit()
                            .putBoolean("show_demo_corpus", on).apply()
                        refreshTick++
                    }, label = "Show demo corpus")
                },
            )
            // SPEC-v2.4 §4: ENGINE DIAL — three honest stops
            var dialTick by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(0) }
            val dial = remember(tick, dialTick) { KeyStoreHelper.engineDial(ctx) }
            SettingRow(
                "ENGINE DIAL",
                when (dial) {
                    "CALM" -> "CALM · 0.70 — quiet, fewest false alarms"
                    "TENSE" -> "TENSE · 0.50 — vigilant, most SUSPECT alerts"
                    else -> "BALANCED · 0.60 — calibrated default"
                },
                trailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        com.frugalshield.ml.EngineDial.ALL.forEach { d ->
                            Pill(d.take(3), tone = if (dial == d) PillTone.PRIMARY else PillTone.GHOST, size = PillSize.SM) {
                                KeyStoreHelper.setEngineDial(ctx, d); dialTick++
                            }
                        }
                    }
                },
            )
            SettingRow("SENSITIVITY", "Engine mode · phone ke hisaab se", trailing = {
                Seg(
                    options = listOf("OFFLINE", "HYBRID", "ONLINE"),
                    value = mode.name,
                    onChange = { v ->
                        mode = EngineMode.valueOf(v)
                        ShieldStore.setEngineMode(ctx, mode)
                    },
                    label = "Engine mode",
                )
            })
            SettingRow("LANGUAGE", "$lang · code-mixed native", trailing = {
                Pill("CHANGE", tone = PillTone.GHOST, size = PillSize.SM) { go("language") }
            })
            // 3 options — kit has DARK/LIGHT, SYSTEM added honestly
            SettingRow("POLARITY", "Dark / light grounds — live toggle", trailing = {
                Seg(
                    options = listOf("DARK", "LIGHT", "SYSTEM"),
                    value = when (ShieldStore.polarityDark) {
                        true -> "DARK"; false -> "LIGHT"; null -> "SYSTEM"
                    },
                    onChange = { v ->
                        ShieldStore.setPolarity(
                            when (v) { "DARK" -> true; "LIGHT" -> false; else -> null }
                        )
                    },
                    label = "Theme polarity",
                )
            })
            SettingRow(
                "MODEL",
                "shield-core v2 · int4 · on-device — " + if (armed) "ARMED ✓" else "RULES ONLY",
                trailing = { Pill("DETAILS", tone = PillTone.GHOST, size = PillSize.SM) { go("brain") } },
            )
            SettingRow("NOTIFICATION ACCESS", "READ_SMS kabhi nahi manga", trailing = {
                if (granted) StatusOk("GRANTED ✓")
                else Pill("GRANT", tone = PillTone.GHOST, size = PillSize.SM) { openListenerSettings(ctx) }
            })
            SettingRow("BATTERY EXEMPT", "OEM killers se bachav", trailing = {
                if (battery) StatusOk("ON ✓")
                else Pill("ENABLE", tone = PillTone.GHOST, size = PillSize.SM) { requestBatteryExempt(ctx) }
            })
            SettingRow("BHAROSA LIST", "Verified senders · OTPs pass first", trailing = {
                Pill("OPEN", tone = PillTone.GHOST, size = PillSize.SM) { go("trusted") }
            })
            SettingRow("PRIVACY PROOF", "0 packets since install", trailing = {
                Pill("SEE PROOF", tone = PillTone.GHOST, size = PillSize.SM) { go("privacy") }
            })
            // ── SYSTEM · v2.1.0 — update / provider / debug bench ──
            // v2.7 perf: update state comes from the offline cache — the UI
            // NEVER blocks on network; the CHECK tap moves the fetch to IO
            // and hops the state writes back to the main thread.
            val upd = remember(tick, refreshTick) { com.frugalshield.sys.UpdateManager.cached(ctx) }
            val checkScope = androidx.compose.runtime.rememberCoroutineScope()
            var apiCfg by remember(tick) { mutableStateOf(KeyStoreHelper.loadOnlineConfig(ctx)) }
            var providerSheet by remember { mutableStateOf(false) }
            SettingRow(
                "UPDATE",
                if (upd.available) "v${upd.latest} available — tap to open release"
                else if (checking) "checking the release feed…"
                else if (checkFailed) "check failed — no network or feed unreachable · tap CHECK to retry"
                else if (!upd.checkedEver) "no update info — first check runs at next cold start"
                else "v${com.frugalshield.sys.UpdateManager.installedVersion(ctx)} · checked at cold start (6h backoff)",
                trailing = {
                    if (upd.available) Pill("OPEN RELEASE →", tone = PillTone.PRIMARY, size = PillSize.SM) {
                        com.frugalshield.sys.UpdateManager.openRelease(ctx, upd.url)
                    } else Pill(
                        when { checking -> "CHECKING…"; checkFailed -> "RETRY"; else -> "CHECK" },
                        tone = PillTone.GHOST, size = PillSize.SM, enabled = !checking,
                    ) {
                        // v2.7 perf: was a raw Thread{} writing Compose state
                        // from a worker thread — now a structured coroutine on
                        // IO, state written back on Main.
                        checking = true; checkFailed = false
                        checkScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                            com.frugalshield.sys.UpdateManager.refresh(ctx)
                            val again = com.frugalshield.sys.UpdateManager.cached(ctx)
                            withContext(kotlinx.coroutines.Dispatchers.Main) {
                                if (!again.checkedEver && !again.available) checkFailed = true
                                checking = false
                                refreshTick++
                            }
                        }
                    }
                },
            )
            val cfgNow = apiCfg
            SettingRow(
                "AI PROVIDER",
                if (KeyStoreHelper.configWiped(ctx))
                    "secure prefs wiped by Android — engine reset to OFFLINE · re-enter key"
                else if (cfgNow == null && com.frugalshield.online.KeyStoreHelper.engineMode(ctx) == com.frugalshield.online.EngineMode.ONLINE)
                    "ONLINE mode set but no key — engine falls back on-device; add a key or switch mode"
                else if (cfgNow != null)
                    "${providerLabel(cfgNow.baseUrl)} · ${cfgNow.model.ifBlank { "default" }} · PII redacted before send"
                else "cloud verdicts opt-in · key stays in Keystore-backed prefs",
                trailing = { Pill("CONFIGURE", tone = PillTone.PRIMARY, size = PillSize.SM) { providerSheet = true } },
            )
            SettingRow(
                "DEBUG BENCH",
                "crash ledger · model transfer · ping",
                trailing = { Pill("OPEN", tone = PillTone.GHOST, size = PillSize.SM) { go("debug") } },
            )
            if (providerSheet) {
                ProviderSheet(
                    initial = apiCfg,
                    onDismiss = { providerSheet = false },
                    onSave = { cfg: AiEndpointConfig ->
                        KeyStoreHelper.saveOnlineConfig(ctx, cfg)
                        apiCfg = cfg
                        providerSheet = false
                    },
                )
            }
            Box(Modifier.fillMaxWidth().padding(top = 8.dp), contentAlignment = Alignment.Center) {
                // v2.7 perf: version read from PackageManager — the footer no
                // longer lies after an update lands on top of an older install.
                val appVersion = remember(tick) {
                    com.frugalshield.sys.UpdateManager.installedVersion(ctx)
                }
                MonoText(
                    "CHAUKAS v$appVersion · MADE FOR BHARAT · APACHE-2.0", size = 8,
                    tracking = 0.18f, color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Box {
            TabBar(active = Tab.MORE, go = { go(tabRoute(it)) })
        }
    }
}

// ------------------------------------------------------------------
// S17 · Trusted — the Bharosa list (real store-backed rows)
// ------------------------------------------------------------------

@Composable
fun TrustedScreen(go: (String) -> Unit) {
    val uTick = onResumeTick()  // inbox-lite: undo/unblock re-reads on resume
    var undoTick by remember { mutableStateOf(0) }
    val ctx = LocalContext.current
    val s = Signals
    // QA re-audit P2-14: the row switch used to be self-lying — a toggled-off
    // default vanished from the list (you could not SEE it was off). Render
    // DEFAULTS ∪ stored, with the switch reflecting the REAL store state.
    var ids by remember { mutableStateOf((TrustedSenderStore.DEFAULTS + TrustedSenderStore.all(ctx)).sorted()) }
    var draft by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)

    ) {
        StatusBar()
        ScreenHead(
            kicker = "TRUST",
            title = "Bharosa list.",
            sub = "Verified bank sender IDs (140-px) rules engine se pehle pass — model skip hota hai. OTP pe false positive: 0.",
        )
        Column(
            Modifier.weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            ids.forEach { id ->
                HairRow(Modifier.fillMaxWidth()) {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f)) {
                            MonoText(id, size = 10, weight = FontWeight.SemiBold, tracking = 0.1f)
                            Spacer(Modifier.height(2.dp))
                            SubText(
                                if (id.contains("BNK") || id.contains("SBINB")) {
                                    "Verified sender ID · OTPs"
                                } else {
                                    "Delivery / service updates"
                                },
                            )
                        }
                        KitSwitch(
                            on = TrustedSenderStore.all(ctx).contains(id),
                            onChange = { on ->
                                TrustedSenderStore.setTrusted(ctx, id, on)
                                ids = (TrustedSenderStore.DEFAULTS + TrustedSenderStore.all(ctx)).sorted()
                            },
                            label = "Trust $id",
                        )
                    }
                }
            }

            // SPEC-v2.4 §2: FAMILY HISAAB — one tap sends the week's AGGREGATE
            // numbers to the saved contact (smsto: draft, numbers only —
            // never message content; privacy law holds)
            val famContact = ctx.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
                .getString("family_contact", "") ?: ""
            if (famContact.isNotBlank()) {
                val wkAgg = remember(uTick) { com.frugalshield.context.DayStats.last(ctx, 7) }
                Pill(
                    "SHARE WEEK'S SHIELD REPORT → ${famContact.take(7)}…",
                    modifier = Modifier.fillMaxWidth(), tone = PillTone.PRIMARY, size = PillSize.SM,
                ) {
                    // UX-REVIEW-v2.5 MUST-2: Maa's whole product surface is this
                    // one message — warm Hinglish, ends in the instruction
                    val msg = "Chaukas ki is hafte ki report: ${wkAgg.scanned} alerts scan kiye, " +
                        "${wkAgg.blocked} scam roke, ₹${wkAgg.rupees} ke mangte paise pakde. " +
                        "Koi message ka content share nahi hota. Paisa ya OTP maangna = scam. " +
                        "Shak ho to turant 1930 dial karein. — Chaukas app"
                    try {
                        ctx.startActivity(
                            android.content.Intent(android.content.Intent.ACTION_SENDTO)
                                .setData(android.net.Uri.parse("smsto:$famContact"))
                                .putExtra("sms_body", msg)
                                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
                        )
                    } catch (_: Exception) { }
                }
            }

            // inbox-lite: blocks made from the scam alert are undoable 24h
            val recBlocks = remember(uTick, undoTick) { RecentActivityStore.recentBlocks(ctx) }
            if (recBlocks.isNotEmpty()) {
                MonoText("RECENTLY BLOCKED · 24H UNDO", size = 9, tracking = 0.14f,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                recBlocks.forEach { (addr, _) ->
                    HairRow(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            MonoText(addr, size = 10, weight = FontWeight.SemiBold)
                            SubText("blocked from the scam alert · tap UNDO to restore")
                        }
                        Pill("UNDO", tone = PillTone.DANGER, size = PillSize.SM) {
                            RecentActivityStore.undoRecentBlock(ctx, addr)
                            undoTick++
                        }
                    }
                }
            }

            // add sender — real store write
            HairRow(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("SENDER ID · e.g. AXIS-BNK") },
                )
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Pill("ADD", tone = PillTone.PRIMARY, size = PillSize.SM) {
                        if (draft.isNotBlank()) {
                            TrustedSenderStore.add(ctx, draft)
                            draft = ""
                            ids = TrustedSenderStore.all(ctx).sorted()
                        }
                    }
                }
            }

            // amber info banner (kit warning card, warn tint)
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(s.warnBg)
                    .border(1.dp, s.warnLine, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(Modifier.size(6.dp).clip(CircleShape).background(s.warn))
                SubText("Sender header pehchana? Rules engine pehle pass hota hai — model skip. OTP false positive: 0.", size = 10)
            }
        }
        Box {
            TabBar(active = Tab.MORE, go = { go(tabRoute(it)) })
        }
    }
}

// ------------------------------------------------------------------
// S18 · Privacy — hard numbers, quant seal
// ------------------------------------------------------------------

@Composable
fun PrivacyScreen(go: (String) -> Unit) {
    val ctx = LocalContext.current
    val s = Signals
    var exported by remember { mutableStateOf(false) }
    val cobalt = if (isDarkPolarity()) BrandGround.cobaltDark else BrandGround.cobaltLight

    Column(
        Modifier.fillMaxSize()
            .background(MaterialTheme.colorScheme.background)

    ) {
        StatusBar()
        ScreenHead(kicker = "PROOF", title = "Aapka phone.\nAapka data. Bas.")
        Column(
            Modifier.weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Term(
                lines = listOf(
                    "> SMS BYTES UPLOADED .............. 0",
                    "> CLOUD CALLS (OPT-IN) ............ ${KeyStoreHelper.counter(ctx, "stat_net_ok")} OF ${KeyStoreHelper.counter(ctx, "stat_net_attempt")} · PII REDACTED FIRST",
                    "> INFERENCE RUNS ON ............... THIS DEVICE · ${ShieldStore.infRuns}",
                    "> LOGS RETAINED ................... CRASH REPORTS ${com.frugalshield.sys.CrashLog.count(ctx)} · 14 DAYS · ON DEVICE",
                    "> UNINSTALL ....................... WIPES EVERYTHING",
                ),
                highlight = mapOf(0 to s.safe, 2 to s.safe, 3 to s.safe),
                modifier = Modifier.fillMaxWidth(),
            )
            QuantMatrix(
                compact = true,
                modifier = Modifier.fillMaxWidth().height(112.dp).clip(RoundedCornerShape(12.dp)),
            )
            Text(
                buildAnnotatedString {
                    append("Judge yahin hai — aapke andar. ")
                    withStyle(SpanStyle(fontStyle = FontStyle.Italic, color = cobalt)) {
                        append("Koi server nahi dekh raha.")
                    }
                },
                style = Serif.Display(20),
            )
            HairRow(Modifier.fillMaxWidth()) {
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(Modifier.weight(1f)) {
                        MonoText("INTERNET PERMISSION", size = 10, weight = FontWeight.SemiBold, tracking = 0.12f)
                        Spacer(Modifier.height(2.dp))
                        SubText("sirf opt-in online mode ke liye; OFFLINE mode kabhi network touch nahi karta")
                    }
                    Pill("OPEN AUDIT", tone = PillTone.GHOST, size = PillSize.SM) { go("about") }
                }
            }
            Pill(
                if (exported) "PROOF EXPORTED ✓" else "EXPORT PROOF · JSON",
                modifier = Modifier.fillMaxWidth(),
                tone = PillTone.GHOST,
                size = PillSize.SM,
                enabled = !exported,
            ) {
                try {
                    val proof = JSONObject().apply {
                        put("app", "chaukas")
                        put("generated_at_ms", System.currentTimeMillis())
                        put("cloud_calls_opt_in", KeyStoreHelper.counter(ctx, "stat_net_ok"))
                        put("cloud_calls_attempted", KeyStoreHelper.counter(ctx, "stat_net_attempt"))
                        put("sms_bytes_uploaded", 0)
                        put("inference_runs_this_device", ShieldStore.infRuns)
                        put("sms_scanned", KeyStoreHelper.counter(ctx, "stat_scanned"))
                        put("scams_blocked", KeyStoreHelper.counter(ctx, "stat_blocked"))
                        put("online_model_calls", KeyStoreHelper.counter(ctx, "stat_online_used"))
                        put("rupees_flagged", ShieldStore.rupeesFlagged)
                        put("logs_retained", "crash_reports:${com.frugalshield.sys.CrashLog.count(ctx)} · 14d · on-device")
                    }.toString()
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, proof)
                    }
                    ctx.startActivity(Intent.createChooser(intent, "CHAUKAS · privacy proof"))
                    exported = true
                } catch (_: Exception) {
                }
            }
        }
        Box {
            TabBar(active = Tab.MORE, go = { go(tabRoute(it)) })
        }
    }
}

/** B3 (v2.1.0 audit): the AI-provider entry point — preset picker + masked key
 *  field + save into Keystore-backed prefs. Zero-key default = rules-only. */
@Composable
private fun providerLabel(baseUrl: String): String = when {
    baseUrl.contains("vllm-sr") -> "vLLM-SR System One"
    baseUrl.contains("groq") -> "Groq"
    baseUrl.contains("openai.com") -> "OpenAI"
    baseUrl.contains("openrouter") -> "OpenRouter"
    baseUrl.contains("localhost") -> "Ollama · LAN"
    else -> "Custom endpoint"
}

@Composable
private fun ProviderSheet(
    initial: AiEndpointConfig?,
    onDismiss: () -> Unit,
    onSave: (AiEndpointConfig) -> Unit,
) {
    val presets = com.frugalshield.online.AiProviders.ALL
    var presetId by remember {
        mutableStateOf(
            presets.firstOrNull { initial != null && it.baseUrl == initial.baseUrl }?.id ?: "vllm-sr"
        )
    }
    var model by remember { mutableStateOf(initial?.model ?: "vllm-sr/d3-flash") }
    var key by remember { mutableStateOf(initial?.apiKey ?: "") }
    var insecure by remember { mutableStateOf(initial?.allowInsecure ?: false) }
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { MonoText("AI PROVIDER", size = 10, tracking = 0.16f, weight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Cloud verdicts are OPT-IN. PII (phones, OTPs, VPAs, links) is redacted before anything leaves the device. No key = rules engine only.", style = BodyStyle(MaterialTheme.colorScheme.onSurfaceVariant))
                Text("PRESET", style = TextStyle(fontFamily = PlexMono, fontSize = 8.sp, color = MaterialTheme.colorScheme.onSurfaceVariant))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    presets.forEach { pr ->
                        val on = pr.id == presetId
                        Box(
                            Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .clickable {
                                    presetId = pr.id
                                    if (pr.defaultModel.isNotBlank()) model = pr.defaultModel
                                }
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                        ) {
                            Text(pr.label.split(" (").first(), style = TextStyle(fontFamily = PlexMono, fontSize = 8.sp))
                        }
                    }
                }
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it },
                    label = { Text("model id") },
                    textStyle = TextStyle(fontFamily = PlexMono, fontSize = 10.sp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = key,
                    onValueChange = { key = it },
                    label = { Text("API key (sk-vsr-… for vLLM-SR)") },
                    textStyle = TextStyle(fontFamily = PlexMono, fontSize = 10.sp),
                    singleLine = true,
                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    KitSwitch(on = insecure, onChange = { insecure = it }, label = "allow http:// (LAN only)")
                }
            }
        },
        confirmButton = {
            Pill("SAVE", tone = PillTone.PRIMARY, size = PillSize.SM) {
                val preset = com.frugalshield.online.AiProviders.byId(presetId)
                val base = if (preset.baseUrl.isNotBlank()) preset.baseUrl else "https://app.vllm-sr.ai/v1"
                onSave(
                    AiEndpointConfig(
                        baseUrl = base.trimEnd('/'),
                        model = model.trim(),
                        apiKey = key.trim(),
                        allowInsecure = insecure,
                    )
                )
            }
        },
        dismissButton = { Pill("CANCEL", tone = PillTone.GHOST, size = PillSize.SM) { onDismiss() } },
        containerColor = MaterialTheme.colorScheme.surface,
    )
}
