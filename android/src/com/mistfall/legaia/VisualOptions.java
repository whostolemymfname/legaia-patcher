package com.mistfall.legaia;

/** Immutable snapshot queued between game frames. Preview never changes the launch preset. */
final class VisualOptions {
    final int scale, texture, pgxp, output;
    final boolean fastBoot, nativeGpu, movies, adaptive, hd, preview, automatic;

    VisualOptions(int texture, int output, boolean fastBoot, boolean nativeGpu, int scale,
                  int pgxp, boolean movies, boolean adaptive, boolean hd, boolean preview, boolean automatic) {
        this.scale=scale;
        this.texture=texture;
        this.pgxp=pgxp;
        this.output=output;
        this.fastBoot=fastBoot;
        this.nativeGpu=nativeGpu;
        this.movies=movies;
        this.adaptive=adaptive;
        this.hd=hd;
        this.preview=preview;
        this.automatic=hd && automatic && !preview;
    }
}
