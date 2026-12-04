package com.frugalshield

import com.frugalshield.filter.Stage1RuleEngine
import com.frugalshield.ui.screens.formatRupeesLakh
import com.frugalshield.filter.Stage1Verdict
import com.frugalshield.ml.DecisionResult
import com.frugalshield.online.mapProviderCategory
import com.frugalshield.context.RecentActivityStore
import com.frugalshield.service.ScamNotificationGuard
import com.frugalshield.sys.VllmSr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM core-logic tests (v2.3.0) — no Android framework in the paths
 * under test: regex engine, PII redaction, category mapping, ledger
 * serialization, ₹ extraction. These are the laws the whole app leans on.
 */
class CoreLogicTest {

    // ── PII redaction (privacy law before any egress/cache key) ──

    @Test
    fun redact_strips_indian_mobiles() {
        val r = VllmSr.redact("Call +91 98765 43210 now or 9876543210")
        assertFalse("phone leaked", r.contains("9876543210") || r.contains("98765 43210"))
        assertTrue(r.contains("[REDACTED]"))
    }

    @Test
    fun redact_strips_otp_cards_vpa_urls() {
        assertTrue(VllmSr.redact("OTP is 483920").contains("[REDACTED]"))
        assertTrue(VllmSr.redact("pay to victim@okhdfc").contains("[REDACTED]"))
        assertTrue(VllmSr.redact("open https://evil.example/x").contains("[REDACTED]"))
        assertTrue(VllmSr.redact("upi://pay?pa=fraud@ybl&pn=x").contains("[REDACTED]"))
    }

    @Test
    fun redact_keeps_non_pii_words() {
        assertEquals("Hears 1000", VllmSr.redact("Hears 1000"))
    }

    // ── provider category → the SIX canonical families (QA re-audit blocker-2) ──

    @Test
    fun every_provider_category_maps_to_a_real_family() {
        val families = DecisionResult.CATEGORIES.toSet()
        listOf(
            "DIGITAL_ARREST", "DIGITAL_ARREST_COERCION", "UPI_COLLECT",
            "UPI_COLLECT_AND_QR_TRAP", "OTP_THEFT", "OTP_TRAP", "KYC_IMPERSONATION",
            "PARCEL_CUSTOMS", "PARCEL_CUSTOMS_FRAUD", "INVESTMENT_JOB",
            "INVESTMENT_JOB_LURE", "IMPERSONATION_URGENCY", "SOMETHING_UNMAPPED",
        ).forEach { tok ->
            val mapped = mapProviderCategory(tok)
            assertTrue("token $tok mapped to non-family '$mapped'", mapped in families)
        }
    }

    @Test
    fun unmapped_token_fails_toward_generic_pressure_never_other() {
        assertEquals("IMPERSONATION_URGENCY", mapProviderCategory("GARBAGE_TOKEN"))
    }

    // ── ₹ extraction (QA re-audit P2-21: the "Hears 1000" phantom receipt) ──

    @Test
    fun rupee_regex_catches_real_amounts() {
        val re = ScamNotificationGuard.RUPEE_REGEX
        assertEquals("1000", re.find("send ₹1000 now")?.groupValues?.get(1))
        assertEquals("1,50,000", re.find("Rs. 1,50,000 refund pending")?.groupValues?.get(1))
        assertEquals("500", re.find("rs 500 bhejo")?.groupValues?.get(1))
    }

    @Test
    fun rupee_regex_ignores_english_words_ending_in_rs() {
        assertNull(ScamNotificationGuard.RUPEE_REGEX.find("Hears 1000"))
        assertNull(ScamNotificationGuard.RUPEE_REGEX.find("hours 500"))
    }

    // ── ledger serialization (comma-safe join-back, v2.2 fix kept honest) ──

    @Test
    fun ledger_row_roundtrip_with_commas_in_category() {
        val e = RecentActivityStore.Entry(1_700_000_000_000L, "block_addr: a,b", "rules", true)
        val row = RecentActivityStore.serialize(e)
        val back = RecentActivityStore.deserialize(row)
        assertNotNull(back)
        assertEquals(e.timestampMs, back!!.timestampMs)
        assertEquals(e.category, back.category)
        assertEquals(e.source, back.source)
        assertEquals(true, back.isScam)
    }

    @Test
    fun ledger_row_roundtrip_with_space_bearing_source() {
        // QA round-3 P1-1 regression test: "on-device int4" must survive the
        // encode/undecode round-trip byte-exact, not "on-device+int4"
        val e = RecentActivityStore.Entry(1_700_000_000_100L, "OTP_TRAP", "on-device int4", true)
        val back = RecentActivityStore.deserialize(RecentActivityStore.serialize(e))
        assertNotNull(back)
        assertEquals("on-device int4", back!!.source)
    }

    @Test
    fun ledger_row_legacy_plus_sign_source_untouched() {
        // legacy rows carry a RAW "+91…" source — the undecode guard must
        // never turn that + into a space
        val back = RecentActivityStore.deserialize("1700000000000,OTP_TRAP,+91 98765 43210,1")
        assertNotNull(back)
        assertEquals("+91 98765 43210", back!!.source)
    }

    @Test
    fun ledger_row_keeps_legacy_four_field_format() {
        val back = RecentActivityStore.deserialize("1700000000000,OTP_TRAP,rules,1")
        assertNotNull(back)
        assertEquals("OTP_TRAP", back!!.category)
        assertEquals("rules", back.source)
        assertTrue(back.isScam)
    }

    @Test
    fun ledger_row_rejects_garbage() {
        assertNull(RecentActivityStore.deserialize("not-a-number,rules,1"))
        assertNull(RecentActivityStore.deserialize("1,2"))
    }

    // ── Stage-1 engine buckets (deterministic, no network, no model) ──

    @Test
    fun engine_dial_thresholds_pin_the_three_stops() {
        // SPEC-v2.4 §4: BALANCED must stay exactly the calibrated 0.60 —
        // the dial changes the operating point, never silently the default
        assertEquals(0.70f, com.frugalshield.ml.EngineDial.threshold("CALM"))
        assertEquals(0.60f, com.frugalshield.ml.EngineDial.threshold("BALANCED"))
        assertEquals(0.50f, com.frugalshield.ml.EngineDial.threshold("TENSE"))
        assertEquals(0.60f, com.frugalshield.ml.EngineDial.threshold("garbage"))
    }

    // ═══════════════ v2.5 WORST-CASE / FALLCASE BATTERY ═══════════════
    // Every input below is a real-world ugly case: the promise is the app
    // never crashes, never invents a verdict, and never flags nothing.

    @Test
    fun worstcase_langs_list_is_a_valid_selection_window() {
        // S03 integrity: 14 locales, unique BCP-47 tags, every row carries a
        // non-empty native name, the default (hi) is present
        val langs = com.frugalshield.ui.screens.LANGS
        assertEquals(14, langs.size)
        assertEquals(langs.size, langs.map { it.tag }.toSet().size)
        langs.forEach { assertTrue("native name empty for ${it.tag}", it.native.isNotBlank()) }
        assertTrue("default hi missing", langs.any { it.tag == "hi" })
    }

    @Test
    fun worstcase_format_rupees_edges_never_show_bare_number() {
        // 0, tiny, thousands, lakh, crore, negative junk — always ₹-prefixed
        val f = ::formatRupeesLakh
        for (n in intArrayOf(0, 5, 999, 1_000, 99_999, 100_000, 1_234_567, 99_999_999, -500)) {
            val out = f(n)
            assertTrue("no ₹ prefix for $n", out.startsWith("₹"))
        }
        assertEquals("₹0", f(0))
        assertEquals("₹999", f(999))
    }

    @Test
    fun worstcase_engine_dial_survives_messy_pref_values() {
        // persisted prefs can be anything: case, whitespace, stale junk —
        // every path must resolve to a real stop, never 0f or NaN
        val d = com.frugalshield.ml.EngineDial
        assertEquals(0.70f, d.threshold(" calm "))
        assertEquals(0.50f, d.threshold("TENSE\n"))
        assertEquals(0.60f, d.threshold(""))
        assertEquals(0.60f, d.threshold("SPEED"))
        d.ALL.forEach { stop -> assertTrue(d.threshold(stop) in 0.45f..0.75f) }
    }

    @Test
    fun worstcase_stage1_adversarial_inputs_never_crash_or_fabricate() {
        val engine = Stage1RuleEngine()
        // ugly but harmless: must stay BENIGN (no false positive on nothing)
        val benigns = listOf("", "   ", "hi", "ok thanks", "😂🙏💰🎉", "\u200b\u200b\u200b")
        benigns.forEach { t ->
            val v = engine.classify(t, null, null)
            assertTrue("harmless input flagged: '$t'", v is Stage1Verdict.Benign)
        }
        // ugly and malicious: must never pass as benign
        val malicious = listOf(
            "OTP 4532 bhejo http://otp-verify.example/now",           // OTP + URL
            "URGENT!!!!! ACCOUNT BLOCKED !!!! http://x.example/pay",  // caps scream + URL
            "\u200bVerify\u200b now http://kyc.example/xyz",         // zero-width evasion + URL
            "KYC expire — jaldi http://sbi-kyc.example/updt karo",     // Hinglish pressure + URL
        )
        malicious.forEach { t ->
            val v = engine.classify(t, null, null)
            assertTrue("malicious passed as benign: '$t'", v !is Stage1Verdict.Benign)
        }
        // extreme but neutral shapes: 10k chars, mixed-script, URL-only junk
        val extremes = listOf(
            "a".repeat(10_000),
            "Веrifу yоur ассоunt http://x.example",  // Cyrillic homoglyphs + URL
            "http://x.example",
        )
        extremes.forEach { t -> engine.classify(t, null, null) } // must not throw
    }

    @Test
    fun worstcase_stage1_sender_and_extra_fields_take_hostile_payloads() {
        // sender/extra come from the SMS database — hostile shapes must not crash
        val engine = Stage1RuleEngine()
        engine.classify("normal message", "\u0000\u007f junk", null)
        engine.classify("normal message", "x".repeat(5_000), null)
        engine.classify("normal message", null, "\ud83d\ude00".repeat(100))
        engine.classify("normal message", "", "")
    }

    @Test
    fun stage1_url_pressure_is_never_benign() {
        // QA re-audit finding: the Malicious bucket is narrower than a bare
        // URL — such text falls to NeedsNeural, where the rules-only priors
        // (urgency+url ≥ 2 signals) adjudicate SUSPECT. The LAW: never Benign.
        val engine = Stage1RuleEngine()
        val v = engine.classify("Urgent! Your KYC is expired, click http://kyc-update.example/verify now", null, null)
        assertFalse("URL+pressure must not pass as benign", v is Stage1Verdict.Benign)
    }

    @Test
    fun stage1_blocked_sender_is_malicious_even_if_text_is_bland() {
        val engine = Stage1RuleEngine(blocklist = setOf("block_addr:evil-sender"))
        val v = engine.classify("just checking in", null, "evil-sender")
        assertTrue("expected Malicious, got $v", v is Stage1Verdict.Malicious)
    }

    @Test
    fun stage1_ordinary_chat_is_not_malicious() {
        val engine = Stage1RuleEngine()
        val v = engine.classify("are we still meeting for chai at 5?", null, null)
        assertFalse("ordinary text must not alert", v is Stage1Verdict.Malicious)
    }

    @Test
    fun stage1_verified_dlt_sender_with_plain_otp_is_benign() {
        val engine = Stage1RuleEngine()
        val v = engine.classify("123456 is your SBI OTP. Do not share.", null, "VM-SBIBNK")
        assertTrue("DLT OTP should be Benign, got $v", v is Stage1Verdict.Benign)
    }
}
