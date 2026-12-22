# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 1954 ms (am start -W), first globe frame 3517 ms after process start
- run 2: activity drawn 2408 ms (am start -W), first globe frame 3978 ms after process start
- run 3: activity drawn 2668 ms (am start -W), first globe frame 2705 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=9.1 avg=109.96ms median=102.26ms p95=153.28ms max=155.53ms janks=0 frames=30 cpu_avg=54.03ms cpu_p95=102.07ms dist=3.60 hires=true
- GlobeFPS fps=9.7 avg=103.11ms median=101.43ms p95=122.87ms max=124.64ms janks=0 frames=30 cpu_avg=51.78ms cpu_p95=82.91ms dist=3.60 hires=true
- GlobeFPS fps=8.5 avg=117.02ms median=116.53ms p95=160.72ms max=165.73ms janks=0 frames=30 cpu_avg=72.23ms cpu_p95=126.14ms dist=3.60 hires=true
- GlobeFPS fps=9.3 avg=108.01ms median=105.48ms p95=137.60ms max=144.41ms janks=0 frames=30 cpu_avg=60.83ms cpu_p95=103.40ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 0 short scrolls, playing 21166 ms after the first tap (media session state PLAYING)

## 4. Playing in the background
- PASS: still playing 10 s after switching to the home screen
- PASS: still playing with the Settings app in front
- PASS: still playing 20 s after the screen went off
- PASS: the player's notification is there: "קול ברמה בדיקת עריכה", buttons: Seek to previous item Pause Seek to next item Stop
- PASS: the notification shade shows "קול ברמה בדיקת עריכה"
- PASS: "previous" button in the shade
- PASS: "next" button in the shade
- PASS: "pause" button in the shade
- PASS: "stop" button in the shade
- PASS: headphone/car PAUSE key paused it
- PASS: PLAY key resumed it and it goes on
- PASS: Stop in the notification stopped playback (state 0)

## 4b. Taps from open to כאן 11 playing
- PASS: 2 taps, no scrolling, playing 20236 ms after the first tap (media session PLAYING, now playing: כאן 11)
- PASS: choosing 540p changed the picture to TV picture 960x540
- PASS: full screen turned the picture sideways (mCurrentRotation=ROTATION_90)
- PASS: a sideways swipe on the picture zapped from "כאן 11" to "FreeTV Music"
- PASS: "הערוץ הקודם" went back to כאן 11
- PASS: Back shrank the TV to the floating window
- PASS: picture in picture (pinned window) while the channel plays, state 3
- PASS: after a restart the home screen offers the last channel ("להמשיך לצפות ב…")
- PASS: radio replaced the TV: now playing קול ברמה בדיקת עריכה, one media session, notification records: 1

## 5. A dead station
- PASS: after its retries the app says "התחנה לא משדרת כרגע" instead of spinning

## 6. Shared catalog edit seen by the app
- PASS: the edited name from the test copy of data/catalog.json shows in the app
- log: catalog refreshed: version 1, updated 2026-12-21, 63 aliases
- log: catalog refreshed: version 1, updated 2026-12-21, 63 aliases

Emulator still answering at the end.
Screenshots are next to this file.
- PASS: no crash and no "not responding" of the app in the whole run
