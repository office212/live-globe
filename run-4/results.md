# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 4135 ms (am start -W), first globe frame 2479 ms after process start
- run 2: activity drawn 2806 ms (am start -W), first globe frame 2678 ms after process start
- run 3: activity drawn 2670 ms (am start -W), first globe frame 2776 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=7.9 avg=126.20ms median=124.38ms p95=151.11ms max=224.04ms janks=1 frames=30 cpu_avg=62.19ms cpu_p95=119.73ms dist=3.60 hires=true
- GlobeFPS fps=8.2 avg=121.66ms median=122.57ms p95=159.80ms max=189.92ms janks=0 frames=30 cpu_avg=53.90ms cpu_p95=115.42ms dist=3.60 hires=true
- GlobeFPS fps=8.5 avg=118.22ms median=117.92ms p95=134.53ms max=141.38ms janks=0 frames=30 cpu_avg=47.72ms cpu_p95=82.61ms dist=3.60 hires=true
- GlobeFPS fps=8.3 avg=119.93ms median=120.13ms p95=153.67ms max=209.94ms janks=1 frames=30 cpu_avg=41.45ms cpu_p95=100.51ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 4 short scrolls, playing 40675 ms after the first tap (media session state PLAYING)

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
