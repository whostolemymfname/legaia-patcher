package com.mistfall.legaia;

public final class PlaybackTest {
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        Playback p=new Playback();
        check(!p.fast() && !p.change(0) && !p.change(101) && !p.change(500));
        for (int target:new int[]{100,150,200,300,400,100}) {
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
        System.out.println("PASS normal, 1.5x, 2x, 3x and 4x pacing, frame presentation, normal recovery");
    }
}
