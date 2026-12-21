# the forced quality switch with three decoder/surface combinations (centre square red = 360p, white = 1080p)
P=com.office212.liveglobe
for v in now software surface; do
  (cd site && nohup python3 ../throttle.py >/dev/null 2>&1 & echo $! > ../srv.pid); sleep 1
  adb install -r -d $v.apk >/dev/null
  adb shell settings put secure immersive_mode_confirmations confirmed
  adb shell am start -W -n $P/.MainActivity --es home_cc IL >/dev/null; sleep 12
  adb shell "am start -a android.intent.action.VIEW -d 'https://office212.github.io/live-globe/?u=http://10.0.2.2:8000/multi.m3u8&n=multi&k=tv' $P" >/dev/null
  for t in 1 2 3 4 5 6 7 8 9 10 11 12 13 14 15 16; do sleep 6; adb exec-out screencap -p > s.png; python3 android-lab-grid.py s.png "LAB_VIDEO $v t$t"; done
  adb logcat -d | grep -oE "Created component \\[c2[^]]*avc[^]]*\\]|allocate\\(c2[^)]*avc[^)]*\\)" | sort | uniq -c | sed "s/^/LAB_DEC $v /"; adb logcat -c
  adb shell am force-stop $P; pkill -f throttle.py; sleep 3
done
