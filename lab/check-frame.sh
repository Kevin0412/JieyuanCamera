#!/bin/bash
set -euo pipefail
serial=${1:?Pass one adb serial}
sdk=${ANDROID_HOME:-$HOME/android-sdk}
jar=$sdk/platforms/android-35/android.jar
out=build/frame-test
mkdir -p "$out"
javac --release 8 -cp "build/local/classes:$jar" -d "$out" lab/FrameCheck.java
"$sdk/build-tools/34.0.0/d8" --min-api 29 --lib "$jar" --output "$out" "$out"/cn/jieyuan/camera/FrameCheck.class
remote=/data/local/tmp/frame-check-$$.dex
trap 'adb -s "$serial" shell rm -f "$remote"' EXIT
adb -s "$serial" push "$out/classes.dex" "$remote"
adb -s "$serial" shell "chmod 444 $remote && CLASSPATH=$remote:$(adb -s "$serial" shell pm path cn.jieyuan.camera.release | tr -d "\r" | cut -d: -f2) app_process /system/bin cn.jieyuan.camera.FrameCheck"
