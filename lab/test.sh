#!/bin/bash
set -eu
for m in base spatial fold1 fold2 detail garden;do
  grain=1
  if [ "$m" = base ]; then grain=0;fi
  bash lab/batch.sh "$m" "$grain"
done
lab/measure in ref garden >research/tones.txt
lab/magenta in ref garden >research/magenta.txt
lab/score base spatial fold1 fold2 detail garden >research/scores.txt
awk '($1=="fold1"&&$2<=6830)||($1=="fold2"&&$2>=6832&&$2<=6834)||($1=="detail"&&$2>=6835){a+=$3;b+=$4;n++;print}END{print "CV",n,a/n,b/n}' research/scores.txt |tee research/cv.txt
for f in samples/input/*;do lab/run garden "$f" samples/output/$(basename "$f");done
lab/run garden pairs/in/6835.jpg /tmp/jy-identity.png 0
compare -metric MAE pairs/in/6835.jpg /tmp/jy-identity.png null: 2>research/identity.txt || true
lab/run garden pairs/in/6835.jpg /tmp/jy-bench.png 1 1 100 >research/benchmark.txt
mkdir -p report
cp pairs/garden.jpg report/comparison.jpg
list=()
for n in 6817 6826 6830 6832 6833 6834 6835 6837 6841;do
 m=fold1
 if [ "$n" -ge 6832 ];then m=fold2;fi
 if [ "$n" -ge 6835 ];then m=detail;fi
 list+=(pairs/{in,ref,"$m"}/"$n".jpg)
done
montage "${list[@]}" -tile 3x -geometry '400x267+2+2' -background '#121B1A' report/validation.jpg
list=()
for i in samples/input/*.jpg;do list+=("$i" "${i/input/output}");done
montage "${list[@]}" -tile 4x -geometry '350x225+2+2' -background '#0a1c1a' report/scenes.jpg
