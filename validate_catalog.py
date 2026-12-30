from pathlib import Path
from PIL import Image, ImageOps

ASSETS = Path("app/src/main/assets")
SRC = Path("hero_drop")

for img_path in sorted(SRC.iterdir()):
    if img_path.suffix.lower() not in {".png", ".jpg", ".jpeg", ".webp"}:
        continue
    cid = img_path.stem
    im = Image.open(img_path).convert("RGB")
    card = ImageOps.fit(im, (800, 1000), method=Image.Resampling.LANCZOS)
    thumb = ImageOps.fit(im, (280, 350), method=Image.Resampling.LANCZOS)
    card.save(ASSETS / "cards" / f"{cid}.webp", "WEBP", quality=86, method=6)
    thumb.save(ASSETS / "thumbs" / f"{cid}.webp", "WEBP", quality=82, method=6)
    print(f"Replaced {cid}")