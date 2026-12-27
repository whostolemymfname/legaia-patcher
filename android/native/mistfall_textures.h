#pragma once

#include <stddef.h>
#include <stdint.h>

#ifdef __cplusplus
extern "C" {
#endif

/* All access, including exports, runs on the emulation worker. */
typedef struct MistfallScanStats {
    unsigned recording, uploads, masked, pages, draws, copies, movie;
} MistfallScanStats;

void mistfall_textures_reset(void);
void mistfall_indexed_watch(int capture, int installed);
unsigned mistfall_indexed_hits(void);
/* Indexed draw commands matched and GL batches bound, per ID since launch.
 * Same sizing and termination convention as mistfall_textures_csv. */
size_t mistfall_indexed_report(char *buffer, size_t capacity);
void mistfall_indexed_batch(const uint64_t hash[2]);
size_t mistfall_indexed_scene(uint8_t *dst, size_t capacity);
void mistfall_textures_scan(int enabled);
unsigned mistfall_textures_count(void);
unsigned mistfall_textures_hits(void);
void mistfall_textures_status(MistfallScanStats *stats);

/* Called by the renderer only after a replacement lookup succeeds. */
void mistfall_textures_match(const uint64_t hash[2], unsigned width, unsigned height);

/* NULL queries the required byte count excluding NUL. Supply one extra byte
 * for the terminator. An undersized destination returns 0, never a partial row. */
size_t mistfall_textures_csv(char *buffer, size_t capacity);

#ifdef __cplusplus
}
#endif
