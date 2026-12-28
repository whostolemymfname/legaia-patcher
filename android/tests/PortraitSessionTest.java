package com.mistfall.legaia;

public final class PortraitSessionTest implements PortraitSession.Renderer {
    int watched, available, calls;
    String image;
    public void watch(int slots) { watched=slots; }
    public String capture(int slot) {
        calls++;
        int bit=1<<slot;
        if ((available&bit)==0) return null;
        check((watched&bit)!=0);
        watched&=~bit;
        return image==null?"png"+slot:image;
    }
    private static void check(boolean b) { if (!b) throw new AssertionError(); }

    private final PortraitSession poses=new PortraitSession(this);
    private final int[] single={0,0,93,0,0,0,0,0};
    private long frame;

    private String poll(boolean visible,boolean pause,boolean wide) {
        return poses.update(single,visible,pause,wide,frame,Math.round(frame*1000.0/60));
    }
    private void start() {
        frame=0;
        ++single[2];
        check("{}".equals(poll(true,false,true)) && watched==4);
        available=4;
        image="still";
        frame=15;
        check("{\"2\":\"still\"}".equals(poll(true,false,true)) && watched==4);
        check(poses.owner()==single[2]);
    }
    private void sample(String value) {
        image=value;
        available=value==null?0:4;
        for (int i=0;i<4;++i) check(!poses.due(++frame));
        check(poses.due(++frame));
        poses.sample(frame,Math.round(frame*1000.0/60),true);
    }
    private void loops() {
        start();
        // 90 emulated frames at 60 Hz, 18 motion samples, six UI polls.
        // Extra report marks, even on the same frame, never take more poses.
        int spent=calls;
        StringBuilder packet=new StringBuilder("{\"2\":[");
        for(int i=0;i<18;++i) {
            check(poll(true,false,true)==null);
            check(calls==spent+i);
            sample("p"+i);
            if(i>0) packet.append(',');
            packet.append("\"p").append(i).append('"');
            if(i%3==2 && i<17) check(poll(true,false,true)==null);
        }
        check(calls-spent==18 && watched==0 && poses.owner()==0);
        check(packet.append("]}").toString().equals(poll(true,false,true)));
        check(poses.diagnostics().equals("{\"attempts\":18,\"empty\":0,\"repeats\":0,\"best\":18,\"target\":18,\"stride\":5,\"spanMs\":1500}"));
        for(int i=0;i<120;i++) {
            check(!poses.due(++frame));
            check(poll(true,false,true)==null);
        }
        check(calls-spent==18);

        // Pause, concealment and a close-up between status ticks end the
        // current burst. Never combine poses from different turns.
        start();
        sample("opening");
        check(poll(true,true,true)==null && watched==0);
        check(poll(true,false,true)==null && watched==4);
        sample("hidden");
        check(poll(false,false,true)==null && watched==0);
        check(poll(true,false,true)==null && watched==4);
        sample("attack");
        spent=calls;
        poses.sample(frame+5,600,false);
        check(watched==0 && spent==calls);
        check(poll(true,false,false)==null);
        check(poll(true,false,true)==null && watched==4);
        for(int i=0;i<6;i++)sample("new"+i);
        check("{\"2\":[\"new0\",\"new1\",\"new2\",\"new3\",\"new4\",\"new5\"]}".equals(poll(true,false,false)));
        check(watched==0);

        // Unchanging models, missed frames and errors cannot keep capturing.
        start();
        spent=calls;
        for(int i=0;i<30;i++)sample(i%2==0?"same":null);
        check(calls-spent==30 && watched==0 && poll(true,false,true)==null);
        check(poses.diagnostics().contains("\"empty\":15,\"repeats\":14,\"best\":1"));
        start();
        sample("one");
        poses.cancelMotion();
        check(poll(true,false,true)==null && watched==0);
        start();
        sample("first");
        start(); // New actor discards all poses from the prior lineup.
        sample(new String(new char[100001]));
        String padding=new String(new char[99999]).replace('\0','x');
        for(int i=0;i<9;i++)sample((char)('a'+i)+padding);
        sample("overflow");
        String bounded=poll(true,false,true);
        check(bounded.startsWith("{\"2\":[\"ax") && bounded.length()==900034 && watched==0);
        start();
        ++single[2];
        check(poll(false,false,true)==null);
        available=4;
        image="hidden";
        check(poll(false,false,true)==null && watched==0);
        check("{\"2\":\"hidden\"}".equals(poll(true,true,true)) && watched==0);
        poses.clear();
        check(!poses.due(Long.MAX_VALUE) && poses.owner()==0);
    }

    public static void main(String[] args) {
        PortraitSessionTest source=new PortraitSessionTest();
        PortraitSession session=new PortraitSession(source);
        int[] models=new int[8];
        check(session.update(models,true,false)==null);
        models[2]=41; models[7]=23;
        check(session.update(models,false,false)==null && source.watched==132);
        source.available=132;
        check(session.update(models,false,false)==null && source.watched==128);
        check("{\"2\":\"png2\",\"7\":\"png7\"}".equals(session.update(models,true,true)));
        check(session.update(models,true,false)==null && source.calls==2);
        check(session.update(models,true,false,true,100,1667)==null && source.watched==0);
        models[7]=89;
        source.available=0;
        check("{}".equals(session.update(models,true,false)) && source.watched==132);
        for (int i=0;i<24;i++) check(session.update(models,true,false)==null);
        check(source.watched==0);
        models[7]=models[2]=0;
        check(session.update(models,false,false)==null);
        check("{}".equals(session.update(models,true,true)));
        session.clear();
        check(source.watched==0);
        new PortraitSessionTest().loops();
        System.out.println("PASS portrait stills, 18 poses at 12 Hz with independent status polls, bounded retries, interrupted bursts, hidden companion and reset.");
    }
}
