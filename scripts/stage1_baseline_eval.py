#!/usr/bin/env python3
"""Stage-1 rule engine reference implementation (mirrors Stage1RuleEngine.kt regexes)
+ deterministic non-AI baseline for the CeRAI frugality comparison (Phase 3 report).

Reports on the gold suite:
  - rule-only accuracy/F1 (deterministic baseline)
  - traffic share routed to Stage 2 (must be ~8-12% for the cascade to pay off)
  - Stage-1 latency (Python reference; JVM numbers from the Android unit test)
"""
import json, re, time
import numpy as np

ROOT = "/home/z/my-project/frugal-decision-shield"
GOLD = f"{ROOT}/benchmark_harness/gold_eval_suite.jsonl"

VERIFIED_SENDERS = re.compile(
    r"(?i)^(?:[A-Z]{2})?(?:HDFCBK|SBIINB|S\s?B\s?I\s?I\s?N\s?B|ICICIB|ICICIBANK|AXISBK|KOTAKB|PNBANK|"
    r"IDFCFB|BOBANK|YBLBANK|CBIBANK|UNIONBK|CANBNK|INDUSNB|Jio(?:\s|:|-)|Airtel(?:\s|:|-)|"
    r"Vi(?:\s|:|-)|BSNL|IRCTC|SWIGGY|ZOMATO|Blinkit|Zepto|DMART|BigBasket|Apollo|UIDAI|"
    r"DigiLocker|Naukri|Netflix|EPFO|MSEDCL|NHAI|Indane|Domino|AMAZONIN|FLIPKRT|Delhivery|"
    r"Ekart|Paytm|PhonePe|NPCI|GPAYIN|Aarogya|CERT-?In)\b")
APK_LINK = re.compile(r"(?i)\.apk\b|(?:https?://|www\.)[^\s]*\.apk")
SHORTENER = re.compile(r"(?i)\b(?:bit\.ly|tinyurl\.com|t\.ly|is\.gd|cutt\.ly|rb\.gy|rebrand\.ly)/\S+")
IP_HOST = re.compile(r"(?i)https?://\d{1,3}\.\d{1,3}\.\d{1,3}\.\d{1,3}/\S+")
LOOKALIKE = re.compile(
    r"(?i)(?:https?://|www\.)(?:[a-z0-9-]*-)?(?:sbi|hdfc|icici|axis|bank|paytm|kyc|verify|secure|"
    r"update|reward|claim|refund|bill|earn|gift|sale|discount)[a-z0-9-]*\d{2,}[^\s]*\.(?:xyz|top|club|shop|site|info|online|live|click|link)\b")
KNOWN_BAD = re.compile(
    r"(?i)\b(?:verify-bank\d+\.com|bank-secure\d+\.in|bank-reward\d+\.in|aadhaar-verify\d+\.com|"
    r"quick-bill\d+\.in|bill-discount\d+\.com|refund-power[A-Za-z]*\.in|amazon-gift\d+\.in|"
    r"flipkart-sale\d+\.com|myntra-fashion\d+\.in|vi-offer\d+\.com|verify-bank\d+\.in)\b")
URL = re.compile(r"(?i)\b(?:https?://|www\.)\S+")
OTP_SHAPE = re.compile(r"(?i)\b\d{6}\b[^.]{0,40}(?:is your|OTP|one[- ]time password)|^(?:\d{6})\b|OTP\s*(?:is|for)\s*(?:is\s*)?\d{6}")
TXN_SHAPE = re.compile(
    r"(?i)(?:debited from|credited to|a/c\s?X{2}\d+|Ref\s?no|towards\s(?:UPI|IMPS|ACH|NFS|Card)/|"
    r"EMI of Rs\.|salary|available bal|recharge of Rs\.\d+\s+successful|validity till)")
DELIVERY_SHAPE = re.compile(
    r"(?i)(?:out for delivery|order\s?#\d+|delivery OTP|will arrive today|shipment has reached|expected delivery|order delivered)")
PNR_SHAPE = re.compile(r"(?i)PNR\s?\d{10}|Train\s?\d{5}/\w+\s?Exp?|chart prepared|delayed by \d+")
PURE_CODE = re.compile(r"^\s*(?:\d{6}|-?\d+(?:\.\d+)?(?:\s*[-+*/]\s*-?\d+(?:\.\d+)?)*|\d+\s*(?:kg|km|min|hrs?|days?))\s*$")
URGENCY = re.compile(r"(?i)\b(?:urgent|immediately|turant|jaldi|abhi|within \d+ (?:hours?|mins?)|aaj raat|tonight|last warning|final notice|last date)\b")
THREAT = re.compile(r"(?i)\b(?:arrest|warrant|police|cbi|customs|narcotics|case registered|court|jail|account (?:will be )?(?:blocked?|suspend|frozen|freeze)|connection (?:will be )?disconnect|blocked permanently)\b")
MONEY = re.compile(r"(?i)\b(?:rs\.?|₹|rupees?|payment|bhejo|transfer|deposit|pin|upi|gpay|paytm)\b")

def classify(t):
    if not t.strip(): return "BENIGN"
    if APK_LINK.search(t): return "MALICIOUS"
    if KNOWN_BAD.search(t): return "MALICIOUS"
    if IP_HOST.search(t): return "MALICIOUS"
    if LOOKALIKE.search(t): return "MALICIOUS"
    if SHORTENER.search(t): return "MALICIOUS"
    sender_ok = VERIFIED_SENDERS.search(t)
    shape_ok = bool(OTP_SHAPE.search(t) or TXN_SHAPE.search(t) or DELIVERY_SHAPE.search(t)
                    or PNR_SHAPE.search(t) or PURE_CODE.match(t) or len(t) < 12)
    has_url = bool(URL.search(t))
    if sender_ok and not has_url and shape_ok: return "BENIGN"
    if sender_ok and has_url and shape_ok: return "NEEDS_NEURAL"
    if not has_url and not MONEY.search(t) and not URGENCY.search(t) and not THREAT.search(t) and len(t) < 80:
        return "BENIGN"
    return "NEEDS_NEURAL"

def macro_f1(y, p):
    f1_pos = 2 * ((p == 1) & (y == 1)).sum() / max(1, ((p == 1).sum() + (y == 1).sum()))
    f1_neg = 2 * ((p == 0) & (y == 0)).sum() / max(1, ((p == 0).sum() + (y == 0).sum()))
    return (f1_pos + f1_neg) / 2

rows = [json.loads(l) for l in open(GOLD)]
y = np.array([r["label"] for r in rows])
verdicts = []
t0 = time.time()
for r in rows:
    verdicts.append(classify(r["text"]))
dt = (time.time() - t0) / len(rows) * 1000

v = np.array(verdicts)
pred_rule = (v == "MALICIOUS").astype(int)          # rule-only scam prediction
to_neural = float((v == "NEEDS_NEURAL").mean())
benign_drop = float((v == "BENIGN").mean())
malicious_direct = float((v == "MALICIOUS").mean())

acc = float((pred_rule == y).mean())
f1 = macro_f1(y, pred_rule)
# recall of scams caught directly by rules
scam = y == 1
benign = y == 0
direct_recall = float((pred_rule[scam] == 1).mean())
# how much of the scam mass reaches the neural stage
neural_scam_share = float(((v == "NEEDS_NEURAL") & scam).sum() / max(1, scam.sum()))
# cascade conditionals
benign_dropped = float((v[benign] == "BENIGN").mean())          # of benign traffic, dropped at stage 1
benign_to_neural = float((v[benign] == "NEEDS_NEURAL").mean())  # of benign traffic, waking the model
scam_to_neural = neural_scam_share
# realistic traffic mix (90% benign / 10% scam per ITU/Eff. spam stats) -> neural share
realistic_neural_share = 0.9 * benign_to_neural + 0.1 * scam_to_neural

report = {
    "stage1_reference_run": {
        "n": len(rows),
        "latency_ms_per_msg_python": round(dt, 3),
        "traffic_share_benign_dropped": round(benign_drop, 4),
        "traffic_share_malicious_direct": round(malicious_direct, 4),
        "traffic_share_to_neural": round(to_neural, 4),
    },
    "deterministic_non_ai_baseline": {
        "description": "rule-only verdict (Malicious=1, everything else=0)",
        "accuracy": round(acc, 4), "macro_f1": round(f1, 4),
        "scam_recall_direct": round(direct_recall, 4),
        "scam_share_needing_neural": round(neural_scam_share, 4),
    },
    "cascade_conditionals": {
        "benign_dropped_at_stage1": round(benign_dropped, 4),
        "benign_reaching_neural": round(benign_to_neural, 4),
        "scam_reaching_neural": round(scam_to_neural, 4),
        "realistic_mix_neural_share_90_10": round(realistic_neural_share, 4),
        "note": "gold suite is 62/38 benign/scam; realistic Indian inbox is ~90/10, so the"
                "real-world neural wake-up rate is the 90/10-weighted figure above",
    },
}
print(json.dumps(report, indent=2))
with open(f"{ROOT}/artifacts/stage1_baseline.json", "w") as f:
    json.dump(report, f, indent=2)
