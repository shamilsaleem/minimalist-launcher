# Minimalist Launcher

A lightweight, fast, open source Android launcher built with native Android only.

The home screen is mostly a large clock on a black background. No ads, no
analytics, no tracking and no third party libraries.

![Minimalist Launcher](docs/banner.png)

## Features

- **Home screen** with a large clock, the date (`SAT 13th December`), the next
  alarm and today's screen time. Swipe down on Home to open Android quick
  settings, or double tap on Home to launch a configurable app (none by
  default).
- **Adan times** (optional) above the clock showing all five daily prayer times
  (Fajr, Dhuhr, Asr, Maghrib, Isha) with the next prayer highlighted. Disabled
  by default (`None`); set a location slug in Launcher Settings to fetch and
  cache that year's timetable from `api.azantimes.in` until the next year.
- **Four shortcuts** for Phone, Messages, Calculator and Pay. The app behind
  each shortcut is configurable.
- **Search** from the bottom bar: Google-style suggestions, two configurable AI
  buttons (Claude and ChatGPT by default), installed app results and web search
  with the selected search engine.
- **Custom search shortcuts** in the search field. Type a shortcut followed by a
  space to switch the search mode; the lens icon becomes a circular shortcut
  logo, AI buttons hide, and the placeholder changes to match:
  - `.cl ` searches contacts and calls the selected contact.
  - `.wa ` searches contacts and opens the selected contact in WhatsApp.
  - `.ex ` tracks expenses; `.ex 100` adds an expense (Space or the keyboard
    Search action saves it).
  - `.yt ` searches YouTube with suggestions and enables the suggestion arrow.
  - `.ytm ` searches YouTube Music with suggestions and enables the arrow.
  - `.ai ` sends the query to the first configured AI provider.
  Type `.` to see every shortcut in a two-column grid with its icon and
  `.prefix - name` label. Continue typing letters to filter shortcuts (for
  example `.y` shows `.yt` and `.ytm`); if nothing matches, the field falls back
  to normal search with Google suggestions above and app results below. After
  adding an expense the launcher returns to the home screen. Press Backspace at
  the start of the field (or on an empty field) to remove the shortcut and
  return to normal search and apps. Contact results show the contact photo, or
  a colored circle with the first letter when no photo exists. Shortcut search
  only runs when a known shortcut and a space are entered; all other queries
  behave as normal search.
- **Expenses** app with a coin logo, available in All Apps and search as well
  as from Launcher Settings, showing the total expense at the top, monthly
  totals, all entries, and edit/delete actions for each entry. Expenses are
  stored locally on the device.
- **All Apps** screen, opened by swiping in either direction. Lists normal,
  cloned and work profile apps alphabetically. Special characters and digits
  come first, then A to Z. The app logo is shown circular on the right.
  Launcher Settings and Expenses appear as apps with their logos and can be
  found by searching in All Apps.
- **Long press menu** for any app with Close, Uninstall, App info and the app's
  own launcher shortcuts.
- **Launcher Settings** for clock format, clock and interface fonts, home
  shortcuts, double tap home app, Adan location, search engine, AI providers,
  wallpaper and wallpaper intensity.
- **About** screen with developer and social links.
- Installs and uninstalls are picked up without restarting the launcher.
- Back never exits the launcher.

## Requirements

- Android 8.0 (API 26) or newer.
- JDK 17 or newer.
- Android SDK platform 35 and build-tools 35.0.0, or a compatible set.

## Building

Point Gradle at your SDK with a `local.properties` file in the project root:

```properties
sdk.dir=/path/to/Android/Sdk
```

Build the debug APK:

```bash
./gradlew assembleDebug
```

The APK is written to:

```
app/build/outputs/apk/debug/app-debug.apk
```

Install it on a connected device:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Build a release APK with R8 and resource shrinking enabled:

```bash
./gradlew assembleRelease
```

The unsigned release APK is written to
`app/build/outputs/apk/release/app-release-unsigned.apk`.

## Setting as the default launcher

1. Install and open Minimalist Launcher.
2. Accept the prompt to set it as the default home app.
3. If the prompt was dismissed, open **Settings > Apps > Default apps > Home app**
   and select **Minimalist Launcher**, or use the **Default launcher** row in
   Launcher Settings.

Usage Access is requested once so the launcher can show today's screen time.
It can also be granted later from Launcher Settings.

## Project structure

```
app/src/main/java/com/minimalist/launcher/
  MainActivity.kt        Home, All Apps, search overlay and gestures
  SwipePager.kt          Two-page circular pager and swipe gestures
  AppRepository.kt       Cached app list across profiles, package callbacks
  SettingsActivity.kt    Launcher Settings
  AboutActivity.kt       About screen
  ThemedDialogs.kt       Themed message, chooser and input dialogs
  AdanRepository.kt      Annual Adan timetable fetch and local year cache
  Prefs.kt               SharedPreferences access
  Providers.kt           Built-in search engines and AI providers
  AppEntry.kt            An installed activity
  UiUtil.kt              Fonts, dp helper, circular icon cropping, letter avatars
  MaxHeightListView.kt   Bounded list used by the search overlay
  DefaultLauncher.kt     Default home role detection and Settings fallback
  SearchShortcuts.kt     Custom .cl/.wa/.ex/.yt/.ytm/.ai shortcut definitions
  SearchEditText.kt      Search field with Backspace-at-start handling
  Contacts.kt            On-device contacts query and avatar colors
  ExpensesActivity.kt    Expense totals, monthly summary and entry editing
  ExpenseRepository.kt   Local expense storage and amount parsing
```

## Privacy

- Network requests are limited to Google autocomplete search suggestions (sent
  over `HttpURLConnection` on a background thread and cancelled when the query
  changes; `.yt` and `.ytm` reuse the same endpoint with the YouTube dataset)
  and the optional annual Adan timetable fetch from `api.azantimes.in` when an
  Adan location is configured (cached locally for the year; no request is made
  when set to None).
- Contacts are read on-device only for `.cl` and `.wa` searches after
  Contacts permission is granted. Calling a contact uses the Phone permission;
  if it is not granted, the dialer is opened instead. Nothing is uploaded.
- No data is collected or shared. Settings and expenses stay in local
  `SharedPreferences`.

## Fonts

The clock font is Outfit and the interface font is Inter. Both are licensed
under the SIL Open Font License. The bundled files are subset to Latin glyphs
to keep the APK small.

## License

MIT. See [LICENSE](LICENSE).
