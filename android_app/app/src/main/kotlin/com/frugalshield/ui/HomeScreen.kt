package com.frugalshield.ui

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  Home — the calm dashboard
 * ─────────────────────────────────────────────────────────────────────────────
 *  One hero (shield status card), three stat tiles, recent-activity list,
 *  and a "try it yourself" entry. Everything staggered in; nothing jumps.
 */

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.frugalshield.design.GradientButton
import com.frugalshield.design.HairlineDivider
import com.frugalshield.design.HeroCard
import com.frugalshield.design.ScanShield
import com.frugalshield.design.ShieldCard
import com.frugalshield.design.Type
import com.frugalshield.design.shieldExtended
import com.frugalshield.online.EngineMode
import com.frugalshield.online.KeyStoreHelper
import com.frugalshield.R
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(onSettings: () -> Unit, onScan: () -> Unit) {
    val ctx = LocalContext.current
    val ext = shieldExtended()
    var entered by remember { mutableStateOf(false) }
    var listenerOn by remember { mutableStateOf(hasListenerAccess(ctx)) }
    var stats by remember { mutableStateOf(Triple(0, 0, 0)) }
    var mode by remember { mutableStateOf(KeyStoreHelper.engineMode(ctx)) }

    LaunchedEffect(Unit) {
        entered = true
        while (true) {
            listenerOn = hasListenerAccess(ctx)
            stats = Triple(
                KeyStoreHelper.counter(ctx, "stat_scanned"),
                KeyStoreHelper.counter(ctx, "stat_blocked"),
                KeyStoreHelper.counter(ctx, "stat_online_used"),
            )
            mode = KeyStoreHelper.engineMode(ctx)
            delay(2000)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(ext.gradientVoid))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
    ) {
        // top bar
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("FrugalShield", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(2.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    if (mode == EngineMode.OFFLINE) "Offline" else if (mode == EngineMode.HYBRID) "Hybrid" else "Online",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(
                Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable(onClick = onSettings),
                contentAlignment = Alignment.Center,
            ) {
                Text("⚙", style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center)
            }
        }

        Spacer(Modifier.height(24.dp))

        // hero status card
        StaggerIn(entered, 0) {
            HeroCard(gradient = ext.gradientTrust, modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ScanShield(size = 84.dp, scanning = listenerOn)
                    Spacer(Modifier.width(20.dp))
                    Column {
                        Text(
                            if (listenerOn) stringResource(R.string.home_status_active)
                            else stringResource(R.string.home_status_idle),
                            style = MaterialTheme.typography.headlineMedium,
                            color = ColorOnHero,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            stringResource(R.string.home_subtitle_on_device),
                            style = MaterialTheme.typography.bodySmall,
                            color = ColorOnHeroSoft,
                        )
                        if (!listenerOn) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                stringResource(R.string.perm_notif_title),
                                style = MaterialTheme.typography.labelMedium,
                                color = ColorOnHero,
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(18.dp))

        // stat tiles
        StaggerIn(entered, 1) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(
                    value = stats.first.toString(),
                    label = stringResource(R.string.home_stats_scanned),
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    value = stats.second.toString(),
                    label = stringResource(R.string.home_stats_blocked),
                    modifier = Modifier.weight(1f),
                )
                StatTile(
                    value = stats.third.toString(),
                    label = stringResource(R.string.home_stats_online),
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Spacer(Modifier.height(24.dp))
        StaggerIn(entered, 2) { HairlineDivider() }
        Spacer(Modifier.height(18.dp))

        StaggerIn(entered, 3) {
            Text(
                stringResource(R.string.home_test_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        Spacer(Modifier.height(6.dp))
        StaggerIn(entered, 4) {
            Text(
                stringResource(R.string.home_test_hint),
                style = Type.body,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.height(14.dp))
        StaggerIn(entered, 5) {
            GradientButton(
                text = stringResource(R.string.home_test_btn),
                gradient = ext.gradientAi,
                onClick = onScan,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(Modifier.height(24.dp))
        StaggerIn(entered, 6) {
            ShieldCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.home_recent_title),
                    style = MaterialTheme.typography.titleMedium,
                )
                Spacer(Modifier.height(10.dp))
                val activity = remember {
                    com.frugalshield.context.RecentActivityStore.readAll(ctx)
                }.asReversed().take(6)   // newest first, cap the card
                if (activity.isEmpty()) {
                    Text(
                        stringResource(R.string.home_recent_empty),
                        style = Type.body,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    activity.forEach { e ->
                        RecentRow(e)
                        Spacer(Modifier.height(8.dp))
                    }
                }
            }
        }
        Spacer(Modifier.height(28.dp))
    }
}

/** One verdict line in the recent-activity card (no content, judgment only). */
@Composable
private fun RecentRow(e: com.frugalshield.context.RecentActivityStore.Entry) {
    val label = reasonLabel(e.category)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            if (e.isScam) "🚨" else "✓",
            style = Type.body,
        )
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = Type.body)
            Text(
                "${relativeTime(e.timestampMs)} · ${e.source}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** Map a rule reason / category token to a localized human label. */
@Composable
private fun reasonLabel(token: String): String = when (token) {
    "apk-link" -> stringResource(R.string.reason_apk_link)
    "blacklisted-domain" -> stringResource(R.string.reason_blacklisted_domain)
    "raw-ip-host" -> stringResource(R.string.reason_raw_ip_host)
    "brand-lookalike-domain" -> stringResource(R.string.reason_brand_lookalike)
    "url-shortener" -> stringResource(R.string.reason_url_shortener)
    "sender-blocked-by-user" -> stringResource(R.string.reason_sender_blocked)
    "DIGITAL_ARREST_COERCION" -> stringResource(R.string.cat_digital_arrest)
    "UPI_COLLECT_AND_QR_TRAP" -> stringResource(R.string.cat_upi_qr)
    "FAKE_KYC_AND_UTILITY_CUT" -> stringResource(R.string.cat_kyc_impersonation)
    "INVESTMENT_TASK_AND_LOAN_SCAM" -> stringResource(R.string.cat_investment_lure)
    "IMPERSONATION_URGENCY" -> stringResource(R.string.cat_parcel_customs)
    "MALICIOUS_LINK" -> stringResource(R.string.reason_malicious_link)
    "RULE_FALLBACK" -> stringResource(R.string.verdict_suspicious)
    "BENIGN" -> stringResource(R.string.verdict_safe)
    else -> token
}

/** "2 min ago"-style relative time, computed at composition. */
@Composable
private fun relativeTime(ts: Long): String {
    val mins = ((System.currentTimeMillis() - ts) / 60000L).coerceAtLeast(0)
    return when {
        mins < 1 -> stringResource(R.string.time_just_now)
        mins < 60 -> stringResource(R.string.time_min_ago, mins)
        mins < 1440 -> stringResource(R.string.time_hour_ago, mins / 60)
        else -> stringResource(R.string.time_day_ago, mins / 1440)
    }
}

// hero-card text colors: near-white on the trust gradient, both themes
private val ColorOnHero = Color(0xFFE9FFFB)
private val ColorOnHeroSoft = Color(0xCCD9F5EF)

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    ShieldCard(modifier = modifier.animateContentSize(), corner = 16.dp) {
        Text(
            value,
            style = Type.metric,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal fun hasListenerAccess(ctx: Context): Boolean {
    val listeners = Settings.Secure.getString(
        ctx.contentResolver, "enabled_notification_listeners"
    ) ?: return false
    return ctx.packageName in listeners
}
