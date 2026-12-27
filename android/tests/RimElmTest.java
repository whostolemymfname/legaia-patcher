package com.mistfall.legaia;

import java.io.*;
import java.util.Arrays;

public final class RimElmTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError();
    }

    public static void main(String[] args) throws Exception {
        int[] page=new int[256*256];
        Arrays.fill(page,0x8c6b42ff);
        page[0]=0;page[1]=0xff;page[31]=0x319c21ff;
        int[] input=page.clone();
        RimElm.setSource(new RimElm.Source() {
            public InputStream open() { return new ByteArrayInputStream(new byte[48]); }
        });
        try { RimElm.enhance(page,1); throw new AssertionError("Truncated atlas accepted"); }
        catch (EOFException expected) {}
        RimElm.setSource(null);
        int[] ground=RimElm.enhance(page,1);
        check(ground.length==1024*1024 && Arrays.equals(page,input));
        check(Arrays.equals(ground,RimElm.enhance(page,1)));
        for (int group:new int[]{1,2,4,8}) {
            int[] test=RimElm.enhance(page,group);
            check(group==1 || !Arrays.equals(ground,test));
            boolean detailed=false;
            for (int y=0;y<1024;y++) for (int x=0;x<1024;x++) {
                int i=(y/4)*256+x/4;
                int c=test[y*1024+x];
                if (i==0 || i==1 || i==31) check(c==page[i]);
                else check((c&255)==255 && (c>>>24)-((c>>>16)&255)==33);
                if (x%4!=0 && c!=test[y*1024+x-1]) detailed=true;
            }
            check(detailed);
        }
        try { RimElm.enhance(page,3); throw new AssertionError("Mixed material accepted"); }
        catch (IllegalArgumentException expected) {}
        System.out.println("PASS Rim Elm 4x material detail, repeatability, alpha, key colors and atlas validation.");
    }
}
