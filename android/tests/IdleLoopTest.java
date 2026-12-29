package com.mistfall.legaia;

import java.util.Arrays;

public final class IdleLoopTest {
    private static void check(boolean ok,String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    private static IdleLoop.Pose pose(String name,int x,int span,int i) {
        int[] tile=new int[128*128];
        for (int y=26;y<102;++y) Arrays.fill(tile,y*128+x,y*128+x+24,0xff000000);
        return new IdleLoop.Pose(name,tile,span,i%3!=0,i%3==1);
    }

    private static void ordered(IdleLoop loop,IdleLoop.Pose[] poses) {
        check(loop!=null && loop.steps.length>=30 && loop.steps.length<=90,"length");
        int start=0,bytes=0,pgxp=0,precise=0;
        while (!loop.steps[0].equals(poses[start].png)) ++start;
        for (int i=0;i<loop.steps.length;++i) {
            IdleLoop.Pose p=poses[start+i];
            check(loop.steps[i].equals(p.png) && loop.spans[i]==p.spanQ8/256.0,"changed frame");
            bytes+=p.png.length();
            if (p.pgxp) ++pgxp;
            if (p.subpixel) ++precise;
        }
        check(bytes<=900000 && pgxp==loop.pgxpSteps && precise==loop.subpixelSteps,"payload");
    }

    private static void drift() {
        IdleLoop.Decision d=new IdleLoop.Decision();
        check(d.json().equals("{\"result\":\"waiting\",\"candidates\":0,\"bytes\":0,"+
                "\"jump\":0,\"scale\":0,\"still\":0}"),d.json());
        IdleLoop.Pose[] p=new IdleLoop.Pose[120];
        // Four seconds of distinct captures. Slow magnification changes the
        // apparent size enough to miss every adaptive jump gate in 14.6.
        for (int i=0;i<p.length;++i) {
            int x=38+Math.min(i%32,32-i%32)/4;
            p[i]=pose("drift"+i,x,80*256+64*i,i);
        }
        IdleLoop loop=IdleLoop.choose(p,p.length,d);
        check(d.result.equals("relaxed") && d.candidates==3721 && d.jump==3721 &&
                d.bytes+d.scale+d.still==0,d.json());
        ordered(loop,p);
        check(loop.steps.length<=34 && loop.spans[loop.steps.length-1]-loop.spans[0]<9,
                "preferred long drift to a closer seam");

        // A later strict cycle takes priority over any earlier near-match.
        for (int i=80;i<p.length;++i) {
            int x=38+Math.min(i%32,32-i%32)/4;
            p[i]=pose("cycle"+i,x,100*256,i);
        }
        loop=IdleLoop.choose(p,p.length,d);
        ordered(loop,p);
        check(d.result.equals("strict") && d.candidates==3721 && d.jump>0 &&
                d.jump+d.scale+d.still<d.candidates,d.json());
        check(IdleLoop.choose(p,29,d)==null && d.result.equals("short") &&
                d.candidates+d.bytes+d.jump+d.scale+d.still==0,d.json());
    }

    private static void limits() {
        IdleLoop.Decision d=new IdleLoop.Decision();
        IdleLoop.Pose[] p=new IdleLoop.Pose[31];
        // Matching silhouettes, 13% projected scale difference. Each scale
        // rejection counts only once, even when the fallback uses the clip.
        String pad=new String(new char[29999]).replace('\0','a');
        for (int i=0;i<30;++i)
            p[i+1]=pose((char)('A'+i)+pad,20+2*Math.min(i,29-i),70*256+i*96,i);
        p[0]=pose("xx"+pad,88,70*256,0);
        IdleLoop loop=IdleLoop.choose(p,31,d);
        ordered(loop,p);
        check(d.result.equals("relaxed") && d.candidates==3 && d.bytes==2 &&
                d.scale==1 && d.jump+d.still==0,d.json());
        check(IdleLoop.choose(p,30,d)==null && d.result.equals("budget") &&
                d.bytes==1 && d.candidates==1 && d.jump+d.scale+d.still==0,d.json());

        Arrays.fill(p,pose("still",5,80*256,0));
        check(IdleLoop.choose(p,31,d)==null && d.result.equals("static") &&
                d.still==3 && d.candidates==3,d.json());
        p[30]=pose("pan",95,80*256,30);
        check(IdleLoop.choose(p,31,d)==null && d.result.equals("unsafe") &&
                d.jump==2 && d.still==1 && d.candidates==3,d.json());

        // Endpoints match, but a hard cut or zoom inside is still unsafe.
        for (int i=0;i<30;++i) p[i]=pose("s"+i,5+i%3,80*256,i);
        p[15]=p[30];
        check(IdleLoop.choose(p,30,d)==null && d.result.equals("unsafe") && d.jump==1,d.json());
        p[15]=pose("zoom",5,110*256,15);
        check(IdleLoop.choose(p,30,d)==null && d.result.equals("unsafe") && d.scale==1,d.json());
    }

    public static void main(String[] args) {
        drift();
        limits();
        System.out.println("PASS forward-only strict and relaxed seams, exclusive rejections, " +
                "camera drift, cut, zoom, static and packet limits.");
    }
}
