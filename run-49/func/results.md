# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 3835 ms (am start -W), first globe frame 5158 ms after process start
- run 2: activity drawn 2484 ms (am start -W), first globe frame 4551 ms after process start
- run 3: activity drawn 2838 ms (am start -W), first globe frame 4171 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=7.6 avg=131.12ms median=126.32ms p95=181.71ms max=213.76ms janks=1 frames=30 cpu_avg=73.99ms cpu_p95=127.40ms dist=3.60 hires=true
- GlobeFPS fps=7.7 avg=130.59ms median=126.13ms p95=183.91ms max=199.97ms janks=0 frames=30 cpu_avg=63.79ms cpu_p95=110.18ms dist=3.60 hires=true
- GlobeFPS fps=7.1 avg=141.14ms median=133.36ms p95=197.63ms max=245.82ms janks=1 frames=30 cpu_avg=91.28ms cpu_p95=167.58ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 0 short scrolls, playing 21992 ms after the first tap (media session state PLAYING)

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
- PASS: 2 taps, no scrolling, playing 31910 ms after the first tap (media session PLAYING, now playing: כאן 11)
- PASS: choosing 540p changed the picture to TV picture 960x540
- fullscreen: mCurrentRotation=ROTATION_0
- FAIL: zap: before "כאן 11" after "כאן 11"
- FAIL: no previous-channel button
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
