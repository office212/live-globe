# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 3118 ms (am start -W), first globe frame 3839 ms after process start
- run 2: activity drawn 2574 ms (am start -W), first globe frame 3145 ms after process start
- run 3: activity drawn 3388 ms (am start -W), first globe frame 4287 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=7.5 avg=132.86ms median=134.17ms p95=156.32ms max=185.75ms janks=0 frames=30 cpu_avg=62.19ms cpu_p95=134.69ms dist=3.60 hires=true
- GlobeFPS fps=2.6 avg=391.15ms median=217.94ms p95=1422.35ms max=1554.75ms janks=10 frames=30 cpu_avg=312.03ms cpu_p95=1302.09ms dist=3.60 hires=true

## 3. Taps from open to קול ברמה playing
- FAIL: found=0, media state 0

## 4. Playing in the background
- FAIL: state 0 after home
- FAIL: state 0 with Settings in front
- FAIL: state 0 with the screen off
- FAIL: no player notification, or it has no title (see 06-notification.png)
- FAIL: the notification shade does not show the station's name
- FAIL: no "previous" button in the shade (see 06-notification.png)
- FAIL: no "next" button in the shade (see 06-notification.png)
- FAIL: no "pause" button in the shade (see 06-notification.png)
- FAIL: no "stop" button in the shade (see 06-notification.png)
- FAIL: after PAUSE key state 0
- FAIL: after PLAY key state 0
- FAIL: no Stop button to press in the expanded notification

## 4b. Taps from open to כאן 11 playing
- FAIL: found=0, neither playing nor a clear message after 171990 ms, media state 0
- FAIL: קשת 12 did not play either, state 0
- FAIL: no 540p in the quality list
- fullscreen: mCurrentRotation=ROTATION_0
- FAIL: zap: before "" after ""
- FAIL: no previous-channel button
- FAIL: no floating window after Back
- FAIL: no picture-in-picture button
- FAIL: last channel not offered after restart
- FAIL: radio after TV: state 0, now playing , media sessions: 1, notification records: 0

## 5. A dead station
- test station not found in the list

## 6. Shared catalog edit seen by the app
- FAIL: edited name not shown
- log: catalog refreshed: version 1, updated 2026-12-21, 63 aliases
- log: catalog refreshed: version 1, updated 2026-12-21, 63 aliases

Emulator still answering at the end.
Screenshots are next to this file.
- PASS: no crash and no "not responding" of the app in the whole run
