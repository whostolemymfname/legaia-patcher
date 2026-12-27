/* Private CPU upload mirror for the opt-in palette gallery and indexed packs.
 * Never reads back the GL framebuffer. Never modifies emulated VRAM. */
#include "texture_replacements.h"

enum { MF_RECENT = 512, MF_LIMIT = 48, MF_BYTES = 48 + 2 * 256 * 256 };
typedef struct {
   uint32_t page, palette, bits, frame, draws, serial, colours, generation;
   uint64_t id[2];
   const texture_replacement_t *image;
} mf_use;

typedef struct {
   uint64_t id[2];
   unsigned matches, batches;
} mf_match;

typedef struct {
   bool capture, installed;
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

RETRO_API void mistfall_indexed_watch(int capture, int installed)
{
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
const texture_replacement_t *mistfall_indexed_draw(void) { return mf_active; }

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
      mistfall_increment(batch ? &row->batches : &row->matches);
      return;
   }
}

/* A hardware batch can group several primitives or draw multiple passes.
 * Count only binds with a working indexed program, not shader fallbacks. */
void mistfall_indexed_batch(const uint64_t hash[2])
{
   if (mf) mf_count(hash,true);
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
   mf_use *u;
   mf_active = NULL;
   /* Keep mirroring writes for live re-enable, but skip lookup and hashing
    * while neither gallery capture nor replacements need page identities. */
   if (!mf || (!mf->capture && !g_settings.enable_vram_write_replacements) ||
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
      if (i == slot+4 || memcmp(id,u->id,sizeof(id))) u->draws = 0;
      memcpy(u->id,id,sizeof(id));
      u->page = p;
      u->palette = palette;
      u->bits = bits;
      u->serial = serial;
      u->colours = mf->rows[cy];
      u->generation = generation;
      u->image = mf->installed ? texture_replacements_find(key,sizeof(key)/2) : NULL;
      if (u->image && (u->image->width != u->image->height || u->image->width > 2048))
         u->image = NULL;
   }
   u->frame = now;
   mistfall_increment(&u->draws);
   mf_active = u->image;
   if (mf_active)
   {
      mistfall_increment(&mf->hits);
      mf_count(u->id,false);
   }
}

static int mf_popular(const void *a, const void *b)
{
   const mf_use *x = *(const mf_use *const *)a, *y = *(const mf_use *const *)b;
   return x->draws > y->draws ? -1 : x->draws < y->draws ? 1 : memcmp(x->id,y->id,16);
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
      const unsigned x = GPU_DRAW_MODE_PAGE_X(u->page), y = GPU_DRAW_MODE_PAGE_Y(u->page);
      const unsigned shift = u->bits, mask = (1u << shift)-1, per = 16 / shift;
      const uint16_t *clut = &mf->ram[GPU_PALETTE_Y(u->palette)][GPU_PALETTE_X(u->palette)];
      uint32_t meta[] = { x,y,shift,u->draws };
      unsigned r, c, j;
      for (j = 0; j < saved; ++j) if (!memcmp(recent[j]->id,u->id,16)) break;
      if (j < saved) continue;
      recent[saved] = recent[i];
      if (dst)
      {
         uint8_t *out;
         if (capacity < (saved+1u)*MF_BYTES) return 0;
         out = dst + saved*MF_BYTES;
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
      ++saved;
   }
   return (size_t)saved*MF_BYTES;
}
