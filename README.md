<div align="center">

<img src="play_store_assets/feature_graphic_1024x500.png" alt="WishYouWere: Postcard Geography Atlas" width="100%" />

# WishYouWere: Postcard Atlas

**A vintage postcard geography game for Android built with Kotlin & Jetpack Compose.**  
Pin 500 illustrated travel posters and 500 live Wikimedia Commons landmark destinations on a Natural Earth world atlas.

[![Platform](https://img.shields.io/badge/Android-API%2026--36-2D5A52?style=for-the-badge&logo=android&logoColor=white)](https://play.google.com/store/apps/details?id=com.xx.wishyouwere)
[![Kotlin](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-B94B38?style=for-the-badge&logo=kotlin&logoColor=white)](https://developer.android.com/compose)
[![Version](https://img.shields.io/badge/Version-6.0-C58A2B?style=for-the-badge)](app/build.gradle.kts)
[![Offline](https://img.shields.io/badge/Solo%20Play-100%25%20Offline-4F7A8A?style=for-the-badge)](#two-playable-modes)

[Download on Google Play](https://play.google.com/store/apps/details?id=com.xx.wishyouwere) · [GitHub Pages Site (`index.html`)](index.html) · [Privacy Policy](privacy_policy.html) · [Terms of Service](terms_of_service.html) · [Release Guide](PLAY_CONSOLE_RELEASE_GUIDE.md)

</div>

---

## Screenshots

### Phone Experience
| Daily Dispatch Home | Interactive Atlas & Pin Drop | Postmark Reveal & Bonus Trivia |
| :---: | :---: | :---: |
| <img src="play_store_assets/screenshots/phone/01_home_daily_dispatch.png" width="230" alt="Daily Dispatch Home" /> | <img src="play_store_assets/screenshots/phone/02_postcard_map_play.png" width="230" alt="Interactive Atlas Play" /> | <img src="play_store_assets/screenshots/phone/03_reveal_compass_trivia.png" width="230" alt="Reveal Compass & Trivia" /> |

### Tablet & Landscape Split View
| Side-by-Side Split Play | Traveler's Passport & Footprint Atlas |
| :---: | :---: |
| <img src="play_store_assets/screenshots/tablet/01_tablet_daily_play.png" width="380" alt="Tablet Split Play View" /> | <img src="play_store_assets/screenshots/tablet/02_tablet_passport_atlas.png" width="380" alt="Tablet Passport Atlas" /> |

---

## Two Playable Modes

1. **Cartoon Postcards (100% Offline)** — 500 bundled vintage travel-poster illustrations spanning 6 continents (`app/src/main/assets/cards/*.webp` and `thumbs/*.webp`). Works immediately with zero network or sign-in required.
2. **Real Photos (Wikimedia Commons)** — Fetches Creative Commons & Public Domain landmark photography on-device via the Wikimedia Commons API, prefetches the upcoming card silently, lets you cycle alternate photos, caches locally for offline replay, and displays full photographer + license attribution.

---

## Key Features (v6.0)

- **Daily Dispatch & Streak-Safe Archive Calendar** — Play a unique 5-card issue every day with Streak Freezes, or replay missed issues from the Archive Calendar without affecting today's streak.
- **Popularity-Weighted Decks & Destination Mix** — Iconic destinations appear earlier and more often, with a quick toggle between **Classic Hits**, **Balanced**, and **Hidden Gems** in Practice and Survival.
- **Seasonal Stamp Collections & Passport Seals** — Complete 4 curated collections (**Winter Lights**, **Mediterranean Summer**, **Ancient Wonders**, **Tropical Horizons**) to earn limited-edition Passport Seals.
- **Weakest-Cards & Missed-Region Drill** — One-tap training deck built from your lowest-scoring stamps and toughest continent.
- **Color-Coded World Footprint Map** — Every stamped destination lights up on your Passport Atlas by accuracy (`900+` Forest Green, `650–899` Amber Gold, `<650` Terracotta).
- **Rich Solo & Challenge Modes** — Survival Fuel (`15,000 km` tank + bullseye fuel refills), 60-second Speed Run, Weekly Global Tournaments, Journey Expeditions, Themed Packs, no-clue Expert Mode (`+20%`), and `+100 pt` Postcard Secrets Trivia.
- **Multiplayer & Social** — Live Online 4-digit PIN Rooms with real-time emoji reactions (`🎯 🧭 😅 🔥 ✈️ 👏`), local Pass & Play, shareable 6-character Duel Seeds, and a Custom Postcard Creator (`wishyouwere://` deep links).
- **Adaptive UX & Polish** — Seamless portrait ↔ landscape Split Play View without losing progress, tactile haptics (pin drop, stamp press, bullseye confirm, low-fuel alert), Home Screen Streak Widget, 4 vintage color themes, and optional Google Sign-In Cloud Backup.

---

## Tech Stack & Project Structure

- **UI & Architecture:** Kotlin, Jetpack Compose, Material 3, ViewModel + StateFlow, custom Canvas world atlas & brass compass, adaptive `BoxWithConstraints` split layouts.
- **Cloud & Auth (Optional):** Firebase Authentication (Google Sign-In via Jetpack Credential Manager) and Cloud Firestore with zero-trust `firestore.rules`.
- **Assets & Data:** Natural Earth equirectangular atlas (`world_map.webp`), `postcards.json` (500 cartoon cards), `postcards_wikimedia.json` (500 real-photo destinations), and `daily_schedule.json` (100 unique daily issues).

```text
├── app/src/main/
│   ├── assets/                 # World atlas, 500 WebP cards/thumbs, JSON catalogs
│   └── java/com/xx/wishyouwere/
│       ├── auth/               # Optional Google Sign-In via Credential Manager
│       ├── data/               # Repositories, Storage, Cloud Sync, Online Rooms, Wikimedia
│       ├── game/               # GeoMath, Scoring, Trivia, Weekly Tournament, Survival Rules
│       ├── notifications/      # Opt-in Daily Reminder alarm & receiver
│       ├── ui/                 # Home, Play (portrait + split), Album, Online Rooms, Custom Creator
│       └── widget/             # Home Screen Streak & Daily Stamp Widget
├── index.html                  # GitHub Pages landing page (deploy from root `/`)
├── privacy_policy.html         # Privacy Policy page
├── terms_of_service.html       # Terms of Service page
├── play_store_assets/          # Icon, feature graphic, and phone/tablet screenshots
└── firestore.rules             # Zero-trust Firestore security rules
```

---

## Building & Testing

1. Open the project folder in **Android Studio** (Ladybug or newer) and let Gradle sync (`compileSdk 36`, `targetSdk 36`, `minSdk 26`, Java 17).
2. Run unit tests:
   ```bash
   ./gradlew :app:testDebugUnitTest
   ```
3. Build a debug APK:
   ```bash
   ./gradlew :app:assembleDebug
   ```
4. Validate postcard catalogs:
   ```bash
   python3 scripts/validate_catalog.py
   ```

### Publishing the GitHub Pages Home Page
In your GitHub repository settings, go to **Settings → Pages → Build and deployment → Source: Deploy from a branch**, select **`main`** and folder **`/ (root)`**, and save. Your live site will serve `index.html`, `privacy_policy.html`, `terms_of_service.html`, and all app graphics directly from the root.

---

## Optional: Pre-bundle Wikimedia Commons Photos Offline

```bash
pip install requests pillow
python3 scripts/fetch_wikimedia_commons.py
```

The app checks `assets/cards_real/<id>.webp` first before querying Wikimedia Commons live.

---

## Licensing & Attribution

- **Atlas data:** Derived from [Natural Earth](https://www.naturalearthdata.com/) (Public Domain).
- **Cartoon postcards:** Original vintage travel-poster illustrations created for WishYouWere.
- **Wikimedia Commons photos:** Fetched dynamically under Creative Commons (`CC BY`, `CC BY-SA`, `CC0`) or Public Domain licenses, with photographer credit and Commons source links displayed on every card.
- **Support:** `physicsnik@gmail.com`
