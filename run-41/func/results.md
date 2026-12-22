# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 4961 ms (am start -W), first globe frame 7055 ms after process start
- run 2: activity drawn 4316 ms (am start -W), first globe frame 5724 ms after process start
- run 3: activity drawn 3658 ms (am start -W), first globe frame 5350 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=2.5 avg=398.00ms median=170.79ms p95=1312.49ms max=1424.07ms janks=9 frames=30 cpu_avg=300.45ms cpu_p95=1045.55ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 0 short scrolls, playing 23618 ms after the first tap (media session state PLAYING)

## 4. Playing in the background
- PASS: still playing 10 s after switching to the home screen
- PASS: still playing with the Settings app in front
- PASS: still playing 20 s after the screen went off
- notification: android.title=String (קול ברמה בדיקת עריכה) android.text=String (ישראל) 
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
- FAIL: alarm: state 0; 12-22 01:33:00.088  8439  8439 I LiveGlobe: service: playing Alarm test 12-22 01:33:40.090  8439  8439 I LiveGlobe: alarm: the station is not playing, ringing instead 
- PASS: an alarm whose station is dead rings with the phone's alarm sound
- PASS: no refused or late foreground start in the log

## 4b. Taps from open to כאן 11 playing
- PASS: 2 taps, no scrolling, playing 26438 ms after the first tap (media session PLAYING, now playing: כאן 11)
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
