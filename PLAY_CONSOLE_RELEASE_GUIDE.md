# Google Play Console Release Guide — WishYouWere

Package ID: `com.xx.wishyouwere`  
Firebase Project ID: `gen-lang-client-0234186588`  
Current Release Version: `versionCode = 3`, `versionName = "1.2.0"` (`targetSdk = 36`, `minSdk = 26`)

---

## Step 1: Host Privacy Policy & Prepare Store Assets (Ready in Repo)

All store copy and graphics are already generated in this project:

- **App Icon (`512×512` PNG):** `play_store_assets/app_icon_512x512.png`
- **Feature Graphic (`1024×500` PNG):** `play_store_assets/feature_graphic_1024x500.png`
- **Privacy Policy HTML:** `docs/privacy-policy.html`
  - **Quickest free HTTPS hosting (GitHub Pages):** Push this repo to GitHub -> **Settings → Pages → Source: Deploy from branch (`main`, `/docs`)**. Your live URL will be:
    `https://<your-github-username>.github.io/<your-repo-name>/privacy-policy.html`
- **Store Listing Copy:** Copy directly from `PLAY_STORE_LISTING.md` (Title: `WishYouWere: Postcard Atlas`, 27/30 chars).
- **Data Safety & Permissions Answers:** Copy directly from `DATA_SAFETY_DECLARATION.md`.
- **Target Audience & Content Rating:** Select **13+** (do **not** check under-13 / Families program).
- **Phone Screenshots (`1080×1920` 9:16 PNG):**
  - `play_store_assets/screenshots/phone/01_home_daily_dispatch.png`
  - `play_store_assets/screenshots/phone/02_postcard_map_play.png`
  - `play_store_assets/screenshots/phone/03_reveal_compass_trivia.png`
- **7-inch & 10-inch Tablet Screenshots (`1920×1080` 16:9 PNG):**
  - `play_store_assets/screenshots/tablet/01_tablet_daily_play.png`
  - `play_store_assets/screenshots/tablet/02_tablet_passport_atlas.png`

---

## Step 2: Generate Upload Keystore & Signed `.aab`

> You can either use **AI Studio's Settings → Export AAB** flow, OR build locally with your own upload keystore:

1. Generate an upload keystore once (keep this file backed up safely — never commit it to Git):
   ```bash
   keytool -genkeypair -v -storetype PKCS12 \
     -keystore my-upload-key.jks \
     -alias upload \
     -keyalg RSA -keysize 2048 -validity 10000
   ```
2. Print your **Upload Key** SHA-1 and SHA-256 fingerprints:
   ```bash
   keytool -list -v -keystore my-upload-key.jks -alias upload
   ```
3. Build the signed Android App Bundle (`.aab`) using the existing `signingConfigs` in `app/build.gradle.kts`:
   ```bash
   export KEYSTORE_PATH="$(pwd)/my-upload-key.jks"
   export STORE_PASSWORD="<your-keystore-password>"
   export KEY_PASSWORD="<your-key-password>"
   ./gradlew :app:bundleRelease
   ```
   Output file: `app/build/outputs/bundle/release/app-release.aab`

---

## Step 3: Register Release SHA-1 / SHA-256 in Firebase (Required for Google Sign-In)

Currently `app/google-services.json` is registered only with the debug keystore SHA-1. For Google Sign-In (Cloud Backup, Live Online Rooms, Daily Leaderboard) to work on Google Play installs:

1. Upload your first `.aab` to an **Internal Testing** track in Google Play Console (this enables **Google Play App Signing**).
2. In Google Play Console, go to **Setup → App signing** and copy:
   - **App signing key certificate** → SHA-1 and SHA-256
   - **Upload key certificate** → SHA-1 and SHA-256
3. Open **Firebase Console** (`https://console.firebase.google.com/project/gen-lang-client-0234186588/settings/general`):
   - Under **Your apps → Android (`com.xx.wishyouwere`)**, click **Add fingerprint** and paste **all four** release fingerprints (Play App Signing SHA-1 & SHA-256 + Upload Key SHA-1 & SHA-256).
4. Click **Download `google-services.json`**, replace `app/google-services.json`, rebuild `app-release.aab`, and upload the updated bundle.

---

## Step 4: AdMob Production Switch (When Ready)

Before promoting from Internal Testing to Production, remember to swap the sample Google test IDs:
- `app/src/main/AndroidManifest.xml` (`com.google.android.gms.ads.APPLICATION_ID`)
- `app/src/main/java/com/xx/wishyouwere/ui/components/AdMobBanner.kt` (`adUnitId`)
- Add Google UMP consent if serving ads in the EEA/UK, and declare **"Yes, my app contains ads"** in Play Console.
