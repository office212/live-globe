# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 4790 ms (am start -W), first globe frame 6224 ms after process start
- run 2: activity drawn 3626 ms (am start -W), first globe frame 3724 ms after process start
- run 3: activity drawn 3239 ms (am start -W), first globe frame 5895 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=1.2 avg=829.52ms median=915.54ms p95=1637.42ms max=1907.38ms janks=3 frames=30 cpu_avg=718.17ms cpu_p95=1627.28ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 0 short scrolls, playing 50994 ms after the first tap (media session state PLAYING)

## 4. Playing in the background
- PASS: still playing 10 s after switching to the home screen
- PASS: still playing with the Settings app in front
- PASS: still playing 20 s after the screen went off
- notification: android.title=String (Al Arabiya FM) android.text=String (ערב הסעודית) 
- PASS: headphone/car PAUSE key paused it
- PASS: PLAY key resumed it
- PASS: Stop in the notification stopped playback (state 0)

## 5. A dead station
- PASS: after its retries the app says "התחנה לא משדרת כרגע" instead of spinning

## Screens, Hebrew and English
- screenshots s-he-* and s-en-*
## 6. Shared catalog edit seen by the app
- PASS: the edited name from the test copy of data/catalog.json shows in the app
- log: catalog refreshed: version 1, updated 2026-12-21, 63 aliases
- log: catalog refreshed: version 1, updated 2026-12-21, 63 aliases

Screenshots are next to this file.
