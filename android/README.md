# Live Globe for Android (native)

A native Android app, not a WebView: the globe is drawn with OpenGL ES 3, and radio plays through Media3 in a foreground media service.

## What is shared with the website

One file, `data/catalog.json`, in the repository root. Both sides read it.

| | Website | Android app |
|---|---|---|
| Countries: Hebrew and English names, coordinates, time zone | `countries.js` loads it from `data/catalog.json` | Built into the APK at build time, then downloaded from GitHub Pages on every launch and saved |
| Dictionary: Hebrew names, alias spellings, stream matching rules, fixed streams (Kol Barama), TV channel ids, ordering | `aliases.js` loads it from `data/catalog.json` | Same as above |
| Radio stations per country | Radio Browser, live | Radio Browser, live, saved per country |
| TV channel lists | iptv-org, live | iptv-org, live, a copy kept on the phone |
| Country borders and shapes | `vendor/countries-110m.json` | `assets/borders.bin` and `assets/shapes.bin`, generated from that same file by `tools/make-geo.js` |

One edit to `data/catalog.json` on `main` reaches the website at its next page load, and the app at its next launch. The app never needs a new APK for a station fix.

## What it does

The globe, radio that keeps playing in the background, live TV, and the website's other functions around them. [`docs/web-inventory.md`](docs/web-inventory.md) goes through the website function by function (W1 to W516) and says for each whether the app has it, has it partly, or does not need it on a phone. Not in the app yet: the flat map and Chromecast.

Everything around the globe follows the website's design system, written down in [`DESIGN.md`](DESIGN.md).

## Where things are

- Tab bar: בית, גלו, חיפוש, ספרייה, עוד.
- **עוד** leads to the settings, and from there to About and to the licences.
- Radio bar at the bottom: tap it for the full player.

## Screens without a phone

`./gradlew testDebugUnitTest` renders every screen in Hebrew and English on the JVM (Robolectric) into `app/build/screens`, over a still of the globe (`src/debug/assets`, never in the release APK). CI does the same, and then tours the real app on an emulator.

## Building

`./gradlew assembleDebug` needs the Android SDK (`local.properties` with `sdk.dir`). Release builds only happen in CI (`.github/workflows/android.yml`): the keystore comes from the repository secrets, the certificate is checked against the permanent key's SHA-256, and the APK goes to Releases:

https://github.com/office212/live-globe/releases/latest/download/live-globe.apk

`ci/acceptance.sh` runs the acceptance test on an emulator in CI and pushes screenshots and numbers to the `ci-evidence` branch.

Everything in the app that other people made is listed on its page **רישיונות קוד פתוח** (from About, or Settings), with the full text of each licence, offline. The list is in `ui/Licenses.kt`; `LicensesTest` fails when a library goes into the APK without a line there. A new picture, font or table needs its line added by hand.

Earth imagery: NASA Blue Marble (via three-globe, MIT) and NASA Black Marble 2016. Fonts: Heebo and Karantina (SIL OFL), the same as the website.
