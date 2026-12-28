package com.mistfall.legaia;

/** Picks a contiguous idle sequence from one wide camera shot. No emulated
 * memory, bitmap or persistent per-species data is needed for playback. */
final class IdleLoop {
    static final int LIMIT=60, MIN=12, MAX_CHARS=900000;
    private static final int SIDE=128, CELL=8, GRID=SIDE/CELL;

    static final class Pose {
        final String png;
        private final int[] shape=new int[GRID*GRID];

        Pose(String png,int[] argb) {
            this.png=png;
            // Block sums downweight single-pixel PS1 texture shimmer. Give
            // dark enemies an opaque silhouette even when nearly black.
            for (int y=0;y<SIDE;++y) {
                int row=y/CELL*GRID;
                for (int x=0;x<SIDE;++x) {
                    int p=argb[y*SIDE+x];
                    if ((p>>>24)!=0)
                        shape[row+x/CELL]+=256+(((p>>16&255)+2*(p>>8&255)+(p&255))>>2);
                }
            }
        }

        int distance(Pose other) {
            int sum=0;
            for (int i=0;i<shape.length;++i) sum+=Math.abs(shape[i]-other.shape[i]);
            return sum;
        }
    }

    final String[] steps;
    final boolean returnTrip;
    final int holds;

    private IdleLoop(Pose[] poses,int start,int length,boolean back) {
        returnTrip=back;
        steps=new String[back?2*length-2:length];
        for (int i=0;i<steps.length;++i)
            steps[i]=poses[start+(i<length?i:steps.length-i)].png;
        int same=0;
        for (int i=0;i<steps.length;++i)
            if (steps[i].equals(steps[(i+1)%steps.length])) ++same;
        holds=same;
    }

    static IdleLoop choose(Pose[] poses,int count) {
        if (count<MIN) return null;
        // Compare the motion into and out of both candidate cuts. A single
        // similar silhouette could be moving in the opposite direction.
        int[] travel=new int[count], bytes=new int[count+1];
        int[][] difference=new int[count][count];
        for (int i=0;i<count;++i) {
            bytes[i+1]=bytes[i]+poses[i].png.length();
            for (int j=0;j<i;++j)
                if (poses[i]!=poses[j]) difference[j][i]=poses[i].distance(poses[j]);
            if (i>0) travel[i]=travel[i-1]+difference[i-1][i];
        }
        int start=0, length=0;
        double best=Double.POSITIVE_INFINITY;
        for (int n=MIN;n+3<=count;++n) {
            for (int a=1,b=a+n;b+1<count;++a,++b) {
                // Play [a,b). Frame b is the expected continuation at the seam.
                double stride=(travel[b]-travel[a])/(double)n;
                if (travel[b-1]==travel[a] || bytes[b]-bytes[a]>MAX_CHARS) continue;
                int gap=difference[a][b-1];
                if (gap>stride*2) continue;
                double error=(difference[a-1][b-1]+2*difference[a][b]+difference[a+1][b+1])/(4*stride);
                if (error<=0.8 && error<best) {
                    best=error;
                    start=a;
                    length=n;
                }
            }
        }
        if (length!=0) return new IdleLoop(poses,start,length,false);

        // A moving camera may never return to the same view. Turn around
        // near slow poses instead of jumping back across the entire sweep.
        // Count repeated images against the same transport budget.
        for (int n=Math.min(count,LIMIT/2+1);n>=MIN/2+1;--n) {
            for (int a=count-n,b=count-1;a>=0;--a,--b) {
                int cost=bytes[b+1]-bytes[a]+bytes[b]-bytes[a+1];
                int dist=travel[b]-travel[a];
                if (cost>MAX_CHARS || dist==0) continue;
                double edge=(travel[a+1]-travel[a]+travel[b]-travel[b-1])/(double)dist;
                if (edge<best) {
                    best=edge;
                    start=a;
                    length=n;
                }
            }
        }
        return length==0?null:new IdleLoop(poses,start,length,true);
    }
}
