package com.frugalshield.online

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  OnlineScamAi — OpenAI-compatible chat-completions client
 * ─────────────────────────────────────────────────────────────────────────────
 *  Works with ANY OpenAI-compatible /v1/chat/completions endpoint: OpenAI,
 *  Groq, Together, OpenRouter, Mistral, local llama.cpp/LM Studio servers…
 *
 *  SECURITY CONTRACT
 *  - The API key lives ONLY in the Android Keystore (EncryptedSharedPreferences
 *    style via KeyStoreHelper); it is never logged, never in backups
 *    (allowBackup=false in the manifest), never in analytics (there are none).
 *  - Only the message TEXT is sent — plus a minimal system prompt. No contacts,
 *    no package names, no notification metadata beyond the sender label the
 *    user already sees.
 *  - Enforced timeouts, no redirects to arbitrary hosts, response size cap.
 */

import android.util.Log
import org.json.JSONArray
import com.frugalshield.sys.VllmSr
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import javax.net.ssl.HttpsURLConnection

data class OnlineVerdict(
    val isScam: Boolean,
    val category: String,       // one of the 6 model categories, or OTHER
    val confidence: Float,      // 0..1
    val explanation: String,    // one-line why, in the request locale
    val latencyMs: Long,
    val model: String,
)

object OnlineScamAi {
    private const val TAG = "OnlineScamAi"
    private const val TIMEOUT_CONNECT_MS = 8_000
    private const val TIMEOUT_READ_MS = 20_000
    private const val MAX_RESPONSE_BYTES = 1 shl 20 // 1 MiB safety cap

    // Category vocabulary shared with the on-device model (training/CATEGORIES).
    private val CATEGORY_TOKENS = listOf(
        "BENIGN", "DIGITAL_ARREST_COERCION", "UPI_COLLECT_AND_QR_TRAP",
        "KYC_IMPERSONATION", "PARCEL_CUSTOMS_FRAUD", "INVESTMENT_JOB_LURE",
    )

    /**
     * Ask an OpenAI-compatible endpoint whether [messageText] is a scam.
     * Returns null on ANY failure (network, auth, malformed JSON, timeout) —
     * callers treat null as "online unavailable" and fall back on-device.
     */
    fun classify(
        config: AiEndpointConfig,
        messageText: String,
        senderLabel: String?,
    ): OnlineVerdict? {
        val started = System.currentTimeMillis()
        val body = buildRequestJson(config, messageText, senderLabel) // content redacted inside buildRequestJson
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(config.baseUrl.trimEnd('/') + "/chat/completions")
            if (!transportOk(url, config.allowInsecure)) {
                Log.w(TAG, "endpoint rejected: non-https public host")
                return null
            }
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_CONNECT_MS
                readTimeout = TIMEOUT_READ_MS
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer ${config.apiKey}")
                // security: no redirect hopping to arbitrary hosts
                instanceFollowRedirects = false
            }
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            if (code != 200) {
                Log.w(TAG, "endpoint returned HTTP $code")
                null
            } else {
                val text = readCapped(conn) ?: return null
                parseVerdict(text, config.model)
            }
        } catch (t: Throwable) {
            Log.w(TAG, "online classify failed: ${t.javaClass.simpleName}")
            null
        } finally {
            conn?.disconnect()
        }
    }

    /** Lightweight reachability+auth probe for the Settings "test connection". */
    fun ping(config: AiEndpointConfig): Boolean {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(config.baseUrl.trimEnd('/') + "/models")
            if (!transportOk(url, config.allowInsecure)) return false
            conn = url.openConnection() as HttpURLConnection
            conn.connectTimeout = TIMEOUT_CONNECT_MS
            conn.readTimeout = TIMEOUT_READ_MS
            conn.instanceFollowRedirects = false   // same no-redirect contract as classify
            conn.setRequestProperty("Authorization", "Bearer ${config.apiKey}")
            conn.responseCode == 200
        } catch (t: Throwable) {
            Log.w(TAG, "ping failed: ${t.javaClass.simpleName}"); false
        } finally {
            conn?.disconnect()
        }
    }

    // ── internals ─────────────────────────────────────────────────────────────

    private fun buildRequestJson(config: AiEndpointConfig, text: String, sender: String?): String {
        val sys = """
            You are a scam-detection engine for Indian users. Classify the message.
            Reply with ONLY a JSON object, no markdown:
            {"is_scam": true/false, "category": "BENIGN" | "DIGITAL_ARREST_COERCION" |
             "UPI_COLLECT_AND_QR_TRAP" | "KYC_IMPERSONATION" | "PARCEL_CUSTOMS_FRAUD" |
             "INVESTMENT_JOB_LURE",
             "confidence": 0.0-1.0, "why": "<one short line, same language as the message>"}
            Hard rules: OTPs and real bank debit/credit alerts are BENIGN. A family
            member casually asking for money is BENIGN. Threats of "digital arrest",
            fake police/CBI/customs calls, KYC-expiry links, UPI collect requests from
            strangers, parcel-customs payment demands are scams.
        """.trimIndent()
        val user = buildString {
            // privacy law: PII (phones/OTPs/VPAs/URLs) is redacted BEFORE egress —
            // the model needs patterns, not identities (v2.1.0 audit B4)
            if (!sender.isNullOrBlank()) append("Sender: ${VllmSr.redact(sender)}\n")
            append("Message: ${VllmSr.redact(text)}")
        }
        return JSONObject().apply {
            put("model", config.model)
            put("temperature", 0.0)
            put("max_tokens", 120)
            put("response_format", JSONObject().put("type", "json_object"))
            put("messages", JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", sys))
                put(JSONObject().put("role", "user").put("content", user))
            })
        }.toString()
    }

    private fun parseVerdict(responseBody: String, model: String): OnlineVerdict? = try {
        val content = JSONObject(responseBody)
            .getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
        // tolerate models that wrap JSON in ```json fences
        val json = content.trim().removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
        val v = JSONObject(json)
        val cat = v.optString("category", "OTHER").uppercase().replace(' ', '_')
        OnlineVerdict(
            isScam = v.optBoolean("is_scam", false),
            category = if (cat in CATEGORY_TOKENS) cat else "OTHER",
            confidence = v.optDouble("confidence", 0.5).toFloat().coerceIn(0f, 1f),
            explanation = v.optString("why", ""),
            latencyMs = 0L,
            model = model,
        )
    } catch (t: Throwable) {
        Log.w(TAG, "parse failed: ${t.javaClass.simpleName}"); null
    }

    private fun readCapped(conn: HttpURLConnection): String? = try {
        val sb = StringBuilder()
        BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { r ->
            var total = 0
            while (true) {
                val line = r.readLine() ?: break
                total += line.length + 1
                if (total > MAX_RESPONSE_BYTES) return null
                sb.append(line)
            }
        }
        sb.toString()
    } catch (t: Throwable) {
        null
    }

    /**
     * Non-TLS endpoints are allowed ONLY for loopback / RFC1918 private hosts
     * (your own PC or LAN server). Plaintext to a public host is always
     * rejected: an API key must never cross the internet unencrypted.
     */
    private fun isPrivateHost(url: URL): Boolean {
        val host = url.host ?: return false
        if (host == "localhost") return true
        val addr = try { java.net.InetAddress.getByName(host).address } catch (t: Throwable) { return false }
        if (addr.size == 4) {
            val o0 = addr[0].toInt() and 0xFF; val o1 = addr[1].toInt() and 0xFF
            return o0 == 127 || o0 == 10 ||
                (o0 == 192 && o1 == 168) || (o0 == 172 && o1 in 16..31)
        }
        if (addr.size == 16) {
            // ::1
            return addr.copyOfRange(0, 15).all { it == 0.toByte() } && addr[15] == 1.toByte()
        }
        return false
    }

    /** Guard shared by classify/ping: reject unsafe transport. */
    private fun transportOk(url: URL, allowInsecure: Boolean): Boolean =
        url.protocol.equals("https", ignoreCase = true) ||
            (allowInsecure && url.protocol.equals("http", ignoreCase = true) && isPrivateHost(url))
}
