P=com.office212.liveglobe
adb shell settings put global hide_error_dialogs 1
for r in 1 2 3 4 5; do for v in round2 now; do
  timeout 60 adb uninstall $P >/dev/null; timeout 60 adb install -r $v.apk >/dev/null; adb shell pm grant $P android.permission.POST_NOTIFICATIONS 2>/dev/null
  for n in first again; do
    adb logcat -c; timeout 60 adb shell am start -W -n $P/.MainActivity --es home_cc IL | grep -oE "TotalTime: [0-9]+" | sed "s/^/LAB_L $v $n r$r /"
    sleep 1; for i in 1 2 3 4 5 6; do adb shell input tap 540 700; sleep 1; done
    sleep 16
    adb logcat -d -s LiveGlobe:I | grep -oE "PROBE.*|GlobeFirstFrame.*|GlobeHiRes.*|GlobeFPS.*avg=[0-9.]+ms" | sed "s/^/LAB_L $v $n r$r /"
    timeout 30 adb shell am force-stop $P; sleep 2
  done
done; done
