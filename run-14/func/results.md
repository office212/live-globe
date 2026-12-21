# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 2776 ms (am start -W), first globe frame 5169 ms after process start
- run 2: activity drawn 2633 ms (am start -W), first globe frame 3570 ms after process start
- run 3: activity drawn 2265 ms (am start -W), first globe frame 2702 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=11.5 avg=86.81ms median=89.50ms p95=102.17ms max=103.22ms janks=0 frames=30 cpu_avg=36.35ms cpu_p95=69.88ms dist=3.60 hires=true
- GlobeFPS fps=10.7 avg=93.27ms median=92.61ms p95=117.84ms max=196.57ms janks=1 frames=30 cpu_avg=47.52ms cpu_p95=98.97ms dist=3.60 hires=true
- GlobeFPS fps=10.5 avg=94.85ms median=91.08ms p95=148.22ms max=182.56ms janks=2 frames=30 cpu_avg=43.57ms cpu_p95=96.01ms dist=3.60 hires=true
- GlobeFPS fps=10.6 avg=94.49ms median=91.77ms p95=132.97ms max=134.08ms janks=0 frames=30 cpu_avg=34.98ms cpu_p95=83.59ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 0 short scrolls, playing 19842 ms after the first tap (media session state PLAYING)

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
- PASS: the edited name from the test copy of data/catalog.json shows in the app
- log: catalog refreshed: version 1, updated 2026-12-21, 63 aliases
- log: catalog refreshed: version 1, updated 2026-12-21, 63 aliases

Screenshots are next to this file.
