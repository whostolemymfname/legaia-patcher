package com.mistfall.legaia;

public final class PortraitSessionTest implements PortraitSession.Renderer {
    int watched, available, calls;
    public void watch(int slots) { watched=slots; }
    public String capture(int slot) {
        calls++;
        int bit=1<<slot;
        if ((available&bit)==0) return null;
        check((watched&bit)!=0);
        watched&=~bit;
        return "png"+slot;
    }
    private static void check(boolean b) { if (!b) throw new AssertionError(); }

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
        System.out.println("PASS portrait capture, bounded polling, hidden companion and reset.");
    }
}
