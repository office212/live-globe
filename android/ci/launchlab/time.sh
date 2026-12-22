P=com.office212.liveglobe
A=$(command -v adb); adb() { timeout 60 "$A" "$@"; }
adb root; sleep 4; adb wait-for-device
adb shell settings put global hide_error_dialogs 1
one() { # version, kind, round, compiled?
  adb logcat -c; adb shell am start -W -n $P/.MainActivity --es home_cc IL | grep -oE "TotalTime: [0-9]+" | sed "s/^/LAB_L $1 $2 r$3 /"
  sleep 1; for i in 1 2 3 4 5 6; do adb shell input tap 540 700; sleep 1; done
  sleep 16
  adb logcat -d -s LiveGlobe:I | grep -oE "PROBE.*|GlobeFirstFrame.*|GlobeHiRes.*|GlobeFPS.*avg=[0-9.]+ms" | sed "s/^/LAB_L $1 $2 r$3 /" | cut -c1-260
  adb shell input keyevent KEYCODE_HOME; sleep 2; adb shell am force-stop $P; sleep 2
}
for r in 1 2 3 4 5 6; do for v in $VARIANTS; do
  adb wait-for-device
  adb uninstall $P >/dev/null; adb install -r $v.apk >/dev/null; adb shell pm grant $P android.permission.POST_NOTIFICATIONS 2>/dev/null
  one $v first $r; one $v again $r
  # what the phone does by itself overnight: compile what the app's profile names
  adb shell am broadcast -a androidx.profileinstaller.action.INSTALL_PROFILE $P/androidx.profileinstaller.ProfileInstallReceiver | grep -oE "result=[0-9]+" | sed "s/^/LAB_P $v r$r install /"
  adb shell cmd package compile -f -m speed-profile $P | tail -1 | sed "s/^/LAB_P $v r$r compile /"
  one $v compiled $r
done; done
