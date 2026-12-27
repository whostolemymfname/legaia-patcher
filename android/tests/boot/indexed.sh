#!/bin/bash
# Same arguments and prerequisites as textures.sh.
set -eu
source_root=$(realpath "$1")
core=$(realpath "$2")
cd "$(dirname "$0")"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
g++ -DANDROID -std=c++17 -Wall -Wextra -fno-rtti -fno-exceptions -I. -I../../native \
    -I"$source_root/dep/libretro-common/include" indexed.cpp ../../native/player.cpp \
    -o "$work/check" -l:libEGL.so.1 -l:libGLESv2.so.2 -ldl -L"$core" -lswancore -lm
imagemagick=$(command -v magick || command -v convert)
for depth in 4 8; do
    echo "$depth-bit palette"
    root="$work/$depth"
    pack="$root/swanstation/textures/TEST-12345"
    mkdir -p "$pack"
    python3 disc.py "$root" --indexed "$depth"
    chdman createcd -i "$root/raw.cue" -o "$root/probe.chd"
    # Stripes five times finer than the original. The lower half of the quad
    # remains transparent in the PNG and must fall through to the red texture.
    "$imagemagick" -size 40x20 xc:black -channel G -fx 'i%2' +channel \
        -gravity NorthWest -background none -extent 1280x1280 "PNG32:$root/page.png"
    LD_LIBRARY_PATH="$core:$LD_LIBRARY_PATH" EGL_PLATFORM=surfaceless LIBGL_ALWAYS_SOFTWARE=true \
        "$work/check" "$root/probe.chd" "$root" "$pack" "$root/page.png"
done
