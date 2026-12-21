# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 3568 ms (am start -W), first globe frame 4331 ms after process start
- run 2: activity drawn 3257 ms (am start -W), first globe frame 3414 ms after process start
- run 3: activity drawn 3296 ms (am start -W), first globe frame 4177 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=6.7 avg=148.84ms median=141.96ms p95=211.68ms max=225.36ms janks=0 frames=30 cpu_avg=80.12ms cpu_p95=168.06ms dist=3.60 hires=true
- GlobeFPS fps=7.3 avg=136.30ms median=134.95ms p95=157.44ms max=197.61ms janks=0 frames=30 cpu_avg=57.63ms cpu_p95=86.69ms dist=3.60 hires=true
- GlobeFPS fps=7.2 avg=138.27ms median=137.29ms p95=174.94ms max=176.85ms janks=0 frames=30 cpu_avg=52.50ms cpu_p95=80.92ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 4 short scrolls, playing 49534 ms after the first tap (media session state PLAYING)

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
