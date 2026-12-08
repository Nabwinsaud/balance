# Balance

A small, offline Android app for keeping track of **who gave you money and who you owe**, plus a to-do list that can ring like an alarm.

I used to track lent and borrowed money in my phone's notes app and kept making math mistakes. Balance replaces that: one list of people, a running balance for each, and nothing leaves the phone.

<p>
  <img src="docs/screenshots/01-people.png" width="24%" alt="People list with totals" />
  <img src="docs/screenshots/02-person.png" width="24%" alt="One person's ledger" />
  <img src="docs/screenshots/03-calculator.png" width="24%" alt="Amount field with a built-in calculator" />
  <img src="docs/screenshots/04-qr.png" width="24%" alt="Share a ledger as a QR code" />
</p>

## Download

**[⬇ Download the latest APK](https://github.com/Nabwinsaud/balance/releases/latest)** · Android 8.0 or newer · free, no ads, no account

1. Open the link on your Android phone and download `Balance-x.y.z.apk` under **Assets**.
2. Open the file. If Android asks, allow your browser or Files app to **install unknown apps**.
3. Play Protect may say the app is from an unknown developer, because it isn't on the Play Store. Tap **More details → Install anyway**.

**Updating:** install the newer APK over the old one; your data stays. Back up first anyway (Settings → Back up). What changed in each version: [CHANGELOG](CHANGELOG.md).

## How it works

### 1. People and balances
Add a person, then record **You gave** or **You got**. Balance keeps a running total per person and shows what you'll get and what you'll give across everyone, per currency. Filter by *Owe me*, *I owe* or *Settled*, or search by name.

### 2. Type amounts the way you think
The amount field is a calculator: type `1200+350`, `1700*70%` or `(500+100)*2` and it shows the result as you type. 19 currencies are built in (NPR by default), with lakh grouping for South-Asian currencies (`Rs 1,00,000`).

### 3. Settle up and share
- **Settle up** records a payment: the full balance, or just part of it ("paid back 300 of 750").
- **Remind** sends someone who owes you a friendly reminder over WhatsApp, SMS or any app.
- **Share → Share as text** sends a readable statement over WhatsApp or SMS.
- **Share → Show QR code** packs every entry with that person into a QR code. When the other person scans it in their own Balance (scan icon at the top), the entries are added on their side with *gave* and *got* swapped. Scanning the same code twice never adds duplicates.

### 4. To-dos that can ring

<p>
  <img src="docs/screenshots/05-todos.png" width="24%" alt="To-do list" />
  <img src="docs/screenshots/07-todo-editor.png" width="24%" alt="To-do editor with a reminder" />
  <img src="docs/screenshots/06-reminder.png" width="24%" alt="Picking the reminder time" />
  <img src="docs/screenshots/08-settings.png" width="24%" alt="Settings: reminder sound, backup, restore" />
</p>

A to-do can have a description, a due date and a linked person. Tap **Remind me** and pick a time and it becomes a reminder: at that time it **rings like an alarm**, full screen even on the lock screen, until you tap **Done**, **Snooze 10 min** or **Dismiss**. Without a time it is a normal to-do. Choose the sound (Alarm, Ringtone or Notification) in Settings and preview it there.

### 5. Expenses from bank SMS
Open the **Expenses** tab and allow SMS access. Balance reads alert SMS from banks (Nabil, Siddhartha, Prabhu and others) and lists what you spent and received each month, with a bar for each day.
- Only the amount, date, bank and remark are saved. Personal messages are never read, and nothing leaves your phone.
- Money moved between your own accounts, and eSewa/Khalti loads, are tagged **Transfer** or **Wallet** and not counted as spending.
- Tap a transaction to add it to a person's ledger, or hide it.
- If Android blocks the permission: App info → ⋮ → *Allow restricted settings*.

### 6. App lock
Settings → Security → **App lock** asks for your fingerprint, face or phone PIN when Balance opens, hides it in Recents and blocks screenshots.

### 7. Your data stays yours
- Everything is stored on the phone in a local database. No account, no server, no tracking.
- **Back up** saves people, entries and to-dos to a single file you pick (Downloads, Drive…).
- **Restore** accepts that backup (it keeps a copy of your current data first) or a **CSV export**, which is merged in without deleting anything.
- **Export to CSV** gives you a spreadsheet of every entry.

## Build it yourself

Requirements: JDK 17 and the Android SDK (platform 35). No Android Studio needed.

```bash
git clone https://github.com/Nabwinsaud/balance.git
cd balance
./gradlew assembleRelease          # app/build/outputs/apk/release/app-release.apk
adb install -r app/build/outputs/apk/release/app-release.apk
```

The release build is signed with your local debug key so it installs directly; use your own keystore if you publish it anywhere.

`./gradlew assembleDebug` builds **Balance Demo** (`com.balance.ledger.demo`), which installs next to the real app and fills itself with made-up people, handy for trying things out or taking screenshots without touching real data.

Tests: `./gradlew testReleaseUnitTest`

## Tech

Kotlin · Jetpack Compose (Material 3) · Room · DataStore · AlarmManager for exact reminders · ZXing (QR codes) · Google code scanner (no camera permission needed).

```
app/src/main/java/com/balance/ledger/
├── data/        Room entities, DAOs, repositories, backup/restore
├── domain/      money formatting, amount calculator, QR share code, CSV import
├── reminders/   alarm scheduling, ringing notification, full-screen alarm
└── ui/          people, person ledger, to-dos, settings
```

## Missing something? Contribute

Not satisfied, found a bug, or didn't find the feature you need? You're welcome to change it.

- **Open a pull request.** Fork the repo, make your change on a branch, and open a PR against `main`. Small, focused PRs are easiest to review.
- **Not a coder?** [Open an issue](https://github.com/Nabwinsaud/balance/issues/new) describing what you need or what went wrong (screenshots help).

Before opening a PR:

1. Build and run it: `./gradlew assembleDebug` installs **Balance Demo** with sample data, so you never need real records to test.
2. Run the tests: `./gradlew testReleaseUnitTest`.
3. If you change the database, add a Room `Migration` and bump the schema version. Never wipe existing data: people keep their real money records in this app.
4. Describe what changed and why; add a screenshot for UI changes.

## License

[MIT](LICENSE)
