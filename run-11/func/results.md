# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 4650 ms (am start -W), first globe frame 6579 ms after process start
- run 2: activity drawn 3406 ms (am start -W), first globe frame 5021 ms after process start
- run 3: activity drawn 3956 ms (am start -W), first globe frame 5043 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=5.4 avg=183.53ms median=164.47ms p95=361.31ms max=464.73ms janks=3 frames=30 cpu_avg=89.53ms cpu_p95=334.91ms dist=3.60 hires=true
- GlobeFPS fps=4.9 avg=205.83ms median=182.46ms p95=438.06ms max=653.68ms janks=3 frames=30 cpu_avg=128.78ms cpu_p95=420.55ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- FAIL: found=0, media state 0

## 4. Playing in the background
- FAIL: state 0 after home
- FAIL: state 0 with Settings in front
- FAIL: state 0 with the screen off
- notification:  
- FAIL: after PAUSE key state 0
- FAIL: after PLAY key state 0
- Stop button not found in the expanded notification (see 06-notification.png)

## 5. A dead station
- test station not found in the list

## 6. Shared catalog edit seen by the app
- FAIL: edited name not shown
- log: catalog refreshed: version 1, updated 2026-12-21, 63 aliases
- log: catalog refreshed: version 1, updated 2026-12-21, 63 aliases

Screenshots are next to this file.
