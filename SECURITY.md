# Security

Foss Suite installs software on privacy-focused phones, so a flaw in it can put bad software on
someone's device. Please report problems privately.

## Reporting a vulnerability

Use GitHub's private vulnerability reporting: open the **Security** tab of this repository and choose
**Report a vulnerability**. Please do not open a public issue for a security problem.

Include what you did, what you expected, what happened, and the app version. We will acknowledge a
report and aim to fix confirmed problems before describing them publicly.

## What Foss Suite checks before it installs an app

- **F-Droid apps.** The index file is verified against a pinned F-Droid signing key. The app's file name,
  size and SHA-256 come from that verified index. An older index than one already seen is refused, and so
  is one over 30 days old.
- **GitHub apps.** The release must publish a SHA-256 digest for the file, and the catalog entry must
  pin the signing certificate(s).
- **Every app.** The downloaded file must match its hash and size. Its signing certificate must be one
  the source allows. If any check fails the file is deleted and nothing is installed. Android still asks
  the user to confirm each install.

## What it does not protect against

- A compromised signing key at the source (F-Droid, or a developer's own key).
- A malicious app that is listed in the catalog. Catalog changes need review, and entries are marked
  unverified until a person has checked them.
- The device itself being compromised.
- Today's debug builds were not run on every ROM. They are for testing, not for distribution.

## Supported versions

There is no stable release yet. Only the latest commit on the main development branch is supported.
