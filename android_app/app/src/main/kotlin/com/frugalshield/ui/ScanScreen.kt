package com.frugalshield.ui

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  Scan — paste a message, watch the verdict land
 * ─────────────────────────────────────────────────────────────────────────────
 *  The hero of the experience: shield sweeps while the engine runs, then the
 *  verdict card springs in (proud overshoot) with the animated severity meter.
 */

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.frugalshield.design.GradientButton
import com.frugalshield.design.Motion
import com.frugalshield.design.ScanShield
import com.frugalshield.design.Severity
import com.frugalshield.design.SeverityBadge
import com.frugalshield.design.SeverityMeter
import com.frugalshield.design.ShieldCard
import com.frugalshield.design.Type
import com.frugalshield.design.shieldExtended
import com.frugalshield.ml.DecisionResult
import com.frugalshield.online.HybridRouter
import com.frugalshield.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun ScanScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val ext = shieldExtended()
    var text by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var verdict by remember { mutableStateOf<HybridRouter.Verdict?>(null) }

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
        Text(
            stringResource(R.string.home_test_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.home_test_hint),
            style = Type.body,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            value = text,
            onValueChange = { text = it },
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp),
            placeholder = { Text(stringResource(R.string.home_test_hint)) },
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = ext.hairline,
            ),
            keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        )

        Spacer(Modifier.height(16.dp))

        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            if (busy) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ScanShield(size = 60.dp, scanning = true)
                    Spacer(Modifier.width(16.dp))
                    Text(
                        stringResource(R.string.home_scanning),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            } else {
                GradientButton(
                    text = stringResource(R.string.home_test_btn),
                    gradient = ext.gradientTrust,
                    onClick = {
                        if (text.isNotBlank()) {
                            busy = true
                            verdict = null
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        // verdict springs in when done (null-safe: exit animation keeps composing)
        AnimatedVisibility(
            visible = verdict != null,
            enter = scaleIn(
                initialScale = 0.86f,
                animationSpec = Motion.springProud,
            ) + fadeIn(tween(240)),
        ) {
            verdict?.let { VerdictCard(it) }
        }
        Spacer(Modifier.height(28.dp))
    }

    // engine run: off the UI thread — network leg on IO, model on Default
    if (busy) {
        androidx.compose.runtime.LaunchedEffect(Unit) {
            val input = text   // snapshot: field stays editable, verdict uses this run's text
            try {
                verdict = withContext(Dispatchers.IO) {
                    HybridRouter.evaluate(ctx, input)
                }
            } finally {
                busy = false
            }
        }
    }
}

@Composable
private fun VerdictCard(v: HybridRouter.Verdict) {
    val ext = shieldExtended()
    val severity = when {
        v.isScam && v.probability >= 0.85f -> Severity.CRITICAL
        v.isScam -> Severity.HIGH
        v.probability >= 0.35f -> Severity.CAUTION
        else -> Severity.SAFE
    }
    val label = when (severity) {
        Severity.SAFE -> stringResource(R.string.verdict_safe)
        Severity.CAUTION -> stringResource(R.string.verdict_suspicious)
        else -> stringResource(R.string.verdict_scam)
    }

    Spacer(Modifier.height(20.dp))
    ShieldCard(modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    label,
                    style = MaterialTheme.typography.headlineLarge,
                    color = when (severity) {
                        Severity.SAFE -> ext.severitySafe
                        Severity.CAUTION -> ext.severityCaution
                        else -> ext.severityCritical
                    },
                )
                Text(
                    categoryLabel(v.category),
                    style = Type.body,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            SeverityBadge(severity, label)
        }
        Spacer(Modifier.height(16.dp))
        SeverityMeter(
            fraction = v.probability,
            threshold = DecisionResult.DECISION_THRESHOLD,
        )
        Spacer(Modifier.height(14.dp))
        Text(
            stringResource(R.string.verdict_why_title),
            style = MaterialTheme.typography.titleSmall,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            v.explanation.ifBlank { "—" },
            style = Type.body,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Text(
            "${v.source} · ${v.latencyMs} ms · ${v.path.name.lowercase().replace('_', '-')}",
            style = MaterialTheme.typography.labelSmall,
            color = ext.inkFaint,
        )
    }
}

@Composable
private fun categoryLabel(category: String): String = when (category) {
    "BENIGN" -> stringResource(R.string.cat_benign)
    "DIGITAL_ARREST_COERCION" -> stringResource(R.string.cat_digital_arrest)
    "UPI_COLLECT_AND_QR_TRAP" -> stringResource(R.string.cat_upi_qr)
    "KYC_IMPERSONATION" -> stringResource(R.string.cat_kyc_impersonation)
    "PARCEL_CUSTOMS_FRAUD" -> stringResource(R.string.cat_parcel_customs)
    "INVESTMENT_JOB_LURE" -> stringResource(R.string.cat_investment_lure)
    else -> category
}
