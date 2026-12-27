package com.mistfall.legaia;

/** Emulate every frame. Limit presentation work to roughly the original display rate. */
final class Playback {
    private int percent=100, phase;

    static boolean validBoost(int percent) {
        return percent==150 || percent==200 || percent==300 || percent==400 ||
                percent==600 || percent==800 || percent==1000;
    }
    boolean fast() { return percent>100; }
    boolean change(int value) {
        if (percent==value || (value!=100 && !validBoost(value))) return false;
        percent=value;
        phase=percent-100;
        return true;
    }
    long interval(double fps) { return (long)(100000000000.0/(fps*percent)); }
    boolean present() {
        phase+=100;
        if (phase<percent) return false;
        phase-=percent;
        return true;
    }
}
