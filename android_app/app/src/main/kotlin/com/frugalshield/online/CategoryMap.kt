package com.frugalshield.online

/**
 * Provider category tokens → the SIX canonical on-device families
 * (ml.DecisionOnnxRunner.CATEGORIES). QA re-audit blocker-2: every renderer
 * in the app (overlay copies, headline map, ledger labels) knows only these
 * six — an unmapped token leaks raw provider JSON to the user.
 */
internal fun mapProviderCategory(c: String): String = when (c.uppercase()) {
    "DIGITAL_ARREST", "DIGITAL_ARREST_COERCION" -> "DIGITAL_ARREST_COERCION"
    "UPI_COLLECT", "UPI_COLLECT_AND_QR_TRAP" -> "UPI_COLLECT_AND_QR_TRAP"
    "OTP_THEFT", "OTP_TRAP" -> "FAKE_KYC_AND_UTILITY_CUT" // OTP/credential-cut family
    "KYC_IMPERSONATION", "FAKE_KYC", "FAKE_KYC_AND_UTILITY_CUT" -> "FAKE_KYC_AND_UTILITY_CUT"
    "PARCEL_CUSTOMS", "PARCEL_CUSTOMS_FRAUD", "PARCEL_SEIZURE" -> "IMPERSONATION_URGENCY"
    "INVESTMENT_JOB", "INVESTMENT_JOB_LURE", "INVESTMENT_TASK", "INVESTMENT_TASK_AND_LOAN_SCAM" -> "INVESTMENT_TASK_AND_LOAN_SCAM"
    "IMPERSONATION_URGENCY" -> "IMPERSONATION_URGENCY"
    else -> "IMPERSONATION_URGENCY" // fail toward the generic pressure family, never OTHER
}
