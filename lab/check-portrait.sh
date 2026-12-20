#!/bin/bash
set -euo pipefail
serial=${1:?Pass one adb serial}
sdk=${ANDROID_HOME:-$HOME/android-sdk}
jar=$sdk/platforms/android-35/android.jar
out=build/portrait-test
mkdir -p "$out"
javac --release 8 -cp "build/local/classes:$jar" -d "$out" lab/PortraitCheck.java
"$sdk/build-tools/34.0.0/d8" --min-api 29 --lib "$jar" --output "$out" "$out"/cn/jieyuan/camera/PortraitCheck.class build/local/classes/cn/jieyuan/camera/Battle{,\$Actor}.class
remote=/data/local/tmp/portrait-check-$$.dex
trap 'adb -s "$serial" shell rm -f "$remote"' EXIT
adb -s "$serial" push "$out/classes.dex" "$remote"
adb -s "$serial" shell "chmod 444 $remote && CLASSPATH=$remote app_process /system/bin cn.jieyuan.camera.PortraitCheck"
