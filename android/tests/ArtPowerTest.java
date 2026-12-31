package com.mistfall.legaia;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Synthetic US action tables, including a reordered party and a partial load. */
public final class ArtPowerTest {
    private static void check(boolean ok) {
        if (!ok) throw new AssertionError("Unexpected strike power");
    }
    public static void main(String[] args) {
        ByteBuffer memory=ByteBuffer.allocate(2097152).order(ByteOrder.LITTLE_ENDIAN);
        int table=0xa0000, first=table+0x1b*4, entry=0xb0000;
        memory.put(0x7b83c,(byte)0x15);
        check(LiveParty.artPower(memory,1,0)==null);
        memory.putInt(0x1c9364,0x80000000+table);
        memory.putInt(first+4*14,0x80000000+entry);
        memory.putInt(first+4*23,0x80000000+entry+0xd0);
        memory.putInt(first+4,0x801ffffc);
        memory.putInt(first+8,0x800b0001);
        memory.putInt(entry,0x1f19120c);
        memory.putInt(entry+0xd0,0x1a1a1a1a);
        memory.position(83);
        byte[] vahn=LiveParty.artPower(memory.asReadOnlyBuffer(),1,0);
        check(memory.position()==83 && vahn.length==22 && vahn[14]==12+18+22+28);
        check(vahn[1]==0 && vahn[2]==0 && vahn[13]==0);
        check(LiveParty.artPower(memory,1,1)[23]==112);
        check(LiveParty.artPower(memory,1,2).length==21);
        check(LiveParty.artPower(memory,0,1)==null);
        memory.putInt(entry,0x00002019);
        check(LiveParty.artPower(memory,1,0)==null);
        memory.putInt(entry,0x0000001d);
        check(LiveParty.artPower(memory,1,0)[14]==20);
        memory.put(entry+0x74,(byte)30);
        check(LiveParty.artPower(memory,1,0)==null);
        memory.put(0x7b83c,(byte)3);
        check(LiveParty.artPower(memory,1,1)==null);
        check(LiveParty.artPower(null,1,1)==null);
        System.out.println("PASS optional Art weights, seat order, strike bounds and fallback.");
    }
}
