# 1) a stream forced to switch quality while playing (centre square red = 360p, white = 1080p); 2) the real Kan 11 next to its own broadcast
P=com.office212.liveglobe; mkdir -p shots
adb install -r t.apk >/dev/null
adb shell settings put secure immersive_mode_confirmations confirmed
adb shell am start -W -n $P/.MainActivity --es home_cc IL >/dev/null; sleep 12
adb shell "am start -a android.intent.action.VIEW -d 'https://office212.github.io/live-globe/?u=http://10.0.2.2:8000/multi.m3u8&n=multi&k=tv' $P" >/dev/null
for t in 1 2 3 4 5 6 7 8 9 10; do sleep 7; adb exec-out screencap -p > shots/multi-$t.png; python3 android-lab-grid.py shots/multi-$t.png "LAB_VIDEO multi t$t"; done
U=https://kancdn.medonecdn.net/livehls/oil/kancdn-live/live/kan11/live.livx/playlist.m3u8
(timeout 150 ffmpeg -loglevel error -i "$U" -vf "fps=1,scale=480:-2" shots/air-%03d.jpg >/dev/null 2>&1 &)
adb shell "am start -a android.intent.action.VIEW -d 'https://office212.github.io/live-globe/?u=$U&n=kan&k=tv' $P" >/dev/null
for t in 1 2 3 4 5 6 7 8; do sleep 11; adb exec-out screencap -p > shots/app-$t.png; done
sleep 25
python3 android-lab-match.py
