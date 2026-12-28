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
    private String pose(String value) {
        image=value;
        available=value==null?0:4;
        return poses.update(single,true,false,true);
    }
    private void start() {
        ++single[2];
        check("{}".equals(pose(null)) && watched==4);
        check("{\"2\":\"still\"}".equals(pose("still")) && watched==4);
    }
    private void loops() {
        start();
        for (String s:new String[]{"a","b","b",null,"c","d","e"}) check(pose(s)==null);
        check("{\"2\":[\"a\",\"b\",\"c\",\"d\",\"e\",\"f\"]}".equals(pose("f")));
        int spent=calls;
        for (int i=0;i<20;++i) check(pose("extra")==null);
        check(watched==0 && calls==spent);

        // Pausing, hiding and leaving the command discard incomplete bursts.
        start();
        check(pose("opening")==null);
        check(poses.update(single,true,true,true)==null && watched==0);
        check(pose(null)==null && pose("hidden")==null);
        check(poses.update(single,false,false,true)==null && watched==0);
        check(pose(null)==null && pose("attack")==null);
        check(poses.update(single,true,false,false)==null && watched==0);
        check(pose(null)==null && pose("x")==null && pose("y")==null && pose("z")==null);
        check("{\"2\":[\"x\",\"y\",\"z\"]}".equals(poses.update(single,true,false,false)));
        check(watched==0);

        // A brief first Begin/Run window followed by a long close-up must
        // leave room to collect frames at the next wide-angle prompt.
        start();
        check(pose("a")==null && pose("a")==null && pose(null)==null);
        for (int i=0;i<73;i++) check(poses.update(single,true,false,false)==null && watched==0);
        check(poses.diagnostics().equals("{\"attempts\":4,\"empty\":1,\"repeats\":1,\"best\":1}"));
        check(pose(null)==null && pose("x")==null && pose("y")==null && pose("z")==null);
        check("{\"2\":[\"x\",\"y\",\"z\"]}".equals(poses.update(single,true,false,false)));
        check(poses.diagnostics().contains("\"best\":3"));
        poses.clear();
        check(poses.diagnostics().equals("{\"attempts\":0,\"empty\":0,\"repeats\":0,\"best\":0}"));

        // Unchanging models and failed captures must fall back to the still
        // and stop requesting frames, even when the player waits indefinitely.
        start();
        spent=calls;
        for (int i=0;i<30;++i) check(pose(i%2==0?"same":null)==null);
        check(calls-spent==12 && watched==0);
        start();
        check(pose("a")==null && pose("b")==null && pose("c")==null);
        start(); // Actor changed while armed. No stale array.
        check(pose(new String(new char[100001]))==null);
        String padding=new String(new char[99999]).replace('\0','x');
        for (String s:new String[]{"a","b","c"}) check(pose(s+padding)==null);
        String bounded=pose("d");
        check(bounded.startsWith("{\"2\":[\"ax") && bounded.length()==300016 && watched==0);
        start();
        ++single[2];
        check(poses.update(single,false,false,true)==null);
        available=4;
        image="hidden";
        check(poses.update(single,false,false,true)==null && watched==0);
        check("{\"2\":\"hidden\"}".equals(poses.update(single,true,true,true)));
        check(watched==0);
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
        check(session.update(models,true,false,true)==null && source.watched==0);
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
        System.out.println("PASS portrait stills, bounded idle loops, interrupted bursts, hidden companion and reset.");
    }
}
