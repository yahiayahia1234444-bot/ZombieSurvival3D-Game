# Zombie Survival 3D — iOS Compatibility Assessment, Cross-Platform Backend & Auth Setup Guide

## 1. Honest Technical Assessment (Android vs iPhone / iOS)
- **Current engine**: Native **Android Kotlin + Jetpack Compose + OpenGL ES 2.0** (`minSdk 24` / Android 7.0 → `targetSdk 37`).
- **Can this codebase directly export an iOS `.ipa`?** **No.** Kotlin/Jetpack Compose UI and Android `android.opengl.GLES20` APIs do not compile natively to iOS. Furthermore, building, signing, and testing an iOS `.ipa` requires **macOS + Xcode + an Apple Developer account**, none of which exist in this Linux cloud build container.
- **What IS already 100% cross-platform ready**: The authoritative **Node.js WebSocket backend (`server/index.js`)**, **Firebase Auth / Firestore schema**, **immutable `Player ID` (`ZS-XXXXXXXX`)**, **economy/inventory validation**, **friends search**, and **one-time 8-character cross-device Link Codes** (`create_link_code` / `redeem_link_code`).
- An iPhone client (built in Swift/SwiftUI + Metal/SceneKit or ported to Unity/Godot) connects to the exact same server URL (`wss://zombie-survival-3d-server.onrender.com`) and shares the exact same account, purchases, weapons, backpack, friends, and stage progress with Android players.

---

## 2. Shared Cross-Platform WebSocket API Contract (`server/index.js`)

Connect via WebSocket (`wss://zombie-survival-3d-server.onrender.com`). All messages are JSON objects with a `type` field.

### Authentication & Cross-Device Account Linking
| Client → Server | Payload | Server → Client | Notes |
| --- | --- | --- | --- |
| `auth` | `{ uid, sessionToken?, displayName?, photoUrl?, providers?, selectedCharacter? }` | `auth_ok` | Resolves `uidAliasIndex` so linked devices always load the **same canonical `uid` & `Player ID`**. |
| `auth_facebook` | `{ accessToken, selectedCharacter? }` | `auth_ok` or `auth_error` | Verified server-side via Graph API `debug_token` using `FACEBOOK_APP_ID` & `FACEBOOK_APP_SECRET`. |
| `auth_apple` | `{ idToken }` | `auth_error` (`APPLE_NOT_CONFIGURED` / `APPLE_JWKS_REQUIRED`) | Fails closed until `APPLE_CLIENT_ID` and production RS256 Apple JWKS verification are enabled (or use Firebase `OAuthProvider("apple.com")`). |
| `link_facebook` | `{ accessToken }` | `account_linked` or `tx_rejected` | Binds Facebook to the active canonical `Player ID` (blocks duplicate binding). |
| `create_link_code` | `{}` | `link_code_created` `{ code, expiresAt, playerId }` | Crypto-random 8-char code stored SHA-256 hashed, 10-min TTL, single-use. |
| `redeem_link_code` | `{ code }` | `auth_ok` + `account_link_success` or `link_code_error` | Atomically merges inventories (union of weapons/equipment/clearedStages, non-duplicating `max` balances), binds secondary `uid` in `uidAliasIndex`, consumes code immediately. |

### Privacy Guarantee
- `ageGroup` is strictly private and **never** returned in `search_players_result`, `friends_update`, `room_snapshot`, or public payloads.

### Authoritative Economy & Purchases
Every purchase requires a unique `txId` (UUID). Replayed `txId` values return `{ type: "tx_ok", duplicate: true }`:
- `buy_weapon`, `buy_equipment`, `buy_backpack`, `buy_supply`, `buy_ammo`, `upgrade_weapon`, `sell_gem`
- `restore_inventory`, `sync_inventory`

---

## 3. External Credentials & Setup Checklist (Required From Project Owner)

> Never place server secrets inside Android/iOS client code or commit `.env` files.

### A. Google Sign-In (Android & iOS)
1. Open **Firebase Console → Authentication → Sign-in method → Google → Enable**.
2. Add your Android **SHA-1 / SHA-256** fingerprints for release signing and download `google-services.json` (Android) and `GoogleService-Info.plist` (iOS).
3. On iOS, add `REVERSED_CLIENT_ID` URL scheme in Xcode `Info.plist`.

### B. Meta Facebook Login
1. Create app in **Meta Developers Console**, enable **Facebook Login**.
2. Android resources (`res/values/strings.xml`): `facebook_app_id`, `facebook_client_token`, `fb_login_protocol_scheme`.
3. Server environment (`server/.env` / Render Dashboard): `FACEBOOK_APP_ID`, `FACEBOOK_APP_SECRET`.
4. Enable **Facebook** in Firebase Console with the same App ID & App Secret.

### C. Email & Password
1. Open **Firebase Console → Authentication → Sign-in method → Email/Password → Enable**.
2. Already wired in Android `AuthManager.kt` & `AuthScreen.kt` (Sign In, Create Account, Password Reset, and Account Linking).

### D. Sign in with Apple (Android & iOS)
1. Enroll in **Apple Developer Program**.
2. Create an **App ID** with **Sign in with Apple** enabled (iOS), and a **Services ID** + **Sign in with Apple Key (`.p8`)** for web/Android OAuth.
3. Open **Firebase Console → Authentication → Sign-in method → Apple → Enable** and fill in Service ID, Team ID, Key ID, and Private Key (`.p8`).
4. On the Node server (`server/.env`), configure:
   ```
   APPLE_CLIENT_ID=<your-services-id>
   APPLE_TEAM_ID=<your-10-char-team-id>
   APPLE_KEY_ID=<your-10-char-key-id>
   APPLE_PRIVATE_KEY=<your-p8-key-pem>
   ```
5. Note: When using **Firebase Apple OAuth (`OAuthProvider("apple.com")`)** on iOS or Android, Firebase verifies Apple's signature directly and issues a Firebase UID; players then link their Android/iPhone sessions using the built-in 8-character **Link Code**!

---

## 4. Recommended iOS Client Port Roadmap
1. Reuse all 3D `.glb` assets from `app/src/main/assets/` (standard glTF 2.0 binary loads in RealityKit / SceneKit / Unity / Godot).
2. Map Android screens (`AuthScreen`, `HomeScreen`, `ShopAndUpgradeScreen`, `InventoryAndCraftScreen`, `OnlineScreen`, `SettingsAndAchievementsScreen`, `GameHudScreen`) to SwiftUI with iOS Safe Area insets and landscape orientation.
3. Implement `URLSessionWebSocketTask` against the exact JSON contract in Section 2 above.
4. Use Apple **Keychain** for session token persistence and **AVAudioEngine** for SFX/music.
5. Submit via **Xcode → Archive → App Store Connect / TestFlight** on macOS.
