package com.frugalshield.filter

/*
 * ─────────────────────────────────────────────────────────────────────────────
 *  BlockSenderStore — the user's personal blocklist
 * ─────────────────────────────────────────────────────────────────────────────
 *  Written by the one-tap "Block" action on a scam alert. The rule engine
 *  consults it FIRST (before any other rule): a blocked sender/package is an
 *  instant Malicious verdict with zero pattern work.
 *
 *  Storage: plain SharedPreferences (not secrets; must survive Keystore wipes).
 *  Keys: "block_pkg:<packageName>" and "block_addr:<address>" (SMS sender /
 *  notification title-derived address, lowercased).
 */

import android.content.Context

object BlockSenderStore {

    private const val PREFS = "frugalshield_blocklist"

    private fun prefs(ctx: Context) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun block(ctx: Context, packageName: String?, address: String? = null) {
        val e = prefs(ctx).edit()
        packageName?.takeIf { it.isNotBlank() }?.let { e.putBoolean("block_pkg:$it", true) }
        address?.takeIf { it.isNotBlank() }?.let { e.putBoolean("block_addr:${it.lowercase()}", true) }
        e.apply()
    }

    fun unblock(ctx: Context, packageName: String?, address: String? = null) {
        val e = prefs(ctx).edit()
        packageName?.let { e.remove("block_pkg:$it") }
        address?.let { e.remove("block_addr:${it.lowercase()}") }
        e.apply()
    }

    fun isBlocked(ctx: Context, packageName: String?, address: String? = null): Boolean {
        val p = prefs(ctx)
        if (packageName != null && p.getBoolean("block_pkg:$packageName", false)) return true
        if (address != null && p.getBoolean("block_addr:${address.lowercase()}", false)) return true
        return false
    }

    fun blockedCount(ctx: Context): Int =
        prefs(ctx).all.keys.count { it.startsWith("block_") }

    /** Snapshot for Stage1RuleEngine (pure-function contract, no Context inside). */
    fun snapshot(ctx: Context): Set<String> = prefs(ctx).all.keys
}
