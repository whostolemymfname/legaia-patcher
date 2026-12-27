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
for depth in 4 8 rim auto4 auto8; do
    echo "Indexed fixture $depth"
    root="$work/$depth"
    pack="$root/swanstation/textures/TEST-12345"
    mkdir -p "$pack"
    if [[ $depth == auto* ]]; then
        python3 disc.py "$root" --indexed "${depth#auto}" --auto
        scale=4
    elif [[ $depth == rim ]]; then
        python3 disc.py "$root" --indexed 4 --rim
        scale=4
    else
        python3 disc.py "$root" --indexed "$depth"
        scale=5
    fi
    chdman createcd -i "$root/raw.cue" -o "$root/probe.chd"
    # One stripe per HD texel. The lower half of the quad
    # remains transparent in the PNG and must fall through to the red texture.
    "$imagemagick" -size "$((8*scale))x$((4*scale))" xc:black -channel G -fx 'i%2' +channel \
        -gravity NorthWest -background none -extent "$((256*scale))x$((256*scale))" "PNG32:$root/page.png"
    LD_LIBRARY_PATH="$core:$LD_LIBRARY_PATH" EGL_PLATFORM=surfaceless LIBGL_ALWAYS_SOFTWARE=true \
        "$work/check" "$root/probe.chd" "$root" "$pack" "$root/page.png" "$scale" "$depth"
done
