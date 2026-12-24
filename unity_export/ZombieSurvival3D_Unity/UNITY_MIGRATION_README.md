# Zombie Survival 3D — Unity 2022.3 LTS / URP Migration Project

## Honest Technical Status
- The original running app is **Native Android (Kotlin + Jetpack Compose + OpenGL ES 2.0 + Node.js WebSocket Server)**.
- This package was scaffolded cleanly **outside Unity Editor** because the build container has **no Unity Editor and no Blender installed**.
- Unity will automatically generate `.meta` GUID files and resolve `Packages/manifest.json` the first time you open this folder in **Unity Hub -> Unity 2022.3.48f1 LTS**.
- Procedural 3D meshes from Kotlin (`CharacterMeshLibrary.kt`, `WeaponMeshLibrary.kt`, `ZoneBiomeBuilders.kt`) are NOT rigged `.FBX` humanoid models; use `Window -> Zombie Survival -> Import 3D Model or Reference Image` to assign real FBX/GLB models from Blender, Mixamo, Tripo3D, or Meshy.

## Included Systems
- `Assets/Scripts/Core/`: `GameModels.cs`, `CampaignCatalog.cs` (400 stages), `WeaponCatalog.cs` (50 weapons), `ZombieCatalog.cs` (300 variants), `CrateSystem.cs` (idempotent lock-safe chests), `CrashDiagnostics.cs`, `InventorySaveStore.cs` (atomic saves), `GameServerWebSocketClient.cs` (matches live Node.js server protocol).
- `Assets/Scripts/Gameplay/`: `PlayerController.cs`, `ZombieAI.cs`, `WorldEventsSystem.cs`, `ShelterSystem.cs`, `SurvivorSystem.cs`, `DayNightWeatherController.cs`, `HudLayoutEditor.cs`.
- `Assets/Editor/`: 4 visual Editor windows (`CharacterEditorWindow`, `ZombieEditorWindow`, `BiomeMapEditorWindow`, `ImageToModelImportWindow`).
