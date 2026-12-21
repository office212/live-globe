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

1. **Stage 1 (this build):** the globe, and radio that keeps playing in the background. Country panel with its stations, the "near me" button, the notification and media controls.
2. **Stage 2, after the owner has tried stage 1:** Hebrew and English search, TV (HLS, fullscreen, picture-in-picture, quality, swipe zapping, last channel remembered), favourites, recent, categories, light theme, sleep timer and alarm.

## Building

`./gradlew assembleDebug` needs the Android SDK (`local.properties` with `sdk.dir`). Release builds only happen in CI (`.github/workflows/android.yml`): the keystore comes from the repository secrets, the certificate is checked against the permanent key's SHA-256, and the APK goes to Releases:

https://github.com/office212/live-globe/releases/latest/download/live-globe.apk

`ci/acceptance.sh` runs the acceptance test on an emulator in CI and pushes screenshots and numbers to the `ci-evidence` branch.

Earth imagery: NASA Blue Marble (via three-globe, MIT) and NASA Black Marble 2016. Fonts: Heebo and Karantina (SIL OFL), the same as the website.
