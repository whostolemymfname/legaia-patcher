/* Private CPU upload mirror for the opt-in palette gallery and indexed packs.
 * Never reads back the GL framebuffer. Never modifies emulated VRAM. */
#include "texture_replacements.h"

enum { MF_RECENT = 512, MF_LIMIT = 48, MF_BYTES = MIST_AUTO_PAGE_BYTES,
       MF_RESIDENT = 24, MF_DISCOVERED = 8192, MF_FRESH = 90 };

/* Automatic HD stores only IDs and eligibility until the worker supplies a
 * finished page. The fixed table is at most half full and never moves.
 * GPU objects and manual pack decoder pointers have separate lifetimes. */
typedef struct {
   uint64_t id[2];
   uint32_t bound, drawn;
   bool known, rejected, active;
   texture_replacement_t *image;
} mf_auto_row;

typedef struct {
   mf_auto_row *owner;
   texture_replacement_t image;
} mf_auto_slot;

typedef struct {
   bool enabled;
   unsigned discovered, batches;
   mf_auto_row *pending;
   mf_auto_row rows[2*MF_DISCOVERED];
   mf_auto_slot slots[MF_RESIDENT];
} mf_auto;
typedef struct {
   uint32_t page, palette, bits, frame, draws, serial, colours, generation;
   uint64_t id[2];
   const texture_replacement_t *image;
   unsigned poly_frame, poly_frames;
   mf_auto_row *candidate;
} mf_use;

typedef struct {
   uint64_t id[2];
   unsigned matches, batches, bound, generation;
} mf_match;

typedef struct {
   bool capture, installed;
   mf_auto *automatic;
   unsigned hits, revision, matched;
   mf_match report[MIST_SLOTS];
   uint16_t ram[512][1024];
   uint8_t valid[512][1024];
   uint32_t rows[512], serial[32];
   struct { uint32_t revision; uint64_t digest[2]; } slices[32];
   mf_use uses[MF_RECENT];
} mf_mirror;
static mf_mirror *mf;
static const texture_replacement_t *mf_active;
static bool mf_is_auto;

RETRO_API void mistfall_indexed_watch(int capture, int installed)
{
   if (mf && mf->automatic)
   {
      unsigned i;
      for (i = 0; i < MF_RESIDENT; ++i)
         free((void *)mf->automatic->slots[i].image.pixels);
      free(mf->automatic);
   }
   free(mf);
   mf = NULL;
   mf_active = NULL;
   if (capture || installed)
   {
      mf = (mf_mirror *)calloc(1, sizeof(*mf));
      if (mf)
      {
         mf->capture = capture != 0;
         mf->installed = installed != 0;
      }
   }
}
RETRO_API unsigned mistfall_indexed_hits(void) { return mf ? mf->hits : 0; }
const texture_replacement_t *mistfall_indexed_draw(bool *automatic)
{
   *automatic = mf_is_auto;
   return mf_active;
}

/* Arm just the upload mirror even on an Original launch. This keeps a live
 * switch to HD possible without reading back VRAM or restarting the scene. */
RETRO_API void mistfall_auto_toggle(int enabled)
{
   mf_auto *a;
   unsigned i;
   if (!mf) mf = (mf_mirror *)calloc(1,sizeof(*mf));
   if (!mf) return;
   if (enabled && !mf->automatic)
      mf->automatic = (mf_auto *)calloc(1,sizeof(mf_auto));
   a = mf->automatic;
   if (!a || a->enabled == (enabled != 0)) return;
   a->enabled = enabled != 0;
   a->pending = NULL;
   mf_active = NULL;
   for (i = 0; i < MF_RESIDENT; ++i)
      if (a->slots[i].owner) a->slots[i].owner->active = false;
}

static mf_auto_row *mf_find_auto(const uint64_t id[2], bool create)
{
   mf_auto *a = mf->automatic;
   unsigned index = (unsigned)(id[0] ^ id[1]) % (2*MF_DISCOVERED);
   for (;;)
   {
      mf_auto_row *row = &a->rows[index];
      if (!row->known)
      {
         if (!create || a->discovered == MF_DISCOVERED) return NULL;
         ++a->discovered;
         row->known = true;
         memcpy(row->id,id,sizeof(row->id));
         return row;
      }
      if (!memcmp(row->id,id,sizeof(row->id))) return row;
      index = (index+1) % (2*MF_DISCOVERED);
   }
}

RETRO_API void mistfall_auto_stats(unsigned out[5])
{
   const mf_auto *a = mf ? mf->automatic : NULL;
   unsigned i;
   memset(out,0,5*sizeof(*out));
   if (mf && mf->matched && g_settings.enable_vram_write_replacements)
   {
      const unsigned generation = mistfall_replacement_generation();
      for (i = 0; i < MIST_SLOTS; ++i)
      {
         const mf_match *row = &mf->report[i];
         if (row->batches && row->generation == generation &&
               g_system.frame_number - row->bound < MF_FRESH) ++out[4];
      }
   }
   if (!a) return;
   out[0] = a->discovered;
   out[2] = a->batches;
   for (i = 0; i < MF_RESIDENT; ++i)
   {
      const mf_auto_row *row = a->slots[i].owner;
      if (!row) continue;
      ++out[3];
      if (a->enabled && row->active && g_system.frame_number - row->bound < MF_FRESH)
         ++out[1];
   }
}

/* The recent page cache and GL textures can both be evicted mid-game.
 * Keep only IDs and counts for the session, bounded by the pack import limit.
 * The table stays at most half full and a zero match count means empty. */
static void mf_count(const uint64_t id[2], bool batch)
{
   unsigned slot = (unsigned)(id[0] ^ id[1]) % MIST_SLOTS;
   for (;;)
   {
      mf_match *row = &mf->report[slot];
      if (!row->matches)
      {
         if (batch || mf->matched >= MIST_MAX_WRITES) return;
         memcpy(row->id,id,sizeof(row->id));
         ++mf->matched;
      }
      else if (memcmp(row->id,id,sizeof(row->id)))
      {
         slot = (slot + 1) % MIST_SLOTS;
         continue;
      }
      if (batch)
      {
         row->bound = g_system.frame_number;
         row->generation = mistfall_replacement_generation();
      }
      mistfall_increment(batch ? &row->batches : &row->matches);
      return;
   }
}

/* A hardware batch can group several primitives or draw multiple passes.
 * Count only binds with a working indexed program, not shader fallbacks. */
void mistfall_indexed_batch(const uint64_t hash[2], int automatic)
{
   if (!mf) return;
   if (!automatic) mf_count(hash,true);
   else if (mf->automatic && mf->automatic->enabled)
   {
      mf_auto_row *row = mf_find_auto(hash,false);
      if (!row || !row->image) return;
      row->bound = g_system.frame_number;
      row->active = true;
      mistfall_increment(&mf->automatic->batches);
   }
}

RETRO_API size_t mistfall_indexed_report(char *buffer, size_t capacity)
{
   size_t length = 1;
   unsigned i;
   if (buffer)
   {
      if (!capacity) return 0;
      buffer[0] = 0;
      if (capacity < 3) return 0;
   }
   for (i = 0; mf && i < MIST_SLOTS; ++i)
   {
      const mf_match *row = &mf->report[i];
      char line[96];
      int n;
      if (!row->matches) continue;
      n = snprintf(line,sizeof(line),
            "%s{\"id\":\"%016" PRIx64 "%016" PRIx64 "\",\"matches\":%u,\"batches\":%u}",
            length > 1 ? "," : "",row->id[1],row->id[0],row->matches,row->batches);
      if (n <= 0 || (size_t)n >= sizeof(line) || (buffer && length + (size_t)n + 2 > capacity))
         return 0;
      if (buffer) memcpy(buffer+length,line,(size_t)n);
      length += (size_t)n;
   }
   if (buffer)
   {
      buffer[0] = '[';
      buffer[length] = ']';
      buffer[length+1] = 0;
   }
   return length + 1;
}

/* Split wrapping uploads at the right edge. Mask-checked writes depend on the
 * framebuffer, so unknown destination words use the native shader instead. */
static void mf_write(unsigned x, unsigned y, unsigned w, unsigned h, const uint16_t *src, bool mask)
{
   unsigned line;
   if (!mf || !w || !h) return;
   ++mf->revision;
   for (line = 0; line < h; ++line)
   {
      const unsigned row = (y + line) & 511;
      unsigned done = 0;
      mf->rows[row] = mf->revision;
      while (done < w)
      {
         const unsigned start = (x + done) & 1023;
         const unsigned n = MIN_OF(w - done, 1024 - start);
         unsigned i;
         for (i = start / 64; i <= (start + n - 1) / 64; ++i)
            mf->serial[i + (row / 256) * 16] = mf->revision;
         memset(&mf->valid[row][start], src != NULL, n);
         if (src)
         {
            memcpy(&mf->ram[row][start], src + line * w + done, 2 * n);
            if (mask)
               for (i = 0; i < n; ++i) mf->ram[row][start+i] |= 0x8000;
         }
         else memset(&mf->ram[row][start], 0, 2 * n);
         done += n;
      }
   }
}

/* The GPU may also copy a rendered frame. Only propagate known, non-overlapping
 * contiguous transfers and drop all other destinations from the mirror. */
static void mf_copy(uint32_t src, uint32_t dst, unsigned w, unsigned h)
{
   const unsigned x = GPU_XY_W(dst), y = GPU_XY_H(dst);
   const unsigned sx = GPU_XY_W(src), sy = GPU_XY_H(src);
   unsigned i;
   if (!mf) return;
   if ((g_gpu.stat & (GPUSTAT_CHECK_MASK | GPUSTAT_SET_MASK)) ||
         MAX_OF(x,sx) + w > 1024 || MAX_OF(y,sy) + h > 512 ||
         (x < sx+w && sx < x+w && y < sy+h && sy < y+h))
   {
      mf_write(x,y,w,h,NULL,false);
      return;
   }
   for (i = 0; i < h; ++i)
   {
      mf_write(x,y+i,w,1,&mf->ram[sy+i][sx],false);
      memcpy(&mf->valid[y+i][x], &mf->valid[sy+i][sx], w);
   }
}

/* A 4-bit page uses one 64-word slice. An 8-bit page uses two.
 * Hash dirty slices once regardless of how many different palettes use them. */
static void mf_slice(unsigned p, uint64_t out[2])
{
   if (mf->slices[p].revision != mf->serial[p])
   {
      struct { uint16_t words[64]; uint8_t known[64]; } data[256];
      unsigned i;
      for (i = 0; i < 256; ++i)
      {
         memcpy(data[i].words, &mf->ram[(p/16)*256+i][(p%16)*64], sizeof(data[i].words));
         memcpy(data[i].known, &mf->valid[(p/16)*256+i][(p%16)*64], sizeof(data[i].known));
      }
      xxh3_128(data, sizeof(data), 0, &mf->slices[p].digest[0], &mf->slices[p].digest[1]);
      mf->slices[p].revision = mf->serial[p];
   }
   memcpy(out, mf->slices[p].digest, 16);
}

static unsigned mf_serial(unsigned p, unsigned bits)
{
   return bits == 4 ? mf->serial[p] : MAX_OF(mf->serial[p], mf->serial[p+1]);
}

static void mf_draw(uint32_t rc)
{
   const unsigned mode = g_gpu.draw_mode.mode;
   const unsigned p = mode & GPU_DRAW_MODE_TEXTURE_PAGE_MASK, palette = g_gpu.draw_mode.palette;
   const unsigned cx = GPU_PALETTE_X(palette), cy = GPU_PALETTE_Y(palette);
   const unsigned bits = GPU_DRAW_MODE_TEXTURE_MODE(mode) ? 8 : 4;
   const unsigned slot = ((p*73 + palette*17 + (palette>>7) + bits) % (MF_RECENT/4)) * 4;
   const unsigned now = g_system.frame_number;
   unsigned serial, generation, i;
   const bool manual = mf && mf->installed && g_settings.enable_vram_write_replacements;
   const bool automatic = mf && mf->automatic && mf->automatic->enabled &&
         GPU_RC_PRIMITIVE(rc) == GPU_PRIMITIVE_POLYGON && !(rc & GPU_RC_TRANSPARENT);
   mf_use *u;
   mf_active = NULL;
   mf_is_auto = false;
   /* Keep mirroring writes for live re-enable, but skip lookup and hashing
    * while neither gallery capture nor replacements need page identities. */
   if (!mf || (!mf->capture && !manual && !automatic) ||
         !GPU_RC_IS_TEXTURED(rc) || !GPU_DRAW_MODE_USES_PALETTE(mode) ||
         (mode & GPU_DRAW_MODE_TEXTURE_DISABLE) || (g_gpu.stat & GPUSTAT_DISPLAY_24BIT) ||
         (bits == 8 && (p%16 == 15 || cx > 768))) return;
   serial = mf_serial(p,bits);
   if (!serial || !mf->rows[cy]) return;
   generation = mistfall_replacement_generation();
   u = &mf->uses[slot];
   for (i = slot; i < slot+4; ++i)
   {
      mf_use *item = &mf->uses[i];
      if (item->page == p && item->palette == palette && item->bits == bits)
      {
         u = item;
         break;
      }
      if (!item->bits || item->frame < u->frame) u = item;
   }
   if (i == slot+4 || u->serial != serial || u->colours != mf->rows[cy] || u->generation != generation)
   {
      /* Deliberately different from the hash of a raw upload. Addresses do
       * not enter the identity, so relocated identical pages can still match. */
      uint64_t key[7] = { UINT64_C(0x4d46504147450800) | bits, 0,0,0,0,0,0 };
      uint64_t id[2];
      const unsigned n = 1u << bits;
      const uint16_t *clut = &mf->ram[cy][cx];
      if (memchr(&mf->valid[cy][cx], 0, n)) return;
      mf_slice(p,key+1);
      if (bits == 8) mf_slice(p+1,key+3);
      xxh3_128(clut, n*2, 0, key+5, key+6);
      xxh3_128(key, sizeof(key), 0, id, id+1);
      if (i == slot+4 || memcmp(id,u->id,sizeof(id)))
      {
         u->draws = u->poly_frames = 0;
         u->candidate = NULL;
      }
      memcpy(u->id,id,sizeof(id));
      u->page = p;
      u->palette = palette;
      u->bits = bits;
      u->serial = serial;
      u->colours = mf->rows[cy];
      u->generation = generation;
      u->image = manual ? texture_replacements_find(key,sizeof(key)/2) : NULL;
      if (u->image && (u->image->width != u->image->height || u->image->width > 2048))
         u->image = NULL;
   }
   u->frame = now;
   mistfall_increment(&u->draws);
   mf_active = manual ? u->image : NULL;
   if (mf_active)
   {
      mistfall_increment(&mf->hits);
      mf_count(u->id,false);
   }
   else if (automatic)
   {
      /* Count distinct frames, never just draw calls in a burst. Skip
       * rectangular sprites and semitransparent effects, including when
       * a shared palette has already qualified through other primitives. */
      if (!u->poly_frames || now-u->poly_frame > 15) u->poly_frames = 1;
      else if (u->poly_frame != now) mistfall_increment(&u->poly_frames);
      u->poly_frame = now;
      if (!u->candidate && u->poly_frames >= 4)
         u->candidate = mf_find_auto(u->id,true);
      if (u->candidate && u->candidate->image)
      {
         u->candidate->drawn = now;
         mf_active = u->candidate->image;
         mf_is_auto = true;
      }
   }
}

static int mf_popular(const void *a, const void *b)
{
   const mf_use *x = *(const mf_use *const *)a, *y = *(const mf_use *const *)b;
   return x->draws > y->draws ? -1 : x->draws < y->draws ? 1 : memcmp(x->id,y->id,16);
}

static void mf_decode_page(const mf_use *u, uint8_t *out)
{
   const unsigned x = GPU_DRAW_MODE_PAGE_X(u->page), y = GPU_DRAW_MODE_PAGE_Y(u->page);
   const unsigned shift = u->bits, mask = (1u << shift)-1, per = 16 / shift;
   const uint16_t *clut = &mf->ram[GPU_PALETTE_Y(u->palette)][GPU_PALETTE_X(u->palette)];
   uint32_t meta[] = { x,y,shift,u->draws };
   unsigned r,c;
   snprintf((char *)out,33,"%016" PRIx64 "%016" PRIx64,u->id[1],u->id[0]);
   memcpy(out+32,meta,sizeof(meta));
   for (r = 0; r < 256; ++r)
      for (c = 0; c < 256; ++c)
      {
         const unsigned col = x+c/per;
         const unsigned index = (mf->ram[y+r][col] >> ((c%per)*shift)) & mask;
         const uint16_t color = mf->valid[y+r][col] ? clut[index] : 0;
         memcpy(out+48+(r*256+c)*2,&color,2);
      }
}

/* Called only on explicit capture, between frames on the emulator thread.
 * Never associate an old ID with pixels overwritten since its last draw.
 * Android ARM64 and our desktop test runner are both little endian. */
RETRO_API size_t mistfall_indexed_scene(uint8_t *dst, size_t capacity)
{
   mf_use *recent[MF_RECENT];
   unsigned count = 0, i, saved = 0;
   if (!mf || !mf->capture) return 0;
   for (i = 0; i < MF_RECENT; ++i)
   {
      mf_use *u = &mf->uses[i];
      if (u->draws && g_system.frame_number - u->frame < 90 &&
            mf_serial(u->page,u->bits) == u->serial &&
            mf->rows[GPU_PALETTE_Y(u->palette)] == u->colours) recent[count++] = u;
   }
   qsort(recent,count,sizeof(*recent),mf_popular);
   for (i = 0; i < count && saved < MF_LIMIT; ++i)
   {
      const mf_use *u = recent[i];
      unsigned j;
      for (j = 0; j < saved; ++j) if (!memcmp(recent[j]->id,u->id,16)) break;
      if (j < saved) continue;
      recent[saved] = recent[i];
      if (dst)
      {
         if (capacity < (saved+1u)*MF_BYTES) return 0;
         mf_decode_page(u,dst + saved*MF_BYTES);
      }
      ++saved;
   }
   return (size_t)saved*MF_BYTES;
}

/* Evict only cold pages. A crowded view can draw more than 24 palettes per
 * frame. Rebuilding previously uploaded images on every pass would stall it. */
static mf_auto_slot *mf_available(mf_auto *a)
{
   mf_auto_slot *oldest = NULL;
   unsigned age = MF_FRESH-1, i;
   for (i = 0; i < MF_RESIDENT; ++i)
   {
      mf_auto_slot *slot = &a->slots[i];
      unsigned idle;
      if (!slot->owner) return slot;
      idle = g_system.frame_number - slot->owner->drawn;
      if (idle > age)
      {
         age = idle;
         oldest = slot;
      }
   }
   return oldest;
}

/* Like explicit capture, this snapshot is made only between frames while
 * all pages and their palette rows still have the recorded revisions. */
RETRO_API size_t mistfall_auto_candidate(uint8_t *out, size_t capacity)
{
   mf_auto *a = mf ? mf->automatic : NULL;
   const mf_use *best = NULL;
   const unsigned now = g_system.frame_number;
   unsigned i;
   if (!a || !a->enabled || a->pending || (g_gpu.stat & GPUSTAT_DISPLAY_24BIT) ||
         !mf_available(a)) return 0;
   for (i = 0; i < MF_RECENT; ++i)
   {
      const mf_use *u = &mf->uses[i];
      const mf_auto_row *row = u->candidate;
      if (!row || row->image || row->rejected || u->image || u->poly_frames < 4 ||
            now-u->poly_frame >= 30 || u->generation != mistfall_replacement_generation() ||
            mf_serial(u->page,u->bits) != u->serial ||
            mf->rows[GPU_PALETTE_Y(u->palette)] != u->colours) continue;
      if (!best || u->draws > best->draws) best = u;
   }
   if (!best) return 0;
   if (out)
   {
      if (capacity < MF_BYTES) return 0;
      mf_decode_page(best,out);
      a->pending = best->candidate;
   }
   return MF_BYTES;
}

/* Single request in flight. No borrowed JVM or gallery data survives this
 * call. Only exact content + palette IDs can select the result on a draw. */
RETRO_API int mistfall_auto_submit(const char *id, const uint32_t *rgba)
{
   mf_auto *a = mf ? mf->automatic : NULL;
   mf_auto_row *row;
   mf_auto_slot *slot;
   uint32_t *pixels;
   char pending[33];
   unsigned i;
   if (!a || !a->enabled || !a->pending || !id) return 0;
   row = a->pending;
   snprintf(pending,sizeof(pending),"%016" PRIx64 "%016" PRIx64,row->id[1],row->id[0]);
   if (strcmp(pending,id)) return 0;
   a->pending = NULL;
   if (!rgba)
   {
      row->rejected = true;
      return 1;
   }
   slot = mf_available(a);
   if (!slot) return 0;
   pixels = (uint32_t *)slot->image.pixels;
   if (!pixels)
   {
      pixels = (uint32_t *)malloc(MIST_AUTO_PIXELS * sizeof(*pixels));
      if (!pixels) return 0;
   }
   if (slot->owner)
   {
      slot->owner->image = NULL;
      slot->owner->active = false;
   }
   /* Android arm64 and the desktop probe both store words little endian. */
   for (i = 0; i < MIST_AUTO_PIXELS; ++i) pixels[i] = __builtin_bswap32(rgba[i]);
   slot->image.pixels = pixels;
   memcpy(slot->image.hash,row->id,sizeof(row->id));
   slot->image.width = slot->image.height = 1024;
   slot->owner = row;
   row->image = &slot->image;
   row->drawn = g_system.frame_number;
   return 1;
}
