// S18-adjacent audit screen — the OPEN AUDIT destination from Privacy (S18).
// Carries the localized about_* strings (how-it-works / measured / privacy /
// credits) in the MONUMENT/DITHER language: hairline cards + mono kickers +
// serif heads. Zero decoration.
package com.frugalshield.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.frugalshield.R
import com.frugalshield.ui.kit.HairRow
import com.frugalshield.ui.kit.Pill
import com.frugalshield.ui.kit.PillTone
import com.frugalshield.ui.kit.StatusBar
import com.frugalshield.ui.theme.BodyStyle
import com.frugalshield.ui.theme.BrandGround
import com.frugalshield.ui.theme.MonoText
import com.frugalshield.ui.theme.Serif
import com.frugalshield.ui.theme.isDarkPolarity

@Composable
fun AboutScreen(go: (String) -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState()),
    ) {
        StatusBar()
        Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
            Pill("← BACK", tone = PillTone.GHOST) { go("privacy") }
        }
        MonoText("OPEN AUDIT · CHAUKAS", size = 9,
            color = if (isDarkPolarity()) BrandGround.cobaltDark else BrandGround.cobaltLight,
            modifier = Modifier.padding(horizontal = 20.dp))
        Text(
            stringResource(R.string.about_how_title),
            style = Serif.Display(26),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
        )
        HairRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text(stringResource(R.string.about_how_body), style = BodyStyle())
        }
        Spacer(Modifier.height(12.dp))
        MonoText("MEASURED · NOT CLAIMED", size = 9, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 20.dp))
        Spacer(Modifier.height(6.dp))
        HairRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text(stringResource(R.string.about_measured_title), style = Serif.Display(20))
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.about_measured_body), style = BodyStyle())
        }
        Spacer(Modifier.height(12.dp))
        HairRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text(stringResource(R.string.about_privacy_title), style = Serif.Display(20))
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.about_privacy_body), style = BodyStyle())
        }
        Spacer(Modifier.height(12.dp))
        HairRow(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
            Text(stringResource(R.string.about_credits_title), style = Serif.Display(20))
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.about_credits_body), style = BodyStyle())
        }
        Spacer(Modifier.height(16.dp))
        MonoText(
            "CHAUKAS 2.4.0 · " + stringResource(R.string.settings_about_oss) + " · MADE FOR BHARAT",
            size = 8, tracking = 0.18f, color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth().padding(bottom = 20.dp),
        )
    }
}
