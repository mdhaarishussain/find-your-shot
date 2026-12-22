#!/bin/bash
# Starts the test phone, points its camera at a scene that a script can turn, and uses the app the way a person would.
set -u
APK=$1; shift; HERE=$(dirname "$0"); mkdir -p lab-out
if [ -e /dev/video10 ]; then
  echo '{"right":0,"down":0}' > /tmp/pose.json
  python3 "$HERE/feed.py" pano/spruit_sunrise_4k.hdr.jpg /dev/video10 > lab-out/feed.log 2>&1 &
  sleep 3; emulator -webcam-list | tee lab-out/webcams.txt; CAM=$(grep video10 lab-out/webcams.txt | grep -oE 'webcam[0-9]+' | head -1); CAM=${CAM:-webcam0}
else
  CAM=virtualscene
fi
echo "camera: $CAM" | tee lab-out/camera.txt
emulator -avd m32 -no-window -no-audio -no-boot-anim -no-snapshot -gpu swiftshader_indirect -camera-back "$CAM" -camera-front none > lab-out/emulator.log 2>&1 &
PHONE=$!
for k in $(seq 60); do
  kill -0 $PHONE 2> /dev/null || { echo "the phone did not start"; tail -20 lab-out/emulator.log; exit 2; }
  [ "$(timeout 5 adb shell getprop sys.boot_completed 2> /dev/null | tr -d '\r')" = 1 ] && break; sleep 3
done
adb shell settings put global window_animation_scale 0; adb shell settings put global transition_animation_scale 0; adb shell wm size; adb shell wm density
timeout 120 adb install -r "$APK" | tee lab-out/install.txt
adb logcat -c; adb logcat -v time > lab-out/logcat.txt &
timeout 480 python3 -u "$HERE/drive.py" "$@"; CODE=$?
grep -E "FATAL|AndroidRuntime|FindYourShot" lab-out/logcat.txt | head -60 > lab-out/errors.txt
adb emu kill > /dev/null 2>&1
exit $CODE
