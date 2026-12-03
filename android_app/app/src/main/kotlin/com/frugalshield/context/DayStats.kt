package com.frugalshield.context

import android.content.Context

/**
 * DayStats — date-keyed counter ring (SPEC-v2.4 §1, HAAFTE KA HISAAB).
 *
 * The v2.3 receipts said TODAY and meant SINCE-INSTALL — a receipt product
 * that mislabels its window is exactly the fiction this project keeps
 * killing. One compact ring: "date|scanned|blocked|rupees" rows, 30 days
 * kept, pruned on every write. All bumps ride the EXISTING choke points
 * (KeyStoreHelper.bumpCounter / ShieldStore.addRupees) — no new scan path.
 */
object DayStats {

    private const val KEY = "ds_ring"
    private const val MAX_DAYS = 30
    private const val MS_DAY = 86_400_000L

    data class Day(val date: String, val scanned: Int, val blocked: Int, val rupees: Int)

    fun today(): String =
        java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())

    fun read(context: Context): MutableList<Day> {
        val raw = context.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return mutableListOf()
        return raw.split("|").filter { it.isNotBlank() }.mapNotNull {
            val p = it.split(":")
            if (p.size < 4) return@mapNotNull null
            Day(p[0], p[1].toIntOrNull() ?: 0, p[2].toIntOrNull() ?: 0, p[3].toIntOrNull() ?: 0)
        }.toMutableList()
    }

    fun bump(context: Context, field: Int) {  // 0=scanned, 1=blocked
        if (field !in 0..1) return
        write(context, field, 1)
    }

    fun bumpRupees(context: Context, amount: Int) {
        if (amount <= 0) return
        write(context, 2, amount)
    }

    private fun write(context: Context, field: Int, delta: Int) {
        val prefs = context.getSharedPreferences("frugalshield", Context.MODE_PRIVATE)
        val rows = read(context)
        val t = today()
        val i = rows.indexOfFirst { it.date == t }
        if (i < 0) {
            rows.add(Day(t, if (field == 0) 1 else 0, if (field == 1) 1 else 0, if (field == 2) delta else 0))
        } else {
            val d = rows[i]
            rows[i] = when (field) {
                0 -> d.copy(scanned = d.scanned + delta)
                1 -> d.copy(blocked = d.blocked + delta)
                else -> d.copy(rupees = d.rupees + delta)
            }
        }
        val cutoff = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            .format(java.util.Date(System.currentTimeMillis() - MAX_DAYS * MS_DAY))
        val kept = rows.filter { it.date >= cutoff }
        prefs.edit().putString(KEY, kept.joinToString("|") { "${it.date}:${it.scanned}:${it.blocked}:${it.rupees}" }).apply()
    }

    /** Aggregate over the last [days] calendar days (1 = today only). */
    fun last(context: Context, days: Long): Day {
        val cutoff = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
            .format(java.util.Date(System.currentTimeMillis() - (days - 1) * MS_DAY))
        val rows = read(context).filter { it.date >= cutoff }
        return Day(today(), rows.sumOf { it.scanned }, rows.sumOf { it.blocked }, rows.sumOf { it.rupees })
    }
}
