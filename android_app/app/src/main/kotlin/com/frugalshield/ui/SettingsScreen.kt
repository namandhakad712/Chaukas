package com.frugalshield.ui

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  Settings — language, engine mode, online AI, family contact, about
 * ─────────────────────────────────────────────────────────────────────────────
 *  The online-AI form is the most complex surface: provider preset chips,
 *  model field, masked API key (stored in Keystore), test-connection state.
 */

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.frugalshield.design.GradientButton
import com.frugalshield.design.HairlineDivider
import com.frugalshield.design.LanguageChip
import com.frugalshield.design.ShieldCard
import com.frugalshield.design.Type
import com.frugalshield.design.shieldExtended
import com.frugalshield.online.AiEndpointConfig
import com.frugalshield.online.AiProviders
import com.frugalshield.online.EngineMode
import com.frugalshield.online.KeyStoreHelper
import com.frugalshield.online.OnlineScamAi
import com.frugalshield.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(onBack: () -> Unit, onAbout: () -> Unit) {
    val ctx = LocalContext.current
    val ext = shieldExtended()
    val scope = rememberCoroutineScope()

    var language by remember { mutableStateOf(KeyStoreHelper.languageTag(ctx).ifBlank { "en" }) }
    var mode by remember { mutableStateOf(KeyStoreHelper.engineMode(ctx)) }
    var family by remember {
        mutableStateOf(ctx.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
            .getString("family_contact", "") ?: "")
    }
    val savedOnline = remember { KeyStoreHelper.loadOnlineConfig(ctx) }
    var providerId by remember { mutableStateOf(AiProviders.ALL.firstOrNull { it.baseUrl == savedOnline?.baseUrl }?.id ?: "groq") }
    var customUrl by remember { mutableStateOf(savedOnline?.baseUrl?.takeIf { it.isNotBlank() } ?: "") }
    var model by remember { mutableStateOf(savedOnline?.model ?: AiProviders.byId("groq").defaultModel) }
    var apiKey by remember { mutableStateOf("") }
    var testState by remember { mutableStateOf<TestState>(TestState.Idle) }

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
        Text(stringResource(R.string.settings_title), style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(20.dp))

        // ── Language ─────────────────────────────────────────────────────────
        SectionTitle(stringResource(R.string.settings_lang_title), stringResource(R.string.settings_lang_sub))
        Spacer(Modifier.height(12.dp))
        val natives = ctx.resources.getStringArray(R.array.app_languages_native)
        val latins = ctx.resources.getStringArray(R.array.app_languages_latin)
        val tags = ctx.resources.getStringArray(R.array.app_languages_tags)
        // 3x3 grid of language chips
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            natives.indices.chunked(3).forEach { rowIdxs ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowIdxs.forEach { i ->
                        LanguageChip(
                            nativeName = natives[i],
                            latinName = latins[i],
                            selected = language == tags[i],
                            onClick = {
                                language = tags[i]
                                KeyStoreHelper.setLanguageTag(ctx, tags[i])
                                AppCompatDelegate.setApplicationLocales(
                                    LocaleListCompat.forLanguageTags(tags[i])
                                )
                            },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(26.dp))
        HairlineDivider()
        Spacer(Modifier.height(20.dp))

        // ── Engine mode ──────────────────────────────────────────────────────
        SectionTitle(stringResource(R.string.settings_engine_title), stringResource(R.string.settings_engine_sub))
        Spacer(Modifier.height(12.dp))
        val modes = listOf(
            Triple(EngineMode.OFFLINE, R.string.engine_mode_offline, R.string.engine_mode_offline_desc),
            Triple(EngineMode.HYBRID, R.string.engine_mode_hybrid, R.string.engine_mode_hybrid_desc),
            Triple(EngineMode.ONLINE, R.string.engine_mode_online, R.string.engine_mode_online_desc),
        )
        modes.forEach { (m, title, desc) ->
            ModeCard(
                title = stringResource(title),
                desc = stringResource(desc),
                selected = mode == m,
                onClick = { mode = m; KeyStoreHelper.setEngineMode(ctx, m) },
            )
            Spacer(Modifier.height(10.dp))
        }

        Spacer(Modifier.height(14.dp))
        HairlineDivider()
        Spacer(Modifier.height(20.dp))

        // ── Online AI config ─────────────────────────────────────────────────
        SectionTitle(stringResource(R.string.settings_online_title), stringResource(R.string.settings_online_privacy))
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.settings_online_provider), style = MaterialTheme.typography.titleSmall)
        Spacer(Modifier.height(8.dp))
        AiProviders.ALL.dropLast(1).forEach { p ->
            ProviderRow(
                label = p.label,
                baseUrl = p.baseUrl,
                selected = providerId == p.id,
                onClick = {
                    providerId = p.id
                    if (p.baseUrl.isNotBlank()) customUrl = p.baseUrl
                    model = p.defaultModel
                },
            )
            Spacer(Modifier.height(6.dp))
        }
        ProviderRow(
            label = AiProviders.ALL.last().label,
            baseUrl = stringResource(R.string.settings_online_custom_hint),
            selected = providerId == "custom",
            onClick = { providerId = "custom" },
        )
        Spacer(Modifier.height(12.dp))

        if (providerId == "custom") {
            OutlinedField(
                value = customUrl,
                onValue = { customUrl = it },
                label = stringResource(R.string.settings_online_custom_url),
            )
            Spacer(Modifier.height(10.dp))
        }
        OutlinedField(
            value = model,
            onValue = { model = it },
            label = stringResource(R.string.settings_online_model),
        )
        Spacer(Modifier.height(10.dp))
        OutlinedField(
            value = apiKey,
            onValue = { apiKey = it },
            label = stringResource(R.string.settings_online_key),
            secret = true,
            placeholder = if (savedOnline != null) "•••••••• (saved)" else "sk-…",
        )
        Text(
            stringResource(R.string.settings_online_key_stored),
            style = MaterialTheme.typography.labelSmall,
            color = ext.inkFaint,
        )
        Spacer(Modifier.height(14.dp))

        when (val st = testState) {
            is TestState.Idle -> SaveTestButton(enabled = customUrl.isNotBlank() && model.isNotBlank() && (apiKey.isNotBlank() || savedOnline != null)) {
                runTest(ctx, scope, providerId, customUrl, model, apiKey, savedOnline) { testState = it }
            }
            is TestState.Running -> Box(
                Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) { Text(stringResource(R.string.settings_online_testing), style = MaterialTheme.typography.titleMedium) }
            is TestState.Ok -> Text(
                stringResource(R.string.settings_online_ok),
                style = MaterialTheme.typography.titleMedium,
                color = ext.severitySafe,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )
            is TestState.Fail -> Column {
                Text(
                    stringResource(R.string.settings_online_fail),
                    style = MaterialTheme.typography.titleSmall,
                    color = ext.severityCritical,
                )
                Text(
                    st.detail,
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.inkFaint,
                )
                Spacer(Modifier.height(10.dp))
                SaveTestButton(enabled = customUrl.isNotBlank() && model.isNotBlank() && (apiKey.isNotBlank() || savedOnline != null)) {
                    runTest(ctx, scope, providerId, customUrl, model, apiKey, savedOnline) { testState = it }
                }
            }
        }

        Spacer(Modifier.height(26.dp))
        HairlineDivider()
        Spacer(Modifier.height(20.dp))

        // ── Family contact ───────────────────────────────────────────────────
        SectionTitle(stringResource(R.string.settings_family_title), "")
        Spacer(Modifier.height(10.dp))
        OutlinedField(
            value = family,
            onValue = { family = it },
            label = stringResource(R.string.settings_family_hint),
            keyboard = KeyboardType.Phone,
        )
        Spacer(Modifier.height(10.dp))
        GradientButton(
            text = stringResource(R.string.settings_family_save),
            gradient = ext.gradientTrust,
            onClick = {
                ctx.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
                    .edit().putString("family_contact", family.trim()).apply()
            },
            modifier = Modifier.fillMaxWidth(),
        )

        Spacer(Modifier.height(26.dp))
        HairlineDivider()
        Spacer(Modifier.height(20.dp))

        // ── About entry ──────────────────────────────────────────────────────
        ShieldCard(modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onAbout)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_about_title), style = MaterialTheme.typography.titleMedium)
                    Text(
                        stringResource(R.string.settings_about_oss),
                        style = MaterialTheme.typography.labelSmall,
                        color = ext.inkFaint,
                    )
                }
                Text("→", style = MaterialTheme.typography.titleMedium, color = ext.inkFaint)
            }
        }
        Spacer(Modifier.height(30.dp))
    }
}

@Composable
private fun SaveTestButton(enabled: Boolean, onRun: () -> Unit) {
    GradientButton(
        text = stringResource(R.string.settings_online_save),
        gradient = shieldExtended().gradientAi,
        onClick = onRun,
        modifier = Modifier.fillMaxWidth(),
        enabled = enabled,
    )
}

private sealed class TestState {
    object Idle : TestState(); object Running : TestState(); object Ok : TestState()
    data class Fail(val detail: String) : TestState()
}

private fun runTest(
    ctx: Context,
    scope: CoroutineScope,
    providerId: String,
    customUrl: String,
    model: String,
    apiKey: String,
    saved: AiEndpointConfig?,
    set: (TestState) -> Unit,
) {
    set(TestState.Running)
    scope.launch {
        val url = if (providerId == "custom") customUrl
        else AiProviders.byId(providerId).baseUrl.ifBlank { customUrl }
        val key = apiKey.ifBlank { saved?.apiKey ?: "" }
        val allowInsecure = url.startsWith("http://")
        val cfg = AiEndpointConfig(url, model, key, allowInsecure)
        val ok = withContext(Dispatchers.IO) { OnlineScamAi.ping(cfg) }
        if (ok) {
            KeyStoreHelper.saveOnlineConfig(ctx, cfg)
            set(TestState.Ok)
        } else {
            set(TestState.Fail("HTTP(S) probe failed — check URL, key and network"))
        }
    }
}

@Composable
private fun SectionTitle(title: String, sub: String) {
    Text(title, style = MaterialTheme.typography.headlineSmall)
    if (sub.isNotBlank()) {
        Spacer(Modifier.height(4.dp))
        Text(
            sub,
            style = Type.body,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ModeCard(title: String, desc: String, selected: Boolean, onClick: () -> Unit) {
    val ext = shieldExtended()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary else ext.hairline,
                RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.height(2.dp))
            Text(
                desc,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (selected) {
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Text("✓", color = MaterialTheme.colorScheme.onPrimary, style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
private fun ProviderRow(label: String, baseUrl: String, selected: Boolean, onClick: () -> Unit) {
    val ext = shieldExtended()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(
                1.dp,
                if (selected) MaterialTheme.colorScheme.primary else ext.hairline,
                RoundedCornerShape(12.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(
            baseUrl.removePrefix("https://").removePrefix("http://"),
            style = MaterialTheme.typography.labelSmall,
            color = ext.inkFaint,
        )
    }
}

@Composable
private fun OutlinedField(
    value: String,
    onValue: (String) -> Unit,
    label: String,
    secret: Boolean = false,
    placeholder: String? = null,
    keyboard: KeyboardType = KeyboardType.Uri,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValue,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        singleLine = true,
        visualTransformation = if (secret) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
        shape = RoundedCornerShape(12.dp),
    )
}
