#!/bin/bash
set -eu
if [ -x /usr/lib/jvm/java-17-openjdk-amd64/bin/javac ];then export PATH=/usr/lib/jvm/java-17-openjdk-amd64/bin:$PATH;fi
S=${ANDROID_HOME:-$HOME/android-sdk}
T=$S/build-tools/${BUILD_TOOLS:-34.0.0}
A=$S/platforms/android-35/android.jar
# Keep APK metadata in sync with the Gradle build.
code=$(awk '$1 == "versionCode" {print $2}' app/build.gradle)
name=$(awk '$1 == "versionName" {gsub(/"/,"",$2); print $2}' app/build.gradle)
if [[ ! "$code" =~ ^[1-9][0-9]*$ || -z "$name" ]]; then
    echo '无法读取 app/build.gradle 的版本号' >&2
    exit 1
fi
D=build/local
rm -rf "$D"; mkdir -p "$D"/{classes,dex} dist
for dep in app/libs/*.aar;do
 unzip -p "$dep" classes.jar > "$D/$(basename "$dep" .aar).jar"
done
unzip -q app/libs/tensorflow-lite.aar 'jni/*' -d "$D"
mv "$D/jni" "$D/lib"
cd app/src/main
"$T/aapt2" compile --no-crunch --dir res -o ../../../"$D"/res.zip
cd ../../..
sed 's/<manifest /<manifest package="cn.jieyuan.camera.release" /' app/src/main/AndroidManifest.xml > "$D/AndroidManifest.xml"
"$T/aapt2" link -I "$A" --manifest "$D/AndroidManifest.xml" -o "$D/app.apk" --min-sdk-version 29 --target-sdk-version 35 --version-code "$code" --version-name "$name" -A shader "$D/res.zip"
javac -classpath "$D/*" -source 8 -target 8 -bootclasspath "$A:$T/core-lambda-stubs.jar" -encoding UTF-8 -d "$D/classes" app/src/main/java/cn/jieyuan/camera/*.java
"$T/d8" --lib "$A" --min-api 29 --output "$D/dex" "$D"/*.jar $(find "$D/classes" -name '*.class')
(cd "$D/dex"; zip -q ../app.apk classes*.dex; cd ..; zip -qr app.apk lib)
"$T/zipalign" -f 4 "$D/app.apk" "$D/aligned.apk"
if [ -n "${JIEYUAN_KEYSTORE:-}" ]; then
    : "${JIEYUAN_PASSWORD_FILE:?Set the path to your private signing password file}"
    "$T/apksigner" sign --ks "$JIEYUAN_KEYSTORE" --ks-pass "file:$JIEYUAN_PASSWORD_FILE" --out dist/Jieyuan.apk "$D/aligned.apk"
else
    K=${DEBUG_KEYSTORE:-$HOME/.android/debug.keystore}
    if [ ! -f "$K" ];then
        mkdir -p "$(dirname "$K")"
        keytool -genkeypair -alias androiddebugkey -keystore "$K" -storepass android -keypass android -keyalg RSA -validity 10000 -dname CN=AndroidDebug
    fi
    "$T/apksigner" sign --ks "$K" --ks-pass pass:android --out dist/Jieyuan.apk "$D/aligned.apk"
fi
"$T/apksigner" verify --verbose dist/Jieyuan.apk
