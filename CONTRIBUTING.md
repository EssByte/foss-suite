# Contributing

Foss Suite is licensed GPL-3.0-or-later. By contributing you agree your work is under that license.

## Build without Android Studio

GitHub Actions builds every push. Open the latest run under **Actions** and download:

- `foss-suite-preview-apk` to judge speed on a phone (optimised, signed with a throwaway debug key).
- `foss-suite-debug-apk` for debugging. Compose is much slower in a debug build, so do not judge speed on it.

If CI fails, the failing step and compiler errors are in the run log.

## Adding or changing an app

Catalog files live in `app/src/main/assets/catalog/` (`apps/<category>.json`, `bundles/`, `categories.json`).

1. The app must be open source under an OSI-approved or FSF-free licence, and maintained
   (a release in the last 12 months).
2. F-Droid source: add the entry with `"source": {"type": "fdroid", ...}`. No signer is needed: it comes from
   the verified index.
3. GitHub source: add `"source": {"type": "github", "repo": "owner/name", "assetPattern": "<regex>"}` and a
   `"signer"` list with the SHA-256 fingerprint(s) of the certificate(s) that sign the release.
   Confirm each fingerprint against the developer's own published value, not only against the download.
   The release asset must publish a SHA-256 digest.
4. Leave `"verified": false` until someone has installed the app on a device and checked the entry.
5. Run `python3 tools/validate_catalog.py`. CI also runs a live check against f-droid.org and a GitHub
   release probe; read their logs.

## Code

- Kotlin, Jetpack Compose, Material 3 Expressive, MVVM. Screens are stateless and take `UiState`.
- Keep logic that does not need Android in plain Kotlin so it can be unit-tested (see `SelectionPlanner`).
- Add or update a unit test for behaviour you change. Run `./gradlew testDebugUnitTest` or let CI do it.
- Every new library is code on users' phones. Justify each dependency.

## Commits

- Use your own git identity. Do not add AI attribution trailers (`Co-Authored-By`, session links) to
  commits or pull request descriptions: this is a project rule.
- Keep commits small and say why, not only what.

## Security issues

Do not open a public issue. See `SECURITY.md`.
