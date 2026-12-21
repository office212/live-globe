# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 4189 ms (am start -W), first globe frame 4107 ms after process start
- run 2: activity drawn 4847 ms (am start -W), first globe frame 5707 ms after process start
- run 3: activity drawn 3443 ms (am start -W), first globe frame 5182 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=7.2 avg=139.29ms median=139.25ms p95=176.67ms max=217.85ms janks=0 frames=30 cpu_avg=64.74ms cpu_p95=134.30ms dist=3.60 hires=true
- GlobeFPS fps=7.1 avg=140.25ms median=132.39ms p95=179.09ms max=249.44ms janks=1 frames=30 cpu_avg=63.65ms cpu_p95=91.61ms dist=3.60 hires=true
- GlobeFPS fps=7.2 avg=139.65ms median=135.85ms p95=178.72ms max=193.99ms janks=0 frames=30 cpu_avg=56.41ms cpu_p95=96.13ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 0 short scrolls, playing 21527 ms after the first tap (media session state PLAYING)

## 4. Playing in the background
- PASS: still playing 10 s after switching to the home screen
- PASS: still playing with the Settings app in front
- PASS: still playing 20 s after the screen went off
- notification:  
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
