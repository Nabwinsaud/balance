# Changelog

Versions follow [Semantic Versioning](https://semver.org): `MAJOR.MINOR.PATCH`.
Each release is a git tag `vX.Y.Z` with the APK attached on the [Releases page](https://github.com/Nabwinsaud/balance/releases).

## 1.1.0 — 2026-12-08

### Added
- **Backup & restore** (Settings → Data): save people, entries and to-dos to one file; restore it later. Restore keeps a copy of your current data first.
- **Restore from CSV**: a CSV export can be merged back in; existing entries are skipped, nothing is deleted.
- **Share by QR code**: show a person's entries as a QR code; the other person scans it in Balance and gets them with gave/got swapped. Re-scanning never duplicates.
- **To-do reminders that ring like an alarm**: pick a time on any to-do; it rings full screen until Done, Snooze 10 min or Dismiss. Survives reboots.
- **Reminder sound** setting (Alarm, Ringtone, Notification) with preview.
- Version number shown in Settings → About.

### Changed
- Database schema v3 (adds the reminder time). Upgrades from 1.0 keep all data.

## 1.0 — 2026-11-29

First version: people with running balances, gave/got entries, calculator in the amount field, 19 currencies, to-dos with descriptions, CSV export.
