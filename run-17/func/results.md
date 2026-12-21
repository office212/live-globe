# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 3136 ms (am start -W), first globe frame 4493 ms after process start
- run 2: activity drawn 4037 ms (am start -W), first globe frame 4017 ms after process start
- run 3: activity drawn 2620 ms (am start -W), first globe frame 4013 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=6.8 avg=148.04ms median=142.95ms p95=189.76ms max=217.36ms janks=0 frames=30 cpu_avg=99.50ms cpu_p95=146.25ms dist=3.60 hires=true
- GlobeFPS fps=2.2 avg=456.52ms median=383.36ms p95=905.70ms max=1150.59ms janks=8 frames=30 cpu_avg=378.69ms cpu_p95=867.10ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 0 short scrolls, playing 20956 ms after the first tap (media session state PLAYING)

## 4. Playing in the background
- PASS: still playing 10 s after switching to the home screen
- PASS: still playing with the Settings app in front
- PASS: still playing 20 s after the screen went off
- notification: android.title=String (קול ברמה בדיקת עריכה) android.text=String (ישראל) 
- PASS: headphone/car PAUSE key paused it
- PASS: PLAY key resumed it
- PASS: Stop in the notification stopped playback (state 0)

## 4b. Taps from open to כאן 11 playing
- FAIL: found=0, media state 
- fullscreen: 
- FAIL: zap: before "" after ""
- FAIL: no previous-channel button
- FAIL: no floating window after Back
- FAIL: last channel not offered after restart
- radio after TV: state , now playing , media sessions for the app: 0, notification records: 0

## 5. A dead station
- test station not found in the list

## 6. Shared catalog edit seen by the app
- FAIL: edited name not shown

Screenshots are next to this file.
