// Stage 1: deterministic rule pre-filter. < 2 ms, zero ML overhead.
// Filters out 90%+ of benign notifications via verified DLT sender headers + transactional
// patterns, flags known-malicious indicators instantly, and routes ambiguous natural-language
// traffic (~8-12%) to Stage 2 (neural decision model).
package com.frugalshield.filter

/**
 * Routing verdict for a notification/SMS.
 */
sealed class Stage1Verdict {
    /** Benign with high confidence: drop (no ML). */
    object Benign : Stage1Verdict()
    /** Malicious with high confidence (blacklisted domain / apk link): alert without ML. */
    data class Malicious(val reason: String) : Stage1Verdict()
    /** Ambiguous: needs the neural decision model. */
    object NeedsNeural : Stage1Verdict()
}

/**
 * Deterministic, regex-based pre-filter tuned on the Phase-2 dataset
 * (verified Indian DLT headers, OTP/debit shapes, malicious URL/host patterns).
 *
 * Contract: pure function of the input, allocation-light, no I/O — safe to call on
 * the main-thread notification path; all regexes precompiled at class init.
 *
 * [blocklist] is the user's personal blocklist (from BlockSenderStore.snapshot)
 * — a blocked package/address is an instant Malicious verdict, checked before
 * every other rule.
 */
class Stage1RuleEngine(
    private val maxTextLen: Int = 2000,
    private val blocklist: Set<String> = emptySet(),
) {

    // ---- verified Indian DLT transactional sender headers (2-char DLT prefix + 6-char header) ----
    private val verifiedSenders = Regex(
        """(?i)^(?:[A-Z]{2})?(?:HDFCBK|SBIINB|S\s?B\s?I\s?I\s?N\s?B|ICICIB|ICICIBANK|AXISBK|KOTAKB|PNBANK|""" +
            """IDFCFB|BOBANK|YBLBANK|CBIBANK|UNIONBK|CANBNK|INDUSNB|Jio(?:\s|:|-)|Airtel(?:\s|:|-)|""" +
            """Vi(?:\s|:|-)|BSNL|IRCTC|SWIGGY|ZOMATO|Blinkit|Zepto|DMART|BigBasket|Apollo|UIDAI|""" +
            """DigiLocker|Naukri|Netflix|EPFO|MSEDCL|NHAI|Indane|Domino|AMAZONIN|FLIPKRT|Delhivery|""" +
            """Ekart|Paytm|PhonePe|NPCI|GPAYIN|Aarogya|CERT-?In)\b"""
    )

    // ---- hard-malicious indicators: instant Malicious without waking the model ----
    private val apkLink = Regex("""(?i)\.apk\b|(?:https?://|www\.)[^\s]*\.apk""")
    private val shortener = Regex("""(?i)\b(?:bit\.ly|tinyurl\.com|t\.ly|is\.gd|cutt\.ly|rb\.gy|rebrand\.ly)/\S+""")
    private val ipHost = Regex("""(?i)https?://\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}/\S+""")
    private val lookalikeBrandHost = Regex(
        """(?i)(?:https?://|www\.)(?:[a-z0-9-]*-)?(?:sbi|hdfc|icici|axis|bank|paytm|kyc|verify|secure|""" +
            """update|reward|claim|refund|bill|earn|gift|sale|discount)[a-z0-9-]*\d{2,}[^\s]*\.(?:xyz|top|club|shop|site|info|online|live|click|link)\b"""
    )
    private val knownBadDomains = Regex(
        """(?i)\b(?:verify-bank\d+\.com|bank-secure\d+\.in|bank-reward\d+\.in|aadhaar-verify\d+\.com|""" +
            """quick-bill\d+\.in|bill-discount\d+\.com|refund-power[A-Za-z]*\.in|amazon-gift\d+\.in|""" +
            """flipkart-sale\d+\.com|myntra-fashion\d+\.in|vi-offer\d+\.com|verify-bank\d+\.in)\b"""
    )

    // ---- transactional benign shapes (only trusted when sender also verified) ----
    private val otpShape = Regex("""(?i)\b\d{6}\b[^.]{0,40}(?:is your|OTP|one[- ]time password)|^(?:\d{6})\b|OTP\s*(?:is|for)\s*(?:is\s*)?\d{6}""")
    private val txnShape = Regex(
        """(?i)(?:debited from|credited to|credited to your|a/c\s?X{2}\d+|Ref\s?no|towards\s(?:UPI|IMPS|ACH|NFS|Card)/|""" +
            """EMI of Rs\.|salary|available bal|recharge of Rs\.\d+\s+successful|validity till)"""
    )
    private val deliveryShape = Regex(
        """(?i)(?:out for delivery|order\s?#\d+|delivery OTP|will arrive today|shipment has reached|expected delivery|order delivered)"""
    )
    private val pnrShape = Regex("""(?i)PNR\s?\d{10}|Train\s?\d{5}/\w+\s?Exp?|chart prepared|delayed by \d+""")
    private val pureMathOrCode = Regex("""^\s*(?:\d{6}|-?\d+(?:\.\d+)?(?:\s*[-+*/]\s*-?\d+(?:\.\d+)?)*|\d+\s*(?:kg|km|min|hrs?|days?))\s*$""")

    // ---- suspicious natural-language patterns that escalate to neural with priors ----
    private val urgencyWords = Regex(
        """(?i)\b(?:urgent|immediately|turant|jaldi|abhi|within \d+ (?:hours?|mins?)|aaj raat|tonight|last warning|final notice|final warning|last date)\b"""
    )
    private val threatWords = Regex(
        """(?i)\b(?:arrest|warrant|police|cbi|customs|narcotics|case registered|court|jail|account (?:will be )?(?:blocked?|suspend|frozen|freeze)|connection (?:will be )?disconnect|blocked permanently)\b"""
    )
    private val moneyWords = Regex("""(?i)\b(?:rs\.?|₹|rupees?|payment|bhejo|transfer|deposit|pin|upi|gpay|paytm)\b""")

    fun classify(
        text: String,
        packageName: String? = null,
        senderHeader: String? = null
    ): Stage1Verdict {
        if (text.isBlank()) return Stage1Verdict.Benign
        val t = if (text.length > maxTextLen) text.substring(0, maxTextLen) else text

        // 0. User blocklist wins over everything: instant Malicious, no ML.
        if (isBlocked(packageName, senderHeader)) {
            return Stage1Verdict.Malicious("sender-blocked-by-user")
        }

        // 1. Hard-malicious: always Malicious (highest priority, even from verified sender —
        //    verified senders never ship apk/shortened/lookalike links in legit traffic)
        if (apkLink.containsMatchIn(t)) return Stage1Verdict.Malicious("apk-link")
        if (knownBadDomains.containsMatchIn(t)) return Stage1Verdict.Malicious("blacklisted-domain")
        if (ipHost.containsMatchIn(t)) return Stage1Verdict.Malicious("raw-ip-host")
        if (lookalikeBrandHost.containsMatchIn(t)) return Stage1Verdict.Malicious("brand-lookalike-domain")
        if (shortener.containsMatchIn(t)) return Stage1Verdict.Malicious("url-shortener")

        // 2. Verified sender + clean transactional shape → Benign (90%+ of Indian traffic)
        val senderOk = (senderHeader != null && verifiedSenders.containsMatchIn(senderHeader)) ||
            verifiedSenders.containsMatchIn(t)
        val shapeOk = otpShape.containsMatchIn(t) || txnShape.containsMatchIn(t) ||
            deliveryShape.containsMatchIn(t) || pnrShape.containsMatchIn(t) ||
            pureMathOrCode.matches(t) || t.length < 12
        if (senderOk && !hasUrl(t) && shapeOk) return Stage1Verdict.Benign
        // verified sender but URL present: still route to neural (phishing via spoofed header is common)
        if (senderOk && hasUrl(t) && shapeOk) return Stage1Verdict.NeedsNeural

        // 3. Pure personal-chat heuristics (very short, no money/urgency/threat/URL) → Benign
        if (!hasUrl(t) && !moneyWords.containsMatchIn(t) && !urgencyWords.containsMatchIn(t) &&
            !threatWords.containsMatchIn(t) && t.length < 80) return Stage1Verdict.Benign

        // 4. Everything else → neural
        return Stage1Verdict.NeedsNeural
    }

    private fun hasUrl(t: String) = urlPattern.containsMatchIn(t)
    private val urlPattern = Regex("""(?i)\b(?:https?://|www\.)\S+""")

    /** Blocklist keys: "block_pkg:<pkg>" / "block_addr:<address>" (address lowercase). */
    private fun isBlocked(packageName: String?, senderHeader: String?): Boolean {
        if (packageName != null && "block_pkg:$packageName" in blocklist) return true
        if (!senderHeader.isNullOrBlank() &&
            "block_addr:${senderHeader.lowercase()}" in blocklist
        ) return true
        return false
    }

    companion object {
        /** Quick heuristic priors passed to Stage 2 as extra features (kept cheap). */
        fun neuralPriors(text: String): Priors {
            return Priors(
                hasUrl = urlPatternStatic.containsMatchIn(text),
                urgency = URGENCY.containsMatchIn(text),
                threat = THREAT.containsMatchIn(text),
                money = MONEY.containsMatchIn(text)
            )
        }
        private val urlPatternStatic = Regex("""(?i)\b(?:https?://|www\.)\S+""")
        private val URGENCY = Regex("""(?i)\b(?:urgent|immediately|turant|jaldi|abhi|tonight|aaj raat|last warning|final notice)\b""")
        private val THREAT = Regex("""(?i)\b(?:arrest|warrant|police|cbi|customs|narcotics|court|jail|blocked|suspend|freeze|disconnect)\b""")
        private val MONEY = Regex("""(?i)\b(?:rs\.?|₹|rupees?|payment|bhejo|transfer|pin|upi|gpay|paytm)\b""")
    }

    data class Priors(val hasUrl: Boolean, val urgency: Boolean, val threat: Boolean, val money: Boolean)
}
