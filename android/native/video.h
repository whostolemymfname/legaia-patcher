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
void refresh(const void* data, unsigned width, unsigned height, size_t pitch);
bool failed();
void destroy(); // Must run before unloading the core library.
void close();
}
