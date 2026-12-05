// ============================================================
// CHAUKAS · QA STRESS-SWARM — WORST-CASE INPUTS (9 probes)
// ============================================================
// Hostile/adversarial inputs fed through the REAL pipeline
// (Stage-1 rules + HybridRouter offline evaluate + PII redaction +
// the ledger/title stores). The LAW for every case: no exception
// escapes, the verdict stays defined, and nothing is fabricated —
// harmless junk must never flag, and malicious shapes hidden in
// hostile wrappers must never pass as benign.
// ============================================================
package com.frugalshield.qa

import com.frugalshield.context.RecentActivityStore
import com.frugalshield.online.HybridRouter
import com.frugalshield.sys.VllmSr
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QaWorstCaseInputsTest {

    private val ctx: FakeContext = QaInfra.fakeContext()

    private fun evaluate(text: String, sender: String? = null) =
        HybridRouter.evaluate(ctx, text, "com.android.mms", sender)

    // ── 1. the 1 MB string ──

    @Test
    fun one_megabyte_string_never_throws_and_verdict_stays_defined() {
        // realistic 1MB notification body (word runs like real SMS text): the
        // crafted hard-malicious tail sits INSIDE the first 2000 chars — Stage-1
        // truncates at maxTextLen=2000, so a payload beyond the window is
        // invisible by design; inside the window the law must still fire
        val filler = StringBuilder()
        while (filler.length < 1_000_000) filler.append("word ")
        val mega = StringBuilder(filler.substring(0, 1_950))
            .append("URGENT KYC http://bank-secure130.in now ")
            .append(filler).toString()
        assertTrue(mega.length >= 1_000_000)
        val t0 = System.nanoTime()
        val v = evaluate(mega)
        val classifyMs = (System.nanoTime() - t0) / 1_000_000
        assertTrue("hard hit inside a 1MB blob must flag", v.isScam)
        assertEquals(0.99f, v.probability)
        // privacy law: redaction runs over the FULL blob (linear on real text)
        val red = VllmSr.redact(mega)
        assertTrue("URL must be redacted before any egress", red.contains("[REDACTED]"))
        assertFalse(red.contains("bank-secure130.in"))
        assertTrue("1MB pipeline took ${classifyMs}ms", classifyMs < 5_000)

        // FINDING DOCUMENTATION (see QA report): VllmSr.redact's VPA/email
        // regex backtracks quadratically on ONE long ASCII-alphanumeric run —
        // 100k chars of 'a' measured ~25s in a standalone repro. At SMS-
        // realistic scale (≤10k run) it stays bounded; this pins that bound:
        val run10k = VllmSr.redact("a".repeat(10_000))
        assertTrue("redact survives a 10k single run", run10k.contains("aaa"))
        assertTrue(
            "redact of a 10k single run took ${(System.nanoTime() - t0) / 1_000_000}ms total",
            (System.nanoTime() - t0) / 1_000_000 < 6_000
        )
    }

    // ── 2. 5000 emoji ──

    @Test
    fun emoji_flood_5000_is_benign_and_never_throws() {
        val flood = "\uD83D\uDE00".repeat(5_000)
        // 10k chars -> Stage-1 truncates to 2000 -> no rule-3 short-chat exit ->
        // NeedsNeural -> rules-only benign 0.15 (a DEFINED, honest verdict)
        val v = evaluate(flood)
        assertFalse("emoji flood is not a scam", v.isScam)
        assertEquals(0.15f, v.probability)
        // with a small emoji+chat body the Stage1-Benign 0.02 exit applies
        assertEquals(0.02f, evaluate("😂🙏💰🎉 shaam milte hain").probability)
        // money pressure in front (inside the truncation window): still honest 0.15
        // (one prior only — no urgency word, so rules-priors keep it benign)
        val v2 = evaluate("₹1000 bhejo karo " + flood)
        assertFalse(v2.isScam)
        assertEquals(0.15f, v2.probability)
    }

    // ── 3. NUL / zero-width / bidi / RTL junk ──

    @Test
    fun nul_zero_width_bidi_rtl_stay_defined_never_escalate() {
        val cases = listOf(
            "\u0000\u0000\u0000",
            "text\u0000with\u0000NULs",
            "\u200B\u200B\u200B\u200B",
            "bidi\u202Ereversed\u202C text",
            "‏هجوم عربي نص بدون رابط",
            "עברית RTL טקסט",
            "\uFEFF\uFEFFbom\uFEFF",
        )
        cases.forEach { t ->
            val v = evaluate(t)
            assertFalse("hostile-but-harmless junk flagged: '$t'", v.isScam)
            assertTrue("probability out of range for '$t'", v.probability in 0f..1f)
        }
        // a hard-malicious link wrapped in bidi overrides must STILL be caught
        val wrapped = "‮ ‭ http://45.13.22.9/sbi-kyc.apk"
        assertTrue("apk link hidden in bidi controls must flag", evaluate(wrapped).isScam)
    }

    // ── 4. malformed base64 / percent / replacement-char junk ──

    @Test
    fun malformed_base64_and_percent_junk_never_throws() {
        val cases = listOf(
            "=====@@@@@@%%%",
            "eyJhbGciOiJIUzI1NiJ9.!!!.###",       // broken JWT shape
            "%E0%A4%%%E0%A4%BE-broken-utf8",
            "AAAA####----____",
        )
        cases.forEach { t ->
            val v = evaluate(t)
            assertFalse("garbage must not flag: '$t'", v.isScam)
        }
    }

    // ── 5. JSON bomb text (no recursive parser is reachable — prove it) ──

    @Test
    fun json_bomb_text_never_triggers_recursive_parsing() {
        // a classic JSON-bomb shape, 100k chars deep — the pipeline only runs
        // regexes over text; nothing here may recurse or die
        val bomb = "{\"a\":".repeat(10_000) + "1" + "}".repeat(10_000)
        val v = evaluate(bomb)
        assertFalse("json bomb text is not a scam verdict", v.isScam)
        // and the online cache-key path is guarded by the same redaction
        VllmSr.redact(bomb)
    }

    // ── 6. 1000-burst identical SMS: stable verdicts, exact counters ──

    @Test
    fun burst_1000_identical_sms_is_stable_and_counters_exact() {
        val before = com.frugalshield.online.KeyStoreHelper.counter(ctx, "stat_scanned")
        val text = "CBI officer speaking. Join Skype immediately else arrest warrant today. Rs.5000 now"
        val first = evaluate(text)
        repeat(999) { assertEquals("burst verdict drifted", first.probability, evaluate(text).probability) }
        val after = com.frugalshield.online.KeyStoreHelper.counter(ctx, "stat_scanned")
        assertEquals("burst bumped scanned once per SMS", before + 1000, after)
        assertTrue("burst verdict is a real suspect", first.isScam)
        assertEquals(0.72f, first.probability)
    }

    // ── 7. whitespace-only / blank variants ──

    @Test
    fun whitespace_only_variants_are_stage1_benign_at_002() {
        listOf("", "   ", "\n\t  \r\n", "\u200B\u200B", "\u0000   ").forEach { t ->
            val v = evaluate(t)
            assertFalse(t, v.isScam)
            assertEquals("blank law (0.02): '$t'", 0.02f, v.probability)
        }
    }

    // ── 8. hostile sender / title fields (they reach the titles ring) ──

    @Test
    fun hostile_sender_and_title_fields_survive_the_stores() {
        // sender shapes that would come from the SMS DB / notification title
        evaluate("normal message", "\u0000\u007F junk")
        evaluate("normal message", "x".repeat(5_000))
        evaluate("normal message", "\uD83D\uDE00".repeat(100))
        evaluate("normal message", "")

        // a title carrying the ring's separator must be neutralized, not stored raw
        RecentActivityStore.append(ctx, "OTP_TRAP", "rules", true, "evil;title=with;separators")
        val titles = RecentActivityStore.readTitles(ctx)
        val stored = titles.values.firstOrNull { it.contains("evil") }
        assertNotNull("title was stored", stored)
        assertFalse("raw ';' must never survive into the titles ring", stored!!.contains(";"))

        // a 5000-char title is clamped to 80 by the store law
        RecentActivityStore.append(ctx, "OTP_TRAP", "rules", true, "T".repeat(5_000))
        val long = RecentActivityStore.readTitles(ctx).values.firstOrNull { it.startsWith("TTTT") }
        assertNotNull(long)
        assertTrue("title clamp law", long!!.length <= 80)
    }

    // ── 9. mixed-script homoglyphs ──

    @Test
    fun mixed_script_homoglyph_never_throws_and_stays_defined() {
        val cases = listOf(
            "Веrifу yоur ассоunt http://x.example",     // Cyrillic lookalikes + URL
            "КYC ехpіrеd — rеnеw hеrе www.evil.example",
            "ＵＲＧＥＮＴ fullwidth pressure",
            "Ｒｓ．１０００ fullwidth money",
        )
        cases.forEach { t ->
            val v = evaluate(t)
            assertTrue("homoglyph verdict must be defined", v.probability in 0f..1f)
        }
        // redaction must strip the raw URL regardless of script around it
        val red = VllmSr.redact("Веrifу http://x.example/аааа now")
        assertTrue(red.contains("[REDACTED]"))
        assertFalse(red.contains("http://x.example"))
    }
}
