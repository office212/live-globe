# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## 3. Taps from open to קול ברמה playing
- PASS: 2 taps and 0 short scrolls, playing 23958 ms after the first tap (media session state PLAYING)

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
- FAIL: NEXT without the app: before "" after "", state ; 
- PASS: PREVIOUS went back to ""
- FAIL: the service left the foreground
- FAIL: the service left the foreground while the network was away
- FAIL: not back after the network, state 
- FAIL: the reopened app does not show what plays (state )
- FAIL: sleep timer: state before , after 
- FAIL: PLAY after the timer gave state ; 
- alarm checks skipped: this image has no root
- PASS: no refused or late foreground start in the log

- FAIL: the app crashed or stopped responding (1 entries):
12-22 02:42:45.252 E/AndroidRuntime( 6627): Process: com.office212.liveglobe, PID: 6627
12-22 02:42:45.252 E/AndroidRuntime( 6627): java.lang.IllegalStateException: Reading a state that was created after the snapshot was taken or in a snapshot that has not yet been applied
12-22 02:42:45.252 E/AndroidRuntime( 6627): 	at U.p.r(Unknown Source:4)
12-22 02:42:45.252 E/AndroidRuntime( 6627): 	at U.p.t(Unknown Source:60)
12-22 02:42:45.252 E/AndroidRuntime( 6627): 	at K.i0.getValue(Unknown Source:2)
12-22 02:42:45.252 E/AndroidRuntime( 6627): 	at s3.y3.a(Unknown Source:2)
12-22 02:42:45.252 E/AndroidRuntime( 6627): 	at o3.B.a(Unknown Source:1465)
