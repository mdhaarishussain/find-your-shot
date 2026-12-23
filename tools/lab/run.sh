#!/bin/bash
# Starts a test phone, turns it in the emulator's own room where a script asks for that, and uses the app the way a person would.
# run.sh APP CAMERA PARTS...     CAMERA: virtualscene (a room, can be turned) or emulated (a still test picture that gives full-size photos)
set -u
APK=$1; CAM=$2; shift 2; HERE=$(dirname "$0"); mkdir -p lab-out; rm -f /tmp/pose.json
emulator -avd m32 -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -camera-back "$CAM" -camera-front none -grpc 8554 > lab-out/emulator.log 2>&1 &
PHONE=$!
for k in $(seq 60); do
  kill -0 $PHONE 2> /dev/null || { echo "the phone did not start"; tail -20 lab-out/emulator.log; exit 2; }
  [ "$(timeout 5 adb shell getprop sys.boot_completed 2> /dev/null | tr -d '\r')" = 1 ] && break; sleep 3
done
adb shell settings put global window_animation_scale 0; adb shell settings put global transition_animation_scale 0; adb shell wm size; adb shell wm density
if [ "$CAM" = virtualscene ]; then echo '{"right":0,"down":0}' > /tmp/pose.json; python3 -u "$HERE/turn.py" > lab-out/turn.log 2>&1 & fi
timeout 120 adb install -r "$APK" | tee lab-out/install.txt
adb logcat -d -v time | grep -i camera > lab-out/camera-boot.txt; adb logcat -c; adb logcat -v time > lab-out/logcat.txt &
timeout 480 python3 -u "$HERE/drive.py" "$@"; CODE=$?
grep -E "FATAL|AndroidRuntime|FindYourShot" lab-out/logcat.txt | head -60 > lab-out/errors.txt
adb emu kill > /dev/null 2>&1
exit $CODE
