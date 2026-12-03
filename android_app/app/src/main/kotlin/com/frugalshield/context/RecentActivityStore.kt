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
    private const val MAX_ENTRIES = 20

    data class Entry(
        val timestampMs: Long,
        val category: String,   // verdict category / rule reason token
        val source: String,     // "rules" | "on-device int4" | online model name | "fallback"
        val isScam: Boolean,
    )

    fun append(context: Context, category: String, source: String, isScam: Boolean) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val entries = readAll(context).toMutableList()
        entries.add(Entry(System.currentTimeMillis(), category, source, isScam))
        // ring: keep the newest MAX_ENTRIES
        val trimmed = entries.takeLast(MAX_ENTRIES)
        prefs.edit().putString(KEY, trimmed.joinToString(";") { serialize(it) }).apply()
    }

    fun readAll(context: Context): List<Entry> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return emptyList()
        return raw.split(";")
            .filter { it.isNotBlank() }
            .mapNotNull { deserialize(it) }
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY).apply()
    }

    private fun serialize(e: Entry): String =
        "${e.timestampMs},${e.category},${e.source},${if (e.isScam) 1 else 0}"

    private fun deserialize(row: String): Entry? {
        val p = row.split(",")
        // v2.2.0: category/source may contain commas (URL reasons) — first
        // field is ts, LAST is the scam byte, the middle joins back
        if (p.size < 4) return null
        val ts = p.first().toLongOrNull() ?: return null
        val scam = p.last() == "1"
        val category = p[1]
        val source = p.drop(2).dropLast(1).joinToString(",")
        return Entry(ts, category, source, scam)
    }
}
