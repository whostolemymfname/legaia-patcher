/* Compiled into SwanStation's OpenGL upload path. No pixel data is retained.
 * All access is on the emulation worker, including export between frames. */
#include <inttypes.h>
#include <limits.h>
#include <stdio.h>
#include <encodings/xxh3.h>
#include <libretro.h>
#include "mistfall_textures.h"

enum { MIST_MAX_WRITES = 2048, MIST_SLOTS = 2 * MIST_MAX_WRITES };
typedef struct {
   uint64_t hash[2];
   uint16_t width, height;
   unsigned uploads, hits;
} mistfall_write_t;

static struct {
   bool recording;
   unsigned count, hits;
   /* At most half full. Zero denotes an empty slot, indices start at one. */
   uint16_t index[MIST_SLOTS];
   mistfall_write_t rows[MIST_MAX_WRITES];
} mistfall_scan;

RETRO_API void mistfall_textures_reset(void)
{
   memset(&mistfall_scan, 0, sizeof(mistfall_scan));
}

RETRO_API void mistfall_textures_scan(int enabled) { mistfall_scan.recording = enabled != 0; }
RETRO_API unsigned mistfall_textures_count(void) { return mistfall_scan.count; }
RETRO_API unsigned mistfall_textures_hits(void) { return mistfall_scan.hits; }

static void mistfall_observe_write(const void *data, unsigned width, unsigned height,
      const texture_replacement_t *replacement)
{
   uint64_t hash[2];
   unsigned slot;
   mistfall_write_t *row;

   if (replacement && mistfall_scan.hits != UINT_MAX)
      ++mistfall_scan.hits;
   if (!mistfall_scan.recording)
      return;

   /* Match texture_replacements_find exactly. Dimensions distinguish equal
    * buffers uploaded with different shapes, which share one replacement name. */
   if (replacement)
      memcpy(hash, replacement->hash, sizeof(hash));
   else
      xxh3_128(data, (size_t)width * height * sizeof(uint16_t), 0, &hash[0], &hash[1]);
   slot = (unsigned)(hash[0] ^ hash[1] ^ width ^ (height << 3)) % MIST_SLOTS;
   for (;;)
   {
      const unsigned index = mistfall_scan.index[slot];
      if (!index)
      {
         if (mistfall_scan.count == MIST_MAX_WRITES)
            return;
         row = &mistfall_scan.rows[mistfall_scan.count++];
         mistfall_scan.index[slot] = (uint16_t)mistfall_scan.count;
         memcpy(row->hash, hash, sizeof(hash));
         row->width = (uint16_t)width;
         row->height = (uint16_t)height;
         break;
      }
      row = &mistfall_scan.rows[index - 1];
      if (row->width == width && row->height == height &&
            row->hash[0] == hash[0] && row->hash[1] == hash[1])
         break;
      slot = (slot + 1) % MIST_SLOTS;
   }
   if (row->uploads != UINT_MAX) ++row->uploads;
   if (replacement && row->hits != UINT_MAX) ++row->hits;
}

RETRO_API size_t mistfall_textures_csv(char *buffer, size_t capacity)
{
   static const char header[] = "filename,width,height,uploads,hits\n";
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
   for (i = 0; i < mistfall_scan.count; ++i)
   {
      const mistfall_write_t *row = &mistfall_scan.rows[i];
      char line[96];
      const int n = snprintf(line, sizeof(line),
            "vram-write-%016" PRIx64 "%016" PRIx64 ".png,%u,%u,%u,%u\n",
            row->hash[1], row->hash[0], (unsigned)row->width, (unsigned)row->height,
            row->uploads, row->hits);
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
