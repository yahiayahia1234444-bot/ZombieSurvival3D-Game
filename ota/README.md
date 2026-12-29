# Automatic GitHub Releases OTA System — v3.2.0

- **Official Repository**: `https://github.com/yahiayahia1234444-bot/ZombieSurvival3D-Game`
- **Releases Page**: `https://github.com/yahiayahia1234444-bot/ZombieSurvival3D-Game/releases`
- **Previous Release (`3.0.0`, `versionCode = 10`, pre-release)**: `https://github.com/yahiayahia1234444-bot/ZombieSurvival3D-Game/releases/tag/3.0.0`
- **Target Release (`3.2.0`, `versionCode = 12`, Release APK)**: `ZombieSurvival3D.apk` (`28,206,259` bytes, SHA-256 `5e046e4df9d4798f219f254b16b3aed2f749fa6a9a040166f48d8a4814aa6f36`)
- **Stable Check Endpoint**: `https://api.github.com/repos/yahiayahia1234444-bot/ZombieSurvival3D-Game/releases/latest`

## How Automatic OTA Works
1. **Zero manual buttons**: players never press "Check for Updates" — the buttons were removed from both Home and Settings.
2. **Startup check**: runs non-blocking during the 0%→100% loading screen.
3. **Periodic foreground check**: repeats every 30 minutes (`AUTO_CHECK_INTERVAL_MS`), respecting battery and GitHub's 60 req/hr rate limit.
4. **Reconnect retry**: `NetworkMonitor` (`ConnectivityManager.NetworkCallback`) retries automatically when internet returns after being offline (5-minute cooldown).
5. **Stable-only rule**: drafts and `prerelease: true` releases are NEVER automatically promoted as stable updates.
6. **Duplicate suppression**: dismissing an optional update stores `dismissedVersion` so the user is not prompted again for the same version.
7. **Silent when up-to-date or offline**: no dialog, toast, or error spam ever interrupts gameplay.
8. **Trusted SHA-256 + APK verification**: downloads `ZombieSurvival3D.apk` strictly from trusted HTTPS GitHub hosts, validates exact byte size, published SHA-256 digest, and ZIP/APK header bytes (`PK\x03\x04`), supports instant cancellation deleting `.part` files, and hands off to the official Android Package Installer via `FileProvider` only after every check passes.
9. **Incremental OTA Resources**: attaching `update.json` with `files[]` enables delta resource updates with SHA-256 verification and automatic `ota/backup/` rollback.
