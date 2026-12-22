# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 2770 ms (am start -W), first globe frame 5026 ms after process start
- run 2: activity drawn 2447 ms (am start -W), first globe frame 3806 ms after process start
- run 3: activity drawn 2063 ms (am start -W), first globe frame 2129 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=9.8 avg=102.54ms median=105.10ms p95=118.95ms max=133.92ms janks=0 frames=30 cpu_avg=52.75ms cpu_p95=91.13ms dist=3.60 hires=true
- GlobeFPS fps=9.5 avg=105.62ms median=102.84ms p95=127.95ms max=179.53ms janks=1 frames=30 cpu_avg=61.08ms cpu_p95=95.22ms dist=3.60 hires=true
- GlobeFPS fps=8.8 avg=113.34ms median=110.19ms p95=152.80ms max=225.15ms janks=1 frames=30 cpu_avg=75.25ms cpu_p95=144.97ms dist=3.60 hires=true
- GlobeFPS fps=9.7 avg=103.19ms median=102.09ms p95=119.00ms max=145.40ms janks=0 frames=30 cpu_avg=44.86ms cpu_p95=89.14ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 0 short scrolls, playing 20519 ms after the first tap (media session state PLAYING)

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
- PASS: 2 taps, no scrolling, playing 21717 ms after the first tap (media session PLAYING, now playing: כאן 11)
- PASS: choosing 540p changed the picture to TV picture 960x540
- fullscreen: mCurrentRotation=ROTATION_90
- PASS: a sideways swipe on the picture zapped from "כאן 11" to "Yalduti Songs"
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
