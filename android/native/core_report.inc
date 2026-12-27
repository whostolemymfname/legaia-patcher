/* Mistfall's read-only hooks. Appended to libretro_host_interface.c at build time. */
#include "core/gpu_hw.h"
#include "mistfall_video.h"

RETRO_API const char *mistfall_disc_id(void) { return g_running_game.code; }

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
   if (!display->texture)
      return;
   /* Measure the visible source before output scaling, borders and the Android blit.
    * OpenGL uses a negative height. Direct software frames have no texture view. */
   out->baseWidth = HOST_SIZE_WIDTH(display->active_size);
   out->baseHeight = HOST_SIZE_HEIGHT(display->active_size);
   out->width = out->gpu ? (unsigned)abs(display->view_width) : out->baseWidth;
   out->height = out->gpu ? (unsigned)abs(display->view_height) : out->baseHeight;
}
