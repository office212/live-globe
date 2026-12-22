# Live Globe acceptance run

Device: sdk_gphone64_x86_64, Android 14, screen 1080x2400, refresh fps=60.000004

## Screens, Hebrew and English
- screenshots s-he-* and s-en-*

Emulator still answering at the end.
Screenshots are next to this file.
- FAIL: the app crashed or stopped responding (3 entries):
12-22 02:39:28.903 E/AndroidRuntime( 3896): Process: com.office212.liveglobe, PID: 3896
12-22 02:39:28.903 E/AndroidRuntime( 3896): java.lang.IllegalStateException: Reading a state that was created after the snapshot was taken or in a snapshot that has not yet been applied
12-22 02:39:28.903 E/AndroidRuntime( 3896): 	at U.p.r(Unknown Source:4)
12-22 02:39:28.903 E/AndroidRuntime( 3896): 	at U.p.t(Unknown Source:60)
12-22 02:39:28.903 E/AndroidRuntime( 3896): 	at K.i0.getValue(Unknown Source:2)
12-22 02:39:28.903 E/AndroidRuntime( 3896): 	at s3.y3.a(Unknown Source:2)
12-22 02:39:28.903 E/AndroidRuntime( 3896): 	at o3.B.a(Unknown Source:1465)
--
12-22 02:43:47.161 E/AndroidRuntime( 7534): Process: com.office212.liveglobe, PID: 7534
12-22 02:43:47.161 E/AndroidRuntime( 7534): java.lang.IllegalStateException: Reading a state that was created after the snapshot was taken or in a snapshot that has not yet been applied
12-22 02:43:47.161 E/AndroidRuntime( 7534): 	at U.p.r(Unknown Source:4)
12-22 02:43:47.161 E/AndroidRuntime( 7534): 	at U.p.t(Unknown Source:60)
12-22 02:43:47.161 E/AndroidRuntime( 7534): 	at K.i0.getValue(Unknown Source:2)
12-22 02:43:47.161 E/AndroidRuntime( 7534): 	at s3.y3.a(Unknown Source:2)
12-22 02:43:47.161 E/AndroidRuntime( 7534): 	at o3.B.a(Unknown Source:1465)
--
12-22 02:52:21.603 E/AndroidRuntime(10422): Process: com.office212.liveglobe, PID: 10422
12-22 02:52:21.603 E/AndroidRuntime(10422): java.lang.IllegalStateException: Reading a state that was created after the snapshot was taken or in a snapshot that has not yet been applied
12-22 02:52:21.603 E/AndroidRuntime(10422): 	at U.p.r(Unknown Source:4)
12-22 02:52:21.603 E/AndroidRuntime(10422): 	at U.p.t(Unknown Source:60)
