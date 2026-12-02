package com.frugalshield.ui

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  About — provenance, honesty, and credits
 * ─────────────────────────────────────────────────────────────────────────────
 */

import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.frugalshield.design.HairlineDivider
import com.frugalshield.design.ScanShield
import com.frugalshield.design.ShieldCard
import com.frugalshield.design.Type
import com.frugalshield.design.shieldExtended
import com.frugalshield.R

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val ext = shieldExtended()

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
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("←", style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(12.dp))
            Text(stringResource(R.string.settings_about_title), style = MaterialTheme.typography.headlineMedium)
        }
        Spacer(Modifier.height(24.dp))

        ShieldCard(modifier = Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ScanShield(size = 64.dp, scanning = false)
                Spacer(Modifier.width(18.dp))
                Column {
                    Text("FrugalShield", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "v1.3.0 · ${stringResource(R.string.settings_about_oss)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        AboutBlock(
            title = stringResource(R.string.about_how_title),
            body = stringResource(R.string.about_how_body),
        )
        Spacer(Modifier.height(14.dp))
        AboutBlock(
            title = stringResource(R.string.about_measured_title),
            body = stringResource(R.string.about_measured_body),
        )
        Spacer(Modifier.height(14.dp))
        AboutBlock(
            title = stringResource(R.string.about_privacy_title),
            body = stringResource(R.string.about_privacy_body),
        )
        Spacer(Modifier.height(14.dp))
        AboutBlock(
            title = stringResource(R.string.about_credits_title),
            body = stringResource(R.string.about_credits_body),
        )

        Spacer(Modifier.height(20.dp))
        HairlineDivider()
        Spacer(Modifier.height(16.dp))
        Text(
            "github.com/namandhakad712/Chaukas",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
        )
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun AboutBlock(title: String, body: String) {
    ShieldCard(modifier = Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(6.dp))
        Text(
            body,
            style = Type.body,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
