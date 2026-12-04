# Releasing

Releases are built and signed by CI, never on a laptop.

## One-time setup (repository secrets)

| Secret | What it holds |
|---|---|
| `SIGNING_KEYSTORE_BASE64` | The release keystore, base64-encoded (`base64 -w0 release.jks`) |
| `SIGNING_KEYSTORE_PASSWORD` | Keystore password |
| `SIGNING_KEY_ALIAS` | Key alias inside the keystore |
| `SIGNING_KEY_PASSWORD` | Key password |

The keystore is never committed. The release job decodes it to a temporary file and deletes it when the job ends.

## Cutting a release

1. Bump `versionCode` and `versionName` in `app/build.gradle.kts`, and add a changelog file under `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`.
2. `git tag v<versionName> && git push origin v<versionName>`
3. The `Release` workflow checks the tag matches `versionName`, builds the unsigned release APK, signs it with `apksigner`, and publishes `foss-suite-v<versionName>.apk` and its `.sha256` as a GitHub Release. The signing certificate's SHA-256 is shown in the job summary.

## Why the APK is signed after the build

Gradle produces `app-release-unsigned.apk`. F-Droid builds the same tag, then compares its unsigned APK with ours (with signatures removed). If the bytes match, F-Droid publishes our signed APK, so users get the same signing key from F-Droid and from GitHub. The `Reproducible build check` job in `build.yml` builds twice from different directories and fails if the results differ.

## Keep the key safe

Losing the key means users cannot update; a leaked key lets someone else ship updates. Keep an offline backup of the keystore and its passwords. Publish the certificate fingerprint in the README so people can check it.
