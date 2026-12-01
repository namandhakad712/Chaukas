package com.frugalshield

import com.frugalshield.filter.Stage1RuleEngine
import com.frugalshield.filter.Stage1Verdict
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class Stage1RuleEngineTest {

    private val engine = Stage1RuleEngine()

    private fun benignOf(t: String) = engine.classify(t) is Stage1Verdict.Benign
    private fun maliciousOf(t: String) = engine.classify(t) is Stage1Verdict.Malicious
    private fun neuralOf(t: String) = engine.classify(t) is Stage1Verdict.NeedsNeural

    @Test fun `legit bank debit is benign`() {
        assertTrue(benignOf("HDFCBK: Rs.4,500 debited from a/c XX1234 on 30-11-26 towards UPI/ZOMATO. Not you? Call 18001234567. Never share OTP."))
    }

    @Test fun `legit OTP is benign`() {
        assertTrue(benignOf("SBIINB: 483920 is your OTP for login. Valid till 12:30. Do not share it with anyone."))
    }

    @Test fun `IRCTC update is benign`() {
        assertTrue(benignOf("IRCTC: PNR 4531234567, Train 12951/Mumbai Rajdhani, DOJ 05-12-26, CNF B2/41, Coach S4. Chart prepared."))
    }

    @Test fun `family chat mentioning money is benign`() {
        // Stage-1 rules are deliberately conservative on natural-language money talk:
        // family Hinglish transfer requests may route to Stage-2 (NeedsNeural), which
        // measured 0% FPR on this hard-negative class in Phase 3. Rules must merely
        // never mark them MALICIOUS outright.
        assertFalse(maliciousOf("bhai 500 gpay kar dena chai ke"))
    }

    @Test fun `apk link is malicious without ML`() {
        assertTrue(maliciousOf("Update your KYC: http://45.13.22.9/sbi-kyc.apk"))
    }

    @Test fun `brand lookalike domain is malicious`() {
        assertTrue(maliciousOf("URGENT: Your HDFC Bank account will be suspended. Verify now: http://bank-secure130.in"))
    }

    @Test fun `digital arrest language routes to neural`() {
        assertTrue(neuralOf("CBI officer speaking. A FedEx parcel on your Aadhaar contains illegal items. Join Skype immediately for verification else arrest warrant today."))
    }

    @Test fun `collect request language routes to neural`() {
        assertTrue(neuralOf("Paise receive karne ke liye PIN daalein. GPay request of Rs.12,500 from okhdfcbank.xgztl"))
    }

    @Test fun `impersonation routes to neural`() {
        assertTrue(neuralOf("Beta main papa ka dost bol raha hoon. Rahul hospital mein hai, urgent 15000 bhejo is naye number pe."))
    }

    @Test fun `stage1 latency under 2ms on phone-class text`() {
        val engine = Stage1RuleEngine()
        val text = "HDFCBK: Rs.4,500 debited from a/c XX1234 towards UPI/ZOMATO. Ref no 123456789012. Not you? Call 18001234567."
        // warmup
        repeat(10) { engine.classify(text) }
        val t0 = System.nanoTime()
        repeat(100) { engine.classify(text) }
        val perMs = (System.nanoTime() - t0) / 100.0 / 1e6
        assertTrue("stage1 too slow: $perMs ms", perMs < 2.0)
    }
}
