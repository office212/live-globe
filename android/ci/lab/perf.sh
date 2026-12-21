P=com.office212.liveglobe
adb install -r t.apk >/dev/null
for r in 1 2 3; do
  timeout 40 adb shell am force-stop $P; adb logcat -c
  timeout 60 adb shell am start -W -n $P/.MainActivity --es home_cc IL >/dev/null; sleep 25
  for i in 1 2 3 4 5 6 7 8; do adb shell input swipe 200 900 880 760 700; adb shell input swipe 880 960 200 900 600; done
  sleep 3; adb logcat -d -s LiveGlobe:I | grep -oE "GlobeFirstFrame.*|GlobeFPS fps=[0-9.]+ avg=[0-9.]+ms.*cpu_avg=[0-9.]+ms" | sed "s/^/LAB_PERF r$r /"
done
