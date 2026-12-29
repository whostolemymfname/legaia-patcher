package com.mistfall.legaia;

import java.util.Arrays;

/** Picks a contiguous, forward-only idle sequence from one wide camera shot. */
final class IdleLoop {
    static final int CAPTURE=120, MIN=30, MAX=90, MAX_CHARS=900000;
    private static final int SIDE=128, CELL=8, GRID=SIDE/CELL;
    // Even the fallback must not splice unrelated silhouettes or large zooms.
    private static final int MAX_JUMP=5000, MAX_SCALE=2000; // in ten-thousandths

    /** Counts first failures of the strict gates, including any relaxed winner. */
    static final class Decision {
        int candidates,bytes,jump,scale,still;
        String result="waiting";

        void clear() {
            candidates=bytes=jump=scale=still=0;
            result="waiting";
        }

        String json() {
            return "{\"result\":\""+result+"\",\"candidates\":"+candidates+
                    ",\"bytes\":"+bytes+",\"jump\":"+jump+",\"scale\":"+scale+
                    ",\"still\":"+still+"}";
        }
    }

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
            return (int)(10000L*sum/Math.max(1,mass+other.mass))+(int)scaleGap(other);
        }

        private double scaleGap(Pose other) {
            return 10000.0*Math.abs(spanQ8-other.spanQ8)/Math.max(spanQ8,other.spanQ8);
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
        return choose(poses,count,new Decision());
    }

    static IdleLoop choose(Pose[] poses,int count,Decision decision) {
        decision.clear();
        count=Math.min(count,CAPTURE);
        if (count<MIN) {
            decision.result="short";
            return null;
        }
        int[] adjacent=new int[count-1],bytes=new int[count+1];
        int[] cuts=new int[count],zooms=new int[count],changes=new int[count];
        int[][] d=new int[count][count];
        int moving=0;
        for (int i=0;i<count;++i) {
            bytes[i+1]=bytes[i]+poses[i].png.length();
            for (int j=0;j<i;++j)
                if (poses[i]!=poses[j]) d[j][i]=d[i][j]=poses[i].distance(poses[j]);
            if (i==0) continue;
            int step=d[i-1][i];
            if (step>0) adjacent[moving++]=step;
            // Prefix counts let us check every interior edge as well as the wrap.
            cuts[i]=cuts[i-1]+(step>MAX_JUMP?1:0);
            zooms[i]=zooms[i-1]+(poses[i-1].scaleGap(poses[i])>MAX_SCALE?1:0);
            changes[i]=changes[i-1]+(step>0 && !poses[i-1].png.equals(poses[i].png)?1:0);
        }
        Arrays.sort(adjacent,0,moving);
        double typical=moving==0?1:adjacent[moving/2];
        double strictJump=Math.min(3000,3*typical+150);
        int start=0,length=0;
        boolean strict=false;
        double best=Double.POSITIVE_INFINITY;
        // Count only the first strict gate that rejected each window. A
        // near miss may still win if there is no strict match in the burst.
        for (int n=Math.min(count,MAX);n>=MIN;--n) {
            for (int a=0,b=n;b<=count;++a,++b) {
                ++decision.candidates;
                if (bytes[b]-bytes[a]>MAX_CHARS) {
                    ++decision.bytes;
                    continue;
                }
                int jump=d[b-1][a];
                double scale=poses[a].scaleGap(poses[b-1]);
                boolean cut=cuts[b-1]!=cuts[a] || jump>MAX_JUMP;
                boolean zoom=zooms[b-1]!=zooms[a] || scale>MAX_SCALE;
                boolean still=changes[b-1]==changes[a];
                boolean missedJump=cut || jump>strictJump;
                boolean missedScale=zoom || scale>1000;
                boolean relaxed=missedJump || missedScale;
                if (missedJump) ++decision.jump;
                else if (missedScale) ++decision.scale;
                else if (still) ++decision.still;
                if (cut || zoom || still || (strict && relaxed)) continue;
                // Match the motion on both sides, since a single silhouette
                // can occur on opposite strokes. At a capture boundary use
                // a neutral one-step cost for each missing observation.
                double before=a>0?d[a-1][b-1]:typical;
                double at=b<count?d[a][b]:typical;
                double after=b+1<count?d[a+1][b+1]:typical;
                double error=(before+2*at+after)/(4*typical);
                double score=error+roughness(d,a,b,typical)+0.2*Math.max(0,jump/typical-1)+
                        0.3*(MAX-n)/MAX;
                // Penalize a visible cut more than a short clip. Give zoom
                // extra weight because playback preserves projected scale.
                if (relaxed) score+=(jump+scale)/typical;
                if ((!strict && !relaxed) || score<best) {
                    strict=!relaxed;
                    best=score;
                    start=a;
                    length=n;
                }
            }
        }
        if (length==0) {
            decision.result=decision.bytes==decision.candidates?"budget":
                    decision.bytes+decision.still==decision.candidates?"static":"unsafe";
            return null;
        }
        decision.result=strict?"strict":"relaxed";
        return new IdleLoop(poses,start,length);
    }
}
