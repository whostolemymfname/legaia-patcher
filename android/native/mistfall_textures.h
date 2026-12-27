#pragma once

#include <stddef.h>

#ifdef __cplusplus
extern "C" {
#endif

/* On the emulation worker only. Reset at boot, then start or pause collection.
 * Pausing retains the list. Hits count matched uploads over the entire session. */
void mistfall_textures_reset(void);
void mistfall_textures_scan(int enabled);
unsigned mistfall_textures_count(void);
unsigned mistfall_textures_hits(void);

/* NULL queries the required byte count excluding NUL. Supply one extra byte
 * for the terminator. An undersized destination returns 0, never a partial row. */
size_t mistfall_textures_csv(char *buffer, size_t capacity);

#ifdef __cplusplus
}
#endif
