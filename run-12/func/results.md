# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 4248 ms (am start -W), first globe frame 5670 ms after process start
- run 2: activity drawn 4196 ms (am start -W), first globe frame 4531 ms after process start
- run 3: activity drawn 3309 ms (am start -W), first globe frame 4624 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=6.9 avg=144.36ms median=138.81ms p95=189.62ms max=220.66ms janks=0 frames=30 cpu_avg=69.80ms cpu_p95=141.96ms dist=3.60 hires=true
- GlobeFPS fps=7.0 avg=142.38ms median=142.83ms p95=165.97ms max=267.61ms janks=1 frames=30 cpu_avg=63.31ms cpu_p95=103.98ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 0 short scrolls, playing 17890 ms after the first tap (media session state PLAYING)

## 4. Playing in the background
- PASS: still playing 10 s after switching to the home screen
- PASS: still playing with the Settings app in front
- PASS: still playing 20 s after the screen went off
- notification: android.title=String (קול ברמה בדיקת עריכה) android.text=String (ישראל) 
- PASS: headphone/car PAUSE key paused it
- PASS: PLAY key resumed it
- PASS: Stop in the notification stopped playback (state 0)

## 5. A dead station
- PASS: after its retries the app says "התחנה לא משדרת כרגע" instead of spinning

## 6. Shared catalog edit seen by the app
- FAIL: edited name not shown

Screenshots are next to this file.
