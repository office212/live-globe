# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 1. Cold open to a spinning globe
- run 1: activity drawn 3855 ms (am start -W), first globe frame 3378 ms after process start
- run 2: activity drawn 4831 ms (am start -W), first globe frame not logged ms after process start
- run 3: activity drawn  ms (am start -W), first globe frame not logged ms after process start

## 2. Globe frame rate while dragging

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

THE EMULATOR STOPPED ANSWERING during this run; see logcat.txt for the last thing it logged.
Screenshots are next to this file.
