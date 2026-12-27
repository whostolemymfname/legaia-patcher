package com.mistfall.legaia;

/** Optional normal-speed governor. A step is committed only after the core accepts it. */
final class AdaptiveScale {
    private int ceiling, floor, current, warmup, slow, stable, retry;

    void configure(int scale,boolean enabled) {
        ceiling=current=scale;
        floor=enabled && scale>=3 ? Math.max(2,scale-2) : scale;
        retry=0;
        restart();
    }

    int current() { return current; }

    void restart() {
        warmup=2;
        slow=stable=0;
    }

    // Called once per full second of normal play. A lone load or shader compile
    // should not lower resolution. Back off further after a failed step up.
    int observe(int speed) {
        if (floor==ceiling) return current;
        if (warmup>0) { --warmup; return current; }
        if (retry>0) --retry;
        slow=speed<95 ? slow+1 : 0;
        stable=speed>=99 ? stable+1 : 0;
        if (slow>=3 && current>floor) return current-1;
        if (stable>=15 && retry==0 && current<ceiling) return current+1;
        return current;
    }

    void applied(int next) {
        if (next>current) retry=60;
        current=next;
        restart();
    }
}
