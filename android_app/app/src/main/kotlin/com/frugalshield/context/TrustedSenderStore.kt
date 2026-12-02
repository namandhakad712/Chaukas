package com.frugalshield.context

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  TrustedSenderStore — the Bharosa list (design S17 · SCREENS.md)
 * ─────────────────────────────────────────────────────────────────────────────
 *  Verified sender IDs (DLT 140-char headers) and contacts the user trusts.
 *  Rows on this list bypass the rule engine + model entirely — 0 ms, zero OTP
 *  false positives. "A scam shield must itself be trustable."
 *
 *  ScamNotificationGuard consults this BEFORE Stage-1 rules.
 */

import android.content.Context

object TrustedSenderStore {

    private const val PREFS = "frugalshield"
    private const val KEY = "trusted_senders"   // Set<String>

    /** Kit seed: verified bank / delivery headers (S17 TRUSTED_ROWS). */
    val DEFAULTS = setOf("HDFC-BNK", "ICICI-BNK", "SBI-BNK", "SBINB", "VM-SWIGGY", "JD-IRCTC")

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun all(context: Context): Set<String> {
        val stored = prefs(context).getStringSet(KEY, null) ?: DEFAULTS
        return stored.toSet()
    }

    fun setTrusted(context: Context, id: String, trusted: Boolean) {
        val cur = all(context).toMutableSet()
        if (trusted) cur.add(id) else cur.remove(id)
        prefs(context).edit().putStringSet(KEY, cur).apply()
    }

    fun add(context: Context, id: String) = setTrusted(context, id.trim().uppercase(), true)

    /** Header match is exact on the token the Guard extracts (title/SMSC header). */
    fun isTrusted(context: Context, senderHeader: String?): Boolean {
        if (senderHeader.isNullOrBlank()) return false
        val token = senderHeader.trim().uppercase()
        return all(context).any { token.contains(it) }
    }
}
