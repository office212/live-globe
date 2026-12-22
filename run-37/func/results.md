# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 3939 ms (am start -W), first globe frame 3702 ms after process start
- run 2: activity drawn 4224 ms (am start -W), first globe frame 3862 ms after process start
- run 3: activity drawn 3128 ms (am start -W), first globe frame 4250 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=5.9 avg=169.41ms median=162.62ms p95=225.25ms max=234.74ms janks=0 frames=30 cpu_avg=88.59ms cpu_p95=141.27ms dist=3.60 hires=true
- GlobeFPS fps=2.0 avg=497.34ms median=286.61ms p95=1512.32ms max=1690.87ms janks=11 frames=30 cpu_avg=419.02ms cpu_p95=1239.61ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 0 short scrolls, playing 21030 ms after the first tap (media session state PLAYING)

## 4. Playing in the background
- PASS: still playing 10 s after switching to the home screen
- PASS: still playing with the Settings app in front
- PASS: still playing 20 s after the screen went off
- notification:  
- PASS: headphone/car PAUSE key paused it
- PASS: PLAY key resumed it
- Stop button not found in the expanded notification (see 06-notification.png)

## 4a. Playing with the app's screen destroyed
- FAIL: NEXT without the app: before "קול ברמה בדיקת עריכה" after "קול ברמה בדיקת עריכה", state 3
- PASS: PREVIOUS went back to "קול ברמה בדיקת עריכה"
- PASS: the service is in the foreground
- PASS: no network for 45 s: still in the foreground, waiting
- PASS: playing again after the network came back
- PASS: the app opened again shows "קול ברמה בדיקת עריכה", still playing
- PASS: the sleep timer paused the radio with the screen off and the app's screen destroyed
- FAIL: PLAY after the timer gave state 2
- FAIL: alarm: state 0; 12-21 23:51:00.230  8242  8242 I LiveGlobe: service: playing Alarm test 12-21 23:51:40.231  8242  8242 I LiveGlobe: alarm: the station is not playing, ringing instead 
- PASS: an alarm whose station is dead rings with the phone's alarm sound
- PASS: no refused or late foreground start in the log

## 4b. Taps from open to כאן 11 playing
- PASS: 2 taps, no scrolling, playing 30222 ms after the first tap (media session PLAYING, now playing: כאן 11)
- FAIL: after choosing 540p the picture is: TV picture 1920x1080
- fullscreen: mCurrentRotation=ROTATION_90
- PASS: a sideways swipe on the picture zapped from "כאן 11" to "קשת 12"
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
