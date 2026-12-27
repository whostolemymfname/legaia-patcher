package com.mistfall.legaia;

import java.util.Arrays;

/** Normal-speed emulation timings. Only the report export allocates or sorts samples. */
final class FrameTiming {
    private final long[] intervals=new long[300], work=new long[300];
    private int count, next;
    private boolean pending;
    private long period, previousStart, previousWork;

    // A pause or speed change breaks the interval but preserves the last useful window.
    void breakSequence() { pending=false; }

    void reset() {
        breakSequence();
        count=next=0;
    }

    void record(long start,long done,long target) {
        if (period!=target) {
            reset();
            period=target;
        }
        // Pair the previous frame's work with its whole start-to-start interval.
        if (pending) {
            intervals[next]=start-previousStart;
            work[next]=previousWork;
            next=(next+1)%intervals.length;
            if (count<intervals.length) ++count;
        }
        pending=true;
        previousStart=start;
        previousWork=done-start;
    }

    private static long us(long ns) { return (ns+500)/1000; }

    private String summary(String name,long[] values) {
        long[] sorted=Arrays.copyOf(values,count);
        Arrays.sort(sorted);
        return ",\""+name+"P50Us\":"+us(sorted[(count-1)/2])+
                ",\""+name+"P95Us\":"+us(sorted[(count*95-1)/100])+
                ",\""+name+"MaxUs\":"+us(sorted[count-1]);
    }

    String report() {
        if (count==0) return "{\"samples\":0}";
        int slow=0;
        for (int i=0;i<count;i++) if (intervals[i]>period+period/2) ++slow;
        return "{\"samples\":"+count+",\"targetUs\":"+us(period)+
                summary("interval",intervals)+summary("work",work)+",\"slowFrames\":"+slow+"}";
    }
}
