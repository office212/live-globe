# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 4463 ms (am start -W), first globe frame 6922 ms after process start
- run 2: activity drawn 3188 ms (am start -W), first globe frame 5124 ms after process start
- run 3: activity drawn 3235 ms (am start -W), first globe frame 5342 ms after process start

## 2. Globe frame rate while dragging
- GlobeFPS fps=4.8 avg=207.22ms median=158.99ms p95=414.10ms max=589.95ms janks=6 frames=30 cpu_avg=136.05ms cpu_p95=363.09ms dist=3.60 hires=true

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
- FAIL: found=0, neither playing nor a clear message after 176009 ms, media state 0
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
