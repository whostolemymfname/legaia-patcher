/* Compiled into the PS1 GPU command processor. CSV scans keep metadata only. */
#include <inttypes.h>
#include <limits.h>
#include <stdio.h>
#include <encodings/xxh3.h>
#include <libretro.h>
#include "mistfall_textures.h"
#include "pgxp.h"

enum { MIST_MAX_WRITES = 2048, MIST_SLOTS = 2 * MIST_MAX_WRITES, MIST_PAGES = 32 * 3 };
typedef struct {
   uint64_t hash[2];
   uint16_t width, height, x, y;
   unsigned uploads, hits, masked;
} mistfall_write_t;

static struct {
   MistfallScanStats stats;
   unsigned count, hits, page_draws[MIST_PAGES];
   /* At most half full. Zero denotes an empty slot, indices start at one. */
   uint16_t index[MIST_SLOTS];
   mistfall_write_t rows[MIST_MAX_WRITES];
} mistfall_scan;

RETRO_API void mistfall_textures_reset(void)
{
   mistfall_portrait_watch(0);
   mistfall_indexed_watch(0,0);
   memset(&mistfall_scan, 0, sizeof(mistfall_scan));
}
RETRO_API void mistfall_textures_scan(int enabled) { mistfall_scan.stats.recording = enabled != 0; }
RETRO_API unsigned mistfall_textures_count(void) { return mistfall_scan.count; }
RETRO_API unsigned mistfall_textures_hits(void) { return mistfall_scan.hits; }
RETRO_API void mistfall_textures_status(MistfallScanStats *stats) { *stats = mistfall_scan.stats; }

static inline void mistfall_increment(unsigned *value)
{
   if (*value != UINT_MAX) ++*value;
}

#include "mistfall_indexed.inc"
#include "mistfall_portrait.inc"

static mistfall_write_t *mistfall_find(const uint64_t hash[2], unsigned width, unsigned height, bool create)
{
   unsigned slot = (unsigned)(hash[0] ^ hash[1] ^ width ^ (height << 3)) % MIST_SLOTS;
   for (;;)
   {
      mistfall_write_t *row;
      const unsigned index = mistfall_scan.index[slot];
      if (!index)
      {
         if (!create || mistfall_scan.count == MIST_MAX_WRITES) return NULL;
         row = &mistfall_scan.rows[mistfall_scan.count++];
         mistfall_scan.index[slot] = (uint16_t)mistfall_scan.count;
         memcpy(row->hash, hash, sizeof(row->hash));
         row->width = (uint16_t)width;
         row->height = (uint16_t)height;
         return row;
      }
      row = &mistfall_scan.rows[index - 1];
      if (row->width == width && row->height == height &&
            row->hash[0] == hash[0] && row->hash[1] == hash[1])
         return row;
      slot = (slot + 1) % MIST_SLOTS;
   }
}

/* See the original GP0 upload before the backend decides whether replacement
 * is possible. Renderer-internal VRAM restores do not come through this path. */
static void mistfall_submit(uint32_t position, uint32_t size, const void *data, bool set_mask, bool check_mask)
{
   MistfallScanStats *stats = &mistfall_scan.stats;
   if (stats->recording)
   {
      if (g_gpu.stat & GPUSTAT_DISPLAY_24BIT)
         mistfall_increment(&stats->movie);
      else
      {
         const unsigned width = GPU_XY_W(size), height = GPU_XY_H(size);
         uint64_t hash[2];
         mistfall_write_t *row;
         mistfall_increment(&stats->uploads);
         if (check_mask) mistfall_increment(&stats->masked);
         xxh3_128(data, (size_t)width * height * sizeof(uint16_t), 0, &hash[0], &hash[1]);
         row = mistfall_find(hash, width, height, true);
         if (row)
         {
            if (!row->uploads)
            {
               row->x = (uint16_t)GPU_XY_W(position);
               row->y = (uint16_t)GPU_XY_H(position);
            }
            mistfall_increment(&row->uploads);
            if (check_mask) mistfall_increment(&row->masked);
         }
      }
   }
   if (mf)
      mf_write(GPU_XY_W(position),GPU_XY_H(position),GPU_XY_W(size),GPU_XY_H(size),
            check_mask || (g_gpu.stat & GPUSTAT_DISPLAY_24BIT) ? NULL : (const uint16_t *)data, set_mask);
   g_gpu.renderer->update_vram(position, size, data, set_mask, check_mask);
}

RETRO_API void mistfall_textures_match(const uint64_t hash[2], unsigned width, unsigned height)
{
   mistfall_increment(&mistfall_scan.hits);
   if (mistfall_scan.stats.recording && !(g_gpu.stat & GPUSTAT_DISPLAY_24BIT))
   {
      mistfall_write_t *row = mistfall_find(hash, width, height, false);
      if (row) mistfall_increment(&row->hits);
   }
}

/* Count real textured draws even when the scene is reusing resident data.
 * A page at a given bit depth is a location, never a replacement hash. */
static inline void mistfall_draw(uint32_t command)
{
   const unsigned mode = g_gpu.draw_mode.mode;
   if (mf_wanted && mf) mf_portrait_draw(command);
   if (mf) mf_draw(command);
   if (mistfall_scan.stats.recording && GPU_RC_IS_TEXTURED(command) && !(mode & GPU_DRAW_MODE_TEXTURE_DISABLE))
   {
      const unsigned type = GPU_DRAW_MODE_TEXTURE_MODE(mode);
      const unsigned page = (mode & GPU_DRAW_MODE_TEXTURE_PAGE_MASK) + 32 * (type > 2 ? 2 : type);
      if (!mistfall_scan.page_draws[page]) ++mistfall_scan.stats.pages;
      mistfall_increment(&mistfall_scan.page_draws[page]);
      mistfall_increment(&mistfall_scan.stats.draws);
   }
}

RETRO_API size_t mistfall_textures_csv(char *buffer, size_t capacity)
{
   static const char header[] = "filename,width,height,uploads,hits,kind,x,y,bpp,draws,masked,copies,movie_writes\n";
   const MistfallScanStats *s = &mistfall_scan.stats;
   size_t length = sizeof(header) - 1;
   unsigned i;
   if (buffer)
   {
      if (capacity <= length)
      {
         if (capacity) buffer[0] = 0;
         return 0;
      }
      memcpy(buffer, header, length);
   }
   for (i = 0; i < mistfall_scan.count + MIST_PAGES + 1; ++i)
   {
      char line[160];
      int n;
      if (i < mistfall_scan.count)
      {
         const mistfall_write_t *row = &mistfall_scan.rows[i];
         n = snprintf(line, sizeof(line),
               "vram-write-%016" PRIx64 "%016" PRIx64 ".png,%u,%u,%u,%u,%s,%u,%u,,,%u,,\n",
               row->hash[1], row->hash[0], (unsigned)row->width, (unsigned)row->height,
               row->uploads, row->hits, row->masked == row->uploads ? "masked" : "upload",
               (unsigned)row->x, (unsigned)row->y, row->masked);
      }
      else if (i < mistfall_scan.count + MIST_PAGES)
      {
         const unsigned page = i - mistfall_scan.count;
         if (!mistfall_scan.page_draws[page]) continue;
         n = snprintf(line, sizeof(line), ",,,,,page,%u,%u,%u,%u,,,\n",
               GPU_DRAW_MODE_PAGE_X(page), GPU_DRAW_MODE_PAGE_Y(page), 4u << (page / 32),
               mistfall_scan.page_draws[page]);
      }
      else
      {
         if (!s->uploads && !s->draws && !s->copies && !s->movie) continue;
         n = snprintf(line, sizeof(line), ",,,%u,,summary,,,,%u,%u,%u,%u\n",
               s->uploads, s->draws, s->masked, s->copies, s->movie);
      }
      if (n <= 0 || (size_t)n >= sizeof(line) || (buffer && length + (size_t)n >= capacity))
      {
         if (buffer) buffer[0] = 0;
         return 0;
      }
      if (buffer) memcpy(buffer + length, line, (size_t)n);
      length += (size_t)n;
   }
   if (buffer) buffer[length] = 0;
   return length;
}
