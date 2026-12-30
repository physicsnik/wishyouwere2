#!/usr/bin/env python3
"""Generates Google Play Store graphics assets for WishYouWere:
- 512x512 PNG App Icon
- 1024x500 PNG Feature Graphic
"""

import math
import os
import shutil
from PIL import Image, ImageDraw, ImageFont

ASSETS_DIR = os.path.join(os.path.dirname(__file__), "..", "play_store_assets")
ARTIFACTS_DIR = r"C:\Users\xie_x\AppData\Local\Google\AndroidStudio2026.2.3\projects\wishyouwere.4eaeb6e8\.artifacts\69bda6e3-2a4c-4aa2-9cf1-d23e5cfe804d"

os.makedirs(ASSETS_DIR, exist_ok=True)
os.makedirs(ARTIFACTS_DIR, exist_ok=True)

# Color Palette
CREAM = (247, 241, 227)
CREAM_PAPER = (251, 246, 236)
TERRACOTTA = (196, 69, 54)
FOREST = (31, 59, 54)
DARK_INK = (35, 30, 26)
GOLD = (217, 160, 68)
BORDER_COLOR = (217, 200, 176)

FONT_CANDIDATES = [
    r"C:\Windows\Fonts\bahnschrift.ttf",
    r"C:\Windows\Fonts\segoeui.ttf",
    r"C:\Windows\Fonts\arialbd.ttf",
]

def load_font(size):
    for path in FONT_CANDIDATES:
        if os.path.exists(path):
            try:
                return ImageFont.truetype(path, int(size))
            except Exception:
                pass
    return ImageFont.load_default()

def draw_compass_rose(draw, cx, cy, radius):
    """Draws a multi-tone vintage compass rose."""
    # Outer ring
    draw.ellipse([cx - radius, cy - radius, cx + radius, cy + radius], outline=GOLD, width=6)
    draw.ellipse([cx - radius * 0.85, cy - radius * 0.85, cx + radius * 0.85, cy + radius * 0.85], outline=FOREST, width=3)

    # 8 points
    points = 8
    for i in range(points):
        angle = i * (2 * math.pi / points) - math.pi / 2
        r_outer = radius * (0.80 if i % 2 == 0 else 0.45)

        angle_next = (i + 0.5) * (2 * math.pi / points) - math.pi / 2
        r_mid = radius * 0.20

        x_tip = cx + r_outer * math.cos(angle)
        y_tip = cy + r_outer * math.sin(angle)

        x_left = cx + r_mid * math.cos(angle - math.pi / 8)
        y_left = cy + r_mid * math.sin(angle - math.pi / 8)

        x_right = cx + r_mid * math.cos(angle + math.pi / 8)
        y_right = cy + r_mid * math.sin(angle + math.pi / 8)

        # Color alternating blades
        col1 = TERRACOTTA if i % 2 == 0 else GOLD
        col2 = FOREST if i % 2 == 0 else DARK_INK

        draw.polygon([(cx, cy), (x_tip, y_tip), (x_left, y_left)], fill=col1)
        draw.polygon([(cx, cy), (x_tip, y_tip), (x_right, y_right)], fill=col2)

    # Center brass pivot
    draw.ellipse([cx - radius * 0.18, cy - radius * 0.18, cx + radius * 0.18, cy + radius * 0.18], fill=GOLD, outline=DARK_INK, width=2)
    draw.ellipse([cx - radius * 0.08, cy - radius * 0.08, cx + radius * 0.08, cy + radius * 0.08], fill=DARK_INK)


def generate_app_icon():
    print("Generating 512x512 App Icon...")
    w, h = 512, 512
    img = Image.new("RGBA", (w, h), (0, 0, 0, 0))
    draw = ImageDraw.Draw(img)

    # Rounded rectangle background mask
    corner_r = 90
    mask = Image.new("L", (w, h), 0)
    mask_draw = ImageDraw.Draw(mask)
    mask_draw.rounded_rectangle([0, 0, w, h], radius=corner_r, fill=255)

    bg = Image.new("RGBA", (w, h), CREAM_PAPER)
    bg_draw = ImageDraw.Draw(bg)

    # Double border frame
    bg_draw.rounded_rectangle([6, 6, w - 6, h - 6], radius=corner_r - 4, outline=BORDER_COLOR, width=4)
    bg_draw.rounded_rectangle([16, 16, w - 16, h - 16], radius=corner_r - 12, outline=GOLD, width=6)

    # Postmark outer text ring
    cx, cy = w // 2, h // 2
    bg_draw.ellipse([cx - 200, cy - 200, cx + 200, cy + 200], outline=TERRACOTTA, width=4)

    # Draw central Compass Rose
    draw_compass_rose(bg_draw, cx, cy, radius=130)

    # Title text banner
    font_bold = load_font(32)
    font_sub = load_font(18)

    bg_draw.text((cx, cy + 175), "WISH YOU WERE", fill=DARK_INK, font=font_bold, anchor="mm")
    bg_draw.text((cx, cy + 205), "POSTCARD GEOGRAPHY", fill=TERRACOTTA, font=font_sub, anchor="mm")

    # Apply mask
    img.paste(bg, (0, 0), mask)

    icon_out = os.path.join(ASSETS_DIR, "app_icon_512.png")
    img.save(icon_out, format="PNG")
    shutil.copy(icon_out, os.path.join(ARTIFACTS_DIR, "app_icon_512.png"))
    print(f"Saved {icon_out}")


def generate_feature_graphic():
    print("Generating 1024x500 Feature Graphic...")
    w, h = 1024, 500
    img = Image.new("RGBA", (w, h), FOREST)
    draw = ImageDraw.Draw(img)

    # Background subtle latitude grid lines
    for y in range(50, h, 60):
        draw.line([(0, y), (w, y)], fill=(40, 75, 68), width=1)
    for x in range(50, w, 80):
        draw.line([(x, 0), (x, h)], fill=(40, 75, 68), width=1)

    # Diagonal warm accent swoosh
    draw.polygon([(0, 0), (w * 0.45, 0), (w * 0.35, h), (0, h)], fill=(25, 48, 44))

    # Left typography section
    font_title = load_font(54)
    font_sub = load_font(26)
    font_pill = load_font(18)

    draw.text((60, 90), "WISH YOU WERE", fill=GOLD, font=font_title)
    draw.text((60, 155), "Daily Postcard Geography Game", fill=CREAM, font=font_sub)

    # Feature badges pills
    badges = [
        ("📮  350 Offline Vintage Posters", TERRACOTTA),
        ("🌍  Real-Time 4-Digit PIN Rooms", FOREST),
        ("🛂  Passport Journal & Badges", GOLD),
    ]

    by = 225
    for text, col in badges:
        # Draw pill
        draw.rounded_rectangle([60, by, 440, by + 42], radius=21, fill=CREAM_PAPER, outline=col, width=2)
        draw.text((80, by + 21), text, fill=DARK_INK, font=font_pill, anchor="lm")
        by += 58

    # Right side: Stylized Postcard preview card & compass
    cx, cy = 730, 250
    # Postcard shadow & card frame
    draw.rounded_rectangle([cx - 190, cy - 140, cx + 190, cy + 140], radius=16, fill=(15, 30, 28))
    draw.rounded_rectangle([cx - 180, cy - 150, cx + 180, cy + 130], radius=16, fill=CREAM_PAPER, outline=BORDER_COLOR, width=3)

    # Compass inside postcard stage
    draw_compass_rose(draw, cx - 60, cy - 10, radius=90)

    # Postmark stamp
    draw.ellipse([cx + 40, cy - 90, cx + 140, cy + 10], outline=TERRACOTTA, width=3)
    draw.text((cx + 90, cy - 40), "STAMPED", fill=TERRACOTTA, font=font_pill, anchor="mm")

    # Bottom card label
    font_card = load_font(20)
    draw.text((cx, cy + 95), "350 Postcards · 6 Continents", fill=DARK_INK, font=font_card, anchor="mm")

    gfx_out = os.path.join(ASSETS_DIR, "feature_graphic_1024x500.png")
    img.save(gfx_out, format="PNG")
    shutil.copy(gfx_out, os.path.join(ARTIFACTS_DIR, "feature_graphic_1024x500.png"))
    print(f"Saved {gfx_out}")


def main():
    generate_app_icon()
    generate_feature_graphic()
    print("All Play Store graphics generated cleanly.")

if __name__ == "__main__":
    main()
