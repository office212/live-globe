# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 5201 ms (am start -W), first globe frame 5937 ms after process start
- run 2: activity drawn 3404 ms (am start -W), first globe frame 6048 ms after process start
- run 3: activity drawn 4691 ms (am start -W), first globe frame 5920 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=5.8 avg=173.81ms median=165.17ms p95=291.75ms max=318.91ms janks=2 frames=30 cpu_avg=94.76ms cpu_p95=238.34ms dist=3.60 hires=true
- GlobeFPS fps=2.4 avg=419.52ms median=384.76ms p95=904.47ms max=1109.79ms janks=9 frames=30 cpu_avg=337.59ms cpu_p95=847.32ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 0 short scrolls, playing 20967 ms after the first tap (media session state PLAYING)

## 4. Playing in the background
- PASS: still playing 10 s after switching to the home screen
- PASS: still playing with the Settings app in front
- PASS: still playing 20 s after the screen went off
- notification: android.title=String (קול ברמה בדיקת עריכה) android.text=String (ישראל) 
- PASS: headphone/car PAUSE key paused it
- PASS: PLAY key resumed it
- PASS: Stop in the notification stopped playback (state 0)

## 4b. Taps from open to כאן 11 playing
- FAIL: found=1, media state 7
- session: PlaybackState {state=ERROR(7), position=0, buffered position=0, speed=0.0, updated=416986, actions=7339703, custom actions=[Action:mName='Stop, mIcon=2131034265, mExtras=Bundle[mParcelledData.dataSize=140]], active item id=0, error=Source error
- fullscreen: mCurrentRotation=ROTATION_90
- PASS: a sideways swipe on the picture zapped from "כאן 11" to "קשת 12"
- PASS: "הערוץ הקודם" went back to כאן 11
- PASS: Back shrank the TV to the floating window
- PASS: picture in picture (pinned window) while the channel plays, state 7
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
