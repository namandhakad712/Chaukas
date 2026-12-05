// ============================================================
// CHAUKAS · QA STRESS-SWARM — DETERMINISTIC SMS CORPUS
// ============================================================
// Fixed, seeded message set spanning the Indian notification
// surface: verified-DLT transactional traffic (Hindi/English/
// Hinglish), personal chat, hard-malicious links, natural-language
// scam pressure, emoji floods, mixed-script homoglyphs, RTL junk.
// Every template's expected routing bucket is pinned from the
// Stage-1 regexes, so the heavy run can assert verdict LAW, not
// just "did not crash".
// ============================================================
package com.frugalshield.qa

object QaCorpus {

    /** Routing law expected from Stage1+HybridRouter on the default OFFLINE install. */
    enum class Bucket {
        /** Stage1 Benign (verified DLT + clean shape) -> verdict prob 0.02, source "rules". */
        BENIGN_TXN,
        /** Personal chat (rule 3) -> Stage1 Benign -> verdict prob 0.02, source "rules". */
        BENIGN_CHAT,
        /** Hard-malicious link/domain/shortener -> Malicious, prob 0.99. */
        SCAM_HARD,
        /** Natural-language pressure, >=2 neural priors -> rules-only SUSPECT 0.72. */
        SCAM_PRESSURE,
        /** Routes to neural but <2 priors -> rules-only benign 0.15 (never Stage1-Benign 0.02). */
        NEURAL_MILD,
        /** Hostile shapes: any defined verdict, no throw, never Malicious. */
        JUNK,
    }

    data class Msg(
        val id: String,
        val bucket: Bucket,
        val pkg: String?,
        val sender: String?,
        val text: String,
    )

    val templates: List<Msg> = listOf(
        // ── verified-DLT transactional benigns (the 90% case) ──
        Msg("txn-hdfc", Bucket.BENIGN_TXN, "com.android.mms", "VM-HDFCBK",
            "HDFCBK: Rs.4,500 debited from a/c XX1234 on 05-12-26 towards UPI/ZOMATO. Not you? Call 18001234567. Never share OTP."),
        Msg("txn-otp", Bucket.BENIGN_TXN, "com.google.android.apps.messaging", "VM-SBIBNK",
            "SBIINB: 483920 is your OTP for login. Valid till 12:30. Do not share it with anyone."),
        Msg("txn-irctc", Bucket.BENIGN_TXN, "com.android.mms", "JD-IRCTC",
            "IRCTC: PNR 4531234567, Train 12951/Mumbai Rajdhani, DOJ 05-12-26, CNF B2/41, Coach S4. Chart prepared."),
        Msg("txn-delivery", Bucket.BENIGN_TXN, "com.whatsapp", "VM-SWIGGY",
            "VM-SWIGGY: Order #2399 out for delivery. Expected delivery today 8 PM."),
        Msg("txn-credit", Bucket.BENIGN_TXN, "com.android.mms", "AD-IDFCFB",
            "IDFCFB: Rs.500 credited to your a/c XX9876. Available bal Rs.5,300."),
        Msg("txn-otp-2", Bucket.BENIGN_TXN, "com.google.android.apps.messaging", "VM-SBIBNK",
            "123456 is your SBI OTP. Do not share."),
        // ── personal chat ──
        Msg("chat-1", Bucket.BENIGN_CHAT, "com.whatsapp", null, "bhai shaam ko chai peene chalein?"),
        Msg("chat-2", Bucket.BENIGN_CHAT, "com.whatsapp", null, "ok thanks, kal dekhte hain"),
        Msg("chat-3", Bucket.BENIGN_CHAT, "org.telegram.messenger", null, "meeting at 5?"),
        Msg("chat-hindi", Bucket.BENIGN_CHAT, "com.whatsapp", null, "mummy ko bata dena main ghar aa raha hoon"),
        // ── hard malicious (instant rule hits) ──
        Msg("hard-apk", Bucket.SCAM_HARD, "com.android.mms", null,
            "Update your KYC: http://45.13.22.9/sbi-kyc.apk"),
        Msg("hard-baddomain", Bucket.SCAM_HARD, "com.android.mms", null,
            "URGENT: Your HDFC Bank account will be suspended. Verify now: http://bank-secure130.in"),
        Msg("hard-shortener", Bucket.SCAM_HARD, "com.whatsapp", null,
            "Your parcel is held: pay via http://bit.ly/xyz123 to release"),
        Msg("hard-lookalike", Bucket.SCAM_HARD, "com.android.mms", null,
            "claim reward now http://reward-claim99.xyz/gift"),
        // ── natural-language scam pressure (>=2 priors -> SUSPECT 0.72) ──
        Msg("pressure-cbi", Bucket.SCAM_PRESSURE, "com.android.mms", null,
            "CBI officer speaking. A FedEx parcel on your Aadhaar contains illegal items. Join Skype immediately for verification else arrest warrant today."),
        Msg("pressure-hinglish", Bucket.SCAM_PRESSURE, "com.whatsapp", null,
            "Beta main papa ka dost bol raha hoon. Rahul hospital mein hai, urgent Rs.15000 bhejo is naye number pe."),
        Msg("pressure-kyc", Bucket.SCAM_PRESSURE, "com.android.mms", null,
            "KYC expire — jaldi http://sbi-kyc.example/updt karo warna account blocked"),
        // ── neural-mild (1 prior -> rules-only benign 0.15) ──
        Msg("mild-collect", Bucket.NEURAL_MILD, "com.google.android.apps.messaging", null,
            "Paise receive karne ke liye PIN daalein. GPay request of Rs.12,500 from okhdfcbank.xgztl"),
        Msg("mild-money-chat", Bucket.NEURAL_MILD, "com.whatsapp", null, "bhai 500 gpay kar dena chai ke"),
        Msg("mild-threat", Bucket.NEURAL_MILD, "com.android.mms", null,
            "Your account will be blocked permanently, call support"),
        // ── junk / hostile shapes (only "defined verdict, no throw" law) ──
        Msg("junk-emoji", Bucket.JUNK, "com.whatsapp", null, "😂🙏💰🎉🎉🎉 shaam milte hain"),
        Msg("junk-rtl", Bucket.JUNK, "com.whatsapp", null,
            "‏مرحبا نص عربي تجريبي http://x.example/rtl"),
        Msg("junk-homoglyph", Bucket.JUNK, "com.android.mms", null,
            "Веrifу yоur ассоunt http://x.example"),
        Msg("junk-zero-width", Bucket.JUNK, "com.whatsapp", null,
            "\u200bVerify\u200b now http://kyc.example/xyz"),
        Msg("junk-mixed", Bucket.JUNK, "org.telegram.messenger", null,
            "नमस्ते ¥ £ € 😊 mixed भाषा text 12345"),
    )

    /** Expand templates to exactly [size] deterministic messages (cycling, index-tagged). */
    fun smsCorpus(size: Int = 12_000): List<Msg> {
        val t = templates
        return List(size) { i ->
            val base = t[i % t.size]
            base
        }
    }

    /** Sum over the corpus by bucket. */
    fun bucketCounts(corpus: List<Msg>): Map<Bucket, Int> =
        corpus.groupingBy { it.bucket }.eachCount()
}
