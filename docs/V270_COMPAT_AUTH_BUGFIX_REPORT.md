# Zombie Survival 3D — Compatibility, Unified Auth & Bug Fix Report (v2.3.0 / code 4)

## 1. Root Cause Fixed: White Bar / White Window in Shop & Inventory
- **Root Cause Confirmed**: `SurvivalDarkColorScheme` in `Theme.kt` did not override `inverseSurface`, `inverseOnSurface`, or `inversePrimary`. Material 3 `darkColorScheme()` defaults `inverseSurface` to a bright off-white `#E6E1E5`, and `AppNavigation.kt` rendered a raw default `Snackbar(snackbarData = data)`. Every toast/error/purchase notification flashed as a bright white bar.
- **Complete Fix Implemented**:
  1. Overrode `inverseSurface = BunkerCardHigh`, `inverseOnSurface = TextPrimary`, `inversePrimary = EmeraldBio`, `surfaceTint = EmeraldBio`, and `scrim` in `Theme.kt`.
  2. Built unified dark `SurvivalFeedbackHost` & `SurvivalFeedbackBanner` (`ui/components/SurvivalFeedbackBanner.kt`) with severity-coded borders and icons (`SUCCESS`, `INFO`, `WARNING`, `ERROR`), bold title, concise reason text, optional **Retry** button, **Close** button, minimum `48.dp` touch targets, and full RTL/LTR support.
  3. Replaced the raw `Snackbar` in `AppNavigation.kt` with `SurvivalFeedbackHost`.
  4. Verified every `AlertDialog` across the project uses dark `containerColor = BunkerCardHigh`.

## 2. Truthful Atomic Purchase & Disconnect Safety Fixes
- **Bug Fixed (Premature Success Banner)**: When connected to the authoritative server, `buyWeapon`, `buyBackpack`, `buyEquipment`, `buyMedkit`, `buyGrenade`, and `buyAmmoBundle` previously flashed a green success message *before* the server confirmed the transaction. If the server rejected it, the player saw a misleading success followed by an error.
- **Fix**: Server-connected purchases now emit an `INFO` banner (`"جارٍ التحقق..."` / `"Verifying..."`). The real `SUCCESS` banner appears only on authoritative `tx_ok`. Rejections emit a clear dark `ERROR` banner with reason and a **Retry** button where appropriate.
- **Bug Fixed (Stuck Purchase Lock on Disconnect)**: Added `releaseAllPurchaseLocks()` when the WebSocket disconnects mid-purchase, preventing the Shop UI from remaining stuck disabled, and surfacing a dark `WARNING` banner with a **Retry** connect action.

## 3. Unified Multi-Provider Auth & Cross-Device Account Linking
- **Google Sign-In**: Real Credential Manager + Firebase Auth (existing, preserved).
- **Meta Facebook Login**: Real Meta SDK + server-side Graph API `debug_token` verification (existing, preserved; requires real Meta App ID / Client Token / App Secret).
- **Email & Password (NEW)**: Real Firebase Auth Sign-In, Create Account, Password Reset, and Email linking in `AuthManager.kt` & `AuthScreen.kt`.
- **Sign in with Apple (NEW)**: Real Firebase `OAuthProvider("apple.com")` sign-in & account linking wired in `AuthManager.kt`, `AuthScreen.kt`, and `AccountLinkingCard.kt`, plus honest fail-closed `auth_apple` server handler (`APPLE_NOT_CONFIGURED` / `APPLE_JWKS_REQUIRED`).
- **Guest Mode**: Local offline save (`LocalSaveStore.OFFLINE_USER_ID`) with clear label and a one-tap **Merge Local Guest Save** button in Settings once signed into a cloud account (never uses unprovisioned Firebase anonymous auth).
- **Cross-Device Link Codes (NEW)**: Secure 8-character single-use expiring Link Codes in `server/index.js` (`create_link_code` / `redeem_link_code`) stored SHA-256 hashed with `crypto.timingSafeEqual` verification, 10-minute TTL, and persisted `uidAliasIndex` so Android ↔ iOS or Google ↔ Apple accounts merge safely under the exact same immutable `Player ID` without duplicating currency/items or exposing `ageGroup`.

## 4. Android 7–17 Compatibility & Memory Hardening
- Verified `minSdk = 24` (Android 7.0), `targetSdk = 37`, `compileSdk = 37`, `versionCode = 4`, `versionName = "2.3.0"`.
- Verified **0** remaining unsafe `defaultDisplay` / `context.display` calls across the app (uses `DisplayManager.getDisplay(Display.DEFAULT_DISPLAY)`).
- **Bug Fixed (Low-RAM GLB Texture OOM Risk)**: Added `inJustDecodeBounds`, `1024px` max-dimension cap, `OutOfMemoryError` downsampling retry (`inSampleSize` 1 → 8), and guaranteed `bitmap.recycle()` in `GlbModelLoader.kt`.
- Added `verticalScroll` to both panes of `AuthScreen.kt` so small landscape phones (e.g. `360dp` height) never clip buttons.

## 5. Honest Scope Limits (Not Faked)
- **Physical device matrix (Android 7–17 & iPhones)**: Not tested on physical devices inside this cloud Linux container; verified via Robolectric/JVM unit tests, Node.js server tests, Gradle compilation, `zipalign`, `apksigner`, `aapt2`, and archive integrity checks.
- **iOS `.ipa` binary**: Cannot be built on Linux without macOS/Xcode. Delivered `docs/IOS_PORT_AND_AUTH_GUIDE.md` with the shared backend contract.
- **External OAuth Keys**: Real **Meta Facebook App ID/Secret/Client Token**, **Apple Service ID/Team ID/Key (`.p8`)**, and enabling **Email/Apple** providers in Firebase Console must be completed by the project owner.
- **Release Signing**: No production upload keystore (`my-upload-key.jks` + passwords) is configured in this environment, so `ZombieSurvival3D.apk` is aligned and signed with `debug.keystore` (`v1=true, v2=true, v3=true`).
