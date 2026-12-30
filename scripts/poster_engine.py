#!/usr/bin/env python3
"""Procedural vintage travel-poster renderer for WishYouWere (no text spoilers).

Supports all 38 scene keys, 22 color palettes, and 7 lighting moods.
Renders supersampled at 1200x1500 and downsamples with Lanczos to 800x1000
(card) and 280x350 (thumb) WebP assets.
"""
import hashlib
import math
import random
import numpy as np
from PIL import Image, ImageDraw, ImageFilter

W, H = 1200, 1500
MARGIN = 40
IX0, IY0, IX1, IY1 = MARGIN, MARGIN, W - MARGIN, H - MARGIN
IW, IH = IX1 - IX0, IY1 - IY0

# 22 curated vintage poster ink palettes:
# (sky_top, sky_mid, sky_bot, far, mid, near, accent, paper)
PALETTES = {
    "alpine_sun":      ("#1D4E89", "#5C95C9", "#F3E3B8", "#6B8FA8", "#3B6B62", "#1F3B36", "#E88D48", "#F7F1E3"),
    "arctic_blue":     ("#0D253F", "#386890", "#CBE4EE", "#8EB8D1", "#4C7D9B", "#1A364B", "#E8F4F8", "#F3F7F9"),
    "autumn_momiji":   ("#304A6E", "#8EA4BA", "#F2C59B", "#7A6A7A", "#B54A32", "#471F1D", "#E88B38", "#F7EFE1"),
    "cobalt_aegean":   ("#103783", "#2A72C6", "#CBE6F8", "#6F9BC9", "#1E5B94", "#123254", "#F4EFE6", "#F8F5EE"),
    "copper_canyon":   ("#38233C", "#A44A3F", "#F2C185", "#9B503E", "#6E3026", "#391916", "#F6D58E", "#F7ECE0"),
    "coral_sunset":    ("#2C2C54", "#C45B65", "#F8C48B", "#704264", "#4B2E4C", "#24192C", "#FFD29D", "#F9F0E6"),
    "emerald_mist":    ("#1B4332", "#40916C", "#D8EFE0", "#52796F", "#2D6A4F", "#153226", "#F0E6C8", "#F3F5EE"),
    "golden_city":     ("#1C2D4F", "#7D5A68", "#F4C27A", "#684C5A", "#3D314A", "#1E1929", "#FFE1A0", "#F8EFE0"),
    "lavender_dawn":   ("#3B3355", "#907AD6", "#F6D2C5", "#7B6B9B", "#524675", "#29233D", "#FFE5B4", "#F7F1F0"),
    "mediterranean":   ("#175676", "#4BA3C3", "#F4E8C1", "#5E96A8", "#2B6D7A", "#1A3E4A", "#E57A44", "#F8F3E6"),
    "nordic_aurora":   ("#091529", "#14304A", "#2E6A6F", "#224B5B", "#142F3D", "#0A1A26", "#64F5B8", "#EFF3F4"),
    "nordic_slate":    ("#263547", "#536B82", "#C7D3DC", "#63788C", "#3A4D60", "#1E2A36", "#E5B173", "#F2F4F5"),
    "pastel_lisbon":   ("#4A7FB5", "#93BDD9", "#FBE4C8", "#D9A69F", "#C46D5E", "#3B4A61", "#F2C14E", "#FBF4E8"),
    "rose_petra":      ("#3C2234", "#9E5163", "#F4C2A6", "#B36862", "#7C3939", "#3B1B1D", "#F9D8A7", "#F8EDE6"),
    "sahara_amber":    ("#593221", "#C47D44", "#F7DDA4", "#BA7A3B", "#8D4E23", "#4A2511", "#FFE49C", "#F9F0DF"),
    "sakura_spring":   ("#4C6A92", "#A9BCD0", "#F7D9DC", "#C89FA8", "#7E5D6D", "#332836", "#F7B2C4", "#FBF2F3"),
    "sunset_bay":      ("#232952", "#AE4D5D", "#F7B267", "#613F5C", "#362C4A", "#1A1B33", "#FFD782", "#F9EEE4"),
    "teal_fjord":      ("#113E4E", "#2D7D8C", "#CBE8E6", "#447C88", "#1F5666", "#102E38", "#F2C57C", "#F1F5F4"),
    "terracotta_dusk": ("#38283A", "#A14B3F", "#F4BA87", "#A45D44", "#703628", "#351B18", "#F4CF7B", "#F8ECE2"),
    "tropical_jade":   ("#0C5963", "#2BA19E", "#D9F2DC", "#3A867C", "#1B5E5A", "#0C3334", "#F6C26B", "#F2F6EF"),
    "vintage_sepia":   ("#43352D", "#8B6F5C", "#EED9B7", "#8B725B", "#5D4838", "#30231B", "#E2AE67", "#F5ECDC"),
    "winter_snow":     ("#294162", "#6C8FB4", "#E6EFF7", "#A6BDD4", "#5F7D9B", "#263A52", "#F4B97A", "#F6F8FB"),
}


def hex_rgb(h):
    h = h.lstrip('#')
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def lerp_rgb(c1, c2, t):
    t = max(0.0, min(1.0, t))
    return tuple(int(round(c1[i] + (c2[i] - c1[i]) * t)) for i in range(3))


def mix_hex(h1, h2, t):
    return lerp_rgb(hex_rgb(h1), hex_rgb(h2), t)


def make_gradient(w, h, stops):
    """Vertical gradient from list of (pos, rgb) stops."""
    arr = np.zeros((h, w, 3), dtype=np.uint8)
    ys = np.linspace(0.0, 1.0, h)
    for i in range(len(stops) - 1):
        p0, c0 = stops[i]
        p1, c1 = stops[i + 1]
        mask = (ys >= p0) & (ys <= p1) if i < len(stops) - 2 else (ys >= p0)
        if not np.any(mask):
            continue
        t = (ys[mask] - p0) / max(1e-6, p1 - p0)
        for ch in range(3):
            arr[mask, :, ch] = np.clip(c0[ch] + (c1[ch] - c0[ch]) * t, 0, 255).astype(np.uint8)[:, None]
    return Image.fromarray(arr, mode="RGB")


def ridge_points(rng, x0, x1, base_y, amp, n=28, rough=0.55, peaks=None):
    pts = []
    for i in range(n + 1):
        u = i / n
        x = x0 + (x1 - x0) * u
        y = base_y + math.sin(u * math.pi * (1.8 + rng.random() * 0.4)) * (-amp * 0.35)
        y += rng.uniform(-amp * rough * 0.45, amp * rough * 0.45)
        if peaks:
            for pu, ph, pw in peaks:
                y -= ph * math.exp(-((u - pu) / pw) ** 2)
        pts.append((x, y))
    return pts


def draw_poly(draw, pts, fill, outline=None):
    draw.polygon([(int(x), int(y)) for x, y in pts], fill=fill, outline=outline)


def draw_clouds(draw, rng, y_min, y_max, color, count=4):
    for _ in range(count):
        cx = rng.uniform(IX0 + 60, IX1 - 60)
        cy = rng.uniform(y_min, y_max)
        cw = rng.uniform(140, 310)
        ch = rng.uniform(22, 48)
        # Flat-bottom mid-century vintage cloud
        ellipses = [(cx - cw * 0.25, cy - ch * 0.35, cw * 0.42, ch * 0.8),
                    (cx + cw * 0.05, cy - ch * 0.55, cw * 0.52, ch * 1.15),
                    (cx + cw * 0.28, cy - ch * 0.22, cw * 0.35, ch * 0.72)]
        for ex, ey, ew, eh in ellipses:
            draw.ellipse([ex - ew / 2, ey - eh / 2, ex + ew / 2, ey + eh / 2], fill=color)
        draw.rectangle([cx - cw * 0.45, cy - ch * 0.08, cx + cw * 0.45, cy + ch * 0.16], fill=color)


def draw_birds(draw, rng, cx, cy, color, count=5):
    for i in range(count):
        bx = cx + rng.uniform(-110, 110)
        by = cy + rng.uniform(-50, 50)
        span = rng.uniform(12, 24)
        draw.arc([bx - span, by - span * 0.5, bx, by + span * 0.4], 200, 350, fill=color, width=3)
        draw.arc([bx, by - span * 0.5, bx + span, by + span * 0.4], 190, 340, fill=color, width=3)


def draw_pine_tree(draw, x, y, h, color):
    w = h * 0.36
    draw.rectangle([x - max(2, h * 0.04), y - h * 0.16, x + max(2, h * 0.04), y], fill=color)
    for tier in range(3):
        ty_bot = y - h * (0.14 + tier * 0.24)
        ty_top = ty_bot - h * (0.42 - tier * 0.04)
        tw = w * (1.0 - tier * 0.22)
        draw_poly(draw, [(x - tw, ty_bot), (x, ty_top), (x + tw, ty_bot)], color)


def draw_palm(draw, x, y, h, curve, color):
    pts_trunk = []
    steps = 14
    for i in range(steps + 1):
        t = i / steps
        px = x + curve * (t ** 1.65)
        py = y - h * t
        pts_trunk.append((px, py))
    for i in range(steps):
        t = i / steps
        w = (1.0 - 0.62 * t) * 20 + 7
        x0, y0 = pts_trunk[i]
        x1, y1 = pts_trunk[i + 1]
        draw_poly(draw, [(x0 - w / 2, y0), (x0 + w / 2, y0), (x1 + w * 0.44, y1), (x1 - w * 0.44, y1)], color)
    tx, ty = pts_trunk[-1]
    # Graceful parabolic arched palm fronds (smooth upper & lower edges)
    fronds = [
        (-1.05, 0.30, 0.42), (-0.88, 0.72, 0.38), (-0.52, 0.92, 0.32),
        (0.18, 0.96, 0.30), (0.68, 0.80, 0.36), (0.98, 0.42, 0.40),
        (1.06, -0.05, 0.38), (-1.02, -0.10, 0.36),
    ]
    for dx_f, lift, droop in fronds:
        flen = h * 0.40
        upper, lower = [], []
        for k in range(13):
            u = k / 12.0
            cx = tx + dx_f * flen * u
            cy = ty - lift * flen * u * (1.0 - 0.55 * u) + droop * flen * (u ** 2.1)
            thick = (math.sin(u * math.pi) ** 0.7) * (h * 0.042)
            nx = 0.0
            ny = 1.0
            upper.append((cx, cy - thick * 0.45))
            lower.append((cx, cy + thick * 0.95))
        draw_poly(draw, upper + list(reversed(lower)), color)


def draw_water(draw, rng, y_top, y_bot, c_top, c_bot, sun_x, ripple_col):
    h = int(y_bot - y_top)
    if h <= 0:
        return
    for row in range(0, h, 4):
        t = row / max(1, h)
        col = lerp_rgb(c_top, c_bot, t)
        draw.rectangle([IX0, y_top + row, IX1, min(y_bot, y_top + row + 4)], fill=col)
    # Vintage horizontal sun-path shimmer lines
    for i in range(22):
        t = (i / 22.0) ** 1.3
        ry = y_top + 10 + t * (h - 24)
        rw = 26 + t * 150 + rng.uniform(-16, 22)
        rx = sun_x + rng.uniform(-20, 20)
        draw.rectangle([max(IX0, rx - rw), ry, min(IX1, rx + rw), ry + 3 + t * 4], fill=ripple_col)
    # Subtle side wave streaks
    for _ in range(18):
        ry = rng.uniform(y_top + 18, y_bot - 14)
        rx = rng.uniform(IX0 + 30, IX1 - 120)
        rw = rng.uniform(35, 110)
        draw.rectangle([rx, ry, rx + rw, ry + 3], fill=lerp_rgb(c_top, ripple_col, 0.35))


def draw_sailboat(draw, x, y, scale, sail_col, hull_col):
    s = scale
    # Hull
    draw_poly(draw, [(x - 36 * s, y), (x + 42 * s, y), (x + 28 * s, y + 16 * s), (x - 24 * s, y + 16 * s)], hull_col)
    # Main sail
    draw_poly(draw, [(x - 4 * s, y - 4 * s), (x - 4 * s, y - 92 * s), (x + 34 * s, y - 8 * s)], sail_col)
    # Jib
    draw_poly(draw, [(x - 8 * s, y - 6 * s), (x - 8 * s, y - 72 * s), (x - 34 * s, y - 8 * s)], lerp_rgb(sail_col, hull_col, 0.14))


def draw_balloon(draw, cx, cy, r, c1, c2, c_basket):
    # Envelope
    draw.ellipse([cx - r, cy - r * 1.15, cx + r, cy + r * 0.85], fill=c1)
    draw.pieslice([cx - r * 0.72, cy - r * 1.15, cx + r * 0.72, cy + r * 0.85], 0, 360, fill=c2)
    draw.ellipse([cx - r * 0.35, cy - r * 1.15, cx + r * 0.35, cy + r * 0.85], fill=c1)
    # Taper bottom
    draw_poly(draw, [(cx - r * 0.45, cy + r * 0.6), (cx + r * 0.45, cy + r * 0.6),
                     (cx + r * 0.18, cy + r * 1.05), (cx - r * 0.18, cy + r * 1.05)], c2)
    # Ropes & basket
    by = cy + r * 1.24
    draw.line([(cx - r * 0.14, cy + r * 1.05), (cx - r * 0.11, by)], fill=c_basket, width=2)
    draw.line([(cx + r * 0.14, cy + r * 1.05), (cx + r * 0.11, by)], fill=c_basket, width=2)
    draw.rectangle([cx - r * 0.14, by, cx + r * 0.14, by + r * 0.22], fill=c_basket)


def draw_atmosphere(img, draw, rng, mood, pal, sun_x, sun_y, horizon_y):
    sky_top, sky_mid, sky_bot, far, mid, near, accent, paper = pal
    # Subtle stars in twilight/aurora/dawn
    if mood in ("twilight", "aurora"):
        for _ in range(75):
            sx = rng.uniform(IX0 + 20, IX1 - 20)
            sy = rng.uniform(IY0 + 20, horizon_y - 40)
            sr = rng.choice([1.5, 2.0, 2.8])
            col = lerp_rgb(hex_rgb(sky_top), (255, 250, 232), rng.uniform(0.55, 0.95))
            draw.ellipse([sx - sr, sy - sr, sx + sr, sy + sr], fill=col)
    if mood == "aurora":
        # Flowing northern lights ribbons
        overlay = Image.new("RGBA", img.size, (0, 0, 0, 0))
        od = ImageDraw.Draw(overlay)
        for band in range(3):
            y0 = IY0 + 130 + band * 105
            phase = rng.uniform(0, 6.28)
            col = (90, 245, 185, 78 - band * 15) if band % 2 == 0 else (120, 200, 255, 60)
            for i in range(44):
                u = i / 43.0
                x = IX0 + u * IW
                y = y0 + math.sin(u * 4.5 + phase) * 58 + math.cos(u * 9.0 + band) * 18
                h_curtain = 95 + math.sin(u * 7.0 + phase) * 35
                od.rectangle([x, y - h_curtain, x + IW / 40.0 + 4, y + 18], fill=col)
        overlay = overlay.filter(ImageFilter.GaussianBlur(radius=18))
        img.paste(Image.alpha_composite(img.convert("RGBA"), overlay).convert("RGB"))
        draw = ImageDraw.Draw(img)

    # Sun / moon disk + concentric halo rays
    sun_r = 112 if mood in ("sunset", "golden", "dawn") else (76 if mood == "day" else 62)
    halo = Image.new("RGBA", img.size, (0, 0, 0, 0))
    hd = ImageDraw.Draw(halo)
    sc = hex_rgb(accent)
    for k, alpha in [(2.5, 26), (1.85, 42), (1.35, 68)]:
        rr = sun_r * k
        hd.ellipse([sun_x - rr, sun_y - rr, sun_x + rr, sun_y + rr], fill=(sc[0], sc[1], sc[2], alpha))
    img.paste(Image.alpha_composite(img.convert("RGBA"), halo).convert("RGB"))
    draw = ImageDraw.Draw(img)

    if mood == "twilight":
        # True alpha-cutout crescent moon so the sky gradient shows cleanly inside
        moon_layer = Image.new("RGBA", img.size, (0, 0, 0, 0))
        md = ImageDraw.Draw(moon_layer)
        md.ellipse([sun_x - sun_r, sun_y - sun_r, sun_x + sun_r, sun_y + sun_r], fill=(sc[0], sc[1], sc[2], 255))
        md.ellipse([sun_x - sun_r * 0.52, sun_y - sun_r * 1.08, sun_x + sun_r * 1.28, sun_y + sun_r * 0.72], fill=(0, 0, 0, 0))
        img.paste(Image.alpha_composite(img.convert("RGBA"), moon_layer).convert("RGB"))
        draw = ImageDraw.Draw(img)
    elif mood != "aurora":
        draw.ellipse([sun_x - sun_r, sun_y - sun_r, sun_x + sun_r, sun_y + sun_r], fill=sc)

    # Subtle art-deco diagonal sunbeams for golden/sunset/dawn
    if mood in ("golden", "sunset", "dawn"):
        rays = Image.new("RGBA", img.size, (0, 0, 0, 0))
        rd = ImageDraw.Draw(rays)
        for i in range(9):
            a0 = math.radians(-165 + i * 19)
            a1 = a0 + math.radians(6.5)
            L = 900
            p0 = (sun_x, sun_y)
            p1 = (sun_x + math.cos(a0) * L, sun_y + math.sin(a0) * L)
            p2 = (sun_x + math.cos(a1) * L, sun_y + math.sin(a1) * L)
            rd.polygon([p0, p1, p2], fill=(sc[0], sc[1], sc[2], 18))
        img.paste(Image.alpha_composite(img.convert("RGBA"), rays).convert("RGB"))
        draw = ImageDraw.Draw(img)

    return draw


def draw_mist_bands(img, y_start, y_end, color_hex, alpha_max=72):
    overlay = Image.new("RGBA", img.size, (0, 0, 0, 0))
    od = ImageDraw.Draw(overlay)
    c = hex_rgb(color_hex)
    for i in range(5):
        y = y_start + (y_end - y_start) * (i / 4.5)
        h = 34 + i * 12
        od.rectangle([IX0, y, IX1, y + h], fill=(c[0], c[1], c[2], int(alpha_max * (0.45 + 0.14 * i))))
    overlay = overlay.filter(ImageFilter.GaussianBlur(radius=22))
    img.paste(Image.alpha_composite(img.convert("RGBA"), overlay).convert("RGB"))


# ---------------------------------------------------------------------------
# Dedicated scene silhouette painters (all 38 scenes)
# ---------------------------------------------------------------------------
def paint_scene(img, draw, rng, scene, pal, mood, sun_x, sun_y):
    sky_top, sky_mid, sky_bot, far_h, mid_h, near_h, acc_h, paper_h = pal
    far = hex_rgb(far_h)
    mid = hex_rgb(mid_h)
    near = hex_rgb(near_h)
    acc = hex_rgb(acc_h)
    sky_b = hex_rgb(sky_bot)
    paper = hex_rgb(paper_h)
    lit = lerp_rgb(far, acc, 0.38)
    deep = lerp_rgb(near, (12, 16, 22), 0.25)

    def water_base(wy):
        draw_water(draw, rng, wy, IY1, lerp_rgb(hex_rgb(sky_mid), mid, 0.42), lerp_rgb(near, far, 0.22), sun_x, lerp_rgb(acc, paper, 0.35))

    if scene == "eiffel_tower":
        # Distant Parisian skyline + Haussmann mansard roofs
        draw_clouds(draw, rng, IY0 + 140, 420, lerp_rgb(sky_b, paper, 0.35), 3)
        draw_poly(draw, [(IX0, 1080), (IX0, 960), (IX1, 960), (IX1, 1080)], far)
        for bx in range(IX0, IX1, 72):
            bh = rng.randint(120, 210)
            draw.rectangle([bx, 1060 - bh, bx + 68, 1090], fill=far)
            draw_poly(draw, [(bx - 2, 1060 - bh), (bx + 12, 1030 - bh), (bx + 56, 1030 - bh), (bx + 70, 1060 - bh)], lerp_rgb(far, mid, 0.35))
        # Iconic wrought-iron Eiffel Tower silhouette
        cx = W // 2
        ty, by = 225, 1175
        # Spire & observation decks
        draw_poly(draw, [(cx - 5, ty - 75), (cx + 5, ty - 75), (cx + 12, ty + 45), (cx - 12, ty + 45)], near)
        draw.rectangle([cx - 26, ty + 45, cx + 26, ty + 82], fill=near)
        # Main sweeping curves
        left_outer = [(cx - 18, ty + 80), (cx - 32, 460), (cx - 58, 690), (cx - 108, 900), (cx - 220, by)]
        right_outer = [(cx + 220, by), (cx + 108, 900), (cx + 58, 690), (cx + 32, 460), (cx + 18, ty + 80)]
        draw_poly(draw, left_outer + right_outer, near)
        # Cutout arch & upper truss cutouts
        draw.pieslice([cx - 128, by - 175, cx + 128, by + 135], 180, 360, fill=lerp_rgb(sky_b, far, 0.35))
        draw_poly(draw, [(cx - 64, 880), (cx - 34, 710), (cx + 34, 710), (cx + 64, 880)], sky_b)
        draw_poly(draw, [(cx - 22, 650), (cx - 12, 490), (cx + 12, 490), (cx + 22, 650)], sky_b)
        # Horizontal observation decks
        draw.rectangle([cx - 135, 880, cx + 135, 910], fill=deep)
        draw.rectangle([cx - 72, 665, cx + 72, 692], fill=deep)
        # Champ de Mars promenade & trees
        draw.rectangle([IX0, by - 10, IX1, IY1], fill=mid)
        draw_poly(draw, [(cx - 75, by), (cx + 75, by), (cx + 300, IY1), (cx - 300, IY1)], lerp_rgb(acc, far, 0.35))
        for tx in [115, 220, 330, 870, 980, 1085]:
            draw.ellipse([tx - 62, 1085, tx + 62, 1215], fill=near)
            draw.rectangle([tx - 9, 1200, tx + 9, 1340], fill=deep)

    elif scene == "iceberg_glacier":
        draw_clouds(draw, rng, IY0 + 160, 440, lerp_rgb(sky_b, paper, 0.5), 3)
        # Distant glacier peaks
        pts = ridge_points(rng, IX0, IX1, 760, 190, 24, peaks=[(0.22, 230, 0.14), (0.68, 280, 0.18)])
        draw_poly(draw, [(IX0, 980)] + pts + [(IX1, 980)], far)
        # Ice wall cliffs left & right
        draw_poly(draw, [(IX0, 960), (IX0, 620), (310, 650), (380, 960)], lerp_rgb(paper, far, 0.32))
        draw_poly(draw, [(IX0, 960), (220, 640), (310, 650), (380, 960)], mid)
        water_base(920)
        # Hero sculpted tabular iceberg
        bx = W * 0.56 + rng.uniform(-70, 50)
        ice_l = [(bx - 210, 1020), (bx - 165, 760), (bx - 40, 690), (bx + 25, 1020)]
        ice_r = [(bx - 40, 690), (bx + 115, 725), (bx + 215, 860), (bx + 235, 1020), (bx + 25, 1020)]
        draw_poly(draw, ice_l, lerp_rgb(paper, acc, 0.25))
        draw_poly(draw, ice_r, lerp_rgb(mid, far, 0.45))
        # Reflections
        draw_poly(draw, [(bx - 190, 1030), (bx + 215, 1030), (bx + 170, 1210), (bx - 135, 1180)], lerp_rgb(near, far, 0.45))
        # Foreground floating ice floes
        draw_poly(draw, [(IX0 + 30, 1265), (340, 1235), (420, 1285), (160, 1345)], lerp_rgb(paper, far, 0.2))
        draw_poly(draw, [(790, 1320), (1120, 1290), (1150, 1365), (840, 1380)], lerp_rgb(paper, mid, 0.25))

    elif scene == "castle_fortress":
        draw_clouds(draw, rng, IY0 + 130, 400, lerp_rgb(sky_b, paper, 0.35), 3)
        # Distant ridge
        pts = ridge_points(rng, IX0, IX1, 790, 140, 22, peaks=[(0.15, 120, 0.2), (0.85, 160, 0.2)])
        draw_poly(draw, [(IX0, 1080)] + pts + [(IX1, 1080)], far)
        # Craggy rocky crag beneath castle
        cx = W * 0.50 + rng.uniform(-50, 50)
        draw_poly(draw, [(IX0, 1460), (IX0, 1080), (260, 950), (350, 820), (830, 820), (960, 990), (IX1, 1140), (IX1, 1460)], near)
        draw_poly(draw, [(350, 820), (590, 820), (550, 1140), (210, 1190), (260, 950)], mid)
        # Main castle keep, curtain wall, and conical spires
        c_wall = lerp_rgb(paper, mid, 0.35)
        c_shd = lerp_rgb(mid, near, 0.45)
        # Curtain wall
        draw.rectangle([cx - 210, 725, cx + 210, 840], fill=c_wall)
        draw.rectangle([cx + 40, 725, cx + 210, 840], fill=c_shd)
        # Battlements
        for bx in range(int(cx - 210), int(cx + 210), 28):
            draw.rectangle([bx, 708, bx + 16, 728], fill=c_wall)
        # Towers
        for dx, tw, th, rh in [(-185, 68, 220, 110), (-68, 86, 305, 140), (64, 72, 240, 105), (168, 58, 195, 95)]:
            tx = cx + dx
            draw.rectangle([tx - tw / 2, 835 - th, tx + tw / 2, 835], fill=c_wall)
            draw.rectangle([tx, 835 - th, tx + tw / 2, 835], fill=c_shd)
            draw_poly(draw, [(tx - tw / 2 - 12, 835 - th), (tx, 835 - th - rh), (tx + tw / 2 + 12, 835 - th)], deep)
            # Lit window slits
            for wy in range(int(860 - th), 810, 52):
                draw.rectangle([tx - 6, wy, tx + 6, wy + 18], fill=acc)
        # Pine forest foreground flanks
        for tx in [95, 155, 225, 975, 1045, 1110]:
            draw_pine_tree(draw, tx, 1440, rng.randint(170, 260), deep)

    elif scene == "modern_skyline":
        water_base(1060)
        # Distant horizon towers
        for i in range(18):
            tx = IX0 + i * 65 + rng.randint(-10, 10)
            tw = rng.randint(44, 76)
            th = rng.randint(170, 420)
            draw.rectangle([tx, 1060 - th, tx + tw, 1060], fill=far)
        # Hero glass skyscrapers with angled crowns & spires
        towers = [
            (180, 108, 490, "flat"), (310, 96, 610, "slant"), (455, 118, 720, "spire"),
            (615, 134, 650, "stepped"), (775, 104, 560, "flat"), (915, 112, 470, "slant"),
        ]
        for tx, tw, th, style in towers:
            top = 1060 - th
            draw.rectangle([tx, top, tx + tw, 1060], fill=mid)
            draw.rectangle([tx + int(tw * 0.52), top, tx + tw, 1060], fill=near)
            if style == "spire":
                draw.rectangle([tx + tw * 0.46, top - 145, tx + tw * 0.54, top], fill=near)
                draw_poly(draw, [(tx + tw * 0.2, top), (tx + tw * 0.5, top - 62), (tx + tw * 0.8, top)], mid)
            elif style == "slant":
                draw_poly(draw, [(tx, top), (tx + tw, top - 58), (tx + tw, top)], mid)
            elif style == "stepped":
                draw.rectangle([tx + 18, top - 60, tx + tw - 18, top], fill=mid)
                draw.rectangle([tx + 38, top - 110, tx + tw - 38, top - 60], fill=near)
            # Glowing window grid
            for wy in range(top + 24, 1040, 26):
                for wx in range(tx + 12, tx + tw - 14, 20):
                    if rng.random() < (0.55 if mood == "twilight" else 0.25):
                        draw.rectangle([wx, wy, wx + 10, wy + 13], fill=acc)
        # Shimmer reflections in harbor
        for tx, tw, th, _ in towers:
            rh = int(th * 0.32)
            for ry in range(1070, min(IY1 - 20, 1070 + rh), 10):
                draw.rectangle([tx + 6, ry, tx + tw - 6, ry + 5], fill=lerp_rgb(near, acc, 0.28))

    elif scene == "grand_domes_minarets":
        draw_clouds(draw, rng, IY0 + 130, 390, lerp_rgb(sky_b, paper, 0.38), 3)
        # Horizon terrace
        draw.rectangle([IX0, 1020, IX1, IY1], fill=near)
        cx = W // 2
        wall_c = lerp_rgb(paper, far, 0.22)
        dome_c = lerp_rgb(mid, far, 0.32)
        # Minarets / flanking spires
        for dx, mh in [(-370, 560), (-260, 470), (260, 470), (370, 560)]:
            mx = cx + dx
            draw.rectangle([mx - 18, 1020 - mh, mx + 18, 1020], fill=wall_c)
            draw.rectangle([mx, 1020 - mh, mx + 18, 1020], fill=lerp_rgb(wall_c, mid, 0.38))
            draw.rectangle([mx - 26, 1020 - mh + 70, mx + 26, 1020 - mh + 86], fill=mid)
            draw_poly(draw, [(mx - 20, 1020 - mh), (mx, 1020 - mh - 95), (mx + 20, 1020 - mh)], deep)
            draw.line([(mx, 1020 - mh - 95), (mx, 1020 - mh - 122)], fill=acc, width=4)
        # Side half-domes seamlessly seated behind central dome
        for dx in [-195, 195]:
            draw.pieslice([cx + dx - 108, 652, cx + dx + 108, 868], 180, 360, fill=dome_c)
        # Central hero dome with smooth vertical shade split & centered finial
        draw.pieslice([cx - 195, 498, cx + 195, 888], 180, 360, fill=mid)
        draw.pieslice([cx - 195, 498, cx + 195, 888], 180, 270, fill=dome_c)
        draw.rectangle([cx - 195, 690, cx + 195, 765], fill=wall_c)
        draw.rectangle([cx + 40, 690, cx + 195, 765], fill=lerp_rgb(wall_c, mid, 0.25))
        draw.rectangle([cx - 14, 480, cx + 14, 504], fill=acc)
        draw.line([(cx, 385), (cx, 482)], fill=acc, width=6)
        draw.ellipse([cx - 12, 438, cx + 12, 464], fill=acc)
        draw.ellipse([cx - 8, 408, cx + 8, 426], fill=acc)
        # Lower drum & grand arches
        draw.rectangle([cx - 295, 760, cx + 295, 1030], fill=wall_c)
        draw.rectangle([cx + 45, 760, cx + 295, 1030], fill=lerp_rgb(wall_c, mid, 0.25))
        for ax in range(cx - 240, cx + 260, 96):
            draw.pieslice([ax - 30, 845, ax + 30, 915], 180, 360, fill=near)
            draw.rectangle([ax - 30, 880, ax + 30, 1030], fill=near)
        # Reflecting pool / plaza foreground
        draw_water(draw, rng, 1060, IY1, mid, deep, cx, lerp_rgb(acc, paper, 0.4))

    elif scene == "monument_arch":
        draw_clouds(draw, rng, IY0 + 140, 380, lerp_rgb(sky_b, paper, 0.4), 3)
        draw_poly(draw, [(IX0, 1080)] + ridge_points(rng, IX0, IX1, 960, 75, 18) + [(IX1, 1080)], far)
        cx = W // 2
        stone = lerp_rgb(paper, far, 0.28)
        stone_s = lerp_rgb(mid, far, 0.3)
        # Stepped pedestal base & monumental triumphal arch
        draw.rectangle([cx - 310, 1020, cx + 310, 1090], fill=mid)
        draw.rectangle([cx - 275, 505, cx + 275, 1025], fill=stone)
        draw.rectangle([cx + 40, 505, cx + 275, 1025], fill=stone_s)
        # Cornice frieze
        draw.rectangle([cx - 300, 465, cx + 300, 520], fill=mid)
        draw.rectangle([cx - 260, 415, cx + 260, 470], fill=stone)
        draw.rectangle([cx - 295, 395, cx + 295, 422], fill=deep)
        # Arch vault cutout showing warm sky
        draw.pieslice([cx - 115, 650, cx + 115, 895], 180, 360, fill=sky_b)
        draw.rectangle([cx - 115, 770, cx + 115, 1025], fill=sky_b)
        # Fluted pilasters & side medallions
        for px in [cx - 220, cx - 150, cx + 150, cx + 220]:
            draw.rectangle([px - 10, 530, px + 10, 1015], fill=mid)
        for mx in [cx - 190, cx + 190]:
            draw.ellipse([mx - 32, 600, mx + 32, 664], fill=acc)
        # Perspective avenue foreground
        draw.rectangle([IX0, 1085, IX1, IY1], fill=near)
        draw_poly(draw, [(cx - 115, 1085), (cx + 115, 1085), (cx + 420, IY1), (cx - 420, IY1)], lerp_rgb(far, acc, 0.35))
        draw_poly(draw, [(cx - 8, 1085), (cx + 8, 1085), (cx + 28, IY1), (cx - 28, IY1)], paper)

    elif scene == "mountain_village":
        draw_clouds(draw, rng, IY0 + 140, 400, lerp_rgb(sky_b, paper, 0.4), 3)
        # Towering layered mountain backdrop
        p1 = ridge_points(rng, IX0, IX1, 610, 175, 24, peaks=[(0.25, 230, 0.16), (0.76, 260, 0.18)])
        draw_poly(draw, [(IX0, 1050)] + p1 + [(IX1, 1050)], far)
        p2 = ridge_points(rng, IX0, IX1, 790, 120, 22, peaks=[(0.5, 130, 0.25)])
        draw_poly(draw, [(IX0, 1180)] + p2 + [(IX1, 1180)], mid)
        # Tiered hillside village houses
        roof_c = deep
        for row, ry in enumerate([870, 975, 1080, 1190]):
            n_houses = 7 + row
            for i in range(n_houses):
                hx = IX0 + 40 + i * (IW - 80) / n_houses + rng.randint(-12, 12)
                hw = rng.randint(58, 92)
                hh = rng.randint(58, 86)
                wall = lerp_rgb(paper, acc if i % 3 == 0 else far, 0.22)
                draw.rectangle([hx, ry - hh, hx + hw, ry + 18], fill=wall)
                draw_poly(draw, [(hx - 8, ry - hh), (hx + hw / 2, ry - hh - 32), (hx + hw + 8, ry - hh)], roof_c)
                draw.rectangle([hx + hw * 0.35, ry - hh * 0.6, hx + hw * 0.65, ry - hh * 0.25], fill=acc if mood == "twilight" else near)
        # Foreground valley slope & pines
        draw_poly(draw, [(IX0, 1460), (IX0, 1265), (540, 1320), (IX1, 1215), (IX1, 1460)], near)
        for tx in [110, 195, 290, 940, 1020, 1100]:
            draw_pine_tree(draw, tx, 1445, rng.randint(155, 235), deep)

    elif scene == "winter_village":
        draw_clouds(draw, rng, IY0 + 130, 390, lerp_rgb(paper, sky_b, 0.3), 3)
        # Snowy peaks
        p1 = ridge_points(rng, IX0, IX1, 600, 180, 26, peaks=[(0.2, 240, 0.14), (0.62, 290, 0.18)])
        draw_poly(draw, [(IX0, 1050)] + p1 + [(IX1, 1050)], lerp_rgb(paper, far, 0.25))
        draw_poly(draw, [(IX0, 1120)] + ridge_points(rng, IX0, IX1, 820, 110, 20) + [(IX1, 1120)], far)
        # Snowfield foreground
        draw_poly(draw, [(IX0, 1460), (IX0, 990), (620, 960), (IX1, 1030), (IX1, 1460)], paper)
        draw_poly(draw, [(IX0, 1460), (IX0, 1220), (500, 1170), (IX1, 1290), (IX1, 1460)], lerp_rgb(paper, far, 0.28))
        # Cozy lit timber chalets with snow-laden roofs
        for cx, cy, cw, ch in [(285, 1110, 150, 95), (575, 1045, 195, 118), (885, 1125, 155, 92)]:
            draw.rectangle([cx - cw / 2, cy - ch, cx + cw / 2, cy], fill=near)
            draw_poly(draw, [(cx - cw / 2 - 22, cy - ch), (cx, cy - ch - 62), (cx + cw / 2 + 22, cy - ch)], paper)
            # Glowing warm windows
            for wx in [cx - cw * 0.28, cx + cw * 0.1]:
                draw.rectangle([wx, cy - ch * 0.62, wx + 28, cy - ch * 0.25], fill=acc)
        # Frosted pines
        for tx in [115, 180, 425, 765, 1040, 1105]:
            draw_pine_tree(draw, tx, 1345 if tx < 300 or tx > 950 else 1175, rng.randint(155, 250), mid)
        # Falling snowflakes
        for _ in range(95):
            sx, sy = rng.uniform(IX0 + 10, IX1 - 10), rng.uniform(IY0 + 10, IY1 - 10)
            sr = rng.choice([2, 3, 4])
            draw.ellipse([sx - sr, sy - sr, sx + sr, sy + sr], fill=paper)

    elif scene == "european_bridge_river":
        draw_clouds(draw, rng, IY0 + 120, 380, lerp_rgb(sky_b, paper, 0.4), 3)
        # Old-town riverbank spires left & right
        draw.rectangle([IX0, 820, IX1, 960], fill=far)
        for bx in range(IX0 + 15, IX1 - 20, 74):
            bh = rng.randint(105, 195)
            draw.rectangle([bx, 910 - bh, bx + 68, 945], fill=far)
            draw_poly(draw, [(bx - 2, 910 - bh), (bx + 34, 868 - bh), (bx + 70, 910 - bh)], mid)
        # Cathedral spire highlight
        spx = int(W * 0.28)
        draw.rectangle([spx - 26, 560, spx + 26, 910], fill=mid)
        draw_poly(draw, [(spx - 30, 560), (spx, 370), (spx + 30, 560)], deep)
        # River
        water_base(920)
        # Multi-arch stone bridge spanning entire width
        by_top, by_bot = 865, 1080
        draw.rectangle([IX0, by_top, IX1, by_top + 48], fill=lerp_rgb(paper, far, 0.25))
        draw.rectangle([IX0, by_top + 48, IX1, by_bot], fill=mid)
        # Cut out 4 stone arches + piers
        n_arches = 4
        span = IW / n_arches
        for i in range(n_arches):
            ax = IX0 + (i + 0.5) * span
            ar = span * 0.34
            draw.pieslice([ax - ar, by_bot - ar * 1.15, ax + ar, by_bot + ar * 0.85], 180, 360, fill=lerp_rgb(sky_b, far, 0.55))
            # Bridge pier buttress
            px = IX0 + i * span
            if i > 0:
                draw_poly(draw, [(px - 24, by_top + 52), (px + 24, by_top + 52), (px + 32, by_bot + 16), (px - 32, by_bot + 16)], near)
                # Lantern statue silhouette on parapet
                draw.rectangle([px - 6, by_top - 48, px + 6, by_top], fill=deep)
                draw.ellipse([px - 10, by_top - 64, px + 10, by_top - 44], fill=acc)
        # Arch reflections in river
        for i in range(n_arches):
            ax = IX0 + (i + 0.5) * span
            ar = span * 0.34
            draw.pieslice([ax - ar, by_bot - ar * 0.55, ax + ar, by_bot + ar * 1.1], 0, 180, fill=lerp_rgb(near, far, 0.38))

    elif scene == "gable_canal":
        water_base(1060)
        # Iconic stepped-gable canal townhouses across center
        colors = [lerp_rgb(paper, acc, 0.28), lerp_rgb(far, acc, 0.35), lerp_rgb(mid, far, 0.3), lerp_rgb(paper, mid, 0.22)]
        x = IX0 - 10
        idx = 0
        while x < IX1:
            hw = rng.randint(98, 138)
            hh = rng.randint(360, 480)
            y_roof = 1045 - hh
            hc = colors[idx % len(colors)]
            draw.rectangle([x, y_roof, x + hw - 6, 1055], fill=hc)
            # Stepped gable silhouette
            steps = 4
            for st in range(steps):
                inset = st * (hw * 0.1)
                sy0 = y_roof - (st + 1) * 26
                draw.rectangle([x + inset, sy0, x + hw - 6 - inset, y_roof - st * 26], fill=hc)
            # Tall white-trimmed sash windows
            for wy in range(y_roof + 38, 995, 86):
                for wx in [x + 18, x + hw * 0.52]:
                    draw.rectangle([wx - 3, wy - 3, wx + 31, wy + 59], fill=paper)
                    draw.rectangle([wx, wy, wx + 28, wy + 56], fill=acc if (mood == "twilight" and rng.random() < 0.6) else near)
            # Canal water reflection blocks
            draw.rectangle([x + 6, 1075, x + hw - 12, 1295], fill=lerp_rgb(hc, near, 0.52))
            x += hw
            idx += 1
        # Quay wall & arching foreground canal bridge
        draw.rectangle([IX0, 1040, IX1, 1072], fill=deep)
        draw.pieslice([IX0 + 180, 1170, IX1 - 180, 1520], 180, 360, fill=near)
        draw.pieslice([IX0 + 300, 1245, IX1 - 300, 1580], 180, 360, fill=lerp_rgb(far, near, 0.45))

    elif scene == "canal_gondola":
        # Romantic historic canal canyon framing warm water
        water_base(960)
        # Distant stone canal arch bridge solidly seated across water
        draw.rectangle([380, 815, 820, 965], fill=far)
        draw.rectangle([380, 795, 820, 820], fill=mid)
        draw.pieslice([W // 2 - 86, 868, W // 2 + 86, 1062], 180, 360, fill=lerp_rgb(sky_b, acc, 0.35))
        # Flanking Venetian/ancient timber canal facades converging
        draw_poly(draw, [(IX0, 260), (410, 560), (410, 1030), (IX0, 1260)], mid)
        draw_poly(draw, [(IX1, 230), (790, 550), (790, 1030), (IX1, 1280)], near)
        # Warm glowing arched windows & hanging lanterns
        for row_y in [580, 740, 900]:
            draw.rectangle([IX0 + 80, row_y, IX0 + 145, row_y + 92], fill=acc)
            draw.rectangle([IX1 - 145, row_y - 10, IX1 - 80, row_y + 82], fill=acc)
        # String of golden lanterns crossing canal
        for i in range(7):
            u = i / 6.0
            lx = 180 + u * 840
            ly = 610 + math.sin(u * math.pi) * 65
            draw.ellipse([lx - 14, ly - 16, lx + 14, ly + 16], fill=acc)
        # Foreground gondola / wooden sampan silhouette
        gx, gy = W * 0.52, 1210
        draw_poly(draw, [(gx - 280, gy - 35), (gx - 180, gy + 55), (gx + 195, gy + 55), (gx + 310, gy - 65),
                         (gx + 260, gy - 10), (gx + 160, gy + 15), (gx - 155, gy + 15)], deep)
        # Gondolier silhouette
        draw.rectangle([gx - 170, gy - 115, gx - 145, gy + 10], fill=deep)
        draw.ellipse([gx - 172, gy - 142, gx - 142, gy - 112], fill=deep)
        draw.line([(gx - 158, gy - 85), (gx - 35, gy + 95)], fill=deep, width=6)

    elif scene == "harbor_sailboats":
        draw_clouds(draw, rng, IY0 + 130, 380, lerp_rgb(sky_b, paper, 0.4), 3)
        draw_poly(draw, [(IX0, 860)] + ridge_points(rng, IX0, IX1, 790, 95, 22) + [(IX1, 860)], far)
        # Waterfront pastel town strip
        for bx in range(IX0, IX1, 56):
            bh = rng.randint(46, 98)
            draw.rectangle([bx, 860 - bh, bx + 52, 868], fill=lerp_rgb(paper, acc if bx % 2 == 0 else mid, 0.25))
        water_base(865)
        # Clustered harbor sailboats at varied depths
        draw_sailboat(draw, 290, 980, 0.85, paper, mid)
        draw_sailboat(draw, 540, 1085, 1.35, paper, near)
        draw_sailboat(draw, 840, 1015, 1.05, lerp_rgb(paper, acc, 0.25), deep)
        draw_sailboat(draw, 985, 1180, 1.65, paper, deep)
        draw_birds(draw, rng, W * 0.65, 340, deep, 5)

    elif scene == "tropical_lagoon_palm":
        draw_clouds(draw, rng, IY0 + 130, 360, lerp_rgb(paper, sky_b, 0.35), 3)
        # Distant volcanic island silhouette
        draw_poly(draw, [(IX0 + 210, 840), (490, 710), (680, 740), (880, 840)], far)
        water_base(835)
        # Glowing turquoise lagoon reef band
        draw_poly(draw, [(IX0, 980), (420, 940), (860, 1010), (IX1, 960), (IX1, 1140), (IX0, 1160)], lerp_rgb(mid, paper, 0.28))
        # Curved sandy beach cove foreground
        draw_poly(draw, [(IX0, 1460), (IX0, 1175), (420, 1215), (760, 1315), (IX1, 1245), (IX1, 1460)], lerp_rgb(paper, acc, 0.32))
        # Dramatic curved framing palms
        draw_palm(draw, 195, 1410, 780, 175, deep)
        draw_palm(draw, 1030, 1435, 650, -145, near)
        draw_sailboat(draw, 740, 960, 0.72, paper, mid)

    elif scene == "volcano_lake":
        draw_clouds(draw, rng, IY0 + 140, 380, lerp_rgb(sky_b, paper, 0.4), 3)
        # Sweeping symmetric stratovolcano cone
        vx = W * 0.50 + rng.uniform(-60, 60)
        draw_poly(draw, [(IX0 - 40, 960), (vx - 58, 420), (vx + 58, 420), (IX1 + 40, 960)], mid)
        draw_poly(draw, [(vx - 12, 420), (vx + 58, 420), (IX1 + 40, 960), (vx + 40, 960)], near)
        # Snow / caldera rim cap
        draw_poly(draw, [(vx - 58, 420), (vx + 58, 420), (vx + 112, 540), (vx + 42, 505), (vx - 14, 548), (vx - 62, 500), (vx - 108, 545)], lerp_rgb(paper, acc, 0.15))
        # Secondary side peak
        draw_poly(draw, [(IX0, 960), (240, 680), (470, 960)], far)
        # Mirror crater lake
        water_base(950)
        # Inverted volcano reflection
        draw_poly(draw, [(vx - 300, 960), (vx + 300, 960), (vx + 55, 1275), (vx - 55, 1275)], lerp_rgb(near, far, 0.35))
        # Framing pine bank foreground
        draw_poly(draw, [(IX0, 1460), (IX0, 1270), (380, 1340), (IX1, 1255), (IX1, 1460)], deep)
        for tx in [115, 195, 995, 1075]:
            draw_pine_tree(draw, tx, 1445, rng.randint(170, 240), deep)

    elif scene == "coastal_cliff_town":
        draw_clouds(draw, rng, IY0 + 120, 350, lerp_rgb(sky_b, paper, 0.38), 3)
        water_base(945)
        # Dramatic sheer sea cliff plunging to water
        draw_poly(draw, [(IX0, 1230), (IX0, 575), (420, 585), (695, 760), (855, 1060), (IX1, 1140), (IX1, 1460), (IX0, 1460)], near)
        draw_poly(draw, [(IX0, 575), (420, 585), (585, 795), (340, 1120), (IX0, 1160)], mid)
        # Cascading pastel cliffside houses tightly anchored inside cliff boundary
        for row_y, x_end, cnt in [(600, 360, 4), (705, 480, 5), (820, 585, 5)]:
            for i in range(cnt):
                hx = IX0 + 28 + i * (x_end / cnt)
                hw = rng.randint(54, 72)
                hh = rng.randint(48, 70)
                hc = lerp_rgb(paper, acc if i % 2 == 0 else far, 0.35)
                draw.rectangle([hx, row_y - hh, hx + hw, row_y + 28], fill=hc)
                draw_poly(draw, [(hx - 4, row_y - hh), (hx + hw / 2, row_y - hh - 20), (hx + hw + 4, row_y - hh)], deep)
                draw.rectangle([hx + hw * 0.36, row_y - hh * 0.55, hx + hw * 0.62, row_y - hh * 0.22], fill=near)
        # Small sailboat far below on the bay
        draw_sailboat(draw, 910, 1020, 0.85, paper, deep)
        draw_birds(draw, rng, 830, 390, deep, 4)

    elif scene == "coastal_lighthouse":
        draw_clouds(draw, rng, IY0 + 130, 360, lerp_rgb(sky_b, paper, 0.38), 3)
        water_base(855)
        # Rocky headland cliff
        draw_poly(draw, [(IX0, 1460), (IX0, 910), (340, 810), (630, 855), (785, 1095), (560, 1340), (IX0, 1460)], near)
        draw_poly(draw, [(IX0, 910), (340, 810), (495, 865), (275, 1180), (IX0, 1210)], mid)
        # Tall striped lighthouse on headland
        lx, ly = 445, 835
        draw_poly(draw, [(lx - 58, ly), (lx + 58, ly), (lx + 34, ly - 395), (lx - 34, ly - 395)], paper)
        for sy in [ly - 120, ly - 245, ly - 345]:
            draw.rectangle([lx - 48, sy, lx + 48, sy + 52], fill=lerp_rgb(acc, (185, 58, 42), 0.55))
        draw.rectangle([lx - 42, ly - 418, lx + 42, ly - 392], fill=deep)
        draw.rectangle([lx - 26, ly - 462, lx + 26, ly - 418], fill=acc)
        draw_poly(draw, [(lx - 36, ly - 462), (lx, ly - 515), (lx + 36, ly - 462)], deep)
        # Sweeping beacon beam
        beam = Image.new("RGBA", img.size, (0, 0, 0, 0))
        bd = ImageDraw.Draw(beam)
        bc = acc
        bd.polygon([(lx + 24, ly - 440), (IX1, ly - 580), (IX1, ly - 280)], fill=(bc[0], bc[1], bc[2], 62))
        img.paste(Image.alpha_composite(img.convert("RGBA"), beam).convert("RGB"))
        draw = ImageDraw.Draw(img)
        # Sea foam line & distant sailboat
        draw_sailboat(draw, 935, 965, 0.78, paper, mid)

    elif scene == "waterfall_cliff":
        draw_clouds(draw, rng, IY0 + 130, 340, lerp_rgb(sky_b, paper, 0.4), 3)
        # Towering flat-top tepui / sheer canyon cliff
        draw_poly(draw, [(IX0, 1460), (IX0, 440), (430, 420), (540, 480), (740, 430), (IX1, 455), (IX1, 1460)], near)
        draw_poly(draw, [(IX0, 440), (315, 425), (365, 1140), (IX0, 1200)], mid)
        draw_poly(draw, [(790, 440), (IX1, 455), (IX1, 1220), (765, 1120)], mid)
        # Plunging luminous waterfall ribbons
        wx = W * 0.50
        draw_poly(draw, [(wx - 68, 452), (wx + 62, 452), (wx + 115, 1150), (wx - 95, 1150)], lerp_rgb(paper, far, 0.12))
        for dx in [-42, -12, 18, 44]:
            draw.line([(wx + dx, 460), (wx + dx * 1.4, 1145)], fill=far, width=6)
        # Plunge pool & mist plume
        water_base(1135)
        draw_mist_bands(img, 1065, 1210, paper_h, 115)
        draw = ImageDraw.Draw(img)
        # Foreground rainforest boulders
        draw_poly(draw, [(IX0, 1460), (IX0, 1265), (350, 1340), (420, 1460)], deep)
        draw_poly(draw, [(810, 1460), (920, 1330), (IX1, 1250), (IX1, 1460)], deep)

    elif scene == "desert_city_towers":
        draw_clouds(draw, rng, IY0 + 130, 350, lerp_rgb(sky_b, paper, 0.35), 2)
        draw_poly(draw, [(IX0, 960)] + ridge_points(rng, IX0, IX1, 860, 120, 18) + [(IX1, 960)], far)
        # Towering mudbrick / stone cliff dwellings stacked upward
        stone = lerp_rgb(paper, acc, 0.25)
        for i in range(11):
            tx = IX0 + 55 + i * 96 + rng.randint(-12, 12)
            tw = rng.randint(68, 102)
            th = rng.randint(210, 440)
            y0 = 1090 - th
            draw.rectangle([tx, y0, tx + tw, 1140], fill=stone if i % 2 == 0 else mid)
            draw.rectangle([tx + int(tw * 0.62), y0, tx + tw, 1140], fill=near)
            # Crenellated rooftop parapets & narrow windows
            for bx in range(tx, tx + tw - 8, 18):
                draw.rectangle([bx, y0 - 14, bx + 10, y0], fill=deep)
            for wy in range(y0 + 36, 1030, 46):
                draw.rectangle([tx + 14, wy, tx + 26, wy + 22], fill=deep)
                draw.rectangle([tx + 38, wy, tx + 50, wy + 22], fill=acc if mood == "sunset" else deep)
        # Foreground sweeping dune / gorge ridge
        draw_poly(draw, [(IX0, 1460), (IX0, 1150), (480, 1095), (960, 1190), (IX1, 1110), (IX1, 1460)], near)
        draw_poly(draw, [(IX0, 1460), (IX0, 1290), (620, 1225), (IX1, 1340), (IX1, 1460)], deep)

    elif scene == "balloon_valleys":
        # Sculpted layered hoodoo/temple valley plains
        draw_poly(draw, [(IX0, 1020)] + ridge_points(rng, IX0, IX1, 860, 110, 26) + [(IX1, 1020)], far)
        draw_poly(draw, [(IX0, 1190)] + ridge_points(rng, IX0, IX1, 1010, 95, 24) + [(IX1, 1190)], mid)
        draw_poly(draw, [(IX0, 1460)] + ridge_points(rng, IX0, IX1, 1185, 80, 22) + [(IX1, 1460)], near)
        # Silhouette temple spires / fairy chimneys on ridges
        for sx in [180, 320, 560, 740, 980]:
            sh = rng.randint(55, 110)
            draw_poly(draw, [(sx - 24, 1180), (sx, 1180 - sh), (sx + 24, 1180)], deep)
        # Fleet of floating vintage hot-air balloons
        b_specs = [(275, 420, 62), (595, 345, 95), (905, 495, 70), (435, 650, 46), (760, 705, 40), (195, 735, 32)]
        for bx, by, br in b_specs:
            draw_balloon(draw, bx, by, br, lerp_rgb(acc, (215, 78, 52), rng.random() * 0.6), paper, deep)

    elif scene == "limestone_karsts":
        draw_clouds(draw, rng, IY0 + 130, 360, lerp_rgb(sky_b, paper, 0.35), 2)
        water_base(925)
        # Sheer emerald limestone karst sea stacks
        karsts = [(130, 240, 340, 935), (380, 180, 480, 945), (650, 220, 400, 940), (880, 260, 510, 960)]
        for kx, kw, kh, ky in karsts:
            pts = [(kx, ky), (kx + kw * 0.14, ky - kh * 0.72), (kx + kw * 0.38, ky - kh),
                   (kx + kw * 0.68, ky - kh * 0.92), (kx + kw * 0.88, ky - kh * 0.65), (kx + kw, ky)]
            draw_poly(draw, pts, mid if kx < 500 else near)
            draw_poly(draw, pts[:3] + [(kx + kw * 0.48, ky)], far if kx < 500 else mid)
        # Longtail wooden boat silhouette foreground
        bx, by = W * 0.48, 1210
        draw_poly(draw, [(bx - 190, by), (bx + 190, by), (bx + 135, by + 44), (bx - 145, by + 44)], deep)
        draw_poly(draw, [(bx - 190, by), (bx - 245, by - 55), (bx - 175, by + 10)], deep)
        draw_poly(draw, [(bx - 70, by), (bx - 55, by - 56), (bx + 80, by - 56), (bx + 95, by)], acc)

    elif scene == "canyon_facade":
        # Natural sculpted sandstone rock face behind & framing the carved Treasury
        draw_poly(draw, [(IX0, 420), (350, 360), (540, 395), (780, 345), (IX1, 415), (IX1, 1340), (IX0, 1340)], mid)
        fx0, fx1, fy0, fy1 = 305, 895, 455, 1275
        draw.rectangle([fx0, fy0, fx1, fy1], fill=lerp_rgb(acc, far, 0.30))
        # Deep shadow niches flanking upper tholos rotunda
        for nx0, nx1 in [(fx0 + 36, 488), (712, fx1 - 36)]:
            draw.rectangle([nx0, fy0 + 48, nx1, fy0 + 315], fill=lerp_rgb(mid, near, 0.42))
            draw_poly(draw, [(nx0 - 10, fy0 + 48), (nx1 + 10, fy0 + 48), (nx1 if nx0 < 600 else nx0, fy0 + 14)], lerp_rgb(acc, mid, 0.4))
            draw.rectangle([nx0 + 24, fy0 + 62, nx0 + 42, fy0 + 315], fill=lerp_rgb(paper, acc, 0.35))
            draw.rectangle([nx1 - 42, fy0 + 62, nx1 - 24, fy0 + 315], fill=lerp_rgb(paper, acc, 0.35))
        # Central cylindrical tholos & conical dome + urn
        draw.rectangle([522, fy0 + 82, 678, fy0 + 315], fill=lerp_rgb(paper, acc, 0.25))
        draw.rectangle([600, fy0 + 82, 678, fy0 + 315], fill=lerp_rgb(acc, mid, 0.32))
        draw_poly(draw, [(512, fy0 + 84), (600, fy0 + 22), (688, fy0 + 84)], mid)
        draw.ellipse([588, fy0 - 8, 612, fy0 + 26], fill=acc)
        # Main classical frieze band & triangular pediment
        draw.rectangle([fx0 - 10, fy0 + 315, fx1 + 10, fy0 + 362], fill=lerp_rgb(mid, near, 0.3))
        draw_poly(draw, [(fx0 + 28, fy0 + 448), (600, fy0 + 362), (fx1 - 28, fy0 + 448)], lerp_rgb(mid, far, 0.2))
        draw.rectangle([fx0, fy0 + 448, fx1, fy0 + 478], fill=mid)
        # Deep shadowed portico with 6 crisp lit columns
        draw.rectangle([fx0 + 28, fy0 + 478, fx1 - 28, fy1], fill=lerp_rgb(mid, deep, 0.45))
        for cx_col in [fx0 + 42, fx0 + 132, fx0 + 222, fx0 + 332, fx0 + 422, fx0 + 512]:
            draw.rectangle([cx_col, fy0 + 478, cx_col + 34, fy1], fill=lerp_rgb(paper, acc, 0.28))
            draw.rectangle([cx_col + 20, fy0 + 478, cx_col + 34, fy1], fill=lerp_rgb(acc, mid, 0.32))
        # Recessed sanctuary doorway & flanking steps
        draw.rectangle([545, fy1 - 235, 655, fy1], fill=deep)
        draw.rectangle([515, fy1 - 24, 685, fy1], fill=mid)
        # Organic stratified slot-canyon rock walls framing the view
        draw_poly(draw, [(IX0, IY0), (310, IY0), (365, 290), (295, 580), (335, 920), (265, 1295), (IX0, IY1)], near)
        draw_poly(draw, [(IX0, IY0), (210, IY0), (255, 420), (205, 840), (195, 1340), (IX0, IY1)], deep)
        draw_poly(draw, [(IX1, IY0), (890, IY0), (835, 260), (905, 610), (865, 950), (935, 1295), (IX1, IY1)], near)
        draw_poly(draw, [(IX1, IY0), (990, IY0), (945, 450), (995, 860), (1005, 1340), (IX1, IY1)], deep)
        # Canyon floor sands
        draw_poly(draw, [(IX0, IY1), (IX0, 1275), (610, 1255), (IX1, 1300), (IX1, IY1)], mid)

    elif scene == "black_sand_basalt":
        draw_clouds(draw, rng, IY0 + 130, 410, lerp_rgb(sky_b, paper, 0.38), 3)
        water_base(845)
        # Sea stacks emerging from ocean mist
        draw_poly(draw, [(790, 915), (845, 620), (885, 660), (930, 915)], far)
        draw_poly(draw, [(960, 920), (1015, 705), (1065, 920)], mid)
        # Towering hexagonal basalt cliff left side
        for i in range(14):
            bx = IX0 + i * 38
            bh = 620 - i * 24 + rng.randint(-30, 35)
            draw.rectangle([bx, 1140 - bh, bx + 36, 1210], fill=near if i % 2 == 0 else deep)
        # Sweeping volcanic black sand beach & surf foam
        draw_poly(draw, [(IX0, 1460), (IX0, 1120), (490, 1085), (760, 1230), (IX1, 1330), (IX1, 1460)], deep)
        draw_poly(draw, [(430, 1085), (775, 1230), (825, 1205), (490, 1065)], paper)

    elif scene == "clifftop_domes":
        draw_clouds(draw, rng, IY0 + 120, 350, lerp_rgb(paper, sky_b, 0.3), 2)
        water_base(925)
        # Dramatic layered whitewashed village terrace on cliff
        draw_poly(draw, [(IX0, 1460), (IX0, 810), (650, 910), (IX1, 1130), (IX1, 1460)], near)
        # Cobalt blue church domes seated directly behind/flush onto whitewashed cubes
        for dx, dy, dr in [(385, 695, 78), (552, 758, 66), (710, 864, 56)]:
            draw.pieslice([dx - dr, dy - dr, dx + dr, dy + dr], 180, 360, fill=mid)
            draw.pieslice([dx - dr, dy - dr, dx + dr, dy + dr], 180, 270, fill=far)
            draw.line([(dx, dy - dr - 28), (dx, dy - dr + 2)], fill=paper, width=6)
            draw.line([(dx - 12, dy - dr - 16), (dx + 12, dy - dr - 16)], fill=paper, width=6)
        # Iconic white cubes seated seamlessly into cliff hillside
        for x, y, w, h in [(120, 725, 180, 210), (290, 692, 195, 235), (470, 756, 165, 225), (610, 862, 190, 210), (760, 975, 185, 200)]:
            draw.rectangle([x, y, x + w, y + h], fill=paper)
            draw.rectangle([x + int(w * 0.65), y, x + w, y + h], fill=lerp_rgb(paper, far, 0.25))
            draw.rectangle([x + 26, y + 48, x + 56, y + 92], fill=mid)
        draw_sailboat(draw, 1025, 1010, 0.72, paper, mid)

    elif scene == "marrakech_medina":
        draw_clouds(draw, rng, IY0 + 130, 350, lerp_rgb(sky_b, paper, 0.35), 2)
        draw_poly(draw, [(IX0, 960)] + ridge_points(rng, IX0, IX1, 860, 90, 18) + [(IX1, 960)], far)
        # Flat-roofed terracotta medina wall horizon
        for bx in range(IX0, IX1, 78):
            bh = rng.randint(120, 200)
            draw.rectangle([bx, 1110 - bh, bx + 74, 1130], fill=lerp_rgb(far, acc, 0.35))
        # Iconic square minaret tower (Koutoubia style)
        mx = W * 0.62
        draw.rectangle([mx - 76, 405, mx + 76, 1110], fill=lerp_rgb(mid, acc, 0.25))
        draw.rectangle([mx + 8, 405, mx + 76, 1110], fill=near)
        draw.rectangle([mx - 82, 385, mx + 82, 415], fill=deep)
        draw.rectangle([mx - 38, 305, mx + 38, 390], fill=lerp_rgb(mid, acc, 0.25))
        draw.pieslice([mx - 34, 265, mx + 34, 335], 180, 360, fill=acc)
        # Warm plaza foreground & crenellated medina wall with graceful recessed gate
        draw.rectangle([IX0, 1095, IX1, IY1], fill=mid)
        draw.rectangle([IX0, 985, 465, 1140], fill=near)
        for bx in range(IX0 + 16, 455, 36):
            draw.rectangle([bx, 962, bx + 20, 988], fill=near)
        draw.pieslice([185, 1015, 335, 1165], 180, 360, fill=deep)
        draw.rectangle([198, 1085, 322, 1140], fill=deep)
        draw_poly(draw, [(195, 1140), (325, 1140), (490, IY1), (110, IY1)], lerp_rgb(far, acc, 0.25))
        draw_palm(draw, 175, 1365, 495, 78, deep)
        draw_palm(draw, 1015, 1410, 455, -72, deep)

    elif scene == "pyramids":
        # Warm golden sky + dramatic sunlit desert pyramids!
        draw_poly(draw, [(IX0, 1120)] + ridge_points(rng, IX0, IX1, 1045, 55, 18) + [(IX1, 1120)], far)
        # Great Pyramid (center-left)
        for px, py, bw, bh in [(210, 1120, 470, 390), (620, 1140, 420, 345), (900, 1155, 250, 195)]:
            draw_poly(draw, [(px - bw / 2, py), (px, py - bh), (px + bw / 2, py)], mid)
            draw_poly(draw, [(px, py - bh), (px + bw * 0.14, py), (px + bw / 2, py)], near)
            draw_poly(draw, [(px - bw / 2, py), (px, py - bh), (px + bw * 0.14, py)], lerp_rgb(acc, far, 0.35))
        # Sweeping desert sand dunes foreground
        draw_poly(draw, [(IX0, 1460), (IX0, 1145), (430, 1110), (880, 1220), (IX1, 1165), (IX1, 1460)], lerp_rgb(mid, acc, 0.3))
        draw_poly(draw, [(IX0, 1460), (IX0, 1295), (560, 1220), (IX1, 1335), (IX1, 1460)], near)
        # Tiny caravan silhouette along dune ridge
        for cx in [320, 380, 440]:
            draw.ellipse([cx - 14, 1228, cx + 14, 1252], fill=deep)
            draw.rectangle([cx - 10, 1245, cx - 5, 1272], fill=deep)
            draw.rectangle([cx + 5, 1245, cx + 10, 1272], fill=deep)
            draw.line([(cx + 12, 1236), (cx + 22, 1220)], fill=deep, width=4)

    elif scene == "savanna_peak":
        draw_clouds(draw, rng, IY0 + 130, 370, lerp_rgb(sky_b, paper, 0.4), 3)
        # Snow-capped distant peak (Kilimanjaro / steppe peak)
        pkx = W * 0.56
        draw_poly(draw, [(IX0 + 110, 935), (pkx - 135, 595), (pkx + 110, 580), (IX1, 935)], far)
        draw_poly(draw, [(pkx - 135, 595), (pkx + 110, 580), (pkx + 185, 690), (pkx + 55, 650), (pkx - 45, 700), (pkx - 180, 685)], paper)
        # Wide flat savanna horizon planes
        draw.rectangle([IX0, 930, IX1, 1140], fill=lerp_rgb(mid, acc, 0.32))
        draw_poly(draw, [(IX0, 1460), (IX0, 1085), (620, 1125), (IX1, 1070), (IX1, 1460)], near)
        # Iconic flat-topped umbrella acacia tree silhouette!
        tx, ty = 340, 1240
        draw.polygon([(tx - 16, ty), (tx + 16, ty), (tx + 8, ty - 290), (tx - 8, ty - 290)], fill=deep)
        draw.line([(tx, ty - 210), (tx - 130, ty - 340)], fill=deep, width=10)
        draw.line([(tx, ty - 230), (tx + 145, ty - 335)], fill=deep, width=10)
        draw.ellipse([tx - 255, ty - 395, tx + 265, ty - 305], fill=deep)
        draw.ellipse([tx - 160, ty - 418, tx + 150, ty - 345], fill=deep)
        # Distant wildlife / bird flock silhouette
        draw_birds(draw, rng, 790, 480, deep, 6)

    elif scene == "table_mesa":
        draw_clouds(draw, rng, IY0 + 130, 340, lerp_rgb(paper, sky_b, 0.3), 3)
        # Iconic flat-topped table mountain massif
        draw_poly(draw, [(IX0, 955), (165, 615), (960, 600), (IX1, 955)], mid)
        draw_poly(draw, [(165, 615), (410, 612), (465, 955), (IX0, 955)], far)
        # Soft geological buttresses & shadow ravines across Table Mountain face
        for gx, gw in [(260, 75), (470, 95), (675, 80), (835, 90)]:
            draw_poly(draw, [(gx, 612), (gx + gw, 610), (gx + gw - 35, 955), (gx - 55, 955)], lerp_rgb(mid, near, 0.45))
        # Bay water & foreground rocky shore
        water_base(950)
        draw_poly(draw, [(IX0, 1460), (IX0, 1245), (520, 1295), (980, 1210), (IX1, 1305), (IX1, 1460)], deep)
        draw_sailboat(draw, 355, 1085, 1.0, paper, near)

    elif scene == "alpine_lake_peaks":
        draw_clouds(draw, rng, IY0 + 120, 360, lerp_rgb(sky_b, paper, 0.45), 2)
        # Exact geometric alpine spire peaks so lit faces & reflections align seamlessly
        ridge = [
            (IX0, 935), (IX0, 745), (175, 595), (275, 725), (425, 425),
            (545, 675), (675, 495), (795, 655), (945, 395), (IX1, 695), (IX1, 935)
        ]
        draw_poly(draw, ridge, mid)
        # Crisp lit snow-face facets strictly aligned to ridge peak vertices
        facets = [
            [(175, 595), (125, 705), (185, 718), (195, 935), (175, 595)],
            [(425, 425), (328, 635), (438, 610), (455, 935), (425, 425)],
            [(675, 495), (602, 650), (682, 638), (692, 935), (675, 495)],
            [(945, 395), (848, 620), (955, 595), (968, 935), (945, 395)],
        ]
        # Clean natural snow-lit left slopes and angled deep shadow right slopes
        slopes = [
            ([(175, 595), (105, 745), (185, 735)], [(175, 595), (185, 735), (275, 725), (225, 935)]),
            ([(425, 425), (295, 695), (425, 665)], [(425, 425), (425, 665), (545, 675), (525, 935)]),
            ([(675, 495), (575, 690), (675, 672)], [(675, 495), (675, 672), (795, 655), (765, 935)]),
            ([(945, 395), (825, 655), (945, 635)], [(945, 395), (945, 635), (IX1, 695), (IX1, 935)]),
        ]
        for lit_p, shd_p in slopes:
            draw_poly(draw, lit_p, lerp_rgb(paper, far, 0.14))
            draw_poly(draw, shd_p, lerp_rgb(mid, near, 0.45))
        # Mirror lake + flipped silhouette reflection
        water_base(930)
        refl = [(x, min(IY1, 930 + (930 - y) * 0.50)) for (x, y) in ridge]
        draw_poly(draw, refl, lerp_rgb(near, far, 0.30))
        # Light dappled water streaks
        for ry in range(960, 1255, 36):
            rx = rng.uniform(IX0 + 50, IX1 - 360)
            rw = rng.uniform(140, 280)
            draw.rectangle([rx, ry, rx + rw, ry + 3], fill=lerp_rgb(far, paper, 0.25))
        # Framing lakeside evergreens
        draw_poly(draw, [(IX0, 1460), (IX0, 1235), (390, 1345), (IX1, 1270), (IX1, 1460)], deep)
        for tx in [110, 185, 255, 965, 1045, 1110]:
            draw_pine_tree(draw, tx, 1445, rng.randint(180, 275), deep)

    elif scene == "aurora_fjord":
        # Towering dark fjord walls framing glowing northern/southern sound
        draw_poly(draw, [(IX0, 1160), (IX0, 440), (355, 580), (545, 935), (IX0, 1160)], mid)
        draw_poly(draw, [(IX1, 1160), (IX1, 400), (815, 560), (635, 940), (IX1, 1160)], near)
        draw_poly(draw, [(355, 580), (585, 760), (815, 560), (635, 940), (545, 935)], far)
        water_base(930)
        # Reflected aurora sheen on fjord water
        if mood == "aurora":
            draw_mist_bands(img, 960, 1290, acc_h, 48)
            draw = ImageDraw.Draw(img)
        draw_poly(draw, [(IX0, 1460), (IX0, 1310), (420, 1365), (IX1, 1290), (IX1, 1460)], deep)

    elif scene == "colorful_colonial":
        draw_clouds(draw, rng, IY0 + 130, 360, lerp_rgb(sky_b, paper, 0.38), 2)
        draw_poly(draw, [(IX0, 920)] + ridge_points(rng, IX0, IX1, 720, 135, 20) + [(IX1, 920)], far)
        # Stacked vivid colonial hillside houses
        hues = [lerp_rgb(acc, (220, 88, 60), 0.35), lerp_rgb(paper, (240, 195, 75), 0.45),
                lerp_rgb(far, (72, 135, 190), 0.35), lerp_rgb(paper, acc, 0.25)]
        for row, ry in enumerate([825, 965, 1105, 1255]):
            cnt = 6 + (row % 2)
            for i in range(cnt):
                hx = IX0 + 20 + i * (IW - 40) / cnt + rng.randint(-10, 10)
                hw = int((IW - 40) / cnt) - 6
                hh = rng.randint(100, 135)
                col = hues[(i + row) % len(hues)]
                draw.rectangle([hx, ry - hh, hx + hw, ry + 35], fill=col)
                draw.rectangle([hx - 4, ry - hh - 10, hx + hw + 4, ry - hh + 4], fill=deep)
                draw.rectangle([hx + hw * 0.25, ry - hh * 0.58, hx + hw * 0.48, ry - hh * 0.16], fill=paper)
                draw.rectangle([hx + hw * 0.58, ry - hh * 0.58, hx + hw * 0.80, ry - hh * 0.16], fill=near)
        # Foreground cobblestone lane
        draw_poly(draw, [(IX0, 1460), (IX0, 1280), (IX1, 1320), (IX1, 1460)], deep)

    elif scene == "hillside_tram":
        draw_clouds(draw, rng, IY0 + 130, 350, lerp_rgb(sky_b, paper, 0.38), 2)
        # Flanking steep historic alleyway buildings with recessed windows & tiled dado
        draw_poly(draw, [(IX0, 260), (465, 560), (465, 1080), (IX0, 1260)], far)
        draw_poly(draw, [(IX1, 210), (735, 560), (735, 1080), (IX1, 1290)], lerp_rgb(paper, acc, 0.25))
        for wx, wy, ww, wh in [(120, 560, 62, 110), (245, 625, 52, 92), (120, 765, 62, 110), (245, 805, 52, 92),
                               (1018, 535, 62, 110), (895, 610, 52, 92), (1018, 750, 62, 110), (895, 795, 52, 92)]:
            draw.rectangle([wx, wy, wx + ww, wy + wh], fill=near)
            draw.rectangle([wx - 4, wy + wh, wx + ww + 4, wy + wh + 10], fill=deep)
        water_base(920)
        # Steep cobbled hill + iron rails
        draw_poly(draw, [(IX0, 1460), (IX0, 1140), (465, 1020), (735, 1020), (IX1, 1140), (IX1, 1460)], near)
        draw.line([(545, 1025), (360, IY1)], fill=paper, width=7)
        draw.line([(655, 1025), (840, IY1)], fill=paper, width=7)
        # Classic bright vintage hillside tram / cable car
        tx, ty, tw, th = 600, 955, 255, 315
        draw.rectangle([tx - tw / 2, ty - th / 2, tx + tw / 2, ty + th / 2], fill=lerp_rgb(acc, (238, 175, 42), 0.55))
        draw.rectangle([tx - tw / 2, ty + 20, tx + tw / 2, ty + th / 2], fill=lerp_rgb(acc, (215, 145, 28), 0.6))
        draw.rectangle([tx - tw / 2 - 10, ty - th / 2 - 16, tx + tw / 2 + 10, ty - th / 2 + 18], fill=paper)
        draw.rectangle([tx - tw * 0.36, ty - th * 0.34, tx - 10, ty + 8], fill=mid)
        draw.rectangle([tx + 10, ty - th * 0.34, tx + tw * 0.36, ty + 8], fill=mid)
        draw.ellipse([tx - 20, ty + 85, tx + 20, ty + 125], fill=paper)
        # Overhead catenary wire
        draw.line([(tx, ty - th / 2 - 16), (tx, ty - th / 2 - 95)], fill=deep, width=5)
        draw.line([(IX0, 620), (IX1, 560)], fill=deep, width=3)

    elif scene == "pagoda_torii":
        draw_clouds(draw, rng, IY0 + 130, 360, lerp_rgb(sky_b, paper, 0.4), 2)
        draw_poly(draw, [(IX0, 1060)] + ridge_points(rng, IX0, IX1, 880, 130, 22) + [(IX1, 1060)], far)
        # Tiered 5-story pagoda silhouette
        px, py = W * 0.62, 1130
        for tier in range(5):
            tw = 210 - tier * 24
            th = 92 - tier * 6
            ty0 = py - tier * 102 - th
            draw.rectangle([px - tw * 0.36, ty0 + 20, px + tw * 0.36, ty0 + th], fill=paper)
            draw_poly(draw, [(px - tw * 0.68, ty0 + 26), (px - tw * 0.42, ty0 - 8),
                             (px + tw * 0.42, ty0 - 8), (px + tw * 0.68, ty0 + 26)], deep)
        # Finial spire
        draw.rectangle([px - 5, py - 620, px + 5, py - 490], fill=deep)
        # Foreground vermilion torii gate & path
        draw.rectangle([IX0, 1125, IX1, IY1], fill=near)
        draw_poly(draw, [(310, 1125), (490, 1125), (560, IY1), (120, IY1)], far)
        t_col = lerp_rgb(acc, (195, 48, 36), 0.68)
        draw.rectangle([205, 860, 240, 1390], fill=t_col)
        draw.rectangle([490, 860, 525, 1390], fill=t_col)
        draw.rectangle([140, 845, 590, 895], fill=t_col)
        draw.rectangle([175, 935, 555, 965], fill=t_col)
        draw_poly(draw, [(115, 845), (155, 815), (575, 815), (615, 845)], deep)

    elif scene == "andes_ruins":
        draw_clouds(draw, rng, IY0 + 130, 360, lerp_rgb(sky_b, paper, 0.4), 3)
        # Iconic twin jagged peaks behind mountain terraces
        draw_poly(draw, [(IX0, 1080), (490, 485), (640, 520), (880, 1080)], far)
        draw_poly(draw, [(490, 485), (600, 740), (740, 1080), (220, 1080)], mid)
        # Cascading stone agricultural terraces & ruins walls filling frame cleanly
        for t in range(7):
            ty = 935 + t * 72
            draw_poly(draw, [(IX0, ty + 30), (480 + t * 35, ty - 25), (IX1, ty + 78), (IX1, IY1), (IX0, IY1)],
                      near if t % 2 == 0 else mid)
            draw.line([(IX0, ty + 30), (480 + t * 35, ty - 25), (IX1, ty + 78)], fill=paper, width=3)
        # Ruined temple gable walls
        for wx, wy, ww, wh in [(210, 1045, 135, 78), (390, 1080, 115, 68), (690, 1160, 155, 82)]:
            draw.rectangle([wx, wy - wh, wx + ww, wy], fill=lerp_rgb(paper, far, 0.3))
            draw_poly(draw, [(wx, wy - wh), (wx + ww / 2, wy - wh - 34), (wx + ww, wy - wh)], lerp_rgb(paper, far, 0.3))
            draw.rectangle([wx + ww * 0.35, wy - wh * 0.65, wx + ww * 0.65, wy], fill=deep)
        draw_mist_bands(img, 760, 940, paper_h, 68)

    elif scene == "art_deco_skyline":
        water_base(1130)
        # Dramatic tiered art-deco towers
        specs = [(110, 110, 450), (255, 130, 620), (425, 150, 790), (610, 120, 660), (775, 135, 540), (950, 120, 410)]
        for tx, tw, th in specs:
            y0 = 1130 - th
            draw.rectangle([tx, y0, tx + tw, 1130], fill=near)
            draw.rectangle([tx + 18, y0 - 70, tx + tw - 18, y0], fill=mid)
            draw.rectangle([tx + 42, y0 - 125, tx + tw - 42, y0 - 70], fill=near)
            if th > 700:
                draw.rectangle([tx + tw * 0.47, y0 - 265, tx + tw * 0.53, y0 - 125], fill=acc)
            for wy in range(y0 + 30, 1110, 34):
                for wx in range(tx + 14, tx + tw - 16, 24):
                    if rng.random() < 0.55:
                        draw.rectangle([wx, wy, wx + 12, wy + 18], fill=acc)
        # Suspension bridge foreground silhouette
        draw.line([(IX0, 1085), (IX1, 1085)], fill=deep, width=10)
        for bx in [295, 905]:
            draw.rectangle([bx - 22, 815, bx + 22, 1150], fill=deep)
            draw.pieslice([bx - 12, 855, bx + 12, 920], 180, 360, fill=sky_b)
        draw.line([(IX0, 1045), (295, 815), (600, 1045), (905, 815), (IX1, 1045)], fill=deep, width=5)

    elif scene == "matterhorn_chalet":
        draw_clouds(draw, rng, IY0 + 120, 360, lerp_rgb(sky_b, paper, 0.45), 2)
        # Iconic crooked pyramid peak
        draw_poly(draw, [(IX0, 1040), (310, 745), (595, 315), (710, 445), (915, 835), (IX1, 1040)], mid)
        draw_poly(draw, [(595, 315), (710, 445), (915, 835), (635, 1040)], near)
        draw_poly(draw, [(595, 315), (495, 595), (610, 760), (635, 620)], paper)
        # Alpine meadow & wooden chalet
        draw_poly(draw, [(IX0, 1460), (IX0, 1055), (540, 1120), (IX1, 1015), (IX1, 1460)], lerp_rgb(mid, acc, 0.18))
        draw.rectangle([280, 1130, 505, 1265], fill=near)
        draw_poly(draw, [(250, 1135), (392, 1045), (535, 1135)], deep)
        draw.rectangle([335, 1175, 378, 1218], fill=acc)
        draw.rectangle([410, 1175, 452, 1218], fill=acc)
        for tx in [115, 175, 760, 860, 960, 1065]:
            draw_pine_tree(draw, tx, 1410, rng.randint(170, 260), deep)

    elif scene == "opera_bridge":
        draw_clouds(draw, rng, IY0 + 120, 350, lerp_rgb(sky_b, paper, 0.4), 2)
        water_base(925)
        # Harbour bridge arch in background
        draw.line([(IX0, 855), (760, 855)], fill=mid, width=10)
        draw.arc([120, 610, 620, 1090], 180, 360, fill=mid, width=14)
        for i in range(18):
            a = math.pi + (i / 17.0) * math.pi
            px = 370 + math.cos(a) * 250
            py = 850 + math.sin(a) * 235
            draw.line([(px, py), (px, 855)], fill=mid, width=3)
        # Sculptural white billowing shell roofs
        draw.rectangle([470, 915, 1095, 960], fill=near)
        for sx, sw, sh in [(520, 165, 215), (675, 195, 265), (845, 145, 185), (960, 115, 140)]:
            draw_poly(draw, [(sx, 920), (sx + sw * 0.15, 920 - sh), (sx + sw, 920 - sh * 0.15), (sx + sw * 0.72, 920)], paper)
            draw_poly(draw, [(sx + sw * 0.15, 920 - sh), (sx + sw, 920 - sh * 0.15), (sx + sw * 0.85, 920)], lerp_rgb(paper, far, 0.28))

    elif scene == "sugarloaf_bay":
        draw_clouds(draw, rng, IY0 + 120, 360, lerp_rgb(sky_b, paper, 0.4), 3)
        water_base(910)
        # Rounded granite dome peaks rising from curved bay
        draw_poly(draw, [(IX0, 920), (220, 740), (490, 640), (650, 920)], far)
        draw_poly(draw, [(610, 925), (695, 560), (775, 495), (865, 560), (965, 925)], mid)
        draw_poly(draw, [(775, 495), (865, 560), (965, 925), (795, 925)], near)
        # Curved crescent beach shoreline
        draw_poly(draw, [(IX0, 1460), (IX0, 1150), (350, 1215), (680, 1345), (IX1, 1380), (IX1, 1460)], lerp_rgb(paper, acc, 0.35))
        draw_palm(draw, 165, 1390, 560, 115, deep)

    elif scene == "taj_dome":
        draw.rectangle([IX0, 1020, IX1, IY1], fill=near)
        cx = W // 2
        marble = lerp_rgb(paper, acc, 0.1)
        shade = lerp_rgb(paper, far, 0.28)
        # Four slender corner minarets
        for dx, mh in [(-420, 415), (-290, 320), (290, 320), (420, 415)]:
            mx = cx + dx
            draw_poly(draw, [(mx - 18, 1025), (mx + 18, 1025), (mx + 12, 1025 - mh), (mx - 12, 1025 - mh)], marble)
            draw.pieslice([mx - 16, 1025 - mh - 28, mx + 16, 1025 - mh + 4], 180, 360, fill=shade)
        # Main mausoleum plinth & central iwan arch
        draw.rectangle([cx - 255, 725, cx + 255, 1025], fill=marble)
        draw.rectangle([cx + 45, 725, cx + 255, 1025], fill=shade)
        # Bulbous onion dome
        draw.pieslice([cx - 145, 455, cx + 145, 745], 180, 360, fill=marble)
        draw.ellipse([cx - 135, 515, cx + 135, 745], fill=marble)
        draw.pieslice([cx - 135, 515, cx + 45, 745], 180, 270, fill=shade)
        draw.line([(cx, 385), (cx, 465)], fill=acc, width=6)
        # Recessed central arch
        draw.pieslice([cx - 88, 795, cx + 88, 975], 180, 360, fill=mid)
        draw.rectangle([cx - 88, 885, cx + 88, 1025], fill=mid)
        # Long symmetrical reflecting pool
        draw_poly(draw, [(cx - 72, 1025), (cx + 72, 1025), (cx + 215, IY1), (cx - 215, IY1)], lerp_rgb(far, sky_b, 0.45))

    else:
        # Clean generic scenic ridge fallback (never expected to trigger for the 38 known scenes)
        draw_clouds(draw, rng, IY0 + 130, 390, lerp_rgb(sky_b, paper, 0.4), 3)
        draw_poly(draw, [(IX0, 1100)] + ridge_points(rng, IX0, IX1, 780, 175, 24) + [(IX1, 1100)], far)
        draw_poly(draw, [(IX0, 1280)] + ridge_points(rng, IX0, IX1, 960, 120, 20) + [(IX1, 1280)], mid)
        draw_poly(draw, [(IX0, 1460)] + ridge_points(rng, IX0, IX1, 1140, 85, 18) + [(IX1, 1460)], near)

    return draw


def add_paper_grain_and_frame(img, rng, pal):
    paper_rgb = hex_rgb(pal[7])
    near_rgb = hex_rgb(pal[5])

    # Subtle archival lithograph paper grain
    arr = np.asarray(img, dtype=np.int16)
    np_rng = np.random.default_rng(rng.randint(0, 2 ** 31 - 1))
    noise = np_rng.normal(0, 4.2, size=(H, W, 1)).astype(np.int16)
    arr = np.clip(arr + noise, 0, 255).astype(np.uint8)
    img = Image.fromarray(arr, mode="RGB")

    # Crisp cream postcard border & hairline vintage frame
    draw = ImageDraw.Draw(img)
    draw.rectangle([0, 0, W, IY0], fill=paper_rgb)
    draw.rectangle([0, IY1, W, H], fill=paper_rgb)
    draw.rectangle([0, 0, IX0, H], fill=paper_rgb)
    draw.rectangle([IX1, 0, W, H], fill=paper_rgb)
    draw.rectangle([IX0 - 6, IY0 - 6, IX1 + 6, IY1 + 6], outline=near_rgb, width=4)
    return img


def render_poster(card_id, scene, palette_key, mood, card_out, thumb_out):
    seed = int(hashlib.sha256(card_id.encode("utf-8")).hexdigest()[:8], 16)
    rng = random.Random(seed)
    pal = PALETTES.get(palette_key, PALETTES["mediterranean"])
    sky_top, sky_mid, sky_bot = hex_rgb(pal[0]), hex_rgb(pal[1]), hex_rgb(pal[2])

    # Base sky gradient
    img = make_gradient(W, H, [(0.0, sky_top), (0.42, sky_mid), (0.76, sky_bot), (1.0, sky_bot)])
    draw = ImageDraw.Draw(img)

    sun_x = W * (0.28 + rng.random() * 0.44)
    sun_y = IY0 + (295 if mood in ("day", "golden") else (475 if mood in ("sunset", "dawn") else 245))
    draw = draw_atmosphere(img, draw, rng, mood, pal, sun_x, sun_y, horizon_y=860)

    if mood == "mist":
        draw_mist_bands(img, 540, 860, pal[7], 65)
        draw = ImageDraw.Draw(img)

    draw = paint_scene(img, draw, rng, scene, pal, mood, sun_x, sun_y)

    if mood == "mist":
        draw_mist_bands(img, 860, 1080, pal[7], 48)

    img = add_paper_grain_and_frame(img, rng, pal)

    # Downsample crisp 800x1000 card & 280x350 thumb WebP
    card_img = img.resize((800, 1000), Image.Resampling.LANCZOS)
    card_img.save(card_out, format="WEBP", quality=86, method=4)
    thumb_img = card_img.resize((280, 350), Image.Resampling.LANCZOS)
    thumb_img.save(thumb_out, format="WEBP", quality=82, method=4)
