package com.frugalshield.online

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  KeyStoreHelper + AiEndpointConfig + provider presets
 * ─────────────────────────────────────────────────────────────────────────────
 *  API keys are stored in the Android Keystore-backed encrypted prefs. The key
 *  never appears in logs, backups, or the UI after entry (masked EditText).
 */

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import org.json.JSONObject

data class AiEndpointConfig(
    val baseUrl: String,        // e.g. https://api.groq.com/openai/v1
    val model: String,          // e.g. llama-3.3-70b-versatile
    val apiKey: String,         // held in memory; persisted via KeyStoreHelper only
    val allowInsecure: Boolean = false,  // must be explicitly opted-in for http:// LAN servers
)

/** Curated presets — every one speaks the OpenAI /chat/completions dialect. */
object AiProviders {
    data class Preset(val id: String, val label: String, val baseUrl: String, val defaultModel: String)

    val ALL = listOf(
        Preset("vllm-sr", "vLLM-SR System One (generous free limits)", "https://app.vllm-sr.ai/v1", "vllm-sr/d3-flash"),
        Preset("openai", "OpenAI", "https://api.openai.com/v1", "gpt-4o-mini"),
        Preset("groq", "Groq (fast + free tier)", "https://api.groq.com/openai/v1", "llama-3.3-70b-versatile"),
        Preset("openrouter", "OpenRouter (300+ models)", "https://openrouter.ai/api/v1", "openai/gpt-4o-mini"),
        Preset("together", "Together AI", "https://api.together.xyz/v1", "meta-llama/Llama-3.3-70B-Instruct-Turbo"),
        Preset("mistral", "Mistral AI", "https://api.mistral.ai/v1", "mistral-small-latest"),
        Preset("ollama", "Ollama (own PC / LAN)", "http://localhost:11434/v1", "llama3.1"),
        Preset("custom", "Custom endpoint", "", ""),
    )

    fun byId(id: String): Preset = ALL.firstOrNull { it.id == id } ?: ALL.last()
}

enum class EngineMode { OFFLINE, HYBRID, ONLINE }

object KeyStoreHelper {
    private const val TAG = "KeyStoreHelper"
    private const val PREFS = "frugalshield_secure"
    private const val K_ONLINE_CFG = "online_ai_config_json"

    private fun prefs(context: Context): SharedPreferences = try {
        val master = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            context, PREFS, master,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    } catch (t: Throwable) {
        // Keystore corrupted (rare, e.g. after restore to different hardware):
        // wipe and recreate rather than crash-loop. Keys are re-enterable.
        Log.e(TAG, "secure prefs unavailable; resetting", t)
        context.deleteSharedPreferences(PREFS)
        throw t
    }

    fun saveOnlineConfig(context: Context, cfg: AiEndpointConfig) {
        val json = JSONObject().apply {
            put("baseUrl", cfg.baseUrl)
            put("model", cfg.model)
            put("apiKey", cfg.apiKey)
            put("allowInsecure", cfg.allowInsecure)
        }
        prefs(context).edit().putString(K_ONLINE_CFG, json.toString()).apply()
    }

    fun loadOnlineConfig(context: Context): AiEndpointConfig? {
        val raw = try {
            prefs(context).getString(K_ONLINE_CFG, null)
        } catch (t: Throwable) {
            // QA 3.4: keystore corruption silently wiped the provider while the
            // engine stayed ONLINE — degrade EXPLICITLY, not silently.
            Log.w(TAG, "secure prefs unavailable: ${t.javaClass.simpleName}")
            context.getSharedPreferences("frugalshield", Context.MODE_PRIVATE).edit()
                .putBoolean("config_wiped", true)
                .putString("engine_mode", "OFFLINE")
                .apply()
            null
        } ?: return null
        return try {
            val j = JSONObject(raw)
            AiEndpointConfig(
                baseUrl = j.getString("baseUrl"),
                model = j.getString("model"),
                apiKey = j.getString("apiKey"),
                allowInsecure = j.optBoolean("allowInsecure", false),
            )
        } catch (t: Throwable) {
            Log.w(TAG, "loadOnlineConfig failed: ${t.javaClass.simpleName}"); null
        }
    }

    fun clearOnlineConfig(context: Context) {
        prefs(context).edit().remove(K_ONLINE_CFG).apply()
    }

    // ── engine mode + counters live in normal prefs (not secrets) ────────────
    private fun plain(context: Context) =
        context.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)

    fun engineMode(context: Context): EngineMode {
        val raw = plain(context).getString("engine_mode", EngineMode.OFFLINE.name)
            ?: return EngineMode.OFFLINE
        return runCatching { EngineMode.valueOf(raw) }.getOrDefault(EngineMode.OFFLINE)
    }

    fun setEngineMode(context: Context, mode: EngineMode) {
        plain(context).edit().putString("engine_mode", mode.name).apply()
    }

    fun languageTag(context: Context): String =
        plain(context).getString("app_language", "") ?: ""

    fun setLanguageTag(context: Context, tag: String) {
        plain(context).edit().putString("app_language", tag).apply()
    }

    /** True after a keystore wipe forced the engine back to OFFLINE. */
    fun configWiped(context: Context): Boolean =
        context.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
            .getBoolean("config_wiped", false)

    fun engineDial(context: Context): String =
        prefs(context).getString("engine_dial", com.frugalshield.ml.EngineDial.BALANCED)
            ?: com.frugalshield.ml.EngineDial.BALANCED

    fun setEngineDial(context: Context, dial: String) {
        prefs(context).edit().putString("engine_dial", dial).apply()
    }

    fun bumpCounter(context: Context, key: String) {
        // SPEC-v2.4 §1: the date-keyed ring rides the SAME choke points —
        // "TODAY" receipts can never drift from lifetime counters again
        when (key) {
            "stat_scanned" -> com.frugalshield.context.DayStats.bump(context, 0)
            "stat_blocked" -> com.frugalshield.context.DayStats.bump(context, 1)
        }
        plain(context).edit().putInt(key, plain(context).getInt(key, 0) + 1).apply()
    }

    fun counter(context: Context, key: String): Int = plain(context).getInt(key, 0)

    /** Convenience for screenshots/docs: provider preset ids in display order. */
    fun presetIds() = AiProviders.ALL.joinToString(",") { it.id }
}
