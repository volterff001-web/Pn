#!/bin/bash
set -x
mkdir -p out
adb root; sleep 5
adb install -r PN-NSE.apk > out/install.txt 2>&1
adb shell pm grant com.pn.nse android.permission.POST_NOTIFICATIONS
adb logcat -c
adb shell am start -W -n com.pn.nse/.MainActivity
sleep 8
adb exec-out screencap -p > out/1_main.png
python3 ci/ui.py tap "START"
sleep 5
adb exec-out screencap -p > out/2_settings.png
python3 ci/ui.py type_edit 0 "sk-ant-dummy-ci-key"
python3 ci/ui.py type_edit 1 "123456:dummy-ci-token"
adb shell input keyevent 111
sleep 1
python3 ci/ui.py tap "SAVE" --scroll
sleep 4
python3 ci/ui.py tap "START"
sleep 5
adb exec-out screencap -p > out/3_started.png
adb shell dumpsys alarm | grep -B2 -A6 "com.pn.nse" > out/alarm.txt
adb shell am start-foreground-service -n com.pn.nse/.ScanService --ez dry true
sleep 120
adb shell am broadcast -n com.pn.nse/.AlarmReceiver
sleep 120
adb shell am start -W -n com.pn.nse/.MainActivity
sleep 5
adb exec-out screencap -p > out/4_after.png
python3 ci/ui.py tap "Log"
sleep 4
adb exec-out screencap -p > out/5_log.png
adb shell cat /data/data/com.pn.nse/shared_prefs/pn.xml > out/prefs.xml
adb logcat -d > out/logcat.txt
grep -E "FATAL|AndroidRuntime" -A25 out/logcat.txt > out/crash.txt || echo "no crash" > out/crash.txt
exit 0
