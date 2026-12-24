# Live Globe for Android (native)

A native Android app, not a WebView: the globe is drawn with OpenGL ES 3, and radio plays through Media3 in a foreground media service.

## What is shared with the website

One file, `data/catalog.json`, in the repository root. Both sides read it.

| | Website | Android app |
|---|---|---|
| Countries: Hebrew and English names, coordinates, time zone | `countries.js` loads it from `data/catalog.json` | Built into the APK at build time, then downloaded from GitHub Pages on every launch and saved |
| Dictionary: Hebrew names, alias spellings, stream matching rules, fixed streams (Kol Barama), TV channel ids, ordering | `aliases.js` loads it from `data/catalog.json` | Same as above |
| Radio stations per country | Radio Browser, live | Radio Browser, live, saved per country |
| TV channel lists | iptv-org, live | stage 2 |
| Country borders and shapes | `vendor/countries-110m.json` | `assets/borders.bin` and `assets/shapes.bin`, generated from that same file by `tools/make-geo.js` |

One edit to `data/catalog.json` on `main` reaches the website at its next page load, and the app at its next launch. The app never needs a new APK for a station fix.

## Stages

1. **Stage 1 (done):** the globe, and radio that keeps playing in the background.
2. **Design round (this build):** everything around the globe rebuilt as the website's design system, written down in [`DESIGN.md`](DESIGN.md). Same tokens, fonts, icons and flags as the site. With it, the first stage 2 pieces: search (Hebrew and English, the dictionary first), countries, favourites and recently played.
3. **Still to come:** TV (HLS, כאן 11, fullscreen, picture-in-picture, quality, swipe zapping), categories, light theme, sleep timer and alarm.

## Where things are

- Globe tab: the hero names the country on the globe; **תחנות ב…** opens its sheet, with the best-known stations as chips on top. **הפתיעו אותי** plays a popular station from there.
- Top bar: search and settings. Settings has the language, the frame-rate display and the station-list version.
- Globe tools on the side: zoom in, zoom out, back to my country.
- Tab bar: גלובוס, מדינות, חיפוש, ספרייה (favourites and recent).
- Radio bar at the bottom: tap it for the full player (previous, next, volume, favourite, more from the country, stop).

## Screens without a phone

`./gradlew testDebugUnitTest` renders every screen in Hebrew and English on the JVM (Robolectric) into `app/build/screens`, over a still of the globe (`src/debug/assets`, never in the release APK). CI does the same, and then tours the real app on an emulator.

## Building

`./gradlew assembleDebug` needs the Android SDK (`local.properties` with `sdk.dir`). Release builds only happen in CI (`.github/workflows/android.yml`): the keystore comes from the repository secrets, the certificate is checked against the permanent key's SHA-256, and the APK goes to Releases:

https://github.com/office212/live-globe/releases/latest/download/live-globe.apk

`ci/acceptance.sh` runs the acceptance test on an emulator in CI and pushes screenshots and numbers to the `ci-evidence` branch.

Everything in the app that other people made is listed on its page **רישיונות קוד פתוח** (from About, or Settings), with the full text of each licence, offline. The list is in `ui/Licenses.kt`; `LicensesTest` fails when a library goes into the APK without a line there. A new picture, font or table needs its line added by hand.

Earth imagery: NASA Blue Marble (via three-globe, MIT) and NASA Black Marble 2016. Fonts: Heebo and Karantina (SIL OFL), the same as the website.
