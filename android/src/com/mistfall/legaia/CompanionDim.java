package com.mistfall.legaia;

/** One idle timeout on the UI thread. Controller input belongs to the game. */
abstract class CompanionDim implements Runnable {
    private boolean active, dimmed;

    abstract void schedule(long delayMs);
    abstract void cancel();
    abstract void shade(boolean dim);

    final void active(boolean next) {
        if (active==next) return;
        active=next;
        restart();
    }

    final void touch(boolean down) {
        if (!active) return;
        if (down) wake();
        else restart();
    }

    private void wake() {
        cancel();
        if (dimmed) {
            dimmed=false;
            shade(false);
        }
    }

    private void restart() {
        wake();
        if (active) schedule(60000);
    }

    @Override public final void run() {
        if (!active || dimmed) return;
        dimmed=true;
        shade(true);
    }
}
