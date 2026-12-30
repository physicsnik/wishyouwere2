#!/usr/bin/env python3
"""
Pre-download real Wikimedia Commons photos for WishYouWere's Real Photos mode.

Optional offline bundling tool:
  python3 scripts/fetch_wikimedia_commons.py --limit 10

Requires:
  pip install pillow requests

What it does:
  1. Reads app/src/main/assets/postcards_wikimedia.json
  2. Queries Wikimedia Commons MediaWiki API (search + optional geosearch fallback)
  3. Filters for real JPEG/PNG/WebP photos under CC0 / Public Domain / CC BY / CC BY-SA
  4. Downloads the best-fitting candidate, center-crops to 4:5 (1080x1350),
     strips EXIF/GPS metadata, and writes WebP files to:
       app/src/main/assets/cards_real/<id>.webp
       app/src/main/assets/thumbs_real/<id>.webp
  5. Writes verified artist, license, and sourcePageUrl back into postcards_wikimedia.json
"""
import argparse
import html
import json
import os
import re
import sys
import time
from io import BytesIO
from urllib.parse import quote

try:
    import requests
    from PIL import Image, ImageOps
except ImportError:
    print("Install dependencies first: pip install requests pillow", file=sys.stderr)
    sys.exit(1)

USER_AGENT = "WishYouWereAssetBundler/1.1 (https://wishyouwere.app; postcard-game)"
API_ENDPOINT = "https://commons.wikimedia.org/w/api.php"
EXCLUDED_TOKENS = {
    "map", "locator", "logo", "flag", "coat of arms", "coat_of_arms", "diagram",
    "chart", "graph", "plan", "stamp", "seal", "icon", "signature", "plaque",
    "poster", "banner", "engraving", "manuscript", "screenshot", "blueprint",
    "postcard", "coin", "medal", "ticket", "route", "subway", "metro", "bus_line",
    "wikimedia", "wikipedia", "pdf", "drawing", "sketch", "painting",
}


def strip_html(raw: str) -> str:
    txt = html.unescape(re.sub(r"<[^>]+>", "", raw or ""))
    return re.sub(r"\s+", " ", txt).strip()


def allowed_license(name: str) -> bool:
    low = (name or "").lower()
    return any(k in low for k in ("cc0", "public domain", "cc by", "cc-by")) or low == "pd"


def query_commons(session, params, extra_exclude):
    resp = session.get(API_ENDPOINT, params=params, timeout=15)
    resp.raise_for_status()
    pages = resp.json().get("query", {}).get("pages", [])
    excludes = EXCLUDED_TOKENS | {k.lower() for k in extra_exclude}
    candidates = []
    for p in pages:
        title = p.get("title", "")
        if any(tok in title.lower() for tok in excludes):
            continue
        infos = p.get("imageinfo") or []
        if not infos:
            continue
        info = infos[0]
        if info.get("mime", "").lower() not in {"image/jpeg", "image/png", "image/webp"}:
            continue
        w, h = info.get("width", 0), info.get("height", 0)
        if w < 800 or h < 600:
            continue
        ratio = w / h
        if not (0.45 <= ratio <= 2.1):
            continue
        ext = info.get("extmetadata", {})
        lic = strip_html(ext.get("LicenseShortName", {}).get("value", ""))
        if not allowed_license(lic):
            continue
        artist = strip_html(ext.get("Artist", {}).get("value", "")) or "Wikimedia Commons contributor"
        url = info.get("thumburl") or info.get("url")
        if not url:
            continue
        candidates.append({
            "title": title,
            "url": url,
            "pageUrl": info.get("descriptionurl", "https://commons.wikimedia.org"),
            "artist": artist[:80],
            "license": lic,
            "score": abs(ratio - 0.8),
        })
    return sorted(candidates, key=lambda c: c["score"])


def crop_to_4_5_no_exif(img_bytes: bytes, target_w=1080, target_h=1350) -> Image.Image:
    with Image.open(BytesIO(img_bytes)) as im:
        im = ImageOps.exif_transpose(im).convert("RGB")
        # Rebuild clean pixel buffer so zero EXIF/GPS metadata carries over
        clean = Image.new("RGB", im.size)
        clean.paste(im)
        return ImageOps.fit(clean, (target_w, target_h), method=Image.Resampling.LANCZOS)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--catalog", default="app/src/main/assets/postcards_wikimedia.json")
    parser.add_argument("--cards-dir", default="app/src/main/assets/cards_real")
    parser.add_argument("--thumbs-dir", default="app/src/main/assets/thumbs_real")
    parser.add_argument("--limit", type=int, default=0, help="0 = all cards")
    parser.add_argument("--delay", type=float, default=1.0, help="Seconds between API requests")
    args = parser.parse_args()

    os.makedirs(args.cards_dir, exist_ok=True)
    os.makedirs(args.thumbs_dir, exist_ok=True)

    with open(args.catalog, "r", encoding="utf-8") as f:
        catalog = json.load(f)

    session = requests.Session()
    session.headers.update({"User-Agent": USER_AGENT})

    cards = catalog["cards"]
    if args.limit > 0:
        cards = cards[: args.limit]

    ok = 0
    for card in cards:
        cid = card["id"]
        qspec = card.get("wikimediaQuery", {})
        search_q = f"filetype:bitmap {qspec.get('searchQuery', card['city'])}"
        params = {
            "action": "query",
            "format": "json",
            "formatversion": "2",
            "generator": "search",
            "gsrnamespace": "6",
            "gsrlimit": "15",
            "gsrsearch": search_q,
            "prop": "imageinfo",
            "iiprop": "url|size|mime|extmetadata",
            "iiurlwidth": "1200",
        }
        cands = query_commons(session, params, qspec.get("excludeKeywords", []))
        if not cands:
            geo_params = {
                "action": "query",
                "format": "json",
                "formatversion": "2",
                "generator": "geosearch",
                "ggscoord": f"{card['lat']:.5f}|{card['lon']:.5f}",
                "ggsradius": str(qspec.get("geoRadiusMeters", 3000)),
                "ggslimit": "15",
                "ggsnamespace": "6",
                "prop": "imageinfo",
                "iiprop": "url|size|mime|extmetadata",
                "iiurlwidth": "1200",
            }
            cands = query_commons(session, geo_params, qspec.get("excludeKeywords", []))

        if not cands:
            print(f"[SKIP] {cid}: no suitable CC/PD image found")
            continue

        chosen = cands[0]
        print(f"[GET ] {cid} -> {chosen['title']} ({chosen['license']})")
        img_resp = session.get(chosen["url"], timeout=20)
        img_resp.raise_for_status()
        full_img = crop_to_4_5_no_exif(img_resp.content, 1080, 1350)
        thumb_img = full_img.resize((280, 350), Image.Resampling.LANCZOS)

        full_path = os.path.join(args.cards_dir, f"{cid}.webp")
        thumb_path = os.path.join(args.thumbs_dir, f"{cid}.webp")
        full_img.save(full_path, "WEBP", quality=82, method=6)
        thumb_img.save(thumb_path, "WEBP", quality=80, method=6)

        card["attribution"] = f"{chosen['artist']} ({chosen['title'].removeprefix('File:')})"
        card["license"] = chosen["license"]
        card["sourcePageUrl"] = chosen["pageUrl"]
        ok += 1
        time.sleep(args.delay)

    with open(args.catalog, "w", encoding="utf-8") as f:
        json.dump(catalog, f, indent=2, ensure_ascii=False)

    print(f"Done: bundled {ok}/{len(cards)} real photos offline into {args.cards_dir}/")


if __name__ == "__main__":
    main()
