# Is the whole TV picture on screen? A pattern with a different colour in each corner, at one quality and at several.
P=com.office212.liveglobe
adb install -r t.apk >/dev/null
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell am start -W -n $P/.MainActivity --es home_cc IL >/dev/null; sleep 10
for v in p360 p1080 multi; do
  adb shell "am start -a android.intent.action.VIEW -d 'https://office212.github.io/live-globe/?u=http://10.0.2.2:8000/$v.m3u8&n=$v&k=tv' $P" >/dev/null
  for t in 1 2 3; do
    sleep 12; adb exec-out screencap -p > shot.png
    echo "LAB_VIDEO $v t$t $(adb shell dumpsys media_session | grep -A40 "package=$P" | grep -m2 -oE 'state=[A-Z_]*\([0-9]+\)|description=[^,]*' | tr '\r\n' '  ')"
    python3 android-lab-grid.py shot.png "LAB_VIDEO $v t$t"
  done
done
