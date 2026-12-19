#!/bin/bash
set -eu
cat app/src/main/java/cn/jieyuan/camera/*.java shader/cash.tsv shader/poems.tsv shader/stickers.tsv >/tmp/jy-letters
pyftsubset /usr/share/fonts/opentype/noto/NotoSerifCJK-Bold.ttc --font-number=2 --text-file=/tmp/jy-letters --output-file=app/src/main/res/font/song.otf
pyftsubset /usr/share/fonts/opentype/noto/NotoSansCJK-Black.ttc --font-number=2 --text-file=/tmp/jy-letters --output-file=app/src/main/res/font/black.otf
