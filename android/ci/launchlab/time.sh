P=com.office212.liveglobe
A=$(command -v adb); adb() { timeout 60 "$A" "$@"; }
adb root; sleep 4; adb wait-for-device
adb shell settings put global hide_error_dialogs 1
# does the globe turn before anyone touches it? pictures 5.5 s and 8 s after opening
for v in $VARIANTS; do
  adb uninstall $P >/dev/null; adb install -r $v.apk >/dev/null; adb shell pm grant $P android.permission.POST_NOTIFICATIONS
  adb shell am start -W -n $P/.MainActivity --es home_cc IL >/dev/null; sleep 12; adb shell input keyevent KEYCODE_HOME; sleep 2; adb shell am force-stop $P
  for r in 1 2 3 4 5; do
    adb logcat -c; adb shell "am start -n $P/.MainActivity --es home_cc IL >/dev/null; sleep 5.5; screencap /sdcard/a.raw; sleep 2; screencap /sdcard/b.raw"
    for f in a b; do adb pull /sdcard/$f.raw >/dev/null; done; python3 lookpy.py move a.raw b.raw "$v r$r"
    adb logcat -d -s LiveGlobe:I | grep -oE "GlobeFirstFrame.*|GlobeHiRes.*" | sed "s/^/LAB_M $v r$r /"
    adb shell input keyevent KEYCODE_HOME; sleep 2; adb shell am force-stop $P; sleep 1
  done
done
