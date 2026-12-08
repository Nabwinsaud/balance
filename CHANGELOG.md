# Changelog

Versions follow [Semantic Versioning](https://semver.org): `MAJOR.MINOR.PATCH`.
Each release is a git tag `vX.Y.Z` with the APK attached on the [Releases page](https://github.com/Nabwinsaud/balance/releases).

## 1.2.0 — 2026-12-08

### Added
- **Expenses tab**: reads bank alert SMS on the phone (Nabil, Siddhartha, Prabhu and others) and lists money spent and received per month. Only amount, date, bank and remark are stored; personal messages are never read; nothing leaves the phone.
- Readable labels for bank remarks (ATM withdrawal, eSewa, QR payment, Transfer from …).
- **Transfers and wallet loads aren't spending**: money moved between your own accounts (same amount out and in within an hour) and eSewa/Khalti loads are tagged and shown as "Moved", not counted in Spent/Received.
- Tap a transaction to add it to a person's ledger, or hide it.
- **App lock**: fingerprint, face or phone PIN to open Balance; hides it in Recents and blocks screenshots.
- **Partial settle up**: record a part payment ("paid back 300 of 750"); the rest stays pending.
- **Remind**: send a ready-made reminder to someone who owes you, over WhatsApp, SMS or any app.

### Changed
- New look for the Balance tab, person page and Expenses: one big number up top, a gave/got bar, flatter lists grouped by status or month, and filters on Expenses.
- Database schema v4 (adds the bank transactions table). Upgrades keep all data.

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
