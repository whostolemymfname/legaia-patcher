package com.mistfall.legaia;

import java.util.Arrays;

/** Picks a contiguous idle sequence from one wide camera shot. No emulated
 * memory, bitmap or persistent per-species data is needed for playback. */
final class IdleLoop {
    static final int LIMIT=60, MIN=30, MAX_CHARS=900000;
    private static final int SIDE=128, CELL=8, GRID=SIDE/CELL;

    static final class Pose {
        final String png;
        private final int[] shape=new int[GRID*GRID];
        private final int xQ,yQ;

        Pose(String png,int[] argb) {
            this.png=png;
            // Use opaque pixels for position so flickering light cannot
            // move the portrait. Block sums retain the shading for matching.
            int sx=0,sy=0,area=0;
            for (int y=0;y<SIDE;++y) {
                int row=y/CELL*GRID;
                for (int x=0;x<SIDE;++x) {
                    int p=argb[y*SIDE+x];
                    if ((p>>>24)==0) continue;
                    shape[row+x/CELL]+=256+(((p>>16&255)+2*(p>>8&255)+(p&255))>>2);
                    sx+=x;
                    sy+=y;
                    ++area;
                }
            }
            xQ=area==0?0:(4*sx+area/2)/area;
            yQ=area==0?0:(4*sy+area/2)/area;
        }

        int distance(Pose other) {
            int sum=0;
            for (int i=0;i<shape.length;++i) sum+=Math.abs(shape[i]-other.shape[i]);
            return sum;
        }
    }

    final String[] steps;
    final boolean returnTrip;
    final int holds,adjusted,peakQ,joinQ;
    final int[] offsets;

    // Only soften a one-frame reversal. Leave steady motion, held poses and
    // deliberate changes larger than the correction range intact. Quarter
    // pixels in a 128px tile, capped at 1.5px inside the transparent margin.
    private static int correction(int prev,int now,int next) {
        int a=prev-now,b=next-now;
        if (a*b<=0) return 0;
        int amount=Math.min(Math.abs(a),Math.abs(b));
        return amount<3?0:Integer.signum(a)*Math.min(6,amount/2);
    }

    private IdleLoop(Pose[] poses,int start,int length,boolean back) {
        returnTrip=back;
        int n=back?2*length-2:length;
        steps=new String[n];
        offsets=new int[n*2];
        Pose[] cycle=new Pose[n];
        for (int i=0;i<n;++i) {
            cycle[i]=poses[start+(i<length?i:n-i)];
            steps[i]=cycle[i].png;
        }
        int same=0,moved=0,peak=0,join=0;
        for (int i=0;i<n;++i) {
            Pose before=cycle[(i+n-1)%n],now=cycle[i],after=cycle[(i+1)%n];
            if (now.png.equals(after.png)) ++same;
            int shift=(int)Math.round(Math.hypot(now.xQ-before.xQ,now.yQ-before.yQ));
            if (i==0) join=shift;
            peak=Math.max(peak,shift);
            offsets[2*i]=correction(before.xQ,now.xQ,after.xQ);
            offsets[2*i+1]=correction(before.yQ,now.yQ,after.yQ);
            if (offsets[2*i]!=0 || offsets[2*i+1]!=0) ++moved;
        }
        holds=same;
        adjusted=moved;
        peakQ=peak;
        joinQ=join;
    }

    // Score the whole candidate. A large change immediately undone by the
    // next frame travels far but ends near its starting point. Also penalize
    // isolated jumps. Typical step size is fixed for the entire burst so
    // shaking inside a candidate cannot make its own seam look better.
    private static double roughness(int[][] d,int a,int b,boolean back,double typical) {
        long path=0,net=0;
        int peak=0;
        for (int i=a;i<b;++i) {
            int prev=i>a?i-1:back?a:b-1;
            int next=i+1<b?i+1:back?b-1:a;
            int step=d[i][next];
            peak=Math.max(peak,step);
            path+=d[prev][i]+step;
            net+=d[prev][next];
        }
        if (path==0) return Double.POSITIVE_INFINITY;
        return 1.0-(double)net/path+0.05*Math.max(0,peak/typical-2);
    }

    static IdleLoop choose(Pose[] poses,int count) {
        if (count<MIN/2+1) return null;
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
        // Match both sides of the cut. Give a slight preference to longer
        // real sequences and require a full second of playback in both modes.
        for (int n=count-3;n>=MIN;--n) {
            for (int a=1,b=a+n;b+1<count;++a,++b) {
                if (bytes[b]-bytes[a]>MAX_CHARS || d[a][b-1]>typical*2) continue;
                double error=(d[a-1][b-1]+2*d[a][b]+d[a+1][b+1])/(4*typical);
                if (error>0.8) continue;
                double score=error+roughness(d,a,b,false,typical)+0.2*(LIMIT-n)/LIMIT;
                if (score<best) {
                    best=score;
                    start=a;
                    length=n;
                }
            }
        }
        if (length!=0) return new IdleLoop(poses,start,length,false);

        // A moving camera may never return to the same view. Turn around
        // near slow poses without doubling the endpoints or exceeding budget.
        for (int n=Math.min(count,LIMIT/2+1);n>=MIN/2+1;--n) {
            for (int a=count-n,b=count-1;a>=0;--a,--b) {
                if (bytes[b+1]-bytes[a]+bytes[b]-bytes[a+1]>MAX_CHARS) continue;
                double edge=(d[a+1][a]+d[b][b-1])/(2*typical);
                double score=edge+roughness(d,a,b+1,true,typical)+0.2*(LIMIT-2*n+2)/LIMIT;
                if (score<best) {
                    best=score;
                    start=a;
                    length=n;
                }
            }
        }
        return length==0?null:new IdleLoop(poses,start,length,true);
    }
}
