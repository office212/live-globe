# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 3665 ms (am start -W), first globe frame 3595 ms after process start
- run 2: activity drawn 2352 ms (am start -W), first globe frame 1758 ms after process start
- run 3: activity drawn 2698 ms (am start -W), first globe frame 2732 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=9.8 avg=102.20ms median=104.01ms p95=138.55ms max=141.12ms janks=0 frames=30 cpu_avg=44.01ms cpu_p95=83.01ms dist=3.60 hires=true
- GlobeFPS fps=8.9 avg=112.21ms median=104.95ms p95=174.81ms max=184.11ms janks=3 frames=30 cpu_avg=48.56ms cpu_p95=105.29ms dist=3.60 hires=true
- GlobeFPS fps=10.2 avg=97.60ms median=93.47ms p95=153.98ms max=159.23ms janks=2 frames=30 cpu_avg=42.16ms cpu_p95=76.07ms dist=3.60 hires=true
- GlobeFPS fps=10.0 avg=100.50ms median=92.92ms p95=178.96ms max=190.81ms janks=2 frames=30 cpu_avg=51.89ms cpu_p95=171.92ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- FAIL: found=1, media state 

## 4. Playing in the background
- FAIL: state  after home
- FAIL: state  with Settings in front
- FAIL: state  with the screen off
- notification: android.title=String (קול ברמה בדיקת עריכה) android.text=String (ישראל) 
- FAIL: after PAUSE key state 
- FAIL: after PLAY key state 
- PASS: Stop in the notification stopped playback (state none)

## 5. A dead station
- test station not found in the list

## Screens
## 6. Shared catalog edit seen by the app
- PASS: the edited name from the test copy of data/catalog.json shows in the app
- log: catalog refreshed: version 1, updated 2026-12-21, 63 aliases
- log: catalog refreshed: version 1, updated 2026-12-21, 63 aliases

Screenshots are next to this file.
