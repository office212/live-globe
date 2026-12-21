# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 3244 ms (am start -W), first globe frame 4410 ms after process start
- run 2: activity drawn 2706 ms (am start -W), first globe frame 3768 ms after process start
- run 3: activity drawn 2591 ms (am start -W), first globe frame 4974 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=3.8 avg=264.00ms median=154.55ms p95=894.95ms max=931.86ms janks=8 frames=30 cpu_avg=210.82ms cpu_p95=880.08ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 0 short scrolls, playing 22238 ms after the first tap (media session state PLAYING)

## 4. Playing in the background
- PASS: still playing 10 s after switching to the home screen
- PASS: still playing with the Settings app in front
- PASS: still playing 20 s after the screen went off
- notification: android.title=String (קול ברמה בדיקת עריכה) android.text=String (ישראל) 
- PASS: headphone/car PAUSE key paused it
- PASS: PLAY key resumed it
- PASS: Stop in the notification stopped playback (state 0)

## 4b. Taps from open to כאן 11 playing
- PASS: 2 taps, no scrolling, playing 21119 ms after the first tap (media session PLAYING, now playing: כאן 11)
- session: PlaybackState {state=PLAYING(3), position=18879, buffered position=30860, speed=1.0, updated=326860, actions=7340031, custom actions=[Action:mName='Stop, mIcon=2131034265, mExtras=Bundle[mParcelledData.dataSize=140]], active item id=0, error=null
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
