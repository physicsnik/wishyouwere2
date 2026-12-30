WishYouWere — 2 Replacement Hero Cards & Cleaned 300-Card Catalog
=================================================================

Replaces the 2 duplicate locations while keeping 300 unique cards:
  1. tn-tunis-01           -> tn-el-jem-01      (El Jem, Mahdia, Tunisia — Issue #6)
  2. us-savannah-river-01  -> us-yellowstone-01 (Yellowstone, Wyoming, United States)

Contents:
  - cards/tn-el-jem-01.webp         (800x1000 WebP)
  - thumbs/tn-el-jem-01.webp        (280x350 WebP)
  - originals/tn-el-jem-01.jpg      (895x1120 JPEG)
  - cards/us-yellowstone-01.webp    (800x1000 WebP)
  - thumbs/us-yellowstone-01.webp   (280x350 WebP)
  - originals/us-yellowstone-01.jpg (895x1120 JPEG)
  - postcards.json                  (Cleaned 300-card catalog: 0 duplicates, 0 hint spoilers)
  - daily_schedule.json             (Updated 50-issue schedule: Issue #6 -> tn-el-jem-01)
  - manifest.json                   (Updated 300-card asset manifest with SHA-256 checksums)

Drop-in Install Steps:
  1. Copy cards/*.webp   -> WishYouWere/app/src/main/assets/cards/
  2. Copy thumbs/*.webp  -> WishYouWere/app/src/main/assets/thumbs/
  3. Copy postcards.json & daily_schedule.json -> WishYouWere/app/src/main/assets/
  4. (Optional cleanup) Delete the 2 replaced duplicate files:
       app/src/main/assets/cards/tn-tunis-01.webp
       app/src/main/assets/thumbs/tn-tunis-01.webp
       app/src/main/assets/cards/us-savannah-river-01.webp
       app/src/main/assets/thumbs/us-savannah-river-01.webp
  5. Run `python3 scripts/validate_catalog.py` to verify all 300 cards & 50 daily issues.
