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
for r in 1 2 3 4 5; do for v in $VARIANTS; do
  adb wait-for-device
  adb uninstall $P >/dev/null; adb install -r $v.apk >/dev/null; adb shell pm grant $P android.permission.POST_NOTIFICATIONS 2>/dev/null
  one $v first $r; one $v again $r
done; done
# does the globe turn before anyone touches it? two pictures 3 s apart
for v in $VARIANTS; do adb install -r $v.apk >/dev/null || { adb uninstall $P; adb install $v.apk; }
for r in 1 2 3; do
  adb shell am start -W -n $P/.MainActivity --es home_cc IL >/dev/null; sleep 2; adb exec-out screencap -p > a.png; sleep 2; adb exec-out screencap -p > b.png
  python3 lookpy.py move a.png b.png "$v r$r"; adb shell input keyevent KEYCODE_HOME; sleep 2; adb shell am force-stop $P; sleep 1
done; done
# saved light theme: is any dark picture shown between the splash and the light screen? (new is installed)
adb shell am start -W -n $P/.MainActivity --es home_cc IL >/dev/null; sleep 8; adb shell input keyevent KEYCODE_HOME; sleep 2; adb shell am force-stop $P
D=/data/data/$P/shared_prefs; U=$(adb shell stat -c %u /data/data/$P)
printf '<?xml version="1.0" encoding="utf-8" standalone="yes" ?>\n<map><string name="theme">light</string></map>\n' > settings.xml
adb push settings.xml /data/local/tmp/ >/dev/null; adb shell "cp /data/local/tmp/settings.xml $D/settings.xml; chown $U:$U $D/settings.xml; restorecon $D/settings.xml"
adb shell screenrecord --time-limit 9 /sdcard/l.mp4 & sleep 1; adb shell am start -W -n $P/.MainActivity --es home_cc IL >/dev/null; wait; adb pull /sdcard/l.mp4 >/dev/null
mkdir -p fr; ffmpeg -loglevel error -i l.mp4 -vf fps=10,scale=270:-1 fr/%03d.png; python3 lookpy.py theme fr
adb shell input keyevent KEYCODE_HOME; sleep 2; adb shell am force-stop $P
# a station keeps playing, and shows, when the screen is rebuilt (font size changed in the phone's settings)
python3 lookpy.py wav tone.wav; (python3 -m http.server 8000 >/dev/null 2>&1 &); sleep 1
state() { echo "LAB_K $1 state=$(adb shell dumpsys media_session | grep -A40 "package=$P" | grep -m1 -oE 'state=[A-Z]*\(?[0-9]+') created=$(adb logcat -d -s LiveGlobe:I | grep -c ActivityCreate) shown=$(adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb shell cat /sdcard/u.xml | grep -c labtone)"; }
adb logcat -c; adb shell "am start -W -a android.intent.action.VIEW -d 'https://office212.github.io/live-globe/?u=http%3A%2F%2F10.0.2.2%3A8000%2Ftone.wav&n=labtone&k=tv' $P" >/dev/null; sleep 12; state before
adb shell settings put system font_scale 1.3; sleep 8; state rebuilt
adb shell settings put system font_scale 1.0; sleep 8; state again
adb exec-out screencap -p > k.png
