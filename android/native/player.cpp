#include "player.h"
#include "video.h"

#include <cstdarg>
#include <cstdio>
#include <cstring>
#include <string>
#ifdef __ANDROID__
#include <android/log.h>
#endif

extern "C" const char* mistfall_disc_id(void);

namespace player {
namespace {
constexpr int maxScale = 6;
constexpr const char* scales[maxScale+1] = {nullptr, "1", "2", "3", "4", "5", "6"};
constexpr const char* textures[] = {"Nearest", "BilinearBinAlpha", "xBRBinAlpha", "JINC2BinAlpha"};
struct Session {
    bool initialized = false, loaded = false, quitting = false, optionsChanged = false, present = true;
    std::string system, save, path;
    int scale = 3, bootScale = 3;
    unsigned verifyScaleIn = 0;
    unsigned texture = 0, pgxp = 0;
    bool movies = false, hd = false, baseline = false;
    bool wide = false, fastBoot = true;
    uint16_t buttons = 0;
    double frequency = 60.0;
    int16_t* samples = nullptr;
    int length = 0, capacity = 0;
};
Session s;

void RETRO_CALLCONV log(enum retro_log_level level, const char* format, ...) {
    if (level < RETRO_LOG_WARN) return;
    va_list args;
    va_start(args, format);
#ifdef __ANDROID__
    __android_log_vprint(ANDROID_LOG_WARN,"MistfallCore",format,args);
#else
    vfprintf(stderr, format, args);
#endif
    va_end(args);
}
const char* option(const char* key) {
    if (!key || strncmp(key,"swanstation_",12) != 0) return nullptr;
    key += 12;
    if (!strcmp(key,"GPU_Renderer")) return s.bootScale == 1 ? "Software" : "OpenGL";
    if (!strcmp(key,"GPU_ResolutionScale")) return scales[s.scale];
    const bool enhanced = s.bootScale > 1 && !s.baseline;
    if (!strcmp(key,"GPU_PGXPEnable") || !strcmp(key,"GPU_PGXPTextureCorrection"))
        return enhanced && (s.pgxp == 0 ? s.bootScale >= 3 : s.pgxp >= 2) ? "true" : "false";
    if (!strcmp(key,"GPU_PGXPPreserveProjFP")) return enhanced && s.pgxp == 3 ? "true" : "false";
    if (!strcmp(key,"GPU_ChromaSmoothing24Bit")) return enhanced && s.movies ? "true" : "false";
    if (!strcmp(key,"TextureReplacements_EnableVRAMWriteReplacements")) return enhanced && s.hd ? "true" : "false";
    // The core bypasses VRAM replacements with multisampling. Edge AA runs at presentation.
    if (!strcmp(key,"GPU_MSAA")) return "1";
    if (!strcmp(key,"GPU_TextureFilter")) return textures[s.texture];
    if (!strcmp(key,"Display_AspectRatio")) return s.wide ? "16:9" : "4:3";
    if (!strcmp(key,"GPU_WidescreenHack")) return s.wide ? "true" : "false";
    if (!strcmp(key,"GPU_DownsampleMode")) return "Disabled";
    if (!strcmp(key,"GPU_TrueColor")) return enhanced ? "true" : "false";
    if (!strcmp(key,"CPU_ExecutionMode")) return "Recompiler";
    if (!strcmp(key,"MemoryCards_Card1Type")) return "Libretro";
    if (!strcmp(key,"MemoryCards_Card2Type")) return "None";
    if (!strcmp(key,"BIOS_PathNTSCU")) return "scph5501.bin";
    if (!strcmp(key,"BIOS_PatchFastBoot")) return s.fastBoot ? "true" : "false";
    // The pinned core uses per-setting defaults when an option is absent.
    return nullptr;
}
void timing(const retro_system_av_info& av) {
    if (av.timing.fps > 40 && av.timing.fps < 75) s.frequency = av.timing.fps;
    video::geometry(av.geometry.max_width,av.geometry.max_height);
}
bool RETRO_CALLCONV environment(unsigned cmd, void* data) {
    switch (cmd) {
        case RETRO_ENVIRONMENT_GET_SYSTEM_DIRECTORY:
        case RETRO_ENVIRONMENT_GET_CORE_ASSETS_DIRECTORY:
            *static_cast<const char**>(data) = s.system.c_str(); return true;
        case RETRO_ENVIRONMENT_GET_SAVE_DIRECTORY:
            *static_cast<const char**>(data) = s.save.c_str(); return true;
        case RETRO_ENVIRONMENT_GET_LOG_INTERFACE:
            static_cast<retro_log_callback*>(data)->log = log; return true;
        case RETRO_ENVIRONMENT_GET_VARIABLE: {
            auto* v = static_cast<retro_variable*>(data);
            v->value = option(v->key); return v->value != nullptr;
        }
        case RETRO_ENVIRONMENT_GET_AUDIO_VIDEO_ENABLE:
            *static_cast<int*>(data) = RETRO_AV_ENABLE_AUDIO | (s.present ? RETRO_AV_ENABLE_VIDEO : 0);
            return true;
        case RETRO_ENVIRONMENT_GET_VARIABLE_UPDATE:
            *static_cast<bool*>(data) = s.optionsChanged;
            s.optionsChanged = false;
            return true;
        case RETRO_ENVIRONMENT_GET_CORE_OPTIONS_VERSION:
            *static_cast<unsigned*>(data) = 2; return true;
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2_INTL:
        case RETRO_ENVIRONMENT_SET_CORE_OPTIONS_V2:
        case RETRO_ENVIRONMENT_GET_INPUT_BITMASKS:
        case RETRO_ENVIRONMENT_SET_CONTROLLER_INFO:
        case RETRO_ENVIRONMENT_SET_INPUT_DESCRIPTORS:
        case RETRO_ENVIRONMENT_SET_SUPPORT_NO_GAME:
            return true;
        case RETRO_ENVIRONMENT_GET_CAN_DUPE:
            *static_cast<bool*>(data) = true; return true;
        case RETRO_ENVIRONMENT_SET_PIXEL_FORMAT: {
            auto format = *static_cast<retro_pixel_format*>(data);
            if (format != RETRO_PIXEL_FORMAT_RGB565 && format != RETRO_PIXEL_FORMAT_XRGB8888
                    && format != RETRO_PIXEL_FORMAT_0RGB1555) return false;
            video::pixel(format); return true;
        }
        case RETRO_ENVIRONMENT_GET_PREFERRED_HW_RENDER:
            *static_cast<unsigned*>(data) = RETRO_HW_CONTEXT_OPENGLES_VERSION; return true;
        case RETRO_ENVIRONMENT_SET_HW_RENDER:
            return video::hardware(static_cast<retro_hw_render_callback*>(data));
        case RETRO_ENVIRONMENT_SET_SYSTEM_AV_INFO:
            timing(*static_cast<retro_system_av_info*>(data)); return true;
        case RETRO_ENVIRONMENT_SET_GEOMETRY:
            return true;
        case RETRO_ENVIRONMENT_SHUTDOWN:
            s.quitting = true; return true;
        default: return false;
    }
}
void RETRO_CALLCONV frame(const void* data, unsigned w, unsigned h, size_t pitch) {
    if (s.present) video::refresh(data, w, h, pitch);
}
size_t RETRO_CALLCONV audio(const int16_t* src, size_t frames) {
    size_t available = (s.capacity - s.length) / 2;
    size_t n = frames < available ? frames : available;
    if (n && s.samples) {
        memcpy(s.samples+s.length, src, n*4);
        s.length += static_cast<int>(n*2);
    }
    return frames;
}
void RETRO_CALLCONV single(int16_t l,int16_t r) {
    const int16_t pair[] = {l,r};
    audio(pair,1);
}
void RETRO_CALLCONV poll() {}
int16_t RETRO_CALLCONV input(unsigned port, unsigned device, unsigned, unsigned id) {
    if (port || device != RETRO_DEVICE_JOYPAD) return 0;
    if (id == RETRO_DEVICE_ID_JOYPAD_MASK) return static_cast<int16_t>(s.buttons);
    return id < 16 ? ((s.buttons >> id) & 1) : 0;
}
uint8_t* memory(unsigned id, size_t size) {
    if (!s.loaded || retro_get_memory_size(id) != size) return nullptr;
    return static_cast<uint8_t*>(retro_get_memory_data(id));
}
}

bool boot(const char* path, const char* system, const char* save, int scale, bool nativeGpu) {
    if (s.initialized || scale < 1 || scale > maxScale || retro_api_version() != RETRO_API_VERSION) return false;
    s.system = system;
    s.save = save;
    s.path = path ? path : "";
    // A live 1x setting on a GPU must not force the next launch into software.
    s.bootScale = scale == 1 && nativeGpu ? 3 : scale;
    s.scale = scale;
    s.verifyScaleIn = 12;
    retro_set_environment(environment);
    retro_set_video_refresh(frame);
    retro_set_audio_sample(single);
    retro_set_audio_sample_batch(audio);
    retro_set_input_poll(poll);
    retro_set_input_state(input);
    retro_init();
    s.initialized = true;
    retro_set_controller_port_device(0, RETRO_DEVICE_JOYPAD);
    retro_game_info game{};
    game.path = s.path.c_str();
    if (!retro_load_game(path ? &game : nullptr)) return false;
    s.loaded = true;
    retro_system_av_info av{};
    retro_get_system_av_info(&av);
    timing(av);
    video::reset();
    return !video::failed() && ram() && card() && av.timing.sample_rate == 44100.0;
}

const char* serial() { return s.loaded ? mistfall_disc_id() : ""; }
void patches(const char* code) {
    retro_cheat_reset();
    if (code && *code) retro_cheat_set(0, true, code);
}
int run(int buttons, int16_t* samples, int capacity, bool present) {
    s.present = present;
    if (!s.loaded || s.quitting) return -1;
    s.buttons = static_cast<uint16_t>(buttons);
    s.length = 0;
    s.capacity = capacity;
    s.samples = samples;
    retro_run();
    // A settings poll can coincide with a surface transition. If the GPU
    // still reports the old scale, notify the core once more after 12 frames.
    if (s.verifyScaleIn && !--s.verifyScaleIn) {
        const auto active = videoInfo();
        if (active.gpu && active.scale != unsigned(s.scale)) s.optionsChanged = true;
    }
    s.samples = nullptr;
    s.capacity = 0;
    return video::failed() || s.quitting ? -1 : s.length;
}
uint8_t* ram() { return memory(RETRO_MEMORY_SYSTEM_RAM, 2097152); }
uint8_t* card() { return memory(RETRO_MEMORY_SAVE_RAM, 131072); }
double fps() { return s.frequency; }
MistfallVideo videoInfo() {
    MistfallVideo v{};
    if (s.loaded) mistfall_video_info(&v);
    return v;
}
// Keep the same renderer, PGXP, game, memory card and codes across live changes.
bool setAspect(unsigned mode) {
    if (!video::setAspect(mode)) return false;
    // Only 16:9 changes the core's 3D projection. Fill scales the unmodified frame.
    const bool wide = mode == 1;
    if (wide != s.wide) {
        s.wide = wide;
        s.optionsChanged = s.loaded;
    }
    return true;
}
bool setScale(unsigned n) {
    const auto active = videoInfo();
    if (n < 1 || n > maxScale || !active.gpu) return false;
    if (s.scale != static_cast<int>(n) || active.scale != n) {
        s.scale = static_cast<int>(n);
        s.verifyScaleIn = 12;
        s.optionsChanged = true;
    }
    return true;
}
bool setTexture(unsigned mode) {
    if (mode >= sizeof(textures)/sizeof(textures[0]) || (s.loaded && !videoInfo().gpu)) return false;
    if (s.texture != mode) {
        s.texture = mode;
        s.optionsChanged = s.loaded;
    }
    return true;
}
bool setEffects(unsigned pgxp, bool movies, bool hd, bool baseline) {
    if (pgxp > 3) return false;
    if (s.pgxp != pgxp || s.movies != movies || s.hd != hd || s.baseline != baseline) {
        s.pgxp = pgxp;
        s.movies = movies;
        s.hd = hd;
        s.baseline = baseline;
        s.optionsChanged = s.loaded;
    }
    return true;
}
// The Original / HD comparison must leave even a temporarily reduced adaptive scale alone.
bool setHD(bool enabled) {
    if (!s.loaded || !videoInfo().gpu) return false;
    return setEffects(s.pgxp,s.movies,enabled,s.baseline);
}
bool setFilter(bool smooth) { return setTexture(smooth ? 1 : 0); }
bool setFastBoot(bool enabled) {
    if (s.initialized) return false;
    s.fastBoot = enabled;
    return true;
}

void stop() {
    if (s.initialized) {
        if (s.loaded) {
            retro_cheat_reset();
            video::destroy();
            retro_unload_game();
        }
        retro_deinit();
    }
    s = Session{};
}
}
