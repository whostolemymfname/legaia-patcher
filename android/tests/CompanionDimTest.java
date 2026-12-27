package com.mistfall.legaia;

public final class CompanionDimTest {
    private static final class Panel extends CompanionDim {
        boolean dark;
        int schedules;
        long remaining;
        @Override void schedule(long delay) {
            check(remaining==0 && delay==60000);
            remaining=delay;
            ++schedules;
        }
        @Override void cancel() { remaining=0; }
        @Override void shade(boolean dim) { dark=dim; }
        void advance(long ms) {
            if (remaining==0) return;
            remaining=Math.max(0,remaining-ms);
            if (remaining==0) run();
        }
    }
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        Panel p=new Panel();
        p.touch(false);
        check(p.schedules==0);
        p.active(true);
        p.advance(59999);
        p.active(true); // Repeated preference sync must not postpone the timeout.
        check(!p.dark && p.schedules==1);
        p.advance(1);
        check(p.dark);
        p.touch(true);
        check(!p.dark);
        p.advance(90000); // Holding a touch keeps the panel awake.
        check(!p.dark && p.remaining==0);
        p.touch(false);
        p.advance(50000);
        p.touch(true);
        p.touch(false);
        p.advance(10000);
        check(!p.dark);
        p.advance(50000);
        check(p.dark);
        p.active(false);
        check(!p.dark && p.remaining==0);
        p.active(true);
        p.advance(2000);
        p.active(false);
        p.run();
        check(!p.dark && p.remaining==0);
        System.out.println("PASS companion idle timeout, touch, restart and cancellation");
    }
}
