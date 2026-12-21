# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 4498 ms (am start -W), first globe frame 5305 ms after process start
- run 2: activity drawn 3233 ms (am start -W), first globe frame 2421 ms after process start
- run 3: activity drawn 2876 ms (am start -W), first globe frame 2085 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=9.9 avg=100.58ms median=101.53ms p95=124.42ms max=132.14ms janks=0 frames=30 cpu_avg=45.32ms cpu_p95=86.63ms dist=3.60 hires=true
- GlobeFPS fps=9.8 avg=102.16ms median=100.08ms p95=135.82ms max=142.02ms janks=0 frames=30 cpu_avg=47.38ms cpu_p95=86.71ms dist=3.60 hires=true
- GlobeFPS fps=9.6 avg=103.90ms median=106.51ms p95=137.93ms max=155.28ms janks=0 frames=30 cpu_avg=44.18ms cpu_p95=81.22ms dist=3.60 hires=true
- GlobeFPS fps=9.5 avg=105.52ms median=95.62ms p95=180.32ms max=185.00ms janks=3 frames=30 cpu_avg=51.01ms cpu_p95=134.33ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 0 short scrolls, playing 20905 ms after the first tap (media session state PLAYING)

## 4. Playing in the background
- PASS: still playing 10 s after switching to the home screen
- PASS: still playing with the Settings app in front
- PASS: still playing 20 s after the screen went off
- notification: android.title=String (Al Arabiya FM) android.text=String (ערב הסעודית) 
- PASS: headphone/car PAUSE key paused it
- PASS: PLAY key resumed it
- PASS: Stop in the notification stopped playback (state 0)

## 5. A dead station
- test station not found in the list

## Screens, Hebrew and English
- screenshots s-he-* and s-en-*
## 6. Shared catalog edit seen by the app
- FAIL: edited name not shown
