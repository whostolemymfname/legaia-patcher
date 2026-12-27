package com.mistfall.legaia;

public final class PlaybackTest {
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        Playback p=new Playback();
        check(!p.fast() && !p.change(0) && !p.change(101) && !p.change(500));
        for (int target:new int[]{100,150,200,300,400,600,800,1000,200,1000,100}) {
            p.change(target);
            check(p.fast()==(target>100));
            int frames=target*3/5, shown=0;
            for (int i=0;i<frames;i++) {
                boolean draw=p.present();
                if (i==0) check(draw);
                if (draw) shown++;
            }
            check(shown==60 && Math.abs(frames*p.interval(60)-1000000000L)<frames);
        }
        check(p.change(1000) && !p.change(900) && !p.change(1100) && !p.change(-100));
        check(p.present() && !p.present() && p.change(200) && p.present());
        check(p.change(100) && p.present() && p.present());
        System.out.println("PASS normal through 10x pacing, live changes, presentation and recovery");
    }
}
