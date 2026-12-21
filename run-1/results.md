# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 4077 ms (am start -W), first globe frame 3470 ms after process start
- run 2: activity drawn 4971 ms (am start -W), first globe frame 2945 ms after process start
- run 3: activity drawn 2841 ms (am start -W), first globe frame 3069 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=6.6 avg=151.26ms median=147.84ms p95=219.29ms max=240.50ms janks=1 frames=30 dist=3.60 hires=true
- GlobeFPS fps=6.7 avg=149.30ms median=140.30ms p95=168.03ms max=366.89ms janks=1 frames=30 dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- FAIL: found=0, media state 

## 4. Playing in the background
- FAIL: state  after home
- FAIL: state  with Settings in front
- FAIL: state  with the screen off
- notification:  
- FAIL: after PAUSE key state 
- FAIL: after PLAY key state 
- Stop button not found in the expanded notification (see 06-notification.png)

## 5. A dead station
## 6. Shared catalog edit seen by the app
- FAIL: edited name not shown
- log: catalog refreshed: version 1, updated 2026-12-21, 62 aliases
- log: catalog refreshed: version 1, updated 2026-12-21, 62 aliases

Screenshots are next to this file.
