#!/bin/bash
# Linux + Mesa. Pass a prepared SwanStation source tree for libretro.h.
set -eu
source_root=$(realpath "$1")
cd "$(dirname "$0")"
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
g++ -DANDROID -std=c++17 -Wall -Wextra -fno-rtti -fno-exceptions -I. -I../../native \
    -I"$source_root/dep/libretro-common/include" smart.cpp -o "$work/check" \
    -l:libEGL.so.1 -l:libGLESv2.so.2 -ldl
EGL_PLATFORM=surfaceless LIBGL_ALWAYS_SOFTWARE=true "$work/check"
