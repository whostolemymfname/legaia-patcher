package com.mistfall.legaia;

public final class FrameTimingTest {
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }

    public static void main(String[] args) {
        FrameTiming timing=new FrameTiming();
        String empty="{\"samples\":0}";
        long now=0, period=16000000;
        check(timing.report().equals(empty));
        // 18 regular frames, one at exactly 150%, one just over.
        for (int i=1;i<=20;i++) {
            timing.record(now,now+i*1000000,period);
            now+=i==20 ? 24001000 : i==19 ? 24000000 : period;
        }
        timing.record(now,now+1000000,period);
        String before=timing.report();
        check(before.equals("{\"samples\":20,\"targetUs\":16000,\"intervalP50Us\":16000,"+
                "\"intervalP95Us\":24000,\"intervalMaxUs\":24001,\"workP50Us\":10000,"+
                "\"workP95Us\":19000,\"workMaxUs\":20000,\"slowFrames\":1}"));
        timing.breakSequence();
        now+=60000000000L;
        timing.record(now,now+2000000,period);
        check(timing.report().equals(before));
        for (int i=0;i<300;i++) {
            now+=period;
            timing.record(now,now+2000000,period);
        }
        String recent=timing.report();
        check(recent.contains("\"samples\":300") && recent.contains("\"slowFrames\":0"));
        check(recent.contains("\"intervalMaxUs\":16000") && recent.contains("\"workMaxUs\":2000"));
        // A new target must never mix the previous frame's samples into the new window.
        period=16666666;
        timing.record(now,now+1111,period);
        check(timing.report().equals(empty));
        now+=period;
        timing.record(now,now+2222,period);
        check(timing.report().contains("\"targetUs\":16667") && timing.report().contains("\"workP95Us\":1"));
        timing.reset();
        check(timing.report().equals(empty));
        System.out.println("PASS frame interval and work percentiles, slow threshold, rolling window and timing gaps");
    }
}
