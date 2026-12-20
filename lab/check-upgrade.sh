#!/usr/bin/env bash
# Compare real APKs, including the signing certificates. This app uses one stable signer.
set -euo pipefail
if (( $# != 2 )); then
    echo "Usage: $0 previous.apk candidate.apk" >&2
    exit 2
fi
sdk=${ANDROID_HOME:-$HOME/android-sdk}
tools=$sdk/build-tools/${BUILD_TOOLS:-34.0.0}
identity() {
    local file=$1 meta signer pkg code
    meta=$("$tools/aapt2" dump badging "$file" | sed -n '/^package: /p')
    pkg=$(sed -n "s/^package: name='\([^']*\)'.*/\1/p" <<< "$meta")
    code=$(sed -n "s/.*versionCode='\([0-9]*\)'.*/\1/p" <<< "$meta")
    signer=$("$tools/apksigner" verify --print-certs "$file" | awk '/^Signer #[0-9]+ certificate SHA-256 digest:/ {print $NF}')
    [[ -n $pkg && $code =~ ^[0-9]+$ && $signer =~ ^[a-fA-F0-9]{64}$ ]] || { echo "无法验证单签名 APK $file" >&2; return 1; }
    echo "$pkg $code $signer"
}
old=$(identity "$1")
new=$(identity "$2")
read -r pkg code signer <<< "$old"
read -r next number cert <<< "$new"
[[ $pkg == "$next" ]] || { echo "包名不同，无法覆盖安装" >&2; exit 1; }
[[ $signer == "$cert" ]] || { echo "签名证书不同，请使用原签名密钥重新打包" >&2; exit 1; }
(( number > code )) || { echo "版本码未递增 ($code → $number)，不作为新版分发" >&2; exit 1; }
echo "$pkg ($code → $number) 签名一致，版本码已递增"
