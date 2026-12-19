#!/bin/bash
set -eu
CP="build/local/classes:${ANDROID_HOME:-$HOME/android-sdk}/platforms/android-35/android.jar"
javac -cp "$CP" -d build/local/tests lab/BattleCheck.java
java -ea -cp "$CP:build/local/tests" cn.jieyuan.camera.BattleCheck
