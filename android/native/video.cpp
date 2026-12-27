#include "video.h"

#include <EGL/egl.h>
#include <GLES3/gl3.h>
#include <android/log.h>
#include <dlfcn.h>
#include <stdlib.h>

namespace video {
namespace {
struct Filter {
    GLuint program = 0;
    GLint source = -1, footprint = -1, detail = -1;
    bool unavailable = false;
};
struct Renderer {
    EGLDisplay display = EGL_NO_DISPLAY;
    EGLConfig config = nullptr;
    EGLContext context = EGL_NO_CONTEXT;
    EGLSurface parking = EGL_NO_SURFACE, window = EGL_NO_SURFACE;
    bool initialized = false, broken = false, resetCalled = false;
    bool crisp = true;
    bool wantAA = false, shownAA = false;
    bool wantSmart = false, shownSmart = false, wantDetail = false, shownDetail = false;
    Filter edge, smart;
    GLuint array = 0;
    void* symbols = nullptr;
    GLint major = 0, minor = 0, textureLimit = 0;
    retro_hw_render_callback hw{};
    retro_pixel_format format = RETRO_PIXEL_FORMAT_0RGB1555;
    unsigned aspect = 0, shownW = 0, shownH = 0;

    // The core renders into the lower-left rectangle of this target. Its size
    // can change every frame, so keep storage for the advertised maximum.
    GLuint fbo = 0, texture = 0;
    unsigned maxW = 1024, maxH = 512, allocatedW = 0, allocatedH = 0;
    uint32_t* rgba = nullptr;
    size_t capacity = 0;
};
Renderer r;

bool fail(const char* what) {
    __android_log_print(ANDROID_LOG_ERROR, "MistfallVideo", "%s (EGL 0x%x)", what, eglGetError());
    r.broken = true;
    return false;
}

retro_proc_address_t RETRO_CALLCONV resolve(const char* name) {
    if (!name) return nullptr;
    // Some EGL implementations only resolve extensions through eglGetProcAddress.
    if (r.symbols) {
        void* fn = dlsym(r.symbols, name);
        if (fn) return reinterpret_cast<retro_proc_address_t>(fn);
    }
    return reinterpret_cast<retro_proc_address_t>(eglGetProcAddress(name));
}

bool ensureTarget(unsigned w, unsigned h) {
    if (r.broken || !w || !h) return false;
    if (w <= r.allocatedW && h <= r.allocatedH) return true;
    if (w > static_cast<unsigned>(r.textureLimit) || h > static_cast<unsigned>(r.textureLimit))
        return fail("Frame exceeds the GLES texture limit");
    if (!r.fbo) glGenFramebuffers(1, &r.fbo);
    if (!r.texture) glGenTextures(1, &r.texture);
    if (!r.fbo || !r.texture) return fail("Cannot create display target");

    GLint oldTexture, oldDraw, oldBuffer;
    glGetIntegerv(GL_TEXTURE_BINDING_2D, &oldTexture);
    glGetIntegerv(GL_PIXEL_UNPACK_BUFFER_BINDING, &oldBuffer);
    glGetIntegerv(GL_DRAW_FRAMEBUFFER_BINDING, &oldDraw);
    glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);
    glBindTexture(GL_TEXTURE_2D, r.texture);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAX_LEVEL, 0);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_LINEAR);
    glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_LINEAR);
    glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, w, h, 0, GL_RGBA, GL_UNSIGNED_BYTE, nullptr);
    glBindFramebuffer(GL_DRAW_FRAMEBUFFER, r.fbo);
    glFramebufferTexture2D(GL_DRAW_FRAMEBUFFER, GL_COLOR_ATTACHMENT0, GL_TEXTURE_2D, r.texture, 0);
    const bool ok = glCheckFramebufferStatus(GL_DRAW_FRAMEBUFFER) == GL_FRAMEBUFFER_COMPLETE;
    glBindFramebuffer(GL_DRAW_FRAMEBUFFER, oldDraw);
    glBindTexture(GL_TEXTURE_2D, oldTexture);
    glBindBuffer(GL_PIXEL_UNPACK_BUFFER, oldBuffer);
    if (!ok) return fail("Incomplete display framebuffer");
    r.allocatedW = w;
    r.allocatedH = h;
    return true;
}

uintptr_t RETRO_CALLCONV framebuffer() {
    return ensureTarget(r.maxW, r.maxH) ? r.fbo : 0;
}

// Run a single pass on the visible frame. This keeps the core's VRAM, mask
// bits and replacement textures untouched and requires no multisampled target.
bool prepareFilter(Filter& filter, bool smart) {
    if (filter.program) return true;
    if (filter.unavailable) return false;
    static const char vertex[] = R"(#version 300 es
out highp vec2 uv;
void main() {
    uv = vec2((gl_VertexID << 1) & 2, gl_VertexID & 2);
    gl_Position = vec4(uv * 2.0 - 1.0, 0.0, 1.0);
}
)";
    static const char edges[] = R"(#version 300 es
precision highp float;
precision highp int;
uniform highp sampler2D frame;
uniform vec3 source;
in vec2 uv;
out vec4 color;
vec3 pixel(ivec2 p) {
    // The texture can be much larger than this frame, especially after a
    // live scale change. Never sample the stale area beyond the active view.
    return texelFetch(frame, clamp(p, ivec2(0), ivec2(source.xy) - 1), 0).rgb;
}
float luma(vec3 c) { return dot(c, vec3(0.299, 0.587, 0.114)); }
void main() {
    vec2 pos = vec2(uv.x, source.z > 0.0 ? 1.0 - uv.y : uv.y) * source.xy;
    ivec2 p = ivec2(pos);
    vec3 center = pixel(p);
    vec3 e = pixel(p + ivec2(1,0)), w = pixel(p - ivec2(1,0));
    vec3 n = pixel(p + ivec2(0,1)), s = pixel(p - ivec2(0,1));
    // A stair step has contrast along both axes. Straight strokes, fine
    // alternating lines and low-contrast detail retain the center texel.
    vec2 gradient = vec2(luma(e - w), luma(n - s));
    float edge = smoothstep(0.06, 0.24, min(abs(gradient.x), abs(gradient.y)));
    vec3 mean = (e + w + n + s) * 0.25;
    // Weight the subpixel facing the edge more heavily, for both enlarging
    // and reducing. No history, so a moving camera leaves no trailing image.
    vec2 toward = sign(gradient) * sign(luma(mean - center));
    float coverage = clamp(0.5 + dot(toward, fract(pos) - 0.5), 0.0, 1.0);
    color = vec4(mix(center, mean, edge * coverage), 1.0);
}
)";
    static const char area[] = R"(#version 300 es
precision highp float;
precision highp int;
uniform highp sampler2D frame;
uniform vec3 source;
uniform vec2 footprint;
uniform bool detail;
in vec2 uv;
out vec4 color;

// Convert a footprint no wider than one texel to a bilinear sample whose
// weights are the overlap with each texel. Integral enlargement stays crisp.
vec2 coverage(vec2 pos, vec2 span) {
    vec2 left = pos - 0.5 * span;
    vec2 weight = clamp((fract(left) + span - 1.0) / span, 0.0, 1.0);
    return floor(left) + 0.5 + weight;
}
vec3 sampleAt(vec2 pos) {
    // A larger frame may be left behind after a live resolution change.
    vec2 coord = clamp(pos, vec2(0.5), source.xy - 0.5);
    return textureLod(frame, coord / vec2(textureSize(frame, 0)), 0.0).rgb;
}
void main() {
    vec2 pos = vec2(uv.x, source.z > 0.0 ? 1.0 - uv.y : uv.y) * source.xy;
    // Halve the footprint on each shrinking axis. This integrates the whole
    // pixel up to 2:1 reduction, even across three texels. For larger ratios
    // cap work at two distributed bilinear samples per shrinking axis.
    bvec2 shrink = greaterThan(footprint, vec2(1.0));
    vec2 span = min(vec2(1.0), footprint * mix(vec2(1.0), vec2(0.5), shrink));
    vec2 delta = mix(vec2(0.0), footprint * 0.25, shrink);
    vec2 a = coverage(pos - delta, span);
    vec2 b = coverage(pos + delta, span);
    vec3 c = sampleAt(a);
    if (shrink.x) c = (c + sampleAt(vec2(b.x, a.y))) * 0.5;
    if (shrink.y) {
        vec3 other = sampleAt(vec2(a.x, b.y));
        if (shrink.x) other = (other + sampleAt(b)) * 0.5;
        c = (c + other) * 0.5;
    }
    if (detail) {
        // Limit the boost to the neighborhood's color range.
        vec2 d = max(footprint, vec2(1.0));
        vec3 w = sampleAt(pos - vec2(d.x, 0.0)), e = sampleAt(pos + vec2(d.x, 0.0));
        vec3 s = sampleAt(pos - vec2(0.0, d.y)), n = sampleAt(pos + vec2(0.0, d.y));
        vec3 lo = min(min(w,e),min(s,n)), hi = max(max(w,e),max(s,n));
        c = clamp(c + 0.32 * (c - (w+e+s+n)*0.25), min(lo,c), max(hi,c));
    }
    color = vec4(c, 1.0);
}
)";
    auto compile=[](GLenum kind, const char* text) -> GLuint {
        const GLuint shader = glCreateShader(kind);
        if (!shader) return 0;
        glShaderSource(shader, 1, &text, nullptr);
        glCompileShader(shader);
        GLint ok;
        glGetShaderiv(shader, GL_COMPILE_STATUS, &ok);
        if (ok) return shader;
        char reason[512] = {};
        glGetShaderInfoLog(shader, sizeof(reason), nullptr, reason);
        __android_log_print(ANDROID_LOG_ERROR, "MistfallVideo", "Output shader: %s", reason);
        glDeleteShader(shader);
        return 0;
    };
    GLuint vs = compile(GL_VERTEX_SHADER, vertex), fs = compile(GL_FRAGMENT_SHADER, smart ? area : edges);
    GLuint program = vs && fs ? glCreateProgram() : 0;
    GLint ok = 0;
    if (program) {
        glAttachShader(program, vs);
        glAttachShader(program, fs);
        glLinkProgram(program);
        glGetProgramiv(program, GL_LINK_STATUS, &ok);
    }
    if (vs) glDeleteShader(vs);
    if (fs) glDeleteShader(fs);
    if (ok) {
        filter.source = glGetUniformLocation(program, "source");
        if (smart) {
            filter.footprint = glGetUniformLocation(program, "footprint");
            filter.detail = glGetUniformLocation(program, "detail");
        }
        if (!r.array) glGenVertexArrays(1, &r.array);
    }
    if (!ok || !r.array || filter.source < 0 || (smart && (filter.footprint < 0 || filter.detail < 0))) {
        if (program) glDeleteProgram(program);
        __android_log_print(ANDROID_LOG_ERROR, "MistfallVideo", "%s unavailable. Using blit.", smart ? "Smart" : "Edge AA");
        filter.unavailable = true;
        return false;
    }
    filter.program = program;
    return true;
}

void drawFilter(const Filter& filter, int left, int bottom, int width, int height, unsigned w, unsigned h, bool flip) {
    // The frontend shares SwanStation's context. Restore its bindings as well
    // as the raster state so the core's own state cache stays valid.
    GLint program, array, unit, texture, sampler, viewport[4];
    glGetIntegerv(GL_VIEWPORT, viewport);
    glGetIntegerv(GL_CURRENT_PROGRAM, &program);
    glGetIntegerv(GL_VERTEX_ARRAY_BINDING, &array);
    glGetIntegerv(GL_ACTIVE_TEXTURE, &unit);
    glActiveTexture(GL_TEXTURE0);
    glGetIntegerv(GL_TEXTURE_BINDING_2D, &texture);
    glGetIntegerv(GL_SAMPLER_BINDING, &sampler);
    constexpr GLenum flags[] = {GL_BLEND, GL_CULL_FACE, GL_DEPTH_TEST, GL_STENCIL_TEST,
                               GL_DITHER, GL_SAMPLE_COVERAGE, GL_SAMPLE_ALPHA_TO_COVERAGE};
    GLboolean enabled[sizeof(flags)/sizeof(flags[0])];
    unsigned i = 0;
    for (GLenum cap : flags) {
        enabled[i] = glIsEnabled(cap);
        if (enabled[i++]) glDisable(cap);
    }
    glViewport(left, bottom, width, height);
    glUseProgram(filter.program);
    glUniform3f(filter.source, float(w), float(h), flip ? 1.0f : 0.0f);
    if (filter.footprint >= 0) {
        glUniform2f(filter.footprint, float(w) / width, float(h) / height);
        glUniform1i(filter.detail, r.wantDetail);
    }
    glBindVertexArray(r.array);
    glBindSampler(0, 0);
    glBindTexture(GL_TEXTURE_2D, r.texture);
    glDrawArrays(GL_TRIANGLES, 0, 3);
    glBindTexture(GL_TEXTURE_2D, texture);
    glBindSampler(0, sampler);
    glActiveTexture(unit);
    glBindVertexArray(array);
    glUseProgram(program);
    glViewport(viewport[0], viewport[1], viewport[2], viewport[3]);
    i = 0;
    for (GLenum cap : flags) if (enabled[i++]) glEnable(cap);
}

// Software frames use a top-left origin and possibly padded scan lines.
// These are libretro's native-endian pixels on little-endian Android ARM64.
bool upload(const void* data, unsigned w, unsigned h, size_t pitch) {
    const bool xrgb = r.format == RETRO_PIXEL_FORMAT_XRGB8888;
    if (w > 2048 || h > 1024 || pitch < w * (xrgb ? 4u : 2u) || pitch > (1u << 20))
        return fail("Invalid software frame");
    if (!ensureTarget(w, h)) return false;
    const size_t pixels = size_t(w) * h;
    if (pixels > r.capacity) {
        void* next = realloc(r.rgba, pixels * sizeof(uint32_t));
        if (!next) return fail("Cannot allocate software frame");
        r.rgba = static_cast<uint32_t*>(next);
        r.capacity = pixels;
    }
    for (unsigned y = 0; y < h; ++y) {
        const auto* src = static_cast<const uint8_t*>(data) + y * pitch;
        auto* out = r.rgba + (h - 1 - y) * w;
        if (xrgb) {
            for (unsigned x = 0; x < w; ++x, src += 4)
                out[x] = 0xff000000u | (src[0] << 16) | (src[1] << 8) | src[2];
        } else {
            const bool rgb565 = r.format == RETRO_PIXEL_FORMAT_RGB565;
            for (unsigned x = 0; x < w; ++x, src += 2) {
                const unsigned v = src[0] | (src[1] << 8);
                const unsigned red = (v >> (rgb565 ? 11 : 10)) & 31;
                const unsigned green = (v >> 5) & (rgb565 ? 63 : 31);
                const unsigned blue = v & 31;
                const unsigned g8 = rgb565 ? (green << 2) | (green >> 4) : (green << 3) | (green >> 2);
                out[x] = 0xff000000u | ((blue << 3 | blue >> 2) << 16) | (g8 << 8)
                         | (red << 3 | red >> 2);
            }
        }
    }
    GLint texture, buffer, unpack[4];
    glGetIntegerv(GL_TEXTURE_BINDING_2D, &texture);
    glGetIntegerv(GL_PIXEL_UNPACK_BUFFER_BINDING, &buffer);
    constexpr GLenum fields[] = {GL_UNPACK_ALIGNMENT, GL_UNPACK_ROW_LENGTH,
                                 GL_UNPACK_SKIP_PIXELS, GL_UNPACK_SKIP_ROWS};
    for (unsigned i=0; i<4; ++i) {
        glGetIntegerv(fields[i], &unpack[i]);
        glPixelStorei(fields[i], i ? 0 : 4);
    }
    glBindBuffer(GL_PIXEL_UNPACK_BUFFER, 0);
    glBindTexture(GL_TEXTURE_2D, r.texture);
    glTexSubImage2D(GL_TEXTURE_2D, 0, 0, 0, w, h, GL_RGBA, GL_UNSIGNED_BYTE, r.rgba);
    glBindTexture(GL_TEXTURE_2D, texture);
    glBindBuffer(GL_PIXEL_UNPACK_BUFFER, buffer);
    for (unsigned i=0; i<4; ++i) glPixelStorei(fields[i], unpack[i]);
    return true;
}
} // namespace

bool open(ANativeWindow* window) {
    if (r.display != EGL_NO_DISPLAY) return fail("A display is already open");
    r.display = eglGetDisplay(EGL_DEFAULT_DISPLAY);
    if (r.display == EGL_NO_DISPLAY || !eglInitialize(r.display, nullptr, nullptr))
        return fail("Cannot initialize EGL");
    r.initialized = true;
    const EGLint attrs[] = {
        EGL_SURFACE_TYPE, EGL_WINDOW_BIT | EGL_PBUFFER_BIT, EGL_RENDERABLE_TYPE, EGL_OPENGL_ES3_BIT,
        EGL_RED_SIZE, 8, EGL_GREEN_SIZE, 8, EGL_BLUE_SIZE, 8, EGL_ALPHA_SIZE, 8, EGL_NONE
    };
    EGLint count = 0;
    if (!eglBindAPI(EGL_OPENGL_ES_API) ||
        !eglChooseConfig(r.display, attrs, &r.config, 1, &count) || !count)
        return fail("No GLES 3 window configuration");
    const EGLint es[] = {EGL_CONTEXT_CLIENT_VERSION, 3, EGL_NONE};
    const EGLint tiny[] = {EGL_WIDTH, 1, EGL_HEIGHT, 1, EGL_NONE};
    r.context = eglCreateContext(r.display, r.config, EGL_NO_CONTEXT, es);
    r.parking = eglCreatePbufferSurface(r.display, r.config, tiny);
    if (r.context == EGL_NO_CONTEXT || r.parking == EGL_NO_SURFACE)
        return fail("Cannot create GLES 3 context");
    if (!attach(window)) return false;
    glGetIntegerv(GL_MAJOR_VERSION, &r.major);
    glGetIntegerv(GL_MINOR_VERSION, &r.minor);
    glGetIntegerv(GL_MAX_TEXTURE_SIZE, &r.textureLimit);
    if (r.major < 3) return fail("GLES 3 is required");
    r.symbols = dlopen("libGLESv3.so", RTLD_NOW | RTLD_LOCAL);
    return true;
}

bool attach(ANativeWindow* window) {
    if (r.broken || r.context == EGL_NO_CONTEXT) return false;
    // Replacing a SurfaceView must not invalidate SwanStation's GPU resources.
    if (!eglMakeCurrent(r.display, r.parking, r.parking, r.context))
        return fail("Cannot park GLES context");
    if (r.window != EGL_NO_SURFACE) {
        eglDestroySurface(r.display, r.window);
        r.window = EGL_NO_SURFACE;
    }
    r.shownW = r.shownH = 0;
    r.shownAA = r.shownSmart = r.shownDetail = false;
    if (!window) return true;
    EGLint visual;
    if (!eglGetConfigAttrib(r.display, r.config, EGL_NATIVE_VISUAL_ID, &visual) ||
        ANativeWindow_setBuffersGeometry(window, 0, 0, visual) != 0)
        return fail("Cannot configure Android surface");
    r.window = eglCreateWindowSurface(r.display, r.config, window, nullptr);
    if (r.window == EGL_NO_SURFACE || !eglMakeCurrent(r.display, r.window, r.window, r.context))
        return fail("Cannot attach Android surface");
    // One synchronized swap per presented frame. Fast-forward skips whole
    // presentations upstream, without changing the audio or swap clock.
    eglSwapInterval(r.display, 1);
    return true;
}

bool hardware(retro_hw_render_callback* cb) {
    if (!cb || r.broken || !cb->context_reset || r.major < 3) return false;
    if (cb->context_type == RETRO_HW_CONTEXT_OPENGLES_VERSION) {
        const unsigned major = static_cast<unsigned>(r.major), minor = static_cast<unsigned>(r.minor);
        if (cb->version_major > major || (cb->version_major == major && cb->version_minor > minor))
            return false;
    } else if (cb->context_type != RETRO_HW_CONTEXT_OPENGLES3) return false;
    // SwanStation uses its own depth and stencil, with a color-only frontend target.
    if (cb->depth || cb->stencil) return false;
    cb->get_current_framebuffer = framebuffer;
    cb->get_proc_address = resolve;
    r.hw = *cb;
    return true;
}

void geometry(unsigned maxWidth, unsigned maxHeight) {
    if (!maxWidth || !maxHeight) return;
    r.maxW = maxWidth;
    r.maxH = maxHeight;
}

void reset() {
    if (!r.broken && !r.resetCalled && r.hw.context_reset && framebuffer()) {
        r.resetCalled = true;
        r.hw.context_reset();
    }
}

void pixel(retro_pixel_format format) { r.format = format; }

bool setAspect(unsigned mode) {
    if (mode > 2) return false;
    r.aspect = mode;
    return true;
}

void setCrisp(bool enabled) { r.crisp = enabled; }
void setEdgeAA(bool enabled) { r.wantAA = enabled; if (enabled) r.wantSmart = false; }
void setSmart(bool enabled) { r.wantSmart = enabled; if (enabled) r.wantAA = false; }
void setSharpen(bool enabled) { r.wantDetail = enabled; }
bool smart() { return r.shownSmart; }
bool sharpen() { return r.shownDetail; }
bool edgeAA() { return r.shownAA; }
unsigned outputWidth() { return r.shownW; }
unsigned outputHeight() { return r.shownH; }

void refresh(const void* data, unsigned w, unsigned h, size_t pitch) {
    // A null refresh duplicates the previous frame. Leave the front buffer alone.
    if (!data || !w || !h || r.broken || r.window == EGL_NO_SURFACE) return;
    const bool hw = data == RETRO_HW_FRAME_BUFFER_VALID;
    if (hw) {
        if (!r.resetCalled || !r.fbo || w > r.allocatedW || h > r.allocatedH) {
            fail("Hardware frame exceeds display target");
            return;
        }
    } else if (!upload(data, w, h, pitch)) return;
    EGLint sw, sh;
    if (!eglQuerySurface(r.display, r.window, EGL_WIDTH, &sw) ||
        !eglQuerySurface(r.display, r.window, EGL_HEIGHT, &sh) || sw < 1 || sh < 1) return;
    // The core's pixel grid can change mid-game. Fit the requested display ratio
    // independently of the internal rendering scale and recalculate after resize.
    int width = sw, height = sh;
    if (r.aspect != 2) {
        const int x = r.aspect == 1 ? 16 : 4, y = r.aspect == 1 ? 9 : 3;
        if (sw * y > sh * x) width = sh * x / y;
        else height = sw * y / x;
        if (!height) height = 1;
    }
    const int left = (sw - width) / 2, bottom = (sh - height) / 2;
    GLint read, draw;
    GLboolean mask[4];
    const GLboolean scissor = glIsEnabled(GL_SCISSOR_TEST);
    const GLboolean discard = glIsEnabled(GL_RASTERIZER_DISCARD);
    glGetBooleanv(GL_COLOR_WRITEMASK, mask);
    glGetIntegerv(GL_READ_FRAMEBUFFER_BINDING, &read);
    glGetIntegerv(GL_DRAW_FRAMEBUFFER_BINDING, &draw);
    glBindFramebuffer(GL_READ_FRAMEBUFFER, r.fbo);
    glBindFramebuffer(GL_DRAW_FRAMEBUFFER, 0);
    glDisable(GL_SCISSOR_TEST);
    if (discard) glDisable(GL_RASTERIZER_DISCARD);
    glColorMask(GL_TRUE, GL_TRUE, GL_TRUE, GL_TRUE);
    const GLfloat black[] = {0, 0, 0, 1};
    glClearBufferfv(GL_COLOR, 0, black);
    const bool flip = hw && !r.hw.bottom_left_origin;
    const bool aa = r.wantAA && prepareFilter(r.edge, false);
    const bool smart = r.wantSmart && prepareFilter(r.smart, true);
    if (aa || smart) {
        drawFilter(smart ? r.smart : r.edge, left, bottom, width, height, w, h, flip);
    } else {
        // Linear enlargement can borrow pixels from stale VRAM above or right
        // of the frame. Allow linear filtering only on reduction.
        const bool enlarged = unsigned(width) > w || unsigned(height) > h;
        glBlitFramebuffer(0, flip ? h : 0, w, flip ? 0 : h, left, bottom, left + width, bottom + height,
                          GL_COLOR_BUFFER_BIT, (r.crisp || enlarged) ? GL_NEAREST : GL_LINEAR);
    }
    glColorMask(mask[0], mask[1], mask[2], mask[3]);
    if (scissor) glEnable(GL_SCISSOR_TEST);
    if (discard) glEnable(GL_RASTERIZER_DISCARD);
    glBindFramebuffer(GL_READ_FRAMEBUFFER, read);
    glBindFramebuffer(GL_DRAW_FRAMEBUFFER, draw);
    if (!eglSwapBuffers(r.display, r.window)) {
        fail("Cannot present Android surface");
        return;
    }
    r.shownW = width;
    r.shownH = height;
    r.shownAA = aa;
    r.shownSmart = smart;
    r.shownDetail = smart && r.wantDetail;
}

bool failed() { return r.broken; }

void destroy() {
    if (r.resetCalled && r.hw.context_destroy) r.hw.context_destroy();
    r.resetCalled = false;
    r.hw = {};
}

void close() {
    if (r.initialized) {
        if (eglGetCurrentContext() == r.context && r.context != EGL_NO_CONTEXT) {
            if (r.edge.program) glDeleteProgram(r.edge.program);
            if (r.smart.program) glDeleteProgram(r.smart.program);
            if (r.array) glDeleteVertexArrays(1, &r.array);
            if (r.texture) glDeleteTextures(1, &r.texture);
            if (r.fbo) glDeleteFramebuffers(1, &r.fbo);
            eglMakeCurrent(r.display, EGL_NO_SURFACE, EGL_NO_SURFACE, EGL_NO_CONTEXT);
        }
        if (r.window != EGL_NO_SURFACE) eglDestroySurface(r.display, r.window);
        if (r.parking != EGL_NO_SURFACE) eglDestroySurface(r.display, r.parking);
        if (r.context != EGL_NO_CONTEXT) eglDestroyContext(r.display, r.context);
        eglTerminate(r.display);
    }
    if (r.symbols) dlclose(r.symbols);
    free(r.rgba);
    r = Renderer{};
}
} // namespace video
