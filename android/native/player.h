#pragma once

#include <cstdint>
#include "mistfall_video.h"

// One core on one worker thread. The display context must already be current.
namespace player {
bool boot(const char* path, const char* system, const char* save, int scale);
const char* serial();
void patches(const char* code);
int run(int buttons, int16_t* audio, int capacity, bool present = true); // interleaved stereo sample count
uint8_t* ram();
uint8_t* card();
double fps();
MistfallVideo videoInfo();
bool setScale(unsigned scale);
bool setFilter(bool smooth);
bool setAspect(unsigned mode);
void stop();
}
