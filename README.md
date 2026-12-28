# DiPlay 0.2.23 Test APK — Fix #1500 (Stuck Car Hotspot Restart)

Temporary orphan branch holding a single debug test APK built from `fix/stuck-car-hotspot-restart-1500` (commit `e6f14353`). You can delete this branch anytime after testing.

- **Direct download:** https://github.com/faizannazir/DiPlay/raw/refs/heads/test-apk/fix-1500/DiPlay-0.2.23-fix-1500-debug.apk
- **PR:** https://github.com/faizannazir/DiPlay/pull/21
- **Upstream issue:** Refs `shihabal3amri/DiPlay#1500`
- **File:** `DiPlay-0.2.23-fix-1500-debug.apk`
- **Size:** 26,469,416 bytes (25.24 MiB)
- **SHA-256:** `76195de33f1374a4eff6234c1d86a9259a6242616b98d1495b99634373d21a29`
- **Package ID:** `com.shihab.diplay.hudtest` (`0.2.23-hud-test`, installs side-by-side alongside the release app)
- **Status:** Not tested on a car.

## Important: MFi authentication caveat (public source build)

Per `docs/BUILD.md`, ordinary source builds do **not** bundle the maintainer's private `offline-mfi` identity files (`identity.pk8` and `certificate.p7b`). Without those assets, CarPlay authentication cannot load in **Local offline** mode.

- To test CarPlay end-to-end: either select **Settings → Connection → Connection setup → MFI certificate & signing target → USB/CH341** (if using a CH341 MFi adapter), **or** ask the maintainer to build a standalone APK from `fix/stuck-car-hotspot-restart-1500` with `DIPLAY_AUTH_ASSETS_DIR=/path/to/runtime-assets ./gradlew :mobile:assembleStandaloneDebug`.
- Stuck-hotspot recovery logs appear in the diagnostic report as `car hotspot: hotspot interface not ready after 5000ms; restarting tethering` and `car hotspot restart:`.
