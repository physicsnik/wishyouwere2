import argparse
import base64
import io
import json
import math
import os
import re
import time
import requests
from PIL import Image, ImageDraw, ImageFont, ImageOps

DEFAULT_MODEL = "@cf/black-forest-labs/flux-1-schnell"
DEFAULT_POSTCARDS_JSON = os.path.join("app", "src", "main", "assets", "postcards.json")
DEFAULT_WIKIMEDIA_JSON = os.path.join("app", "src", "main", "assets", "postcards_wikimedia.json")
DEFAULT_EXISTING_CARDS_DIR = os.path.join("app", "src", "main", "assets", "cards")
DEFAULT_EXISTING_THUMBS_DIR = os.path.join("app", "src", "main", "assets", "thumbs")
DEFAULT_OUTPUT_DIR = "generated_assets_clean"

# Vintage Art Deco frame palette (drawn locally by Pillow; never sent to FLUX)
CREAM = (244, 236, 220)
CREAM_LIGHT = (249, 243, 231)
TEAL = (31, 63, 79)
TEAL_DARK = (21, 44, 56)
GOLD = (196, 154, 78)

SANS_BOLD_CANDIDATES = [
    r"C:\Windows\Fonts\bahnschrift.ttf",
    r"C:\Windows\Fonts\segoeuib.ttf",
    r"C:\Windows\Fonts\arialbd.ttf",
    "/System/Library/Fonts/Supplemental/GillSans.ttc",
    "/System/Library/Fonts/Supplemental/Arial Bold.ttf",
    "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
    "/usr/share/fonts/truetype/liberation/LiberationSans-Bold.ttf",
    "arialbd.ttf",
    "DejaVuSans-Bold.ttf",
]

# FLUX.1 [schnell] has NO negative_prompt parameter and is distilled without CFG:
# - Never mention "water", "lake", "river", "sea", "shore", "reflection", "teal", "blue",
#   "serene", "calm", or "landscape" in the shared template — they inject water into dry scenes.
# - Never mention "travel poster", "postcard", "screenprint", "risograph", or "NO text".
# - Keep prose concise so prompts stay well inside CLIP-L (77 tokens) and T5 (256 tokens).
PALETTE_DESCRIPTIONS = {
    "natural": "authentic, natural colors true to the climate and season",
    "warm-vintage": "warm muted ochre, cream, terracotta, sage green, and soft charcoal tones",
}

PROMPT_TEMPLATE = (
    "A richly detailed gouache and matte acrylic illustration depicting {scene}. "
    "Authentic local architecture, terrain, and atmosphere shown from a classic vantage point "
    "in {palette} under soft late-afternoon sunlight. "
    "Clear open sky fills the upper area, with crisp painterly brushwork, balanced centered "
    "composition, and smooth painted surfaces edge to edge."
)


class QuotaExhaustedError(RuntimeError):
    pass


def load_font(candidates, size):
    for path in candidates:
        if path and os.path.exists(path):
            try:
                return ImageFont.truetype(path, max(8, int(size)))
            except OSError:
                continue
    for path in candidates:
        if path and not os.path.isabs(path):
            try:
                return ImageFont.truetype(path, max(8, int(size)))
            except OSError:
                continue
    try:
        return ImageFont.load_default(size=max(8, int(size)))
    except TypeError:
        return ImageFont.load_default()


def measure_tracked_text(draw, text, font, tracking):
    if not text:
        return 0.0
    return sum(draw.textlength(ch, font=font) for ch in text) + tracking * (len(text) - 1)


def fit_tracked_font(draw, text, candidates, max_width, start_size, tracking, min_size=10):
    size = int(start_size)
    while size >= min_size:
        font = load_font(candidates, size)
        if measure_tracked_text(draw, text, font, tracking) <= max_width:
            return font
        size -= 1
    return load_font(candidates, min_size)


def draw_tracked_centered_text(draw, cx, cy, text, font, fill, tracking=2.0):
    if not text:
        return 0.0
    widths = [draw.textlength(ch, font=font) for ch in text]
    total_w = sum(widths) + tracking * (len(text) - 1)
    bbox = draw.textbbox((0, 0), text, font=font)
    th = bbox[3] - bbox[1]
    x = cx - total_w / 2
    y = cy - th / 2 - bbox[1]
    for ch, cw in zip(text, widths):
        draw.text((x, y), ch, font=font, fill=fill)
        x += cw + tracking
    return total_w


def detect_webp_size(folder, fallback):
    if os.path.isdir(folder):
        for name in sorted(os.listdir(folder)):
            if name.lower().endswith(".webp"):
                try:
                    with Image.open(os.path.join(folder, name)) as im:
                        return im.size
                except OSError:
                    continue
    return fallback


def extract_postcards(raw_data):
    if isinstance(raw_data, list):
        return raw_data
    if isinstance(raw_data, dict):
        for key in ("postcards", "cards", "items", "data", "destinations"):
            if key in raw_data and isinstance(raw_data[key], list):
                return raw_data[key]
        if raw_data and all(isinstance(v, dict) for v in raw_data.values()):
            items = []
            for k, v in raw_data.items():
                entry = dict(v)
                entry.setdefault("id", k)
                items.append(entry)
            return items
    raise ValueError(
        "Unsupported postcards.json structure. Expected a JSON array or an object containing a list."
    )


def load_wikimedia_queries(wikimedia_json_path):
    """Loads optional id -> specific wikimediaQuery.searchQuery map from postcards_wikimedia.json."""
    if not wikimedia_json_path or not os.path.exists(wikimedia_json_path):
        return {}
    try:
        with open(wikimedia_json_path, "r", encoding="utf-8") as f:
            entries = extract_postcards(json.load(f))
    except (OSError, ValueError):
        return {}

    query_map = {}
    for item in entries:
        cid = first_str(item, ("id", "card_id", "slug"))
        if not cid:
            continue
        wq = item.get("wikimediaQuery")
        if isinstance(wq, dict):
            q = wq.get("searchQuery", "")
            if isinstance(q, str) and q.strip():
                q_clean = re.sub(r"\s+", " ", q).strip()
                # Skip generic fallback queries like "Milan Italy landmark"
                if not re.search(r"\blandmark\s*$", q_clean, re.IGNORECASE):
                    query_map[cid] = q_clean
    return query_map


def first_str(item, keys, default=""):
    for k in keys:
        val = item.get(k)
        if isinstance(val, str) and val.strip():
            return val.strip()
        if isinstance(val, list):
            parts = [str(v).strip() for v in val if isinstance(v, str) and v.strip()]
            if parts:
                return ", ".join(parts)
    return default


def parse_card_meta(item, index, wiki_queries=None):
    """Extracts fields strictly for generating the AI prompt (never rendered on the card)."""
    card_id = first_str(item, ("id", "card_id", "slug"), default=f"card-{index:03d}")
    parts = card_id.split("-")

    # Fallback subject name derived from card_id (e.g. "ar-mendoza-01" -> "Mendoza")
    slug_words = parts[1:-1] if len(parts) >= 3 and parts[-1].isdigit() else parts
    fallback_title = " ".join(w.capitalize() for w in slug_words)

    title = first_str(
        item,
        ("title", "city", "name", "destination", "location"),
        default=fallback_title,
    )
    country = first_str(item, ("country", "country_name", "countryName"), default="")
    landmark = first_str(
        item,
        (
            "landmark",
            "landmarks",
            "subject",
            "scene",
            "scene_prompt",
            "image_prompt",
            "visual",
            "description",
            "summary",
            "caption",
            "alt",
        ),
        default="",
    )
    hint = first_str(item, ("hint",), default="")
    wiki_query = (wiki_queries or {}).get(card_id, "")

    return {
        "id": card_id,
        "title": title,
        "country": country,
        "landmark": landmark,
        "hint": hint,
        "wiki_query": wiki_query,
    }


def _strip_place_words(text, title, country):
    cleaned = text
    # Strip multi-part names like "Oia, Santorini" cleanly as well as the full string
    terms = []
    for raw in (title, country):
        if raw and raw.strip():
            terms.append(raw.strip())
            for part in re.split(r"[,/]", raw):
                p = part.strip()
                if len(p) >= 3 and p not in terms:
                    terms.append(p)
    for term in sorted(terms, key=len, reverse=True):
        if len(term) >= 2:
            pattern = re.compile(r"\b" + re.escape(term) + r"\b", re.IGNORECASE)
            cleaned = pattern.sub("", cleaned)

    cleaned = re.sub(r"\s+,", ",", cleaned)
    cleaned = re.sub(r",\s*,", ",", cleaned)
    # Collapse awkward orphaned prepositions left behind (e.g. "Pyramids of  desert" -> "Pyramids")
    cleaned = re.sub(r"\b(in|at|of|near)\s+(?=[,.]|$)", "", cleaned, flags=re.IGNORECASE)
    cleaned = re.sub(r"\b(of|in|at|near)\s{2,}", " ", cleaned, flags=re.IGNORECASE)
    cleaned = re.sub(r"\s{2,}", " ", cleaned).strip(" ,.-;")
    return cleaned


def _format_wiki_query(query, title, country, omit_country=False, landmark_only=False):
    cleaned = query.strip()
    if landmark_only:
        stripped = _strip_place_words(cleaned, title, country)
        if len(stripped.split()) >= 2:
            return stripped
    if omit_country and country:
        cleaned = _strip_place_words(cleaned, "", country)
    return cleaned.strip(" ,.-;")


def build_prompt(
    meta,
    omit_country=False,
    landmark_only=False,
    palette_mode="natural",
    scene_source="auto",
):
    """Builds a short, prose-only, text-free FLUX prompt with no water or poster bias."""
    title = re.sub(r"\s+", " ", meta["title"]).strip()
    country = re.sub(r"\s+", " ", meta["country"]).strip()
    landmark = re.sub(r"\s+", " ", meta.get("landmark", "")).strip().rstrip(".")
    hint = re.sub(r"\s+", " ", meta.get("hint", "")).strip().rstrip(".")
    wiki_query = re.sub(r"\s+", " ", meta.get("wiki_query", "")).strip().rstrip(".")

    scene = ""

    if scene_source == "hint" and hint:
        scene = _strip_place_words(hint, title, country) if landmark_only else hint
    elif scene_source == "wiki" and wiki_query:
        scene = _format_wiki_query(wiki_query, title, country, omit_country, landmark_only)
    elif scene_source == "auto":
        # Prefer explicit landmark field, then specific Wikimedia landmark query
        # (much lower incidental water-word rate than prose hints), then hint.
        if landmark and landmark.lower() != title.lower():
            if landmark_only:
                stripped = _strip_place_words(landmark, title, country)
                scene = stripped if stripped else landmark
            elif len(landmark.split()) >= 4:
                scene = landmark
            else:
                scene = f"{landmark} in {title}"
                if country and not omit_country:
                    scene = f"{scene}, {country}"
        elif wiki_query:
            scene = _format_wiki_query(wiki_query, title, country, omit_country, landmark_only)
        elif hint:
            scene = _strip_place_words(hint, title, country) if landmark_only else hint

    if not scene:
        if country and not omit_country:
            scene = f"an iconic view of {title} in {country}, focusing on its most recognizable architecture and surroundings"
        else:
            scene = f"an iconic view of {title}, focusing on its most recognizable architecture and surroundings"

    palette = PALETTE_DESCRIPTIONS.get(palette_mode, PALETTE_DESCRIPTIONS["natural"])
    return PROMPT_TEMPLATE.format(scene=scene, palette=palette).strip()


def call_cloudflare_flux(account_id, api_token, model, prompt, steps, max_retries=3):
    url = f"https://api.cloudflare.com/client/v4/accounts/{account_id}/ai/run/{model}"
    headers = {
        "Authorization": f"Bearer {api_token}",
        "Content-Type": "application/json",
    }
    payload = {
        "prompt": prompt,
        "steps": max(1, min(8, int(steps))),
    }

    for attempt in range(1, max_retries + 1):
        try:
            resp = requests.post(url, headers=headers, json=payload, timeout=90)
        except requests.RequestException as exc:
            if attempt == max_retries:
                raise RuntimeError(f"Network error after {max_retries} attempts: {exc}") from exc
            wait = 5 * (2 ** (attempt - 1))
            print(f"  Network hiccup ({exc}); retrying in {wait}s...")
            time.sleep(wait)
            continue

        if resp.status_code in (401, 403):
            raise SystemExit(
                f"Authentication failed (HTTP {resp.status_code}). "
                "Check CF_ACCOUNT_ID and CF_API_TOKEN (needs Workers AI permission)."
            )

        if resp.status_code == 429:
            body_low = resp.text.lower()
            if any(k in body_low for k in ("neuron", "daily", "quota", "allocation")):
                raise QuotaExhaustedError(f"Daily free-tier quota reached: {resp.text[:300]}")
            if attempt < max_retries:
                wait = 20 * attempt
                print(f"  Rate limited (429); retrying in {wait}s...")
                time.sleep(wait)
                continue
            raise QuotaExhaustedError(f"Repeated HTTP 429 responses: {resp.text[:300]}")

        if resp.status_code >= 500:
            if attempt == max_retries:
                raise RuntimeError(f"Cloudflare server error HTTP {resp.status_code}: {resp.text[:300]}")
            wait = 5 * (2 ** (attempt - 1))
            print(f"  Server error ({resp.status_code}); retrying in {wait}s...")
            time.sleep(wait)
            continue

        content_type = resp.headers.get("Content-Type", "").lower()
        if resp.status_code == 200 and content_type.startswith("image/"):
            return Image.open(io.BytesIO(resp.content)).convert("RGB")

        try:
            data = resp.json()
        except ValueError as exc:
            raise RuntimeError(f"Unexpected non-JSON response (HTTP {resp.status_code}): {resp.text[:300]}") from exc

        if not resp.ok or not data.get("success", True):
            err_text = json.dumps(data.get("errors", data))
            if any(k in err_text.lower() for k in ("neuron", "daily", "quota", "allocation", "limit exceeded")):
                raise QuotaExhaustedError(f"Quota exhausted: {err_text[:300]}")
            raise RuntimeError(f"API error (HTTP {resp.status_code}): {err_text[:300]}")

        result = data.get("result") or {}
        img_b64 = result.get("image")
        if not img_b64:
            raise RuntimeError(f"Missing result.image in response: {str(data)[:300]}")

        if "," in img_b64 and img_b64.startswith("data:"):
            img_b64 = img_b64.split(",", 1)[1]
        img_bytes = base64.b64decode(img_b64)
        return Image.open(io.BytesIO(img_bytes)).convert("RGB")


def draw_diamond(draw, cx, cy, r, fill, outline=None):
    pts = [(cx, cy - r), (cx + r, cy), (cx, cy + r), (cx - r, cy)]
    draw.polygon(pts, fill=fill, outline=outline)


def draw_deco_divider(draw, x1, x2, cy, s, center_scale=1.0):
    cx = (x1 + x2) / 2
    r_main = max(2, round(7 * s * center_scale))
    r_side = max(1, round(3.5 * s * center_scale))
    gap = round(16 * s * center_scale)
    side_off = round(20 * s * center_scale)
    left_end = max(x1, cx - side_off - gap)
    right_start = min(x2, cx + side_off + gap)
    lw = max(1, round(1.5 * s))

    if left_end > x1:
        draw.line((x1, cy, left_end, cy), fill=GOLD, width=lw)
    if x2 > right_start:
        draw.line((right_start, cy, x2, cy), fill=GOLD, width=lw)

    draw_diamond(draw, cx - side_off, cy, r_side, fill=GOLD)
    draw_diamond(draw, cx + side_off, cy, r_side, fill=GOLD)
    draw_diamond(draw, cx, cy, r_main, fill=GOLD)
    draw_diamond(draw, cx, cy, max(1, round(r_main * 0.42)), fill=CREAM_LIGHT)


def draw_compass_emblem(draw, cx, cy, r, s):
    draw.ellipse((cx - r, cy - r, cx + r, cy + r), fill=CREAM_LIGHT, outline=GOLD, width=max(1, round(2 * s)))
    inner = r * 0.78
    draw.ellipse((cx - inner, cy - inner, cx + inner, cy + inner), outline=TEAL, width=max(1, round(1 * s)))
    w_pt = r * 0.2
    p_long = r * 0.64
    draw.polygon([(cx, cy - p_long), (cx + w_pt, cy), (cx, cy + p_long), (cx - w_pt, cy)], fill=TEAL)
    draw.polygon([(cx - p_long, cy), (cx, cy - w_pt), (cx + p_long, cy), (cx, cy + w_pt)], fill=GOLD)
    draw_diamond(draw, cx, cy, r * 0.14, fill=CREAM_LIGHT)


def draw_postal_mark(draw, right_x, cy, r, s):
    cx = right_x - r
    draw.ellipse((cx - r, cy - r, cx + r, cy + r), outline=CREAM, width=max(1, round(1.5 * s)))
    ir = r * 0.74
    draw.ellipse((cx - ir, cy - ir, cx + ir, cy + ir), outline=CREAM, width=max(1, round(1 * s)))
    draw_diamond(draw, cx, cy, r * 0.25, fill=GOLD)

    wave_w = r * 1.9
    start_x = cx - r - wave_w - round(4 * s)
    end_x = cx - r - round(4 * s)
    for row in (-1.5, -0.5, 0.5, 1.5):
        base_y = cy + row * (r * 0.34)
        pts = []
        steps = 20
        for i in range(steps + 1):
            t = i / steps
            px = start_x + t * (end_x - start_x)
            py = base_y + math.sin(t * math.pi * 2.5) * (2.5 * s)
            pts.append((px, py))
        draw.line(pts, fill=CREAM, width=max(1, round(1.2 * s)))


def compose_art_deco_card(art_img, card_size, sans_bold_paths, header_text="", num_label=""):
    """Renders a clean Art Deco frame with no destination name, country, code, or coordinates."""
    cw, ch = card_size
    s = cw / 768.0
    pad = round(26 * s)
    g = round(6 * s)
    header_h = round(ch * (0.085 if header_text else 0.072))
    footer_h = round(ch * 0.095)

    canvas = Image.new("RGB", (cw, ch), CREAM)
    draw = ImageDraw.Draw(canvas)

    # Outer double Art Deco border
    fx1, fy1, fx2, fy2 = pad, pad, cw - pad, ch - pad
    draw.rounded_rectangle(
        (fx1, fy1, fx2, fy2),
        radius=round(18 * s),
        fill=TEAL,
        outline=TEAL_DARK,
        width=max(2, round(3 * s)),
    )
    draw.rounded_rectangle(
        (fx1 + g, fy1 + g, fx2 - g, fy2 - g),
        radius=round(14 * s),
        outline=GOLD,
        width=max(1, round(2 * s)),
    )

    # Inner artwork window (near-square on 4:5 cards to minimize cropping of 1024x1024 FLUX art)
    art_x1 = fx1 + round(14 * s)
    art_x2 = fx2 - round(14 * s)
    art_y1 = fy1 + header_h
    art_y2 = fy2 - footer_h
    art_w = art_x2 - art_x1
    art_h = art_y2 - art_y1

    fitted = ImageOps.fit(art_img, (art_w, art_h), method=Image.Resampling.LANCZOS, centering=(0.5, 0.5))
    canvas.paste(fitted, (art_x1, art_y1))

    # Double gold/cream frame around the artwork window
    draw.rectangle((art_x1, art_y1, art_x2, art_y2), outline=GOLD, width=max(1, round(2 * s)))
    draw.rectangle(
        (art_x1 - round(3 * s), art_y1 - round(3 * s), art_x2 + round(3 * s), art_y2 + round(3 * s)),
        outline=CREAM,
        width=max(1, round(1.5 * s)),
    )

    # --- HEADER (generic tagline or pure geometric Art Deco ornament) ---
    cx = cw / 2
    hcy = ((fy1 + g) + (art_y1 - round(3 * s))) / 2
    line_left = art_x1 + round(22 * s)
    line_right = art_x2 - round(22 * s)
    lw = max(1, round(1.5 * s))

    if header_text:
        tracking = 3.0 * s
        max_w = art_w - round(150 * s)
        hfont = fit_tracked_font(draw, header_text, sans_bold_paths, max_w, round(17 * s), tracking, round(10 * s))
        text_span = draw_tracked_centered_text(draw, cx, hcy, header_text, hfont, CREAM, tracking=tracking)
        half_gap = text_span / 2 + round(16 * s)
        if cx - half_gap > line_left:
            draw.line((line_left, hcy, cx - half_gap, hcy), fill=GOLD, width=lw)
            draw_diamond(draw, cx - half_gap, hcy, max(2, round(3.5 * s)), fill=GOLD)
        if line_right > cx + half_gap:
            draw.line((cx + half_gap, hcy, line_right, hcy), fill=GOLD, width=lw)
            draw_diamond(draw, cx + half_gap, hcy, max(2, round(3.5 * s)), fill=GOLD)
    else:
        draw_deco_divider(draw, line_left, line_right, hcy, s, center_scale=1.15)

    # --- FOOTER (compass emblem, geometric divider, postal cancellation mark) ---
    fcy = ((art_y2 + round(3 * s)) + (fy2 - g)) / 2
    draw_compass_emblem(draw, art_x1 + round(44 * s), fcy, round(24 * s), s)
    draw_postal_mark(draw, art_x2 - round(16 * s), fcy, round(20 * s), s)
    draw_deco_divider(draw, art_x1 + round(92 * s), art_x2 - round(122 * s), fcy, s, center_scale=1.0)

    # Optional bottom-right card number in cream outer margin (off by default)
    if num_label:
        num_font = load_font(sans_bold_paths, max(10, round(12 * s)))
        nb = draw.textbbox((0, 0), num_label, font=num_font)
        draw.text(
            (fx2 - (nb[2] - nb[0]) - round(8 * s), fy2 + (pad - (nb[3] - nb[1])) / 2 - nb[1]),
            num_label,
            font=num_font,
            fill=TEAL,
        )

    return canvas


def save_webp(img, path, quality):
    tmp = f"{path}.tmp"
    img.save(tmp, "WEBP", quality=quality, method=6)
    os.replace(tmp, path)


def main():
    parser = argparse.ArgumentParser(
        description="Batch-render spoiler-free WishYouWere hero cards via Cloudflare Workers AI."
    )
    parser.add_argument("--postcards-json", default=DEFAULT_POSTCARDS_JSON)
    parser.add_argument(
        "--wikimedia-json",
        default=DEFAULT_WIKIMEDIA_JSON,
        help="Optional postcards_wikimedia.json path for accurate landmark subjects.",
    )
    parser.add_argument("--output-dir", default=DEFAULT_OUTPUT_DIR)
    parser.add_argument("--model", default=DEFAULT_MODEL)
    parser.add_argument("--steps", type=int, default=4, help="Inference steps (1-8; 4 maximizes free daily quota).")
    parser.add_argument("--limit", type=int, default=None, help="Max new cards to generate in this run.")
    parser.add_argument("--start", type=int, default=1, help="1-based start index in postcards.json.")
    parser.add_argument("--end", type=int, default=None, help="1-based inclusive end index.")
    parser.add_argument("--delay", type=float, default=1.0, help="Seconds to pause between API calls.")
    parser.add_argument("--card-quality", type=int, default=82)
    parser.add_argument("--thumb-quality", type=int, default=72)
    parser.add_argument(
        "--scene-source",
        choices=("auto", "hint", "wiki", "title"),
        default="auto",
        help=(
            "'auto' (default) uses specific Wikimedia landmark queries (fewer water words) "
            "and falls back to postcards.json 'hint'; 'hint' uses spoiler-free prose hints; "
            "'wiki' uses Wikimedia queries or city/country; 'title' uses only city/country."
        ),
    )
    parser.add_argument(
        "--palette",
        choices=sorted(PALETTE_DESCRIPTIONS.keys()),
        default="natural",
        help="Color guidance for FLUX ('natural' avoids teal/blue water bias; 'warm-vintage' adds cohesive warmth).",
    )
    parser.add_argument(
        "--raw-only",
        action="store_true",
        help="Save clean full-bleed illustration with no border, frame, or ornaments.",
    )
    parser.add_argument(
        "--header-text",
        default="",
        help='Optional non-spoiler header text, e.g. "WISH YOU WERE HERE" (blank = pure ornament).',
    )
    parser.add_argument(
        "--show-number",
        action="store_true",
        help="Draw NO. 001/350 in the bottom-right margin (off by default to avoid alphabetical hints).",
    )
    parser.add_argument(
        "--omit-country",
        action="store_true",
        help="Never include country names in the AI prompt (reduces baked-in text risk further).",
    )
    parser.add_argument(
        "--landmark-only",
        action="store_true",
        help="Strip city & country words out of the AI prompt when a landmark/hint is available.",
    )
    parser.add_argument(
        "--overwrite",
        action="store_true",
        help="Regenerate cards even if the output .webp files already exist.",
    )
    parser.add_argument("--force", default=None, help="Regenerate one specific card ID even if it already exists.")
    parser.add_argument("--font-sans-bold", default=None, help="Optional custom .ttf/.otf font for --header-text/--show-number.")
    parser.add_argument("--dry-run", action="store_true", help="Verify JSON parsing & preview first 5 prompts.")
    args = parser.parse_args()

    if not os.path.exists(args.postcards_json):
        raise SystemExit(f"Error: {args.postcards_json} not found. Run this from the WishYouWere/ root directory.")

    with open(args.postcards_json, "r", encoding="utf-8") as f:
        postcards = extract_postcards(json.load(f))

    wiki_queries = {} if args.scene_source in ("hint", "title") else load_wikimedia_queries(args.wikimedia_json)

    total = len(postcards)
    card_size = detect_webp_size(DEFAULT_EXISTING_CARDS_DIR, (800, 1000))
    thumb_size = detect_webp_size(DEFAULT_EXISTING_THUMBS_DIR, (280, 350))

    cards_dir = os.path.join(args.output_dir, "cards")
    thumbs_dir = os.path.join(args.output_dir, "thumbs")
    os.makedirs(cards_dir, exist_ok=True)
    os.makedirs(thumbs_dir, exist_ok=True)

    sans_bold = ([args.font_sans_bold] if args.font_sans_bold else []) + SANS_BOLD_CANDIDATES
    header_text = args.header_text.strip().upper()

    print(f"Loaded {total} postcards ({len(wiki_queries)} specific Wikimedia queries) | card: {card_size} | thumb: {thumb_size}")
    print(
        f"Output: {args.output_dir} | model: {args.model} | steps: {args.steps} | "
        f"scene_source: {args.scene_source} | palette: {args.palette}"
    )
    if args.raw_only:
        print("Card style: raw full-bleed illustration (no frame or text)")
    else:
        extras = []
        if header_text:
            extras.append(f"header='{header_text}'")
        if args.show_number:
            extras.append("card number enabled")
        label = ", ".join(extras) if extras else "no text at all"
        print(f"Card style: Art Deco frame ({label}; no destination, country, or coordinates)")

    if args.dry_run:
        print("\n--- DRY RUN (preview up to 5 cards from --start, no API calls) ---")
        start_i = max(1, args.start)
        end_i = min(total, args.end) if args.end is not None else min(total, start_i + 4)
        for idx in range(start_i, end_i + 1):
            item = postcards[idx - 1]
            meta = parse_card_meta(item, idx, wiki_queries)
            print(f"\n[{idx}/{total}] id={meta['id']}")
            print(
                f"  title={meta['title']} | country={meta['country'] or '(none)'} | "
                f"wiki={meta['wiki_query'] or '(none)'}"
            )
            if meta["hint"]:
                print(f"  hint={meta['hint']}")
            print(
                "  prompt="
                + build_prompt(
                    meta,
                    omit_country=args.omit_country,
                    landmark_only=args.landmark_only,
                    palette_mode=args.palette,
                    scene_source=args.scene_source,
                )
            )
        return

    account_id = os.environ.get("CF_ACCOUNT_ID", "").strip()
    api_token = os.environ.get("CF_API_TOKEN", "").strip()
    if not account_id or not api_token:
        raise SystemExit("Error: Set CF_ACCOUNT_ID and CF_API_TOKEN environment variables first.")

    generated = 0
    skipped = 0
    failed = []
    end_idx = args.end if args.end is not None else total

    try:
        for idx, item in enumerate(postcards, start=1):
            if idx < args.start or idx > end_idx:
                continue

            meta = parse_card_meta(item, idx, wiki_queries)
            card_id = meta["id"]

            if args.force and card_id != args.force:
                continue

            card_path = os.path.join(cards_dir, f"{card_id}.webp")
            thumb_path = os.path.join(thumbs_dir, f"{card_id}.webp")

            if not args.force and not args.overwrite and os.path.exists(card_path) and os.path.exists(thumb_path):
                skipped += 1
                continue

            if args.limit is not None and generated >= args.limit:
                print(f"\nReached --limit {args.limit}. Stopping.")
                break

            prompt = build_prompt(
                meta,
                omit_country=args.omit_country,
                landmark_only=args.landmark_only,
                palette_mode=args.palette,
                scene_source=args.scene_source,
            )
            print(f"[{idx}/{total}] Generating {card_id}...")
            try:
                art_img = call_cloudflare_flux(account_id, api_token, args.model, prompt, args.steps)
                if args.raw_only:
                    final_card = ImageOps.fit(art_img, card_size, method=Image.Resampling.LANCZOS)
                else:
                    num_label = f"NO. {idx:03d}/{total}" if args.show_number else ""
                    final_card = compose_art_deco_card(
                        art_img,
                        card_size,
                        sans_bold,
                        header_text=header_text,
                        num_label=num_label,
                    )

                thumb = final_card.resize(thumb_size, Image.Resampling.LANCZOS)
                save_webp(final_card, card_path, args.card_quality)
                save_webp(thumb, thumb_path, args.thumb_quality)
                generated += 1
                print(f"  Saved {card_path} ({os.path.getsize(card_path) // 1024} KB)")
            except QuotaExhaustedError:
                raise
            except Exception as exc:
                print(f"  FAILED {card_id}: {exc}")
                failed.append((card_id, str(exc)))

            if args.delay > 0:
                time.sleep(args.delay)

    except QuotaExhaustedError as exc:
        print(f"\nStopped early — {exc}")
        print("Wait until after 00:00 UTC for the daily reset, then run the exact same command to resume.")

    remaining = sum(
        1
        for idx, item in enumerate(postcards, start=1)
        if not (
            os.path.exists(os.path.join(cards_dir, f"{parse_card_meta(item, idx, wiki_queries)['id']}.webp"))
            and os.path.exists(os.path.join(thumbs_dir, f"{parse_card_meta(item, idx, wiki_queries)['id']}.webp"))
        )
    )
    print(f"\nDone: generated={generated}, skipped={skipped}, failed={len(failed)}, remaining={remaining}")
    if failed:
        print("Failed IDs:")
        for cid, reason in failed:
            print(f"  - {cid}: {reason}")


if __name__ == "__main__":
    main()
