package com.mistfall.legaia;

/** Emulate every frame. Limit presentation work to roughly the original display rate. */
final class Playback {
    private int percent=100, phase;
    private long deadline;
    void reset() { deadline=0; }

    // Preserve small scheduling errors. A shader rebuild or surface stall must not
    // trigger a burst of back-to-back frames to pay off a stale deadline.
    long delay(long start,long now,double fps) {
        long period=interval(fps);
        if (deadline==0 || start-deadline>=period) deadline=start;
        deadline+=period;
        if (now-deadline>=period) deadline=now;
        return Math.max(0L,deadline-now);
    }

    static boolean validBoost(int percent) {
        return percent==150 || percent==200 || percent==300 || percent==400 ||
                percent==600 || percent==800 || percent==1000;
    }
    boolean fast() { return percent>100; }
    boolean change(int value) {
        if (percent==value || (value!=100 && !validBoost(value))) return false;
        reset();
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
