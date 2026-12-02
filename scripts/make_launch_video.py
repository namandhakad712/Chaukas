#!/usr/bin/env python3
# ============================================================
# CHAUKAS · LAUNCH VIDEO — MONUMENT/DITHER v2.1.0
# 1280×720 (16:9) · 24fps · ~32s · silent (data is the soundtrack)
# Everything is generated: Bayer 8×8 dither art (the kit engine's
# aesthetic), theme-true tokens, phone-frame UI mocks.
# Frames → ffmpeg → docs/assets/launch.mp4 (faststart, yuv420p)
# ============================================================
import math
import os
import shutil

import numpy as np
from PIL import Image, ImageDraw, ImageFont

W, H = 1280, 720
FPS = 24
FRAMES_DIR = "/tmp/render/vid_frames"
OUT = "/home/z/my-project/frugal-decision-shield/docs/assets/launch.mp4"

# ── v2.0 tokens (DESIGN_SPEC §2.1) ─────────────────────────────
NIGHT = (6, 7, 12)          # #06070C
NIGHT_CARD = (12, 14, 22)   # #0C0E16
NIGHT_SEC = (20, 22, 31)    # #14161F
NIGHT_INK = (233, 231, 222) # #E9E7DE
NIGHT_MUT = (139, 143, 163) # #8B8FA3
PAPER = (242, 241, 236)     # #F2F1EC
PAPER_CARD = (251, 250, 247)# #FBFAF7
PAPER_SEC = (232, 230, 223) # #E8E6DF
PAPER_INK = (16, 16, 24)    # #101018
PAPER_MUT = (92, 95, 112)   # #5C5F70
COBALT_D = (58, 78, 255)    # #3A4EFF
COBALT_B_D = (107, 123, 255)# #6B7BFF
COBALT_L = (43, 63, 255)    # #2B3FFF
AMBER_D = (217, 164, 65)    # #D9A441
GREEN_D = (74, 222, 128)    # #4ADE80
RED_D = (255, 84, 112)      # #FF5470
AMBER_L = (185, 126, 31)
GREEN_L = (14, 159, 93)
RED_L = (214, 33, 79)

def rgba(c, a):
    return (c[0], c[1], c[2], int(a * 255))

def mix(a, b, t):
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))

def ink_line(dark, alpha_dark=0.12, alpha_light=0.14):
    return rgba(NIGHT_INK, alpha_dark) if dark else rgba(PAPER_INK, alpha_light)

# ── Bayer 8×8 ordered dither (vectorized) ──────────────────────
B8 = np.array([
    [ 0, 32,  8, 40,  2, 34, 10, 42],
    [48, 16, 56, 24, 50, 18, 58, 26],
    [12, 44,  4, 36, 14, 46,  6, 38],
    [60, 28, 52, 20, 62, 30, 54, 22],
    [ 3, 35, 11, 43,  1, 33,  9, 41],
    [51, 19, 59, 27, 49, 17, 57, 25],
    [15, 47,  7, 39, 13, 45,  5, 37],
    [63, 31, 55, 23, 61, 29, 53, 21],
], dtype=np.float32) / 64.0

def dither_field(x, y, t):
    """Radial ring energy 0..1 — the ORB scene, animated."""
    cx, cy = x * 0.5, y * 0.42
    dx = (np.arange(x)[None, :] - cx) / x
    dy = (np.arange(y)[:, None] - cy) / y
    r = np.sqrt(dx * dx + dy * dy) * 2.2
    return 0.5 + 0.5 * np.sin(r * 18.0 - t * 2.6)

def alarm_field(x, y, t):
    cx, cy = x * 0.5, y * 0.55
    dx = (np.arange(x)[None, :] - cx) / x
    dy = (np.arange(y)[:, None] - cy) / y
    r = np.sqrt(dx * dx + dy * dy) * 2.0
    return 0.5 + 0.5 * np.sin(r * 26.0 - t * 4.2)

def dither_block(field, fg, bg, ow=320):
    """Ordered-dither a low-res field to an RGBA tile upscaled to (W,H)."""
    hh = max(1, int(field.shape[0] * ow / field.shape[1]))
    f = Image.fromarray((field * 255).astype(np.uint8)).resize((ow, hh), Image.BILINEAR)
    f = np.asarray(f, dtype=np.float32) / 255.0
    th = B8[: hh % 8 or 8, : ow % 8 or 8] if False else B8
    tile = np.tile(B8, (hh // 8 + 1, ow // 8 + 1))[:hh, :ow]
    m = (f > tile).astype(np.uint8)
    rgb = np.zeros((hh, ow, 3), dtype=np.uint8)
    bg = np.array(bg, dtype=np.uint8); fg = np.array(fg, dtype=np.uint8)
    rgb[m == 1] = fg; rgb[m == 0] = bg
    return Image.fromarray(rgb).resize((W, H), Image.NEAREST)

# ── fonts ──────────────────────────────────────────────────────
def F(path, size):
    return ImageFont.truetype(path, size)

SERIF_B = "/usr/share/fonts/truetype/liberation/LiberationSerif-Bold.ttf"
SERIF_R = "/usr/share/fonts/truetype/liberation/LiberationSerif-Regular.ttf"
MONO_R = "/usr/share/fonts/truetype/liberation/LiberationMono-Regular.ttf"
MONO_B = "/usr/share/fonts/truetype/liberation/LiberationMono-Bold.ttf"
DEV = "/usr/share/fonts/truetype/freefont/FreeSerif.ttf"

def has_devanagari():
    img = Image.new("L", (200, 80), 0)
    d = ImageDraw.Draw(img)
    d.text((10, 10), "चौकस", font=F(DEV, 56), fill=255)
    return np.asarray(img).max() > 40

DEV_OK = has_devanagari()

# ── drawing helpers ────────────────────────────────────────────
def rrect(d, box, r, **kw):
    d.rounded_rectangle(box, radius=r, **kw)

def phone_frame(img, dark=True):
    """Draw a 9:19.5 phone body centered-right; returns its screen box + draw."""
    scale = 1.0
    ph, pw = int(H * 0.86 * scale), int(H * 0.86 * scale * 9 / 19.5)
    px, py = (W - pw) // 2 + 60, (H - ph) // 2
    d = ImageDraw.Draw(img)
    body = NIGHT_CARD if dark else PAPER_CARD
    d.rounded_rectangle([px, py, px + pw, py + ph], radius=28, fill=body, outline=ink_line(dark), width=1)
    # camera dot
    d.ellipse([px + pw // 2 - 7, py + 14, px + pw // 2 + 7, py + 28], fill=body)
    return (px + 10, py + 40, px + pw - 10, py + ph - 14), d

def status_bar(d, box, dark, threat=False, t=0.0):
    x0, y0, x1, y1 = box
    ink = NIGHT_INK if dark else PAPER_INK
    mut = NIGHT_MUT if dark else PAPER_MUT
    sig = RED_D if threat else (GREEN_D if dark else GREEN_L)
    pulse = 0.45 + 0.55 * abs(math.sin(t * 2.8))
    d.text((x0 + 12, y0 + 8), "09:41", font=F(MONO_R, 13), fill=rgba(ink, 0.9))
    d.ellipse([x0 + 150, y0 + 12, x0 + 158, y0 + 20], fill=rgba(sig, pulse))
    d.text((x0 + 166, y0 + 8), ("THREAT" if threat else "SHIELD") + " · JIO 4G · 87%",
           font=F(MONO_R, 11), fill=rgba(mut, 1.0))

def tab_bar(d, box, dark):
    x0, y0, x1, y1 = box
    ink = NIGHT_INK if dark else PAPER_INK
    mut = NIGHT_MUT if dark else PAPER_MUT
    cobalt = COBALT_D if dark else COBALT_L
    d.line([x0, y1 - 44, x1, y1 - 44], fill=ink_line(dark), width=1)
    tabs = ["SHIELD", "FEED", "FAMILY", "MORE"]
    seg = (x1 - x0) / 4
    for i, tb in enumerate(tabs):
        cx = x0 + seg * i + seg / 2
        on = i == 0
        d.ellipse([cx - 2, y1 - 36, cx + 2, y1 - 32], fill=rgba(cobalt, 1) if on else rgba(mut, 0.6))
        d.text((cx, y1 - 28), tb, font=F(MONO_R, 10), fill=rgba(ink, 1) if on else rgba(mut, 0.9), anchor="ma")

def badge(d, xy, label, sig, dark):
    x, y = xy
    d.rounded_rectangle([x, y, x + len(label) * 7.2 + 22, y + 20], radius=999,
                        fill=rgba(sig, 0.10), outline=rgba(sig, 0.40), width=1)
    d.ellipse([x + 8, y + 6, x + 14, y + 12], fill=rgba(sig, 1))
    d.text((x + 18, y + 4), label, font=F(MONO_B, 10), fill=rgba(sig, 1))

def mono(d, xy, s, size, color, font=MONO_R, anchor="la"):
    d.text(xy, s, font=F(font, size), fill=color, anchor=anchor)

def scene_head(d, box, dark, t, kicker, line, sub=None):
    x0, y0, x1, _ = box
    ink = NIGHT_INK if dark else PAPER_INK
    cobalt = COBALT_D if dark else COBALT_L
    mono(d, (x0 + 12, y0 + 34), kicker, 11, rgba(cobalt, 1), MONO_B)
    d.text((x0 + 12, y0 + 52), line, font=F(SERIF_B, 30), fill=rgba(ink, 1))

def scrim_top(img, ground, height=120):
    g = np.array(ground, dtype=np.float32)
    arr = np.asarray(img.convert("RGB")).astype(np.float32)
    fade = np.linspace(1.0, 0.0, height)[:, None, None] ** 1.5
    arr[:height] = arr[:height] * (1 - fade) + g[None, None, :] * fade
    return Image.fromarray(arr.astype(np.uint8))

def scrim_left(img, ground, width=560, strength=1.0):
    """Directional scrim — the ONLY gradient the law allows (§1.4):
    body copy never sits directly on dither."""
    g = np.array(ground, dtype=np.float32)
    arr = np.asarray(img.convert("RGB")).astype(np.float32)
    fade = (np.linspace(1.0, 0.0, width)[None, :, None] ** 1.4) * strength
    arr[:, :width] = arr[:, :width] * (1 - fade) + g[None, None, :] * fade
    return Image.fromarray(arr.astype(np.uint8))

def frame(art=None, dark=True):
    img = Image.new("RGB", (W, H), NIGHT if dark else PAPER)
    if art is not None:
        img.paste(art, (0, 0))
    return img, ImageDraw.Draw(img)

def caption_bar(d, x, y, kicker, headline, sub=None, dark=True, maxw=420):
    ink = NIGHT_INK if dark else PAPER_INK
    cobalt = COBALT_D if dark else COBALT_L
    mut = NIGHT_MUT if dark else PAPER_MUT
    mono(d, (x, y), kicker, 13, rgba(cobalt, 1), MONO_B)
    d.text((x, y + 22), headline, font=F(SERIF_B, 34), fill=rgba(ink, 1))
    yy = y + 64
    if sub:
        for ln in sub.split("\n"):
            mono(d, (x, yy), ln, 13, rgba(mut, 1))
            yy += 18

# ── scenes ─────────────────────────────────────────────────────
def sc_cold_open(t, ft):
    """0-4.2s — dither orb rises, wordmark reveals."""
    art = dither_block(dither_field(W, H, ft), COBALT_D, NIGHT, ow=320)
    img, d = frame(art)
    img = scrim_top(img, NIGHT, 320)
    d = ImageDraw.Draw(img)
    rev = min(1.0, ft / 1.6)
    if DEV_OK:
        d.text((W // 2, 240), "चौकस", font=F(DEV, 92), fill=rgba(NIGHT_INK, rev), anchor="mm")
        d.text((W // 2, 320), "C H A U K A S", font=F(SERIF_B, 34), fill=rgba(NIGHT_INK, rev), anchor="mm")
    else:
        d.text((W // 2, 260), "C H A U K A S", font=F(SERIF_B, 64), fill=rgba(NIGHT_INK, rev), anchor="mm")
    mono(d, (W // 2, 370), "OFFLINE SCAM SHIELD · MADE FOR BHARAT", 14, rgba(COBALT_B_D, 1), MONO_B, "ma")
    tick = "SMS · WhatsApp · Telegram · paytm — SCANNED ON-DEVICE, 0 BYTES LEAVE THE PHONE"
    xoff = int((ft * 60) % (len(tick) * 9))
    mono(d, (W - xoff, 430), tick, 11, rgba(NIGHT_MUT, 0.9))
    d.line([80, 410, W - 80, 410], fill=rgba(NIGHT_INK, 0.12), width=1)
    d.line([80, 452, W - 80, 452], fill=rgba(NIGHT_INK, 0.12), width=1)
    return img

def sc_home(t, ft):
    """4.2-9s — shield home mock + caption."""
    art = dither_block(dither_field(W, H, ft * 0.7), COBALT_D, NIGHT, ow=280)
    img, _ = frame(art)
    img = Image.blend(img, Image.new("RGB", (W, H), NIGHT), 0.55)
    img = scrim_left(img, NIGHT, 560, 0.92)  # caption side — law §1.4
    box, d = phone_frame(img)
    x0, y0, x1, y1 = box
    ink = NIGHT_INK
    mut = NIGHT_MUT
    status_bar(d, box, True, t=t)
    d.text((x0 + 12, y0 + 34), "Chaukas", font=F(SERIF_B, 26), fill=rgba(ink, 1))
    # risk index card with orb art
    card_y = y0 + 78
    rrect(d, [x0 + 12, card_y, x1 - 12, card_y + 92], 12, fill=NIGHT_CARD, outline=rgba(ink, 0.12), width=1)
    art2 = dither_block(dither_field(200, 180, ft), COBALT_D, NIGHT_CARD, ow=90)
    art2 = art2.crop((int(art2.width/2 - 70), int(art2.height/2 - 60), int(art2.width/2 + 70), int(art2.height/2 + 60)))
    img.paste(art2, (int(x0) + 16, int(card_y) + 8))
    d = ImageDraw.Draw(img)
    mono(d, (x0 + 170, card_y + 14), "RISK INDEX", 9, rgba(mut, 1))
    d.text((x0 + 170, card_y + 28), "87", font=F(SERIF_B, 44), fill=rgba(ink, 1))
    mono(d, (x0 + 170, card_y + 76), "STEADY — 3/21 BLOCKED", 8, rgba(mut, 1))
    # feed rows (kit cards)
    rows = [
        ("HDFC-BNK · verified ✓", "OTP 483920 for ₹1,500 txn. Never share.", "SAFE", GREEN_D),
        ("PK-DELIVERY", "Parcel held at customs. Pay ₹2,500 fee.", "SUSPECT", AMBER_D),
        ("+91 61002", "KBC lucky draw ₹25,00,000. Send fee first.", "CRITICAL", RED_D),
    ]
    ry = card_y + 108
    for sender, body, lvl, sig in rows:
        rrect(d, [x0 + 12, ry, x1 - 12, ry + 62], 12, fill=NIGHT_CARD, outline=rgba(ink, 0.12), width=1)
        d.text((x0 + 24, ry + 8), sender, font=F(MONO_B, 10), fill=rgba(ink, 1))
        mono(d, (x0 + 24, ry + 24), body, 10, rgba(ink, 0.8))
        badge(d, (int(x0) + 24, int(ry) + 38), lvl, sig, True)
        ry += 70
    tab_bar(d, box, True)
    caption_bar(d, 90, 150, "01 · THE SHIELD", "Sees. Judges.\nBlocks.", "SMS + notifications · on-device INT4 brain\n35-70 ms verdict · rules engine first")
    return img

def sc_verdict(t, ft):
    """9-13.8s — critical verdict with trace."""
    art = dither_block(dither_field(W, H, ft * 0.5), COBALT_D, NIGHT, ow=260)
    img, _ = frame(Image.blend(Image.new("RGB", (W, H), NIGHT), art, 0.3))
    box, d = phone_frame(img)
    x0, y0, x1, y1 = box
    ink = NIGHT_INK; mut = NIGHT_MUT
    status_bar(d, box, True, threat=True, t=t)
    mono(d, (x0 + 12, y0 + 36), "LIVE VERDICT · CRITICAL", 9, rgba(RED_D, 1), MONO_B)
    d.text((x0 + 12, y0 + 52), "Digital arrest\nnahi hoti.", font=F(SERIF_B, 30), fill=rgba(ink, 1))
    mono(d, (x0 + 12, y0 + 130), "“VIDEO CALL PE POLICE AA RAHI HAI”", 9, rgba(ink, 0.85))
    mono(d, (x0 + 12, y0 + 146), "Kanoon kabhi video pe nahi aata. Band karo.", 9, rgba(mut, 1))
    rrect(d, [x0 + 12, y0 + 178, x1 - 12, y0 + 320], 8, fill=NIGHT_SEC, outline=rgba(ink, 0.12), width=1)
    trace = ["├ RULES      14/14 PASS      3.2 ms", "├ INT4       ARMED · 35 ms", "└ CLOUD      d3-flash · p=0.94"]
    for i, ln in enumerate(trace):
        mono(d, (x0 + 26, y0 + 192 + i * 18), ln, 10, rgba(ink, 0.9))
    badge(d, (int(x0) + 26, int(y0) + 262), "CRITICAL", RED_D, True)
    d.text((x1 - 130, y0 + 254), "BLOCK", font=F(MONO_B, 12), fill=rgba(RED_D, 1))
    d.rounded_rectangle([x1 - 140, y0 + 246, x1 - 24, y0 + 280], radius=999, outline=rgba(RED_D, 0.5), width=1)
    caption_bar(d, 90, 150, "02 · THE VERDICT", "Truth in\n35-70 ms.", "├ rules engine · 14 families\n└ decision models · d3-flash/ultra", dark=True)
    return img

def scrim_right(img, ground, width=560, strength=1.0):
    g = np.array(ground, dtype=np.float32)
    arr = np.asarray(img.convert("RGB")).astype(np.float32)
    fade = (np.linspace(0.0, 1.0, width)[None, :, None] ** 1.4) * strength
    arr[:, -width:] = arr[:, -width:] * (1 - fade) + g[None, None, :] * fade
    return Image.fromarray(arr.astype(np.uint8))

def sc_panic(t, ft):
    """13.8-18.6s — alarm full-bleed."""
    art = dither_block(alarm_field(W, H, ft), RED_D, NIGHT_CARD, ow=320)
    img, d = frame(art)
    img = scrim_left(img, NIGHT, 620, 0.88)   # headline + cards breathe (law §1.4)
    img = scrim_right(img, NIGHT, 480, 0.82)  # caption side
    d = ImageDraw.Draw(img)
    ink = NIGHT_INK
    mono(d, (90, 120), "PANIC SHIELD · ACTIVE", 11, rgba(RED_D, 1), MONO_B)
    d.text((90, 142), "Sab theek hoga.", font=F(SERIF_B, 40), fill=rgba(ink, 1))
    d.text((90, 190), "Bas ", font=F(SERIF_B, 40), fill=rgba(ink, 1))
    w3 = d.textlength("Bas ", font=F(SERIF_B, 40))
    d.text((90 + w3, 190), "3 kaam", font=F(SERIF_B, 40), fill=rgba(RED_D, 1))
    steps = [("01  CALL KATDO", "END THE CALL"), ("02  FAMILY KO BATAO", "ALERT MAA + PAPA"), ("03  1930 DIAL", "DIAL 1930")]
    y = 262
    for title, cta in steps:
        rrect(d, [90, y, 700, y + 58], 12, fill=rgba(NIGHT_CARD, 0.92), outline=rgba(NIGHT_INK, 0.12), width=1)
        mono(d, (110, y + 12), title, 13, rgba(ink, 1), MONO_B)
        num_x = 110 + d.textlength(title, font=F(MONO_B, 13))
        d.rounded_rectangle([540, y + 12, 680, y + 42], radius=999, fill=rgba(RED_D, 1))
        mono(d, (610, y + 20), cta, 10, rgba(NIGHT, 1), MONO_B, "ma")
        y += 70
    # hold pill
    hold = (ft % 2.4) / 2.4
    d.rounded_rectangle([90, y + 10, 700, y + 62], radius=999, outline=rgba(RED_D, 0.55), width=1)
    d.rounded_rectangle([90, y + 10, 90 + (700 - 90) * hold, y + 62], radius=999, fill=rgba(RED_D, 0.35))
    mono(d, (395, y + 28), "HOLD 2s TO DISMISS", 12, rgba(NIGHT_INK, 1), MONO_B, "ma")
    mono(d, (810, 150), "03 · PANIC SHIELD", 13, rgba(RED_D, 1), MONO_B)
    mono(d, (810, 172), "HOLD 2s TO DISMISS", 12, rgba(NIGHT_INK, 0.95))
    mono(d, (810, 196), "1930 · CYBER HELPLINE WIRED", 11, rgba(NIGHT_MUT, 1))
    return img

def sc_light(t, ft):
    """18.6-23.4s — editorial paper ground + light phone."""
    art = dither_block(dither_field(W, H, ft * 0.6), COBALT_L, PAPER, ow=300)
    img, _ = frame(art, dark=False)
    img = Image.blend(img, Image.new("RGB", (W, H), PAPER), 0.5)
    box, d = phone_frame(img, dark=False)
    x0, y0, x1, y1 = box
    ink = PAPER_INK; mut = PAPER_MUT
    status_bar(d, box, False, t=t)
    d.text((x0 + 12, y0 + 34), "Chaukas", font=F(SERIF_B, 26), fill=rgba(ink, 1))
    rrect(d, [x0 + 12, y0 + 78, x1 - 12, y0 + 168], 12, fill=PAPER_CARD, outline=rgba(ink, 0.14), width=1)
    mono(d, (x0 + 24, y0 + 92), "RISK INDEX", 9, rgba(mut, 1))
    d.text((x0 + 24, y0 + 106), "87", font=F(SERIF_B, 44), fill=rgba(ink, 1))
    mono(d, (x0 + 120, y0 + 130), "STEADY — 3/21 BLOCKED", 8, rgba(mut, 1))
    rows = [("SBINB · verified ✓", "Your a/c ends 4471 credited ₹2,000.", "SAFE", GREEN_L),
            ("UIDAI-FK", "Aadhaar-PAN link expired. Update KYC.", "CRITICAL", RED_L)]
    ry = y0 + 184
    for sender, body, lvl, sig in rows:
        rrect(d, [x0 + 12, ry, x1 - 12, ry + 62], 12, fill=PAPER_CARD, outline=rgba(ink, 0.14), width=1)
        d.text((x0 + 24, ry + 8), sender, font=F(MONO_B, 10), fill=rgba(ink, 1))
        mono(d, (x0 + 24, ry + 24), body, 10, rgba(ink, 0.85))
        badge(d, (int(x0) + 24, int(ry) + 38), lvl, sig, False)
        ry += 70
    tab_bar(d, box, False)
    caption_bar(d, 90, 150, "04 · TWO GROUNDS", "Day watch.\nNight watch.", "Monumental night #06070C\nEditorial paper #F2F1EC", dark=False)
    # toggle chip
    tx, ty = 90, 300
    d.rounded_rectangle([tx, ty, tx + 120, ty + 30], radius=999, outline=rgba(ink, 0.14), width=1)
    mono(d, (tx + 16, ty + 8), "LIGHT", 10, rgba(ink, 1), MONO_B)
    d.ellipse([tx + 92, ty + 9, tx + 106, ty + 23], fill=rgba(AMBER_L, 1))
    return img

def sc_quant(t, ft):
    """23.4-27.6s — quant matrix + engine receipts."""
    img, d = frame(dark=True)
    ink = NIGHT_INK; mut = NIGHT_MUT
    mono(d, (90, 120), "05 · THE ENGINE", 13, rgba(COBALT_B_D, 1), MONO_B)
    d.text((90, 142), "Numbers,\nnot vibes.", font=F(SERIF_B, 36), fill=rgba(ink, 1))
    mono(d, (90, 240), "35-70 MS VERDICT · 4GB RAM OK · ISLOWRAM → 220px/12fps", 11, rgba(mut, 1))
    mono(d, (90, 262), "F1 0.98 DEMO CORPUS · 397 MB INT4 · PLAY ASSET DELIVERY", 11, rgba(mut, 1))
    # quant matrix panel right (amber cells re-roll)
    qx, qy, qw, qh = 640, 110, 550, 380
    ow, oh = 16, 11
    cell = qw / ow
    rng = np.random.default_rng(int(ft * 24) % (2**32))
    for gy in range(oh):
        for gx in range(ow):
            s = rng.random()
            xx, yy = int(qx + gx * cell), int(qy + gy * (qh / oh))
            cw, ch = int(cell) - 2, int(qh / oh) - 2
            if s > 0.42:
                col = [AMBER_D, (180, 83, 9), (229, 192, 107), (138, 106, 47)][int(s * 4) % 4]
                d.rectangle([xx, yy, xx + cw, yy + ch], fill=rgba(col, 1))
                d.text((xx + cw / 2, yy + ch / 2), "%02d" % int(s * 99), font=F(MONO_B, 12),
                       fill=rgba(NIGHT_CARD, 1), anchor="mm")
            else:
                d.rectangle([xx, yy, xx + cw, yy + ch], fill=rgba((22, 163, 74), 0.16))
                d.text((xx + cw / 2, yy + ch / 2), "%02d" % int(s * 99), font=F(MONO_R, 12),
                       fill=rgba(GREEN_D, 0.67), anchor="mm")
    rrect(d, [qx - 6, qy - 6, qx + qw + 6, qy + qh + 6], 4, outline=rgba(ink, 0.12), width=1)
    d.rectangle([qx - 6, qy - 6, qx - 4, qy + qh + 6], fill=rgba(ink, 0.7))  # 2dp ink spine
    mono(d, (qx, qy + qh + 16), "MODEL v2 INT4 · RULES ENGINE LIVE", 10, rgba(mut, 1))
    return img

def sc_end(t, ft):
    """27.6-32s — end card."""
    art = dither_block(dither_field(W, H, ft * 0.4), COBALT_D, NIGHT, ow=300)
    img, d = frame(art)
    img = scrim_top(img, NIGHT, 420)
    img = Image.blend(img, Image.new("RGB", (W, H), NIGHT), 0.25)
    d = ImageDraw.Draw(img)
    rev = min(1.0, ft / 1.4)
    if DEV_OK:
        d.text((W // 2, 250), "चौकस", font=F(DEV, 72), fill=rgba(NIGHT_INK, rev), anchor="mm")
    d.text((W // 2, 322), "C H A U K A S", font=F(SERIF_B, 30), fill=rgba(NIGHT_INK, rev), anchor="mm")
    mono(d, (W // 2, 366), "v2.1.0 · APACHE-2.0 · OFFLINE-FIRST · 0 BYTES", 13, rgba(COBALT_B_D, 1), MONO_B, "ma")
    mono(d, (W // 2, 400), "github.com/namandhakad712/Chaukas", 15, rgba(NIGHT_INK, 1), MONO_B, "ma")
    mono(d, (W // 2, 424), "MADE FOR BHARAT · जय हिंद", 12, rgba(NIGHT_MUT, 0.95), MONO_R, "ma")
    return img

SCENES = [
    (0.0, 4.2, sc_cold_open),
    (4.2, 9.0, sc_home),
    (9.0, 13.8, sc_verdict),
    (13.8, 18.6, sc_panic),
    (18.6, 22.6, sc_light),
    (22.6, 27.6, sc_quant),
    (27.6, 32.0, sc_end),
]

def main():
    shutil.rmtree(FRAMES_DIR, ignore_errors=True)
    os.makedirs(FRAMES_DIR, exist_ok=True)
    total = 0
    for start, end, fn in SCENES:
        n0 = int(start * FPS)
        n1 = int(end * FPS)
        for n in range(n0, n1):
            ft = n / FPS - start
            img = fn(ft, ft)
            img.save(f"{FRAMES_DIR}/f{n:05d}.png")
            total += 1
        print(f"scene {fn.__name__}: frames {n0}-{n1 - 1}")
    print("total frames:", total, "· duration:", total / FPS, "s")

    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    audio = (
        "-f lavfi -i \"sine=frequency=55:duration=32:sample_rate=44100\" "
        "-f lavfi -i \"sine=frequency=82.5:duration=32:sample_rate=44100\" "
        "-filter_complex \"[1:a]volume=0.10[a];[2:a]volume=0.05[b];[a][b]amix=2,"
        "afade=t=in:d=2.5,afade=t=out:st=29.5:d=2.5[out]\" -map 0:v -map \"[out]\" "
        "-c:a aac -b:a 96k -shortest"
    )
    cmd = (f"ffmpeg -y -framerate {FPS} -i {FRAMES_DIR}/f%05d.png {audio} "
           f"-c:v libx264 -preset slow -crf 24 -pix_fmt yuv420p -movflags +faststart "
           f"-vf scale=1280:720 \"{OUT}\"")
    os.system(cmd)
    sz = os.path.getsize(OUT) / 1e6 if os.path.exists(OUT) else 0
    print(f"OUT {OUT} · {sz:.1f} MB")

if __name__ == "__main__":
    main()
