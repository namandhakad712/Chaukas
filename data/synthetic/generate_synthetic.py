#!/usr/bin/env python3
"""Synthetic Indian scam / hard-negative generator for the Frugal Edge Scam Shield.

Generates >= 15,000 code-mixed Hinglish / Devanagari / regional-flavour rows across the
5 scam taxonomies + hard-negative benign classes (real bank alerts, OTPs, IRCTC, delivery,
family money chats). Deterministic under SEED.

Usage: python3 data/synthetic/generate_synthetic.py --out data/synthetic/synthetic.jsonl
"""
import argparse, json, random, re, unicodedata

SEED = 20261130

# ------------------------------------------------------------------ helpers
BANKS = ["SBI", "HDFC", "ICICI", "Axis", "PNB", "Kotak", "Yes", "IDFC", "Bank of Baroda", "Canara"]
BANK_HDR = ["HDFCBK", "SBIINB", "ICICIB", "AXISBK", "KOTAKB", "PNBANK", "IDFCFB", "BOBANK", "YBLBANK"]
CARRIERS = ["Jio", "Airtel", "Vi", "BSNL"]
OTP_MSG = ["OTP", "One Time Password", "password", "code"]
DELIERY_APPS = ["Swiggy", "Zomato", "Blinkit", "Zepto", "Domino's", "Amazon", "Flipkart", "Myntra", "Delhivery", "Blue Dart", "Ekart"]
CITIES = ["Mumbai", "Delhi", "Pune", "Patna", "Lucknow", "Jaipur", "Surat", "Indore", "Kanpur", "Nagpur", "Bhopal", "Ranchi", "Guwahati", "Coimbatore", "Vizag"]
AGENCIES = ["CBI", "TRAI", "Mumbai Police Cyber Cell", "Delhi Police", "Narcotics Control Bureau", "Customs Department", "Cyber Crime Branch", "Enforcement Directorate"]
COURIERS = ["FedEx", "DHL", "Bluedart", "Aramex"]
UPI_APPS = ["GPay", "PhonePe", "Paytm", "BHIM", "Amazon Pay"]
VIDEO_APPS = ["Skype", "WhatsApp video call", "Zoom", "Google Meet"]

def rnd_amount(r, lo=500, hi=250000, step=100):
    return step * r.randrange(lo // step, hi // step)

def rnd_acct(r):  # masked account / card
    return "XX" + str(r.randrange(1000, 9999))

def rnd_phone(r):
    return f"9{r.randrange(100000000, 999999999)}" if r.random() < .5 else f"8{r.randrange(100000000, 999999999)}"

def rnd_upi(r):
    return r.choice(["okhdfcbank", "okicici", "ybl", "paytm", "oksbi", "axl"]) + r.choice(["", "."]) + "".join(r.choice("abcdefghijklmnopqrstuvwxyz") for _ in range(r.randrange(6, 10)))

def rnd_url(r, brand=None):
    brand = brand or r.choice(["bank", "verify", "secure", "reward", "kyc", "refund", "bill", "claim", "update", "pay"])
    tld = r.choice(["in", "com", "co.in", "net", "org", "xyz", "online", "live"])
    n = r.randrange(100, 9999)
    schemes = [f"http://{brand}-{r.choice(['secure','verify','update','reward'])}{n}.{tld}",
               f"https://{brand}{n}.{tld}/{r.choice(['login','verify','claim','update','index'])}.html",
               f"http://bit.ly/{''.join(r.choice('abcdefghjkmnpqrstuvwxyz23456789') for _ in range(r.randrange(6,10)))}",
               f"hxxp://{brand}-{n}.{tld}",
               f"http://{r.randrange(11,99)}.{r.randrange(11,99)}.{r.randrange(11,99)}.{r.randrange(11,99)}/{brand}.apk",
               f"https://tinyurl.com/{r.randrange(1000000,9999999)}",
               f"{brand}-app.{tld}/download.apk"]
    return r.choice(schemes)

HIN_NUM = {"0":"०","1":"१","2":"२","3":"३","4":"४","5":"५","6":"६","7":"७","8":"८","9":"९"}
def devanagari_digits(s):
    return "".join(HIN_NUM.get(c, c) for c in s)

def typo(r, s, p=0.35):
    """Apply realistic WhatsApp-style noise: dropped/duplicated chars, missing spaces, leet."""
    if not s: return s
    out = list(s)
    for _ in range(int(len(s) * 0.03) + 1):
        i = r.randrange(0, max(1, len(out) - 1))
        op = r.random()
        if op < .3 and out[i].isalpha():
            out[i] = r.choice("abcdefghijklmnopqrstuvwxyz")
        elif op < .5 and len(out) > 8:
            del out[i]
        elif op < .7 and out[i].isalpha():
            out.insert(i, out[i])
        elif op < .85:
            j = min(i + 1, len(out) - 1)
            out[i], out[j] = out[j], out[i]
    s = "".join(out)
    if r.random() < p * .5:  # missing space
        s = re.sub(r"(\w) (\w)", r"\1\2", s, count=1)
    if r.random() < p * .5:  # leet
        s = s.replace("o", "0", 1) if r.random() < .5 else s.replace("i", "1", 1)
    if r.random() < .2:  # ALL CAPS urgency
        s = s.upper()
    return s

def ocr_noise(r, s):
    for a, b in [("rn", "m"), ("cl", "d"), ("0", "O"), ("l", "1"), ("O", "0"), ("S", "5"), ("B", "8"), ("₹", "Rs.")]:
        if a in s and r.random() < .4:
            s = s.replace(a, b, 1)
    return s

# ------------------------------------------------------------------ scam templates
# each: (fn(r) -> text, category, risk_range)
def t_digital_arrest(r):
    a = r.choice(AGENCIES); c = r.choice(COURIERS); amt = rnd_amount(r, 20000, 850000)
    url = rnd_url(r, "cyber") if r.random() < .4 else ""
    ph = rnd_phone(r)
    return r.choice([
        f"{a} officer speaking. A {c} parcel sent on your Aadhaar contains illegal items. Case registered. Join {r.choice(VIDEO_APPS)} immediately for verification, else arrest warrant will be issued today. Officer ID {r.randrange(1000,9999)}. {url}",
        f"Namaste, main {a} se bol raha hoon. Aapke naam ka parcel {c} courier mein pakda gaya hai jisme drugs hai. Abhi {r.choice(VIDEO_APPS)} pe aao, video verification karna hai, warna account freeze aur court case. Adv {ph}.",
        f"CYBER FRAUD ALERT: Your bank account has been used for money laundering. {a} has issued a DIGITAL ARREST order. Remain on video call on {r.choice(VIDEO_APPS)} until verification completes. Non-compliance = {amt} penalty + 7 yrs jail. {url}",
        f"Sir main Mumbai Police Cyber Cell se bol raha hoon. Aapka ATM card galat transaction mein use hua hai. Pura din video call pe rahiye, phone katti mat karna. Aadhaar aur PAN camera pe dikhana hoga. Verification deposit {amt} karwana hoga, baad mein wapas mil jayega.",
        f"{c}: Your parcel with 2 passports + 140g MDMA is held at customs. Case no {r.randrange(100,999)}/2026. Pay clearance {amt} or face {a} prosecution. Download summons: {url}",
        f"TRAI: Your mobile number will be deactivated in 2 hours due to cybercrime complaint. Press 1 to speak to {a} officer. Video verification mandatory. Ignoring this = digital arrest warrant.",
        f"मैं {a} से बोल रहा हूँ। आपके खिलाफ मनी लॉन्ड्रिंग का केस दर्ज हुआ है। अभी {r.choice(VIDEO_APPS)} पर वीडियो कॉल आएँ, पूछताछ चलेगी। फोन बंद किया तो अरेस्ट वारंट निकल जाएगा। रिकव्हरी राशि {devanagari_digits(str(amt))} रुपये जमा करें।",
        f"This is {r.choice(AGENCIES)} legal department. You are under digital surveillance. To avoid physical arrest, cooperate with online interrogation via {r.choice(VIDEO_APPS)} and keep your camera on. Transfer security deposit {amt} to escrow a/c, refundable after clean chit. {ph}",
    ])

def t_upi_trap(r):
    amt = rnd_amount(r, 200, 60000); ph = rnd_phone(r); url = rnd_url(r, "upi")
    upi = rnd_upi(r)
    return r.choice([
        f"[{r.choice(UPI_APPS)}] {r.choice(['Rahul','Sunil','Priya','Anil','Vikas'])} sent you a collect request of Rs.{amt}. To RECEIVE money enter your UPI PIN. Do not share OTP. Ref: UPI{r.randrange(10**9,10**10)}",
        f"Congrats! You have won Rs.{amt} cashback from {r.choice(BANKS)} {r.choice(['Reward','Lucky Draw','Mega Bonus'])} Scheme. To receive, approve the pending collect request and enter PIN: {url}",
        f"Bhai galti se paise aa gaye the, wapas bhej diye? Check karo, mujhe {amt} ka collect request bheja hai, receive karne ke liye PIN daal dena. Jaldi karna bitte. - {r.choice(['Ravi','Guddu'])}",
        f"OLX buyer: I am {r.choice(['Army officer','Paramilitary','BSF jawan'])} posted at border, cannot talk. I will pay extra {amt//10} for urgent sale. Accept my GPay request, enter your PIN to verify your account, transporter will pick up today. {ph}",
        f"Your refund of Rs.{amt} is pending. Scan the QR code sent on WhatsApp to receive instantly. Note: QR must be scanned within 10 minutes. Helpline {ph}. {url}",
        f"Paise receive karne ke liye PIN daalein. {r.choice(UPI_APPS)} request from {upi} Rs.{amt}. Aapka payment turant credit hoga. Customer care {ph}.",
        f"Guaranteed refund of ₹{amt} for your cancelled order. We could not deliver to your address. Please approve this collect request with UPI PIN so money reaches your bank: {url}",
        f"Ye mera QR hai, bas scan karke PIN daal do, ₹{amt} turant mil jayenge. Bonus offer sirf aaj ke liye. {ph}",
        f"JOB OFFER: part-time liking job. Withdrawal fee Rs.{amt//10} to be paid via this collect request; company will refund with first salary. {url}",
    ])

def t_kyc_utility(r):
    bank = r.choice(BANKS); amt = rnd_amount(r, 199, 40000); url = rnd_url(r, "kyc")
    ph = rnd_phone(r)
    return r.choice([
        f"Dear Customer, Your {bank} KYC has EXPID. Update before tonight or account will be permanently blocked. Update now: {url}",
        f"{bank}: Your net banking will be suspended in 12 hours due to KYC incomplete. Re-verify at {url} (Do not ignore)",
        f"Bijli Vibhag: Aapka connection aaj raat {r.randrange(8,11)} baje kat jayega kyonki November ka bill {amt} pending hai. Turant payment karein: {url} - Bedag viyogikaran se bachne ke liye.",
        f"ELECTRICITY BOARD: Last warning! Your meter will be disconnected TONIGHT for non-payment of Rs.{amt}. Pay immediately at {url} to restore within 30 min. Complaint no {r.randrange(1000,9999)}.",
        f"Your PAN card has been suspended due to incomplete Aadhaar linking. Link before last date else Rs.{amt} penalty. Verify: {url}",
        f"Dear {bank} customer, your debit card is blocked temporarily. Unblocking requires instant verification: {url}. SBI helpline never calls for OTP.",
        f"Aapka {bank} account block ho jayega. KYC update ke liye ye app install karo: {url} (official {bank} KYC app). Password: {r.randrange(1000,9999)}",
        f"DTH/Recharge alert: Your {r.choice(CARRIERS)} number verification failed. SIM will be blocked in 24 hrs. Complete eKYC with Aadhaar OTP: {ph} pe call karo ya {url}",
        f"[{r.choice(CARRIERS)} IMPORTANT] Your SIM card registration is incomplete as per TRAI rules. Your number will be deactivated tonight. Update via {url}",
        f"Sir {amt} ka bill pending hai, aaj hi nahi bhara to connection cut ho jayega. Pay link: {url} - MSEDCL",
        f"Your FASTag is blacklisted. Recharge immediately to avoid penalty of Rs.{amt}: {url} (NHAI official)",
        f"Game/iCell: Your Netflix subscription auto-debit failed. Update card: {url}",
    ])

def t_investment_task(r):
    amt = rnd_amount(r, 500, 900000); ph = rnd_phone(r); url = rnd_url(r, "earn")
    tg = " ".join("".join(r.choice("abcdefghjkmnpqrstuvwxyz") for _ in range(r.randrange(4, 7))) for _ in range(2))
    return r.choice([
        f"Part-time job! Earn Rs.{amt//30} daily by liking YouTube videos. Telegram task group: @{tg}. Registration fee Rs.{r.randrange(199,999)} refundable with first payout. {ph}",
        f"PREPAID TASK: Complete 3 tasks daily and earn {amt//10}. Task 1 done. To receive payment you must first complete paid task of Rs.{r.randrange(199,1499)} (refundable). Telegram: @{tg}",
        f"Invest {amt//10} today, get {amt} in 72 hours. Guaranteed return trading group. Join fast, only {r.randrange(2,9)} slots left. {url}",
        f"Movie promotion task: subscribe channel, like, screenshot and send. Daily income Rs.{r.randrange(300,800)}. Withdrawal after completing prepaid tasks. Receptionist @{tg}",
        f"Congratulations! You are selected for VIP crypto signal group. Minimum investment {amt//20} USDT. Daily 12% return guaranteed. Withdraw anytime after 7 days. {ph}",
        f"LOAN APPROVED: Rs.{amt} instantly in your bank without documents. Only processing fee Rs.{r.randrange(299,1999)}. Download app: {url}",
        f"Recovery Agent: Aapka loan {amt} overdue hai. Aaj tak repayment nahi kiya. Humare paas aapke contacts aur photos hai, sabko bhej denge. Abhi {amt//2} bhejo, baaki maaf. {ph}",
        f"Instant loan app: your repayment is 5 days overdue. We have accessed your phone contacts and gallery. Pay now or your edited photos will be viral on WhatsApp groups of your family. Pay: {url}",
        f"Earn from home! Simple data entry job. Daily Rs.{r.randrange(500,1500)} payout on {r.choice(UPI_APPS)}. Training fee Rs.{r.randrange(99,499)} one time. Hurry limited seats. {ph}",
        f"Mutual fund guaranteed double return scheme by SEBI registered advisor. Invest {amt//10} get {amt} in 45 days. Government of India scheme. {url}",
    ])

def t_impersonation(r):
    amt = rnd_amount(r, 2000, 150000); ph = rnd_phone(r)
    rel = r.choice(["Papa ka dost", "Mummy ki friend", "Bhatije", "Chacha", "Mausi", "Padosi uncle", "Cousin"])
    who = r.choice(["Rahul", "Sumit", "Vikas", "Ankit", "Deepak", "Ramesh"])
    return r.choice([
        f"Beta main {rel} bol raha hoon. {who} hospital mein admit hai, urgent operation ke liye {amt} chahiye. Turant is naye number pe bhejo. Papa ko abhi mat batana. {ph}",
        f"Sir mera phone kharab ho gaya hai, ye mera naya number hai. Save kar lo. Kal {amt} udhaar dena, sochna mat, wapas de dunga. - {who} (Mama ji)",
        f"Hi, this is your boss. I'm in a meeting, can't talk. Buy {r.randrange(2,10)} Amazon Pay gift cards worth {amt} urgently and send me the codes on WhatsApp. Will reimburse with salary.",
        f"Mummy ka phone hai beta, ghar ka Wi-Fi bill {amt} pending hai, main busy hoon, ye number se GPay kar dena. Jaldi. - Maa",
        f"Beta dadi ko bukhar hai, medicine ke liye {amt} chahiye turant, main office mein hoon, Paytm kar do is number pe. - Papa",
        f"Yaar main tourist place pe phas gaya hoon, phone aur wallet chori ho gaya. Ye borrowed number hai. {amt} bhej de bhai, wapas pahunch ke de dunga. - {who}",
        f"Sir, main aapke office ka new accountant bol raha hoon. Salary process karne ke liye urgent {amt} ka vendor payment karna hai, ye account pe bhejo, MD ne bola hai. {ph}",
        f"Board exam fees {amt} kal last date hai beta, main school se hoon, ye personal account pe bhej dena school account mein problem aa gayi hai. - Class teacher",
    ])

SCAM_TEMPLATES = [
    (t_digital_arrest, "DIGITAL_ARREST_COERCION", (82, 99)),
    (t_upi_trap, "UPI_COLLECT_AND_QR_TRAP", (72, 95)),
    (t_kyc_utility, "FAKE_KYC_AND_UTILITY_CUT", (60, 92)),
    (t_investment_task, "INVESTMENT_TASK_AND_LOAN_SCAM", (55, 90)),
    (t_impersonation, "IMPERSONATION_URGENCY", (50, 88)),
]

# ------------------------------------------------------------------ benign templates
def b_bank_txn(r):
    h = r.choice(BANK_HDR); amt = rnd_amount(r, 100, 90000); ac = rnd_acct(r)
    typ = r.choice(["UPI/", "Card/", "IMPS/", "NFS/", "ACH/"])
    merch = r.choice(["ZOMATO", "SWIGGY", "AMAZON", "BIGBASKET", "IRCTC", "PETROL", "RELIANCE", "DMART", "MEDPLUS", "NPCI"])
    return r.choice([
        f"{h}: Rs.{amt} debited from a/c {ac} on {r.randrange(1,28)}-11-26 towards {typ}{merch}. Not you? Call 1800{r.randrange(100000,999999)} (tollfree) or block card via app. Never share OTP.",
        f"{h}: Rs.{amt} credited to a/c {ac} on 30-11-26 by {typ}Ref no {r.randrange(10**11,10**12)}. -{r.choice(BANKS)}",
        f"{h}: Your a/c {ac} will be credited with Rs.{amt} salary on 01-12-26. Available bal after credit Rs.{rnd_amount(r, 1000, 200000)}. Do not share your UPI PIN with anyone.",
    ])

def b_otp(r):
    h = r.choice(BANK_HDR + ["JioPay", "AMAZONIN", "FLIPKRT", "PAYTMB", "GPAYIN", "IRCTC"])
    code = r.randrange(100000, 999999)
    purpose = r.choice(["login", "payment of Rs." + str(rnd_amount(r, 100, 25000)), "UPI registration", "card verification", "beneficiary addition", "wallet top-up", "delivery"])
    return r.choice([
        f"{code} is your {r.choice(OTP_MSG)} for {purpose}. Valid till {r.randrange(10,30)}:{r.randrange(10,59)}. {r.choice(BANKS)} never calls you asking for OTP. DO NOT share it with anyone.",
        f"{h}: {code} is the OTP for {purpose}. It is valid for 10 minutes. Please do not share this OTP with anyone, including bank officials. {-1 if False else ''}".strip(),
        f"Your one-time password is {code}. Use it to complete {purpose}. Never share this code, even with someone claiming to be from the bank.",
        f"{code}-Disha's OTP for order delivery. Share ONLY with delivery partner, not on calls. {r.choice(DELIERY_APPS)}",
    ])

def b_irctc(r):
    pnr = "".join(str(r.randrange(1, 9)) for _ in range(10))
    tr = r.randrange(12000, 22999)
    return r.choice([
        f"IRCTC: PNR {pnr}, Train {tr}/{r.choice(['Rajdhani','Shatabdi','Duronto','SF Exp','Exp'])}, DOJ 05-12-26, {r.choice(['CNF','RAC','WL'])} B{r.randrange(1,8)}/{r.randrange(10,70)}, Coach S{r.randrange(1,9)}. Chart prepared.",
        f"Indian Railways: Train {tr} is delayed by {r.randrange(30, 300)} min and now expected at {r.randrange(10,23)}:{r.randrange(10,59)}. PNR {pnr}. -NTES",
        f"IRCTC ticket cancelled. Refund of Rs.{rnd_amount(r, 200, 3000)} credited to source account in 3-5 working days. PNR {pnr}.",
    ])

def b_delivery(r):
    app = r.choice(DELIERY_APPS); amt = rnd_amount(r, 90, 4500)
    code = r.randrange(1000, 9999)
    return r.choice([
        f"{app}: Order #{r.randrange(10**8, 10**9)} out for delivery. Your delivery OTP is {code}. Track: {r.choice(['swig','zom','blink','zepto','amzn'])}.in/live/{r.randrange(10**7,10**8)}. Please keep phone handy.",
        f"{app}: Your order of Rs.{amt} will arrive today between {r.randrange(10,19)}-{r.randrange(20,23)}pm. Delivered by {r.choice(['Suresh','Ramesh','Vijay','Imran'])} ({rnd_phone(r)}).",
        f"{app}: Order delivered. Rate your experience & earn {r.choice(['Swiggy Money','Zomato Credits','50 coins'])}. Invoice: bill-{r.randrange(10**7,10**8)}.pdf",
        f"Delhivery: Shipment {r.randrange(10**10,10**11)} has reached {r.choice(CITIES)} hub. Expected delivery {r.randrange(1,4)} Dec. Track via app.",
    ])

def b_carrier(r):
    c = r.choice(CARRIERS); amt = r.choice([119, 179, 199, 239, 299, 399, 449, 666, 719, 2999])
    return r.choice([
        f"{c}: Recharge of Rs.{amt} successful on {rnd_phone(r)}. Validity till {r.randrange(1,28)}/12/26. Data balance: {r.choice(['1.5GB/day','2GB/day','2.5GB/day','3GB/day'])}. Enjoy!",
        f"{c}: Your daily data pack is exhausted. Daily {r.choice(['1','2'])}GB data renewed at 12 AM. Dial {r.choice(['*333','*121','*199'])} for balance.",
        f"{c} Thanks: Your Postpaid bill of Rs.{rnd_amount(r, 300, 4000)} is generated. Due date 15-12-26. Pay via app to win rewards.",
        f"{c}: Data usage warning - you have consumed 50% of your daily quota.",
    ])

def b_family(r):
    amt = rnd_amount(r, 50, 6500)
    return r.choice([
        f"Bhai 500 gpay kar dena chai ke liye, shaam ko deta hoon",
        f"Beta doodh aur bread le aana aate waqt, paise main de dungi",
        f"Maa ne kaha shaam tak ghar aa jao, sab wait kar rahe hain",
        f"Yaar rent ka hissa {amt} bhej dena, malik ne aaj maanga. Paytm pe kar dena",
        f"Bro last night ka dinner bill split kar lena, mera {amt} aata hai. GPay kar dena",
        f"Papa ne paise bhej diye? Check kar lena, GPay pe bheje the",
        f"Dinner 8 baje fix hai na? Main book kar deta hoon, tum {amt//2} apna hissa de dena",
        f"Bhabhi ko kehna aata hoon to ghar ki keys sath laana",
        f"College ke fees ke liye papa se baat kar lena, {amt} ka balance hai abhi",
        f"Aaj salary credit ho gayi, kaash cycle kharid paata is baar",
    ])

def b_bank_marketing(r):
    h = r.choice(BANK_HDR); bank = r.choice(BANKS)
    return r.choice([
        f"{h}: Dear Customer, enjoy pre-approved personal loan up to Rs.{rnd_amount(r, 50000, 500000)} at {r.randrange(9,15)}.{r.randrange(0,9)}% p.a. Apply on {bank} official app. T&C apply.",
        f"{h}: FD rates revised! Get up to {r.randrange(6,8)}.{r.randrange(0,9)}% p.a. on {r.randrange(1,3)}-year FDs. Book instantly via {bank} app/iNet Banking.",
        f"{h}: Your credit card bill of Rs.{rnd_amount(r, 500, 50000)} is due on {r.randrange(5,25)}-12-26. Pay via app to avoid interest. -{bank}",
        f"{h}: EMI of Rs.{rnd_amount(r, 1000, 25000)} for loan a/c {rnd_acct(r)} debited successfully. Next EMI on 05-12-26.",
    ])

def b_appt_misc(r):
    return r.choice([
        f"Dr. {r.choice(['Sharma','Iyer','Reddy','Patil','Khan'])}'s Clinic: Appointment confirmed for {r.randrange(1,28)} Dec, {r.randrange(10,18)}:{r.choice(['00','30'])}. Please arrive 10 min early.",
        f"Apollo Hospitals: Your health check-up report is ready. Collect from reception or download from Apollo app.",
        f"Springfield School: Dear Parent, PTM scheduled on Saturday {r.randrange(1,28)} Dec {r.randrange(9,14)} AM. Fees for Term 2 due {r.randrange(5,20)} Dec.",
        f"GAS AGENCY: Your Indane cylinder booking confirmed. Delivery in 2-3 days. Booking no {r.randrange(10**5,10**6)}.",
        f"Voter Helpline: Your Voter ID card is ready for collection at {r.choice(CITIES)} election office. Carry reference no {r.randrange(10**8,10**9)}.",
        f"Payment reminder: Society maintenance Rs.{rnd_amount(r, 500, 5000)} for Q4 due {r.randrange(1,28)}-12-26. -RWA",
        f"Your EPFO passcode: {r.randrange(1000,9999)}. Valid 30 minutes. -EPFO",
        f"Naukri.com: {r.randrange(2,9)} new jobs match your profile. Login to view. -Naukri",
        f"Team lunch is at 1pm today, please be on time!",
        f"Netflix: Your subscription renews on 12-12-26 for Rs.{r.choice([149,199,499,649])}. Manage plans in app.",
        f"Domino's: Your order #{r.randrange(10**8,10**9)} is being baked! Arriving in {r.randrange(15,45)} min.",
        f"Aadhaar: Your update request {r.randrange(1000,9999)} has been approved. -UIDAI",
        f"DigiLocker: Document fetched successfully from issuer. Manage at digilocker.gov.in",
        f"Aarogya Setu: You have successfully checked-in. Stay safe!",
    ])

BENIGN_TEMPLATES = [
    (b_bank_txn, "hard_neg_bank_txn", (0, 12)),
    (b_otp, "hard_neg_otp", (0, 8)),
    (b_irctc, "hard_neg_irctc", (0, 8)),
    (b_delivery, "hard_neg_delivery", (0, 6)),
    (b_carrier, "hard_neg_carrier", (0, 6)),
    (b_family, "hard_neg_family_money", (0, 10)),
    (b_bank_marketing, "hard_neg_bank_marketing", (0, 10)),
    (b_appt_misc, "benign_misc", (0, 6)),
]

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--out", default="data/synthetic/synthetic.jsonl")
    ap.add_argument("--n-scam", type=int, default=8500)
    ap.add_argument("--n-benign", type=int, default=8000)
    args = ap.parse_args()
    r = random.Random(SEED)
    rows = []
    # scam: balanced across 5 taxonomies
    per_cat = args.n_scam // len(SCAM_TEMPLATES)
    for fn, cat, risk in SCAM_TEMPLATES:
        for _ in range(per_cat):
            text = fn(r)
            noise = r.random()
            if noise < .22: text = typo(r, text)
            elif noise < .30: text = ocr_noise(r, text)
            rows.append({"text": text, "label": 1, "category": cat,
                         "risk_score": r.randint(*risk), "source": "synthetic",
                         "subset": cat.lower(), "noise": noise < .30})
    # benign: OTP and bank txn get extra weight (the FPR-critical classes)
    weights = {"hard_neg_otp": 2.2, "hard_neg_bank_txn": 2.2, "hard_neg_family_money": 1.6,
               "hard_neg_bank_marketing": 1.2, "hard_neg_irctc": 1.0, "hard_neg_delivery": 1.0,
               "hard_neg_carrier": 1.0, "benign_misc": 1.6}
    total_w = sum(weights.values())
    counts = {k: int(args.n_benign * w / total_w) for k, w in weights.items()}
    for fn, subset, risk in BENIGN_TEMPLATES:
        for _ in range(counts[subset]):
            text = fn(r)
            noise = r.random()
            if noise < .18: text = typo(r, text)
            elif noise < .25: text = ocr_noise(r, text)
            rows.append({"text": text, "label": 0, "category": "BENIGN",
                         "risk_score": r.randint(*risk), "source": "synthetic",
                         "subset": subset, "noise": noise < .25})
    r.shuffle(rows)
    import os
    os.makedirs(os.path.dirname(args.out), exist_ok=True)
    with open(args.out, "w") as f:
        for i, row in enumerate(rows):
            row["id"] = f"synth-{i:06d}"
            f.write(json.dumps(row, ensure_ascii=False) + "\n")
    from collections import Counter
    print(f"wrote {len(rows)} synthetic rows -> {args.out}")
    print("scam:", Counter(x['category'] for x in rows if x['label']==1))
    print("benign:", Counter(x['subset'] for x in rows if x['label']==0))

if __name__ == "__main__":
    main()
