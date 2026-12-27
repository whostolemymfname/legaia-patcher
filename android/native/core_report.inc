/* Mistfall's read-only hooks. Appended to libretro_host_interface.c at build time. */
#include "core/gpu_hw.h"
#include "mistfall_video.h"

RETRO_API const char *mistfall_disc_id(void) { return g_running_game.code; }

/* rcheevos' PlayStation reader hashes SYSTEM.CNF's boot file on track 1.
 * Give it a private CHD cursor so seeking cannot disturb the live drive.
 * The host supplies the same local path it used to boot the verified disc. */
RETRO_API void *mistfall_cd_open(const char *path, uint32_t track)
{
   cd_image_t *image;
   if (!path || !*path || track != 1)
      return NULL;
   image = cd_image_open_chd(path, 0, NULL);
   if (image && (!image->num_tracks || image->tracks[0].mode == CD_TRACK_AUDIO ||
                 image->tracks[0].first_index >= image->num_indices))
   {
      cd_image_destroy(image);
      return NULL;
   }
   return image;
}

RETRO_API uint32_t mistfall_cd_first(void *handle)
{
   /* cd_image_seek_track adds the physical pregap to each ISO sector. */
   (void)handle;
   return 0;
}

RETRO_API size_t mistfall_cd_read(void *handle, uint32_t sector, void *buffer, size_t requested_bytes)
{
   cd_image_t *image = (cd_image_t *)handle;
   uint8_t raw[CD_RAW_SECTOR_SIZE];
   size_t done = 0;
   if (!image || !buffer || !requested_bytes ||
       sector >= image->indices[image->tracks[0].first_index].length ||
       !cd_image_seek_track(image, 1, sector))
      return 0;
   while (done < requested_bytes && image->position_in_index < image->current_index->length)
   {
      const uint8_t *data = cd_image_lend_data(image, raw);
      size_t n = requested_bytes - done;
      if (!data)
         break;
      if (n > CD_DATA_SECTOR_SIZE)
         n = CD_DATA_SECTOR_SIZE;
      memcpy((uint8_t *)buffer + done, data, n);
      done += n;
   }
   return done;
}

RETRO_API void mistfall_cd_close(void *handle)
{
   cd_image_destroy((cd_image_t *)handle);
}

RETRO_API void mistfall_video_info(MistfallVideo *out)
{
   const host_display_t *display = g_host_display;
   *out = (MistfallVideo){0};
   if (!g_gpu.renderer || !display)
      return;
   /* Hardware presentation alone does not identify the PS1 rasterizer. */
   out->gpu = g_gpu.renderer != &g_gpu_sw_renderer;
   out->scale = out->gpu ? g_gpu_hw.resolution_scale : 1u;
   out->wide = g_settings.gpu_widescreen_hack &&
               g_settings.display_aspect_ratio == DISPLAY_ASPECT_RATIO_R16_9;
   out->rgb24 = GPU_HW_IS_DISPLAY_24BIT();
   out->pgxp = out->gpu && g_settings.gpu_pgxp_enable;
   out->downsample = out->gpu && GPU_HW_IS_DOWNSAMPLING();
   out->smooth = out->gpu && g_gpu_hw.texture_filter == GPU_TEXTURE_FILTER_BILINEAR_BIN_ALPHA;
   if (out->gpu && g_gpu_hw.texture_filter == GPU_TEXTURE_FILTER_XBR_BIN_ALPHA) out->smooth = 2;
   if (out->gpu && g_gpu_hw.texture_filter == GPU_TEXTURE_FILTER_JINC2_BIN_ALPHA) out->smooth = 3;
   out->chroma = out->gpu && g_settings.gpu_24bit_chroma_smoothing;
   out->precise = out->pgxp && g_settings.gpu_pgxp_preserve_proj_fp;
   out->hd = out->gpu && g_settings.enable_vram_write_replacements;
   if (!display->texture)
      return;
   /* Measure the visible source before output scaling, borders and the Android blit.
    * OpenGL uses a negative height. Direct software frames have no texture view. */
   out->baseWidth = HOST_SIZE_WIDTH(display->active_size);
   out->baseHeight = HOST_SIZE_HEIGHT(display->active_size);
   out->width = out->gpu ? (unsigned)abs(display->view_width) : out->baseWidth;
   out->height = out->gpu ? (unsigned)abs(display->view_height) : out->baseHeight;
}
