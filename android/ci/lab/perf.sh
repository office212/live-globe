P=com.office212.liveglobe
adb root >/dev/null 2>&1; sleep 3; adb wait-for-device
for r in 1 2; do for v in round2 c1 c2 c3 c4 c5 now; do
  timeout 60 adb install -r -d $v.apk >/dev/null; adb logcat -c
  timeout 60 adb shell am start -W -n $P/.MainActivity --es home_cc IL >/dev/null; sleep 4
  F1=$(adb shell dumpsys gfxinfo $P | grep -m1 "Total frames rendered" | grep -oE "[0-9]+"); sleep 12
  F2=$(adb shell dumpsys gfxinfo $P | grep -m1 "Total frames rendered" | grep -oE "[0-9]+"); sleep 12
  for i in 1 2 3; do adb shell input swipe 200 900 880 760 700; adb shell input swipe 880 960 200 900 600; done
  sleep 2; echo "LAB_BIS $v r$r interface frames in 12 s: $((F2-F1)) | $(adb logcat -d -s LiveGlobe:I | grep -oE "GlobeFPS.*" | grep -oE "avg=[0-9.]+ms" | head -5 | tr '\n' ' ')"
  timeout 40 adb shell am force-stop $P; sleep 2
done; done
