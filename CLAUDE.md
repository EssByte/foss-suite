# Foss Suite

Android app (Kotlin, Jetpack Compose, Material 3 Expressive) that installs curated open-source apps
on de-Googled custom ROMs. See `README.md` for layout and current status.

## Agent skills

### Issue tracker

Issues live in GitHub Issues for `EssByte/foss-suite` (via the `gh` CLI). See `docs/agents/issue-tracker.md`.

### Triage labels

Default vocabulary: `needs-triage`, `needs-info`, `ready-for-agent`, `ready-for-human`, `wontfix`. See `docs/agents/triage-labels.md`.

### Domain docs

Single-context: one `CONTEXT.md` and `docs/adr/` at the repo root. See `docs/agents/domain.md`.

## Git rules

- Never commit as Claude. Commits use the repo owner's configured git identity.
- No `Co-Authored-By`, `Claude-Session` or other AI attribution lines in commit messages or PR descriptions.
