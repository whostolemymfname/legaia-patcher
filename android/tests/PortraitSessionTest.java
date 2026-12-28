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
        return pose(name,name.charAt(0)%64);
    }
    private static void check(boolean b) { if (!b) throw new AssertionError(); }

    private final PortraitSession poses=new PortraitSession(this);
    private final int[] single={0,0,93,0,0,0,0,0};
    private long frame;

    private String poll(boolean visible,boolean pause,boolean wide) {
        return poses.update(single,visible,pause,wide,frame,Math.round(frame*1000.0/60));
    }
    // A black silhouette crossing a transparent tile. The name stands in
    // for encoded PNG bytes, so near-matches need not have equal strings.
    private static IdleLoop.Pose pose(String name,int x) {
        int[] tile=new int[128*128];
        for(int y=25;y<103;++y)
            java.util.Arrays.fill(tile,128*y+x,128*y+x+24,0xff000000);
        return new IdleLoop.Pose(name,tile);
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
    private static void boundaries() {
        IdleLoop.Pose[] burst=new IdleLoop.Pose[60];
        for (int period:new int[]{12,17,24,30,42,57}) {
            // A repeated swing, with equal positions on opposite strokes.
            for (int i=0;i<burst.length;++i) {
                int x=Math.min(i%period,period-i%period)*2+7;
                burst[i]=pose("sample"+i,x);
            }
            IdleLoop loop=IdleLoop.choose(burst,burst.length);
            check(!loop.returnTrip && loop.steps.length==57/period*period);
            int first=Integer.parseInt(loop.steps[0].substring(6));
            for (int i=1;i<loop.steps.length;++i)
                check(loop.steps[i].equals("sample"+(i+first)));
        }
        for(int i=0;i<60;++i) burst[i]=pose("s"+i,i+1);
        // A camera tracking in just one direction must not snap back.
        IdleLoop loop=IdleLoop.choose(burst,60);
        check(loop.returnTrip && loop.steps.length==60 && loop.holds==0);
        for(int i=0;i<loop.steps.length;++i) {
            int a=Integer.parseInt(loop.steps[i].substring(1));
            int b=Integer.parseInt(loop.steps[(i+1)%loop.steps.length].substring(1));
            check(Math.abs(a-b)==1);
        }
        check(IdleLoop.choose(burst,15)==null);
        check(loop.adjusted==2 && loop.joinQ==4 && loop.peakQ==4);
        for(int i=1;i<30;++i) check(loop.offsets[2*i]==0 && loop.offsets[2*i+1]==0);
        // A late clean cycle wins over an opening pan.
        for (int i=9;i<60;++i) burst[i]=pose("x"+i,20+(i-9)%16);
        loop=IdleLoop.choose(burst,60);
        check(!loop.returnTrip && loop.steps.length>=32 && loop.steps.length%16==0 && loop.steps[0].startsWith("x"));
    }
    private static void stability() {
        // All 60 PNGs differ. One early 12-step match tempts a short cut
        // during a pan. Keep a longer section, away from the outlier.
        IdleLoop.Pose[] burst=new IdleLoop.Pose[60];
        for(int i=0;i<60;++i) burst[i]=pose("u"+i,6+(i<15?i%12:i));
        IdleLoop loop=IdleLoop.choose(burst,60);
        check(loop.steps.length>=30 && loop.peakQ<=4);

        // A two-pixel alternating shift cancels. Do not change pose order,
        // exceed the alpha margin or change the height of the model.
        for(int i=0;i<60;++i) burst[i]=pose("p"+i,30+2*(i%2));
        loop=IdleLoop.choose(burst,60);
        check(loop.adjusted==loop.steps.length && loop.peakQ==8 && loop.joinQ==8);
        for(int i=0;i<loop.steps.length;++i) {
            int j=Integer.parseInt(loop.steps[i].substring(1));
            check(loop.offsets[2*i]+8*(j%2)==4 && loop.offsets[2*i+1]==0);
        }
        for(int i=0;i<60;++i) burst[i]=pose("p"+i,30+15*(i%2));
        loop=IdleLoop.choose(burst,60);
        for(int q:loop.offsets) check(Math.abs(q)<=6);
    }
    private void loops() {
        start();
        // 120 emulated frames, independently of eight normal status polls.
        int spent=calls;
        for(int i=0;i<60;++i) {
            check(poll(true,false,true)==null);
            check(calls==spent+i);
            sample("abccdeffedcb".substring(i%12,i%12+1));
            if(i%15==14 && i<59) check(poll(true,false,true)==null);
        }
        check(calls-spent==60 && watched==0 && poses.owner()==0);
        String packet=poll(true,false,true);
        check(packet.startsWith("{\"2\":[\"b\",\"c\",\"c\",\"d\",\"e\",\"f\",\"f\""));
        check(packet.contains("\"offsets\":"));
        String diag=poses.diagnostics();
        check(diag.contains("\"attempts\":60,\"empty\":0,\"repeats\":54,\"best\":6,\"target\":60,\"stride\":2"));
        check(diag.contains("\"loopSteps\":48,\"loopMs\":1600,\"returnTrip\":false,\"holds\":8"));
        for(int i=0;i<120;i++) {
            check(!poses.due(++frame));
            check(poll(true,false,true)==null);
        }
        check(calls-spent==60);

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
        for(int i=0;i<16;i++)sample(""+(char)(65+i));
        check(poll(true,false,false).startsWith("{\"2\":[\"A\",\"B\",\"C\""));
        check(watched==0 && poses.diagnostics().contains("\"loopMs\":1000,\"returnTrip\":true"));

        // A 15 Hz source at 30 Hz retains its timing. Empty slots hold
        // the previous pose, even across the selected loop boundary.
        start();
        for(int i=0;i<60;i++)sample(i%2==0?""+(char)(65+(i/2)%12):null);
        check(poll(true,false,true)!=null);
        check(poses.diagnostics().contains("\"loopSteps\":48,\"loopMs\":1600,\"returnTrip\":false,\"holds\":24"));

        // Static images and empty captures must stop. Never bridge a long gap.
        start();
        spent=calls;
        for(int i=0;i<60;i++)sample(i<15?null:"same");
        check(calls-spent==60 && watched==0 && poll(true,false,true)==null);
        check(poses.diagnostics().contains("\"empty\":15,\"repeats\":44,\"best\":1"));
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
        for(int i=0;i<30;i++)sample((char)('a'+i)+padding);
        sample("overflow");
        String bounded=poll(true,false,true);
        check(bounded.startsWith("{\"2\":[\"ox") && bounded.length()>900000 && bounded.length()<901000 && watched==0);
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
        boundaries();
        stability();
        new PortraitSessionTest().loops();
        System.out.println("PASS portrait stills, 1–2 s loops, stabilized centroids, holds, camera sweeps, payload limit with independent status polls, bounded retries, interrupted bursts, hidden companion and reset.");
    }
}
