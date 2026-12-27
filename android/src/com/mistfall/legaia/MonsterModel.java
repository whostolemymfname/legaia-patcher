package com.mistfall.legaia;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** SCUS-94254. Resolve the palette/page pair that the game assigned to a
 * monster. Duplicate species share a texture slot, so seat order is unreliable.
 * See legend-of-legaia-re docs/formats/tmd.md and battle-actor-rendering.md. */
final class MonsterModel {
    private static final int LOW=0x91800, END=0x1c5d30;
    private MonsterModel() {}

    private static boolean valid(int address,int length) {
        return address>=LOW && (address&3)==0 && address<=END-length;
    }
    private static int pointer(ByteBuffer ram,int address) {
        int pos=ram.getInt(address)^0x80000000;
        return valid(pos,4)?pos:-1;
    }

    static int slot(ByteBuffer memory,int actor,int block) {
        if (memory==null || memory.limit()!=2097152) return -1;
        ByteBuffer ram=memory.duplicate().order(ByteOrder.LITTLE_ENDIAN);
        int mesh=valid(actor,0x234)?pointer(ram,actor+0x230):-1;
        if (mesh<0 && valid(block,8)) {
            mesh=pointer(ram,block+4);
            if (mesh<0) {
                int offset=ram.getInt(block+4);
                if (offset>=0x4c && offset<0x2823c) mesh=block+offset;
            }
        }
        if (!valid(mesh,12) || ram.getInt(mesh)!=0x80000002 || ram.getInt(mesh+4)!=1)
            return -1;
        int count=ram.getInt(mesh+8);
        if (count<1 || count>256 || !valid(mesh+12,count*28)) return -1;
        int slot=-1, budget=4096;
        for (int obj=mesh+12; obj<mesh+12+count*28; obj+=28) {
            int left=ram.getInt(obj+20);
            if (left<0 || left>budget) return -1;
            budget-=left;
            int group=pointer(ram,obj+16);
            while (left>0) {
                if (!valid(group,8)) return -1;
                int n=ram.getShort(group)&65535, flags=ram.getShort(group+2)&65535;
                int stride=(ram.get(group+5)&255)*4;
                if (n==0 || n>left || flags<0x10 || flags>0x27 || stride<4 ||
                        !valid(group+8,n*stride)) return -1;
                // FT/GT lit prims start with UVs. Baked variants put one
                // colour word per face (FT) or per vertex (GT) before UVs.
                int uv=flags<0x18?0:flags<0x20?-1:flags<0x24?4:(flags&2)==0?12:16;
                if (uv>=0) {
                    if (uv+12>stride) return -1;
                    int p=group+8+uv;
                    for (int i=0; i<n; ++i,p+=stride) {
                        int cba=ram.getShort(p+2)&65535, tsb=ram.getShort(p+6)&65535;
                        int row=(cba>>>6)-484;
                        // Skip all multi-page bosses. A single tile cannot
                        // identify which parts belong to the boss effect page.
                        if (row<0 || row>7 || (cba&63)>=15 || (tsb&0x180)!=0 ||
                                (tsb&31)!=21+row || (slot>=0 && row!=slot)) return -1;
                        slot=row;
                    }
                }
                left-=n;
                group+=8+(n+1)*stride; // one extra footer record per group
            }
        }
        return slot;
    }
}
