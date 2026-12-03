# Foss Suite

One-time setup app for fresh de-Googled Android ROMs. Pick bundles (Base, Privacy, Media, Power user),
choose one open-source app per category, and Foss Suite downloads and installs them.

- Material 3 Expressive UI (spring motion scheme, morphing shapes, wavy progress).
- Skips categories your ROM already ships a default for, and apps that are already installed.
- Installs through the standard Android installer: one system confirmation per app. The `Installer`
  interface leaves room for an optional Shizuku backend (one-tap bundles) later.

## License

Foss Suite is free software under the **GNU General Public License v3.0 or later** (`GPL-3.0-or-later`). See `LICENSE`.
Contributions are accepted under the same license.

## Layout

| Path | What |
|---|---|
| `app/src/main/assets/catalog/` | The catalog: `categories.json`, `apps/<category>.json`, `bundles/*.json`, `roms.json` |
| `app/src/main/java/org/fosssuite/catalog` | Catalog loading and the pure selection logic (`SelectionPlanner`, unit-tested) |
| `.../source` | F-Droid and GitHub release resolvers, verifying downloader |
| `.../install` | `Installer` interface and `PackageInstaller` backend |
| `.../ui` | Expressive theme, wizard screens, ViewModel |
| `tools/validate_catalog.py` | Catalog checks. `--online` confirms packages exist on F-Droid |

## Contributing an app

Add an entry to `apps/<category>.json`, optionally reference its `id` from a bundle, then run:

```
python3 tools/validate_catalog.py            # offline checks
python3 tools/validate_catalog.py --online   # confirm packages exist on F-Droid
```

Entries start with `"verified": false`; the UI labels them "Unverified source" until someone checks
the package name and source against the live repo and flips the flag.

## Build

With JDK 17 and the Android SDK (Android Studio installs both):

```
./gradlew testDebugUnitTest assembleDebug
```

You do not need Android Studio to try the app. GitHub Actions builds a debug APK on every push:
open the latest run under **Actions**, download the `foss-suite-debug-apk` artifact, unzip it and
install `app-debug.apk` on a test phone (allow installs from your file manager or browser).
The debug APK is signed with a throwaway debug key; it is for testing only.

## Status: builds in CI, never run on a device

- **Compiles and unit tests pass in CI.** Not yet run on any device or emulator, so the UI, ROM
  detection and the real install flow are untested.
- **Material 3 Expressive needs an alpha.** The build uses `material3:1.5.0-alpha04`: the Expressive
  APIs are internal in 1.4.0, and 1.5.0 stable requires `compileSdk 37` and a newer Android Gradle plugin.
- **Catalog unverified.** Package names were written from memory and F-Droid was unreachable.
  Every entry is `verified: false`. ROM profiles (`roms.json`) are likewise unverified guesses.
- **Security gap before any release.** The F-Droid resolver gets no APK hash. Hashes must come from
  the signed `index-v2` (checked against a pinned repo fingerprint), and each app's signing
  certificate should be pinned.
- **Build hardening still to do.** Pin the Gradle wrapper checksum, pin GitHub Actions to commit
  SHAs, turn on Gradle dependency verification.
- Needs, in order: Shizuku backend, offline-catalog refresh over the network, app icons, ROM detection
  checked against real devices.
