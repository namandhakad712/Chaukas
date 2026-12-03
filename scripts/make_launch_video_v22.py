#!/usr/bin/env python3
# ============================================================
# CHAUKAS · LAUNCH FILM v2.2 — built from the REAL rendered screens
# (design/CHAUKAS-DESIGN-KIT/05-SCREENS-PNG s01..s18, dark + light)
# Cinematic language: alternating editorial split, Ken Burns drift
# (eased crop-zoom on pre-scaled art), kinetic serif line reveals
# (ease-out-cubic slide), 0.5s crossfade with scale punch, dither
# ambient ONLY behind the phone (law §1.4), hairline phone frame.
# 1280×720 · 24fps · 36s · drone bed.
# ============================================================
import math
import os
import shutil

import numpy as np
from PIL import Image, ImageDraw, ImageFont

W, H = 1280, 720
FPS = 24
FRAMES_DIR = "/tmp/render/film22"
OUT = "/home/z/my-project/frugal-decision-shield/docs/assets/launch.mp4"
SCREENS = "/home/z/my-project/frugal-decision-shield/design/CHAUKAS-DESIGN-KIT/05-SCREENS-PNG"

# tokens
NIGHT = (6, 7, 12); NIGHT_CARD = (12, 14, 22)
NIGHT_INK = (233, 231, 222); NIGHT_MUT = (139, 143, 163)
PAPER = (242, 241, 236); PAPER_INK = (16, 16, 24); PAPER_MUT = (92, 95, 112)
COBALT_D = (58, 78, 255); COBALT_B = (107, 123, 255); COBALT_L = (43, 63, 255)
RED = (255, 84, 112); AMBER = (217, 164, 65); GREEN = (74, 222, 128)

def rgba(c, a): return (c[0], c[1], c[2], max(0, min(255, int(a * 255))))

# ── easing ──
def ease_out_cubic(t): return 1 - (1 - min(1.0, max(0.0, t))) ** 3
def ease_in_out(t):
    t = min(1.0, max(0.0, t))
    return 4 * t ** 3 if t < 0.5 else 1 - (-2 * t + 2) ** 3 / 2

# ── Bayer 8×8 dither (kit engine aesthetic) ──
B8 = np.array([[0,32,8,40,2,34,10,42],[48,16,56,24,50,18,58,26],
               [12,44,4,36,14,46,6,38],[60,28,52,20,62,30,54,22],
               [3,35,11,43,1,33,9,41],[51,19,59,27,49,17,57,25],
               [15,47,7,39,13,45,5,37],[63,31,55,23,61,29,53,21]], np.float32)/64.0

def orb_field(w, h, t):
    cx, cy = w * 0.62, h * 0.5
    dx = (np.arange(w)[None, :] - cx) / w
    dy = (np.arange(h)[:, None] - cy) / h
    r = np.sqrt(dx * dx + dy * dy) * 2.4
    return 0.5 + 0.5 * np.sin(r * 20.0 - t * 2.2)

def dither_tile(field, fg, bg, ow=300):
    hh = max(1, int(field.shape[0] * ow / field.shape[1]))
    f = Image.fromarray((field * 255).astype(np.uint8)).resize((ow, hh), Image.BILINEAR)
    f = np.asarray(f, np.float32) / 255.0
    tile = np.tile(B8, (hh // 8 + 1, ow // 8 + 1))[:hh, :ow]
    m = (f > tile)
    rgb = np.zeros((hh, ow, 3), np.uint8)
    rgb[m] = np.array(fg, np.uint8); rgb[~m] = np.array(bg, np.uint8)
    return Image.fromarray(rgb)

# ── fonts ──
SERIF_B = "/usr/share/fonts/truetype/liberation/LiberationSerif-Bold.ttf"
SERIF_R = "/usr/share/fonts/truetype/liberation/LiberationSerif-Regular.ttf"
MONO_R = "/usr/share/fonts/truetype/liberation/LiberationMono-Regular.ttf"
MONO_B = "/usr/share/fonts/truetype/liberation/LiberationMono-Bold.ttf"
DEV = "/usr/share/fonts/truetype/freefont/FreeSerif.ttf"
def F(path, s): return ImageFont.truetype(path, s)

def dev_ok():
    img = Image.new("L", (300, 100), 0)
    ImageDraw.Draw(img).text((10, 10), "चौकस", font=F(DEV, 70), fill=255)
    return np.asarray(img).max() > 40
DEV_OK = dev_ok()

# ── screen art prep ──
ART_H = 620
ZOOM_MAX = 1.10
def prep_screen(name):
    """Load a real screen render, pre-scale to ZOOM_MAX size. Returns dict."""
    im = Image.open(os.path.join(SCREENS, name)).convert("RGB")
    big_h = int(ART_H * ZOOM_MAX)
    big = im.resize((int(im.width * big_h / im.height), big_h), Image.LANCZOS)
    return {"big": big, "w": big.width, "h": big.height}

def draw_screen_art(img, art, side, t01, dark=True):
    """Ken Burns zoom + hairline phone frame + dither ambient behind."""
    # Ken Burns: eased zoom window on the pre-scaled big art
    z = 1.0 + (ZOOM_MAX - 1.0) * ease_in_out(t01)
    vw = int(art["w"] / ZOOM_MAX * z); vh = int(art["h"] / ZOOM_MAX * z)
    x0 = (art["w"] - vw) // 2; y0 = (art["h"] - vh) // 2
    frame_art = art["big"].crop((x0, y0, x0 + vw, y0 + vh)).resize(
        (int(art["w"] / ZOOM_MAX), int(art["h"] / ZOOM_MAX)), Image.LANCZOS)
    aw, ah = frame_art.size
    px = (W - aw - 84) if side == "right" else 84
    py = (H - ah) // 2

    # dither ambient band behind the phone side only
    amb_w = 560 if side == "right" else 560
    ax = (W - amb_w) if side == "right" else 0
    field = orb_field(amb_w, H, t01 * 3.1 + (0 if side == "right" else 1.7))
    cobalt = COBALT_D if dark else COBALT_L
    ground = NIGHT if dark else PAPER
    amb = dither_tile(field, cobalt, ground, ow=280)
    amb = amb.resize((amb_w, H), Image.NEAREST)
    alpha = np.asarray(amb.convert("RGB"), np.float32)
    base = np.asarray(img, np.float32)
    a = 0.30 * (1.0 - ease_out_cubic(min(1.0, t01 * 6)))  # ambient settles in fast
    base[:, ax:ax + amb_w] = base[:, ax:ax + amb_w] * (1 - a) + alpha * a
    img = Image.fromarray(base.astype(np.uint8))

    d = ImageDraw.Draw(img)
    # phone hairline frame + camera dot
    d.rounded_rectangle([px - 8, py - 8, px + aw + 8, py + ah + 8], radius=30,
                        outline=rgba(NIGHT_INK if dark else PAPER_INK, 0.16), width=1)
    d.ellipse([px + aw // 2 - 6, py - 2, px + aw // 2 + 6, py + 10],
              fill=(NIGHT_CARD if dark else (251, 250, 247)))
    img.paste(frame_art, (px, py))
    # center-side scrim so type sits on clean ground (law §1.4)
    g = np.array(ground, np.float32)
    arr = np.asarray(img, np.float32)
    scw = 640
    if side == "right":
        fade = np.linspace(1.0, 0.0, scw)[None, :, None] ** 1.3
        arr[:, :scw] = arr[:, :scw] * (1 - fade) + g[None, None, :] * fade
    else:
        fade = np.linspace(0.0, 1.0, scw)[None, :, None] ** 1.3
        arr[:, W - scw:] = arr[:, W - scw:] * (1 - fade) + g[None, None, :] * fade
    return Image.fromarray(arr.astype(np.uint8))

def kinetic_lines(d, lines, x, y, t01, size, color, accent_last=None, font_path=SERIF_B):
    """Each line slides up 26px with ease-out-cubic, staggered 90ms."""
    yy = y
    for i, ln in enumerate(lines):
        lt = ease_out_cubic(max(0.0, (t01 - i * 0.090) / 0.42))
        col = accent_last if (accent_last and i == len(lines) - 1) else color
        d.text((x, yy + (1 - lt) * 26), ln, font=F(font_path, size),
               fill=rgba(col, lt), anchor="la")
        yy += int(size * 1.16)

def kicker(d, x, y, s, color, t01):
    d.text((x, y + (1 - ease_out_cubic(min(1.0, t01 / 0.3))) * 14), s,
           font=F(MONO_B, 13), fill=rgba(color, ease_out_cubic(min(1.0, t01 / 0.3))))

def subline(d, x, y, s, color, t01):
    d.text((x, y + (1 - ease_out_cubic(max(0.0, (t01 - 0.30) / 0.4))) * 12), s,
           font=F(MONO_R, 12), fill=rgba(color, ease_out_cubic(max(0.0, (t01 - 0.30) / 0.4))))

# ── scenes: (screen, side, dark, kicker, lines, accent, sub) ──
SCENES = [
    ("s06-dark.png",  "right", True,  "01 · THE SHIELD", ["Sees every message.", "Judges on-device."], None,
     "SMS · WhatsApp · Telegram · paytm — listener-based, zero read-sms"),
    ("s09-dark.png",  "left",  True,  "02 · THE VERDICT", ["Truth in", "35-70 ms."], RED,
     "rules engine first · int4 brain · System One decision models opt-in"),
    ("s12-dark.png",  "right", True,  "03 · PANIC SHIELD", ["Sab theek hoga.", None], None,
     "video-call arrest protocol · 1930 wired · one tap"),
    ("s14-dark.png",  "left",  True,  "04 · FAMILY", ["Papa ke phone pe", "bhi shield."], None,
     "linked devices · shared blocklist · weekly hisaab"),
    ("s15-light.png", "right", False, "05 · THE RECEIPTS", ["Numbers,", "not vibes."], None,
     "two grounds · one system — monumental night, editorial paper"),
    ("s05-dark.png",  "left",  True,  "06 · THE BRAIN", ["0.6B params.", "397 MB. ₹0."], None,
     "int4 on-device · OTA download with sha-256 gate · islowram aware"),
    ("s18-dark.png",  "right", True,  "07 · PRIVACY PROOF", ["0 bytes.", "Ever."], None,
     "egress receipt on-device · pii redaction before any cloud call"),
]
DUR_SCENE = 4.0
XFADE = 0.5
TITLE_DUR = 4.0
END_DUR = 4.0
TOTAL = TITLE_DUR + len(SCENES) * DUR_SCENE + END_DUR

def render_title(t01, t_abs):
    img = Image.new("RGB", (W, H), NIGHT)
    amb = dither_tile(orb_field(W, H, t_abs * 1.1), COBALT_D, NIGHT, ow=320).resize((W, H), Image.NEAREST)
    arr = np.asarray(img, np.float32)
    al = np.asarray(amb.convert("RGB"), np.float32)
    a = 0.42
    arr = arr * (1 - a) + al * a
    img = Image.fromarray(arr.astype(np.uint8))
    g = np.array(NIGHT, np.float32); arr = np.asarray(img, np.float32)
    fade = np.linspace(1.0, 0.0, 470)[:, None, None] ** 1.4
    arr[:470] = arr[:470] * (1 - fade) + g[None, None, :] * fade
    img = Image.fromarray(arr.astype(np.uint8))
    d = ImageDraw.Draw(img)
    y0 = 150
    if DEV_OK:
        d.text((W // 2, y0 + 120), "चौकस", font=F(DEV, 110),
               fill=rgba(NIGHT_INK, ease_out_cubic(t01 / 0.5)), anchor="mm")
    d.text((W // 2, y0 + 210), "C H A U K A S", font=F(SERIF_B, 46),
           fill=rgba(NIGHT_INK, ease_out_cubic(max(0.0, (t01 - 0.15) / 0.5))), anchor="mm")
    d.text((W // 2, y0 + 268), "THE OFFLINE SCAM SHIELD FOR BHARAT", font=F(MONO_B, 15),
           fill=rgba(COBALT_B, ease_out_cubic(max(0.0, (t01 - 0.30) / 0.5))), anchor="mm")
    d.text((W // 2, y0 + 300), "v2.3.0 · APACHE-2.0 · ON-DEVICE", font=F(MONO_R, 12),
           fill=rgba(NIGHT_MUT, ease_out_cubic(max(0.0, (t01 - 0.45) / 0.5))), anchor="mm")
    return img

def render_scene(sc, ft):
    name, side, dark, kick, lines, accent, sub = sc
    art = prep_screen(name)
    img = Image.new("RGB", (W, H), NIGHT if dark else PAPER)
    img = draw_screen_art(img, art, side, ft / DUR_SCENE, dark)
    d = ImageDraw.Draw(img)
    ink = NIGHT_INK if dark else PAPER_INK
    mut = NIGHT_MUT if dark else PAPER_MUT
    cobalt = COBALT_D if dark else COBALT_L
    tx = 96 if side == "right" else W - 640
    kicker(d, tx, 128, kick, cobalt, ft / DUR_SCENE)
    kinetic_lines(d, [l for l in lines if l], tx, 156, ft / DUR_SCENE, 52, ink,
                  accent_last=accent)
    subline(d, tx, 320, sub, mut, ft / DUR_SCENE)
    return img

def render_end(t01, t_abs):
    img = Image.new("RGB", (W, H), NIGHT)
    amb = dither_tile(orb_field(W, H, t_abs * 0.9), COBALT_D, NIGHT, ow=320).resize((W, H), Image.NEAREST)
    arr = np.asarray(img, np.float32)
    arr = arr * 0.55 + np.asarray(amb.convert("RGB"), np.float32) * 0.45
    img = Image.fromarray(arr.astype(np.uint8))
    g = np.array(NIGHT, np.float32); arr = np.asarray(img, np.float32)
    fade = np.linspace(1.0, 0.0, 500)[:, None, None] ** 1.4
    arr[:500] = arr[:500] * (1 - fade) + g[None, None, :] * fade
    img = Image.fromarray(arr.astype(np.uint8))
    d = ImageDraw.Draw(img)
    if DEV_OK:
        d.text((W // 2, 240), "चौकस", font=F(DEV, 80), fill=rgba(NIGHT_INK, ease_out_cubic(t01 / 0.6)), anchor="mm")
    d.text((W // 2, 330), "C H A U K A S", font=F(SERIF_B, 34), fill=rgba(NIGHT_INK, ease_out_cubic(max(0.0, (t01 - 0.15) / 0.6))), anchor="mm")
    d.text((W // 2, 375), "v2.3.0 · APACHE-2.0 · MADE FOR BHARAT", font=F(MONO_B, 14), fill=rgba(COBALT_B, ease_out_cubic(max(0.0, (t01 - 0.3) / 0.6))), anchor="mm")
    d.text((W // 2, 405), "github.com/namandhakad712/Chaukas", font=F(MONO_B, 15), fill=rgba(NIGHT_INK, ease_out_cubic(max(0.0, (t01 - 0.45) / 0.6))), anchor="mm")
    d.text((W // 2, 432), "RULES FIRST · BRAIN OPTIONAL · CLOUD OPT-IN", font=F(MONO_R, 11), fill=rgba(NIGHT_MUT, ease_out_cubic(max(0.0, (t01 - 0.6) / 0.6))), anchor="mm")
    return img

def xfade(a, b, t):
    """Crossfade with scale punch on the incoming frame."""
    t = ease_in_out(t)
    if t <= 0: return a
    if t >= 1: return b
    aw = a.resize((int(W * (1 + 0.02 * (1 - t))), int(H * (1 + 0.02 * (1 - t)))), Image.BILINEAR)
    ax = (aw.width - W) // 2; ay = (aw.height - H) // 2
    a = aw.crop((ax, ay, ax + W, ay + H))
    return Image.blend(a, b, t)

def main():
    shutil.rmtree(FRAMES_DIR, ignore_errors=True)
    os.makedirs(FRAMES_DIR, exist_ok=True)
    n_frames = int(TOTAL * FPS)
    title_end = TITLE_DUR
    scenes_start = title_end - XFADE
    for n in range(n_frames):
        t_abs = n / FPS
        if t_abs < title_end - XFADE:
            img = render_title(t_abs / TITLE_DUR, t_abs)
        elif t_abs < title_end + XFADE / 2 + 0.001:
            # crossfade title → scene 0
            tt = (t_abs - (title_end - XFADE)) / XFADE
            img = xfade(render_title(1.0, t_abs), render_scene(SCENES[0], (t_abs - title_end) + XFADE / 2), tt)
        else:
            # which feature scene?
            k = int((t_abs - title_end + XFADE / 2) / DUR_SCENE)
            k = min(k, len(SCENES) - 1)
            local_in = t_abs - (title_end + k * DUR_SCENE - XFADE / 2)
            if local_in < XFADE and k > 0:
                tt = local_in / XFADE
                img = xfade(render_scene(SCENES[k - 1], DUR_SCENE - XFADE + local_in),
                            render_scene(SCENES[k], local_in), tt)
            else:
                img = render_scene(SCENES[k], min(DUR_SCENE, local_in))
            # end crossfade
            end_start = title_end + len(SCENES) * DUR_SCENE - XFADE / 2
            if t_abs >= end_start:
                tt = (t_abs - end_start) / (END_DUR - XFADE + XFADE)
                img = xfade(render_scene(SCENES[-1], DUR_SCENE), render_end(min(1.0, (t_abs - end_start) / END_DUR), t_abs),
                            min(1.0, (t_abs - end_start) / XFADE))
        img.save(f"{FRAMES_DIR}/f{n:05d}.png")
        if n % 96 == 0: print(f"frame {n}/{n_frames}")
    print("frames:", n_frames, "· duration:", TOTAL, "s")

    audio = ('-f lavfi -i "sine=frequency=55:duration=%d:sample_rate=44100" '
             '-f lavfi -i "sine=frequency=82.5:duration=%d:sample_rate=44100" '
             '-filter_complex "[1:a]volume=0.10[a];[2:a]volume=0.05[b];[a][b]amix=2,'
             'afade=t=in:d=2.5,afade=t=out:st=%s:d=2.5[out]" -map 0:v -map "[out]" '
             '-c:a aac -b:a 96k -shortest' % (int(TOTAL), int(TOTAL), int(TOTAL) - 3))
    cmd = (f"ffmpeg -y -framerate {FPS} -i {FRAMES_DIR}/f%05d.png {audio} "
           f"-c:v libx264 -preset slow -crf 24 -pix_fmt yuv420p -movflags +faststart "
           f"-vf scale=1280:720 \"{OUT}\"")
    os.system(cmd)
    print("OUT", OUT, "·", round(os.path.getsize(OUT) / 1e6, 1) if os.path.exists(OUT) else 0, "MB")

if __name__ == "__main__":
    main()
