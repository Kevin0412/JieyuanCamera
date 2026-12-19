#!/bin/bash
set -eu
for t in extract palette render score magenta measure; do
  g++ -std=c++17 -O3 lab/$t.cpp -o lab/$t $(pkg-config --cflags --libs opencv4 egl glesv2)
done
