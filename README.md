<p align="center"><img src="docs/logo.png" width="120" alt="Kesher"></p>

<h1 align="center">Kesher</h1>

<p align="center">A contacts and calling app for Android and Android Auto, built Hebrew-first.</p>

Kesher (קשר, "connection") is a dialer replacement for Android. It puts the people you call most on a photo grid you can reorder, labels them with your own tags, and keeps a per-contact call history. It is designed right-to-left from the start: Hebrew names, Hebrew search, Hebrew letter keys in the car, and phone numbers isolated so they never scramble inside a Hebrew sentence.

## What is in 1.2.4

- Callback reminders: long-press a call in Recents to be reminded in an hour, tonight at 20:00 or
  tomorrow at 09:00, and cancel from the same sheet. A restart clears them.
- Favorites three or four per row, his choice in Settings; avatars stay circular at both.
- Call stats: the last seven days on Recents, all time on each contact card.
- Notes and birthdays on the contact card, read-only from the address book.
- The first four favorites as launcher shortcuts, and a home-screen widget showing them.
- A Recents filter for incoming calls - the ones he answered, since missed has its own filter.
- Release builds are shrunk with R8: about 3 MB instead of 26 MB.
- Backup writes are read back before they are reported as saved.

`main` is the released line; work in progress lives on its own branch (`feature/callback-reminders`
for reminders, `fix/muse-review` for the second review's fixes) and merges only when Harel says so.
The old `master` duplicate was removed in 1.2.4.

## Unreleased (fix/muse-review)

Fixes from a second outside review, each checked against the code before it was changed:

- The car no longer spins forever after a load fails twice: giving up shows a failure screen
  instead of invalidating the screen into another load.
- Restore counts what will actually land on this phone, and refuses a file where nothing resolves
  rather than wiping the arrangement. A backup whose sections are all empty is rejected outright.
- Voicemail, blocked and answered-externally calls are neither talk time nor a call back: they no
  longer inflate the Recents minutes or clear the owed-call dot.
- The permission gate re-checks on return, so granting in Settings opens the app.
- The car's contacts list drops numberless people before the host's limit and says when it is
  showing a cut list; the recents list says so too, and the labels list obeys the host limit.
- The widget and the shortcuts fill their slots with people who have a number, and the widget
  refreshes when the direct-call setting changes.
- `tools/build-release.sh` starts from no APK, reports Gradle's exit status, and no longer passes
  its own attempt count to Gradle as a task.

## What is in 1.2.7

- Keypad: the typed number can be selected and copied like text, a copy button sits opposite
  add-contact at the same size, add-contact opens the form with the number filled in, and the delete
  glyph sits on the pad's third column.
- Recents filter chips hug their labels again instead of a minimum width stretching the short one.

## What is in 1.2.6

- Fifteen fixes from an outside review, each checked against the code before it was changed: the
  widget no longer stays blank or dials a work number, a missed-call badge is cleared only by a call
  that connected and a rejected call is never owed, call stats stop counting voicemail as talk time,
  a cold start no longer wipes the widget and shortcuts, the car reloads per session and no longer
  retries a failed load in a loop, birthdays without a year parse and impossible dates no longer
  crash the card, backup import shows what the file holds before replacing anything, the permission
  screen no longer dead-ends, shared vCards are escaped, the letter rail is a real touch target, and
  a restored favorite can no longer attach itself to a stranger.
- WhatsApp share works for numbers stored with a mixed `9720…` prefix or a foreign `00`.
- Contacts dial the number the phone treats as the contact's default, in the app and in the widget
  (`IS_SUPER_PRIMARY`, not `IS_PRIMARY`).
- Settings gains a switch to hide phone numbers in the favorites widget.
- The call line on a contact card says it covers the call log, which is what it does.
- Call-back reminders are not in this release; that work lives on `feature/callback-reminders`.

## What is in 1.2.5

- Car favorites: every favorite is reachable, not just the first six, and the label filter is a tile
  inside the grid, where the head unit actually draws it. The six was a hardcoded cap in the live
  tab plus the large tile size, which a host limits to six; the grid now asks the host for its own
  content limit, uses the medium tile size (five across on his head unit) and pages the overflow.
- Car letter keys: the letter is inside the tile image instead of a blank pale square, and "#"
  now holds the names that do not start with a letter instead of showing zero contacts.
- Recents filter chips scroll sideways, so the last chip stays a readable pill.
- Search ignores apostrophes and Hebrew quote marks: גסיקה finds ג׳סיקה and ג'סיקה, ראשל finds ראש״ל.
- Nicknames from the address book show on the contact card and are searchable in both search bars.
- Looking up a number that is not a contact opens a popup: Google search, share to Telegram or
  share to WhatsApp, both through the messengers' own share URLs.

## Screenshots

| Favorites | Contacts | Keypad | Recents |
|---|---|---|---|
| <img src="docs/screenshots/favorites.png" width="180"> | <img src="docs/screenshots/contacts.png" width="180"> | <img src="docs/screenshots/keypad.png" width="180"> | <img src="docs/screenshots/recents.png" width="180"> |

| Contact | Contact (dark) | Labels | Multi-select |
|---|---|---|---|
| <img src="docs/screenshots/contact-detail.png" width="180"> | <img src="docs/screenshots/contact-detail-dark.png" width="180"> | <img src="docs/screenshots/label-icons.png" width="180"> | <img src="docs/screenshots/contacts-select.png" width="180"> |

All screenshots are rendered from the app's own test harness with fabricated contacts and numbers.

## Features

**Favorites**
- Photo grid you can reorder by long-press and drag; the order persists.
- One tile per contact; a dot marks someone you still owe a call back.

**Contacts**
- Full contact list with sticky Hebrew letter headers.
- Label chips across the top filter the list. Their order is yours, and each surface can open on a default label.
- Long-press to start a multi-select: favorite, add or remove a label, share, done.
- Per-contact call history on the contact card.

**Favorites**
- A dot marks a favorite whose missed call you have not returned yet. Settings can turn it off.

**Search**
- Search on Contacts, matching names and numbers.
- A separate search over the call log on Recents, by name or by digits.
- Favorites filters with label chips, and the keypad filters as you type, so neither needs a field.
- Works in Hebrew and in English at the same time: the interface language does not restrict what you can find.

**Keypad**
- Filter contacts as you type, by digits or by T9 letters.
- Long-press delete clears the whole field.

**Recents**
- Call log with quick filters: all, not answered, incoming, contacts only, unknown only.
- A summary line for the last seven days: calls, unanswered, minutes of talk. Each contact card shows the same numbers for that person, all time.
- Unknown numbers offer to be saved as a contact or looked up with Google.

**Android Auto**
- Four car tabs: favorites, recents, contacts and keypad.
- Favorites open first, as a grid of people with the label filter on the icon strip. Contact rows carry the photo, the name and the number, and a contact with several numbers asks which one to dial.
- Search is the host's own search field and keyboard, not an on-screen alphabet, so a name can be found while driving without reading a keyboard. Every deeper screen has a back arrow.

**Everything else**
- Birthdays and notes from the address book show on the contact card: how many days to the birthday and the age being turned, and the note as it was written. Kesher shows them; editing stays in the contacts app.

- Your first four favorites also live as launcher shortcuts: long-press the Kesher icon and call them straight away.

- A home-screen widget shows your first four favorites, one tap from a call.
- Dark theme follows the system.
- Backup and restore to a file you choose: favorites, label order and per-surface defaults, written
  and then read back before the app says it saved, so a 0-byte backup cannot be reported as success.
- Interface language can be Hebrew or English independently of your contacts' language.

## Dialing

Kesher is an interface. A call is handed to whichever app on the phone actually places calls, so nothing about your carrier, SIM or account changes. If the device has no dialer that accepts the standard call intents, tapping a number does nothing.

## Install

Kesher is not on Google Play. Install it from an APK:

1. Download `Kesher-<version>.apk`.
2. Allow installs from your browser or file manager when Android asks.
3. Open the APK and install. Android may warn that the app is unknown; that is expected for a sideloaded build.

For the car, Android Auto only shows apps it recognises. Two ways in:

- **Android Auto developer mode:** enable developer mode in the Android Auto app, then "Unknown sources" in its developer settings. Kesher then appears in the launcher.
- **Desktop Head Unit:** for testing without a car, connect the phone to a computer running the Android Auto Desktop Head Unit and enable developer mode the same way.

The car app declares the lowest car API level the library supports, so any Android Auto host that runs templated calling apps can load it. It has been tested on one aftermarket head unit.

## Build

Requirements: JDK 21, Android SDK 36, Gradle 8.13.

```
./gradlew :app:assembleDebug          # debug APK
./gradlew :app:assembleRelease        # release APK
./gradlew :app:testDebugUnitTest      # unit and screenshot tests
```

Debug builds are signed with the same `personal` key as release builds, deliberately: there is one
phone and no computer in this workflow, so a debug build has to install over the release build he is
carrying without an uninstall (which would take the app's data). The trade is that a debug APK is
not distinguishable by its signature; the version name is. If that ever needs to change, both
signing configs change together.

Release builds are signed from `keystore.properties` in the repository root, which is not committed:

```
storeFile=app/your-release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Without that file the release build still runs and produces an unsigned APK. No signing material belongs in this repository.

Tests cover the app's screens through Paparazzi renders, the car templates, Hebrew and English resources, the backup format, and a real activity launch so a startup crash fails the build rather than the phone.

## Privacy

- Kesher has no `INTERNET` permission. Nothing leaves the device.
- Android's automatic cloud backup is switched off, so favorites, labels and settings are not copied to a Google account behind your back. Use Settings -> Backup to keep your own copy.
- Contacts, call history and settings are read from and stored on the phone only.
- A crash report is written to the app's own storage so it can be read from Settings; it is never uploaded.
- Sample data in the tests and screenshots is fabricated.

## Project layout

```
app/src/main/java/com/harelco/kesher/
  data/        contacts, call log, preferences, backup
  ui/screens/  favorites, contacts, contact card, keypad, recents, settings
  ui/components/
  car/         Android Auto templates
app/src/test/  unit, screenshot and manifest tests
```

## Status

Version 1.2.x. Built for one phone and one car at a time; expect rough edges on unusual contact stores. The docs in `docs/` are updated in the same commit as the code they describe.
