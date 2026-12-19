#!/bin/bash
set -eu
mode=$1
mkdir -p pairs/"$mode" samples/output
list=()
for f in pairs/in/*.jpg; do
 name=$(basename "$f")
 lab/run "$mode" "$f" pairs/"$mode"/"$name" 1 "${2:-1}"
 list+=("$f" pairs/ref/"$name" pairs/"$mode"/"$name")
done
montage "${list[@]}" -tile 3x -geometry '400x267+2+2' -background '#121B1A' pairs/"$mode".jpg
convert pairs/"$mode".jpg -resize 850 /tmp/"$mode".jpg
