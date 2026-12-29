# OTA & APK Update Contract

- **Official GitHub Repository**: `https://github.com/yahiayahia1234444-bot/ZombieSurvival3D-Game`
- **Render Server**: `zombie-survival-3d-server` (`srv-dclonpc0916s73a0uci0`)
- **Blueprint ID**: `exs-dolokartqb8s73eb4mh0`
- **Live Health Endpoint (verified HTTP 200)**: `https://zombie-survival-3d-server.onrender.com/health`
- **Expected Manifest Endpoint (currently HTTP 404 — deploy `ota/update.json`)**: `https://zombie-survival-3d-server.onrender.com/update.json`

## Security Rules Enforced by `OtaUpdateManager`
1. HTTPS only (non-HTTPS manifest/file/APK URLs are rejected).
2. Incremental diffing by SHA-256 and exact byte size (unchanged files are skipped).
3. Path traversal (`..`, leading `/`, `\`) and executable code extensions (`.dex`, `.jar`, `.so`, `.apk` inside OTA content) are rejected.
4. Files download to `ota/staging/`, are verified via byte length + SHA-256, then atomically swap with `ota/backup/` rollback on any I/O failure.
5. APK updates always open via official user-approved Android Intent / `FileProvider` — never silent install.
