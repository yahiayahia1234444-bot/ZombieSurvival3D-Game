# Zombie Survival 3D

**Zombie Survival 3D** (`v2.3.0`, `versionCode = 4`) is an open-world 3D survival shooter built natively for Android (**Kotlin + Jetpack Compose + OpenGL ES 2.0 + Firebase Auth/Firestore**) with an authoritative **Node.js WebSocket multiplayer server** in `server/`.

> **Engine Status (Honest Report):** This build environment contains the Android SDK, Gradle, and Node.js — it does **not** have the Unity Editor or `.NET/mono` installed. All gameplay, progression, arsenal, backpack, character, weapon-attachment, login/profile, and multiplayer systems run natively in Android + Node.js.

## What's New in v2.3.0 (`versionCode = 4`)

- **Save Persistence & Anti-Wipe Protection (Priority 1)**:
  - Fixed the root cause of disappearing purchased weapons and progress: added the 5 missing characters (`BILAL_PILOT`, `FARAH_BIOCHEM`, `ADEL_BREACHER`, `NOUR_SHARPSHOOTER`, `SAMI_HAZMAT` — all **20 characters**) and `'FR'` language to both `firestore.rules` and `server/index.js`.
  - Synced `weaponBagOrder`, `loadoutModifiedAt`, `foodRations`, `waterBottles`, `graphicsTier`, `saveVersion`, `profileCompleted`, `ageGroup` (strictly private to owner), and `operationLog` (last 40 operations) across local save, Firestore, and WebSocket server.
  - Added `backup_profile_` atomic fallback recovery in `LocalSaveStore` (auto-recovers corrupted JSON), anti-wipe guard preventing starter saves from overwriting established profiles, and atomic `state.json.bak` recovery in `server/index.js`.
  - Updated `buyWeapon` to update `primaryWeaponSlot`, `secondaryWeaponSlot`, `activeSlot`, `weaponBagOrder`, `loadoutModifiedAt`, and `operationLog` atomically.
- **Free Fire-Style 7-Section Backpack (Priority 2)**:
  - Rebuilt `InventoryAndCraftScreen.kt` (modularized with `InventoryAndCraftSections.kt`) into 7 dedicated sections: **Weapons**, **Ammo**, **Grenades**, **Food & Water**, **Tools & Equipment**, **Materials & Resources** (incl. `RARE_PARTS`), and **Medical Items** (+ Rare Treasures gallery).
  - Features segmented capacity & weight bar (`totalBagWeightKg()`), overflow warning & hard block, long-press drag-and-drop to Slot 1/2, `1↔2` swap, ▲/▼ persisted weapon reorder, Mag vs Reserve ammo breakdown, Split/Drop quantity dialogs, Use buttons for Food/Water/Medkits, AR/EN/FR RTL layout, and live Crafting Bench.
- **Distinct 3D Characters, Bone-Attached Weapons & Zombies (Priorities 3–5)**:
  - Added `CharacterRigAndWeaponAttachment.kt`: exact hierarchical bone-attachment math matching `drawGlbPartAroundPivot`, raising arms forward (`armRightPitchDeg -35°..-128°`) and locking ALL **50 weapons** directly inside the right-hand palm socket with two-hand foregrip inward yaw, recoil kickback, reload dip, and exact muzzle tip alignment.
  - Added distinct 3D headgear, back props, pauldrons, visors/eyes, scarves, and knee pads for all **20 characters** (not just recolors) across both in-game `ZombieGlRenderer` and the live 3D `CharacterPreviewSurface`.
  - Upgraded `drawFallenZombie` to animate full GLB zombie parts collapsing flat upon death.
- **Free Fire-Style First-Time Login & Private Profile Setup**:
  - Added `ProfileSetupScreen.kt` (live 3D character preview, nickname input, private age-bracket selector, 20-character picker); returning accounts skip setup and restore cloud progress.
  - `ageGroup` is strictly private (never exposed in `OnlineRoom`, `RoomPlayerState`, or friend/room broadcasts).

## Core Systems Preserved

- **8 Chapters × 50 Stages = 400 Playable Stages** & **30 Open-World 3D Zones**.
- **20 Playable Characters**, **350 Zombie Variants**, **50 3D Weapons**, **21 GLB Models**, **26 PBR PNG Textures**.
- **4 Graphics Tiers** (`Low / Smooth`, `Medium / Balanced`, `High / HD`, `Ultra`).
- **Live Server**: `wss://zombie-survival-3d-server.onrender.com` (Google Sign-In + Meta Facebook Login).

## Verification & Local Run

```bash
# Node.js authoritative server tests
npm --prefix server test

# Android unit + Robolectric tests + debug APK
./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon
```

## Backups Preserved

- `backups/ZombieSurvival3D_v2.1.0_backup.apk`
- `backups/ZombieSurvival3D_v2.2.0_backup.apk`
- `backups/ZombieSurvival3D-pre-overhaul.zip`
- Root deliverable: `ZombieSurvival3D.apk` (`v2.3.0`, `versionCode = 4`)
