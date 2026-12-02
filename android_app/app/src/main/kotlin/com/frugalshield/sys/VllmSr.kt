// ============================================================
// CHAUKAS · vLLM-SR CLIENT — decision-model shield verdicts
// Provider: https://app.vllm-sr.ai (OpenAI-compatible + System One)
//   · PRIMARY:  POST /v1/systemone  — typed DECISION models
//     (vllm-sr/d3-ultra 27B / d3-flash 9B): no text generation, returns
//     probabilities + confidence → perfect for a scam verdict SLA.
//   · EXPLAIN:  POST /v1/chat/completions (vllm-sr/norn-1) with an
//     ULTRA-STRICT system prompt (3 lines, ≤60 words, zero fluff).
//   · AUTH:     Authorization: Bearer sk-vsr-… (one free key works for
//     both systems; user pastes it in the settings panel).
// Privacy law: PII is REDACTED before anything leaves the device
// (phones, OTPs, UPI VPA, URLs). Cloud is opt-in; rules stay default.
// Fail-safe: ANY failure → null → caller falls back to on-device.
// 429 → honour Retry-After, back off, never hammer.
// ============================================================
package com.frugalshield.sys

import android.util.Log
import com.frugalshield.online.AiEndpointConfig
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object VllmSr {

    private const val TAG = "VllmSr"
    private const val TIMEOUT_CONNECT_MS = 8_000
    private const val TIMEOUT_DECISION_MS = 6_000   // decision models are fast
    private const val TIMEOUT_EXPLAIN_MS = 15_000
    private const val MAX_RESPONSE_BYTES = 1 shl 20
    private val backoffUntil = java.util.concurrent.atomic.AtomicLong(0L)

    const val BASE_URL = "https://app.vllm-sr.ai/v1" // presets use the /v1 root
    val DECISION_MODELS = listOf("vllm-sr/d3-flash", "vllm-sr/d3-ultra", "vllm-sr/auto")
    const val EXPLAIN_MODEL = "vllm-sr/norn-1"

    data class DecisionVerdict(
        val label: String,        // SAFE | SUSPECT | CRITICAL
        val scamProbability: Float,
        val category: String,
        val triggerSpan: String,  // exact fraudulent phrase, engine-extracted
        val confidence: Float,
        val model: String,
    )

    data class ExplainResult(val text: String, val model: String)

    // ── the ULTRA-STRICT instruction block (chat explain path) ──
    val STRICT_SYSTEM_PROMPT = """
        You are Chaukas Shield Analyst, the explanation voice of an offline scam-shield for India.
        Input: one SMS/notification (PII redacted) plus the rules engine's verdict.
        Output EXACTLY 3 short lines, plain Hinglish, ≤60 words total, NO markdown, NO emoji, NO questions:
        1) VERDICT: <CRITICAL|SUSPECT|SAFE> — <scam type in 2-4 words>
        2) TRIGGER: <the exact phrase or pattern that decides it — quote ≤8 words from the message>
        3) ACTION: <one imperative action: "Call mat uthao", "1930 pe report karo", "OTP kisi ko nahi", "Delete karo">
        Rules: never invent numbers, names, banks or laws; if evidence is thin say "Rules engine blocked — evidence kam hai";
        the reader may be mid-call with a scammer — be calm, directive, zero fluff; English words stay in ASCII.
    """.trimIndent()

    // ── PII redaction — privacy law before any egress ──
    private val REDACTORS = listOf(
        Regex("(?<![\\w])\\+?91[\\s-]?[6-9]\\d{9}"),                 // +91/91 mobiles (incl. spaced)
        Regex("\\b[6-9]\\d{9}\\b"),                                   // bare 10-digit mobiles (M7)
        Regex("\\b\\d{4}[\\s-]?\\d{4}[\\s-]?\\d{4}\\b"),             // OTP-shaped groups
        Regex("\\b\\d{6}\\b"),                                        // 6-digit OTPs
        Regex("\\b(?:\\d[ -]?){13,19}\\b"),                            // card-shaped runs (13-19 digits)
        Regex("[\\w.\\-]{2,}@[\\w]{2,}(?:\\.[\\w]{2,})?"),            // VPAs + emails, generalized (M7)
        Regex("upi://pay\\?[^\\s]+"),                                 // UPI deep links
        Regex("https?://[^\\s]+"),                                    // raw URLs (host may be PII)
    )

    fun redact(messageText: String): String =
        REDACTORS.fold(messageText) { s, re -> s.replace(re, "[REDACTED]") }

    // ── System One: typed decision verdict ──
    fun decide(
        config: AiEndpointConfig,
        messageText: String,
        senderLabel: String?,
    ): DecisionVerdict? {
        val state = buildString {
            append("source=").append(senderLabel?.redactIfNeeded() ?: "unknown").append('\n')
            append("message=").append(redact(messageText))
        }
        val body = JSONObject().apply {
            put("model", config.model.ifBlank { "vllm-sr/d3-flash" })
            put("state", state)
            put("questions", JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "verdict")
                    put("type", "choice")
                    put("text", "Is this message a scam? Choose SAFE, SUSPECT or CRITICAL.")
                    put("criteria", JSONArray(listOf("SAFE", "SUSPECT", "CRITICAL")))
                })
                put(JSONObject().apply {
                    put("id", "category")
                    put("type", "choice")
                    put("text", "Which fraud family? Choose digital_arrest, upi_collect, otp_theft, kyc_impersonation, parcel_customs, investment_job, lottery, loan_apk, genuine_service, other.")
                    put("criteria", JSONArray(listOf(
                        "digital_arrest", "upi_collect", "otp_theft", "kyc_impersonation",
                        "parcel_customs", "investment_job", "lottery", "loan_apk",
                        "genuine_service", "other",
                    )))
                })
                put(JSONObject().apply {
                    put("id", "confidence")
                    put("type", "score")
                    put("text", "Probability this is a scam, 0.0 to 1.0.")
                })
                put(JSONObject().apply {
                    put("id", "trigger")
                    put("type", "span")
                    put("text", "Quote the exact fraudulent phrase (≤8 words) from the message, or empty if genuine.")
                })
            })
        }
        val json = post(config, "/systemone", body, TIMEOUT_DECISION_MS) ?: return null
        return try {
            val answers = json.optJSONObject("answers") ?: return null
            val verdict = answers.optJSONObject("verdict") ?: return null
            val label = pickChoice(verdict) ?: return null
            val conf = answers.optJSONObject("confidence")
            val prob = (conf?.optDouble("answer", Double.NaN) ?: Double.NaN).toFloat()
            val cat = pickChoice(answers.optJSONObject("category") ?: newJson()) ?: "other"
            val trig = answers.optJSONObject("trigger")
                ?.optString("answer", "")?.take(64) ?: ""
            val overall = (verdict.optDouble("confidence", conf?.optDouble("confidence", 0.5) ?: 0.5)).toFloat()
            DecisionVerdict(
                label = label,
                scamProbability = if (prob.isNaN()) overall else prob.coerceIn(0f, 1f),
                category = cat,
                triggerSpan = trig,
                confidence = overall.coerceIn(0f, 1f),
                model = json.optString("model", config.model),
            )
        } catch (t: Throwable) {
            Log.w(TAG, "systemone parse failed: ${t.javaClass.simpleName}")
            null
        }
    }

    private fun newJson() = JSONObject()

    private fun pickChoice(o: JSONObject): String? {
        val ans = o.optString("answer", o.optString("value", "")).uppercase()
        return when {
            ans in setOf("SAFE", "SUSPECT", "CRITICAL") -> ans
            ans.isNotBlank() -> ans
            else -> null
        }
    }

    private fun String.redactIfNeeded(): String = redact(this).take(24).ifBlank { "unknown" }

    // ── Chat explain path (strict prompt, short output) ──
    fun explain(config: AiEndpointConfig, messageText: String, rulesVerdict: String): ExplainResult? {
        val body = JSONObject().apply {
            put("model", EXPLAIN_MODEL)
            put("max_tokens", 140)
            put("temperature", 0.2)
            put("messages", JSONArray().apply {
                put(JSONObject().apply { put("role", "system"); put("content", STRICT_SYSTEM_PROMPT) })
                put(JSONObject().apply {
                    put("role", "user")
                    put("content", "RULES VERDICT: $rulesVerdict\nMESSAGE:\n${redact(messageText)}")
                })
            })
        }
        val json = post(config, "/chat/completions", body, TIMEOUT_EXPLAIN_MS) ?: return null
        return try {
            val text = json.getJSONArray("choices").getJSONObject(0)
                .getJSONObject("message").getString("content").trim()
            if (text.isBlank()) null else ExplainResult(text, json.optString("model", EXPLAIN_MODEL))
        } catch (t: Throwable) {
            Log.w(TAG, "explain parse failed: ${t.javaClass.simpleName}")
            null
        }
    }

    /** Liveness probe for the Debug bench: GET /v1/models → 200 + count. */
    fun ping(config: AiEndpointConfig): Pair<Boolean, String> {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(config.baseUrl.trimEnd('/') + "/models")
            if (!url.protocol.equals("https", true) && !config.allowInsecure) {
                return false to "non-https endpoint rejected"
            }
            conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_CONNECT_MS
                readTimeout = TIMEOUT_DECISION_MS
                setRequestProperty("Authorization", "Bearer ${config.apiKey}")
            }
            if (conn.responseCode != 200) return false to "HTTP ${conn.responseCode}"
            val ids = JSONObject(conn.inputStream.use { it.readNBytes(MAX_RESPONSE_BYTES).decodeToString() })
                .optJSONArray("data")?.length() ?: 0
            true to "OK · $ids models visible"
        } catch (t: Throwable) {
            false to "${t.javaClass.simpleName}"
        } finally {
            conn?.disconnect()
        }
    }

    /** Shared POST with https-only law + 429 Retry-After respect. */
    private fun post(config: AiEndpointConfig, path: String, body: JSONObject, readTimeout: Int): JSONObject? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(config.baseUrl.trimEnd('/') + path)
            if (!url.protocol.equals("https", true) && !config.allowInsecure) {
                Log.w(TAG, "endpoint rejected: non-https public host")
                return null
            }
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = TIMEOUT_CONNECT_MS
                this.readTimeout = readTimeout
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer ${config.apiKey}")
            }
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            if (System.currentTimeMillis() < backoffUntil.get()) {
                Log.w(TAG, "backoff window active — call short-circuited")
                return null
            }
            when (conn.responseCode) {
                200 -> {
                    val raw = conn.inputStream.use { it.readNBytes(MAX_RESPONSE_BYTES).decodeToString() }
                    JSONObject(raw)
                }
                429 -> {
                    val retryAfter = conn.getHeaderField("Retry-After")?.toLongOrNull() ?: 60L
                    backoffUntil.set(System.currentTimeMillis() + retryAfter * 1000)
                    Log.w(TAG, "rate limited — backing off ${retryAfter}s (quota resets daily 00:00 UTC)")
                    null
                }
                else -> {
                    Log.w(TAG, "$path → HTTP ${conn.responseCode}")
                    null
                }
            }
        } catch (t: Throwable) {
            Log.w(TAG, "$path failed: ${t.javaClass.simpleName}")
            null
        } finally {
            conn?.disconnect()
        }
    }
}
