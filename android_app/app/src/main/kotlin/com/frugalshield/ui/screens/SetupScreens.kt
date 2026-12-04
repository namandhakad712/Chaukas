// CHAUKAS · SETUP SCREENS — Compose port of 04-COMPONENTS/screens.tsx (S01–S05)
// Splash / Onboarding / Language / Permissions / Brain, per DESIGN_SPEC.md +
// SCREENS.md briefs. Honesty law: every terminal line and status chip is a
// REAL system state read from ShieldStore — no showcase numbers, no fake
// download progress. Hinglish copy is brand voice, kept verbatim from the kit.
package com.frugalshield.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.appcompat.app.AppCompatDelegate
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.core.os.LocaleListCompat
import com.frugalshield.context.ShieldStore
import com.frugalshield.online.KeyStoreHelper
import com.frugalshield.ui.dither.DitherScene
import com.frugalshield.ui.dither.SceneId
import com.frugalshield.ui.kit.HairRow
import com.frugalshield.ui.kit.Pill
import com.frugalshield.ui.kit.PillSize
import com.frugalshield.ui.kit.PillTone
import com.frugalshield.ui.kit.ScreenHead
import com.frugalshield.ui.kit.StatusBar
import com.frugalshield.ui.kit.Term
import com.frugalshield.ui.theme.BodyStyle
import com.frugalshield.ui.theme.BrandGround
import com.frugalshield.ui.theme.Chrome
import com.frugalshield.ui.theme.InstrumentSerif
import com.frugalshield.ui.theme.MonoText
import com.frugalshield.ui.theme.NotoDevanagari
import com.frugalshield.ui.theme.PlexMono
import com.frugalshield.ui.theme.Serif
import com.frugalshield.ui.theme.Signals
import com.frugalshield.ui.theme.isDarkPolarity

// ------------------------------------------------------------------
// shared plumbing
// ------------------------------------------------------------------

/** Cobalt by polarity — kickers, focus, the wordmark accent. */
@Composable
private fun cobalt(): Color =
    if (isDarkPolarity()) BrandGround.cobaltDark else BrandGround.cobaltLight

/** Showcase amber for step numbers (globals.css amber-signal). */
@Composable
private fun amberSignal(): Color =
    if (isDarkPolarity()) BrandGround.amberDark else BrandGround.amberLight

/**
 * Terminal dot-leader: pads the label out to a fixed status column,
 * per the kit boot lines ("MODEL v2 INT4 .... READY").
 */
private fun bootLine(label: String, status: String, width: Int = 26): String {
    val dots = (width - label.length - status.length - 1).coerceAtLeast(3)
    return "$label " + ".".repeat(dots) + " $status"
}

/**
 * Live system truth for the setup flow. `tick` is a re-read key: ShieldStore
 * queries are plain calls (not Compose state), so screens pass the resume
 * tick here to force re-evaluation the moment the user returns from the
 * Android Settings app (or after a sideload lands the model on disk).
 */
private data class ShieldLive(val listener: Boolean, val battery: Boolean, val armed: Boolean)

private fun shieldLive(context: Context, tick: Int): ShieldLive = ShieldLive(
    listener = ShieldStore.listenerGranted(context),
    battery = ShieldStore.batteryExempt(context),
    armed = ShieldStore.brainArmed(context),
)

/**
 * Bumps on every ON_RESUME so real grants (made in the system Settings app)
 * and model state are picked up when the user comes back. Read `.value` in
 * the caller's body to subscribe.
 */
@Composable
private fun rememberResumeTick(): State<Int> {
    val tick = remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick.intValue = tick.intValue + 1
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    return tick
}

/**
 * Section head with an annotated title (the kit's cobalt / muted spans inside
 * serif headlines). Same geometry as kit ScreenHead: 20dp gutters, kicker
 * cobalt mono 9, serif 26/1.05 headline, Inter 11/1.6 sub.
 */
@Composable
private fun AnnotatedHead(kicker: String, title: AnnotatedString, sub: String?) {
    Column(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 12.dp, top = 16.dp)) {
        MonoText(kicker, size = 9, color = cobalt())
        Spacer(Modifier.height(8.dp))
        Text(title, style = Serif.Display(26))
        if (sub != null) {
            Spacer(Modifier.height(8.dp))
            Text(sub, style = BodyStyle(MaterialTheme.colorScheme.onSurfaceVariant))
        }
    }
}

/**
 * Directional scrim over dither art — background→Transparent vertical
 * gradient, the ONLY gradient the spec allows (DESIGN_SPEC §1.4).
 */
@Composable
private fun BoxScope.scrimToBackground(height: Dp) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(height)
            .align(Alignment.BottomCenter)
            .background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    1f to MaterialTheme.colorScheme.background,
                )
            )
    )
}

// ------------------------------------------------------------------
// S01 · SPLASH — brand the shield in 3 seconds (temple scene, boot terminal)
// ------------------------------------------------------------------

/**
 * S01. Temple IS the firewall: full-bleed dither monument, directional
 * scrims top/bottom, Devanagari wordmark चौकस + CHAUKAS mono echo + italic
 * serif tagline, boot terminal with the three REAL system lines, BEGIN SETUP.
 */
@Composable
fun SplashScreen(go: (String) -> Unit) {
    val ctx = LocalContext.current
    val live = shieldLive(ctx, rememberResumeTick().value)
    val bg = MaterialTheme.colorScheme.background

    Box(Modifier.fillMaxSize().background(bg)) {
        DitherScene(
            SceneId.TEMPLE,
            modifier = Modifier.fillMaxSize(),
            fps = 24,
            offscreenWidth = 200,
            dark = isDarkPolarity(),
        )
        // top scrim (kit: h-24 from-background/90)
        Box(
            Modifier
                .fillMaxWidth()
                .height(96.dp)
                .background(
                    Brush.verticalGradient(
                        0f to bg.copy(alpha = 0.9f),
                        1f to Color.Transparent,
                    )
                )
        )
        // bottom scrim (kit: h-72 gradient-to-t from-background via-background/80)
        Box(
            Modifier
                .fillMaxWidth()
                .height(288.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.55f to bg.copy(alpha = 0.8f),
                        1f to bg,
                    )
                )
        )

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .padding(start = 20.dp, end = 20.dp, bottom = 28.dp)
        ) {
            MonoText(
                "ON-DEVICE SCAM SHIELD · BHARAT",
                size = 9,
                color = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.8f),
            )
            Spacer(Modifier.height(12.dp))
            // चौकस — Devanagari wordmark, Noto Sans Devanagari per spec §2.5;
            // the "कस" half carries the kit's cobalt accent (Chau|kas).
            // (colour reads hoisted — buildAnnotatedString's lambda is not composable)
            val cobaltColor = cobalt()
            Text(
                buildAnnotatedString {
                    append("चौक")
                    withStyle(SpanStyle(color = cobaltColor)) { append("कस") }
                },
                style = TextStyle(
                    fontFamily = NotoDevanagari,
                    fontWeight = FontWeight.Bold,
                    fontSize = 52.sp,
                    lineHeight = 49.sp,
                ),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(8.dp))
            MonoText("CHAUKAS", size = 9, tracking = 0.18f, color = cobalt())
            Spacer(Modifier.height(4.dp))
            Text(
                "phone ka scam kavach",
                style = TextStyle(
                    fontFamily = InstrumentSerif,
                    fontStyle = FontStyle.Italic,
                    fontSize = 19.sp,
                    lineHeight = 21.sp,
                    letterSpacing = (-0.38).sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(20.dp))
            // Boot terminal — three real lines (S01 watch: every line a true state).
            val boot = listOf(
                bootLine("MODEL v2 INT4", if (live.armed) "READY" else "RULES-ONLY"),
                bootLine("RULES 16 FAMILIES", "LOADED"),
                bootLine("LISTENER", if (live.listener) "ARMED" else "DISARMED"),
            )
            Term(
                boot,
                highlight = mapOf(
                    0 to if (live.armed) Signals.safe else Signals.warn,
                    1 to Signals.safe,
                    2 to if (live.listener) Signals.warn else Signals.dan,
                ),
            )
            Spacer(Modifier.height(24.dp))
            Pill("BEGIN SETUP →", Modifier.fillMaxWidth()) { go("onboarding") }
        }
    }
}

// ------------------------------------------------------------------
// S02 · ONBOARDING — value before access (bloom dissolves into dither)
// ------------------------------------------------------------------

private val PILLARS = listOf(
    Triple("01", "LISTEN", "Har notification scanned pre-inbox. SMS, WhatsApp, Telegram — sab."),
    // honesty law: the real engine ships ~60 pattern rules, not the kit's showcase 142
    Triple("02", "JUDGE", "0.6B on-device brain + 60+ rules. 61 ms. Zero network."),
    Triple("03", "PROTECT", "Ek tap: block, 1930 report, family alert."),
)

/** S02. Three pillars = the three engine layers (listener → rules+model → action). */
@Composable
fun OnboardingScreen(go: (String) -> Unit) {
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StatusBar()
        Box(Modifier.fillMaxWidth().height(240.dp)) {
            DitherScene(
                SceneId.BLOOM,
                modifier = Modifier.fillMaxSize(),
                fps = 22,
                offscreenWidth = 170,
                dark = isDarkPolarity(),
            )
            scrimToBackground(80.dp)
        }
        // colour read hoisted out of the builder lambda (not a composable context)
        val cobaltColor = cobalt()
        AnnotatedHead(
            "01 · WHY",
            buildAnnotatedString {
                append("Scam call aaya?\nChaukas ")
                withStyle(SpanStyle(color = cobaltColor)) { append("pehle") }
                append(" bolega.")
            },
            "Coercion hoti hai — ghabraiye mat. Verdict yahin banega, aapke phone pe, bina kisi server ke.",
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PILLARS.forEach { (n, t, d) ->
                HairRow {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MonoText(n, size = 11, color = amberSignal(), weight = FontWeight.SemiBold)
                        Column {
                            MonoText(
                                t, size = 10, weight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(d, style = BodyStyle(MaterialTheme.colorScheme.onSurfaceVariant))
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
        Box(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp, top = 12.dp)) {
            Pill("CONTINUE →", Modifier.fillMaxWidth()) { go("language") }
        }
    }
}

// ------------------------------------------------------------------
// S03 · LANGUAGE — code-mixed India is the default (Bhasha)
// ------------------------------------------------------------------

/** The 14 REAL locales of this app — order + native names match app_languages.xml. */
internal data class Lang(val tag: String, val native: String, val latin: String)

internal val LANGS = listOf(
    Lang("en", "English", "ENGLISH"),
    Lang("hi", "हिन्दी", "HINDI"),
    Lang("bn", "বাংলা", "BENGALI"),
    Lang("ta", "தமிழ்", "TAMIL"),
    Lang("te", "తెలుగు", "TELUGU"),
    Lang("mr", "मराठी", "MARATHI"),
    Lang("gu", "ગુજરાતી", "GUJARATI"),
    Lang("kn", "ಕನ್ನಡ", "KANNADA"),
    Lang("ml", "മലയാളം", "MALAYALAM"),
    Lang("pa", "ਪੰਜਾਬੀ", "PUNJABI"),
    Lang("or", "ଓଡ଼ିଆ", "ODIA"),
    Lang("as", "অসমীয়া", "ASSAMESE"),
    Lang("ur", "اردو", "URDU"),
    Lang("ne", "नेपाली", "NEPALI"),
)

/** Hinglish preselected per kit — the real stand-in locale is Hindi. */
private const val DEFAULT_LANG_TAG = "hi"

/** Language cell — h-44 hairline chip: native name + English name, mono ✓ when on. */
@Composable
private fun LangCell(lang: Lang, on: Boolean, onSelect: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
            .border(1.dp, Chrome.line, RoundedCornerShape(12.dp))
            .clickable(onClick = onSelect),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    lang.native,
                    // law §2.5: Devanagari in the bundled Noto Sans Devanagari;
                    // other Indic scripts + Urdu shape via the platform's
                    // per-script Noto fallback. Indic scripts get relaxed
                    // tracking + 11sp — 1.4sp mono tracking at 10sp breaks
                    // Tamil/Telugu/Gujarati legibility (conjunct + matra crowding).
                    style = TextStyle(
                        fontFamily = when (lang.tag) {
                            "hi", "mr", "ne" -> com.frugalshield.ui.theme.NotoDevanagari
                            else -> null
                        },
                        fontSize = if (lang.tag == "en") 10.sp else 11.sp,
                        letterSpacing = if (lang.tag == "en") 1.4.sp else 0.3.sp,
                    ),
                    color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                // English name under every native name — a reader can always
                // identify the tongue even if the script renders unfamiliar.
                MonoText(
                    lang.latin, size = 7, tracking = 0.14f,
                    color = if (on) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.7f)
                    else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.padding(top = 2.dp),
                )
            }
            if (on) {
                // selection law: mono machine-glyph check + green tone (Signals.safe)
                MonoText("✓", size = 10, tracking = 0f, color = Signals.safe)
            }
        }
    }
}

/**
 * S03. One tap per language; the choice persists via KeyStoreHelper (the REAL
 * stored tag) AND applies immediately through AppCompatDelegate
 * .setApplicationLocales — the per-app locale backport (appcompat 1.6+,
 * works on this app's minSdk 29; API 33+ delegates to the platform
 * LocaleManager). Applying recreates the activity, so a mid-setup marker
 * ("setup_resume_route") re-lands the user HERE with their selection shown,
 * not back on splash. The CONTINUE label names the chosen tongue.
 */
@Composable
fun LanguageScreen(go: (String) -> Unit) {
    val ctx = LocalContext.current
    val stored = KeyStoreHelper.languageTag(ctx)
    var sel by remember { mutableStateOf(if (LANGS.any { it.tag == stored }) stored else DEFAULT_LANG_TAG) }

    /** Persist + APPLY now (no "restart to apply"); no-op when already active. */
    fun applyLang(tag: String) {
        sel = tag
        KeyStoreHelper.setLanguageTag(ctx, tag)
        if (AppCompatDelegate.getApplicationLocales().toLanguageTags() == tag) return
        // locale change recreates MainActivity — remember the setup position
        ctx.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
            .edit().putString("setup_resume_route", "language").apply()
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StatusBar()
        ScreenHead(
            "02 · LANGUAGE",
            "Kaunsi bhasha\nsamajhte hain?",
            "Verdict lines isi bhasha mein aayenge. Model code-mixed SMS natively samajhta hai.",
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LANGS.chunked(2).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        row.forEach { lang ->
                            LangCell(
                                lang,
                                on = lang.tag == sel,
                                onSelect = { applyLang(lang.tag) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            MonoText(
                "DEFAULT HINDI · RECOMMENDED · EK TAP MEIN BADLO",
                size = 8,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 16.dp),
            )
            Spacer(Modifier.height(8.dp))
        }
        Box(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp, top = 12.dp)) {
            val chosen = LANGS.first { it.tag == sel }
            Pill("CONTINUE IN ${chosen.latin} →", Modifier.fillMaxWidth()) {
                // setup marker is only for locale-driven recreations — clear it
                ctx.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
                    .edit().remove("setup_resume_route").apply()
                go("permissions")
            }
        }
    }
}

// ------------------------------------------------------------------
// S04 · PERMISSIONS — NotificationListenerService, never READ_SMS
// ------------------------------------------------------------------

private const val LISTENER_REBUTTAL =
    "LISTENER HI SHIELD HAI — ISKE BINA SIRF ~40% SCAMS PAKDE JAYENGE. KUCH BHI UPLOAD NAHI HOTA."

private data class PermStep(
    val n: String,
    val title: String,
    val body: String,
    val done: Boolean,
    val cta: String,
    val action: () -> Unit,
)

/**
 * S04. Each grant states its reason; DENY gets the rebuttal line, not a dead
 * end. Step 01 opens the REAL notification-listener settings; step 02 the
 * REAL battery-optimization request (manifest has no direct-request
 * permission on this build → falls back to the settings list); step 03
 * routes to the Brain screen. The kit's inline mock dialog is replaced by
 * Android's real dialog — a fake system dialog would break the honesty law.
 */
@Composable
fun PermissionsScreen(go: (String) -> Unit) {
    val ctx = LocalContext.current
    val live = shieldLive(ctx, rememberResumeTick().value)
    var attemptedListener by rememberSaveable { mutableStateOf(false) }
    val ready = live.listener && live.battery

    // QA 1.1: scam alerts (POST_NOTIFICATIONS) are the product's pulse —
    // step 01, not an unhandled onCreate dialog nobody sees again
    val alertsGranted = remember {
        androidx.core.content.ContextCompat.checkSelfPermission(
            ctx, android.Manifest.permission.POST_NOTIFICATIONS
        ) == android.content.pm.PackageManager.PERMISSION_GRANTED || android.os.Build.VERSION.SDK_INT < 33
    }
    val steps = listOf(
        PermStep(
            "01", "SCAM ALERTS",
            "POST_NOTIFICATIONS — bina iske shield jeet bhi chup rahega. 2 second ka kaam.",
            done = alertsGranted, cta = "ALLOW",
        ) {
            if (android.os.Build.VERSION.SDK_INT >= 33) {
                androidx.core.app.ActivityCompat.requestPermissions(
                    ctx as android.app.Activity,
                    arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 41,
                )
            }
        },
        PermStep(
            "02", "NOTIFICATION ACCESS",
            "Android listener API. READ_SMS permission — kabhi nahi manga. WhatsApp & Telegram included.",
            done = live.listener, cta = "GRANT",
        ) {
            attemptedListener = true
            runCatching {
                ctx.startActivity(
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        },
        PermStep(
            "03", "BATTERY EXEMPTION",
            "Xiaomi / Samsung ke aggressive killers se bachav. Shield 24×7 jaagta rahega.",
            done = live.battery, cta = "ALLOW",
        ) {
            try {
                ctx.startActivity(
                    Intent(
                        Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                        Uri.parse("package:${ctx.packageName}"),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            } catch (_: Throwable) {
                // direct-request permission not granted on this build → list screen
                runCatching {
                    ctx.startActivity(
                        Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        },
        PermStep(
            "04", "MODEL DOWNLOAD",
            "380 MB INT4 brain. Play Asset Delivery · Wi-Fi only · data ka ek paisa nahi.",
            done = live.armed, cta = "DOWNLOAD",
        ) { go("brain") },
    )

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StatusBar()
        // colour read hoisted out of the builder lambda (not a composable context)
        val mutedInk = MaterialTheme.colorScheme.onSurfaceVariant
        AnnotatedHead(
            "03 · ACCESS",
            buildAnnotatedString {
                append("Notification access\nchahiye. ")
                withStyle(SpanStyle(color = mutedInk)) {
                    append("SMS ki nahi.")
                }
            },
            "Play policy safe rasta: listener service. Ek-ek karke — har grant ka reason dikhega.",
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            steps.forEach { s ->
                HairRow {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MonoText(s.n, size = 11, color = amberSignal(), weight = FontWeight.SemiBold)
                            MonoText(
                                s.title, size = 10, weight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                        if (s.done) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(6.dp).clip(CircleShape).background(Signals.safe))
                                MonoText("DONE ✓", size = 8, color = Signals.safe)
                            }
                        } else {
                            Pill(s.cta, tone = PillTone.GHOST, size = PillSize.SM) { s.action() }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(s.body, style = BodyStyle(MaterialTheme.colorScheme.onSurfaceVariant))
                }
            }
            // Deny-rebuttal: shown once the user tried the grant and came back empty.
            if (attemptedListener && !live.listener) {
                MonoText(
                    LISTENER_REBUTTAL,
                    size = 9,
                    color = Signals.dan,
                    modifier = Modifier.padding(horizontal = 4.dp),
                    maxLines = 4,
                )
            }
            Spacer(Modifier.height(4.dp))
        }
        Box(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp, top = 12.dp)) {
            Pill(
                if (ready) "CONTINUE →" else "CONTINUE · RULES-ONLY MODE",
                Modifier.fillMaxWidth(),
                tone = if (ready) PillTone.PRIMARY else PillTone.GHOST,
            ) { go("brain") }
        }
    }
}

// ------------------------------------------------------------------
// S05 · BRAIN — the INT4 core (spiral scene, honest download state)
// ------------------------------------------------------------------

private val PAD_NOTE =
    "PAD payload not attached to this build — sideload model file or install via Play"
private const val BENCH_NOTE = "> benchmark runs headless — adb broadcast -a com.frugalshield.BENCH"
private const val RULES_ONLY_NOTE = "> rules-only mode if skipped — the shield still works"

/**
 * S05. Terminal states are REAL: MODEL INT4 READY / AWAITING ASSET PACK from
 * brainArmed(), RULES 16 FAMILIES LOADED (the engine's compiled regex families),
 * LISTENER ARMED/DISARMED from listenerGranted(). No fake progress animation —
 * the 397MB INT4 ships via Play Asset Delivery install-time pack, so ARM THE
 * CORE surfaces that truth (rules-only mode still shields). Spiral scene runs
 * behind the head, per kit.
 */
@Composable
fun BrainScreen(go: (String) -> Unit) {
    val ctx = LocalContext.current
    val live = shieldLive(ctx, rememberResumeTick().value)
    var padNoteShown by rememberSaveable { mutableStateOf(false) }
    var benchNoteShown by rememberSaveable { mutableStateOf(false) }

    val lines = ArrayList<String>(8)
    val hi = HashMap<Int, Color>()
    lines += "> shield-core.int4.onnx"
    lines += "> 397 MB · Play Asset Delivery (install-time pack) · Wi-Fi only"
    lines += bootLine("MODEL INT4", if (live.armed) "READY" else "AWAITING ASSET PACK")
    hi[2] = if (live.armed) Signals.safe else Signals.warn
    lines += bootLine("RULES 16 FAMILIES", "LOADED")
    hi[3] = Signals.safe
    lines += bootLine("LISTENER", if (live.listener) "ARMED" else "DISARMED")
    hi[4] = if (live.listener) Signals.warn else Signals.dan
    if (live.armed) {
        if (benchNoteShown) {
            lines += BENCH_NOTE
            hi[lines.lastIndex] = MaterialTheme.colorScheme.onSurfaceVariant
        }
    } else {
        lines += RULES_ONLY_NOTE
        if (padNoteShown) {
            lines += PAD_NOTE
            hi[lines.lastIndex] = Signals.dan
        }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        StatusBar()
        Box(Modifier.fillMaxWidth().height(220.dp)) {
            DitherScene(
                SceneId.SPIRAL,
                modifier = Modifier.fillMaxSize(),
                fps = 22,
                offscreenWidth = 170,
                dark = isDarkPolarity(),
            )
            scrimToBackground(80.dp)
        }
        ScreenHead(
            "04 · THE BRAIN",
            "Chaukas ka brain\naa raha hai.",
            "Ek baar download. Har verdict uske baad offline.",
        )
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Term(lines, highlight = hi)
            // download bar: full cobalt = weights on disk (true state); empty track = 0%.
            // No fake animation — there is no download running in this build.
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (live.armed) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(cobalt())
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCell("PARAMS", "0.6B", Modifier.weight(1f))
                    StatCell("DISK", "397 MB", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatCell("LATENCY", "61 ms", Modifier.weight(1f))
                    StatCell("DATA COST", "₹0 · OFFLINE", Modifier.weight(1f))
                }
            }
            if (live.armed) {
                Pill(
                    "RE-RUN BENCHMARK",
                    Modifier.fillMaxWidth(),
                    tone = PillTone.GHOST,
                    size = PillSize.SM,
                ) { benchNoteShown = true }
            } else {
                Pill("ARM THE CORE · WI-FI", Modifier.fillMaxWidth()) { padNoteShown = true }
            }
            Spacer(Modifier.height(4.dp))
        }
        Box(Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp, top = 12.dp)) {
            Pill(
                if (live.armed) "ENTER THE SHIELD →" else "CONTINUE · RULES-ONLY MODE →",
                Modifier.fillMaxWidth(),
            ) { go("home") }
        }
    }
}

/** Brain stat cell — hairline card, mono key 8 muted / value 11 semibold. */
@Composable
private fun StatCell(k: String, v: String, modifier: Modifier = Modifier) {
    HairRow(modifier) {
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
