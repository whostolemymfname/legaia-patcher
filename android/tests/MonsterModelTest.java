package com.mistfall.legaia;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

public final class MonsterModelTest {
    private static final ByteBuffer RAM=ByteBuffer.allocate(2097152).order(ByteOrder.LITTLE_ENDIAN);
    private static final int ACTOR=0x100000, BLOCK=0x110000, MESH=BLOCK+0x7c, GROUP=MESH+100;
    private static int ptr(int address) { return 0x80000000|address; }
    private static void check(int expected) {
        ByteBuffer source=RAM.asReadOnlyBuffer().order(ByteOrder.BIG_ENDIAN);
        source.position(12);
        int actual=MonsterModel.slot(source,ACTOR,BLOCK);
        if (actual!=expected || source.position()!=12 || source.order()!=ByteOrder.BIG_ENDIAN)
            throw new AssertionError("Expected "+expected+", got "+actual);
    }
    private static void group(int pos,int flags,int uv,int slot) {
        RAM.putShort(pos,(short)1).putShort(pos+2,(short)flags).put(pos+5,(byte)10);
        RAM.putShort(pos+8+uv+2,(short)(((484+slot)<<6)|14));
        RAM.putShort(pos+8+uv+6,(short)(0x60|21+slot));
    }
    public static void main(String[] args) {
        check(-1);
        RAM.putInt(ACTOR+0x230,ptr(MESH)).putInt(MESH,0x80000002).putInt(MESH+4,1)
            .putInt(MESH+8,2).putInt(MESH+40+16,ptr(GROUP)).putInt(MESH+40+20,1);
        for (int slot=0;slot<8;++slot) {
            group(GROUP,0x10,0,slot); check(slot);
            group(GROUP,0x17,0,slot); check(slot);
            group(GROUP,0x20,4,slot); check(slot);
            group(GROUP,0x25,12,slot); check(slot);
            group(GROUP,0x26,16,slot); check(slot);
        }
        if (MonsterModel.slot(RAM,ACTOR,-1)!=7) throw new AssertionError();
        RAM.putInt(ACTOR+0x230,0).putInt(BLOCK+4,ptr(MESH));
        check(7);
        RAM.putInt(BLOCK+4,MESH-BLOCK); check(7);
        RAM.putInt(MESH+4,0); check(-1);
        RAM.putInt(MESH+4,1).putInt(MESH+40+20,2);
        group(GROUP,0x19,0,0); group(GROUP+88,0x15,0,2); check(2);
        group(GROUP,0x10,0,0); check(-1); // mixed pages
        group(GROUP,0x10,0,2); check(2);
        RAM.putShort(GROUP+14,(short)22); check(-1); // mismatching page
        RAM.putShort(GROUP+14,(short)0x97); check(-1); // eight-bit texture
        RAM.putShort(GROUP+14,(short)23).putShort(GROUP+10,(short)(486<<6|15)); check(-1);
        group(GROUP,0x10,0,2);
        RAM.putShort(GROUP,(short)0); check(-1);
        RAM.putShort(GROUP,(short)3); check(-1);
        RAM.putShort(GROUP,(short)1).put(GROUP+5,(byte)2); check(-1);
        RAM.putInt(MESH+40+16,ptr(0x1c5d2c)); check(-1);
        RAM.putInt(MESH+8,Integer.MAX_VALUE); check(-1);
        ByteBuffer shortBuffer=RAM.duplicate(); shortBuffer.limit(20);
        if (MonsterModel.slot(RAM,Integer.MAX_VALUE,Integer.MIN_VALUE)!=-1 ||
                MonsterModel.slot(shortBuffer,ACTOR,BLOCK)!=-1) throw new AssertionError();
        System.out.println("PASS monster mesh slots, relocation, textured groups and invalid metadata.");
    }
}
