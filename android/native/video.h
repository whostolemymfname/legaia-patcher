#pragma once

#ifdef __ANDROID__
#include <android/native_window.h>
#else
struct ANativeWindow;
#endif
#include "libretro.h"

// One session and one render thread. The caller owns the ANativeWindow references.
namespace video {
bool open(ANativeWindow* window);
bool attach(ANativeWindow* window); // nullptr parks the current context offscreen.
bool hardware(retro_hw_render_callback* cb);
void geometry(unsigned maxWidth, unsigned maxHeight);
void reset();
void pixel(retro_pixel_format format);
bool setAspect(unsigned mode); // 0 = 4:3, 1 = 16:9, 2 = stretch to surface.
void setCrisp(bool enabled); // Nearest sampling even on reduction. Defaults to true.
void setEdgeAA(bool enabled); // Optional diagonal smoothing, in place of the normal blit.
void setSmart(bool enabled); // Area sampling per axis. Optional local contrast on the same pass.
void setSharpen(bool enabled);
bool smart();
bool sharpen();
bool edgeAA(); // True only when the last displayed frame used edge smoothing.
// Presented rectangle, in physical output pixels, excluding our black bars.
unsigned outputWidth();
unsigned outputHeight();
void refresh(const void* data, unsigned width, unsigned height, size_t pitch);
bool failed();
void destroy(); // Must run before unloading the core library.
void close();
}
