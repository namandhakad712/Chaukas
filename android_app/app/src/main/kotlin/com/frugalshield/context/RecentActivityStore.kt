package com.frugalshield.context

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  RecentActivityStore — on-device, privacy-safe activity ring buffer
 * ─────────────────────────────────────────────────────────────────────────────
 *  Records the last N shield verdicts (timestamp, category, source, scam flag)
 *  for the Home "Recent activity" list. NEVER stores message content, sender,
 *  or addresses — only the judgment. Stays inside the app's private
 *  SharedPreferences; nothing is ever uploaded.
 *
 *  Storage layout (one CSV-ish row per entry, newest last):
 *    key "recent_activity" -> "ts,category,source,isScam;ts,category,source,isScam;..."
 *  Trimming happens on every append (ring of 20).
 */

import android.content.Context

object RecentActivityStore {

    private const val PREFS = "frugalshield"
    private const val KEY = "recent_activity"
    private const val TITLES_KEY = "inbox_titles"   // SPEC-v2.3 §3: titles live in a
    private const val TITLES_MAX = 200              // SEPARATE store — the row format
    private const val MAX_ENTRIES = 200             // (and its "no content" promise)
                                                    // stays untouched; kill-switch
                                                    // pref "inbox_ledger" gates titles.

    data class Entry(
        val timestampMs: Long,
        val category: String,   // verdict category / rule reason token
        val source: String,     // "rules" | "on-device int4" | online model name | "fallback"
        val isScam: Boolean,
    )

    fun append(context: Context, category: String, source: String, isScam: Boolean, title: String? = null) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val entries = readAll(context).toMutableList()
        val ts = System.currentTimeMillis()
        entries.add(Entry(ts, category, source, isScam))
        val trimmed = entries.takeLast(MAX_ENTRIES)
        prefs.edit().putString(KEY, trimmed.joinToString(";") { serialize(it) }).apply()
        if (title != null && prefs.getBoolean("inbox_ledger", true)) {
            val titles = readTitles(context).toMutableMap()
            titles[ts.toString()] = title.take(80)
            prefs.edit().putString(TITLES_KEY,
                titles.entries.toList().takeLast(TITLES_MAX).joinToString(";") { "${it.key}=${it.value.replace(";", " ")}" }
            ).apply()
        }
    }

    /** Title metadata (contact-name-level, shade-visible only). Keyed by row ts. */
    fun readTitles(context: Context): Map<String, String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(TITLES_KEY, null) ?: return emptyMap()
        return raw.split(";").filter { "=" in it }.associate {
            val i = it.indexOf("="); it.substring(0, i) to it.substring(i + 1)
        }
    }

    fun pruneTitles(context: Context, keepTs: Set<String>) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val titles = readTitles(context).filterKeys { it in keepTs }
        prefs.edit().putString(TITLES_KEY,
            titles.entries.joinToString(";") { "${it.key}=${it.value.replace(";", " ")}" }).apply()
    }

    fun readAll(context: Context): List<Entry> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return emptyList()
        return raw.split(";")
            .filter { it.isNotBlank() }
            .mapNotNull { deserialize(it) }
    }

    // ── inbox-lite: the user's final word + undoable blocks ──
    /** NOT-A-SCAM correction: silences this sender's alerts for 30 days. */
    fun addCorrection(context: Context, address: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putLong("correction_" + address.lowercase(), System.currentTimeMillis()).apply()
    }

    fun correctionAge(context: Context, address: String): Long =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getLong("correction_" + address.lowercase(), 0L)

    /** Blocked senders still inside the 24h undo window (addr → ts). */
    fun recentBlocks(context: Context): Map<String, Long> {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        return p.all.filterKeys { it.startsWith("recent_block_") }
            .mapNotNull { (k, v) ->
                val addr = k.removePrefix("recent_block_")
                val ts = (v as? Long) ?: return@mapNotNull null
                if (now - ts > 24L * 3600 * 1000) { p.edit().remove(k).apply(); null }
                else addr to ts
            }.toMap()
    }

    fun undoRecentBlock(context: Context, address: String) {
        com.frugalshield.filter.BlockSenderStore.unblock(context, null, address)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .remove("recent_block_" + address.lowercase()).apply()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY).apply()
    }

    internal fun serialize(e: Entry): String {
        // v2.3.0: fields are URL-encoded — commas in a reason/category can no
        // longer shift the row (the join-back only guarded source). Legacy
        // plain rows decode untouched (decode only when "%" present, so the
        // "+" in legacy "+91…" sources is never mangled).
        // QA round-3 P1-1: URLEncoder emits '+' for spaces and the %-guard
        // then refused to decode — "on-device int4" shipped as
        // "on-device+int4" on every neural verdict. Spaces become %20.
        val c = java.net.URLEncoder.encode(e.category, "UTF-8").replace("+", "%20")
        val src = java.net.URLEncoder.encode(e.source, "UTF-8").replace("+", "%20")
        return "${e.timestampMs},$c,$src,${if (e.isScam) 1 else 0}"
    }

    private fun undecode(token: String): String =
        if (token.contains("%")) java.net.URLDecoder.decode(token, "UTF-8") else token

    internal fun deserialize(row: String): Entry? {
        val p = row.split(",")
        // legacy rows: first field is ts, LAST is the scam byte, middle joins back
        if (p.size < 4) return null
        val ts = p.first().toLongOrNull() ?: return null
        val scam = p.last() == "1"
        val category = undecode(p[1])
        val source = undecode(p.drop(2).dropLast(1).joinToString(","))
        return Entry(ts, category, source, scam)
    }
}
