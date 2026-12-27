#pragma once

#include <cstdint>

// One core on one worker thread. The display context must already be current.
namespace player {
bool boot(const char* path, const char* system, const char* save, int scale);
const char* serial();
void patches(const char* code);
int run(int buttons, int16_t* audio, int capacity); // interleaved stereo sample count
uint8_t* ram();
uint8_t* card();
double fps();
bool accelerated();
void stop();
}
