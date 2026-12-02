"use client";

import * as React from "react";
import { useTheme } from "next-themes";
import { DitherCanvas } from "@/components/canvas/dither-canvas";
import { QuantMatrix } from "@/components/site/quant-matrix";
import {
  StatusBar,
  TabBar,
  ScreenHead,
  RiskBadge,
  Switch,
  Seg,
  Pill,
  HairRow,
  Term,
  type RiskLevel,
} from "./atoms";

/* ------------------------------------------------------------------ */
/* STATE + TYPES                                                       */
/* ------------------------------------------------------------------ */

export type ScreenId =
  | "splash"
  | "onboarding"
  | "language"
  | "permissions"
  | "brain"
  | "home"
  | "home-alert"
  | "feed"
  | "arrest"
  | "upi"
  | "otp"
  | "panic"
  | "notifs"
  | "family"
  | "weekly"
  | "settings"
  | "trusted"
  | "privacy";

export interface ShieldState {
  lang: string;
  granted: boolean;
  battery: boolean;
  armed: boolean;
  threat: boolean;
  hdfcTrusted: boolean;
  sensitivity: string;
  notifAlarm: boolean;
  notifQuiet: boolean;
  notifFamily: boolean;
  trusted: Record<string, boolean>;
}

export interface ScreenProps {
  go: (id: ScreenId) => void;
  state: ShieldState;
  set: <K extends keyof ShieldState>(k: K, v: ShieldState[K]) => void;
}

/* ------------------------------------------------------------------ */
/* DATA — real Indian scam patterns                                    */
/* ------------------------------------------------------------------ */

interface Msg {
  id: string;
  from: string;
  text: string;
  level: RiskLevel;
  time: string;
}

const LIVE_MSG: Msg = {
  id: "live",
  from: "UNKNOWN · +91 78420",
  text: "CBI video call starts in 10 min. FIR 2026/881. Do NOT tell family. Deposit ₹2,40,000 to cancel arrest.",
  level: "critical",
  time: "NOW",
};

const HOME_MSGS: Msg[] = [
  { id: "bpesco", from: "BP-ESCO BILL", text: "Electricity off tonight 9:30 PM. Pay via app to reconnect: bit.ly/bpesco-now", level: "critical", time: "21:04" },
  { id: "rbl", from: "+91 99311", text: "Collect request ₹9,999 from 'rblbank.refund@ybl'. Enter UPI PIN to receive refund.", level: "critical", time: "20:58" },
  { id: "hdfc", from: "HDFC-BNK · verified", text: "OTP 483920 for ₹1,500 txn at Amazon. Never share this OTP. -HDFC Bank", level: "safe", time: "20:41" },
  { id: "parcel", from: "PK-DELIVERY", text: "Parcel held at Mumbai customs. Pay ₹2,500 clearance fee: upi://pay?cu=INR…", level: "suspect", time: "19:12" },
  { id: "kbc", from: "+91 61002", text: "Congratulations! KBC lucky draw ₹25,00,000. Send ₹5,000 registration fee first.", level: "critical", time: "18:33" },
  { id: "swiggy", from: "SWIGGY", text: "Order dispatched. Arriving in 24 min. Track live in app.", level: "safe", time: "18:02" },
];

const FEED_DAYS: { day: string; count: string; msgs: Msg[] }[] = [
  {
    day: "AAJ",
    count: "14 SCANNED · 2 BLOCKED",
    msgs: [
      { id: "loanapk", from: "LOAN-BHARO", text: "₹2L instant loan! Install APK: tinyurl/loan-bharo No CIBIL check.", level: "critical", time: "21:04" },
      { id: "jio", from: "JIO-CARE · verified", text: "Recharge of ₹239 successful. Valid till 02 Jan. -Jio", level: "safe", time: "16:20" },
    ],
  },
  {
    day: "KAL",
    count: "22 SCANNED · 3 BLOCKED",
    msgs: [
      { id: "trai", from: "+91 41900", text: "TRAI: Illegal activities on your SIM. Press 1 to speak to officer, else SIM blocked in 2 hrs.", level: "critical", time: "20:44" },
      { id: "bpe2", from: "BP-ESCO BILL", text: "Final notice: bill ₹1,240 overdue. Pay now bit.ly/bpesco-now", level: "suspect", time: "14:03" },
      { id: "gpay", from: "GPAY · verified", text: "₹500 received from Ramesh K. Balance ₹4,120.", level: "safe", time: "11:31" },
    ],
  },
  {
    day: "12 DEC",
    count: "19 SCANNED · 1 BLOCKED",
    msgs: [
      { id: "adhaar", from: "UIDAI-FK", text: "Your Aadhaar-PAN link expired. Update KYC: bit.ly/aadhaar-pan2", level: "critical", time: "18:47" },
      { id: "swg", from: "SWIGGY", text: "Priya delivered your order. Rate and get ₹30.", level: "safe", time: "13:09" },
    ],
  },
];

const VERDICTS = {
  arrest: {
    kicker: "VERDICT · DIGITAL ARREST · 21:06",
    level: "critical" as RiskLevel,
    from: "UNKNOWN · +91 78420",
    via: "SMS · sender never seen before",
    body: "CBI officer Rohan speaking. FIR 2026/881 filed against your Aadhaar. A police video call starts in 10 minutes. Stay on the line. Do NOT tell family. Deposit ₹2,40,000 into the RBI verification account to cancel the arrest.",
    headline: ["Police video call ka", "scene hai — jhooth."],
    rules: [
      ["AUTHORITY_IMPERSONATION", "CBI · RBI claims"],
      ["ISOLATION_TACTIC", "\u201cdo not tell family\u201d"],
      ["LIVE_CALL_PRESSURE", "video call in 10 min"],
      ["PAYMENT_TO_PERSONAL_ACC", "₹2,40,000"],
    ],
    verdict: "VERDICT: SCAM — 0.97",
    model: "shield-core v1.3 · int4 · conf 0.97 · 58 ms · on-device",
  },
  upi: {
    kicker: "VERDICT · UPI COLLECT · 20:59",
    level: "critical" as RiskLevel,
    from: "+91 99311",
    via: "SMS · lookalike UPI handle",
    body: "You have received a collect request of ₹9,999 from 'rblbank.refund@ybl'. Enter your UPI PIN to APPROVE the refund credited to your account. Request expires in 5 minutes.",
    headline: ["PIN maang raha hai.", "Paise nahi aa rahe."],
    rules: [
      ["UPI_COLLECT_REQUEST", "₹9,999 debit in disguise"],
      ["PIN_FOR_CREDIT_MYTH", "PIN never receives money"],
      ["LOOKALIKE_HANDLE", "rblbank.refund@ybl"],
      ["EXPIRY_URGENCY", "expires in 5 minutes"],
    ],
    verdict: "VERDICT: SCAM — 0.94",
    model: "shield-core v1.3 · int4 · conf 0.94 · 61 ms · on-device",
  },
  otp: {
    kicker: "VERDICT · SAFE OTP · 20:41",
    level: "safe" as RiskLevel,
    from: "HDFC-BNK · 140-px verified",
    via: "SMS · verified sender ID",
    body: "OTP 483920 for ₹1,500 txn at Amazon. Never share this OTP with anyone. -HDFC Bank",
    headline: ["Ye message bilkul theek hai.", "Kuch mat karo."],
    rules: [
      ["VERIFIED_SENDER_ID", "HDFC-BNK · trusted list"],
      ["OTP_CONTEXT_MATCH", "₹1,500 txn matches spend"],
      ["NO_LINK", "zero URLs detected"],
      ["NO_PAYMENT_DEMAND", "nothing to pay"],
    ],
    verdict: "VERDICT: SAFE — 0.02",
    model: "shield-core v1.3 · int4 · conf 0.02 · 54 ms · on-device",
  },
} as const;

type VerdictId = keyof typeof VERDICTS;

/* ------------------------------------------------------------------ */
/* SHARED PIECES                                                       */
/* ------------------------------------------------------------------ */

function MessageRow({ m, onOpen, live }: { m: Msg; onOpen: () => void; live?: boolean }) {
  return (
    <button
      onClick={onOpen}
      className={`hairline w-full rounded-xl bg-card p-3 text-left transition-colors hover:bg-secondary focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring ${
        live ? "border-signal-red/60" : ""
      }`}
    >
      <div className="flex items-center justify-between gap-2">
        <span className="font-mono text-[9px] font-semibold tracking-[0.08em]">{m.from}</span>
        <span className="font-mono text-[8px] text-muted-foreground">{m.time}</span>
      </div>
      <p className="mt-1.5 line-clamp-2 text-[10.5px] leading-snug text-foreground/80">{m.text}</p>
      <div className="mt-2 flex items-center gap-2">
        <RiskBadge level={m.level} />
        {live ? (
          <span className="inline-flex items-center gap-1 font-mono text-[8px] tracking-[0.16em] text-signal-red">
            <span className="pulse-dot h-1 w-1 rounded-full bg-signal-red" aria-hidden />
            LIVE
          </span>
        ) : null}
      </div>
    </button>
  );
}

const FILTERS = ["ALL", "THREATS", "SAFE"] as const;

function FilterRow({ value, onChange }: { value: string; onChange: (v: string) => void }) {
  return (
    <div className="flex gap-1.5">
      {FILTERS.map((f) => (
        <button
          key={f}
          onClick={() => onChange(f)}
          aria-pressed={value === f}
          className={`h-7 rounded-full px-3 font-mono text-[8px] tracking-[0.14em] transition-colors ${
            value === f ? "bg-primary text-primary-foreground" : "hairline bg-card text-muted-foreground hover:text-foreground"
          }`}
        >
          {f}
        </button>
      ))}
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* SETUP — 01..05                                                      */
/* ------------------------------------------------------------------ */

function Splash({ go }: ScreenProps) {
  return (
    <div className="relative h-full">
      <DitherCanvas
        scene="temple"
        fps={24}
        offscreenWidth={200}
        className="absolute inset-0"
        ariaLabel="Dithered cobalt temple — the shield as monument"
      />
      <div className="pointer-events-none absolute inset-x-0 top-0 h-24 bg-gradient-to-b from-background/90 to-transparent" aria-hidden />
      <div className="pointer-events-none absolute inset-x-0 bottom-0 h-72 bg-gradient-to-t from-background via-background/80 to-transparent" aria-hidden />
      <div className="relative flex h-full flex-col justify-end px-6 pb-7">
        <p className="mono-label mb-3 text-foreground/80">ON-DEVICE SCAM SHIELD · BHARAT</p>
        <h1 className="serif-display text-[52px] leading-[0.94]">
          Chau<em className="not-italic text-cobalt">kas</em>
        </h1>
        <p className="serif-display mt-1 text-[19px] italic text-muted-foreground">phone ka scam kavach</p>
        <Term
          className="mt-5"
          ariaLabel="Boot sequence"
          lines={[
            <p key="1">MODEL v1.3 INT4 <span className="text-muted-foreground">....</span> <span className="text-signal-green">READY</span></p>,
            <p key="2">RULES 142 <span className="text-muted-foreground">...........</span> <span className="text-signal-green">LOADED</span></p>,
            <p key="3">LISTENER <span className="text-muted-foreground">.........</span> <span className="text-amber-signal">ARMED</span></p>,
          ]}
        />
        <Pill onClick={() => go("onboarding")} className="mt-6 w-full">
          BEGIN SETUP →
        </Pill>
      </div>
    </div>
  );
}

const PILLARS: [string, string, string][] = [
  ["01", "LISTEN", "Har notification scanned pre-inbox. SMS, WhatsApp, Telegram — sab."],
  ["02", "JUDGE", "0.6B on-device brain + 142 rules. 61 ms. Zero network."],
  ["03", "PROTECT", "Ek tap: block, 1930 report, family alert."],
];

function Onboarding({ go }: ScreenProps) {
  return (
    <div className="flex h-full flex-col">
      <StatusBar />
      <div className="relative h-[34%] min-h-[180px]">
        <DitherCanvas
          scene="bloom"
          fps={22}
          offscreenWidth={170}
          className="absolute inset-0"
          ariaLabel="Dithered particle bloom"
        />
        <div className="pointer-events-none absolute inset-x-0 bottom-0 h-20 bg-gradient-to-t from-background to-transparent" aria-hidden />
      </div>
      <ScreenHead
        kicker="01 · WHY"
        title={<>Scam call aaya?<br />Chaukas <span className="text-cobalt">pehle</span> bolega.</>}
        sub="Coercion hoti hai — ghabraiye mat. Verdict yahin banega, aapke phone pe, bina kisi server ke."
      />
      <div className="flex-1 space-y-2 overflow-y-auto px-5 pb-4">
        {PILLARS.map(([n, t, d]) => (
          <HairRow key={n} className="flex gap-3">
            <span className="font-mono text-[11px] font-semibold text-amber-signal">{n}</span>
            <div>
              <p className="font-mono text-[10px] font-semibold tracking-[0.14em]">{t}</p>
              <p className="mt-1 text-[10.5px] leading-relaxed text-muted-foreground">{d}</p>
            </div>
          </HairRow>
        ))}
      </div>
      <div className="px-5 pb-5">
        <Pill onClick={() => go("language")} className="w-full">
          CONTINUE →
        </Pill>
      </div>
    </div>
  );
}

const LANGS = ["HINGLISH", "ENGLISH", "HINDI", "MARATHI", "TAMIL", "TELUGU", "BENGALI", "GUJARATI"];

function Language({ go, state, set }: ScreenProps) {
  return (
    <div className="flex h-full flex-col">
      <StatusBar />
      <ScreenHead
        kicker="02 · LANGUAGE"
        title={<>Kaunsi bhasha<br />samajhte hain?</>}
        sub="Verdict lines isi bhasha mein aayenge. Model code-mixed SMS natively samajhta hai."
      />
      <div className="flex-1 overflow-y-auto px-5 pb-4">
        <div className="grid grid-cols-2 gap-2">
          {LANGS.map((l) => {
            const on = state.lang === l;
            return (
              <button
                key={l}
                onClick={() => set("lang", l)}
                aria-pressed={on}
                className={`hairline flex h-11 items-center justify-between rounded-xl px-3.5 font-mono text-[10px] tracking-[0.14em] transition-colors ${
                  on ? "bg-primary text-primary-foreground" : "bg-card text-muted-foreground hover:text-foreground"
                }`}
              >
                {l}
                {on ? <span className="h-1.5 w-1.5 rounded-full bg-signal-green" aria-hidden /> : null}
              </button>
            );
          })}
        </div>
        <p className="mono-label mt-4 text-[8px] text-muted-foreground">
          DEFAULT HINGLISH · RECOMMENDED · EK TAP MEIN BADLO
        </p>
      </div>
      <div className="px-5 pb-5">
        <Pill onClick={() => go("permissions")} className="w-full">
          CONTINUE IN {state.lang} →
        </Pill>
      </div>
    </div>
  );
}

function Permissions({ go, state, set }: ScreenProps) {
  const [dialog, setDialog] = React.useState(false);
  const [denied, setDenied] = React.useState(false);
  const ready = state.granted && state.battery;

  const steps = [
    {
      n: "01",
      title: "NOTIFICATION ACCESS",
      body: "Android listener API. READ_SMS permission — kabhi nahi manga. WhatsApp & Telegram included.",
      done: state.granted,
      cta: "GRANT",
      action: () => setDialog(true),
    },
    {
      n: "02",
      title: "BATTERY EXEMPTION",
      body: "Xiaomi / Samsung ke aggressive killers se bachav. Shield 24×7 jaagta rahega.",
      done: state.battery,
      cta: "ALLOW",
      action: () => set("battery", true),
    },
    {
      n: "03",
      title: "MODEL DOWNLOAD",
      body: "380 MB INT4 brain. Play Asset Delivery · Wi-Fi only · data ka ek paisa nahi.",
      done: state.armed,
      cta: "DOWNLOAD",
      action: () => go("brain"),
    },
  ];

  return (
    <div className="relative flex h-full flex-col">
      <StatusBar />
      <ScreenHead
        kicker="03 · ACCESS"
        title={<>Notification access<br />chahiye. <span className="text-muted-foreground">SMS ki nahi.</span></>}
        sub="Play policy safe rasta: listener service. Ek-ek karke — har grant ka reason dikhega."
      />
      <div className="flex-1 space-y-2 overflow-y-auto px-5 pb-4">
        {steps.map((s) => (
          <HairRow key={s.n} className="flex flex-col gap-2">
            <div className="flex items-center justify-between gap-2">
              <div className="flex items-center gap-2.5">
                <span className="font-mono text-[11px] font-semibold text-amber-signal">{s.n}</span>
                <p className="font-mono text-[10px] font-semibold tracking-[0.14em]">{s.title}</p>
              </div>
              {s.done ? (
                <span className="inline-flex items-center gap-1.5 font-mono text-[8px] tracking-[0.14em] text-signal-green">
                  <span className="h-1.5 w-1.5 rounded-full bg-signal-green" aria-hidden />
                  DONE ✓
                </span>
              ) : (
                <Pill size="sm" tone="ghost" onClick={s.action}>
                  {s.cta}
                </Pill>
              )}
            </div>
            <p className="text-[10.5px] leading-relaxed text-muted-foreground">{s.body}</p>
          </HairRow>
        ))}
        {denied && !state.granted ? (
          <p className="px-1 font-mono text-[9px] leading-relaxed text-signal-red">
            LISTENER HI SHIELD HAI — ISKE BINA SIRF ~40% SCAMS PAKDE JAYENGE. KUCH BHI UPLOAD NAHI HOTA.
          </p>
        ) : null}
      </div>
      <div className="px-5 pb-5">
        <Pill onClick={() => go("brain")} tone={ready ? "primary" : "ghost"} className="w-full">
          {ready ? "CONTINUE →" : "CONTINUE · RULES-ONLY MODE"}
        </Pill>
      </div>

      {dialog ? (
        <div className="absolute inset-0 z-30 flex items-center justify-center bg-black/60 p-6" role="dialog" aria-label="System permission dialog">
          <div className="w-full rounded-2xl border border-border bg-popover p-4">
            <p className="mono-label text-[8px] text-muted-foreground">ANDROID · SYSTEM DIALOG</p>
            <p className="mt-2 text-[13px] font-medium leading-snug">
              Allow <span className="font-semibold">Chaukas</span> to read your notifications?
            </p>
            <p className="mt-1.5 text-[10px] leading-relaxed text-muted-foreground">
              Messages, including SMS alerts, will be scanned on this device. Nothing is uploaded.
            </p>
            <div className="mt-4 flex justify-end gap-2">
              <Pill
                size="sm"
                tone="ghost"
                onClick={() => {
                  setDenied(true);
                  setDialog(false);
                }}
              >
                DON'T ALLOW
              </Pill>
              <Pill
                size="sm"
                onClick={() => {
                  set("granted", true);
                  setDialog(false);
                }}
              >
                ALLOW
              </Pill>
            </div>
          </div>
        </div>
      ) : null}
    </div>
  );
}

function Brain({ go, state, set }: ScreenProps) {
  const [progress, setProgress] = React.useState(state.armed ? 100 : 0);
  const [running, setRunning] = React.useState(false);

  React.useEffect(() => {
    if (!running) return;
    const id = setInterval(() => {
      setProgress((p) => Math.min(100, p + 2.5 + Math.random() * 2));
    }, 70);
    return () => clearInterval(id);
  }, [running]);

  React.useEffect(() => {
    if (progress >= 100 && !state.armed) set("armed", true);
    if (progress >= 100) setRunning(false);
  }, [progress, state.armed, set]);

  const arm = () => {
    if (running) return;
    setProgress(1);
    setRunning(true);
  };

  const filled = Math.floor(progress / 10);
  const bar = "█".repeat(filled) + "░".repeat(10 - filled);

  return (
    <div className="flex h-full flex-col">
      <StatusBar />
      <div className="relative h-[32%] min-h-[170px]">
        <DitherCanvas
          scene="spiral"
          fps={22}
          offscreenWidth={170}
          className="absolute inset-0"
          ariaLabel="Dithered decryption spiral — the model downloading"
        />
        <div className="pointer-events-none absolute inset-x-0 bottom-0 h-20 bg-gradient-to-t from-background to-transparent" aria-hidden />
      </div>
      <ScreenHead
        kicker="04 · THE BRAIN"
        title={<>Chaukas ka brain<br />aa raha hai.</>}
        sub="Ek baar download. Har verdict uske baad offline."
      />
      <div className="flex-1 space-y-3 overflow-y-auto px-5 pb-4">
        <Term
          ariaLabel="Download terminal"
          lines={[
            <p key="1">&gt; fetch shield-core.int4.onnx</p>,
            <p key="2" className="text-muted-foreground">&gt; 380 MB · Play Asset Delivery · Wi-Fi only</p>,
            <p key="3">&gt; [{bar}] {Math.floor(progress)}% · 12.4 MB/s</p>,
            ...(progress >= 100
              ? [
                  <p key="4" className="text-signal-green">&gt; sha256 verified ✓ · weights mmap'd</p>,
                  <p key="5" className="text-signal-green">&gt; CORE ARMED — 61 ms on Helio G85</p>,
                ]
              : []),
          ]}
        />
        <div className="h-1.5 overflow-hidden rounded-full bg-secondary">
          <div className="h-full rounded-full bg-cobalt transition-[width] duration-150" style={{ width: `${progress}%` }} />
        </div>
        <div className="grid grid-cols-2 gap-2">
          {[
            ["PARAMS", "0.6B"],
            ["DISK", "380 MB"],
            ["LATENCY", "61 ms"],
            ["DATA COST", "₹0 · OFFLINE"],
          ].map(([k, v]) => (
            <HairRow key={k} className="flex items-center justify-between">
              <span className="mono-label text-[8px] text-muted-foreground">{k}</span>
              <span className="font-mono text-[11px] font-semibold">{v}</span>
            </HairRow>
          ))}
        </div>
        {state.armed ? (
          <Pill size="sm" tone="ghost" onClick={arm} className="w-full">
            RE-RUN BENCHMARK
          </Pill>
        ) : (
          <Pill onClick={arm} className="w-full">
            ARM THE CORE · WI-FI
          </Pill>
        )}
      </div>
      <div className="px-5 pb-5">
        <Pill onClick={() => go("home")} className="w-full">
          {state.armed ? "ENTER THE SHIELD →" : "CONTINUE · RULES-ONLY MODE →"}
        </Pill>
      </div>
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* SHIELD — 06..08                                                     */
/* ------------------------------------------------------------------ */

function Home({ go, state, set, variant }: ScreenProps & { variant?: "safe" | "alert" }) {
  React.useEffect(() => {
    const want = variant === "alert";
    if (variant && state.threat !== want) set("threat", want);
  }, [variant, state.threat, set]);

  const [filter, setFilter] = React.useState("ALL");
  const threat = variant ? variant === "alert" : state.threat;
  const msgs = threat ? [LIVE_MSG, ...HOME_MSGS] : HOME_MSGS;
  const shown = msgs.filter((m) =>
    filter === "ALL" ? true : filter === "THREATS" ? m.level !== "safe" : m.level === "safe"
  );

  const target = (m: Msg): ScreenId =>
    m.id === "hdfc" || m.id === "swiggy" ? "otp" : m.id === "rbl" || m.id === "parcel" ? "upi" : "arrest";

  return (
    <div className="flex h-full flex-col">
      <StatusBar threat={threat} />
      <div className="flex items-center justify-between px-5 pb-1 pt-2">
        <h3 className="serif-display text-[24px]">Chaukas</h3>
        <span
          className={`inline-flex items-center gap-2 rounded-full border px-2.5 py-1 font-mono text-[8px] tracking-[0.16em] ${
            threat ? "border-signal-red/50 text-signal-red" : "border-signal-green/50 text-signal-green"
          }`}
        >
          <span className={`pulse-dot h-1.5 w-1.5 rounded-full ${threat ? "bg-signal-red" : "bg-signal-green"}`} aria-hidden />
          {threat ? "THREAT ACTIVE" : "SHIELD UP"}
        </span>
      </div>
      <div className="flex items-center justify-between px-5 pb-2">
        <p className="font-mono text-[8.5px] tracking-[0.12em] text-muted-foreground">
          TODAY · 14 SCANNED · 2 BLOCKED · ₹0 LOST
        </p>
        {variant ? null : threat ? (
          <button
            onClick={() => set("threat", false)}
            className="font-mono text-[8px] tracking-[0.14em] text-muted-foreground underline-offset-2 hover:underline"
          >
            RESET
          </button>
        ) : (
          <button
            onClick={() => set("threat", true)}
            className="font-mono text-[8px] tracking-[0.14em] text-signal-red underline-offset-2 hover:underline"
          >
            SIMULATE SCAM
          </button>
        )}
      </div>
      <div className="px-5">
        <div className="hairline flex overflow-hidden rounded-xl bg-card">
          <div className="relative h-[92px] w-[46%] shrink-0">
            <DitherCanvas
              scene={threat ? "alarm" : "orb"}
              fps={threat ? 24 : 20}
              offscreenWidth={140}
              className="absolute inset-0"
              ariaLabel={threat ? "Red panic pulse" : "Calm particle orb"}
            />
          </div>
          <div className="flex flex-col justify-center border-l p-3">
            <p className="mono-label text-[8px] text-muted-foreground">RISK INDEX</p>
            <p className={`serif-display mt-1 text-[30px] leading-none ${threat ? "text-signal-red" : ""}`}>
              {threat ? "87" : "71"}
            </p>
            <p className="mt-1.5 font-mono text-[8px] leading-relaxed tracking-[0.08em] text-muted-foreground">
              {threat ? "CRITICAL — LIVE CALL PATTERN" : "ELEVATED — PARCEL WAVE IN MH"}
            </p>
          </div>
        </div>
      </div>
      <div className="px-5 pt-3">
        <FilterRow value={filter} onChange={setFilter} />
      </div>
      <div className="mt-3 flex-1 space-y-2 overflow-y-auto px-5 pb-3">
        {shown.map((m) => (
          <MessageRow key={m.id} m={m} live={m.id === "live"} onOpen={() => go(target(m))} />
        ))}
      </div>
      <TabBar active={variant === "alert" ? "home-alert" : "home"} go={go} />
    </div>
  );
}

function Feed({ go }: ScreenProps) {
  const [filter, setFilter] = React.useState("ALL");
  return (
    <div className="flex h-full flex-col">
      <StatusBar />
      <ScreenHead
        kicker="LEDGER"
        title={<>Har scan ka<br />record.</>}
        sub="Trust = receipts. Har verdict, har din, ek jagah."
      />
      <div className="px-5 pb-2">
        <FilterRow value={filter} onChange={setFilter} />
      </div>
      <div className="flex-1 space-y-4 overflow-y-auto px-5 pb-4 pt-2">
        {FEED_DAYS.map((d) => {
          const msgs = d.msgs.filter((m) =>
            filter === "ALL" ? true : filter === "THREATS" ? m.level !== "safe" : m.level === "safe"
          );
          if (msgs.length === 0) return null;
          return (
            <div key={d.day}>
              <div className="mb-2 flex items-center justify-between border-b pb-1.5">
                <span className="font-mono text-[9px] font-semibold tracking-[0.18em]">{d.day}</span>
                <span className="mono-label text-[8px] text-muted-foreground">{d.count}</span>
              </div>
              <div className="space-y-2">
                {msgs.map((m) => (
                  <MessageRow
                    key={m.id}
                    m={m}
                    onOpen={() => go(m.level === "safe" ? "otp" : m.id === "bpe2" ? "upi" : "arrest")}
                  />
                ))}
              </div>
            </div>
          );
        })}
      </div>
      <TabBar active="feed" go={go} />
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* VERDICTS — 09..12                                                   */
/* ------------------------------------------------------------------ */

function VerdictScreen({ id, p }: { id: VerdictId; p: ScreenProps }) {
  const v = VERDICTS[id];
  const { go, state, set } = p;
  const [reported, setReported] = React.useState(false);
  const [family, setFamily] = React.useState(false);
  const safe = v.level === "safe";

  return (
    <div className="flex h-full flex-col">
      <StatusBar threat={!safe} />
      <div className="flex items-center justify-between px-5 pt-3">
        <button
          onClick={() => go("home")}
          className="font-mono text-[9px] tracking-[0.16em] text-muted-foreground hover:text-foreground"
        >
          ← SHIELD
        </button>
        <span className="mono-label text-[8px] text-muted-foreground">EVIDENCE #CH-8841</span>
      </div>
      <div className="flex-1 overflow-y-auto pb-5">
        <p className={`px-5 pt-3 font-mono text-[9px] font-semibold tracking-[0.16em] ${safe ? "text-signal-green" : "text-signal-red"}`}>
          {v.kicker}
        </p>
        <HairRow className="mx-5 mt-3">
          <div className="flex items-center justify-between gap-2">
            <span className="font-mono text-[10px] font-semibold tracking-[0.06em]">{v.from}</span>
            <RiskBadge level={v.level} />
          </div>
          <p className="mt-0.5 font-mono text-[8px] tracking-[0.1em] text-muted-foreground">{v.via}</p>
          <p className="mt-2.5 border-t pt-2.5 font-mono text-[10px] leading-[1.65] text-foreground/85">{v.body}</p>
        </HairRow>
        <h2 className={`serif-display px-5 mt-4 text-[25px] leading-[1.08] ${safe ? "" : ""}`}>
          {v.headline[0]}
          <br />
          {safe ? v.headline[1] : <span className="text-signal-red">{v.headline[1]}</span>}
        </h2>
        <Term
          className="mx-5 mt-4"
          ariaLabel="Verdict trace"
          lines={[
            <p key="v" className={safe ? "text-signal-green" : "text-signal-red"}>{v.verdict}</p>,
            ...v.rules.map(([rule, detail], i) => (
              <p key={rule} className="text-muted-foreground">
                {i === v.rules.length - 1 ? "└" : "├"} {rule.padEnd(26, " ")} {detail}
              </p>
            )),
            <p key="m" className="border-t pt-1.5 text-[8.5px] text-muted-foreground">{v.model}</p>,
          ]}
        />
        <div className="mx-5 mt-4 space-y-2">
          {safe ? (
            <>
              <Pill tone="success" className="w-full" onClick={() => go("home")}>
                OK, GOT IT — DO NOTHING
              </Pill>
              <Pill
                tone="ghost"
                className="w-full"
                onClick={() => set("hdfcTrusted", true)}
                disabled={state.hdfcTrusted}
              >
                {state.hdfcTrusted ? "IN BHAROSA LIST ✓" : "ALWAYS TRUST HDFC-BNK"}
              </Pill>
            </>
          ) : (
            <>
              <Pill tone="danger" className="w-full" onClick={() => setReported(true)}>
                {reported ? "REPORTED ✓ · REF 1930-881242" : "BLOCK & REPORT TO 1930"}
              </Pill>
              <Pill tone="ghost" className="w-full" onClick={() => setFamily(true)}>
                {family ? "ALERT SENT TO MAA ✓" : "ASK FAMILY FIRST"}
              </Pill>
              {id === "arrest" ? (
                <Pill tone="outline-danger" className="w-full" onClick={() => go("panic")}>
                  LIVE CALL → OPEN PANIC SHIELD
                </Pill>
              ) : null}
            </>
          )}
        </div>
      </div>
    </div>
  );
}

function Panic({ go, set }: ScreenProps) {
  const [hold, setHold] = React.useState(0);
  const [held, setHeld] = React.useState(false);
  const holding = React.useRef(false);
  const [alerted, setAlerted] = React.useState(false);
  const [dialing, setDialing] = React.useState(false);
  const [ended, setEnded] = React.useState(false);

  React.useEffect(() => {
    const id = setInterval(() => {
      setHold((h) => {
        if (holding.current) return Math.min(100, h + 3.5);
        return Math.max(0, h - 6);
      });
    }, 40);
    return () => clearInterval(id);
  }, []);

  React.useEffect(() => {
    if (hold >= 100 && !held) {
      holding.current = false;
      setHeld(true);
      set("threat", false);
    }
  }, [hold, held, set]);

  React.useEffect(() => {
    if (!held) return;
    const id = setTimeout(() => go("home"), 1600);
    return () => clearTimeout(id);
  }, [held, go]);

  return (
    <div className="relative flex h-full flex-col">
      <StatusBar threat />
      <div className="relative flex-1">
        <DitherCanvas
          scene="alarm"
          fps={26}
          offscreenWidth={190}
          className="absolute inset-0"
          ariaLabel="Red panic pulse rings"
        />
        <div className="pointer-events-none absolute inset-x-0 top-0 h-16 bg-gradient-to-b from-background/90 to-transparent" aria-hidden />
        <div className="pointer-events-none absolute inset-x-0 bottom-0 h-40 bg-gradient-to-t from-background via-background/85 to-transparent" aria-hidden />
        <div className="relative flex h-full flex-col px-5 pb-5">
          <p className="mono-label mt-1 text-[9px] text-signal-red">PANIC SHIELD · ACTIVE</p>
          <h2 className="serif-display mt-2 text-[30px] leading-[1.04]">
            Sab theek hoga.
            <br />
            Bas <em className="text-signal-red not-italic">3 kaam</em>.
          </h2>
          <div className="mt-4 space-y-2">
            {[
              ["01", "CALL KATDO", "Video call band. Police aise nahi aati.", ended, "END THE CALL", "CALL ENDED ✓", () => setEnded(true)],
              ["02", "FAMILY KO BATAO", "Isolation hi hathiyar hai. Bata do.", alerted, "ALERT MAA + PAPA", "ALERTED ✓", () => setAlerted(true)],
              ["03", "1930 DIAL", "Cyber helpline — national scam control.", dialing, "DIAL 1930", "DIALING…", () => setDialing(true)],
            ].map(([n, t, d, done, cta, doneCta, action]) => (
              <HairRow key={n as string} className="flex flex-col gap-2 bg-card/90">
                <div className="flex items-center justify-between gap-2">
                  <div className="flex items-center gap-2.5">
                    <span className="font-mono text-[11px] font-semibold text-amber-signal">{n as string}</span>
                    <p className="font-mono text-[10px] font-semibold tracking-[0.14em]">{t as string}</p>
                  </div>
                  <Pill size="sm" tone={done ? "success" : "danger"} onClick={action as () => void}>
                    {done ? (doneCta as string) : (cta as string)}
                  </Pill>
                </div>
                <p className="text-[10px] leading-relaxed text-muted-foreground">{d as string}</p>
              </HairRow>
            ))}
          </div>
          <div className="mt-auto pt-4">
            <p className="font-mono text-[8.5px] leading-relaxed tracking-[0.1em] text-muted-foreground">
              SCAMMERS SAY: “TAP THE WHITE BUTTON.” ISLIYE — DISMISS SIRF 2 SECOND HOLD SE.
            </p>
            <button
              aria-label="Hold 2 seconds to dismiss the panic shield"
              onPointerDown={() => (holding.current = true)}
              onPointerUp={() => (holding.current = false)}
              onPointerLeave={() => (holding.current = false)}
              onPointerCancel={() => (holding.current = false)}
              className="relative mt-2 h-14 w-full overflow-hidden rounded-full border border-signal-red/60 bg-card/80 focus-visible:outline-2 focus-visible:outline-offset-2 focus-visible:outline-ring"
            >
              <span className="absolute inset-y-0 left-0 bg-signal-red/25 transition-[width] duration-100" style={{ width: `${hold}%` }} aria-hidden />
              <span className={`relative z-10 font-mono text-[10px] tracking-[0.16em] ${held ? "text-signal-green" : "text-signal-red"}`}>
                {held ? "SHIELD DISMISSED ✓" : hold > 8 ? `KEEP HOLDING… ${Math.floor(hold)}%` : "HOLD 2s TO DISMISS"}
              </span>
            </button>
          </div>
        </div>
      </div>
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* LIFE — 13..18                                                       */
/* ------------------------------------------------------------------ */

const NOTIF_TEMPLATES = [
  {
    tag: "SAFE · SILENT",
    cls: "text-signal-green",
    border: "border-l-signal-green",
    title: "2 scams blocked today.",
    body: "Shaanti. Kuch zaroori nahi.",
  },
  {
    tag: "SUSPECT",
    cls: "text-amber-signal",
    border: "border-l-amber-signal",
    title: "Parcel SMS mein suspicious link.",
    body: "Kholne se pehle ek tap — verdict ready hai.",
  },
  {
    tag: "SCAM · ALARM",
    cls: "text-signal-red",
    border: "border-l-signal-red",
    title: "DIGITAL ARREST SCAM — live call.",
    body: "Alert ko hold karo — Panic Shield ready.",
  },
];

function Notifs({ go, state, set }: ScreenProps) {
  const rows: [string, string, boolean, (v: boolean) => void][] = [
    ["ALARM ON SCAM", "Full ringer + panic shortcut", state.notifAlarm, (v) => set("notifAlarm", v)],
    ["QUIET HOURS 22:00–07:00", "Elders ke liye default OFF", state.notifQuiet, (v) => set("notifQuiet", v)],
    ["FAMILY ALERTS", "Har verdict family ko bhi", state.notifFamily, (v) => set("notifFamily", v)],
  ];
  return (
    <div className="flex h-full flex-col">
      <StatusBar />
      <ScreenHead
        kicker="LIFE · ALERTS"
        title={<>Sirf zaroori<br />alarm.</>}
        sub="Templates pre-baked — notification model se bhi pehle ready. 0 ms generation."
      />
      <div className="flex-1 space-y-2 overflow-y-auto px-5 pb-4">
        {NOTIF_TEMPLATES.map((t) => (
          <HairRow key={t.tag} className={`flex gap-3 border-l-2 ${t.border}`}>
            <div className="flex h-8 w-8 shrink-0 items-center justify-center rounded-md bg-primary font-mono text-[8px] font-semibold text-primary-foreground">
              CH
            </div>
            <div className="min-w-0">
              <div className="flex items-center justify-between gap-2">
                <p className="truncate text-[11px] font-medium">{t.title}</p>
                <span className="font-mono text-[8px] text-muted-foreground">NOW</span>
              </div>
              <p className="mt-0.5 text-[10px] leading-relaxed text-muted-foreground">{t.body}</p>
              <p className={`mt-1.5 font-mono text-[8px] tracking-[0.16em] ${t.cls}`}>{t.tag}</p>
            </div>
          </HairRow>
        ))}
        <div className="space-y-2 pt-2">
          {rows.map(([t, d, on, change]) => (
            <HairRow key={t} className="flex items-center justify-between gap-3">
              <div>
                <p className="font-mono text-[10px] font-semibold tracking-[0.12em]">{t}</p>
                <p className="mt-0.5 text-[9.5px] text-muted-foreground">{d}</p>
              </div>
              <Switch on={on} onChange={change} label={t} />
            </HairRow>
          ))}
        </div>
      </div>
      <TabBar active="settings" go={go} />
    </div>
  );
}

function Family({ go }: ScreenProps) {
  return (
    <div className="flex h-full flex-col">
      <StatusBar />
      <div className="relative h-[26%] min-h-[150px]">
        <DitherCanvas
          scene="bloom"
          fps={20}
          offscreenWidth={160}
          className="absolute inset-0"
          ariaLabel="Dithered bloom over the family guard"
        />
        <div className="pointer-events-none absolute inset-x-0 bottom-0 h-24 bg-gradient-to-t from-background to-transparent" aria-hidden />
        <div className="absolute bottom-2 left-0 px-5">
          <p className="mono-label mb-1 text-foreground/80">FAMILY GUARD</p>
          <h3 className="serif-display text-[24px] leading-[1.05]">
            Unka phone,<br />aapki nazar.
          </h3>
        </div>
      </div>
      <div className="flex-1 space-y-2 overflow-y-auto px-5 pb-4 pt-3">
        <HairRow>
          <div className="flex items-center justify-between gap-2">
            <span className="font-mono text-[10px] font-semibold tracking-[0.1em]">MAA · REDMI 9A</span>
            <span className="inline-flex items-center gap-1.5 font-mono text-[8px] tracking-[0.14em] text-signal-green">
              <span className="h-1.5 w-1.5 rounded-full bg-signal-green" aria-hidden />
              PROTECTED ✓
            </span>
          </div>
          <p className="mt-1 text-[9.5px] text-muted-foreground">2 threats blocked is hafte · last sync 4 min ago</p>
        </HairRow>
        <HairRow>
          <div className="flex items-center justify-between gap-2">
            <span className="font-mono text-[10px] font-semibold tracking-[0.1em]">BETA · GALAXY A13</span>
            <span className="inline-flex items-center gap-2">
              <span className="font-mono text-[8px] tracking-[0.14em] text-amber-signal">PAUSED ⏸</span>
              <Pill size="sm" tone="ghost">RESUME</Pill>
            </span>
          </div>
          <p className="mt-1 text-[9.5px] text-muted-foreground">last sync 2 din pehle</p>
        </HairRow>
        <Term
          className="mt-3"
          ariaLabel="Family alert ledger"
          lines={[
            <p key="1">&gt; 21:04 · MAA — BP bill scam → <span className="text-signal-red">BLOCKED</span></p>,
            <p key="2" className="text-muted-foreground">&gt; 18:12 · BETA — parcel customs link → FLAGGED</p>,
            <p key="3" className="text-muted-foreground">&gt; 09:40 · MAA — HDFC OTP → <span className="text-signal-green">SAFE</span></p>,
          ]}
        />
        <HairRow className="mt-3 flex items-center justify-between">
          <div>
            <p className="font-mono text-[10px] font-semibold tracking-[0.14em]">FAMILY PLAN</p>
            <p className="mt-0.5 text-[9.5px] text-muted-foreground">₹49/mo · 5 devices · parent pays</p>
          </div>
          <Pill size="sm">MANAGE</Pill>
        </HairRow>
        <div className="flex items-center justify-between px-1 pt-1">
          <span className="mono-label text-[8px] text-muted-foreground">CODE · CHKS-4F9K</span>
          <Pill size="sm" tone="ghost">ADD DEVICE</Pill>
        </div>
      </div>
      <TabBar active="family" go={go} />
    </div>
  );
}

const CATS: [string, number][] = [
  ["DIGITAL ARREST", 34],
  ["KYC · UTILITY", 28],
  ["UPI COLLECT", 18],
  ["PARCEL", 12],
  ["LOAN APK", 8],
];

function Weekly({ go }: ScreenProps) {
  return (
    <div className="flex h-full flex-col">
      <StatusBar />
      <ScreenHead kicker="REPORT · WEEK 49" title={<>Hafte ka hisaab.</>} />
      <div className="flex-1 overflow-y-auto px-5 pb-4">
        <HairRow className="overflow-hidden p-0">
          <div className="h-36 w-full">
            <DitherCanvas
              scene="mosaic"
              fps={14}
              offscreenWidth={180}
              className="h-full w-full"
              ariaLabel="Volumetric mosaic of the week's threat data"
            />
          </div>
        </HairRow>
        <div className="mt-3 grid grid-cols-2 gap-2">
          <HairRow>
            <p className="serif-display text-[26px] leading-none">₹1.4L</p>
            <p className="mono-label mt-1.5 text-[7.5px] text-muted-foreground">POTENTIAL LOSS BLOCKED</p>
          </HairRow>
          <HairRow>
            <p className="serif-display text-[26px] leading-none">37<span className="text-[14px] text-muted-foreground"> / 0</span></p>
            <p className="mono-label mt-1.5 text-[7.5px] text-muted-foreground">SCAMS CAUGHT · MISSED</p>
          </HairRow>
        </div>
        <div className="mt-4 space-y-3">
          {CATS.map(([k, pct]) => (
            <div key={k}>
              <div className="flex items-center justify-between">
                <span className="font-mono text-[9px] tracking-[0.14em]">{k}</span>
                <span className="font-mono text-[9px] text-amber-signal">{pct}%</span>
              </div>
              <div className="mt-1.5 h-1.5 rounded-full bg-secondary">
                <div className="h-full rounded-full bg-amber-signal" style={{ width: `${pct}%` }} />
              </div>
            </div>
          ))}
        </div>
        <Pill size="sm" tone="ghost" className="mt-4 w-full">
          EXPORT PDF · SHARE WITH FAMILY
        </Pill>
      </div>
      <TabBar active="feed" go={go} />
    </div>
  );
}

function Settings({ go, state, set }: ScreenProps) {
  const { resolvedTheme, setTheme } = useTheme();
  const themeVal = resolvedTheme === "light" ? "LIGHT" : "DARK";
  return (
    <div className="flex h-full flex-col">
      <StatusBar />
      <ScreenHead kicker="CONTROL" title={<>Sab aapke<br />haath mein.</>} />
      <div className="flex-1 space-y-2 overflow-y-auto px-5 pb-4">
        <HairRow className="flex items-center justify-between gap-2">
          <div>
            <p className="font-mono text-[10px] font-semibold tracking-[0.12em]">SENSITIVITY</p>
            <p className="mt-0.5 text-[9px] text-muted-foreground">Model threshold · phone ke hisaab se</p>
          </div>
          <Seg
            options={["LOW", "BALANCED", "AGGRESSIVE"]}
            value={state.sensitivity}
            onChange={(v) => set("sensitivity", v)}
            label="Sensitivity"
          />
        </HairRow>
        <HairRow className="flex items-center justify-between gap-2">
          <div>
            <p className="font-mono text-[10px] font-semibold tracking-[0.12em]">LANGUAGE</p>
            <p className="mt-0.5 text-[9px] text-muted-foreground">{state.lang} · code-mixed native</p>
          </div>
          <Pill size="sm" tone="ghost" onClick={() => go("language")}>CHANGE</Pill>
        </HairRow>
        <HairRow className="flex items-center justify-between gap-2">
          <div>
            <p className="font-mono text-[10px] font-semibold tracking-[0.12em]">POLARITY</p>
            <p className="mt-0.5 text-[9px] text-muted-foreground">Dark / light grounds — live toggle</p>
          </div>
          <Seg
            options={["DARK", "LIGHT"]}
            value={themeVal}
            onChange={(v) => setTheme(v.toLowerCase())}
            label="Theme polarity"
          />
        </HairRow>
        <HairRow className="flex items-center justify-between gap-2">
          <div>
            <p className="font-mono text-[10px] font-semibold tracking-[0.12em]">MODEL</p>
            <p className="mt-0.5 text-[9px] text-muted-foreground">shield-core v1.3 · int4 · 380 MB · 61 ms</p>
          </div>
          <Pill size="sm" tone="ghost" onClick={() => go("brain")}>DETAILS</Pill>
        </HairRow>
        <HairRow className="flex items-center justify-between gap-2">
          <div>
            <p className="font-mono text-[10px] font-semibold tracking-[0.12em]">NOTIFICATION ACCESS</p>
            <p className="mt-0.5 text-[9px] text-muted-foreground">READ_SMS kabhi nahi manga</p>
          </div>
          {state.granted ? (
            <span className="font-mono text-[9px] tracking-[0.12em] text-signal-green">GRANTED ✓</span>
          ) : (
            <Pill size="sm" tone="ghost" onClick={() => go("permissions")}>GRANT</Pill>
          )}
        </HairRow>
        <HairRow className="flex items-center justify-between gap-2">
          <div>
            <p className="font-mono text-[10px] font-semibold tracking-[0.12em]">BATTERY EXEMPT</p>
            <p className="mt-0.5 text-[9px] text-muted-foreground">OEM killers se bachav</p>
          </div>
          {state.battery ? (
            <span className="font-mono text-[9px] tracking-[0.12em] text-signal-green">ON ✓</span>
          ) : (
            <Pill size="sm" tone="ghost" onClick={() => set("battery", true)}>ENABLE</Pill>
          )}
        </HairRow>
        <HairRow className="flex items-center justify-between gap-2">
          <div>
            <p className="font-mono text-[10px] font-semibold tracking-[0.12em]">BHAROSA LIST</p>
            <p className="mt-0.5 text-[9px] text-muted-foreground">Verified senders · OTPs pass first</p>
          </div>
          <Pill size="sm" tone="ghost" onClick={() => go("trusted")}>OPEN</Pill>
        </HairRow>
        <HairRow className="flex items-center justify-between gap-2">
          <div>
            <p className="font-mono text-[10px] font-semibold tracking-[0.12em]">PRIVACY PROOF</p>
            <p className="mt-0.5 text-[9px] text-muted-foreground">0 packets since install</p>
          </div>
          <Pill size="sm" tone="ghost" onClick={() => go("privacy")}>SEE PROOF</Pill>
        </HairRow>
        <p className="pt-2 text-center font-mono text-[8px] tracking-[0.18em] text-muted-foreground">
          CHAIKAS 1.3.0 · BUILD 20261202 · MADE FOR BHARAT
        </p>
      </div>
      <TabBar active="settings" go={go} />
    </div>
  );
}

const TRUSTED_ROWS: { key: string; name: string; desc: string }[] = [
  { key: "hdfc", name: "HDFC-BNK", desc: "Verified sender ID · OTPs" },
  { key: "icici", name: "ICICI-BNK", desc: "Verified sender ID · OTPs" },
  { key: "maa", name: "MAA · +91 98••••", desc: "Contact · always allow" },
  { key: "boss", name: "BOSS · OFFICE", desc: "Contact · always allow" },
  { key: "swiggy", name: "SWIGGY", desc: "Delivery updates" },
  { key: "amazon", name: "AMAZON.SHIP", desc: "Delivery updates" },
];

function Trusted({ go, state, set }: ScreenProps) {
  return (
    <div className="flex h-full flex-col">
      <StatusBar />
      <ScreenHead
        kicker="TRUST"
        title={<>Bharosa list.</>}
        sub="Verified bank sender IDs (140-px) rules engine se pehle pass — model skip hota hai. OTP pe false positive: 0."
      />
      <div className="flex-1 space-y-2 overflow-y-auto px-5 pb-4">
        {TRUSTED_ROWS.map((r) => {
          const on = r.key === "hdfc" ? state.hdfcTrusted : (state.trusted[r.key] ?? true);
          return (
            <HairRow key={r.key} className="flex items-center justify-between gap-3">
              <div>
                <p className="font-mono text-[10px] font-semibold tracking-[0.1em]">{r.name}</p>
                <p className="mt-0.5 text-[9.5px] text-muted-foreground">{r.desc}</p>
              </div>
              <Switch
                on={on}
                label={`Trust ${r.name}`}
                onChange={(v) => (r.key === "hdfc" ? set("hdfcTrusted", v) : set("trusted", { ...state.trusted, [r.key]: v }))}
              />
            </HairRow>
          );
        })}
      </div>
      <TabBar active="settings" go={go} />
    </div>
  );
}

function Privacy({ go }: ScreenProps) {
  const [exported, setExported] = React.useState(false);
  return (
    <div className="flex h-full flex-col">
      <StatusBar />
      <ScreenHead
        kicker="PROOF"
        title={<>Aapka phone.<br />Aapka data. <span className="text-cobalt">Bas.</span></>}
      />
      <div className="flex-1 overflow-y-auto px-5 pb-4">
        <Term
          ariaLabel="Zero-network proof"
          lines={[
            <p key="1">&gt; NETWORK PACKETS SINCE INSTALL <span className="text-muted-foreground">...</span> <span className="text-signal-green">0</span></p>,
            <p key="2">&gt; SMS BYTES UPLOADED <span className="text-muted-foreground">..............</span> <span className="text-signal-green">0</span></p>,
            <p key="3">&gt; INFERENCE RUNS ON <span className="text-muted-foreground">..............</span> THIS DEVICE</p>,
            <p key="4">&gt; LOGS RETAINED <span className="text-muted-foreground">..................</span> <span className="text-signal-green">NONE</span></p>,
            <p key="5">&gt; UNINSTALL <span className="text-muted-foreground">.....................</span> WIPES EVERYTHING</p>,
          ]}
        />
        <QuantMatrix compact className="mt-3 h-28 rounded-xl" />
        <p className="serif-display mt-4 text-[20px] leading-snug">
          Judge yahin hai — aapke andar. <em className="text-cobalt">Koi server nahi dekh raha.</em>
        </p>
        <Pill size="sm" tone="ghost" className="mt-4 w-full" onClick={() => setExported(true)} disabled={exported}>
          {exported ? "PROOF EXPORTED ✓" : "EXPORT PROOF · JSON"}
        </Pill>
      </div>
      <TabBar active="settings" go={go} />
    </div>
  );
}

/* ------------------------------------------------------------------ */
/* REGISTRY                                                            */
/* ------------------------------------------------------------------ */

export interface ScreenDef {
  id: ScreenId;
  num: string;
  label: string;
  note: { purpose: string; decision: string; watch: string };
  render: (p: ScreenProps) => React.ReactNode;
}

export const SCREENS: Record<ScreenId, ScreenDef> = {
  splash: {
    id: "splash",
    num: "01",
    label: "SPLASH",
    note: {
      purpose: "Brand the shield in three seconds — kya hai, kiske liye hai.",
      decision: "T1 monumentalism: the temple IS the firewall. No gradient hero; the dither art is the brand. Boot terminal prints real values, not lorem.",
      watch: "142 rules · INT4 · listener armed — every line is a true system state.",
    },
    render: (p) => <Splash {...p} />,
  },
  onboarding: {
    id: "onboarding",
    num: "02",
    label: "ONBOARDING",
    note: {
      purpose: "Value before access — explain the shield before asking for anything.",
      decision: "Verdict-first Hinglish headline. Three pillars = the three engine layers (listener, rules+model, action).",
      watch: "T5 editorial DNA: black pill CTA, bloom dissolving into dither.",
    },
    render: (p) => <Onboarding {...p} />,
  },
  language: {
    id: "language",
    num: "03",
    label: "LANGUAGE",
    note: {
      purpose: "Code-mixed India is the default, not an afterthought.",
      decision: "Hinglish preselected. The 0.6B model is natively code-mixed, so verdict lines adapt without retraining.",
      watch: "One tap per language; the CONTINUE label rewrites itself in the chosen tongue.",
    },
    render: (p) => <Language {...p} />,
  },
  permissions: {
    id: "permissions",
    num: "04",
    label: "PERMISSIONS",
    note: {
      purpose: "Get NotificationListenerService granted — without ever asking READ_SMS.",
      decision: "Play-policy-safe listener path; each grant states its reason. The Android system dialog is mocked inline: DENY gets a rebuttal, not a dead end.",
      watch: "Grants flow into Settings (16) as live status rows.",
    },
    render: (p) => <Permissions {...p} />,
  },
  brain: {
    id: "brain",
    num: "05",
    label: "BRAIN DL",
    note: {
      purpose: "Get a 380 MB model onto a 64 GB phone on a metered connection.",
      decision: "Play Asset Delivery, Wi-Fi only, mmap'd weights, 550 MB RAM cap. Rules-only mode if skipped — the shield still works.",
      watch: "ARM THE CORE runs a real animated download; the terminal closes out with sha256 + latency.",
    },
    render: (p) => <Brain {...p} />,
  },
  home: {
    id: "home",
    num: "06",
    label: "HOME · SAFE",
    note: {
      purpose: "Answer “kya chal raha hai?” in one glance — then get out of the way.",
      decision: "Risk index + badge stream. Scanning never blocks the inbox; rows open full verdicts on tap.",
      watch: "Tap any message — it opens its real verdict screen (09/10/11).",
    },
    render: (p) => <Home {...p} />,
  },
  "home-alert": {
    id: "home-alert",
    num: "07",
    label: "HOME · ALERT",
    note: {
      purpose: "The same screen under active threat — no separate scary mode.",
      decision: "State flips the chip, the risk index and the stream. One component, two polarities — cheaper to build, calmer to use.",
      watch: "Orb becomes a red pulse; a LIVE row slides in on top.",
    },
    render: (p) => <Home {...p} variant="alert" />,
  },
  feed: {
    id: "feed",
    num: "08",
    label: "SCANS FEED",
    note: {
      purpose: "Full history — trust is built on receipts, not claims.",
      decision: "Day-grouped ledger with mono counts. Filters reuse the same three states as home.",
      watch: "AAJ / KAL / 12 DEC — every row still opens its verdict.",
    },
    render: (p) => <Feed {...p} />,
  },
  arrest: {
    id: "arrest",
    num: "09",
    label: "DIGITAL ARREST",
    note: {
      purpose: "Explain a 0.97 scam verdict in one Hinglish line plus evidence.",
      decision: "Verdict headline names the exact trick; rule trace shows each trigger; report is two taps deep with a real 1930 reference.",
      watch: "Model line: conf 0.97 · 58 ms — inference happened on this phone.",
    },
    render: (p) => <VerdictScreen id="arrest" p={p} />,
  },
  upi: {
    id: "upi",
    num: "10",
    label: "UPI COLLECT",
    note: {
      purpose: "Kill the “PIN daalo, paise aayenge” myth before the PIN is typed.",
      decision: "Lookalike handle highlighted; verdict names the collect-request trick in one line.",
      watch: "BLOCK & REPORT issues a 1930 reference number — the proof your bank asks for.",
    },
    render: (p) => <VerdictScreen id="upi" p={p} />,
  },
  otp: {
    id: "otp",
    num: "11",
    label: "SAFE OTP",
    note: {
      purpose: "Safe verdicts must be as clear as scam verdicts — trust needs restraint.",
      decision: "Green, quiet, no art, no drama. The action is literally “do nothing”. Verified sender IDs pass rules first, model skips.",
      watch: "ALWAYS TRUST adds HDFC-BNK to the Bharosa list (17) — cross-screen state.",
    },
    render: (p) => <VerdictScreen id="otp" p={p} />,
  },
  panic: {
    id: "panic",
    num: "12",
    label: "PANIC LOCK",
    note: {
      purpose: "A live digital-arrest call needs zero-thinking steps, not information.",
      decision: "Coercion lock: dismiss needs a 2-second HOLD, because scammers coach victims to “tap the white button”. One tap only does the safe thing.",
      watch: "Hold the pill — it fills for real. End call → alert family → dial 1930, each with feedback.",
    },
    render: (p) => <Panic {...p} />,
  },
  notifs: {
    id: "notifs",
    num: "13",
    label: "ALERTS",
    note: {
      purpose: "Alarm only when it matters — an alarm-fatigued user is a lost user.",
      decision: "Three pre-baked templates (silent / amber / alarm) — 0 ms generation, rendered exactly as Android will show them.",
      watch: "Quiet hours default OFF for elders; family alerts mirror every verdict.",
    },
    render: (p) => <Notifs {...p} />,
  },
  family: {
    id: "family",
    num: "14",
    label: "FAMILY",
    note: {
      purpose: "Elders' phones, guarded remotely — the B2C2B wedge that actually pays.",
      decision: "Device cards with honest states (PAUSED is shown, not hidden); alert ledger; ₹49/mo family plan, parent pays.",
      watch: "Invite code CHKS-4F9K — family joins with one code.",
    },
    render: (p) => <Family {...p} />,
  },
  weekly: {
    id: "weekly",
    num: "15",
    label: "WEEKLY",
    note: {
      purpose: "Prove the shield's worth weekly — retention through receipts.",
      decision: "Blocked loss framed in ₹ (₹1.4L saved beats “37 blocks”); categories as amber quant bars — T4 DNA.",
      watch: "The mosaic card is live data texture, not a chart image.",
    },
    render: (p) => <Weekly {...p} />,
  },
  settings: {
    id: "settings",
    num: "16",
    label: "SETTINGS",
    note: {
      purpose: "Power without clutter — every row reflects real system state.",
      decision: "Grants, model, battery and theme are live; the POLARITY segment is wired to the real dark/light toggle of this showcase.",
      watch: "Flip DARK/LIGHT here — the entire page re-renders both grounds.",
    },
    render: (p) => <Settings {...p} />,
  },
  trusted: {
    id: "trusted",
    num: "17",
    label: "BHAROSA",
    note: {
      purpose: "A scam shield must itself be trustable — no false positives on bank OTPs.",
      decision: "Verified 140-px bank sender IDs bypass the model entirely — 0 ms, zero OTP false positives. Contacts and delivery apps sit on the same list.",
      watch: "HDFC-BNK mirrors the action you took on the SAFE OTP screen (11).",
    },
    render: (p) => <Trusted {...p} />,
  },
  privacy: {
    id: "privacy",
    num: "18",
    label: "PROOF",
    note: {
      purpose: "The proof section: zero network, zero logs, zero exports — by architecture.",
      decision: "Terminal shows hard numbers (0 packets) instead of promises. The amber quant matrix seals it — T4's “organic | quantized” split as a signature.",
      watch: "EXPORT PROOF — the JSON receipt is the marketing.",
    },
    render: (p) => <Privacy {...p} />,
  },
};
