# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 4072 ms (am start -W), first globe frame 6126 ms after process start
- run 2: activity drawn 3996 ms (am start -W), first globe frame 6395 ms after process start
- run 3: activity drawn 4527 ms (am start -W), first globe frame 5933 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=2.3 avg=439.80ms median=200.38ms p95=1067.41ms max=1266.08ms janks=14 frames=30 cpu_avg=358.85ms cpu_p95=1037.20ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 0 short scrolls, playing 28253 ms after the first tap (media session state PLAYING)

## 4. Playing in the background
- PASS: still playing 10 s after switching to the home screen
- PASS: still playing with the Settings app in front
- PASS: still playing 20 s after the screen went off
- notification: android.title=String (קול ברמה בדיקת עריכה) android.text=String (ישראל) 
- PASS: headphone/car PAUSE key paused it
- PASS: PLAY key resumed it
- PASS: Stop in the notification stopped playback (state 0)

## 4b. Taps from open to כאן 11 playing
- PASS: 2 taps, no scrolling, playing 21372 ms after the first tap (media session PLAYING, now playing: כאן 11)
- session: PlaybackState {state=PLAYING(3), position=17322, buffered position=30000, speed=1.0, updated=366435, actions=7340031, custom actions=[Action:mName='Stop, mIcon=2131034265, mExtras=Bundle[mParcelledData.dataSize=140]], active item id=0, error=null
- fullscreen: mCurrentRotation=ROTATION_90
- FAIL: zap: before "כאן 11" after "כאן 11"
- FAIL: no previous-channel button
- FAIL: no floating window after Back
- PASS: after a restart the home screen offers the last channel ("להמשיך לצפות ב…")
- radio after TV: state 3, now playing כאן 11, media sessions for the app: 1, notification records: 2

## 5. A dead station
- PASS: after its retries the app says "התחנה לא משדרת כרגע" instead of spinning

## 6. Shared catalog edit seen by the app
- PASS: the edited name from the test copy of data/catalog.json shows in the app
- log: catalog refreshed: version 1, updated 2026-12-21, 63 aliases
- log: catalog refreshed: version 1, updated 2026-12-21, 63 aliases

Emulator still answering at the end.
Screenshots are next to this file.
