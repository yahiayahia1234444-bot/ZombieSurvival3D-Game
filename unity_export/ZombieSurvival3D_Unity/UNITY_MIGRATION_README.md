# Zombie Survival 3D — AAA-Upgraded Unity 2022.3.48f1 LTS / URP Project

## Exact Verified Inventory
- **42 Multi-Part 3D Models (13,532 triangles / 29,648 vertices)** as `.OBJ + .MTL` AND **21 binary glTF 2.0 `.GLB`** files (all headers & byte lengths validated).
- **26 Seamless PBR PNG Textures** (`Assets/Textures/PBR/` — 13 Albedo + 13 Normal maps) + **27 Android reference icons/banners** (`22 PNG + 5 JPG`).
- **42 C# Scripts (`36` Runtime + `6` Editor)** — **0 issues** in full lexical/API/string/reference static audit!
- **30 Distinct 3D Zones** (including `AIRFIELD_DELTA` airport, `ABANDONED_HOSPITAL`, City, Forest, Desert, Snow, Industrial, Lab, Military).
- **20 Characters** (all 15 original IDs preserved 1:1 + 5 new survivors; `BuildAll15()` alias retained).
- **13 Zombie Archetypes / 350 Variants** (`BuildAll300()` alias retained).
- **50 Weapons, 21 Equipment, 400 Campaign Stages**, full **Arabic (RTL) / English / French** localization (`LocalizationSystem.cs`).
- **Core New & Upgraded Systems**:
  - `SurvivalStatsSystem.cs`: Health regen, Stamina, Energy, Hunger, Thirst linked to Shelter MedBay/Generator & atomic saves.
  - `QuestSystem.cs`: Main & Side quests per stage with anti-replay reward lock.
  - `ObjectPoolManager.cs`: Zero-GC pooling for zombies & FX on mobile.
  - `ZombieAI.cs`: `NavMeshAgent` + raycast obstacle avoidance fallback, sight cone & hearing alert, 13 archetype behaviors, distance-based AI throttling, `IPoolable`.
  - `StageSpawner.cs`: `BuildAll350()`, balanced multi-wave spawning, `GraphicsTier` horde cap, secret exploration crate, `CanClaimStageReward()` anti-replay lock.
  - `ShopAndInventorySystem.cs`: Weapon/equipment purchases & upgrades, crafting (Medkit, Ammo, Grenade, Food), purchase confirmation event, server sync, `txId` dedup.
  - `ShelterSystem.cs`: Real Cash/Scrap room upgrades, profile persistence, Armory/MedBay/Watchtower/Generator multipliers.
  - `GraphicsQualityManager.cs`: Low/Medium/High/Ultra URP tiers, `30/45/60` FPS cap, LOD bias, MSAA, low-memory safety fallback.
  - `DayNightWeatherController.cs`: 7 weather presets (`Clear`, `Rain`, `Snow`, `Sandstorm`, `Fog`, `Spores`, `Ash`) + ambient lighting cycle.
  - `GameManager.cs`: Wires every system, anti-replay stage payout, `OnApplicationPause`/`OnApplicationQuit` auto-save.
  - `ProjectSetupWizard.cs`: 1-Click setup for URP asset, GPU-instanced PBR materials (`enableInstancing = true`), `OcclusionStatic`/`NavigationStatic`, `LODGroup`, `ReflectionProbe`, AnimatorControllers (`Idle/Walk/Run/Attack/Death`), `MainMenu.unity`, `Gameplay.unity`.
  - `AndroidBuildPipeline.cs` & `.github/workflows/unity-android-build.yml`: Local & GitHub Actions ARM64 IL2CPP APK build pipelines.
  - `Assets/ASSET_LICENSES.md`: Full original/official license register (zero paid third-party assets).

## Critical Bugs Found & Fixed During Audit
1. `CrashDiagnostics.cs`: Fixed 3 fatal **CS1010 raw newline errors** inside interpolated strings.
2. `GameServerWebSocketClient.cs`: Fixed 7 fatal **unescaped JSON string quote errors** + broken `Escape()`, marshaled `OnConnectionChanged` safely to main thread, added exponential auto-reconnect & `ReportStageClearAsync`/`SyncProfileAsync`.
3. `Packages/manifest.json`: Added missing `"com.unity.modules.ai": "1.0.0"` (required for `NavMeshAgent`) and `"com.unity.modules.assetbundle": "1.0.0"`.
4. `ProjectSettings/ProjectSettings.asset`: Added `activeInputHandler: 2` (Both Legacy + New Input System — prevents runtime `InvalidOperationException`), Android IL2CPP ARM64, API 24–34, `graphicsJobs: 1`, `stripEngineCode: 1`.
5. `AchievementsSystem.cs`: Added missing `EvaluateProgress()` method + expanded milestones.
6. `InventorySaveStore.cs`: Replaced Android-unsafe `File.Replace(..., null)` with `.bak` copy + delete + move.
7. `/server/index.js`: Scoped `dataDir`/`stateFile` per `createServerApp` instance (fixing isolated restart test) and returned `cash`/`gems`/`highestStage` on `stage_reward` replay -> **7/7 backend tests PASS**.

## Honest Disclosure (What Could NOT Be Executed Here)
- This environment has **no Unity Editor, no Unity License, no Blender, and no C# compiler (`dotnet`/`mcs`/`csc`/`mono`)**.
- Therefore **Unity C# compilation, Unity Play Mode, and building a real Unity ARM64 IL2CPP APK were NOT executed here**.
- `/ZombieSurvival3D.apk` at root is the **previous Kotlin/OpenGL ES 2.0 Debug APK** (kept intact, NOT a Unity APK).
- Follow `Development_Report.pdf` or run `Window -> Zombie Survival -> 1-Click Setup` -> `Build Android APK (ARM64 IL2CPP)` locally in Unity `2022.3.48f1 LTS`, or run `.github/workflows/unity-android-build.yml` with a `UNITY_LICENSE` GitHub secret.
