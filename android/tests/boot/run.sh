#!/bin/bash
# Linux, Mesa, pycdlib, chdman. Supply a prepared source tree and desktop core build.
set -eu
source_root=$(realpath "$1")
core=$(realpath "$2")
cd "$(dirname "$0")"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
python3 disc.py "$work"
chdman createcd -i "$work/raw.cue" -o "$work/probe.chd"
g++ -DANDROID -std=c++17 -Wall -Wextra -fno-rtti -fno-exceptions -I. -I../../native \
    -I"$source_root/dep/libretro-common/include" probe.cpp ../../native/player.cpp \
    -o "$work/probe" -l:libEGL.so.1 -l:libGLESv2.so.2 -ldl -L"$core" -lswancore -lm
LD_LIBRARY_PATH="$core:${LD_LIBRARY_PATH:-}" EGL_PLATFORM=surfaceless LIBGL_ALWAYS_SOFTWARE=true \
    "$work/probe" "$work/probe.chd" "$work"
