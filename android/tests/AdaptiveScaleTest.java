package com.mistfall.legaia;

public final class AdaptiveScaleTest {
    private static void check(boolean value) { if (!value) throw new AssertionError(); }
    private static void hold(AdaptiveScale scale,int speed,int seconds) {
        for (int i=0;i<seconds;++i) check(scale.observe(speed)==scale.current());
    }
    public static void main(String[] args) {
        AdaptiveScale a=new AdaptiveScale();
        a.configure(5,false);
        hold(a,50,100);
        a.configure(5,true);
        hold(a,80,4);
        hold(a,96,1);
        hold(a,80,2);
        a.restart();
        hold(a,90,4);
        check(a.observe(90)==4 && a.current()==5);
        a.applied(4);
        hold(a,94,4);
        check(a.observe(94)==3);
        a.applied(3);
        hold(a,60,20);
        hold(a,100,14);
        check(a.observe(100)==4);
        a.applied(4);
        hold(a,80,4);
        check(a.observe(80)==3);
        a.applied(3);
        hold(a,99,58);
        check(a.observe(99)==4);
        a.configure(3,true);
        hold(a,60,4);
        check(a.observe(60)==2);
        a.applied(2);
        hold(a,60,100);
        for (int i=1;i<=2;++i) {
            a.configure(i,true);
            hold(a,40,60);
        }
        a.configure(6,true);
        hold(a,100,90);
        System.out.println("PASS adaptive scale, hold times, reset, floor, ceiling and recovery");
    }
}
