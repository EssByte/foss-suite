<p align="center">
  <img src="docs/assets/banner.svg" alt="Foss Suite: set up a de-Googled phone with open-source apps, in one go" width="100%">
</p>

<p align="center">
  <a href="https://github.com/EssByte/foss-suite/actions/workflows/build.yml"><img alt="Build" src="https://github.com/EssByte/foss-suite/actions/workflows/build.yml/badge.svg"></a>
  <img alt="License: GPL-3.0-or-later" src="https://img.shields.io/badge/license-GPL--3.0--or--later-12624A">
  <img alt="Android 8.0+" src="https://img.shields.io/badge/Android-8.0%2B-12624A">
  <img alt="Status: preview" src="https://img.shields.io/badge/status-preview-orange">
</p>

**Foss Suite** is a one-time setup app for a fresh de-Googled Android ROM. Pick a bundle, choose one
open-source app per category, and Foss Suite downloads and installs them.

## Why this exists

This is a personal project. Every time I put a new custom ROM on a phone, I had to find each open-source
app, work out where to get it, and install them one by one. It took ages, and I never remembered the
whole list. Foss Suite is my fix for that: my own curated list, installed in one go, with the downloads
checked on the way. I'm sharing it in case it saves someone else the same chore. It is built for my own
setup first, so expect opinionated defaults, and suggestions are welcome.

## Screenshots

<p align="center">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/1.png" width="23%" alt="Welcome screen">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/2.png" width="23%" alt="Choose bundles">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/3.png" width="23%" alt="Review one app per category">
  <img src="fastlane/metadata/android/en-US/images/phoneScreenshots/4.png" width="23%" alt="Installing with progress">
</p>

## Pick a bundle, then make it yours

<p align="center">
  <img src="docs/assets/bundles.svg" alt="The four bundles: Base, Privacy, Media and Power user" width="100%">
</p>

Each bundle is only a starting selection. Every category has a default and a few alternatives, and you can skip any of them.

## Features

- **Bundles**: Base, Privacy, Media and Power user.
- **One app per category**: every category has a default and a few alternatives. Skip any category.
- **ROM-aware**: skips categories your ROM already ships an app for (switch it off to install anyway),
  and apps that are already installed.
- **Verified downloads**: nothing is installed unless it passes the checks below.
- **Standard installer**: one system confirmation per app. The `Installer` interface leaves room for an
  optional Shizuku backend (one-tap bundles) later.
- **Material 3 Expressive** UI with spring motion, shaped icons and wavy progress.

## How downloads are checked

<p align="center">
  <img src="docs/assets/trust.svg" alt="Resolve, verify, install" width="100%">
</p>

| Source | What must match before install |
|---|---|
| **F-Droid** | The repository's `entry.jar` is verified against a pinned key. The signed `index-v2` supplies each APK's SHA-256, size and signer. The index must be newer than the last one seen and no more than 30 days old. |
| **GitHub releases** | The release asset must match the catalog's pattern, carry a published `sha256:` digest that matches the download, and be signed by a certificate pinned in the catalog. |

If a check fails the app is refused and the install shows as failed. An app is only ever updated by the
same source that installed it, because F-Droid and GitHub builds are signed with different keys.
See [SECURITY.md](SECURITY.md) for the threat model and how to report a problem.

## Install

Foss Suite is not on F-Droid yet. Until then, grab a build from GitHub:

- **Releases**: signed APKs with a SHA-256 file, from the [Releases](https://github.com/EssByte/foss-suite/releases) page.
  Release signing certificate SHA-256: `7d558d60a2e199010bc0fe1ad55fda1bb990faa0fe325933ec1e036b73426e73`
  Check it with `apksigner verify --print-certs foss-suite-v0.1.0.apk`.
- **Every commit**: open a run under **Actions**, download `foss-suite-preview-apk` (fast, release-style) or
  `foss-suite-debug-apk` (slower, for debugging), unzip it and install the `.apk`.
  Both are signed with a throwaway debug key. Judge speed on the preview build, never the debug one.

Allow installs from your browser or file manager when Android asks.

## Status: preview

- Compiles, passes unit tests, and the F-Droid trust chain is checked live against f-droid.org in CI.
- The catalog loads and the UI runs on a phone. The **install path has not been tested on a real ROM yet**.
- GitHub-source entries (Molly, Bitwarden, Proton Mail, Obtainium, Mullvad VPN, Syncthing-Fork) are pinned to the signers seen
  in current releases but are still flagged **unverified** until each fingerprint is cross-checked with the
  developer. The UI labels them "Unverified source".
- Material 3 Expressive needs an alpha (`material3:1.5.0-alpha04`) until `compileSdk 37` is available.

## Build

With JDK 17 and the Android SDK (Android Studio installs both):

```
./gradlew testDebugUnitTest assembleDebug
```

You do not need Android Studio: GitHub Actions builds, tests and uploads APKs on every push.
Release builds are reproducible. CI builds the unsigned release twice from different directories and
fails if the bytes differ, so F-Droid can rebuild a tag and publish the maintainer's signed APK.
See [docs/RELEASING.md](docs/RELEASING.md).

## Project layout

| Path | What |
|---|---|
| `app/src/main/assets/catalog/` | The catalog: `categories.json`, `apps/<category>.json`, `bundles/*.json`, `roms.json` |
| `app/src/main/java/org/fosssuite/catalog` | Catalog loading and the pure selection logic (`SelectionPlanner`, unit-tested) |
| `.../source` | F-Droid and GitHub resolvers and the verifying downloader |
| `.../install` | `Installer` interface and the `PackageInstaller` backend |
| `.../ui` | Expressive theme, wizard screens, ViewModel |
| `tools/` | Catalog validator, the candidate and GitHub probes used by CI, and `make_brand_assets.py` (logo and README art) |
| `docs/assets/` | Logo, banner and README artwork (generated, light and dark aware) |
| `fastlane/metadata/` | Store listing text and icon for F-Droid |

## Contributing

Adding an app is a JSON entry plus an optional bundle reference. Start with [CONTRIBUTING.md](CONTRIBUTING.md), then run:

```
python3 tools/validate_catalog.py            # offline checks
python3 tools/validate_catalog.py --online   # confirm packages exist on F-Droid
```

New entries start with `"verified": false` until someone checks the package name, source and signer
against the live repository and the developer's own site.

## License

Free software under the **GNU General Public License v3.0 or later**. See [LICENSE](LICENSE).
Contributions are accepted under the same license.
