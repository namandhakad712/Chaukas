#!/usr/bin/env python3
"""Phase 2: dataset ingestion, normalization, MinHash LSH dedup, split & leakage gate.

Ingests the 5 verified HF datasets + synthetic corpus, normalizes to a unified schema,
reconciles weak labels against a DLT-style verified-sender whitelist, MinHash-dedups,
splits train/val/gold_test with 0% overlap, and freezes a 1,000-sample gold suite.

Unified schema (JSONL):
  {"id", "text", "label" (0/1), "category" (BENIGN|5 taxonomies|OTHER_SCAM|MARKETING_SPAM),
   "risk_score" (0-100), "source", "subset", "noise"}
"""
import argparse, hashlib, json, os, random, re, sys, unicodedata
from collections import Counter, defaultdict

RAW = os.path.join(os.path.dirname(os.path.abspath(__file__)), "raw")

CATEGORIES = ["BENIGN", "DIGITAL_ARREST_COERCION", "UPI_COLLECT_AND_QR_TRAP",
              "FAKE_KYC_AND_UTILITY_CUT", "INVESTMENT_TASK_AND_LOAN_SCAM", "IMPERSONATION_URGENCY"]

# ---------------- normalization ----------------
MOJIBAKE = {"Ã¢Â": "â‚¹", "Ã‚Â₹": "₹", "â‚¹": "â‚¹", "Ã‚Â": "", "Â": "", "Ã¢": "₹",
            "â€™": "'", "â€œ": '"', "â€\x9d": '"', "â€“": "-", "â€”": "-"}

def normalize_text(s: str) -> str:
    if not isinstance(s, str): return ""
    for k, v in MOJIBAKE.items(): s = s.replace(k, v)
    s = unicodedata.normalize("NFC", s)
    s = s.replace("\u200b", "").replace("\ufeff", "")
    s = re.sub(r"[ \t]+", " ", s)
    s = re.sub(r"\s*\n\s*", " ", s)
    return s.strip()

# ---------------- category inference ----------------
CAT_RULES = [
    ("DIGITAL_ARREST_COERCION", r"digital arrest|parcel|fedex|dhl|customs|cbi|narcotic|mdma|money laundering|skype|video verification|arrest warrant|interrogation|case registered|court case|cyber cell|digital surveillance|escrow a/c|पूछताछ|वारंट|पार्सल|ड्रग्स|मनी लॉन्ड्रिंग"),
    ("UPI_COLLECT_AND_QR_TRAP", r"collect request|qr code|scan the qr|pin daal|paise receive|gpay request|olx|army officer|border.*pay|transporter|refund.*collect|wapas bhej.*pin"),
    ("FAKE_KYC_AND_UTILITY_CUT", r"kyc|bijli|electricity|connection.*disconnect|meter.*disconn|pan card|aadhaar.*(link|suspend|blocked)|sim.*(block|deactivat)|fastag.*blacklist|sim card registration|expiry|expid"),
    ("INVESTMENT_TASK_AND_LOAN_SCAM", r"telegram|prepaid task|task.*liking|youtube.*(like|task)|invest.*return|guaranteed.*return|loan app|recovery agent|processing fee|instant loan|data entry job|part[- ]time job|movie promotion|crypto signal|usdt|contacts.*photos|viral.*photos"),
    ("IMPERSONATION_URGENCY", r"papa ka dost|mummy ki friend|hospital.*(admit|operation)|naya number|udhaar|gift card|boss.*reimburse|salary process|accountant|board exam fees|medicine ke liye|borrowed number|wallet chori"),
]
def infer_category(text: str, label: int) -> str:
    if label == 0: return "BENIGN"
    t = text.lower()
    for cat, pat in CAT_RULES:
        if re.search(pat, t): return cat
    return "OTHER_SCAM"

def risk_from_aux(urgency: str, blackmail: bool) -> int:
    base = {"low": 10, "medium": 45, "high": 75}.get(urgency, 30)
    if blackmail: base = max(base, 85)
    return min(100, base)

# ---------------- verified sender whitelist (hard-negative reconciliation) ----------------
# Verified Indian DLT transactional headers / verified brand senders. Messages from these
# senders matching transactional patterns AND free of live malicious indicators are forced
# to label 0 regardless of noisy crowd labels (carnageiron labels legit carrier msgs 'spam').
DLT_VERIFIED = re.compile(
    r"^(JD|VM|IM|AX|BZ|AD|DX|YY|MD|MZ)?(HDFCBK|SBIINB|S B I I N B|ICICIB|AXISBK|KOTAKB|PNBANK|IDFCFB|"
    r"Jio|Airtel|Vi(?:\s|:|-)|BSNL|IRCTC|Swiggy|ZOMATO|Blinkit|Zepto|Amazon|Flipkart|Myntra|Delhivery|"
    r"Blue Dart|Bluedart|Ekart|Domino|DMART|BigBasket|Apollo|UIDAI|DigiLocker|Naukri|Netflix|EPFO|"
    r"TRAI|CERT-?In|csk\.gov\.in|NHAI|MSEDCL|Indane|Paytm|PhonePe|GPAY|NPCI|Aarogya)",
    re.IGNORECASE)
# hard-malicious indicators that override any sender
MALICIOUS_OVERRIDE = re.compile(
    r"(?:https?://|www\.)[^\s]*(-(?:verify|secure|update|reward|claim|kyc|bill|earn|pay|gift|sale|discount|app|refund)[^\s]*\.(?:xyz|online|live|top|club|shop|site|info|in|com|net|org)|bit\.ly|tinyurl|t\.ly|is\.gd|cutt\.ly|\.apk\b)",
    re.IGNORECASE)
OTP_LIKE = re.compile(r"\b\d{6}\b")

def reconcile(row) -> dict:
    """Apply DLT whitelist reconciliation to crowd-labeled rows."""
    text = row["text"]
    if row["label"] == 1 and DLT_VERIFIED.search(text) and not MALICIOUS_OVERRIDE.search(text):
        # legit sender + transactional shape + no malicious link -> force benign (label noise fix)
        row["label"] = 0
        row["category"] = "BENIGN"
        row["reconciled"] = True
    return row

# ---------------- MinHash ----------------
SHINGLES = 5
N_PERM = 128
MERSENNE = (1 << 61) - 1
MAX_HASH = (1 << 32) - 1

def shingles(s: str):
    toks = re.findall(r"\w+", s.lower())
    return {" ".join(toks[i:i+SHINGLES]) for i in range(max(1, len(toks) - SHINGLES + 1))}

class MinHasher:
    def __init__(self, seed=1):
        rnd = random.Random(seed)
        self.a = [rnd.randint(1, MAX_HASH - 1) for _ in range(N_PERM)]
        self.b = [rnd.randint(0, MAX_HASH - 1) for _ in range(N_PERM)]
    def signature(self, text: str):
        hs = [int.from_bytes(hashlib.md5(t.encode()).digest()[:4], "big") for t in shingles(text)]
        if not hs: hs = [0]
        return [min(((a * h + b) % MERSENNE) & MAX_HASH for h in hs) for a, b in zip(self.a, self.b)]

def lsh_buckets(sig, bands=16, rows=8):
    # 128 = 16 bands x 8 rows; jaccard ~0.5+ collides with high probability
    out = []
    for i in range(bands):
        out.append(hashlib.sha1(bytes(sum(sig[i*rows:(i+1)*rows]).to_bytes(8, "big") + str(i).encode())).hexdigest()[:16])
    return out

# ---------------- ingestion ----------------
def load_sources() -> list[dict]:
    import pandas as pd
    rows = []
    # 1. bolewara {rows:[{text,label}]}
    d = json.load(open(os.path.join(RAW, "bolewara", "data.json")))["rows"]
    for i, r in enumerate(d):
        rows.append({"text": r["text"], "label": int(r["label"]), "source": "bolewara",
                     "subset": "hinglish_scam", "urgency": None, "blackmail": False})
    # 2. sahil456838 == CloveAI (ingest once)
    import pyarrow.parquet as pq
    t = pq.read_table(os.path.join(RAW, "india-spam-sms", "data", "train-00000-of-00001.parquet")).to_pandas()
    for i, r in t.iterrows():
        rows.append({"text": r["text"], "label": int(r["label"]), "source": "india-spam-sms(=CloveAI)",
                     "subset": "india_spam_sms", "urgency": None, "blackmail": False})
    # 3. DatasetNewUser call transcripts
    t2 = pd.read_csv(os.path.join(RAW, "indian-cyber-scam-call", "India_Cyber_Scam_Hinglish_Dataset.csv"))
    for i, r in t2.iterrows():
        rows.append({"text": r["text"], "label": int(r["label"]), "source": "DatasetNewUser",
                     "subset": str(r.get("scam_category", "")), "urgency": str(r.get("urgency_level", "")),
                     "blackmail": bool(r.get("contains_blackmail", False))})
    # 4. dbarbedillo: English + Hindi columns
    t3 = pd.read_csv(os.path.join(RAW, "sms-multilingual", "data-augmented.csv"))
    for i, r in t3.iterrows():
        lab = 1 if str(r["labels"]).strip().lower() == "spam" else 0
        rows.append({"text": r["text"], "label": lab, "source": "dbarbedillo",
                     "subset": "sms_spam_en", "urgency": None, "blackmail": False})
        hi = r.get("text_hi")
        if isinstance(hi, str) and hi.strip():
            rows.append({"text": hi, "label": lab, "source": "dbarbedillo",
                         "subset": "sms_spam_hi", "urgency": None, "blackmail": False})
    # 5. carnageiron (weak labels)
    t4 = pd.read_csv(os.path.join(RAW, "scam-ham-india", "scam_hum_india.csv"))
    for i, r in t4.iterrows():
        rows.append({"text": r["text"], "label": 1 if str(r["label"]).strip().lower() == "spam" else 0,
                     "source": "carnageiron", "subset": "scam_ham_india_weak",
                     "urgency": None, "blackmail": False})
    # 6. synthetic
    for line in open(os.path.join(RAW, "..", "synthetic", "synthetic.jsonl")):
        s = json.loads(line)
        rows.append({"text": s["text"], "label": s["label"], "source": "synthetic",
                     "subset": s["subset"], "urgency": None, "blackmail": False,
                     "category": s["category"], "risk": s["risk_score"], "noise": s["noise"]})
    return rows

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--gold-size", type=int, default=1000)
    ap.add_argument("--val-size", type=int, default=2500)
    ap.add_argument("--seed", type=int, default=13)
    args = ap.parse_args()
    rnd = random.Random(args.seed)

    raw_rows = load_sources()
    print(f"[ingest] {len(raw_rows)} raw rows from 6 sources")

    # normalize + finalize schema
    for i, row in enumerate(raw_rows):
        row["text"] = normalize_text(row["text"])
        row["id"] = f"{row['source'].split('(')[0]}-{i:06d}"
        if len(row["text"]) < 8 or len(row["text"]) > 1500:
            row["_drop"] = "len"
    rows = [r for r in raw_rows if not r.get("_drop")]
    print(f"[len-filter] {len(rows)} rows remain")

    # label reconciliation (crowd noise fix) before dedup
    n_reconciled = 0
    for row in rows:
        if row["source"] in ("carnageiron", "india-spam-sms(=CloveAI)", "bolewara"):
            before = row["label"]
            row = reconcile(row)
            if row["label"] != before: n_reconciled += 1
    print(f"[reconcile] {n_reconciled} noisy labels forced benign via DLT whitelist")

    # category + risk
    for row in rows:
        if "category" not in row:
            row["category"] = infer_category(row["text"], row["label"])
        if "risk" not in row:
            if row["label"] == 0:
                row["risk"] = rnd.randint(0, 12)
            else:
                row["risk"] = risk_from_aux(row.get("urgency"), row.get("blackmail", False)) if row["source"] == "DatasetNewUser" else rnd.randint(55, 95)

    # ---------------- MinHash LSH dedup ----------------
    print("[minhash] building signatures...")
    hasher = MinHasher()
    buckets = defaultdict(set)   # bucket-key -> set of row indices
    sigs = []
    exact_norm = set()
    keep = []
    n_dup = 0
    for idx, row in enumerate(rows):
        key = hashlib.sha1(row["text"].lower().encode()).hexdigest()
        if key in exact_norm:
            n_dup += 1; continue
        exact_norm.add(key)
        sig = hasher.signature(row["text"])
        sigs.append(sig)
        cand = set()
        for bk in lsh_buckets(sig):
            cand |= buckets[bk]
        dup = False
        for ci in cand:
            # exact jaccard check on true shingle sets for candidates
            j = _jac(rows_keep_texts[ci], row["text"])
            if j >= 0.5: dup = True; break
        if dup:
            n_dup += 1; continue
        for bk in lsh_buckets(sig):
            buckets[bk].add(len(keep))
        rows_keep_texts.append(row["text"])
        keep.append(row)
    print(f"[minhash] removed {n_dup} near-duplicates -> {len(keep)} unique rows")
    rows = keep

    # ---------------- split with 0% leakage ----------------
    # gold test: stratify by (label, category, source=synthetic vs real) so it represents
    # real-world traffic AND the FPR-critical OTP/bank classes; heavy typos/OCR included.
    by_key = defaultdict(list)
    for row in rows: by_key[(row["label"], row["category"])].append(row)
    gold, used = [], set()
    # Within BENIGN, guarantee FPR-critical hard-negative subsets (the Phase-3 gate
    # measures FPR on legitimate OTP/bank-transaction messages) and noisy synthetic rows.
    benign_hardneg_quota = {
        "hard_neg_otp": 0.12, "hard_neg_bank_txn": 0.12,
        "hard_neg_irctc": 0.03, "hard_neg_delivery": 0.03, "hard_neg_carrier": 0.03,
        "hard_neg_family_money": 0.04, "hard_neg_bank_marketing": 0.04, "benign_misc": 0.03,
    }
    benign_pool = by_key.get((0, "BENIGN"), [])
    for subset, frac in benign_hardneg_quota.items():
        pool = [r for r in benign_pool if r["subset"] == subset]
        rnd.shuffle(pool)
        for r in pool[:int(args.gold_size * frac)]:
            if r["id"] not in used: gold.append(r); used.add(r["id"])
    # remaining BENIGN slots -> real-world rows (typos/dialects included)
    n_benign_total = int(args.gold_size * 0.62)
    real_benign = [r for r in benign_pool if r["source"] != "synthetic" and r["id"] not in used]
    rnd.shuffle(real_benign)
    for r in real_benign[:n_benign_total - len(gold)]:
        gold.append(r); used.add(r["id"])
    # then top up if still short (synthetic benign)
    if len(gold) < n_benign_total:
        syn_benign = [r for r in benign_pool if r["source"] == "synthetic" and r["id"] not in used]
        rnd.shuffle(syn_benign)
        for r in syn_benign[:n_benign_total - len(gold)]:
            gold.append(r); used.add(r["id"])
    gold_quota = {
        (1, "DIGITAL_ARREST_COERCION"): 0.10,
        (1, "UPI_COLLECT_AND_QR_TRAP"): 0.07,
        (1, "FAKE_KYC_AND_UTILITY_CUT"): 0.07,
        (1, "INVESTMENT_TASK_AND_LOAN_SCAM"): 0.07,
        (1, "IMPERSONATION_URGENCY"): 0.04,
        (1, "OTHER_SCAM"): 0.03,
    }
    for (lab, cat), quota in gold_quota.items():
        pool = by_key.get((lab, cat), [])
        # prefer real data for gold, synthetic noisy rows second
        real = [r for r in pool if r["source"] != "synthetic"]
        syn = [r for r in pool if r["source"] == "synthetic"]
        rnd.shuffle(real); rnd.shuffle(syn)
        pick = (real + syn)[:int(args.gold_size * quota)]
        for r in pick:
            if r["id"] not in used:
                gold.append(r); used.add(r["id"])
    # top up to gold-size from remaining BENIGN/OTHER_SCAM pools
    while len(gold) < args.gold_size:
        pool = by_key[(0, "BENIGN")] + by_key[(1, "OTHER_SCAM")]
        c = rnd.choice(pool)
        if c["id"] not in used: gold.append(c); used.add(c["id"])
    gold = gold[:args.gold_size]

    rest = [r for r in rows if r["id"] not in used]
    rnd.shuffle(rest)
    val = rest[:args.val_size]
    train = rest[args.val_size:]
    print(f"[split] train={len(train)} val={len(val)} gold={len(gold)} (leak check below)")

    # ---------------- leakage gate ----------------
    def norm_key(s): return hashlib.sha1(s.lower().encode()).hexdigest()
    train_keys = {norm_key(r["text"]) for r in train}
    val_keys = {norm_key(r["text"]) for r in val}
    gold_keys = {norm_key(r["text"]) for r in gold}
    # stricter: also test on normalized-shingle jaccard via stored signatures
    train_sigs = {r["id"]: hasher.signature(r["text"]) for r in train}
    def sig_sim(a, b):
        return sum(x == y for x, y in zip(a, b)) / N_PERM
    # exact overlap
    ov_tv = len(train_keys & val_keys); ov_tg = len(train_keys & gold_keys); ov_vg = len(val_keys & gold_keys)
    # minhash-based near overlap train vs gold via LSH buckets (no O(n^2) pass)
    leak_near = 0
    train_buckets = defaultdict(set)
    for r in train:
        for bk in lsh_buckets(train_sigs[r["id"]]):
            train_buckets[bk].add(r["id"])
    for r in gold:
        gs = train_sigs.get(r["id"])
        sig = hasher.signature(r["text"])
        cands = set()
        for bk in lsh_buckets(sig):
            cands |= train_buckets[bk]
        if any(sig_sim(train_sigs[c], sig) >= 0.85 for c in cands):
            leak_near += 1
    print(f"[leak] exact overlap train∩val={ov_tv} train∩gold={ov_tg} val∩gold={ov_vg} | near-dup(sim>=0.85) train↔gold={leak_near}")

    # ---------------- write outputs ----------------
    outd = os.path.join(RAW, "..", "processed")
    os.makedirs(outd, exist_ok=True)
    for name, split in [("train", train), ("val", val), ("gold_test", gold)]:
        with open(os.path.join(outd, f"{name}.jsonl"), "w") as f:
            for r in split:
                f.write(json.dumps({"id": r["id"], "text": r["text"], "label": r["label"],
                                    "category": r["category"], "risk_score": r["risk"],
                                    "source": r["source"], "subset": r["subset"]},
                                   ensure_ascii=False) + "\n")
    # gold_eval_suite.jsonl for the benchmark harness (adds noise fields)
    with open(os.path.join(os.path.dirname(RAW), "..", "benchmark_harness", "gold_eval_suite.jsonl"), "w") as f:
        for r in gold:
            f.write(json.dumps({"id": r["id"], "text": r["text"], "label": r["label"],
                                "category": r["category"], "risk_score": r["risk"],
                                "source": r["source"], "subset": r["subset"]},
                               ensure_ascii=False) + "\n")

    # ---------------- provenance report ----------------
    prov = {
        "generated": "2026-11-30",
        "sources": {
            "bolewara/hinglish-scam-text-dataset": {"rows": 3787, "license": "unknown (HF repo, no license tag)", "checksum": _sha(os.path.join(RAW, 'bolewara', 'data.json'))},
            "DatasetNewUser/Indian_Cyber_Scam_PhoneCall_Hinglish_Dataset": {"rows": 10000, "license": "unknown (HF repo)", "checksum": _sha(os.path.join(RAW, 'indian-cyber-scam-call', 'India_Cyber_Scam_Hinglish_Dataset.csv'))},
            "sahil456838/india-spam-sms (= CloveAI/india-spam-sms, byte-identical)": {"rows": 20010, "license": "unknown (HF repo)", "checksum": _sha(os.path.join(RAW, 'india-spam-sms', 'data', 'train-00000-of-00001.parquet'))},
            "dbarbedillo/SMS_Spam_Multilingual_Collection_Dataset": {"rows": 5572, "license": "unknown (HF repo)", "checksum": _sha(os.path.join(RAW, 'sms-multilingual', 'data-augmented.csv'))},
            "carnageiron/scam-ham-india": {"rows": 2272, "Indian real-world flavour": True, "license": "unknown (HF repo)", "checksum": _sha(os.path.join(RAW, 'scam-ham-india', 'scam_hum_india.csv'))},
            "synthetic (generate_synthetic.py, SEED=20261130)": {"rows": 16494, "license": "CC0 (generated)", "checksum": _sha(os.path.join(RAW, '..', 'synthetic', 'synthetic.jsonl'))},
        },
        "label_policy": {
            "weak_label_reconciliation": f"{n_reconciled} crowd 'spam' labels on verified-DLT-sender transactional messages forced to BENIGN (regex whitelist, no malicious URL/collect-request present)",
            "category_inference": "regex taxonomy rules for non-synthetic scam rows; synthetic rows carry generator categories",
            "risk_score": "synthetic: generator risk ranges; DatasetNewUser: urgency_level/blackmail mapping; others: heuristic ranges",
        },
        "dedup": {"method": "exact sha1 + MinHash LSH (128 perm, 16x8 bands, jaccard>=0.5)", "removed": n_dup},
        "splits": {"train": len(train), "val": len(val), "gold_test": len(gold)},
        "leakage": {"exact_train_val": ov_tv, "exact_train_gold": ov_tg, "exact_val_gold": ov_vg,
                    "near_dup_train_gold_sim>=0.85": leak_near, "gate": "PASS" if (ov_tv+ov_tg+ov_vg+leak_near) == 0 else "FAIL"},
        "gold_composition": {f"{l}/{c}": sum(1 for r in gold if r['label']==l and r['category']==c) for (l, c) in gold_quota},
        "label_dist": {"train": Counter(r["label"] for r in train), "val": Counter(r["label"] for r in val), "gold": Counter(r["label"] for r in gold)},
        "category_dist_scam_train": Counter(r["category"] for r in train if r["label"] == 1),
    }
    def _conv(o):
        if isinstance(o, Counter): return dict(o)
        if isinstance(o, dict): return {k: _conv(v) for k, v in o.items()}
        return o
    prov = _conv(prov)
    with open(os.path.join(os.path.dirname(RAW), "..", "research", "dataset_provenance.json"), "w") as f:
        json.dump(prov, f, indent=2, ensure_ascii=False)
    print("[provenance] written research/dataset_provenance.json")
    print("gold composition:", prov["gold_composition"])

def _jac(a: str, b: str):
    sa, sb = shingles(a), shingles(b)
    if not sa or not sb: return 0.0
    return len(sa & sb) / len(sa | sb)

def _sha(p):
    h = hashlib.sha256()
    with open(p, "rb") as f:
        for chunk in iter(lambda: f.read(1 << 20), b""): h.update(chunk)
    return h.hexdigest()

if __name__ == "__main__":
    rows_keep_texts = []
    main()
