P=com.office212.liveglobe
adb root; sleep 4; adb wait-for-device; nproc; adb shell nproc
adb shell settings put global hide_error_dialogs 1
mkdir -p tr
for v in $VARIANTS; do
  timeout 60 adb uninstall $P >/dev/null; timeout 60 adb install -r $v-t.apk >/dev/null; adb shell pm grant $P android.permission.POST_NOTIFICATIONS 2>/dev/null
  # one open first, so files and caches exist; then: sampled method trace, and a system trace
  for k in first again; do
    adb logcat -c
    adb shell am start -W -n $P/.MainActivity --start-profiler /data/local/tmp/$v-$k.trace --sampling 2000 --es home_cc IL | grep -E "TotalTime|Error"
    sleep 8; adb shell am profile stop $P; sleep 4; adb pull /data/local/tmp/$v-$k.trace tr/ >/dev/null
    adb logcat -d -s LiveGlobe:I | grep -E "PROBE|Globe" | sed "s/^/$v $k /" | cut -c1-300
    adb shell am force-stop $P; sleep 2
  done
  for k in first again; do
    [ $k = first ] && adb shell pm clear $P >/dev/null
    cat android-launchlab-perfetto.txt | adb shell perfetto --txt -c - -o /data/misc/perfetto-traces/$v-$k.pf &
    sleep 3; adb logcat -c; adb shell am start -W -n $P/.MainActivity --es home_cc IL | grep TotalTime
    for i in 1 2 3 4 5 6; do sleep 1; adb shell input tap 540 700; done
    wait; adb pull /data/misc/perfetto-traces/$v-$k.pf tr/ >/dev/null
    adb shell am force-stop $P; sleep 2
  done
  # what the first seconds and the first tap actually run: the runtime's own record, readable names
  adb shell pm clear $P >/dev/null; adb shell am start -W -n $P/.MainActivity --es home_cc IL >/dev/null; sleep 5; adb shell input tap 540 700; sleep 8
  adb shell am broadcast -a androidx.profileinstaller.action.SAVE_PROFILE $P/androidx.profileinstaller.ProfileInstallReceiver | tail -1; sleep 2
  adb shell pm dump-profiles --dump-classes-and-methods $P; adb shell ls -la /data/misc/profman; adb pull /data/misc/profman/$P-primary.prof.txt tr/$v.prof.txt
done
ls -la tr
