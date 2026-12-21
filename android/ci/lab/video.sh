# TV picture while the quality keeps changing: a pattern (corner colours; centre red = 360p, white = 1080p), then real live channels.
P=com.office212.liveglobe; mkdir -p shots
(nohup python3 liveproxy.py >proxy.log 2>&1 &); sleep 2
adb install -r t.apk >/dev/null
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell am start -W -n $P/.MainActivity --es home_cc IL >/dev/null; sleep 12
open() { adb logcat -c; adb shell "am start -a android.intent.action.VIEW -d 'https://office212.github.io/live-globe/?u=$1&n=$2&k=tv' $P" >/dev/null; }
sizes() { echo "LAB_SIZES $1 $(adb logcat -d -s LiveGlobe:I | grep -oE "TV picture [0-9x]+" | cut -d" " -f3 | tr "\n" " ")"; }
open "http://10.0.2.2:8000/multi.m3u8" pattern
for t in $(seq 1 75); do sleep 6; adb exec-out screencap -p > s.png; python3 android-lab-grid.py s.png "LAB_VIDEO pattern t$t"; done; sizes pattern
for ch in "economy https://r.il.cdn-redge.media/livehls/oil/calcala-live/live/channel10/live.livx/playlist.m3u8" "keshet12 https://r.il.cdn-redge.media/livehls/oil/freetv/live/keshet_12/live.livx/playlist.m3u8" "reshet13 https://d2xg1g9o5vns8m.cloudfront.net/out/v1/0855d703f7d5436fae6a9c7ce8ca5075/index.m3u8" "kan11 https://kancdn.medonecdn.net/livehls/oil/kancdn-live/live/kan11/live.livx/playlist.m3u8"; do
  set -- $ch; rm -f shots/*
  E=$(python3 -c "import urllib.parse,sys; print(urllib.parse.quote(urllib.parse.quote(sys.argv[1],safe=''),safe=''))" "$2")
  (timeout 480 ffmpeg -loglevel error -i "$2" -map 0:v:0 -vf "fps=2,scale=480:270" shots/air-%04d.jpg > ff.txt 2>&1 &)
  sleep 4; open "http://10.0.2.2:8000/live?u%3D$E" $1
  for t in $(seq 1 60); do sleep 6; adb exec-out screencap -p > shots/app-$(printf %02d $t).png; done
  sleep 20; sizes $1; adb logcat -d | grep -E "stream error|Caused by: .*(Exception|w1)|stalled" | cut -c1-200 | sort | uniq -c | sort -rn | head -5 | sed "s/^/LAB_ERR $1 /"; tail -3 proxy.log | sed "s/^/LAB_PX $1 /"; head -2 ff.txt | sed "s/^/LAB_FF $1 /"; python3 android-lab-match.py $1
done
