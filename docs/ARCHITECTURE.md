# Kesher architecture

How the app is put together, so someone who has never seen it (or an agent picking it up cold) can change it without breaking the Hebrew, the car, or the signing.

Kesher is a single-module Android app. It reads the phone's own address book and call log through `ContentResolver`, shows them in Jetpack Compose, and places calls by handing a `tel:` intent to whatever dialer the phone has. It owns exactly one kind of data itself: the user's arrangement (which contacts are favorites, in what order, and which labels they carry). It has no `INTERNET` permission and makes no network calls.

```
app/src/main/java/com/harelco/kesher/
  KesherApp.kt          Application: repositories, prefs, crash recorder
  MainActivity.kt       permissions gate, language and theme, Compose host
  ui/
    KesherRoot.kt       phone shell: tabs, search, selection bar, overlays
    KesherViewModel.kt  one view model for the whole app
    theme/Theme.kt      colors and typography
    components/         shared pieces (avatars, chips, search field, formatting)
    screens/            one file per screen
  car/                  Android Auto app (templates)
  data/                 repositories, prefs, backup format, models
  util/                 text matching, calling, contact actions, locale
app/src/main/res/
  values/               Hebrew, the default
  values-en/            English
  drawable/ mipmap-*/   icons and launcher
  xml/automotive_app_desc.xml
app/src/test/           unit, screenshot and manifest tests
```

## The pieces

| File | What it owns |
|---|---|
| `KesherApp.kt` | Lazy singletons for `ContactRepository`, `CallLogRepository`, `PrefsStore`. Installs the crash recorder that writes `last-crash.txt`. Builds the problem report the Settings screen can share. |
| `MainActivity.kt` | Asks for the three runtime permissions, re-checks them on every `ON_RESUME` (a permission granted in Settings returns through the lifecycle, not through the launcher, so a one-time check left the gate closed until a restart), then hosts Compose. Wraps the tree in a configuration context for the chosen language, provides `LocalLayoutDirection`, and pins `LocalActivityResultRegistryOwner` so the permission and file-picker launchers resolve. |
| `ui/KesherRoot.kt` | The phone shell: four tabs (favorites, recents, contacts, keypad), the contacts search field, the multi-select bar, and the overlays (contact card, unsaved-number card, settings, label sheet). |
| `ui/KesherViewModel.kt` | Holds contacts and the call log, mirrors the prefs flows, and implements every mutation the screens call. |
| `ui/screens/FavoritesScreen.kt` | Photo grid (three or four per row, the user's choice), label chips, reorder mode (drag), empty states. |
| `ui/screens/ContactsScreen.kt` | Full list with letter headers, selection, call and open actions. |
| `ui/screens/ContactDetailScreen.kt` | The contact card: numbers, per-contact history, call/SMS/WhatsApp/edit/share/delete. |
| `ui/screens/KeypadScreen.kt` | Dial pad; filters contacts by digits or T9 letters as you type, with a selectable number, a copy button and add-contact prefilled from it. |
| `ui/screens/RecentsScreen.kt` | Call log with quick filters and unknown-number actions. |
| `ui/screens/SearchResults.kt` | Results for the contacts search, name and number matches. |
| `ui/screens/SettingsScreen.kt` | Language, theme, direct-call toggle, favorites per row, per-surface default filter, backup/restore, crash report. |
| `ui/screens/ManageLabelsSheet.kt` | Create, rename, reorder, delete labels and pick their icons. |
| `ui/components/` | `Common.kt` (avatars, chips row, search field, empty state, selection), `Format.kt` (dates, durations, numbers), `LabelIcons.kt` (the icon set a label can carry). |
| `car/CarScreens.kt` | Car templates: the base screen (back action, error template, call helpers), search, the label filter, the number picker, the dial pad. |
| `car/CarMainScreen.kt` | The root car screen: the four tabs and their contents (favorites grid, recents, contacts list, keypad). |
| `car/CarData.kt` | Snapshot of contacts, favorites, recents, labels the car screens draw. |
| `car/CarLog.kt` | On-disk record of what the car path did, because the car host swallows exceptions. |
| `data/ContactRepository.kt` | Reads `ContactsContract` into `Contact` objects, grouped by contact id, sorted with a Hebrew collator. |
| `data/CallLogRepository.kt` | Reads `CallLog`, joins each row to a contact by number. |
| `data/PrefsStore.kt` | All app-owned state in `SharedPreferences` (`kesher.prefs`) plus the `StateFlow`s the UI collects. |
| `data/Backup.kt` | The JSON backup format and its parser. |
| `util/TextUtils.kt` | Hebrew folding, number normalization, T9, initials, name sorting, bidi-safe rendering helpers. |
| `util/CallStats.kt` | `statsOf(calls)` - calls, answered, missed and talk time; voicemail, blocked and answered-externally rows are neither answered nor talk time - and `recentCalls(calls, now, days)` for the last-week window. Pure arithmetic over `CallEntry`, no Android calls, so the numbers are unit-tested without a device. |

| `util/Birthdays.kt` | `nextBirthday`, `daysUntilBirthday` and `turningAge` - date arithmetic for the birthday line, with 29 February marked on 28 February in a plain year. |

| `util/FavoriteShortcuts.kt` | Publishes the first four favorites as launcher shortcuts, rebuilt whenever the list changes. Each shortcut places a call to that person's primary number. |

| `widget/FavoritesWidgetProvider.kt` | The home-screen widget: the first four favorites, each row a tap from a call (or the dialer, per `direct_call`). Reads the address book off the main thread and is redrawn when the favorites change, not on a timer. |
| `util/Calls.kt` | `ACTION_CALL` / `ACTION_DIAL`, add-contact, open contact. |
| `util/ContactActions.kt` | SMS, WhatsApp chat and WhatsApp calls, share as vCard, Google lookup, delete contact. |
| `util/Locale.kt` | `Context.withLanguage(tag)`, the configuration context that drives the language switch. |

## Data model

```kotlin
data class PhoneNumber(val number: String, val normalized: String, val label: String)

data class Contact(
    val id: Long,              // ContactsContract contact id
    val lookupKey: String,     // stable across syncs, used to open the system card
    val name: String,          // sanitized; falls back to the number when there is no name
    val photoUri: String?,
    val starred: Boolean,
    val numbers: List<PhoneNumber>,   // de-duplicated by normalized number
    val birthday: Birthday? = null,   // month and day always, year only when the contact has one
    val note: String? = null,         // the contact's note, shown but never edited here
)

data class CallEntry(
    val id: Long, val number: String, val normalized: String,
    val cachedName: String?, val type: Int, val date: Long,
    val durationSec: Long, val contactId: Long?,   // null when no contact matched
)
```

`normalized` is digits only, with `972` and `00972` rewritten to a leading `0`. `tailKey` is the last seven digits, used as a forgiving join key when a number is stored with a different prefix.

**App-owned state** lives in `SharedPreferences` under `kesher.prefs`:

| Key | Type | Meaning |
|---|---|---|
| `favorites` | JSON array of contact ids | Favorites, in the order the user arranged them |
| `labels` | JSON object `{contactId: [label, ...]}` | Labels per contact |
| `label_order` | JSON array of strings | Chip order; defaults to `עבודה`, `אישי`, `חברים` |
| `label_icons` | JSON object `{label: iconKey}` | Optional icon per label |
| `default_filter_phone` | string or absent | Which chip the phone opens on |
| `default_filter_car` | string or absent | Which chip the car opens on |
| `direct_call` | boolean, default true | Call straight away, or open the dialer first |
| `language` | `he` or `en` | Interface language, default `he` |
| `theme_mode` | `system`, `light`, `dark` | Theme |
| `favorites_columns` | int, default `3` | How many favorites the phone grid puts in a row: 3 or 4, clamped to that range. The car grid ignores it - the car host decides its own column count. |

Files in the app's private storage: `last-crash.txt` (last uncaught exception) and `car-log.txt` (capped at 64 KB).

**Writing a backup** (`data/BackupFile.kt`). The file is written with mode `wt` first and `w` as a
fallback, then read back and compared before the app calls it saved. A document created through the
system picker is not reliably truncated by `w`: the stream accepts the bytes and the file stays empty,
which is exactly the 0-byte backup he hit. The read-back exists so a toast can never claim a save that
did not land.

**Backup format** (`data/Backup.kt`), the only thing the app exports. Version 2 describes each
person by what actually identifies them, not only by the device's own id:

```json
{ "app": "kesher", "version": 2,
  "favorites": [12, 88],
  "favoriteRefs": [ { "id": 12, "lookupKey": "abc", "numbers": ["0521234567"] } ],
  "labelRefs":    [ { "lookupKey": "abc", "numbers": ["0521234567"], "labels": ["עבודה"] } ],
  "labelOrder": ["עבודה", "אישי"],
  "labels": { "12": ["עבודה"] } }
```

On restore each entry is resolved by lookup key first, then by normalized number. That is what
makes a backup survive a new phone or a re-synced account, where the ids are different. There is
no bare-id fallback: an entry that resolves to nobody is dropped. A version 1 file (ids only) is
restored as it is, which is right on the same phone and a guess on a new one.

`fromJson` returns `null` for anything that is not a Kesher backup: a file has to carry the `kesher` marker, a section that actually holds something (the marker with empty arrays is rejected - it used to restore as "no favorites, no labels" and wipe the arrangement), and a version this build knows. Importing the wrong file cannot wipe the arrangement, and a file carrying only the marker is rejected rather than restored as empty.

## How data flows

1. `KesherApp` creates the repositories and `PrefsStore` lazily.
2. `KesherViewModel.init` calls `refresh()`: contacts load on `Dispatchers.IO`, then the call log loads against that contact list, then `loading` goes false.
3. Screens collect `StateFlow`s with `collectAsStateWithLifecycle`. Prefs flows are exposed directly, so a change in `PrefsStore` reaches the UI without a round trip.
4. A `ContentObserver` on `ContactsContract.Contacts` reloads contacts when the address book changes (a new contact from Google Contacts, a sync, a delete elsewhere).
5. Call log rows are matched to contacts by normalized number, then by the last seven digits. Unmatched rows keep `contactId = null` and render as unknown numbers.

## Phone flows

**Startup.** `MainActivity` checks `READ_CONTACTS`, `READ_CALL_LOG` and `CALL_PHONE`. Missing: a full-screen explanation with a grant button. Granted: `KesherRoot`.

**Permissions.** The gate asks for contacts, call log and phone together. If he has tapped "don't ask again" the system dialog never appears again, so the gate also offers a button into the app's own settings page - without it the app was a dead end.

**Restore.** The file is read off the main thread and capped at 4 MB - a picked file is not trusted to be small, and a backup is a few kilobytes. An import is parsed, then shown as a confirmation before anything is applied, and the counts in it are what will actually land on this phone - a ref the restore cannot resolve is dropped, so it is not counted. The old flow replaced the whole arrangement the moment a file was picked. When no ref in the file resolves to a contact on this phone, the dialog says so and offers only a close button: the restore is not run, because it would wipe the current arrangement and bring nothing back.

**Restore safety.** A favorite is resolved by lookup key, then by number. There is no bare-id fallback: a stored id means nothing on another phone, and accepting one that happened to exist restored a favorite as a stranger. Unresolved favorites are dropped instead.

**Sharing.** vCard values are escaped (`\`, `;`, `,`, newlines), so a name or number cannot start a new property in the card that gets shared.

**Numbers.** The address-book query sorts `IS_SUPER_PRIMARY DESC`, so `Contact.primaryNumber` - the number a tile tap, a launcher shortcut and the card's call button use - is the contact's default number instead of whichever row the provider returned first. `IS_SUPER_PRIMARY`, not `IS_PRIMARY`: the super-primary flag is the one the platform defines as the default number for the contact, while `IS_PRIMARY` only marks the primary of its own kind (mobile, work), so it could pick a secondary number.

**Favorites.** Grid of three columns by default, four if `favorites_columns` says so (Settings has the choice); photo first. The avatar takes the cell's width whenever the cell is narrower than the standard 88dp, so it stays a circle at both column counts instead of being clipped into an oval. The car's grid is a separate surface and its per-row count is host-decided. Tap calls the primary number (or opens the dialer, per `direct_call`); long-press opens the contact card. Reorder is an explicit mode: drag to move, the new order is written to `favorites` immediately. Chips filter the grid by label; the chip order is the user's.

**Launcher shortcuts.** The first four favorites are published as dynamic shortcuts, so a long-press on the Kesher icon calls them directly. They are rebuilt when the favorites list changes; the cap is deliberate, because a launcher only shows a handful.

**Home-screen widget.** A Settings switch hides the numbers, so the widget shows names only; it is off by default and the widget redraws the moment it changes. Nothing is published before the address book has loaded: favorites start as
an empty list, so a cold start used to clear the shortcuts and the widget and republish them a
moment later. The widget's `onUpdate` takes `goAsync()` and finishes it when the rows are
written: without it the process can be killed the moment `onReceive` returns, leaving the widget
blank. Its query asks for `IS_SUPER_PRIMARY DESC` and lets a later super-primary row replace any other,
so a contact with several numbers dials the contact's default number instead of whichever row the
provider returned first - the same choice the tiles make.

A favorites widget shows the first four people, each row a tap from a call. It reads the address book on a background thread, so a redraw never blocks the launcher, and the app pushes a redraw when the favorites change instead of the widget waking on a timer. RemoteViews cannot add rows at runtime, so the layout carries four fixed rows and hides the ones it does not need.

**Favorites.** Grid of three columns, photo first. Tap calls the primary number (or opens the dialer, per `direct_call`); long-press opens the contact card. Reorder is an explicit mode: drag to move, the new order is written to `favorites` immediately. Chips filter the grid by label; the chip order is the user's.

**Missed-call badges.** A favorite whose latest call was missed or rejected and has not been
answered since carries a dot on its tile (a rejected call does not count as owed: he declined it, and only a real miss does; a voicemail, blocked or answered-externally row does not clear the dot either, because none of them is him calling the person back), computed by `contactsWithUnreturnedMissedCall` from the
call log. It is a setting (`missed_call_badges`, on by default): off means the favorites grid is
exactly as it was before the feature existed.

**Contacts.** Alphabetical list with letter headers, search field focused and keyboard raised on entry. The letter rail is a Material fast scroller: a letter can be tapped to jump to that section, and dragging the rail scrolls through the sections with the current letter shown in a bubble beside it. The bubble is positioned from the rail's own measured top and height, so it follows the finger rather than an assumed origin, and each letter change ticks the haptic motor. The screenshot test cannot drag a rendered frame, so `ContactsScreen` takes a `previewDragLetter` parameter that seeds the drag state for the `contactsFastScroll` render and is null everywhere in the app. While the keyboard is up the bottom navigation bar is not drawn: it would sit behind the keyboard anyway, and Scaffold would keep reserving its height as an empty band above the keyboard. Long-press starts multi-select; the selection bar offers favorite, label add/remove, share and done. A floating button opens Google's own add-contact form.

**Search.** Every search runs through `TextUtils.fold`, which strips niqqud, folds final letters
and removes apostrophe-like marks and both Hebrew quote marks. So "גסיקה", "ג'סיקה", "ג׳סיקה" and
"ג`סיקה" are the same query, and ראש״ל is found by ראשל. That is matching only: list order still
comes from `compareNames` and its Collator, which the quote marks do not touch.
Both search fields match a contact's nickname as well as the name and the numbers: the
nickname is a real field in the address book (`Nickname.CONTENT_ITEM_TYPE`, read in
`ContactRepository.readExtras` with birthdays and notes), so it is matched with the same folding
rules as a name. Each tab that needs a search has its own. Contacts carries the field: typing replaces the
tab body with results across every contact - name tokens (all tokens must match, Hebrew folded,
niqqud stripped) and digit matches against numbers. Recents carries a second field that searches
the call log itself, and it matches by the same rules as contacts - `TextUtils.nameMatches` (Hebrew
folded, niqqud stripped, every token must match) and `TextUtils.numberMatches` (the 972 rewrite),
so a name found on one screen is found on the other. It says so plainly when nothing matches rather
than showing an empty log, and its rows are rebuilt when the contact list changes, so a rename
reaches the log. Favorites has no
field on purpose, because the label chips are the filter there, and the keypad needs none because
it filters as digits are typed. Switching tabs clears the query, so a search never leaves a tab
showing results with no field to clear it.

**Keypad.** Digits typed build a query; contacts are filtered by number match and by T9 of the name. Long-press delete clears the field. The call button dials the typed number; when contacts match, tapping one opens it. The typed number sits in a `SelectionContainer`, so it can be selected in part or copied like any text, and the top row carries two buttons of the same 48dp size: add-contact on one side, copy on the other, which dims when there is nothing typed rather than disappearing and leaving the row lopsided. Add-contact hands the typed number to the contact form, so the form opens filled in. The delete button is the bare glyph - no circle behind it, by his call - and sits in the pad's third column - the same centre line as 3, 6, 9 and # - because the bottom row is laid out exactly like a key row (three 68dp slots, `SpaceEvenly`, the first empty) rather than as a centred fixed-width row, which had left the delete 7dp off that column.

**Unknown numbers.** The lookup button on a row that is not a contact opens `NumberLookupDialog`
rather than jumping to Google: a Google search of the number, plus share-to-Telegram and
share-to-WhatsApp. Both shares are plain URLs handed to the messenger, so the app still makes no
network call: `t.me/share/url?url=…&text=…` for Telegram (there is no `t.me/<bot>?text` form, which
is why a bot cannot be deep-linked) and `wa.me/?text=…` for WhatsApp. The URL builders are pure
functions on `ContactActions` and are covered by `LookupUrlsTest`.

**Recents.** Call log newest first, with filters for all / not answered / incoming / contacts only / unknown only. The chips are sized to their labels - a minimum width made the short one ("All") look stretched - and the row scrolls sideways: five chips do not fit a phone's width, and without the scroll the last one ("Unknown") was squeezed to one letter per line at the edge instead of staying a readable pill. Incoming means calls he answered - a missed call is incoming but it has its own filter, so counting it there would make both chips say something the word does not. Unknown rows offer save-as-contact, Google lookup, and open the number card. 
**Recents.** Call log newest first, with filters for all / not answered / contacts only / unknown only. A one-line summary above the filters adds up the last seven days: calls, the ones that went unanswered, and minutes of talk. Unknown rows offer save-as-contact, Google lookup, and open the number card.

**Contact card.** Numbers with labels, call and message actions, WhatsApp chat and call, per-contact call history with the same all-time arithmetic (calls, unanswered, minutes) above it, label toggles, favorite toggle, edit (system contact editor), share (vCard), delete (with confirmation; deletes every raw contact behind the aggregate).

**Birthdays.** `ContactRepository.parseBirthday` takes the three shapes the address book stores - `YYYY-MM-DD`, the same with a time part, and the year-less `--MM-DD` Google Contacts writes when no year is set. The year-less form used to parse as nothing, so the commonest kind of birthday never appeared. Impossible dates (Feb 30, Apr 31, month 13) are rejected at parse time rather than reaching `MonthDay.of` during composition, where they threw and took the card down. `BirthdayParseTest` covers both.

**Contact card.** The call numbers above the history come from the rows of the call log the card was built from - the log is capped at 400 rows - so the line says "within the call log" rather than implying all time. A merged contact can carry several notes; they are joined rather than reduced to the first row the provider returned. The contact's nickname, birthday and note when the address book has them, read-only: the birthday line says how many days away it is and the age being turned, and the note is shown as written. Numbers with labels, call and message actions, WhatsApp chat and call, per-contact call history, label toggles, favorite toggle, edit (system contact editor), share (vCard), delete (with confirmation; deletes every raw contact behind the aggregate).

**Settings.** Language, theme, direct call, per-surface default filter, manage labels, export/import backup, share the problem report.

**First launch.** While the address book is loading the body shows a spinner, not the empty states: an empty phone and a slow phone look the same otherwise.

## Car flows

The car app is a templated app (`androidx.car.app`), category `CALLING`. The host binds `KesherCarAppService`, which creates `KesherCarSession`, which returns `CarMainScreen`.

- The car app's strings, plurals and dates follow the language chosen in the app, not the phone's locale: the host hands the app its own context, so the choice is applied in `KesherCarScreen` through `withLanguage`.
- Placing a call from the car needs `CALL_PHONE`. Without it the app shows a notice on the car screen with a way back, instead of falling back to `ACTION_DIAL`, which would open a dialer on the phone's screen where a driver cannot see it. The phone's "direct call" setting is deliberately not consulted here: in the car, a call is always placed directly.
- `CarMainScreen` shows a loading state, calls `CarData.load`, and rebuilds a `TabTemplate` with four tabs: favorites, recents, contacts, keypad.
- The contacts tab drops numberless people before the host's list limit and adds a "more contacts" row that opens the letter grid when the list is cut; the recents tab adds a row saying older calls are in the phone app when the log is longer than the host shows; the labels list stops at the host limit less the two rows it always carries. Truncation is never silent: a driver cannot tell a short list from a cut one.
- `CarRecentsScreen` and `CarLettersScreen` are preview and test fixtures, not reachable from the session: the live tabs build their own content. They are kept because the Paparazzi renders and the car tests exercise them.
- `CarData` gives up after two failed loads per session rather than reloading on every template request, which was an immediate retry loop on the head unit when the failure was fast and persistent. Giving up does not call back: a callback invalidates the screen, which asks for a template, which loads again, so that callback alone was an invalidate loop with a spinner that never resolved. Once `CarData.givenUp` is set the screens show the failure template instead of the loading one. It loads contacts, call log, favorites, labels and the car default filter once per session, off the main thread, and invalidates the screen when done. The load is single-flight, only a successful load counts as loaded, and every caller waiting on a load in flight is called back. It also builds the letter counts, the id map, the pre-folded search index, and warms the photos the first screens need.
- Favorites tab: a grid whose first tile is the filter and whose people follow it. The filter tile
  carries the active label ("Filter · work", or "Filter · All") and opens the filter screen; it is
  a tile and not an action-strip icon because his host drew no action strip at all, which left the
  filters invisible. People fill the rest of the grid up to the host's own content limit, asked for
  through `ConstraintManager.getContentLimit(GRID)` where the car API level allows it (7 and up);
  below that the limit is unknown and nothing is capped. When favorites are left over, the last
  tile opens `CarAllFavoritesScreen`, which pages through the rest, so no favorite is dropped. The
  tile size is `ITEM_SIZE_MEDIUM`, because the host picks the column count from it and large gave
  three across where the native dialer shows five. `CarFavoritesScreen` - the screen that held the
  label-chip tiles - is gone: nothing routed to it, so it was a documented feature the host never
  drew, and the live tab carried a hardcoded `take(6)` that hid every favorite past the sixth.
- **Calling from the car** goes through `Calls.placeFromCar`, which uses `TelecomManager.placeCall`
  and not an activity intent. A car app is a background service, and a background app cannot start
  an activity on Android 10+, so `ACTION_CALL` from here is blocked without an error - the button
  just does nothing. Telecom needs `CALL_PHONE`; without it, or if telecom refuses, the car pushes
  a notice screen instead of pretending the call happened.
- Contacts tab: one alphabetical list with a search row at the top. Tapping a person calls them; a person with several numbers opens the number picker.
- Every list a car screen sends is cut to the host's own limit - the recents list and the letter rows to the list limit, the letter grid to the grid limit - instead of a hardcoded count or an unbounded list. Sending more than the host accepts is what made the item count unpredictable across hosts.
- Keypad tab: the host's keypad template with Hebrew letters as secondary key text. The typed number survives redraws and clears once the call is placed.
- Search: the first row of Contacts opens `CarLetterGridScreen`, the letter keys, not the host's
  `SearchTemplate`. While the car is moving the host allows voice search only, so a typing field is
  unusable exactly when it is needed; letters are buttons and stay usable, and they cover Hebrew as
  well as Latin. Each letter tile is a bitmap drawn in code (`CarIcons.glyphTile`): the letter alone
  in white on a transparent background. The earlier tile - a light rounded square with a dark
  letter - arrived in his car as a blank pale square, because a host tints an icon image to its own
  theme colour and that flattens a drawn background and its letter into one shape; a single-colour
  glyph keeps its shape whether or not it is tinted. `CarIconGlyphTest` reads the pixels of both, so
  the letter being in the image is checked, not assumed. The `#` key is not a letter and not a name
  prefix: it groups the names that do not start with a letter at all, through `CarData.contactsFor`,
  and shows the same count as the letters list. Matching a literal `#` found nobody.
  The `SearchTemplate` screen that used to serve search is gone: nothing routed to
  it once the letter grid took over, and dead screens are worse than missing ones because they look
  like working features. `CarData.search` is currently reachable only from tests - the letter screens group by first letter,
they do not search - and it does not index nicknames, so anything that starts using it again has to
add them first.
- The filter screen ticks the label that is active, so a driver does not have to remember it, and lists "All" and every label in his order, plus the head unit's numbers (car API
  level and the two content limits) at the end: that row is the only way to see what a given host
  actually permits, because the app can only ask, never decide.
- Every favorite stays reachable: the grid fills to the host's limit and its last tile opens the
  paged list of the rest, and that list pages with a "more favorites" row, so nothing is ever
  silently dropped. The diagnostics row - the car API level and the grid and list limits - sits on the filter screen,
  which is one press from favorites on every host; it used to sit at the end of the favorites list,
  where a host generous enough to show every favorite made it unreachable.
- Avatars are cropped to a circle in `CarIcons.circularAvatar` before they reach the host, because a
  list row's image slot is square and will not round itself. Recents puts the call type in the end
  image where the host supports it (car API 8+); the subtitle spells it out either way.
- The favorites grid uses `ITEM_SIZE_MEDIUM`, because the host derives the column count from the
  item size and large gave three across where the native dialer shows five. The preview renderer
  in this repo does not model item size, so the column count can only be checked on a head unit.
- How many items a screen may show is the host's number, not ours: `contentLimit()` asks
  `ConstraintManager` for the grid and list limits (car API level 7 and up, uncapped below that).
  The favorites grid and the contacts list use it instead of the fixed six and twenty-five they
  used to truncate to.
- Search: the letter grid and the letter screens, matched through `CarData.search` over the
  pre-folded index - every token of the query must appear in the name, or the digits must appear in
  a number. The host's own `SearchTemplate` was removed: it allows voice only while the car moves,
  which is the one moment search is wanted.
- Every pushed screen carries an explicit BACK header action, and the error screen offers one only when there is a stack to pop.

**Two things that will bite you in the car path:**
1. `androidx.car.app.AppInfo` throws `IllegalArgumentException("Min API level not declared in manifest (androidx.car.app.minCarApiLevel)")` during the host handshake if the manifest meta-data is missing. The host then shows "has encountered an unexpected error" before any app code runs. The manifest carries `androidx.car.app.minCarApiLevel = 1`; `CarScreensTest` asserts the merged manifest so it cannot silently disappear.
2. The host catches its own exceptions, so a crash never reaches the app's uncaught handler. Anything that goes wrong in the car path has to be written to `CarLog` to be visible at all.

## Language, RTL and numbers

- `values/` is Hebrew and is the default; `values-en/` is English. Strings are never hardcoded in composables.
- The language is a display choice, not a data filter: Hebrew contacts are found and shown in English mode, in the phone and in the car.
- `MainActivity` wraps the tree in `Context.withLanguage(tag)` and provides `LocalContext`, `LocalResources`, `LocalConfiguration` and `LocalLayoutDirection`, so a switch takes effect without restarting.
- Phone numbers are rendered with `ltrIsolated` (U+2066 … U+2069) so a number inside a Hebrew sentence keeps its digits in order.
- Names are sanitized (`TextUtils.sanitizeName`) of direction marks and zero-width characters before display, because a name made only of marks used to render an empty row.

## Tests

58 tests, all JVM (Robolectric and Paparazzi), no device needed.

A render named "English" does not prove the English interface: Paparazzi resolves strings in the app's default language whatever frame the test asks for, so every snapshot carries Hebrew text. The English side is covered by `StringsCoverageTest` (both files carry the same keys, and the language switch returns English at runtime), not by a picture. Treat the renders as layout proof.

| File | Covers |
|---|---|
| `TextUtilsTest` | Folding, normalization, T9, initials, name matching |
| `PrefsStoreTest` | Favorites, labels, chip order, defaults, rename and delete |
| `BackupTest` | Round trip, foreign file rejection |
| `BackupFileTest` | The backup write lands and is read back; a provider that writes nothing is reported as a failure; an empty backup is never written |
| `LocaleTest` | Both resource sets exist and the language switch resolves |
| `MainActivityLaunchTest` | Launches the real activity with and without permissions (a startup crash fails the build) |
| `CarScreensTest` | Every car template renders, no screen sends a custom-titled action, every pushed screen has a back action, search matching, plus the manifest meta-data assertion |
| `CarPreviewRenderTest` | Draws each car template to a PNG in `build/reports/car-preview` for eyeballing. An approximation of a host, not a capture |
| `StringsCoverageTest` | Every string exists in both languages, and the language switch returns that language at runtime |
| `ScreenshotTest` | Paparazzi renders of every screen, light and dark |

## Building, signing, testing, screenshots

Toolchain: **JDK 21**, Android SDK 36, Gradle 8.13 (a wrapper is included: `./gradlew`). `compileSdk 36`, `minSdk 28`, `targetSdk 36`. JDK 21 is not a preference: Paparazzi 2.0.0-alpha06 ships Kotlin 2.4 metadata, so the Kotlin plugin is pinned at 2.4.21 and its Gradle plugin needs a JDK 21 runtime. A clone that pins Kotlin 2.2.x fails to compile the test sources with "Module was compiled with an incompatible version of Kotlin" - that is a version mismatch, not a code error.

```bash
./gradlew :app:assembleDebug          # debug APK
./gradlew :app:assembleRelease        # release APK
./gradlew :app:testDebugUnitTest      # all 58 tests
./gradlew :app:recordPaparazziDebug   # re-record the golden screenshots
./gradlew :app:verifyPaparazziDebug   # compare against them
```

**Version numbers and the way back.** Android refuses to install a lower `versionCode` over a higher one, whatever the signing key: a test build cannot be rolled back by installing the release APK again, only by uninstalling (which takes the app's data with it). So every test build handed out gets a recovery twin: the release code, built unchanged, with a `versionCode` above the highest one handed out and `versionName` suffixed `-recovery`. Installing it is an ordinary upgrade - same package, same key, higher code - so favorites, labels, columns and settings survive.
Current numbering: 1.2.6 release = 30, 1.2.7-test (callback reminders) = 31, 1.2.6-recovery = 32, 1.2.7 release = 33, 1.2.8-test (muse review fixes, unmerged) = 34, 1.2.7-recovery = 35. The next test build is 36, and its recovery twin 37. Keep the counter in this paragraph up to date whenever a build leaves the machine.

**Build box limits.** This project is built on a 2 GB, 2 CPU machine with no swap. `gradle.properties`
owns the JVM settings for that reason: `-Xmx1000m`, metaspace capped at 400 MB, no parallel workers,
Kotlin compilation in-process (one JVM instead of two), no daemon. Never pass
`-Dorg.gradle.jvmargs` on the command line - a bigger heap does not speed R8 up, it gets the whole
container OOM-killed, which is what took the box down mid-build on 2026-01-01. Run the screenshot suite one method at a time (`--tests 'com.harelco.kesher.ScreenshotTest.recents'`):
all twenty Paparazzi renders in one invocation have killed the box twice. Use
`tools/build-release.sh [attempts]` instead: it runs `assembleRelease` and repeats it, because an
invocation can be cut short while R8 is running and every step before R8 is up-to-date on the next
run, so the build finishes without anyone changing flags. It starts by deleting
`app/build/outputs/apk/release/app-release.apk`, so a leftover from an earlier build cannot pass for a
fresh one, stops as soon as the file exists, and its attempt count is its own argument (never passed
on to Gradle, which failed with "task not found" and then reported no APK for a build that never
started).

Before anything release-shaped, run `scripts/check-clean-clone.sh` (optionally with a branch name):
it clones that branch into a temp directory and compiles the test sources from scratch. That check
exists because a version string was once edited without git noticing it - same file size, so the
stat cache reported a clean tree - and the pushed build file pinned a Kotlin version that could not
compile the tests. Every local build passed; a clean clone could not build at all.

**Size.** Release builds run R8 with resource shrinking, from v1.2.4 on. Measured on the 1.2.2 tree
before it was switched on: 26.2 MB unminified, 3.0 MB with R8. That removed a whole class of trouble -
before R8 the APK sat within a few KB of the 25 MiB delivery cap, which is why the launcher mipmaps are
lossless WebP and why a 1.2.2 test build had to be post-processed to fit. With R8 on, the release is an
ordinary signed Gradle build again.

The keep rules in `proguard-rules.pro` cover what the platform instantiates by name and R8 cannot see:
the app class, the activity, the car service, the call-screening service, the
widget provider, and the general "keep subclasses of" rules for those platform base classes. A missing
rule shows up as a crash on the screen that needs the removed code, so a crash report names the fix.

On a small machine add `--max-workers=1`; a 1 GB Gradle heap is already set in `gradle.properties`. A single run of the whole suite needs
more than this 1 GB build box gives it: the test JVM is killed (exit 137) once the Paparazzi
renders join the same run. Run it in two halves - the plain JVM suites first, then
`ScreenshotTest` and `CarPreviewRenderTest` - and every class still runs.

**Signing.** Release builds are signed from `keystore.properties` in the repo root, which is not committed. Debug builds use the standard debug key, so a leaked debuggable build cannot install over a release one:

```
storeFile=app/kesher-release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Without that file the build still runs and produces an unsigned release, so a fresh clone never needs a key. `.gitignore` covers `*.jks`, `*.keystore` and `keystore.properties`, and the keystore and its password were scrubbed from the history. `android:dataExtractionRules` excludes everything Kesher owns from cloud backup and device transfer, on top of `allowBackup="false"`.

**Screenshots.** Paparazzi renders every screen without a device. Output lands in `app/build/reports/paparazzi/debug/`, with a run manifest in `runs/*.js` mapping each render name to its PNG. The README images are copied from there, so they always match the current UI and always use fabricated data.

**App icon.** One artwork, five densities, three shapes: `ic_launcher_foreground` for the adaptive
icon (the artwork scaled so its diagonal fits Android's 72dp safe circle inside the 108dp canvas,
so no launcher mask clips it), `ic_launcher` and `ic_launcher_round` for launchers without adaptive
icons (white square and white circle, the artwork at 66% width), and `ic_launcher_monochrome` for
themed icons. The background is `@color/ic_launcher_background`, white, and the artwork keeps a
transparent background so the same files work on it. Regenerate all of them from one source image
rather than editing a density by hand.

**APK delivery.** Release APKs are uploaded to the user's Google Drive area and installed by sideload. The car route needs Android Auto developer mode with unknown sources enabled, or the Desktop Head Unit.

## Keeping this file true

Every change that alters a flow, the data model, a storage key, a permission, a screen or the
build/test procedure updates this file (and the README where it is user-facing) in the same
commit as the change. A doc that describes last week's app is worse than no doc, because it is
believed. If a claim here cannot be checked against the code in a minute, it is too detailed.

## Changing things

- **New string:** add it to `values/strings.xml` (Hebrew) and `values-en/strings.xml` (English). A string that exists in only one file falls back to Hebrew in English mode.
- **New label icon:** add the drawable, then add the key to `ui/components/LabelIcons.kt` so it appears in the picker.
- **New car screen:** push it from the current `Screen` and register the template in `CarScreens.kt`; add a render test in `CarScreensTest`.
- **New screen on the phone:** add a file under `ui/screens`, wire it in `KesherRoot`, and add a Paparazzi render to `ScreenshotTest`.

## Accessibility

TalkBack is the reason several details look the way they do. Every icon button carries a
content description that names its action, not its drawing (`keypad_call` says Call, not
"keypad"); actions that only exist on a long press carry a long-press label, so the gesture is
announced instead of hidden; and every tap target is at least 48dp even when the glyph inside is
smaller. What is left is a first slice, not a finished pass: contrast, focus order on the
favorites grid, and the car screens' announcements are unchecked.

## Known limitations

- At runtime favorites, labels and chip order are keyed by contact id, which is stable on one device and across syncs of the same account. A backup no longer depends on that: it carries lookup keys and numbers, so a restore onto another phone lands on the right people. A version 1 backup, which only had ids, is still a same-phone operation.
- Deleting a contact asks for `WRITE_CONTACTS` at the moment of the delete, not at startup, and goes through the aggregate contact so the provider and each sync adapter do their own part.
- Call log rows are joined to contacts by normalized number and then by the last seven digits, so two contacts whose numbers share a seven-digit tail can be confused in Recents.
- Contact type labels (`נייד`, `בית`, `עבודה`) are hardcoded Hebrew in `ContactRepository`, so they stay Hebrew in the English interface. They should move to resources.
- The car path reloads its snapshot per session, so a filter chosen in the car is not remembered across sessions; only the saved car default is.

## Ideas, not built

Things he asked to keep for later. Nothing here is a promise of behaviour.

- **Relative time in Recents.** "23 min ago" instead of, or next to, the call's clock time. It
  belongs to the Recents row formatting (`ui/components/Format.kt` and `RecentsScreen`), and the
  call's own time has to stay readable - the row is also the record of when the call happened.
- **Duplicate merge on import.** Not built; waiting on his rule for what counts as a duplicate
  (same number only, or same name too).
- **Unknown-number carrier and region.** Advised to skip: the number's carrier is not something
  the address book or the call log can answer offline.
