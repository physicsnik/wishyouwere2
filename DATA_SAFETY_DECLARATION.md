# Google Play Console Data Safety Form Declaration

Use this guide to complete the **Data Safety** questionnaire in Google Play Console for `com.xx.wishyouwere`:

## 1. Data Collection and Security
- **Does your app collect or share any of the required user data types?**  
  **Yes** (Optional Google Sign-In / Firebase Cloud Firestore for Cloud Backup, Live Online Rooms, and Daily Leaderboards; plus Advertising ID via Google AdMob SDK).
- **Is all of the user data collected by your app encrypted in transit?**  
  **Yes** (All Firebase, Wikimedia Commons, and AdMob network requests use HTTPS/TLS).
- **Do you provide a way for users to request that their data be deleted?**  
  **Yes** (Local data is deleted by clearing app storage or uninstalling; cloud account/backup deletion can be requested via `physicsnik@gmail.com`).

## 2. Data Types Collected & Shared

### Category: Personal Info (Name, User IDs)
- **Data Type:** Name (display name), User IDs (Firebase Auth UID)
- **Collected:** Yes (only if user opts in to Google Sign-In)
- **Shared:** No (display name is visible to other players in Online Rooms and Daily Leaderboards when user participates)
- **Ephemeral processing:** No
- **Required or Optional:** Optional (solo offline play requires no sign-in)
- **Purposes:** App functionality (Cloud Backup, Live Online Rooms, Daily Leaderboard), Account management

### Category: App Activity (In-App Game Progress & Scores)
- **Data Type:** Other actions (Passport stamps, daily scores, streak counts, multiplayer room scores)
- **Collected:** Yes (only if user opts in to Cloud Backup, Live Online Rooms, or Daily Leaderboard)
- **Shared:** No
- **Ephemeral processing:** No
- **Required or Optional:** Optional
- **Purposes:** App functionality

### Category: Device or Other IDs
- **Data Type:** Advertising ID
- **Collected:** Yes (by Google AdMob SDK)
- **Shared:** Yes (with Google AdMob for advertising)
- **Ephemeral processing:** No
- **Required or Optional:** Optional / Standard SDK behavior
- **Purposes:** Advertising or marketing

---

## 3. App Permissions Declaration
- `android.permission.INTERNET`: Required for Firebase Cloud Sync / Online Rooms / Daily Leaderboards, Wikimedia Commons Real Photos mode, and AdMob banners.
- `android.permission.ACCESS_NETWORK_STATE`: Required for checking network connectivity.
- `android.permission.POST_NOTIFICATIONS`: Optional runtime permission requested only when the user enables the local Daily Issue Reminder bell.
