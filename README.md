# WishYouWere (Android)

A daily postcard geography game built in Kotlin & Jetpack Compose featuring **two playable modes** over a Natural Earth vintage world atlas:

1. **Cartoon Postcards (100% offline)** — 350 bundled vintage travel-poster illustrations (all AI-illustrated hero cards spanning 6 continents) in `assets/cards/*.webp` and `assets/thumbs/*.webp`.
2. **Real Photos (Wikimedia Commons)** — Queries the official Wikimedia Commons MediaWiki API (`https://commons.wikimedia.org/w/api.php`) on-device for Creative Commons / Public Domain landmark photography, filters out maps/diagrams/signs, caches downloaded photos locally for offline replay & Album viewing, lets you cycle alternate photos, and displays full photographer + license attribution with a link back to the Commons file page.

## Included Assets
- `app/src/main/assets/world_map.webp` — Natural Earth equirectangular atlas (`4320 × 1740`, bounds `lon -180..180`, `lat -60..85`).
- `app/src/main/assets/cards/` — 350 illustrated WebP postcards (`800 × 1000`).
- `app/src/main/assets/thumbs/` — 350 album thumbnails (`280 × 350`).
- `app/src/main/assets/postcards.json` — Cartoon catalog (350 cards).
- `app/src/main/assets/postcards_wikimedia.json` — Real-photo destination catalog & Wikimedia Commons query specs.
- `app/src/main/assets/daily_schedule.json` — 70 unique daily issues (`2026-12-25` to `2027-03-04`, 5 cards/issue, covering all 350 postcards with zero repeats; deterministic fallback rotation for later dates).

## Opening in Android Studio
1. Unzip `WishYouWere-Android.zip` and open the `WishYouWere/` folder in **Android Studio** (Ladybug or newer recommended).
2. Let Gradle sync (AGP `8.7.3`, Kotlin `2.0.21`, Gradle `8.9`, `compileSdk 35`, `minSdk 26`).
3. Run on an emulator or Android phone.
   - **Cartoons** works immediately with no network required.
   - **Real Photos** uses `INTERNET` permission to fetch licensed Wikimedia Commons images and cache them inside app storage (`filesDir/wikimedia_cache/`).

*(Note: No binary `gradlew` jar is committed in this archive; Android Studio automatically provisions Gradle using `gradle/wrapper/gradle-wrapper.properties` on sync.)*

## Optional: Pre-bundle Wikimedia Commons Photos Offline
If you want **Real Photos mode** to also ship offline inside your APK without network fetches, run the included script on a machine with internet access:

```bash
pip install requests pillow
python3 scripts/fetch_wikimedia_commons.py
```

The app automatically checks `assets/cards_real/<id>.webp` first before querying Wikimedia Commons live. The script center-crops each photo to `4:5` (`1080 × 1350`), strips EXIF/GPS metadata, exports WebP thumbnails, and writes verified artist/license credits back into `postcards_wikimedia.json`.

## Validation
```bash
python3 scripts/validate_catalog.py
```

## Licensing & Attribution Notes
- **Atlas data:** Derived from Natural Earth (`naturalearth_lowres`, public domain).
- **Cartoon postcards:** Original vector artwork generated for this project.
- **Wikimedia Commons photos:** Fetched dynamically per-file under Creative Commons (`CC BY`, `CC BY-SA`, `CC0`) or Public Domain licenses; attribution and Commons links are shown on the revealed postcard back and in the Album detail view.
