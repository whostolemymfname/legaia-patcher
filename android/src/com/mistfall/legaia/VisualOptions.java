package com.mistfall.legaia;

/** Immutable snapshot queued between game frames. Preview never changes the launch preset. */
final class VisualOptions {
    final int scale, texture, pgxp;
    final boolean crisp, fastBoot, nativeGpu, movies, edge, hd, preview;

    VisualOptions(int texture, boolean crisp, boolean fastBoot, boolean nativeGpu, int scale,
                  int pgxp, boolean movies, boolean edge, boolean hd, boolean preview) {
        this.scale=scale;
        this.texture=texture;
        this.pgxp=pgxp;
        this.crisp=crisp;
        this.fastBoot=fastBoot;
        this.nativeGpu=nativeGpu;
        this.movies=movies;
        this.edge=edge;
        this.hd=hd;
        this.preview=preview;
    }
}
