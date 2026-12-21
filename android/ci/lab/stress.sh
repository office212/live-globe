P=com.office212.liveglobe; adb install -r -d t.apk >/dev/null; N=0
for i in $(seq 1 40); do
  timeout 30 adb shell am force-stop $P; sleep 1
  timeout 40 adb shell am start -W -n $P/.MainActivity --es home_cc IL >/dev/null; sleep 14
  [ "$(timeout 10 adb shell echo ok | tr -d '\r')" = ok ] && N=$i || break
done
echo "LAB_STRESS survived $N of 40 cold opens"
