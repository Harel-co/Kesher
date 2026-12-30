# קשר (Kesher)

A contacts and calling *interface* for Android and Android Auto. It reads the phone's
address book and call log, shows them the way Harel wants them, and hands every call to
the system telecom stack. It is not a dialer and never owns call audio.

Package `com.harelco.kesher` · minSdk 28 · targetSdk 36 · Kotlin + Jetpack Compose (Material 3).

## What it does

**Phone**
- **מועדפים (home)**: 3-column grid of large contact photos taken from the address book.
  Tap calls, long-press opens the contact card. `סידור` switches to drag-to-reorder; the
  order is stored locally, keyed by contact id, so it survives address book syncs.
- **Label filter chips** across the top in YouTube style. Labels are his own (defaults
  עבודה / אישי / חברים), assigned per contact from the contact card. Chip order is editable
  and persisted, and the same filter narrows the favorites in the car.
- **שיחות**: call log grouped by day, call-type icons with missed in red, tap opens that
  person's card with their full history, long-press or the call button dials back.
- **אנשי קשר**: the whole address book grouped by letter with a Hebrew-aware jump index on
  the side. Only letters that have contacts are offered.
- **חיוג**: dial pad that filters people as digits are typed, matching the number and the
  T9 spelling of a name in Hebrew or English. Keys keep 1-2-3 left to right in RTL.
- **Search** on every page, over names and numbers, Hebrew and English: folds Hebrew final
  letters (ך=כ), ignores niqqud, and offers to dial or save a typed number.
- **Add contact** opens Google's own insert-contact form; editing opens the system editor.

**Android Auto** (templated Car App Library app, category `androidx.car.app.category.CALLING`)
- Root menu, then: favorites as a photo grid that respects his order and label filter
  (6 tiles per grid page, with a full-list screen beyond that), recent calls for calling
  back, a letter index built only from letters that have contacts including Hebrew א-ת,
  the people under each letter, and a dial pad using the host's `TelephoneKeypadTemplate`
  with Hebrew letters as the key subtitles.

## Two decisions worth knowing

**The app stays an interface.** Calls go out as `ACTION_CALL` (needs `CALL_PHONE`) and fall
back to `ACTION_DIAL`, which opens the native dialer with the number filled in. The app does
not take the default-dialer role and does not implement `InCallService`, so the system owns
calling, audio and the in-call screen. That is what Harel asked for, and it means a bug here
cannot swallow his calls.

**Android Auto calling is a labs category.** Google's current docs (developer.android.com/
training/cars → supported app categories) list "Communication - calling labs": buildable with
the Car App Library plus the Telecom Jetpack library, publishable only to internal and closed
testing tracks. Full Play compliance would need the Telecom integration; this build declares
the category and hands calls to system telecom, which is what a sideloaded personal build can
do. A sideloaded app only appears in Android Auto after enabling developer mode in the
Android Auto app and turning on "Unknown sources".

## Build

```bash
# JDK 21 + Android SDK 36 (see /workspace/toolchain.sh for the exact setup)
JAVA_HOME=~/tc/jdk21 ANDROID_HOME=~/tc/sdk ~/tc/gradle-8.13/bin/gradle :app:assembleDebug
```

Screenshots of the phone screens render on the JVM without a device:

```bash
JAVA_HOME=~/tc/jdk21 ANDROID_HOME=~/tc/sdk ~/tc/gradle-8.13/bin/gradle :app:testDebugUnitTest \
  --tests "com.harelco.kesher.ScreenshotTest"
# PNGs: app/build/reports/paparazzi/debug/images
```

## Layout

```
app/src/main/java/com/harelco/kesher/
  data/        ContactRepository, CallLogRepository, PrefsStore, models
  util/        TextUtils (Hebrew folding, T9), Calls (intents), ContactPhotos
  ui/          KesherRoot (tabs + search), KesherViewModel
  ui/screens/  Favorites, Recents, Contacts, Keypad, ContactDetail, SearchResults, ManageLabels
  ui/components/ Avatar, chips, formatting, empty states
  car/         CarAppService, session, templated screens, CarData snapshot
app/src/test/  ScreenshotTest (Paparazzi)
```

Favorites, labels and the chip order live in SharedPreferences as small JSON blobs
(`PrefsStore`). The address book itself is only read, never written, so edits made in Google
Contacts show up on the next load.

## Not verified yet

- The Android Auto screens have been compiled, not driven on a real head unit.
- Contact photos, permissions and the call hand-off need one run on the actual phone.
