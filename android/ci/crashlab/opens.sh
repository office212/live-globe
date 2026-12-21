#!/bin/bash
# Cold-opens t.apk OPENS times, restarting the emulator after a death. The emulator is our own child, so its exit status is known.
# Usage: opens.sh <opens> <gpu mode> <stop: kill = force-stop while the globe draws | home = leave the app first, as a person does>
OPENS=$1; GPU=${2:-swiftshader_indirect}; STOP=${3:-kill}
PATH=$ANDROID_HOME/platform-tools:$ANDROID_HOME/emulator:$(dirname "$(ls $ANDROID_HOME/cmdline-tools/*/bin/sdkmanager | head -1)"):$PATH
export ANDROID_AVD_HOME=$HOME/.android/avd; mkdir -p "$ANDROID_AVD_HOME" out /tmp/cores
sudo sysctl -qw kernel.core_pattern=/tmp/cores/core.%e.%p.%s vm.max_map_count=${MAPS:-$(sysctl -n vm.max_map_count)}; sudo chmod 777 /tmp/cores; ulimit -c unlimited
T0=$(date +%s%3N); t() { echo $(( $(date +%s%3N) - T0 )); }
yes no | avdmanager create avd --force -n test --abi google_apis/x86_64 --package "system-images;android-34;google_apis;x86_64" --device pixel_7 >/dev/null
sed -i 's/^hw.cpu.ncore.*//' "$ANDROID_AVD_HOME/test.avd/config.ini"; echo hw.cpu.ncore=2 >> "$ANDROID_AVD_HOME/test.avd/config.ini"
A() { timeout 40 adb "$@"; }
P=com.office212.liveglobe
boot() {
  B=$((B+1)); emulator -port 5554 -avd test -no-window -gpu $GPU -no-snapshot -noaudio -no-boot-anim -verbose > out/emu-$B.log 2>&1 & E=$!
  for i in $(seq 1 90); do [ "$(timeout 5 adb shell getprop sys.boot_completed 2>/dev/null | tr -d '\r')" = 1 ] && break; sleep 2; done
  A shell input keyevent 82; [ "$DBG" = 1 ] || true; A install -r t.apk >/dev/null || { sleep 5; A install -r t.apk; }
  P=$(A shell pm list packages liveglobe | head -1 | tr -d '\r' | sed 's/package://'); sleep 5
  (adb logcat -v time > out/logcat-$B.txt 2>/dev/null &)
}
up() { kill -0 $E 2>/dev/null; }
died() { # $1 phase, $2 ms since phase start
  wait $E; S=$?; DEATHS=$((DEATHS+1)); echo "CRASHLAB_DEATH open=$i phase=$1 after_ms=$2 status=$S"; echo "$i" >> out/deaths
  C=$(ls -t /tmp/cores/* 2>/dev/null | head -1); find /tmp/android-* "$HOME/.android" -newer out/start \( -name '*.dmp' -o -path '*pending*' -type f \) 2>/dev/null | sed 's/^/CRASHLAB_DUMP /'
  tail -n 25 out/emu-$B.log | cut -c1-300 | sed 's/^/CRASHLAB_STDERR /'
  if [ -n "$C" ]; then
    echo "CRASHLAB_CORE $C $(du -h "$C" | cut -f1)"
    BIN=$(ls $ANDROID_HOME/emulator/qemu/linux-x86_64/qemu-system-x86_64-headless)
    timeout 300 gdb -batch -ex 'info threads' -ex 'echo ----\n' -ex 'bt 40' -ex 'info registers' -ex 'x/12i $pc' -ex 'p $_siginfo' -ex 'info sharedlibrary' "$BIN" "$C" > out/gdb-$DEATHS.txt 2>&1
    timeout 300 gdb -batch -ex 'thread apply all bt 12' "$BIN" "$C" > out/gdball-$DEATHS.txt 2>&1
    sed -n '/^----/,/^rip/p' out/gdb-$DEATHS.txt | cut -c1-220 | sed 's/^/CRASHLAB_BT /'; grep -A14 'si_signo\|=> ' out/gdb-$DEATHS.txt | head -40 | sed 's/^/CRASHLAB_SIG /'; rm -f /tmp/cores/*
  fi
}
hold() { # phase, ms: wait, noticing the moment the emulator goes
  local s=$(t); while [ $(( $(t) - s )) -lt $2 ]; do up || { died $1 $(( $(t) - s )); return 1; }; sleep 0.2; done; }
B=0; DEATHS=0; DONE=0; KILLS=0; touch out/start; boot
for i in $(seq 1 $OPENS); do
  up || { died between 0; boot; }
  if [ $STOP = home ]; then A shell input keyevent HOME; hold leaving 2000 || boot; fi
  S=$(date +%s%3N); A shell pidof $P >/dev/null && KILLS=$((KILLS+1)); A shell am force-stop $P >/dev/null 2>&1; hold stop 1500 || { boot; }
  A shell am start -W -n $P/com.office212.liveglobe.MainActivity ${EXTRA:---es home_cc IL} >/dev/null 2>&1; echo "open $i start_ms=$(( $(date +%s%3N) - S )) maps=$(wc -l < /proc/$E/maps 2>/dev/null) rss=$(ps -o rss= -p $E)"
  hold open 14000 || { boot; continue; }
  DONE=$((DONE+1)); [ $i = 3 ] && adb exec-out screencap -p > out/shot.png
done
echo "CRASHLAB_RESULT opens=$OPENS kills_of_running_app=$KILLS deaths=$DEATHS gpu=$GPU stop=$STOP"
kill $E 2>/dev/null; sleep 3; kill -9 $E 2>/dev/null; true
