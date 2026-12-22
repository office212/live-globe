# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 3933 ms (am start -W), first globe frame 6303 ms after process start
- run 2: activity drawn 4152 ms (am start -W), first globe frame 5330 ms after process start
- run 3: activity drawn 4983 ms (am start -W), first globe frame 6237 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=6.4 avg=156.20ms median=154.29ms p95=165.97ms max=297.18ms janks=1 frames=30 cpu_avg=87.84ms cpu_p95=109.80ms dist=3.60 hires=true
- GlobeFPS fps=5.6 avg=177.20ms median=165.67ms p95=258.06ms max=307.38ms janks=1 frames=30 cpu_avg=116.58ms cpu_p95=253.38ms dist=3.60 hires=true
- GlobeFPS fps=6.0 avg=167.88ms median=163.34ms p95=221.88ms max=256.62ms janks=0 frames=30 cpu_avg=71.20ms cpu_p95=121.26ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 0 short scrolls, playing 25487 ms after the first tap (media session state PLAYING)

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
- PASS: 2 taps, no scrolling, playing 23967 ms after the first tap (media session PLAYING, now playing: כאן 11)
- PASS: choosing 540p changed the picture to TV picture 960x540
- fullscreen: mCurrentRotation=ROTATION_90
- PASS: a sideways swipe on the picture zapped from "כאן 11" to "Yalduti Songs"
- PASS: "הערוץ הקודם" went back to כאן 11
- PASS: Back shrank the TV to the floating window
- PASS: picture in picture (pinned window) while the channel plays, state 3
- PASS: after a restart the home screen offers the last channel ("להמשיך לצפות ב…")
- PASS: radio replaced the TV: now playing קול ברמה בדיקת עריכה, one media session, notification records: 1

## 5. A dead station
- FAIL: no dead-station message within 60 s

## 6. Shared catalog edit seen by the app
- PASS: the edited name from the test copy of data/catalog.json shows in the app
- log: catalog refreshed: version 1, updated 2026-12-21, 63 aliases
- log: catalog refreshed: version 1, updated 2026-12-21, 63 aliases

Emulator still answering at the end.
Screenshots are next to this file.
- PASS: no crash and no "not responding" of the app in the whole run
