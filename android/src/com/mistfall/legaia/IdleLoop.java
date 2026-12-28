package com.mistfall.legaia;

import java.util.Arrays;

/** Picks a contiguous, forward-only idle sequence from one wide camera shot. */
final class IdleLoop {
    static final int CAPTURE=120, MIN=30, MAX=90, MAX_CHARS=900000;
    private static final int SIDE=128, CELL=8, GRID=SIDE/CELL;

    static final class Pose {
        final String png;
        private final int[] shape=new int[GRID*GRID];
        private final int mass;
        final int spanQ8; // Longest side in 1/256 game pixels before fitting the PNG.
        final boolean pgxp,subpixel;

        Pose(String png,int[] argb,int spanQ8,boolean pgxp,boolean subpixel) {
            this.png=png;
            this.spanQ8=spanQ8;
            this.pgxp=pgxp;
            this.subpixel=pgxp && subpixel;
            int total=0;
            for (int y=0;y<SIDE;++y) {
                int row=y/CELL*GRID;
                for (int x=0;x<SIDE;++x) {
                    int p=argb[y*SIDE+x];
                    if ((p>>>24)==0) continue;
                    int value=256+(((p>>16&255)+2*(p>>8&255)+(p&255))>>2);
                    shape[row+x/CELL]+=value;
                    total+=value;
                }
            }
            mass=total;
        }

        // Compare both the normalized image and the projected size the
        // player will see once the common scale is applied. Units are 1/10000.
        int distance(Pose other) {
            int sum=0;
            for (int i=0;i<shape.length;++i) sum+=Math.abs(shape[i]-other.shape[i]);
            return (int)(10000L*sum/Math.max(1,mass+other.mass))+
                    10000*Math.abs(spanQ8-other.spanQ8)/Math.max(spanQ8,other.spanQ8);
        }
    }

    final String[] steps;
    final int holds,pgxpSteps,subpixelSteps;
    final double[] spans;

    private IdleLoop(Pose[] poses,int start,int n) {
        steps=new String[n];
        spans=new double[n];
        int enabled=0,precise=0;
        for (int i=0;i<n;++i) {
            Pose pose=poses[start+i];
            steps[i]=pose.png;
            spans[i]=pose.spanQ8/256.0;
            if (pose.pgxp) ++enabled;
            if (pose.subpixel) ++precise;
        }
        pgxpSteps=enabled;
        subpixelSteps=precise;
        int same=0;
        for (int i=0;i<n;++i) {
            int next=(i+1)%n;
            if (steps[i].equals(steps[next]) && spans[i]==spans[next]) ++same;
        }
        holds=same;
    }

    // A change immediately undone by the next frame travels far but ends
    // near its starting point. Check the whole clip and the cut in particular.
    private static double roughness(int[][] d,int a,int b,double typical) {
        int path=0,net=0,peak=0,turn=0;
        for (int i=a;i<b;++i) {
            int prev=i>a?i-1:b-1;
            int next=i+1<b?i+1:a;
            int step=d[i][next],travel=d[prev][i]+step;
            peak=Math.max(peak,step);
            path+=travel;
            net+=d[prev][next];
            if (i==a || i==b-1) turn+=travel-d[prev][next];
        }
        if (path==0) return Double.POSITIVE_INFINITY;
        return 1.0-(double)net/path+0.05*Math.max(0,peak/typical-2)+0.15*turn/typical;
    }

    static IdleLoop choose(Pose[] poses,int count) {
        if (count<MIN) return null;
        int[] adjacent=new int[count-1],bytes=new int[count+1];
        int[][] d=new int[count][count];
        int moving=0;
        for (int i=0;i<count;++i) {
            bytes[i+1]=bytes[i]+poses[i].png.length();
            for (int j=0;j<i;++j)
                if (poses[i]!=poses[j]) d[j][i]=d[i][j]=poses[i].distance(poses[j]);
            if (i>0 && d[i-1][i]>0) adjacent[moving++]=d[i-1][i];
        }
        if (moving==0) return null;
        Arrays.sort(adjacent,0,moving);
        double typical=adjacent[moving/2];
        int start=0,length=0;
        double best=Double.POSITIVE_INFINITY;
        // Accept some camera drift, but don't cut across a hard change of
        // pose or magnification. A one-way pan can leave only the still.
        for (int n=Math.min(count,MAX);n>=MIN;--n) {
            for (int a=0,b=n;b<=count;++a,++b) {
                int jump=d[b-1][a];
                if (bytes[b]-bytes[a]>MAX_CHARS || jump>Math.min(3000,3*typical+150)) continue;
                int first=poses[a].spanQ8,last=poses[b-1].spanQ8;
                if (Math.abs(first-last)*10>Math.max(first,last)) continue;
                // Match the motion on both sides, since a single silhouette
                // can occur on opposite strokes. At a capture boundary use
                // a neutral one-step cost for each missing observation.
                double before=a>0?d[a-1][b-1]:typical;
                double at=b<count?d[a][b]:typical;
                double after=b+1<count?d[a+1][b+1]:typical;
                double error=(before+2*at+after)/(4*typical);
                double score=error+roughness(d,a,b,typical)+0.2*Math.max(0,jump/typical-1)+
                        0.3*(MAX-n)/MAX;
                if (score<best) {
                    best=score;
                    start=a;
                    length=n;
                }
            }
        }
        return length==0?null:new IdleLoop(poses,start,length);
    }
}
