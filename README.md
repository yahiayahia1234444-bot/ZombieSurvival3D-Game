# Zombie Survival 3D

**Zombie Survival 3D** is an open-world 3D survival shooter built natively for Android (**Kotlin + Jetpack Compose + OpenGL ES 2.0 + Firebase Auth/Firestore**) with an optional authoritative **Node.js WebSocket multiplayer server** in `server/`.

> **Engine Status (Honest Report):** This build environment contains the Android SDK, Gradle, and Node.js — it does **not** have the Unity Editor or `.NET/mono` installed. Therefore, no fake C# stubs pretending to be Unity were created. All requested gameplay, progression, loadout, offline, and server systems are implemented directly inside the real, executable Android + Node.js codebase.

## Implemented Systems

- **8 Chapters × 50 Stages = 400 Distinct Stages** (`CampaignCatalog` in `CampaignModels.kt`) with 9 varied objective types (`ELIMINATE`, `SCAVENGE`, `DEFEND`, `RESCUE`, `ACTIVATE`, `ESCAPE`, `PROTECT`, `REACH`, `BOSS_FIGHT`), mid-bosses every 5th stage, and **8 unique chapter finale bosses** (`BossArchetype`).
- **30 Open-World 3D Zones** across urban, forest, lab, military, hospital, industrial, village, desert, snow, coast, and restricted regions.
- **6 Playable Characters** (male/female, military/civilian), **10 Zombie Types**, and **10 Weapons** with 5 rarity tiers and 8 categories.
- **Strict 2-Weapon Combat Loadout** (`Slot 1` & `Slot 2` only — a 3rd weapon cannot be equipped simultaneously) with active-slot swapping and simulation enforcement.
- **Non-Destructive Backpack Overflow Handling**: warns clearly when `used > capacity`, never auto-deletes player items, and includes explicit manual **Discard (-1)** buttons.
- **Solo Offline Mode & Safe Cloud Merge** (`LocalSaveStore`): play without login or internet using `SharedPreferences` + JSON persistence; automatically merges cleared stages, owned weapons, and upgrades cleanly with cloud saves on the next sign-in without duplicating stage rewards.
- **Authentication**: Google Sign-In (`CredentialManager`), Meta **Facebook Login** (`com.facebook.android:facebook-login:19.0.1`), immutable `Player ID` (`ZS-XXXXXXXX`), Google↔Facebook account linking, and server-side Meta Graph API token verification.
- **Co-op & PvP Multiplayer**: Firestore Real-Time rooms + dedicated WebSocket server (`server/index.js`) with **zero zombies in PvP**, Player ID friend requests (send/accept/reject/remove), live presence (`ONLINE`/`OFFLINE`/`IN_ROOM`/`IN_MATCH`), room invites (explicitly rejecting offline targets), and random Co-op / PvP 1v1 matchmaking queues.

## Project Structure

- `app/` — Native Android application (Kotlin, Jetpack Compose, OpenGL ES 2.0, Firebase Auth/Firestore).
- `server/` — Authoritative Node.js WebSocket server (`index.js`, `test/server.test.js`, `DATABASE_SCHEMA.md`).
- `firestore.rules` — Zero-trust Firestore security rules updated for 400 stages and 2-weapon slots.

## Verification & Local Run

```bash
# Android unit tests + debug APK
./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon

# Dedicated server (requires npm install for `ws`)
cd server && npm install && npm start
npm test
```

## External Setup Required for Live Production

1. **Meta Facebook Login**: Set your Meta App ID & Client Token in Android configuration and `FACEBOOK_APP_ID` / `FACEBOOK_APP_SECRET` on your server environment only (never commit secrets).
2. **Dedicated Server Hosting**: Deploy `server/` to Render / Fly.io and enter the live `wss://` endpoint in the Online screen for cross-network Friends & Matchmaking.
3. **Unity Port (Optional)**: Requires a local workstation with Unity Editor + Android Build Support.
