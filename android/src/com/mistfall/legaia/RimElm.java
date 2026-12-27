package com.mistfall.legaia;

import java.io.DataInputStream;
import java.io.InputStream;
import java.io.IOException;

/**
 * Bake detail into only the recognized Rim Elm pages, off the render thread.
 * Source colors are 0xRRGGBBAA. Keep the exact coverage of every PS1 texel.
 */
final class RimElm {
    static final int GRASS=0, DIRT=1, OAK=2, ROCK=3;
    interface Source { InputStream open() throws IOException; }
    private static Source source;
    private static byte[][] relief;

    static synchronized void setSource(Source assets) { source=assets; }

    // The four quadrants of the bundled 8-bit luminance atlas are original artwork.
    // Remove broad lighting and normalize contrast independently on each material.
    static synchronized byte[][] materials() throws IOException {
        if (relief!=null) return relief;
        byte[] atlas=new byte[1024*1024];
        InputStream stream=source==null?RimElm.class.getResourceAsStream("/materials/rim-elm.luma"):source.open();
        if (stream==null) throw new IOException("Missing Rim Elm materials. Reinstall Mistfall.");
        try (DataInputStream in=new DataInputStream(stream)) {
            in.readFully(atlas);
            if (in.read()!=-1) throw new IOException("Invalid material size.");
        }
        byte[][] result=new byte[4][512*512];
        int[] sums=new int[513*513];
        for (int m=0;m<4;m++) {
            int origin=(m&1)*512+(m>>1)*512*1024;
            for (int y=0;y<512;y++) {
                int row=0;
                for (int x=0;x<512;x++) {
                    row+=atlas[origin+y*1024+x]&255;
                    sums[(y+1)*513+x+1]=row+sums[y*513+x+1];
                }
            }
            int mean=sums[sums.length-1]>>18;
            for (int y=0;y<512;y++) {
                int top=Math.max(0,y-10),bottom=Math.min(512,y+11);
                for (int x=0;x<512;x++) {
                    int left=Math.max(0,x-10),right=Math.min(512,x+11);
                    int box=sums[bottom*513+right]-sums[bottom*513+left]
                           -sums[top*513+right]+sums[top*513+left];
                    int local=box/((right-left)*(bottom-top));
                    int value=(atlas[origin+y*1024+x]&255)-(3*local+mean+2)/4;
                    int strength=m==GRASS?21:m==DIRT?24:m==OAK?29:37;
                    result[m][y*512+x]=(byte)Math.max(-54,Math.min(62,value*strength/64));
                }
            }
        }
        relief=result;
        return result;
    }

    private static int channel(int c,int shift) { return (c>>>shift)&255; }
    private static int bound(int c) { return Math.max(0,Math.min(255,c)); }

    // Avoid dragging a silhouette, transparent cutout or a palette key into its neighbor.
    static int difference(int a,int b) {
        return Math.max(Math.abs((a>>>24)-(b>>>24)),Math.max(
                Math.abs(channel(a,16)-channel(b,16)),Math.abs(channel(a,8)-channel(b,8))));
    }
    private static boolean key(int color) {
        return channel(color,16)>(color>>>24)+60 && channel(color,16)>channel(color,8)+60;
    }
    private static int resolve(int a,int b,int c,int d,int shift,int u,int v,int bend,int relief) {
        int aa=channel(a,shift),bb=channel(b,shift),cc=channel(c,shift),dd=channel(d,shift);
        int linear=aa*(8-u)*(8-v)+bb*u*(8-v)+cc*v*(8-u)+dd*u*v;
        int edge=bend*(bb+cc-aa-dd);
        return bound(((linear+edge+32)>>6)+relief);
    }

    static int sample(int a,int b,int c,int d,int u,int v,int bend,int fine) {
        return (resolve(a,b,c,d,24,u,v,bend,fine)<<24)
              |(resolve(a,b,c,d,16,u,v,bend,fine)<<16)
              |(resolve(a,b,c,d,8,u,v,bend,fine)<<8)|255;
    }

    static int[] enhance(int[] src,int group) throws IOException {
        if (src==null || src.length!=65536 || (group!=1 && group!=2 && group!=4 && group!=8))
            throw new IllegalArgumentException("Expected a recognized Rim Elm page.");
        final byte[][] grain=materials();
        int[] dst=new int[1024*1024],base=new int[src.length];
        int[] grass=new int[src.length];
        // Suppress isolated palette dithering, especially on paths. A 32-texel
        // boundary is a conservative limit on mixing colors across atlas tiles.
        for (int i=0;i<src.length;i++) {
            int a=src[i];
            if (a==0) continue;
            int x=i&255,y=i>>8;
            int r=0,g=0,b=0,sum=0;
            for (int dy=(y%32==0?0:-1);dy<=(y%32==31?0:1);dy++) {
                for (int dx=(x%32==0?0:-1);dx<=(x%32==31?0:1);dx++) {
                    int q=src[i+dx+dy*256];
                    if (q==0 || key(a)!=key(q)) continue;
                    int w=dx==0&&dy==0?(group==1?5:18):dx*dy==0?2:1;
                    if (difference(q,a)>(group==1?65:37)) continue;
                    r+=(q>>>24)*w;g+=channel(q,16)*w;b+=channel(q,8)*w;sum+=w;
                }
            }
            r=(r+sum/2)/sum;g=(g+sum/2)/sum;b=(b+sum/2)/sum;
            base[i]=(r<<24)|(g<<16)|(b<<8)|255;
            // A single ground layout has both grass and earth palettes.
            // Distinguish olive grass from the warm reddish path and highlights.
            grass[i]=bound(166+(g-r)*10+(g-b)*3);
        }
        for (int i=0;i<base.length;i++) {
            int a=base[i];
            if (a==0) continue;
            int x=i&255,y=i>>8;
            boolean across=group==2 && y>=128 && y<192 && x<128;
            boolean timber=group==2 && (y<64 && x<128 || across || y>=192 && x>=128);
            int material=group==4?GRASS:group==1?DIRT:timber?OAK:ROCK;
            int colorMax=Math.max(a>>>24,Math.max(channel(a,16),channel(a,8)));
            int gain=Math.min(64,Math.min(colorMax,255-colorMax)*2);
            // The solid green background in one building palette is unused padding.
            if (key(a)) gain=0;
            if (group==4) gain=gain*3/4;
            for (int quadrant=0;quadrant<4;quadrant++) {
                int dx=(quadrant&1)==0?-1:1,dy=quadrant<2?-1:1;
                int ix=((x+dx)>>5)==(x>>5)?dx:0,iy=((y+dy)>>5)==(y>>5)?dy*256:0;
                int b=base[i+ix],c=base[i+iy],d=base[i+ix+iy];
                if (b==0 || key(a)!=key(b) || difference(a,b)>96) b=a;
                if (c==0 || key(a)!=key(c) || difference(a,c)>96) c=a;
                if (d==0 || key(a)!=key(d) || difference(a,d)>96) d=a;
                int diagonal=difference(a,d)-difference(b,c);
                for (int v=1;v<=3;v+=2) for (int u=1;u<=3;u+=2) {
                    int sx=x*4+(3+dx*u)/2,sy=y*4+(3+dy*v)/2;
                    int j=sy*1024+sx;
                    int bend=diagonal>18?u*v:diagonal< -18?-u*v:0;
                    int px=sx&511,py=sy&511;
                    int index=across?px*512+py:py*512+px;
                    int fine=grain[material][index];
                    if (group==1) {
                        int mix=(grass[i]*(8-u-v)+grass[i+ix]*u+grass[i+iy]*v)>>3;
                        fine+=(mix*(grain[GRASS][index]-fine))>>8;
                    }
                    // Let adjacent tiles meet at their own colors, without adding a bright seam.
                    int edge=Math.min(Math.min(px,511-px),Math.min(py,511-py));
                    fine=fine*gain*Math.min(6,edge+1)/384;
                    dst[j]=sample(a,b,c,d,u,v,bend,fine);
                }
            }
        }
        return dst;
    }
}
