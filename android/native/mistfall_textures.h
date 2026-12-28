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
enum { MIST_FACE_SIZE = 128, MIST_POSE_PGXP = 1, MIST_POSE_SUBPIXEL = 2 };
void mistfall_portrait_watch(unsigned slots);
/* Projected longest side in 1/256 game pixels, or 0 on failure.
 * Flags distinguish an enabled PGXP setting from observed fractional XY. */
int mistfall_portrait(unsigned slot, uint32_t *argb, size_t count, uint32_t *flags);
void mistfall_indexed_watch(int capture, int installed);
unsigned mistfall_indexed_hits(void);
/* Indexed draw commands matched and GL batches bound, per ID since launch.
 * Same sizing and termination convention as mistfall_textures_csv. */
size_t mistfall_indexed_report(char *buffer, size_t capacity);
void mistfall_indexed_batch(const uint64_t hash[2], int automatic);

/* The native cache retains validated 4× images only. Discovery snapshots use
 * the existing gallery record ABI. NULL candidate output checks availability.
 * A NULL submission declines the pending ID for this session. */
enum { MIST_AUTO_PAGE_BYTES = 48 + 2 * 256 * 256, MIST_AUTO_PIXELS = 1024 * 1024 };
void mistfall_auto_toggle(int enabled);
size_t mistfall_auto_candidate(uint8_t *dst, size_t capacity);
int mistfall_auto_submit(const char *id, const uint32_t *rgba);
/* Discoveries, recently bound automatic IDs, automatic batches,
 * resident automatic pages and recently bound manual IDs. */
void mistfall_auto_stats(unsigned out[5]);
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
