# Zombie Survival 3D

**Zombie Survival 3D** is an open-world 3D survival shooter built natively for Android (**Kotlin + Jetpack Compose + OpenGL ES 2.0 + Firebase Auth/Firestore**) with an authoritative **Node.js WebSocket multiplayer server** in `server/`.

> **Engine Status (Honest Report):** This build environment contains the Android SDK, Gradle, and Node.js — it does **not** have the Unity Editor or `.NET/mono` installed. Therefore, no fake C# stubs pretending to be Unity were created. All requested gameplay, progression, arsenal, equipment, offline, squad lobby, and server systems are implemented directly inside the real, executable Android + Node.js codebase.

## Implemented Systems

- **8 Chapters × 50 Stages = 400 Distinct Stages** (`CampaignCatalog` in `CampaignModels.kt`) with 9 varied objective types (`ELIMINATE`, `SCAVENGE`, `DEFEND`, `RESCUE`, `ACTIVATE`, `ESCAPE`, `PROTECT`, `REACH`, `BOSS_FIGHT`), mid-bosses every 5th stage, and **8 unique chapter finale bosses** (`BossArchetype`).
- **30 Open-World 3D Zones** across urban, forest, lab, military, hospital, industrial, village, desert, snow, coast, and restricted regions.
- **6 Playable Human Characters (3 Male + 3 Female)** (`FARES_TACTICAL`, `KAREEM_SWAT`, `OMAR_SCOUT`, `SALMA_SURVIVOR`, `NADA_RECON`, `CYBER_VANGUARD`/Layla) strictly separated from equipment icons with dedicated human bust avatars (`CharacterAvatarBadge`), **real-time OpenGL ES 2.0 360° 3D Turntable Viewer** (`CharacterPreviewSurface`) with live animation controls (`Idle`, `Walk`, `Run`, `Jump`, `Crouch`, `Aim`, `Shoot`, `Reload`), **Free Fire-style 360° body rotation**, and **Crouch (`الانحناء`)** stance (lowered eye height, reduced spread/recoil, stealth speed, HUD toggle).
- **11 Zombie Types** (`NORMAL`, `FAST`, `STRONG`, `EXPLOSIVE` Boomer, `BIOME`, `HAZARD`, `ARMORED`, `MUTANT`, `RANGED`, `GIANT`, `BOSS`) with live 3D preview inspection, `PATROL` AI, proximity/death explosions, pulsing amber warning rings, and 8 chapter finale bosses.
- **50-Weapon 3D Arsenal** across 7 weapon categories (`8 PISTOL`, `8 SMG`, `10 ASSAULT_RIFLE`, `6 SNIPER`, `6 SHOTGUN`, `6 HEAVY`, `6 SPECIAL`), each with procedural 3D weapon geometry (`WeaponMeshLibrary`), synthesized audio (`SoundEngine`), category filter chips in Shop/Upgrade, and exact 1:1 pricing parity in `server/index.js`.
- **9-Category Equipment Catalog** (`21` items across `HELMET`, `ARMOR`, `BACKPACK`, `BOOTS`, `MEDKIT`, `SURVIVAL`, `EXPLORATION`, `UTILITY`, `MISSION`) including Combat Boots, Assault Greaves, and Riot Shield Rig with real combat bonuses (max HP, damage reduction, movement speed, reload speed, backpack capacity).
- **Strict 2-Weapon Combat Loadout** (`Slot 1` & `Slot 2` only — a 3rd weapon cannot be equipped simultaneously) with active-slot swapping and simulation enforcement.
- **Non-Destructive Backpack Overflow Handling**: warns clearly when `used > capacity`, never auto-deletes player items, and includes explicit manual **Discard (-1)** buttons.
- **Solo Offline Mode & Safe Cloud Merge** (`LocalSaveStore`): play without login or internet using `SharedPreferences` + JSON persistence; automatically merges cleared stages, owned weapons, equipment, and upgrades cleanly with cloud saves on the next sign-in without duplicating stage rewards.
- **Authentication & Firebase**: Google Sign-In (`CredentialManager`), Meta **Facebook Login** (`com.facebook.android:facebook-login:19.0.1`), immutable `Player ID` (`ZS-XXXXXXXX`), Google↔Facebook account linking, live Firebase project (`gen-lang-client-0983327498`), and deployed zero-trust Firestore security rules (`firestore.rules`).
- **4-Slot Team Lobby & Multiplayer**: Firestore Real-Time rooms + authoritative Node.js WebSocket server (`server/index.js`) with max 4 players enforced, ready toggle, leader transfer, host-only kick, cancel invite, **zero zombies in PvP**, Player ID friend requests (send/accept/reject/remove), live presence (`ONLINE`/`OFFLINE`/`IN_ROOM`/`IN_MATCH`), offline invite rejection, and random Co-op / PvP 1v1 matchmaking queues.

## Project Structure

- `app/` — Native Android application (Kotlin, Jetpack Compose, OpenGL ES 2.0, Firebase Auth/Firestore).
- `server/` — Authoritative Node.js WebSocket server (`index.js`, `test/server.test.js`, `Dockerfile`, `render.yaml`, `DATABASE_SCHEMA.md`).
- `render.yaml` — Root Render Blueprint manifest pointing to `server/` (`plan: free` — `$0/month` default).
- `firestore.rules` — Deployed zero-trust Firestore security rules covering 400 stages, 50 weapons, 21 equipment items, and 2-weapon slots.

## Verification & Local Run

```bash
# Android unit tests + debug APK
./gradlew :app:testDebugUnitTest --tests com.example.GameSystemsUnitTest --tests com.example.ExampleRobolectricTest :app:assembleDebug --no-daemon

# Dedicated server (requires npm install for `ws`)
cd server && npm install && npm start
npm test
```

## One-Click Render Deployment (`wss://`)

1. Push/sync this repository to GitHub (`ZombieSurvival3D-Game`) using the AI Studio GitHub action button.
2. In **Render Dashboard → New → Blueprint**, select your `ZombieSurvival3D-Game` repository — Render automatically detects the root `render.yaml`.
3. Confirm the **Free (`$0/mo`)** plan (sleeps when idle; you may optionally upgrade to Starter `~$7/mo` for always-on hosting later).
4. Set `FACEBOOK_APP_ID` and `FACEBOOK_APP_SECRET` in Render Environment Variables if enabling Meta Facebook Login verification.
5. Copy the live service URL with `wss://` (e.g., `wss://zombie-survival-3d-server.onrender.com`) and paste it into the **Online** screen server field inside Zombie Survival 3D.

## External Setup Still Needed for Production

1. **Meta Facebook Login**: Configure your Meta App ID & Client Token in Android configuration and `FACEBOOK_APP_ID` / `FACEBOOK_APP_SECRET` on Render only (never commit secrets).
2. **Two-Device Live Testing**: Test cross-network Co-op/PvP/Squad Lobby between two physical Android devices once the live Render `wss://` URL is connected.
3. **Unity Port (Optional)**: Requires a local workstation with Unity Editor + Android Build Support.
