# Submitting to F-Droid

1. Release `v0.1.0` (see [../RELEASING.md](../RELEASING.md)), make the repository public.
2. Fork https://gitlab.com/fdroid/fdroiddata, copy `org.fosssuite.yml` to `metadata/org.fosssuite.yml`,
   fill in `AllowedAPKSigningKeys` with the release certificate SHA-256 (from the Release job summary).
3. Run `fdroid lint org.fosssuite` and `fdroid build org.fosssuite:1` locally if you can, then open a merge request.

## Notes for reviewers (paste into the merge request)

- **What it is:** a one-time setup app that installs a curated list of open-source apps on a de-Googled ROM.
  It is a personal project, built to avoid finding and installing apps one by one.
- **`REQUEST_INSTALL_PACKAGES`:** hands each downloaded APK to the system installer; the user confirms every install.
- **`QUERY_ALL_PACKAGES`:** needed to skip apps already installed and categories the ROM already provides.
  The list never leaves the device.
- **`INTERNET`:** downloads the F-Droid index and the selected APKs, or GitHub release assets.
- **Verification:** F-Droid index entries are checked against the pinned repo key and each APK's SHA-256, size and
  signer; GitHub assets must match a published `sha256:` digest and a pinned signing certificate. Failures are refused.
- **Reproducible build:** the release APK is built unsigned by Gradle and signed afterwards with `apksigner`.
  CI builds it twice from different directories and compares the bytes (`Reproducible build check`).
- **Dependencies:** all from Maven Central and Google Maven. `material3` is `1.5.0-alpha04` because the Material 3
  Expressive APIs are not public in a stable release yet.
