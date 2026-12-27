#pragma once

// Shared with the pinned SwanStation translation unit. No pointers enter Java.
typedef struct MistfallVideo {
    unsigned gpu, scale, rgb24, pgxp, downsample, smooth;
    unsigned baseWidth, baseHeight, width, height;
    unsigned wide, chroma, precise, hd;
} MistfallVideo;

#ifdef __cplusplus
extern "C" void mistfall_video_info(MistfallVideo* out);
#endif
