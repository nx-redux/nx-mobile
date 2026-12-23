# Rebrand & v1.0 Migration Plan

Brand: **Teras** (Malay for *"core / foundation"*) under the **KotakSempit** GitHub organization, hosted at **`teras.kotaksempit.com`**.

## Why We're Rebranding

- **Avoid Switch emulator confusion.** On Android, "NX" reads as Nintendo Switch (codename NX), which sets the wrong expectation for a multi-console retro front end that does not emulate Switch.
- **Graduate past the MinUI/NextUI lineage.** The project started as a TrimUI handheld fork, then grew into a standalone 41-system platform across Android and TrimUI handhelds. Moving to v1.0 gives the family its own name and visual identity.
- **Locked decisions:**
  - **App / Family Name:** **Teras** (`Teras for Android` / `Teras for TrimUI` when distinguishing platforms)
  - **Organization / Studio:** **KotakSempit** (`github.com/KotakSempit`)
  - **Website & Docs:** `teras.kotaksempit.com` (via Cloudflare Registrar + Cloudflare Pages, with 301 redirects from `nxredux.com`)
  - **Android `applicationId`:** `com.kotaksempit.teras` (exact reverse-DNS match)
  - **Logo:** Console 2 (Pocket Handheld + T-Channel) — hollow screen above, D-pad & A/B control pads below, carving a negative-space **T** through the center.

## Brand & Logo Assets

### Done in This Branch (`feature/teras`)

Console 2 (Pocket Handheld + T-Channel) mark and wordmark are applied across the app icon and in-app brand vectors:

- `art/icon.svg` — master vector source
- `androidApp/src/main/res/drawable/ic_launcher_foreground.xml` — adaptive launcher foreground
- `androidApp/src/main/res/drawable/ic_launcher_monochrome.xml` — themed / monochrome launcher icon
- `androidApp/src/debug/res/drawable/ic_launcher_foreground.xml` — debug build launcher foreground
- `shared/src/commonMain/composeResources/drawable/nx_mark.xml` — in-app brand mark
- `shared/src/commonMain/composeResources/drawable/nx_logo.xml` — in-app logo

### Remaining Visual & Doc Assets

- **Pad-skin `MENU` button sprite sheet** (`SkinSheet.PARTS` in `SkinDrawPlan.kt` / `SkinPad.kt` and its generated sheet assets) — replace the legacy `NX` mark on the on-screen menu button with the new mark.
- **`.github/readme/hero.png`** — re-render the README hero art with the new name, icon, and UI.
- **`README.md`**, **`DESIGN.md`**, and **`PRODUCT.md`** — update brand name to **Teras**, repo links to `github.com/KotakSempit/teras-mobile`, docs links to `teras.kotaksempit.com`, and storage folder references to `Teras/`.

## App Identity & GitHub Structure

We are making a clean pre-v1.0 break (Option 2: new package ID and new organization) rather than carrying `com.nxredux.mobile` forward into v1.0 and Google Play.

- **Android `applicationId`:** `com.kotaksempit.teras`. Both `github` and `play` flavors move to this ID for v1.0.
- **GitHub organization:** `KotakSempit`, hosting `teras-mobile` and `teras-handheld` with full git history preserved from the existing repos.
- **Website & Docs:** `teras.kotaksempit.com` on Cloudflare (Registrar + DNS + Pages), with `nxredux.com` permanently redirecting to `teras.kotaksempit.com`.
- **Legacy repository (`nx-redux/nx-mobile`):** stays online as an archived repository with a top-of-README redirect notice pointing to `github.com/KotakSempit/teras-mobile`, and remains live long enough to serve the final bridge release to existing users.

## In-App Updater Bridge Release Plan (on `nx-redux/nx-mobile`)

Existing `github`-flavor installs check `nx-redux/nx-mobile` for updates and cannot install a different `applicationId` directly without a small handoff update. Ship one final `v0.x.y` release on `nx-redux/nx-mobile` with five targeted changes:

1. **Publish as a regular GitHub release, not a prerelease.**
   `readLatestRelease` in `shared/src/commonMain/kotlin/com/nxredux/mobile/update/AppRelease.kt:79` returns `LatestRelease.NoAsset` when `dto.draft || dto.prerelease`, so the bridge release (and the target v1.0 release on the new repo) must be published as a regular release.
2. **Point the update feed and asset matcher at the new repo.**
   Update `githubUpdateFeed` in `androidApp/build.gradle.kts:65` to `https://api.github.com/repos/KotakSempit/teras-mobile/releases/latest`, and update `RELEASE_ASSET` (and `DEV_ASSET` if tested with dev builds) in `shared/src/commonMain/kotlin/com/nxredux/mobile/update/AppRelease.kt:41` to match `Teras-v\d+\.\d+\.\d+\.apk`.
3. **Pass the new package ID to `PackageInstaller`.**
   Change `setAppPackageName(app.packageName)` in `androidApp/src/github/kotlin/com/nxredux/mobile/update/AndroidUpdatePlatform.kt:236` to `"com.kotaksempit.teras"`. Leaving `app.packageName` causes `PackageInstaller` to reject the v1.0 APK for package-name mismatch.
4. **Handle `STATUS_SUCCESS` without expecting a process restart.**
   In `androidApp/src/github/kotlin/com/nxredux/mobile/update/UpdateInstallReceiver.kt:74`, `PackageInstaller.STATUS_SUCCESS` currently only removes the session because replacing the same package kills and restarts the old app. When installing a new package ID, the old app stays alive: clear the installing state and surface an **"Open Teras"** action that launches `com.kotaksempit.teras`.
5. **Update popup copy and skip prompting once migrated.**
   Update the in-app update dialog copy to tell players NX Redux is now **Teras** and installs alongside the old app (their games and saves stay intact), and suppress the update prompt if `PackageManager` reports `com.kotaksempit.teras` is already installed.

## User Data & Storage Migration

Players must never have to move or re-import their library when switching from NX Redux Mobile to Teras v1.0:

- **New installs:** default the home folder on device storage to `Teras/`.
- **Existing users:** during first-run setup, detect an existing `NXRedux/` folder on storage and offer to keep using it in place — no copying or moving ROMs, `Bios/`, saves, save states, or scraped artwork.
- **Extra ROM folders:** continue scanning any user-added folders in place and read-only, matching the existing contract.

## Cross-Platform & Remaining v1.0 Checklist

- [x] **Brand, domain & logo sign-off:** **Teras** (`com.kotaksempit.teras`), **`teras.kotaksempit.com`** on Cloudflare, **KotakSempit** GitHub org, and **Console 2** (Pocket Handheld + T-Channel) logo.
- [ ] **TrimUI handheld sibling:** migrate `nx-redux/nx-handheld` to `KotakSempit/teras-handheld`, align branding and layout with the Android app, and verify Device Sync and netplay compatibility across old/new versions during transition.
- [ ] **RetroAchievements user agent:** update `RaRequests.userAgent` in `shared/src/commonMain/kotlin/com/nxredux/mobile/achievements/RaRequests.kt:15` (currently `"NXRedux/$version ($os)"` → `"Teras/$version ($os)"`) and confirm compatibility with RetroAchievements hardcore client requirements.
- [ ] **USB cable netplay config:** review `androidApp/src/main/res/xml/usb_nxlink.xml` (update comments/branding as needed while preserving USB class/subclass/protocol and Android Open Accessory VID/PID values so handheld and phone cable netplay keep working).
- [ ] **Domain & docs redirects:** set up permanent 301 redirects on Cloudflare from `nxredux.com` (and deep links like `/mobile/getting-started/`, `/mobile/emulators/`, `/reference/disclaimer/`) to `teras.kotaksempit.com` and update in-app / README links.
- [ ] **Google Play listing readiness:** finalize the `play` flavor with `com.kotaksempit.teras`, release signing key, Play Store icon/feature graphic/screenshots, privacy policy URL on `teras.kotaksempit.com`, and store copy.
- [ ] **Archive handoff:** verify the `v0.x.y` bridge release upgrades cleanly to Teras v1.0 on a real device, then archive `nx-redux/nx-mobile` with the README redirect notice.
