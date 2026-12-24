#!/usr/bin/env bash
# Acceptance run on an emulator: what a finger does, measured from the app itself.
# Usage: acceptance.sh <apk> <outdir> [catalog_url]
# Writes screenshots and results.md into <outdir>. Needs adb and one booted device.
set -u
APK="$1"; OUT="$2"; CATALOG_URL="${3:-}"; MODE="${4:-all}" # all | func | tour | opens (20 cold opens, nothing else) | bg (playing in the background only)
PKG=com.office212.liveglobe
mkdir -p "$OUT"
# no adb call may hang the run: on a loaded CI emulator uiautomator can wait for "idle" forever while the globe animates
ADB_BIN=$(command -v adb)
adb() { timeout 40 "$ADB_BIN" "$@"; }
R="$OUT/results.md"
: > "$R"
say() { echo "$*" | tee -a "$R"; }
# the emulator's own launcher sometimes reports "isn't responding" on a loaded CI machine; wave it away before a screenshot
anr() { adb shell uiautomator dump /sdcard/a.xml >/dev/null 2>&1; local p; p=$(adb shell cat /sdcard/a.xml | python3 -c '
import sys,re
s=sys.stdin.read()
if "responding" not in s: sys.exit(1)
m=re.search(r"text=\"Wait\"[^>]*bounds=\"\[(\d+),(\d+)\]\[(\d+),(\d+)\]", s)
if m: a=list(map(int,m.groups())); print((a[0]+a[2])//2, (a[1]+a[3])//2)
else: sys.exit(1)') && adb shell input tap $p; }
shot() {
  anr; adb exec-out screencap -p > "$OUT/$1.png"
  # a tour's picture counts only with the app on the screen
  case "$1" in s-*) adb shell dumpsys activity activities | grep -m1 -E "topResumedActivity|mResumedActivity" | grep -q "$PKG" || say "- FAIL: $1 is not a picture of the app";; esac
}
dump() { adb shell uiautomator dump /sdcard/ui.xml >/dev/null 2>&1; adb shell cat /sdcard/ui.xml 2>/dev/null; }
# centre of the first node whose text or content-desc contains $1
find_node() {
  dump | python3 -c '
import sys, re, xml.etree.ElementTree as ET
q = sys.argv[1]
try: root = ET.fromstring(sys.stdin.read())
except Exception: sys.exit(1)
for n in root.iter("node"):
    if q in (n.get("text") or "") or q in (n.get("content-desc") or ""):
        x1, y1, x2, y2 = map(int, re.findall(r"\d+", n.get("bounds")))
        print((x1 + x2) // 2, (y1 + y2) // 2); sys.exit(0)
sys.exit(1)' "$1"
}
# a loaded machine sometimes fails to dump the screen while video plays: try three times
tap_text() { local p i; for i in 1 2 3; do p=$(find_node "$1") && { adb shell input tap $p; return 0; }; sleep 1; done; return 1; }
seen() { local i; for i in 1 2 3; do find_node "$1" >/dev/null && return 0; sleep 1; done; return 1; }
# 3 = playing, 2 = paused, 1 = stopped (Android 14 prints PLAYING(3), older versions print 3)
media_state() { adb shell dumpsys media_session | grep -A40 "package=$PKG" | grep -m1 -oE 'PlaybackState \{state=[A-Z_]*\(?[0-9]+' | grep -oE '[0-9]+$'; }
wait_playing() { # seconds
  for _ in $(seq 1 "$1"); do [ "$(media_state)" = "3" ] && return 0; sleep 1; done; return 1; }
first_frame() { adb logcat -d -s LiveGlobe:I | grep -o 'GlobeFirstFrame ms_since_process_start=[0-9]*' | tail -1 | grep -o '[0-9]*$'; }

W=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1); SW=${W%x*}; SH=${W#*x}
say "# Live Globe acceptance run"
say ""
say "Device: $(adb shell getprop ro.product.model | tr -d '\r'), Android $(adb shell getprop ro.build.version.release | tr -d '\r'), screen ${SW}x${SH}, refresh $(adb shell dumpsys display | grep -o 'fps=[0-9.]*' | head -1)"
say ""

adb install -r "$APK" >/dev/null || { say "INSTALL FAILED"; exit 1; }
# the whole device log, kept next to the screenshots: if the app or the emulator falls over, the reason is in here
log_on() { ("$ADB_BIN" logcat -b main,system,crash,events -v time "$@" >> "$OUT/logcat.txt" 2>&1 &); }
log_on
alive() { adb shell echo ok 2>/dev/null | grep -q ok; }
adb shell pm grant $PKG android.permission.POST_NOTIFICATIONS 2>/dev/null
adb shell settings put system screen_off_timeout 600000
# a loaded CI machine makes the emulator's own launcher stall; its "isn't responding" dialog would sit over the app
adb shell settings put global hide_error_dialogs 1
adb shell settings put secure anr_show_background 0
# Android's own "Viewing full screen" notice would sit over the player and take every tap
adb shell settings put secure immersive_mode_confirmations confirmed

# Closes the app fully, as a person does: leave it, then kill it. Killing it while the globe is still drawing takes the whole
# emulator down about once in 15 times: its software GL (swiftshader) frees a drawing context while its own threads still draw
# lines or points from it (null pointer in the emulator's libGLESv2.so; the round 2 app does it just as often).
link() { adb shell am start -a android.intent.action.VIEW -d "https://office212.github.io/live-globe/$1" $PKG >/dev/null; sleep 3; }
crash_check() {
  X=$(grep -cE "Process: $PKG|ANR in $PKG" "$OUT/logcat.txt")
  [ "$X" = 0 ] && say "- PASS: no crash and no \"not responding\" of the app in the whole run" || { say "- FAIL: the app crashed or stopped responding ($X entries):"; grep -E -A6 "Process: $PKG|ANR in $PKG" "$OUT/logcat.txt" | cut -c1-200 | head -20 | tee -a "$R"; }
}
stop_app() { adb shell input keyevent HOME; sleep 2; adb shell am force-stop $PKG; }
# the emulator sits in the US; the owner's phone is in Israel
EXTRA=(--es home_cc IL)
[ -n "$CATALOG_URL" ] && EXTRA+=(--es catalog_url "$CATALOG_URL")

if [ "${MODE%%-*}" = opens ]; then
  say "## Cold opens"
  N=0; C=0
  for i in $(seq 1 20); do
    stop_app; sleep 1
    adb shell am start -W -n $PKG/.MainActivity "${EXTRA[@]}" >/dev/null; sleep 14
    alive || break
    adb shell pidof $PKG >/dev/null || C=$((C+1))
    N=$i
  done
  A=$(grep -c "Process: $PKG\|ANR in $PKG" "$OUT/logcat.txt")
  if [ $N = 20 ] && [ $C = 0 ] && [ "$A" = 0 ]; then say "- PASS: 20 of 20 cold opens, the app alive after each, no crash and no \"not responding\" in the log"; exit 0; fi
  say "- FAIL: the emulator answered after $N of 20 opens; the app was gone after $C of them; crash or not-responding entries: $A"; exit 1
fi
if [ "$MODE" != tour ]; then
if [ "$MODE" != bg ] || [ -n "${BG_FULL:-}" ]; then
# ---- 1. cold open, three times ----
say "## 1. Cold open to a spinning globe"
for i in 1 2 3; do
  stop_app; sleep 2; adb logcat -c
  T=$(adb shell am start -W -n $PKG/.MainActivity "${EXTRA[@]}" | grep TotalTime | grep -o '[0-9]*')
  sleep 4; FF=$(first_frame)
  say "- run $i: activity drawn ${T} ms (am start -W), first globe frame ${FF:-not logged} ms after process start"
done
sleep 3; shot 01-globe-open
say ""

# ---- 2. frame rate while dragging ----
say "## 2. Globe frame rate while dragging"
adb logcat -c
for _ in $(seq 1 6); do
  adb shell input swipe $((SW/5)) $((SH/2)) $((SW*4/5)) $((SH/2 - SH/10)) 700
  adb shell input swipe $((SW*4/5)) $((SH/2 + SH/12)) $((SW/5)) $((SH/2)) 600
done
sleep 2.5
adb logcat -d -s LiveGlobe:I | grep GlobeFPS | sed 's/^.*GlobeFPS/- GlobeFPS/' | tee -a "$R"
shot 02-after-drag
say ""

# ---- 3. double tap zooms in, labels separate into stations ----
adb shell input tap $((SW/2)) $((SH*2/5)); adb shell input tap $((SW/2)) $((SH*2/5)); sleep 2; shot 03-double-tap

fi
# ---- 4. taps to Kol Barama ----
say "## 3. Taps from open to קול ברמה playing"
link "?c=IL"; adb shell input keyevent KEYCODE_BACK; sleep 2 # the globe checks above may have left another country in front
stop_app; sleep 1
adb shell am start -W -n $PKG/.MainActivity "${EXTRA[@]}" >/dev/null; sleep 4
TAPS=0; SCROLLS=0; START=$(date +%s%N)
# the hero's primary button, then the pinned chip: no scrolling allowed
if tap_text "תחנות בישראל"; then TAPS=$((TAPS+1)); fi
for _ in $(seq 1 40); do find_node "קול ברמה" >/dev/null && break; sleep 1; done
sleep 1; shot 04-israel-panel
FOUND=0
if tap_text "קול ברמה"; then TAPS=$((TAPS+1)); FOUND=1; fi
if [ $FOUND = 1 ] && wait_playing 30; then
  MS=$(( ($(date +%s%N) - START) / 1000000 ))
  say "- PASS: $TAPS taps and $SCROLLS short scrolls, playing $MS ms after the first tap (media session state PLAYING)"
else
  say "- FAIL: found=$FOUND, media state $(media_state)"
fi
sleep 2; shot 05-kol-barama-playing
# zoom into Israel (it sits above the panel, about 40% down the screen): the country splits into its stations
# zoom in with the + button (two adb taps arrive too far apart on a loaded CI machine to count as a double tap):
# Israel stays in the middle of the free area above the sheet and splits into its stations
tap_text "התקרבות"; sleep 2; shot 05b-zoom-1
tap_text "התקרבות"; sleep 2.5; shot 05c-zoom-2
say ""

# ---- 5. background: other app, screen off, notification, media keys ----
say "## 4. Playing in the background"
adb shell input keyevent KEYCODE_HOME; sleep 10
[ "$(media_state)" = "3" ] && say "- PASS: still playing 10 s after switching to the home screen" || say "- FAIL: state $(media_state) after home"
adb shell am start -a android.settings.SETTINGS >/dev/null; sleep 8
[ "$(media_state)" = "3" ] && say "- PASS: still playing with the Settings app in front" || say "- FAIL: state $(media_state) with Settings in front"
adb shell input keyevent KEYCODE_SLEEP; sleep 20
[ "$(media_state)" = "3" ] && say "- PASS: still playing 20 s after the screen went off" || say "- FAIL: state $(media_state) with the screen off"
adb shell input keyevent KEYCODE_WAKEUP; sleep 1; adb shell wm dismiss-keyguard 2>/dev/null; adb shell input keyevent 82; sleep 1
adb shell cmd statusbar expand-notifications; sleep 2; shot 06-notification
# the player's notification: its title and its buttons, in the notification itself and on the screen
# (from Android 13 the system draws the buttons from the media session, so the screen is what counts)
player_note() { adb shell dumpsys notification --noredact | tr -d '\r' | python3 -c '
import re, sys
s = sys.stdin.read(); s = s[s.find("Notification List:"):]
for r in re.split(r"\n(?=\s*NotificationRecord\()", s):
    if "pkg=" + sys.argv[1] in r.split("\n")[0] and "category=transport" in r or ("pkg=" + sys.argv[1] in r.split("\n")[0] and "MediaStyle" in r):
        t = re.search(r"android.title=\S+ \((.*)\)", r); print(t.group(1) if t else ""); print(" ".join(re.findall(r"\[\d+\] \"([^\"]*)\"", r))); break' $PKG; }
NOTE=$(player_note); N_TITLE=$(echo "$NOTE" | sed -n 1p); N_BTNS=$(echo "$NOTE" | sed -n 2p)
[ -n "$N_TITLE" ] && say "- PASS: the player's notification is there: \"$N_TITLE\", buttons: $N_BTNS" || say "- FAIL: no player notification, or it has no title (see 06-notification.png)"
dump > "$OUT/06-notification.xml"
on_screen() { python3 - "$OUT/06-notification.xml" "$@" <<'PY'
import sys, re
s = open(sys.argv[1], encoding="utf8").read()
sys.exit(0 if any(re.search('(text|content-desc)="[^"]*' + q, s) for q in sys.argv[2:]) else 1)
PY
}
[ -n "$N_TITLE" ] && on_screen "$N_TITLE" && say "- PASS: the notification shade shows \"$N_TITLE\"" || say "- FAIL: the notification shade does not show the station's name"
for B in "previous:Previous track|Seek to previous|הקודם" "next:Next track|Seek to next|הבא" "pause:Pause|השהי" "stop:\"Stop|Stop\"|עצור"; do
  on_screen "$(echo "${B#*:}" | sed 's/"//g;s/|/|[^"]*/g;s/^/(/;s/$/)/')" && say "- PASS: \"${B%%:*}\" button in the shade" || say "- FAIL: no \"${B%%:*}\" button in the shade (see 06-notification.png)"
done
adb shell input keyevent KEYCODE_MEDIA_PAUSE; sleep 2
[ "$(media_state)" = "2" ] && say "- PASS: headphone/car PAUSE key paused it" || say "- FAIL: after PAUSE key state $(media_state)"
adb shell input keyevent KEYCODE_MEDIA_PLAY; wait_playing 20; sleep 5; [ "$(media_state)" = 3 ] && say "- PASS: PLAY key resumed it and it goes on" || say "- FAIL: after PLAY key state $(media_state)"
if tap_text "Stop" || tap_text "עצור"; then sleep 3; S=$(media_state); [ "$S" != "3" ] && say "- PASS: Stop in the notification stopped playback (state ${S:-none})" || say "- FAIL: still playing after notification Stop"; else say "- FAIL: no Stop button to press in the expanded notification"; fi
adb shell cmd statusbar collapse; sleep 1
say ""

# ---- 5a. the app's screen destroyed: the service on its own ----
if [ "$MODE" != func ]; then # on CI a machine of its own (mode bg) does this part
say "## 4a. Playing with the app's screen destroyed"
now_playing() { adb shell dumpsys media_session | grep -A40 "package=$PKG" | grep -m1 -oE 'description=[^,]*' | sed 's/description=//' | tr -d '\r'; }
# headphones and the car hand their buttons to the media session. "input keyevent" goes through the window in front instead, and with the
# screen off after leaving the app there is none on this emulator: the system drops the key ("no focused window")
media_key() { adb shell cmd media_session dispatch "$1" >/dev/null 2>&1; }
why() { adb logcat -d -s LiveGlobe | grep -v GlobeF | tail -${1:-3} | cut -c1-200 | tr '\r\n' '  '; }
in_foreground() { adb shell dumpsys activity services $PKG/.playback.PlaybackService | grep -q 'isForeground=true'; }
screens() { adb shell dumpsys activity activities | grep -cE "Hist +#[0-9]+: ActivityRecord.*$PKG/"; }
# swiped away from the recent apps: the activity is destroyed, the radio must go on. Checked, so that nothing below is tested with the app still there
swipe_away() { local T; T=$(adb shell am stack list | grep "$PKG" | grep -oE 'taskId=[0-9]+' | head -1 | cut -d= -f2); [ -n "$T" ] && adb shell am stack remove "$T" >/dev/null 2>&1; sleep 3
  [ "$(screens)" = 0 ] || say "- FAIL: the app's screen is still there after swiping it away (task $T)"; }
play_kol_barama() { # extra arguments for the start
  stop_app; sleep 1
  adb shell am start -W -n $PKG/.MainActivity "${EXTRA[@]}" "$@" >/dev/null; sleep 4
  tap_text "תחנות בישראל"; for _ in $(seq 1 40); do find_node "קול ברמה" >/dev/null && break; sleep 1; done
  sleep 1; tap_text "קול ברמה"; wait_playing 30; }
play_kol_barama
adb shell input keyevent KEYCODE_HOME; sleep 4; swipe_away; sleep 2
A=$(now_playing); adb shell input keyevent KEYCODE_SLEEP; sleep 2
adb logcat -c; media_key next; sleep 3; wait_playing 60; B=$(now_playing)
if adb logcat -d -s LiveGlobe:I | grep -q 'service: playing' && [ -n "$B" ] && [ "$A" != "$B" ]; then say "- PASS: NEXT with the screen off and the app's screen destroyed: from \"$A\" to \"$B\""; else say "- FAIL: NEXT without the app: before \"$A\" after \"$B\", state $(media_state); $(why)"; fi
media_key previous; sleep 3; wait_playing 60; C=$(now_playing)
[ "$C" = "$A" ] && say "- PASS: PREVIOUS went back to \"$C\"" || say "- NOTE: PREVIOUS gave \"$C\" (a station that does not start is passed over)"
in_foreground && say "- PASS: the service is in the foreground" || say "- FAIL: the service left the foreground"
# the network goes and comes back, nobody touches anything
adb shell svc wifi disable; adb shell svc data disable; sleep 45
in_foreground && say "- PASS: no network for 45 s: still in the foreground, waiting" || say "- FAIL: the service left the foreground while the network was away"
adb shell svc wifi enable; adb shell svc data enable; sleep 5; wait_playing 60 && [ -n "$(now_playing)" ] && say "- PASS: playing again after the network came back" || say "- FAIL: not back after the network, state $(media_state)"
adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; sleep 1
adb logcat -c; adb shell am start -n $PKG/.MainActivity "${EXTRA[@]}" >/dev/null; sleep 6
[ "$(media_state)" = 3 ] && find_node "$(now_playing)" >/dev/null && say "- PASS: the app opened again shows \"$(now_playing)\", still playing" || say "- FAIL: the reopened app does not show what plays (state $(media_state))"
shot 06b-reopened
# the sleep timer, a minute from the start of the app, the app's screen destroyed and the display off
play_kol_barama --ei sleep_s 60
adb shell input keyevent KEYCODE_HOME; sleep 2; swipe_away; adb shell input keyevent KEYCODE_SLEEP
S1=$(media_state); for _ in $(seq 1 75); do [ "$(media_state)" != 3 ] && break; sleep 1; done
[ "$S1" = 3 ] && [ "$(media_state)" = 2 ] && adb logcat -d -s LiveGlobe:I | grep -q 'sleep timer: stopped' && say "- PASS: the sleep timer paused the radio with the screen off and the app's screen destroyed" || say "- FAIL: sleep timer: state before $S1, after $(media_state)"
media_key play; wait_playing 30; sleep 8; [ "$(media_state)" = 3 ] && [ -n "$(player_note)" ] && say "- PASS: PLAY resumes after the timer and goes on, with its notification" || say "- FAIL: PLAY after the timer gave state $(media_state); $(why)"
# an alarm, the app's process gone. The list is written straight into the app's storage (needs root: the google_apis image has it)
alarm_in() { # station url, name: an alarm at the next full minute that is at least 40 s away, set again by the receiver as after an app update
  adb shell input keyevent KEYCODE_HOME; sleep 2; media_key stop; sleep 3 # a service in the foreground is not killed
  adb shell am kill $PKG; sleep 1
  local T; T=$(adb shell 'date -d @$(( $(date +%s) + 100 )) +%H:%M' | tr -d '\r')
  python3 - "$T" "$1" "$2" > "$OUT/alarms.xml" <<'PY'
import json, sys, html
t, url, name = sys.argv[1:]
item = dict(id="c:" + url, name=name, url=url, alts=[], logo="", cc="IL", tags=[], codec="", bitrate=0, canon="", order=0, kind="radio")
print("<?xml version='1.0' encoding='utf-8' standalone='yes' ?>\n<map><string name=\"list\">%s</string></map>" % html.escape(json.dumps([dict(id=77, time=t, note="", on=True, daily=True, day="", item=item)], ensure_ascii=False)))
PY
  adb push "$OUT/alarms.xml" /data/local/tmp/alarms.xml >/dev/null
  adb shell "D=/data/user_de/0/$PKG; mkdir -p \$D/shared_prefs; cp /data/local/tmp/alarms.xml \$D/shared_prefs/alarms.xml; chown -R \$(stat -c %u:%g \$D) \$D/shared_prefs; chmod 660 \$D/shared_prefs/alarms.xml; restorecon -R \$D"
  adb logcat -c; adb shell am broadcast -n $PKG/.playback.AlarmReceiver -a android.intent.action.MY_PACKAGE_REPLACED >/dev/null; sleep 2
  adb shell am kill $PKG; sleep 1; adb shell input keyevent KEYCODE_SLEEP; }
if adb root 2>&1 | grep -qE "restarting|already"; then sleep 3; adb wait-for-device; log_on -T 1
  URL=$(python3 -c "import json;d=json.load(open('data/catalog.json'));print(next(a['stream'] for a in d['aliases'] if a.get('stream') and a.get('kind')!='tv'))" 2>/dev/null)
  if [ -n "$URL" ]; then alarm_in "$URL" "Alarm test"
    for _ in $(seq 1 170); do adb logcat -d -s LiveGlobe:I | grep -q 'alarm: .* fired' && break; sleep 1; done; wait_playing 40
    [ "$(media_state)" = 3 ] && in_foreground && say "- PASS: an alarm with the app's process gone and the screen off plays its station, in the foreground" || say "- FAIL: alarm: state $(media_state); $(why 6)"
    adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; adb shell cmd statusbar expand-notifications; sleep 2; shot 06c-alarm; adb shell cmd statusbar collapse
  else say "- FAIL: no fixed stream in data/catalog.json for the alarm check"; fi
  alarm_in "http://127.0.0.1:9/none" "Dead alarm"
  for _ in $(seq 1 230); do adb logcat -d -s LiveGlobe:I | grep -q 'ringing instead' && break; sleep 1; done
  adb logcat -d -s LiveGlobe:I | grep -q 'ringing instead' && in_foreground && say "- PASS: an alarm whose station is dead rings with the phone's alarm sound" || say "- FAIL: dead-station alarm: $(why 6)"
  adb shell input keyevent KEYCODE_WAKEUP; adb shell wm dismiss-keyguard; sleep 1; adb shell am start -n $PKG/.MainActivity >/dev/null; sleep 2; adb shell input tap $((SW/2)) $((SH/3)); sleep 1
  adb shell "rm -f /data/user_de/0/$PKG/shared_prefs/alarms.xml"; adb unroot >/dev/null 2>&1; sleep 3; adb wait-for-device; log_on -T 1
else say "- alarm checks skipped: this image has no root"; fi
stop_app
grep -q "not allowed due to mAllowStartForeground\|ForegroundServiceStartNotAllowedException\|ForegroundServiceDidNotStartInTime" "$OUT/logcat.txt" && say "- FAIL: a refused or late foreground start in the log" || say "- PASS: no refused or late foreground start in the log"
say ""
fi
if [ "$MODE" = bg ]; then crash_check; ! grep -qE "^- FAIL|test station not found" "$R"; exit; fi

# ---- 5b. Kan 11: taps from a cold open, then the TV controls ----
say "## 4b. Taps from open to כאן 11 playing"
stop_app; sleep 1
adb shell am start -W -n $PKG/.MainActivity "${EXTRA[@]}" >/dev/null; sleep 4
TAPS=0; START=$(date +%s%N)
if tap_text "תחנות בישראל"; then TAPS=$((TAPS+1)); fi
for _ in $(seq 1 40); do find_node "כאן 11" >/dev/null && break; sleep 1; done
sleep 1; shot 10-israel-tv-chip
FOUND=0
if tap_text "כאן 11"; then TAPS=$((TAPS+1)); FOUND=1; fi
TITLE() { adb shell dumpsys media_session | grep -A40 "package=$PKG" | grep -m1 -oE 'description=[^,]*' | sed 's/description=//'; }
KAN=no; REFUSED=0
if [ $FOUND = 1 ]; then for t in $(seq 1 45); do
  [ "$(media_state)" = 3 ] && { KAN=yes; break; }
  find_node "חוסם צפייה" >/dev/null && { KAN=refused; REFUSED=$t; break; }
  sleep 1
done; fi
MS=$(( ($(date +%s%N) - START) / 1000000 ))
if [ $KAN = yes ]; then say "- PASS: $TAPS taps, no scrolling, playing $MS ms after the first tap (media session PLAYING, now playing: $(TITLE | tr -d '\r'))"
elif [ $KAN = refused ]; then
  say "- PASS (taps and message only): $TAPS taps, no scrolling; the broadcaster refused this machine, which is not in Israel, and the app said so in Hebrew $MS ms after the first tap (11-kan11.png). כאן 11 playing is NOT shown by this run."
else say "- FAIL: found=$FOUND, neither playing nor a clear message after $MS ms, media state $(media_state)"; fi
sleep 3; shot 11-kan11
# the controls need a picture: when כאן 11 is refused here, they are checked on the next channel of the same list
if [ $KAN != yes ]; then tap_text "קשת 12"; wait_playing 40 && say "- the TV controls below are checked on קשת 12" || say "- FAIL: קשת 12 did not play either, state $(media_state)"; sleep 4; shot 11b-keshet12; fi
# quality sheet, fullscreen, zap, previous channel, floating window, picture in picture
tap_text "איכות"; sleep 2; shot 12-tv-quality
if tap_text "540p"; then for i in $(seq 1 15); do sleep 3; Q=$(adb logcat -d -s LiveGlobe:I | grep -oE "TV picture [0-9x]+" | tail -1); case "$Q" in *960x540*) break;; esac; done # what was loaded before plays out first
  case "$Q" in *960x540*) say "- PASS: choosing 540p changed the picture to $Q";; *) say "- FAIL: after choosing 540p the picture is: $Q";; esac
  shot 12b-tv-540p; tap_text "איכות"; sleep 2; tap_text "אוטומטית"; sleep 1
else say "- FAIL: no 540p in the quality list"; adb shell input keyevent KEYCODE_BACK; fi; sleep 1
# a tap can miss on a slow machine (the button over the picture fades between the look and the tap): up to three tries, each checked
ROT=""; for _ in 1 2 3; do tap_text "מסך מלא"; sleep 4; ROT=$(adb shell dumpsys window displays | grep -m1 -oE 'mCurrentRotation=[A-Z_0-9]*'); case "$ROT" in *_90|*_270) break;; esac; done
shot 13-tv-fullscreen
case "$ROT" in
  *_90|*_270) say "- PASS: full screen turned the picture sideways ($ROT)"
    adb shell input tap $((SW/2)) $((SH/2)); sleep 1; shot 13b-tv-fullscreen-controls
    adb shell input keyevent KEYCODE_BACK; sleep 2;;
  *) say "- FAIL: no full screen after three taps ($ROT)";;
esac
BEFORE=$(TITLE); adb shell input swipe $((SW/6)) $((SH/6)) $((SW*4/5)) $((SH/6)) 300; sleep 8; AFTER=$(TITLE)
[ -n "$AFTER" ] && [ "$BEFORE" != "$AFTER" ] && say "- PASS: a sideways swipe on the picture zapped from \"$(echo $BEFORE|tr -d '\r')\" to \"$(echo $AFTER|tr -d '\r')\"" || say "- FAIL: zap: before \"$BEFORE\" after \"$AFTER\""
shot 14-tv-zapped
if tap_text "הערוץ הקודם"; then sleep 6; BACKT=$(TITLE); [ "$BACKT" = "$BEFORE" ] && say "- PASS: \"הערוץ הקודם\" went back to $(echo $BACKT|tr -d '\r')" || say "- FAIL: previous channel gave \"$BACKT\""; else say "- FAIL: no previous-channel button"; fi
adb shell input keyevent KEYCODE_BACK; sleep 2; shot 15-tv-floating
find_node "סגירת הטלוויזיה" >/dev/null && say "- PASS: Back shrank the TV to the floating window" || say "- FAIL: no floating window after Back"
find_node "פתיחת הנגן" >/dev/null && tap_text "פתיחת הנגן"; sleep 2
if tap_text "תמונה בתוך תמונה"; then sleep 4; shot 16-tv-pip
  adb shell dumpsys activity activities | grep -q -iE 'pinned|PINNED' && [ "$(media_state)" = 3 ] && say "- PASS: picture in picture (pinned window) while the channel plays, state $(media_state)" || say "- FAIL: not in a pinned window, or not playing in it (state $(media_state))"
else say "- FAIL: no picture-in-picture button"; fi
adb shell am start -n $PKG/.MainActivity >/dev/null; sleep 3
# last channel: kill the app, open it again: the hero offers to continue watching
stop_app; sleep 1; adb shell am start -W -n $PKG/.MainActivity "${EXTRA[@]}" >/dev/null; sleep 8
find_node "להמשיך לצפות" >/dev/null && say "- PASS: after a restart the home screen offers the last channel (\"להמשיך לצפות ב…\")" || say "- FAIL: last channel not offered after restart"
shot 17-last-channel
# radio and TV share one session: playing radio replaces the channel, one notification
tap_text "תחנות בישראל"; for _ in $(seq 1 30); do find_node "קול ברמה" >/dev/null && break; sleep 1; done
tap_text "קשת 12"; wait_playing 30; sleep 2; tap_text "סגירת הטלוויזיה" >/dev/null; sleep 1
tap_text "תחנות בישראל"; sleep 2; tap_text "קול ברמה"; wait_playing 30; sleep 2
N=$(adb shell dumpsys notification --noredact | grep -c "pkg=$PKG.*mediaPlayback\|NotificationRecord.*$PKG"); S=$(adb shell dumpsys media_session | grep -c "package=$PKG")
NOW=$(TITLE | tr -d '\r')
case "$(media_state)|$NOW|$S" in "3|"*"קול ברמה"*"|1") say "- PASS: radio replaced the TV: now playing $NOW, one media session, notification records: $N";; *) say "- FAIL: radio after TV: state $(media_state), now playing $NOW, media sessions: $S, notification records: $N";; esac
adb shell am start -n $PKG/.MainActivity >/dev/null; sleep 1; tap_text "עצירה"
say ""

# ---- 6. dead station message ----
say "## 5. A dead station"
adb shell am start -n $PKG/.MainActivity >/dev/null; sleep 3
shot 07-after-stop
if [ -n "$CATALOG_URL" ]; then
  stop_app; adb shell am start -W -n $PKG/.MainActivity "${EXTRA[@]}" >/dev/null; sleep 5
  tap_text "תחנות בישראל"; for _ in $(seq 1 40); do find_node "קול ברמה" >/dev/null && break; sleep 1; done; sleep 2
  if tap_text "תחנת בדיקה מתה"; then
    # the site's behaviour: "not broadcasting", then the next station of the list with a word about it. A look at the screen can take
    # 15 seconds on a slow machine, so what the app told is also read from its log
    OK=0; END=$(($(date +%s) + 90)); while [ $(date +%s) -lt $END ]; do
      adb logcat -d -s LiveGlobe:I | grep -q "told: .* won't start, moving to" && { OK=2; break; }
      find_node "התחנה לא משדרת כרגע" >/dev/null && { OK=1; break; }; sleep 1; done
    shot 09-dead-station
    if [ $OK = 1 ]; then say "- PASS: after its retries the app says \"התחנה לא משדרת כרגע\" instead of spinning"
    elif [ $OK = 2 ] && wait_playing 40; then say "- PASS: after its retries the app said the station won't start and moved on; now playing: $(TITLE | tr -d '\r')"
    else say "- FAIL: no word about the dead station within 90 s, or the next one did not play (state $(media_state))"; fi
  else say "- test station not found in the list"; fi
  adb shell am start -n $PKG/.MainActivity >/dev/null; sleep 1; tap_text "עצירה"
fi
say ""
fi
if [ "$MODE" != func ]; then
say "## Screens, Hebrew and English"
# one tour per language: home, Israel, playing, full player, search, countries, library, settings
# the five tabs by position (n = 0 home … 4 more, mirrored in Hebrew): while placeholders animate, the screen cannot be dumped
tab() { local n=$1; [ "$2" = he ] && n=$((4 - n)); adb shell input tap $(( (2*n + 1) * SW / 10 )) $((SH * 926 / 1000)); sleep 1; }
hide_kb() { adb shell dumpsys input_method | grep -q mInputShown=true && adb shell input keyevent KEYCODE_BACK; sleep 1; }
tour() { # lang, then the labels in that language
  local L=$1 ISR=$2 OPEN=$3 SEARCH=$4 COUNTRIES=$5 LIB=$6 DISC=$7 MORE=$8 KAN=$9 # 10 to 12: categories, one category, list; 13: the licences; 14: the last source on the about page
  stop_app; sleep 1
  adb shell am start -W -n $PKG/.MainActivity "${EXTRA[@]}" --es lang $L >/dev/null; sleep 6
  link "?c=IL"; adb shell input keyevent KEYCODE_BACK; sleep 5 # both tours start from Israel, wherever the one before ended
  shot s-$L-01-home
  tap_text "$ISR" || say "- FAIL: tour $L: no \"$ISR\""; for _ in $(seq 1 30); do find_node "קול ברמה" >/dev/null && break; sleep 1; done; sleep 2; shot s-$L-02-israel
  tap_text "קול ברמה"; wait_playing 25; sleep 2; shot s-$L-03-playing
  tap_text "$OPEN" || say "- FAIL: tour $L: no \"$OPEN\""; sleep 2; shot s-$L-04-player
  adb shell input keyevent KEYCODE_BACK; sleep 1
  tap_text "$KAN" || tap_text "כאן 11" || say "- FAIL: tour $L: no כאן 11"; sleep 8; shot s-$L-05-tv
  adb shell input tap $((SW/2)) $((SW*9/32)); sleep 1; shot s-$L-06-tv-controls
  adb shell input keyevent KEYCODE_BACK; sleep 2; shot s-$L-07-tv-floating
  adb shell input keyevent KEYCODE_BACK; sleep 1
  tab 2 $L; sleep 3; shot s-$L-08-search
  tap_text "קול ברמה"; sleep 4; shot s-$L-09-search-results
  hide_kb; tab 3 $L; sleep 2; shot s-$L-10-library
  tab 1 $L; sleep 3; shot s-$L-11-discover
  tab 4 $L; sleep 2; shot s-$L-12-more
  adb shell input keyevent KEYCODE_BACK; sleep 1
  link "?view=settings"; shot s-$L-13-settings
  link "?view=countries"; shot s-$L-14-countries
  link "?view=eq"; shot s-$L-15-equaliser
  link "?view=stats"; shot s-$L-16-stats
  link "?view=alarms"; shot s-$L-17-alarms
  link "?view=clock2"; shot s-$L-18-world-clock
  link "?view=add"; shot s-$L-19-add-station
  link "?view=car"; shot s-$L-20-car
  adb shell input keyevent KEYCODE_BACK; sleep 1
  link "?view=palette"; shot s-$L-21-palette
  adb shell input keyevent KEYCODE_BACK; sleep 1
  # the about page grows by a row with every source it asks, and its last button moves down with it: wait until the last one is there
  link "?view=about"; for _ in $(seq 1 12); do find_node "${14}" >/dev/null && break; sleep 1; done
  # from the end of that page (the swipes start above the floating TV) to the licences, and one opened: its text has to be in this very APK
  for _ in 1 2; do adb shell input swipe $((SW/2)) $((SH*6/10)) $((SW/2)) $((SH*2/10)) 300; sleep 1; done
  tap_text "${13}" || say "- FAIL: tour $L: no \"${13}\""; sleep 2; shot s-$L-26-licences
  tap_text "Media3"; sleep 2; seen "Apache License" || say "- FAIL: tour $L: the licence did not open"; shot s-$L-27-licence-text
  link "?filter=tv"; tap_text "$KAN" >/dev/null; sleep 1; adb shell input keyevent KEYCODE_BACK; sleep 1; shot s-$L-22-filter-tv
  link "?c=JP"; sleep 3; shot s-$L-23-link-japan
  # Israel by category, one opened, then back to the plain list
  link "?c=IL"; sleep 2; tap_text "${10}" || say "- FAIL: tour $L: no \"${10}\""; sleep 2; shot s-$L-24-categories
  tap_text "${11}" || say "- FAIL: tour $L: no category \"${11}\""; sleep 2; shot s-$L-25-category-open
  tap_text "${12}"; sleep 1
  adb shell am start -n $PKG/.MainActivity >/dev/null; tap_text "עצירה" || tap_text "Stop"
}
tour he "תחנות בישראל" "פתיחת הנגן" "חיפוש" "בחירת מדינה" "ספרייה" "גלו" "עוד" "כאן 11" "קטגוריות" "חדשות" "רשימה" "רישיונות קוד פתוח" "רשימת התחנות המשותפת"
tour en "Stations in Israel" "Open the player" "Search" "Choose a country" "Library" "Discover" "More" "Kan 11" "Categories" "News" "List" "Open-source licences" "The shared station list"
stop_app; adb shell am start -W -n $PKG/.MainActivity "${EXTRA[@]}" --es lang he >/dev/null; sleep 3
say "- screenshots s-he-* and s-en-*"
fi

# ---- 7. catalog edited once ----
if [ -n "$CATALOG_URL" ] && [ "$MODE" != tour ]; then
  say "## 6. Shared catalog edit seen by the app"
  stop_app; sleep 1
  adb shell am start -W -n $PKG/.MainActivity "${EXTRA[@]}" >/dev/null; sleep 6
  tap_text "תחנות בישראל"; for _ in $(seq 1 30); do find_node "בדיקת עריכה" >/dev/null && break; sleep 1; done
  if find_node "בדיקת עריכה" >/dev/null; then say "- PASS: the edited name from the test copy of data/catalog.json shows in the app"; else say "- FAIL: edited name not shown"; fi
  shot 08-catalog-edit
  adb logcat -d -s LiveGlobe:I | grep -m2 'catalog refreshed' | sed 's/^.*LiveGlobe: /- log: /' | tee -a "$R"
fi
say ""
alive && say "Emulator still answering at the end." || say "THE EMULATOR STOPPED ANSWERING during this run; see logcat.txt for the last thing it logged."
say "Screenshots are next to this file."
crash_check
# a red check when something failed: the release waits for this job
if grep -qE "^- FAIL|^THE EMULATOR STOPPED|test station not found" "$R"; then exit 1; fi
if [ "$MODE" != func ]; then for f in "$OUT"/s-*.png; do [ -s "$f" ] || { say "- FAIL: empty screenshot $f"; exit 1; }; done; fi
exit 0
