# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 0 short scrolls, playing 30054 ms after the first tap (media session state PLAYING)

## 4. Playing in the background
- PASS: still playing 10 s after switching to the home screen
- PASS: still playing with the Settings app in front
- PASS: still playing 20 s after the screen went off
- PASS: the player's notification is there: "קול ברמה בדיקת עריכה", buttons: Seek to previous item Pause Seek to next item Stop
- PASS: the notification shade shows "קול ברמה בדיקת עריכה"
- PASS: "previous" button in the shade
- PASS: "next" button in the shade
- PASS: "pause" button in the shade
- PASS: "stop" button in the shade
- PASS: headphone/car PAUSE key paused it
- PASS: PLAY key resumed it and it goes on
- PASS: Stop in the notification stopped playback (state 0)

## 4a. Playing with the app's screen destroyed
- PASS: NEXT with the screen off and the app's screen destroyed: from "קול ברמה בדיקת עריכה" to "קול חי"
- PASS: PREVIOUS went back to "קול ברמה בדיקת עריכה"
- PASS: the service is in the foreground
- PASS: no network for 45 s: still in the foreground, waiting
- PASS: playing again after the network came back
- PASS: the app opened again shows "קול ברמה בדיקת עריכה", still playing
- PASS: the sleep timer paused the radio with the screen off and the app's screen destroyed
- PASS: PLAY resumes after the timer and goes on, with its notification
- PASS: an alarm with the app's process gone and the screen off plays its station, in the foreground
- PASS: an alarm whose station is dead rings with the phone's alarm sound
- PASS: no refused or late foreground start in the log

- PASS: no crash and no "not responding" of the app in the whole run
