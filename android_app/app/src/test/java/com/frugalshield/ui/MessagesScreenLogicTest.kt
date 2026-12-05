package com.frugalshield.ui

import com.frugalshield.context.RecentActivityStore
import com.frugalshield.ui.MessagesLedger.Band
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM logic tests for the MESSAGES chat ledger (v2.7.0) — no Android
 * framework in the paths under test. The laws verified here:
 *   · bandOf boundaries (<25 SAFE · <75 SUSPECT · ≥75 SCAM)
 *   · implied pipeline scores (95 / 72 / 60 / 50 / 2 / dial-floor 60)
 *   · verdict badge truth vs %-chip band
 *   · NEWEST AT BOTTOM ordering
 *   · ALL/SAFE/SUSPECT/SCAM filter semantics
 *   · count chip, % label and filter-aware empty state
 */
class MessagesScreenLogicTest {

    private fun e(ts: Long, category: String, source: String, isScam: Boolean) =
        RecentActivityStore.Entry(ts, category, source, isScam)

    // ── bandOf boundaries ────────────────────────────────────────────────

    @Test
    fun band_zero_is_safe() {
        assertEquals(Band.SAFE, MessagesLedger.bandOf(0))
    }

    @Test
    fun band_boundaries_24_25_74_75() {
        assertEquals(Band.SAFE, MessagesLedger.bandOf(24))
        assertEquals(Band.SUSPECT, MessagesLedger.bandOf(25))
        assertEquals(Band.SUSPECT, MessagesLedger.bandOf(74))
        assertEquals(Band.SCAM, MessagesLedger.bandOf(75))
    }

    @Test
    fun band_top_and_coercion_never_crash() {
        assertEquals(Band.SCAM, MessagesLedger.bandOf(100))
        assertEquals(Band.SAFE, MessagesLedger.bandOf(-5))    // coerced to 0
        assertEquals(Band.SCAM, MessagesLedger.bandOf(150))   // coerced to 100
    }

    // ── implied pipeline scores (the REAL numbers each path uses) ────────

    @Test
    fun rules_hit_scores_95() {
        val score = MessagesLedger.impliedScore(e(1L, "MALICIOUS_LINK", "rules", true))
        assertEquals(95, score)
        assertEquals(Band.SCAM, MessagesLedger.bandOf(score))
    }

    @Test
    fun rules_only_priors_score_72() {
        val score = MessagesLedger.impliedScore(e(1L, "DIGITAL_ARREST_COERCION", "rules-only", true))
        assertEquals(72, score)
        assertEquals(Band.SUSPECT, MessagesLedger.bandOf(score))
    }

    @Test
    fun fallback_scores_60() {
        assertEquals(60, MessagesLedger.impliedScore(e(1L, "RULE_FALLBACK", "rules", true)))
        assertEquals(60, MessagesLedger.impliedScore(e(1L, "RULE_FALLBACK", "on-device int4", false)))
    }

    @Test
    fun unavailable_scores_50() {
        val score = MessagesLedger.impliedScore(e(1L, "UNKNOWN", "none", false))
        assertEquals(50, score)
        assertEquals(Band.SUSPECT, MessagesLedger.bandOf(score))
    }

    @Test
    fun benign_scores_2() {
        assertEquals(2, MessagesLedger.impliedScore(e(1L, "BENIGN", "rules", false)))
        assertEquals(2, MessagesLedger.impliedScore(e(1L, "BENIGN", "on-device int4", false)))
    }

    @Test
    fun corrected_scores_2() {
        assertEquals(2, MessagesLedger.impliedScore(e(1L, "USER_CORRECTED", "correction", false)))
    }

    @Test
    fun neural_scam_sits_at_dial_floor_60() {
        // no probability is stored; a neural scam verdict had to cross the
        // EngineDial BALANCED threshold (0.60) — the honest floor is 60
        val score = MessagesLedger.impliedScore(e(1L, "UPI_COLLECT_AND_QR_TRAP", "on-device int4", true))
        assertEquals(60, score)
        assertEquals(Band.SUSPECT, MessagesLedger.bandOf(score)) // chip amber, badge still SCAM
    }

    @Test
    fun online_model_scam_sits_at_dial_floor_60() {
        assertEquals(60, MessagesLedger.impliedScore(e(1L, "IMPERSONATION_URGENCY", "sysone-7b", true)))
    }

    // ── verdict badge truth (badge ≠ chip band, by design) ───────────────

    @Test
    fun scam_verdict_badges_scam_band() {
        assertEquals(Band.SCAM, MessagesLedger.verdictOf(e(1L, "MALICIOUS_LINK", "rules", true)))
        assertEquals(Band.SCAM, MessagesLedger.verdictOf(e(1L, "UPI_COLLECT_AND_QR_TRAP", "on-device int4", true)))
    }

    @Test
    fun benign_and_corrected_badge_safe() {
        assertEquals(Band.SAFE, MessagesLedger.verdictOf(e(1L, "BENIGN", "rules", false)))
        assertEquals(Band.SAFE, MessagesLedger.verdictOf(e(1L, "USER_CORRECTED", "correction", false)))
    }

    @Test
    fun unknown_and_fallback_badge_suspect() {
        // unjudged rows must never pretend to be SAFE
        assertEquals(Band.SUSPECT, MessagesLedger.verdictOf(e(1L, "UNKNOWN", "none", false)))
        assertEquals(Band.SUSPECT, MessagesLedger.verdictOf(e(1L, "RULE_FALLBACK", "rules", false)))
    }

    @Test
    fun chip_band_matches_band_of_score_for_every_real_path() {
        // 95 → SCAM · 72/60/50 → SUSPECT · 2 → SAFE — the chip colour law
        assertEquals(Band.SCAM, MessagesLedger.bandOf(95))
        assertEquals(Band.SUSPECT, MessagesLedger.bandOf(72))
        assertEquals(Band.SUSPECT, MessagesLedger.bandOf(60))
        assertEquals(Band.SUSPECT, MessagesLedger.bandOf(50))
        assertEquals(Band.SAFE, MessagesLedger.bandOf(2))
    }

    // ── ordering: NEWEST AT BOTTOM ───────────────────────────────────────

    @Test
    fun newest_at_bottom_ascending_order() {
        val shuffled = listOf(
            e(3_000L, "BENIGN", "rules", false),
            e(1_000L, "MALICIOUS_LINK", "rules", true),
            e(2_000L, "UNKNOWN", "none", false),
        )
        val bubbles = MessagesLedger.bubbles(shuffled, emptyMap())
        assertEquals(3, bubbles.size)
        assertEquals(1_000L, bubbles[0].timestampMs)
        assertEquals(2_000L, bubbles[1].timestampMs)
        assertEquals(3_000L, bubbles[2].timestampMs)
        assertEquals(3_000L, bubbles.last().timestampMs) // newest = last item
    }

    @Test
    fun titles_fall_back_to_category_when_missing() {
        val bubbles = MessagesLedger.bubbles(
            listOf(e(1_000L, "MALICIOUS_LINK", "rules", true)),
            mapOf("1000" to "HDFC-BNK"),
        )
        assertEquals("HDFC-BNK", bubbles[0].sender)
        val fallback = MessagesLedger.bubbles(
            listOf(e(2_000L, "MALICIOUS_LINK", "rules", true)),
            emptyMap(),
        )
        assertEquals("MALICIOUS_LINK", fallback[0].sender)
    }

    @Test
    fun bubbles_carry_engine_provenance_and_headline() {
        val bubbles = MessagesLedger.bubbles(
            listOf(e(1_000L, "DIGITAL_ARREST_COERCION", "rules", true)),
            emptyMap(),
        )
        assertEquals("rules", bubbles[0].engine)
        assertEquals("DIGITAL_ARREST_COERCION", bubbles[0].category)
        assertNotEquals("DIGITAL_ARREST_COERCION", bubbles[0].headline) // Hinglish, not a raw token
        assertTrue(bubbles[0].basis.isNotBlank())
    }

    // ── filter semantics (ALL / SAFE / SUSPECT / SCAM) ───────────────────

    private fun sampleEntries() = listOf(
        e(1_000L, "MALICIOUS_LINK", "rules", true),          // SCAM verdict
        e(2_000L, "BENIGN", "rules", false),                 // SAFE
        e(3_000L, "UNKNOWN", "none", false),                 // SUSPECT (unjudged)
        e(4_000L, "UPI_COLLECT_AND_QR_TRAP", "on-device int4", true), // SCAM
    )

    @Test
    fun filter_all_keeps_everything_including_unknown_values() {
        val bubbles = MessagesLedger.bubbles(sampleEntries(), emptyMap())
        assertEquals(4, bubbles.filter { MessagesLedger.passes("ALL", it) }.size)
        assertEquals(4, bubbles.filter { MessagesLedger.passes("GARBAGE", it) }.size) // unknown filter passes all
    }

    @Test
    fun filter_scam_keeps_only_scam_verdicts() {
        val shown = MessagesLedger.bubbles(sampleEntries(), emptyMap())
            .filter { MessagesLedger.passes("SCAM", it) }
        assertEquals(2, shown.size)
        assertTrue(shown.all { it.verdict == Band.SCAM })
    }

    @Test
    fun filter_safe_excludes_suspect_and_scam() {
        val shown = MessagesLedger.bubbles(sampleEntries(), emptyMap())
            .filter { MessagesLedger.passes("SAFE", it) }
        assertEquals(1, shown.size)
        assertEquals(Band.SAFE, shown[0].verdict)
    }

    @Test
    fun filter_suspect_catches_unjudged_rows() {
        val shown = MessagesLedger.bubbles(sampleEntries(), emptyMap())
            .filter { MessagesLedger.passes("SUSPECT", it) }
        assertEquals(1, shown.size)
        assertEquals("UNKNOWN", shown[0].category)
    }

    // ── count chip · % label · empty state ───────────────────────────────

    @Test
    fun count_label_shows_shown_over_total() {
        assertEquals("7/20", MessagesLedger.countLabel(7, 20))
        assertEquals("0/0", MessagesLedger.countLabel(0, 0))
    }

    @Test
    fun pct_label_is_bold_number_with_percent() {
        assertEquals("95%", MessagesLedger.pctLabel(95))
        assertEquals("2%", MessagesLedger.pctLabel(2))
        assertEquals("100%", MessagesLedger.pctLabel(999)) // coerced
    }

    @Test
    fun empty_state_is_filter_aware() {
        val all = MessagesLedger.emptyHeadline("ALL")
        val scam = MessagesLedger.emptyHeadline("SCAM")
        val suspect = MessagesLedger.emptyHeadline("SUSPECT")
        val safe = MessagesLedger.emptyHeadline("SAFE")
        assertNotEquals(all, scam)
        assertNotEquals(all, suspect)
        assertNotEquals(all, safe)
        // every line is user-facing Hinglish — never blank, never a raw token
        listOf(all, scam, suspect, safe).forEach { assertTrue(it.isNotBlank()) }
    }

    @Test
    fun judgment_headline_is_hinglish_not_a_raw_token() {
        val known = MessagesLedger.judgmentHeadline("DIGITAL_ARREST_COERCION", true)
        assertNotEquals("DIGITAL_ARREST_COERCION", known)
        assertTrue(known.isNotBlank())
        // unmapped junk degrades honestly, never to a blank bubble
        assertTrue(MessagesLedger.judgmentHeadline("WEIRD_TOKEN", true).isNotBlank())
        assertTrue(MessagesLedger.judgmentHeadline("WEIRD_TOKEN", false).isNotBlank())
    }
}
