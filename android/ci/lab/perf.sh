P=com.office212.liveglobe
adb root >/dev/null 2>&1; sleep 3; adb wait-for-device
for r in 1 2 3 4; do for v in round2 now; do
  timeout 60 adb install -r -d $v.apk >/dev/null; adb logcat -c
  timeout 60 adb shell am start -W -n $P/.MainActivity --es home_cc IL >/dev/null; sleep 5
  adb shell top -H -b -q -n 2 -d 6 -o %CPU,CMD -p $(adb shell pidof $P | tr -d '\r') | tail -n +2 | awk '$1>6' | sort -rn | head -9 | tr -s ' \n' ' ' | sed "s/^/LAB_LAUNCH $v r$r /"; echo; sleep 18
  PID=$(adb shell pidof $P | tr -d '\r')
  for i in 1 2 3 4 5; do adb shell input swipe 200 900 880 760 700; adb shell input swipe 880 960 200 900 600
    [ $i = 3 ] && (adb shell top -H -b -q -n 2 -d 3 -o %CPU,CMD -p $PID > top.txt 2>&1 &); done
  sleep 3; adb logcat -d -s LiveGlobe:I | grep -oE "GlobeFirstFrame.*|GlobeFPS fps=[0-9.]+ avg=[0-9.]+ms median=[0-9.]+ms.*cpu_avg=[0-9.]+ms" | sed "s/^/LAB_PERF $v r$r /"
  tail -n +2 top.txt | awk '$1>4' | sort -rn | head -9 | tr -s ' \n' ' ' | sed "s/^/LAB_TOP $v r$r /"; echo
  timeout 40 adb shell am force-stop $P; sleep 3
done; done
