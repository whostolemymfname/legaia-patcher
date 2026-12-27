/* Included by gpu_hw_opengl.c. A palette page is a draw-time substitution,
 * never a VRAM write. Cache only GPU copies, not decoder-owned pointers. */
#include "system.h"
extern const texture_replacement_t *mistfall_indexed_draw(bool *automatic);

typedef struct {
   gl_texture_t image;
   uint64_t hash[2], last_use;
   uint32_t frame;
   bool automatic;
} mistfall_page_t;

/* The full Rim Elm set uses 24 palette variants at 1024². Keep one copy
 * of each resident if needed. Allocating on first use preserves the cost
 * of smaller packs, and the existing LRU bounds larger user imports. */
enum { MIST_PAGE_SLOTS = 32, MIST_MAX_TEXELS = 24 * 1024 * 1024 };
static struct {
   mistfall_page_t page[MIST_PAGE_SLOTS];
   mistfall_page_t *batch;
   uint32_t generation, texels;
   uint64_t clock;
} s_indexed;

static void mistfall_release_pages(void)
{
   unsigned i;
   for (i=0; i<MIST_PAGE_SLOTS; i++)
      gl_texture_destroy(&s_indexed.page[i].image);
   memset(&s_indexed, 0, sizeof(s_indexed));
}

/* Only run after a batch boundary. At most 96 MiB of RGBA8 on the GL side. */
static mistfall_page_t *mistfall_select_page(const texture_replacement_t *page, bool automatic)
{
   const uint32_t texels=page->width * page->height;
   mistfall_page_t *slot=NULL, *oldest;
   unsigned i;

   for (i=0; i<MIST_PAGE_SLOTS; i++)
   {
      mistfall_page_t *p=&s_indexed.page[i];
      if (!p->image.id)
      {
         /* Small packs should hit in the first few slots. Still search past
          * holes left by an eviction before uploading a new GPU copy. */
         if (!slot) slot=p;
      }
      else if (p->automatic == automatic && !memcmp(p->hash, page->hash, sizeof(p->hash)))
      {
         p->last_use=++s_indexed.clock;
         return p;
      }
   }
   while (!slot || s_indexed.texels + texels > MIST_MAX_TEXELS)
   {
      oldest=NULL;
      for (i=0; i<MIST_PAGE_SLOTS; i++)
      {
         mistfall_page_t *p=&s_indexed.page[i];
         /* Automatic uploads never evict pages still drawing in this
          * scene, especially a manual pack filling most of the cache. */
         if (automatic && g_system.frame_number-p->frame < 90) continue;
         if (p->image.id && (!oldest || p->last_use < oldest->last_use))
            oldest=p;
      }
      if (!oldest) return NULL;
      slot=oldest;
      s_indexed.texels-=slot->image.width * slot->image.height;
      gl_texture_destroy(&slot->image);
   }

   glActiveTexture(GL_TEXTURE1);
   if (!gl_texture_create(&slot->image, page->width, page->height, 1, GL_RGBA8, page->pixels, GL_CLAMP_TO_EDGE))
      slot=NULL;
   else
   {
      slot->automatic=automatic;
      memcpy(slot->hash, page->hash, sizeof(slot->hash));
      slot->last_use=++s_indexed.clock;
      s_indexed.texels+=texels;
   }
   glActiveTexture(GL_TEXTURE0);
   return slot;
}

static void mistfall_gl_draw(void)
{
   const texture_replacement_t *page=NULL;
   bool automatic=false;
   if (GPU_RC_IS_TEXTURED(g_gpu.render_command) &&
         GPU_DRAW_MODE_USES_PALETTE(g_gpu.draw_mode.mode))
      page=mistfall_indexed_draw(&automatic);
   if (page && (page->width != page->height || page->width > 2048 || !page->width || !page->pixels))
      page=NULL;
   if (page || s_indexed.clock)
   {
      const uint32_t generation=mistfall_replacement_generation();
      if (generation != s_indexed.generation)
      {
         gpu_hw_flush();
         mistfall_release_pages();
         s_indexed.generation=generation;
      }
      if (page ? (!s_indexed.batch || s_indexed.batch->automatic != automatic ||
                  memcmp(page->hash, s_indexed.batch->hash, sizeof(page->hash)))
               : s_indexed.batch != NULL)
      {
         gpu_hw_flush();
         s_indexed.batch=page ? mistfall_select_page(page,automatic) : NULL;
      }
      if (s_indexed.batch) s_indexed.batch->frame=g_system.frame_number;
   }
   gpu_hw_draw();
}
