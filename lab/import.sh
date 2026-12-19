#!/bin/bash
set -eu
mkdir -p pairs/{in,ref}
for id in 6817 6826 6830 6832 6833 6834 6835 6837 6841; do
 convert "$1/IMG_$id.JPG" -auto-orient -resize 1200x1200 -strip -quality 98 pairs/in/$id.jpg
 convert "$1/IMG_$id.jpg" -resize 1200x1200 -strip -quality 98 pairs/ref/$id.jpg
done
