#!/bin/bash
# Same arguments as run.sh. Also needs ImageMagick for the test pattern.
set -eu
source_root=$(realpath "$1")
core=$(realpath "$2")
cd "$(dirname "$0")"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
python3 disc.py "$work" --textures
chdman createcd -i "$work/raw.cue" -o "$work/probe.chd"
pack="$work/swanstation/textures/TEST-12345"
mkdir -p "$pack"
name=vram-write-c907ecc1d9338446926d9be322c2ce9a.png
imagemagick=$(command -v magick || command -v convert)
"$imagemagick" -size 40x40 xc:black -channel G -fx 'i%2' +channel "PNG32:$pack/$name"
g++ -DANDROID -std=c++17 -Wall -Wextra -fno-rtti -fno-exceptions -I. -I../../native \
    -I"$source_root/dep/libretro-common/include" textures.cpp ../../native/player.cpp \
    -o "$work/textures" -l:libEGL.so.1 -l:libGLESv2.so.2 -ldl -L"$core" -lswancore -lm
LD_LIBRARY_PATH="$core:${LD_LIBRARY_PATH:-}" EGL_PLATFORM=surfaceless LIBGL_ALWAYS_SOFTWARE=true \
    "$work/textures" "$work/probe.chd" "$work" "$name"
