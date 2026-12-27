#pragma once

#include <cstdint>
#include "mistfall_video.h"

// One core on one worker thread. The display context must already be current.
namespace player {
bool boot(const char* path, const char* system, const char* save, int scale, bool nativeGpu = false);
const char* serial();
void patches(const char* code);
int run(int buttons, int16_t* audio, int capacity, bool present = true); // interleaved stereo sample count
uint8_t* ram();
uint8_t* card();
double fps();
MistfallVideo videoInfo();
bool setScale(unsigned scale);
bool setTexture(unsigned mode); // 0 nearest, 1 bilinear, 2 xBR, 3 JINC2.
bool setEffects(unsigned pgxp, bool movies, bool hd, bool baseline);
bool setHD(bool enabled);
bool setFilter(bool smooth);
bool setFastBoot(bool enabled); // Before boot only. Defaults to skipping the BIOS intro.
bool setAspect(unsigned mode);
void stop();
}
