# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 4235 ms (am start -W), first globe frame 4377 ms after process start
- run 2: activity drawn 2524 ms (am start -W), first globe frame 2961 ms after process start
- run 3: activity drawn 2252 ms (am start -W), first globe frame 2234 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=6.5 avg=154.65ms median=151.29ms p95=199.46ms max=231.39ms janks=0 frames=30 cpu_avg=76.82ms cpu_p95=135.96ms dist=3.60 hires=true
- GlobeFPS fps=6.6 avg=151.97ms median=146.04ms p95=213.46ms max=219.45ms janks=0 frames=30 cpu_avg=66.73ms cpu_p95=105.80ms dist=3.60 hires=true
- GlobeFPS fps=6.9 avg=145.14ms median=144.53ms p95=175.31ms max=219.98ms janks=0 frames=30 cpu_avg=58.56ms cpu_p95=86.15ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 4 short scrolls, playing 47974 ms after the first tap (media session state PLAYING)

## 4. Playing in the background
- PASS: still playing 10 s after switching to the home screen
- PASS: still playing with the Settings app in front
- PASS: still playing 20 s after the screen went off
- notification: android.title=String (קול ברמה בדיקת עריכה) android.text=String (ישראל) 
- PASS: headphone/car PAUSE key paused it
- PASS: PLAY key resumed it
- PASS: Stop in the notification stopped playback (state 0)

## 5. A dead station
- PASS: after its retries the app says "התחנה לא משדרת כרגע" instead of spinning

## Screens
## 6. Shared catalog edit seen by the app
- PASS: the edited name from the test copy of data/catalog.json shows in the app
- log: catalog refreshed: version 1, updated 2026-12-21, 63 aliases
- log: catalog refreshed: version 1, updated 2026-12-21, 63 aliases

Screenshots are next to this file.
