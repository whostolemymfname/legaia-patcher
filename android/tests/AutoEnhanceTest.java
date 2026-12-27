package com.mistfall.legaia;

import java.util.Arrays;

public final class AutoEnhanceTest {
    private static final String UNKNOWN="0123456789abcdef0123456789abcdef";
    private static final String GROUND="3d1e7070e26f1910fb5c3160d29c6718";

    private static void check(boolean ok,String reason) {
        if (!ok) throw new AssertionError(reason);
    }

    // Eight shades of synthetic grain, optionally biased along a single axis.
    private static int[] page(int color,int bias) {
        int[] p=new int[65536];
        for (int y=0;y<256;y++) for (int x=0;x<256;x++) {
            int step=bias==1?3*x+(y>>1):bias==2?3*y+(x>>1):5*x+3*y+(x*y>>2);
            p[256*y+x]=color+(step&7)*0x08080800;
        }
        return p;
    }

    private static void materials() throws Exception {
        int[] kinds={RimElm.GRASS,RimElm.DIRT,RimElm.ROCK,RimElm.OAK};
        int[] colors={0x305820ff,0x704828ff,0x404040ff,0x704828ff};
        for (int i=0;i<kinds.length;i++) {
            int[] src=page(colors[i],i==3?1:0);
            check(AutoEnhance.material(src,0)==kinds[i],"wrong material "+i);
            int[] dst=AutoEnhance.render(UNKNOWN,4,src);
            check(dst!=null && dst.length==1024*1024,"missing synthesis "+i);
            // Relative color survives the luminance-only detail pass.
            int chroma=(src[0]>>>24)-((src[0]>>>16)&255);
            for (int p:dst) check((p&255)==255 && (p>>>24)-((p>>>16)&255)==chroma,"chroma/alpha");
        }
        int across=AutoEnhance.material(page(0x704828ff,2),0);
        check(across>=0 && across!=RimElm.OAK,"timber direction");
        check(AutoEnhance.material(page(0xa86848ff,0),0)<0,"skin-like palette");
        check(AutoEnhance.material(page(0x302848ff,0),0)<0,"mixed hue");
        int[] wet=page(0x305820ff,0);
        wet[31]=0;
        check(AutoEnhance.material(wet,0)<0,"cutout tile");
        for (int i=0;i<wet.length;i++) wet[i]=0x404040ff+((i+(i>>8))&1)*0x08080800;
        check(AutoEnhance.material(wet,0)<0,"one-step dither");
    }

    private static void coverage() throws Exception {
        int[] src=page(0x302848ff,0);
        int[] keys={0,0xff,0xffffffff,0x216300ff,0xff00ffff,0xe80000ff,0x0000ffff};
        System.arraycopy(keys,0,src,0,keys.length);
        // Close enough to blend except that 31 and 32 are on different tiles.
        for (int y=0;y<32;y++) for (int x=8;x<64;x++)
            src[256*y+x]=x<32?0x404040ff:0x606060ff;
        src[10*256+10]=0xc0c0c0ff;
        src[20*256+21]=0;
        src[21*256+20]=0;
        src[21*256+21]=0x686868ff;
        int[] copy=src.clone(),dst=AutoEnhance.render(UNKNOWN,8,src);
        check(Arrays.equals(copy,src),"source changed");
        check(dst!=null && Arrays.equals(dst,AutoEnhance.render(UNKNOWN,8,src)),"nondeterministic");
        int different=0;
        for (int y=0;y<1024;y++) for (int x=0;x<1024;x++) {
            int sx=x/4,sy=y/4,i=sy*256+sx;
            int p=dst[y*1024+x];
            check((src[i]&255)==(p&255),"lost coverage");
            if (i<keys.length || sx==10 && sy==10 || sx==20 && sy==20
                    || sy<32 && (sx==31 || sx==32))
                check(p==src[i],"key, hard edge or tile changed");
            if (src[i]!=p) different++;
        }
        check(different>1024*1024/2,"no subpixel detail");
    }

    private static void skips() throws Exception {
        int[] src=page(0x404040ff,0);
        check(AutoEnhance.render(UNKNOWN,16,src)==null,"unsupported depth");
        check(AutoEnhance.render(UNKNOWN,8,new int[12])==null,"size");
        src[10]=0x40404088;
        check(AutoEnhance.render(UNKNOWN,8,src)==null,"unexpected partial alpha");
        Arrays.fill(src,0,49152,0x404040ff);
        check(AutoEnhance.render(UNKNOWN,8,src)==null,"opaque overlay");
        Arrays.fill(src,0,32768,0);
        check(AutoEnhance.render(UNKNOWN,8,src)==null,"sparse");
        for (int i=0;i<src.length;i++) src[i]=(i&1)==0?0x404040ff:0x808080ff;
        check(AutoEnhance.render(UNKNOWN,4,src)==null,"two colors");
        for (int i=0;i<src.length;i++) src[i]=0x404040ff+(i&15)*0x08080800;
        check(AutoEnhance.render(UNKNOWN,4,src)==null,"ramp");
        Arrays.fill(src,0x8c6b42ff);
        check(AutoEnhance.render(UNKNOWN,4,src)==null,"flat");
        check(Arrays.equals(AutoEnhance.render(GROUND,4,src),RimElm.enhance(src,1)),"known recipe");
        check(AutoEnhance.render(GROUND,8,src)==null,"wrong palette depth");
    }

    public static void main(String[] args) throws Exception {
        skips();
        coverage();
        materials();
        System.out.println("PASS automatic 4× eligibility, materials, sharp edges, coverage and Rim Elm recipe.");
    }
}
