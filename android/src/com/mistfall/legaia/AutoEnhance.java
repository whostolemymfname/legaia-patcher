package com.mistfall.legaia;

import java.io.IOException;

/** Worker-only 4× synthesis for stable, paletted polygon textures. */
final class AutoEnhance {
    private AutoEnhance() {}
    private static final int NONE=-1, ACROSS=4, MAX_STEP=64;

    static int[] render(String id,int bpp,int[] rgba) throws IOException {
        if (id==null || rgba==null || rgba.length!=65536 || (bpp!=4 && bpp!=8)) return null;
        int group=RimElmPages.group(id);
        if (group!=0) return bpp==4?RimElm.enhance(rgba,group):null;

        // Mask out transparent texels, black/white and likely palette keys. They
        // keep their exact 4×4 footprint and never contribute to a nearby color.
        int[] usable=new int[rgba.length];
        int[] shades=new int[6];
        int opaque=0,count=0,colors=0,edges=0,softX=0,softY=0;
        int background=0,votes=0;
        for (int i=0;i<rgba.length;i++) {
            int a=rgba[i];
            if (a==0) continue;
            if ((a&255)!=255) return null;
            opaque++;
            int r=a>>>24,g=(a>>>16)&255,b=(a>>>8)&255;
            int hi=Math.max(r,Math.max(g,b)),lo=Math.min(r,Math.min(g,b));
            if (hi<8 || lo>247 || hi-lo>=156 || (g>r+60 && g>b+60)) continue;
            usable[i]=a;
            count++;
            if (votes==0) background=a;
            votes+=background==a?1:-1;
            if (colors<shades.length) {
                int n=0;
                while (n<colors && shades[n]!=a) n++;
                if (n==colors) shades[colors++]=a;
            }
            if ((i&31)!=0 && usable[i-1]!=0 && a!=usable[i-1]) {
                edges++;
                if (RimElm.difference(a,usable[i-1])<=MAX_STEP) softX++;
            }
            if (((i>>8)&31)!=0 && usable[i-256]!=0 && a!=usable[i-256]) {
                edges++;
                if (RimElm.difference(a,usable[i-256])<=MAX_STEP) softY++;
            }
        }
        // Sparse overlays, type, flat fills, one-axis ramps, mostly hard cuts.
        if (opaque*5<rgba.length*3 || count*5<rgba.length*2 || colors<shades.length
                || Math.min(softX,softY)*64<count || (softX+softY)*20<count
                || (softX+softY)*5<edges) return null;
        // A few shaded glyphs or icons on an opaque background can pass the
        // coverage check. Verify the majority candidate only if one is possible.
        if (votes*3>count) {
            int repeats=0;
            for (int a:usable) if (a==background) repeats++;
            if (repeats*3>count*2) return null;
        }

        int[] dst=new int[1024*1024];
        byte[][] grain=null;
        for (int y=0;y<256;y+=32) for (int x=0;x<256;x+=32) {
            // Character sheets with cutouts/padding get interpolation only.
            int kind=count*10>=rgba.length*9?material(usable,y*256+x):NONE;
            if (kind!=NONE && grain==null) grain=RimElm.materials();
            byte[] detail=kind==NONE?null:grain[kind==ACROSS?RimElm.OAK:kind];
            for (int ty=y;ty<y+32;ty++) for (int tx=x;tx<x+32;tx++)
                upscale(rgba,usable,dst,tx,ty,detail,kind==ACROSS);
        }
        return dst;
    }

    // Demand both color consensus and texture throughout a 32×32 tile.
    // Brown with strongly directional grain gets oak, in the matching direction.
    static int material(int[] usable,int start) {
        int green=0,brown=0,neutral=0,horizontal=0,vertical=0,rough=0,texture=0,sharp=0;
        for (int y=0;y<32;y++) for (int x=0;x<32;x++) {
            int i=start+y*256+x,a=usable[i];
            if (a==0) return NONE;
            int r=a>>>24,g=(a>>>16)&255,b=(a>>>8)&255;
            if (g>=r+8 && g>=b+16 && g<=184) green++;
            if (r>=g+8 && g>=b+8 && r<=184 && r-g<=g-b+8) brown++;
            if (Math.abs(r-b)<=12 && Math.abs(g-b)<=12 && Math.abs(r-g)<=12) neutral++;
            int dx=x==0?0:RimElm.difference(a,usable[i-1]);
            int dy=y==0?0:RimElm.difference(a,usable[i-256]);
            horizontal+=dx;
            vertical+=dy;
            int step=Math.max(dx,dy);
            if (step>=8) rough++;
            if (step>=16) texture++;
            if (step>MAX_STEP) sharp++;
        }
        int weak=Math.min(horizontal,vertical),strong=Math.max(horizontal,vertical);
        if (rough<600 || texture<150 || sharp>100 || weak<4096 || strong>40960) return NONE;
        if (brown>=900 && strong>2*weak) return horizontal>vertical?RimElm.OAK:ACROSS;
        if (strong*2>weak*3) return NONE;
        if (green>=900) return RimElm.GRASS;
        if (brown>=900) return RimElm.DIRT;
        if (neutral>=960) return RimElm.ROCK;
        return NONE;
    }

    private static boolean blends(int a,int b) {
        return b!=0 && RimElm.difference(a,b)<=MAX_STEP;
    }

    private static void upscale(int[] src,int[] usable,int[] dst,int x,int y,byte[] detail,boolean across) {
        int i=y*256+x,a=usable[i];
        if (a==0) {
            if (src[i]!=0) for (int v=0;v<4;v++) for (int u=0;u<4;u++)
                dst[(4*y+v)*1024+4*x+u]=src[i];
            return;
        }
        // Sample only within this tile. A diagonal must have both adjacent
        // texels available, so colors cannot leak across corners of cutouts.
        for (int q=0;q<4;q++) {
            int dx=(q&1)==0?-1:1,dy=q<2?-1:1;
            int ix=((x+dx)>>5)==(x>>5)?dx:0,iy=((y+dy)>>5)==(y>>5)?dy*256:0;
            int b=usable[i+ix],c=usable[i+iy],d=usable[i+ix+iy];
            boolean bx=blends(a,b),by=blends(a,c);
            if (!bx) b=a;
            if (!by) c=a;
            if (!bx || !by || !blends(a,d)) d=a;
            int diagonal=RimElm.difference(a,d)-RimElm.difference(b,c);
            for (int v=1;v<=3;v+=2) for (int u=1;u<=3;u+=2) {
                int sx=x*4+(3+dx*u)/2,sy=y*4+(3+dy*v)/2;
                int bend=diagonal>18?u*v:diagonal< -18?-u*v:0;
                int fine=0;
                if (detail!=null) {
                    int px=sx&127,py=sy&127;
                    int fade=Math.min(Math.min(px,127-px),Math.min(py,127-py));
                    int index=across?(sx&511)*512+(sy&511):(sy&511)*512+(sx&511);
                    fine=detail[index]*Math.min(6,fade)/18;
                }
                dst[sy*1024+sx]=RimElm.sample(a,b,c,d,u,v,bend,fine);
            }
        }
    }
}
