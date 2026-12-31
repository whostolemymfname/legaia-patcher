package com.mistfall.legaia;

public final class PortraitSessionTest implements PortraitSession.Renderer {
    int watched, available, calls;
    String image;
    public void watch(int slots) { watched=slots; }
    public IdleLoop.Pose capture(int slot) {
        calls++;
        int bit=1<<slot;
        if ((available&bit)==0) return null;
        check((watched&bit)!=0);
        watched&=~bit;
        String name=image==null?"png"+slot:image;
        return pose(name,name.charAt(0)%64,60*256+128*(calls%2),calls%7!=0,calls%7==1);
    }
    private static void check(boolean b) { if (!b) throw new AssertionError(); }

    private final PortraitSession poses;
    PortraitSessionTest() { this(false); }
    PortraitSessionTest(boolean live) { poses=new PortraitSession(this,live); }
    private final int[] single={0,0,93,0,0,0,0,0};
    private long frame;

    private String poll(boolean visible,boolean pause,boolean wide) {
        return poses.update(single,visible,pause,wide,frame,Math.round(frame*1000.0/60));
    }
    // A black silhouette crossing a transparent tile. The name stands in
    // for encoded PNG bytes, so near-matches need not have equal strings.
    private static IdleLoop.Pose pose(String name,int x) {
        return pose(name,x,100*256,false,false);
    }
    private static IdleLoop.Pose pose(String name,int x,int spanQ8,boolean pgxp,boolean subpixel) {
        int[] tile=new int[128*128];
        for(int y=25;y<103;++y)
            java.util.Arrays.fill(tile,128*y+x,128*y+x+24,0xff000000);
        return new IdleLoop.Pose(name,tile,spanQ8,pgxp,subpixel);
    }
    private void start() {
        frame=0;
        ++single[2];
        check("{}".equals(poll(true,false,true)) && watched==4);
        available=4;
        image="still";
        frame=15;
        check("{\"2\":\"still\"}".equals(poll(true,false,true)) && watched==0);
        frame=44;
        check(poll(true,false,true)==null && watched==0);
        frame=45;
        check(poll(true,false,true)==null && watched==4);
        check(poses.owner()==single[2]);
    }
    private void resume() {
        check(poll(true,false,true)==null && watched==0);
        frame+=45;
        check(poll(true,false,true)==null && watched==4);
    }
    private void sample(String value) {
        image=value;
        available=value==null?0:4;
        check(!poses.due(++frame));
        check(poses.due(++frame));
        poses.sample(frame,Math.round(frame*1000.0/60),true);
    }
    private static void ordered(IdleLoop loop,IdleLoop.Pose[] burst) {
        check(loop!=null && loop.steps.length>=30 && loop.steps.length<=90);
        int first=0;
        while (!burst[first].png.equals(loop.steps[0])) ++first;
        for (int i=0;i<loop.steps.length;++i) {
            IdleLoop.Pose source=burst[first+i];
            check(loop.steps[i].equals(source.png) && loop.spans[i]==source.spanQ8/256.0);
        }
    }
    private static void boundaries() {
        IdleLoop.Pose[] burst=new IdleLoop.Pose[120];
        for (int period:new int[]{12,17,24,30,42,57,72,90}) {
            // A repeated swing, with equal positions on opposite strokes.
            for (int i=0;i<burst.length;++i) {
                int x=Math.min(i%period,period-i%period)*2+7;
                burst[i]=pose("sample"+i,x,100*256+x,i%2==0,i%4==0);
            }
            IdleLoop loop=IdleLoop.choose(burst,burst.length);
            ordered(loop,burst);
            check(loop.steps.length==90/period*period);
        }
        check(IdleLoop.choose(burst,29)==null);
        // A camera tracking in a single direction must not snap back.
        for(int i=0;i<90;++i) burst[i]=pose("s"+i,1+i);
        check(IdleLoop.choose(burst,90)==null);
        // A long swing after that pan first repeats outside the old window.
        for (int i=30;i<120;++i) {
            int k=(i-30)%68;
            burst[i]=pose("late"+i,6+Math.min(k,68-k)*2);
        }
        IdleLoop loop=IdleLoop.choose(burst,120);
        ordered(loop,burst);
        check(loop.steps.length==68 && loop.steps[0].startsWith("late"));
    }
    private static void stability() {
        IdleLoop.Pose[] burst=new IdleLoop.Pose[60];
        // One early 12-step match during a pan cannot justify a short replay.
        for(int i=0;i<60;++i) burst[i]=pose("u"+i,6+(i<15?i%12:i));
        check(IdleLoop.choose(burst,60)==null);

        // Permit a near-match when the second pass drifts a pixel.
        for(int i=0;i<49;++i) {
            int k=i%43;
            burst[i]=pose("p"+i,6+Math.min(k,43-k)*2+i/43,70*256+i,true,true);
        }
        IdleLoop loop=IdleLoop.choose(burst,49);
        ordered(loop,burst);
        check(loop.steps.length>=41 && loop.steps.length<=45 && loop.subpixelSteps==loop.steps.length);
        // A matching normalized pose still makes a bad cut across a zoom.
        for(int i=0;i<30;++i)
            burst[i]=pose("z"+i,30+Math.min(i,30-i), (50+i)*256,false,false);
        check(IdleLoop.choose(burst,30)==null);
    }
    private void loops() {
        start();
        // Four seconds of game time independent of status polls.
        int spent=calls;
        for(int i=0;i<120;++i) {
            check(poll(true,false,true)==null);
            check(calls==spent+i);
            sample("abccdeffedcb".substring(i%12,i%12+1));
            if(i%15==14 && i<119) check(poll(true,false,true)==null);
        }
        check(calls-spent==120 && watched==0 && poses.owner()==0);
        String packet=poll(true,false,true);
        check(packet.startsWith("{\"2\":[") && packet.contains("\"b\",\"c\",\"c\",\"d\",\"e\",\"f\",\"f\""));
        // Repeated PNGs retain their own scale, PGXP and subpixel metadata.
        check(packet.contains("\"spans\":[") && packet.contains("60.5, 60.0, 60.5, 60.0, 60.5, 60.0, 60.5"));
        check(!packet.contains("offsets"));
        String diag=poses.diagnostics();
        check(diag.contains("\"attempts\":120,\"empty\":0,\"repeats\":114,\"best\":6,\"target\":120,\"stride\":2"));
        check(diag.contains("\"loopSteps\":84,\"loopMs\":2800,\"returnTrip\":false,\"holds\":0"));
        check(diag.contains("\"pgxpSteps\":72,\"subpixelSteps\":12"));
        for(int i=0;i<120;i++) {
            check(!poses.due(++frame));
            check(poll(true,false,true)==null);
        }
        check(calls-spent==120);

        start();
        sample("opening");
        check(poll(true,true,true)==null && watched==0);
        resume();
        sample("hidden");
        check(poll(false,false,true)==null && watched==0);
        resume();
        sample("attack");
        spent=calls;
        poses.sample(frame+5,600,false);
        check(watched==0 && spent==calls);
        check(poll(true,false,false)==null);
        resume();
        for (int i=0;i<29;i++)sample(""+(char)(65+Math.min(i,30-i)));
        check(poll(true,false,false)==null && watched==0);
        check(poses.diagnostics().contains("\"pgxpSteps\":0,\"subpixelSteps\":0"));
        resume();
        for (int i=0;i<30;i++)sample(""+(char)(65+Math.min(i,30-i)));
        check(poll(true,false,false).startsWith("{\"2\":[\"A\",\"B\",\"C\""));
        check(watched==0 && poses.diagnostics().contains("\"loopMs\":1000,\"returnTrip\":false"));

        // A 15 Hz source at 30 Hz retains its timing. Empty slots hold
        // the previous pose, even across the selected loop boundary.
        start();
        for(int i=0;i<120;i++)sample(i%2==0?""+"abcdefedcb".charAt((i/2)%10):null);
        check(poll(true,false,true)!=null);
        check(poses.diagnostics().contains("\"loopSteps\":80,\"loopMs\":2667,\"returnTrip\":false,\"holds\":40"));

        // Static images and empty captures must stop. Never bridge a long gap.
        start();
        spent=calls;
        for(int i=0;i<120;i++)sample(i<15?null:"same");
        check(calls-spent==120 && watched==0 && poll(true,false,true)==null);
        check(poses.diagnostics().contains("\"empty\":15,\"repeats\":104,\"best\":1"));
        start();
        sample("one");
        sample(null);
        sample(null);
        sample(null);
        check(watched==0);
        resume();
        sample("two");
        poses.cancelMotion();
        check(poll(true,false,true)==null && watched==0);
        start();
        sample("first");
        start(); // New actor discards all poses from the prior lineup.
        sample(new String(new char[100001]));
        String padding=new String(new char[29999]).replace('\0','x');
        for(int i=0;i<60;i++)sample((char)('a'+Math.min(i%30,30-i%30))+padding);
        check(poll(true,false,true)==null);
        sample("overflow");
        String bounded=poll(true,false,true);
        check(bounded.startsWith("{\"2\":[") && bounded.length()>900000 && bounded.length()<901500 && watched==0);
        check(poses.diagnostics().contains("\"loopSteps\":30,"));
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

    private void missingSamples() {
        start();
        sample(null);
        check(poses.drainLive()==null);
        sample("one");
        check(poses.drainLive()==null);
        sample(null);
        check(poses.drainLive().contains("\"frames\":[\"one\"],\"spans\":[60.5],\"ticks\":[49]"));
        check(poses.drainLive()==null && poses.live());
        // The saved loop search still holds the previous pose. The stream
        // must not send it again or count a hold as a real source capture.
        sample(null);
        check(poses.drainLive()==null && poses.live());
        sample("two");sample("three");
        check(poses.drainLive()==null);
        sample(new String(new char[100001]));
        check(poses.drainLive().contains("\"frames\":[\"two\",\"three\"],\"spans\":[60.0,60.5],\"ticks\":[55,57]"));
        check(poses.diagnostics().contains("\"empty\":4") && poses.diagnostics().contains("\"frames\":3,"));
        check(poses.diagnostics().contains("\"missing\":4,\"partial\":0"));
        sample("a");sample("b");
        check(poll(true,true,true)==null && !poses.live() && poses.drainLive()==null);
        check(poses.diagnostics().contains("\"missing\":4,\"partial\":2"));
        resume();
        sample("next");
        check(poses.drainLive()==null);
        start(); // Neither pending poses nor counters cross an actor change.
        sample("fresh");sample(null);
        String fresh=poses.drainLive();
        check(fresh.contains("\"frames\":[\"fresh\"]") && fresh.contains("\"ticks\":[47]"));
        check(poses.diagnostics().contains("\"missing\":1,\"partial\":0"));
        // A late sample is not a synthetic stride. Preserve even a 64-bit tick
        // and retain distinct timestamps for repeated, genuinely sampled PNGs.
        sample("same");
        frame=4294967301L;
        poses.sample(frame,999,true);
        check(poses.drainLive()==null);
        sample("same");
        check(poses.drainLive().contains("\"ticks\":[51,4294967301,4294967303]"));
    }

    private void streaming() {
        start();
        int id=poses.streamId();
        check(id>0 && poses.live() && poses.diagnostics().contains("\"result\":\"collecting\""));
        // Feed more than the bounded 120-request loop search. No replay gaps
        // or new still packets should replace the current live motion.
        for (int i=0;i<150;i++) {
            sample("abcdefedcb".substring(i%10,i%10+1)+i);
            String batch=poses.drainLive();
            check((batch!=null)==(i%3==2));
            if (i==2) check(batch.equals("{\"id\":"+id+",\"slot\":2,\"actor\":"+single[2]+
                    ",\"frames\":[\"a0\",\"b1\",\"c2\"],\"spans\":[60.0,60.5,60.0],\"ticks\":[47,49,51]}"));
            check(poses.drainLive()==null && poses.live());
            String output=poll(true,false,true);
            if (i==119) check(output.startsWith("{\"2\":[") && output.contains("\"spans\":"));
            else check(output==null);
        }
        String good=poses.diagnostics();
        check(good.contains("\"attempts\":120") && good.contains("\"result\":\"strict\""));
        check(good.contains("\"source\":{\"frames\":150,\"pgxp\":129,\"subpixel\":21,\"missing\":0,\"partial\":0}"));
        // A miss after the search also flushes promptly, without changing
        // the loop selection or counting against the search budget.
        sample("first");sample("second");
        check(poses.drainLive()==null);
        sample(null);
        String partial=poses.drainLive();
        check(partial.contains("\"frames\":[\"first\",\"second\"]") && partial.contains("\"ticks\":[347,349]"));
        check(poses.live() && poses.drainLive()==null);
        check(poses.diagnostics().contains("\"attempts\":120,\"empty\":0"));
        check(poses.diagnostics().contains("\"missing\":1,\"partial\":0"));
        // Stop before the attack, drop any incomplete packet, keep the loop.
        sample("late");
        poses.sample(frame+2,0,false);
        check(!poses.live() && watched==0 && poses.drainLive()==null);
        check(poses.diagnostics().contains("\"missing\":1,\"partial\":1"));
        check(poll(true,false,false)==null && poses.diagnostics().contains("\"result\":\"strict\""));
        check(poll(true,false,true)==null && !poses.live());
        frame+=14;
        check(poll(true,false,true)==null && !poses.live());
        ++frame;
        check(poll(true,false,true)==null && poses.live() && watched==4);
        sample("new1");sample("new2");sample("new3");
        String resumed=poses.drainLive();
        check(resumed.contains("\"new1\",\"new2\",\"new3\"") && resumed.contains("\"ticks\":[370,372,374]"));
        check(poses.diagnostics().contains("\"attempts\":120"));
        check(poll(true,true,true)==null && watched==0 && !poses.live());

        // Valid PGXP observations must survive even if every candidate is
        // unsafe. A short redraw gap does not fabricate live/PGXP samples.
        start();
        check(poses.streamId()!=id);
        for (int i=0;i<126;i++) {
            sample((i%2==0?"A":"x")+i);
            check((poses.drainLive()!=null)==(i%3==2));
        }
        String rejected=poses.diagnostics();
        check(rejected.contains("\"loopSteps\":0") && rejected.contains("\"result\":\"unsafe\""));
        check(rejected.contains("\"jump\":3721") && rejected.contains("\"frames\":126"));
        check(rejected.contains("\"pgxp\":108,\"subpixel\":18"));
        check(poses.live() && poll(true,false,true)==null);
        sample(null);sample(null);sample(null);
        check(!poses.live() && watched==0 && poses.drainLive()==null);
        check(rejected.replace("\"missing\":0", "\"missing\":3").equals(poses.diagnostics()));
        resume();
        sample("x");sample("y");
        check(poll(false,false,true)==null && watched==0 && !poses.live());
        check(poses.diagnostics().contains("\"missing\":3,\"partial\":2"));
        start();
        sample("z");
        check(poses.drainLive()==null);
        poses.cancelMotion();
        check(!poses.live() && poses.diagnostics().contains("\"result\":\"error\""));
        poses.clear();
        check(poses.diagnostics().contains("\"frames\":0") && poses.diagnostics().contains("\"result\":\"waiting\""));
        check(poses.diagnostics().contains("\"missing\":0,\"partial\":0"));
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
        boundaries();
        stability();
        new PortraitSessionTest().loops();
        new PortraitSessionTest(true).missingSamples();
        new PortraitSessionTest(true).streaming();
        System.out.println("PASS live streaming with and without saved loops, raw PGXP, portrait stills, 1–3 s forward loops, fractional projected spans, PGXP coverage, holds, camera sweeps, payload limit with independent status polls, bounded retries, interrupted bursts, hidden companion and reset.");
    }
}
