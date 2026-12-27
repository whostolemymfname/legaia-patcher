package com.mistfall.legaia;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Stream the real reader's output from synthetic memory at 15 game frames per sample. */
public final class BattleFrames {
    private static final int MODE = 0x7b83c, FIELD = 3, BATTLE = 0x15;
    private static final int ACTORS = 0x1c9370, GROUP = 0xeb654;
    private final ByteBuffer ram = ByteBuffer.allocateDirect(2097152).order(ByteOrder.LITTLE_ENDIAN);

    private void sample(boolean paused) {
        if (!paused) ram.putInt(0x84570,ram.getInt(0x84570)+15);
        System.out.println(LiveParty.read(ram,paused));
    }

    private static int actor(int i) { return 0xec9e8 + i*0x2d4; }
    private static int hp(int i) { return actor(i)+0x14c; }

    private void encounter(int heroes,int foes) {
        ram.putShort(MODE,(short)FIELD).put(0x84594,(byte)heroes).putInt(0x84598,0x03020100);
        for (int i=0;i<heroes;i++) {
            int p=0x8480c+i*0x414;
            ram.put(0x84708+i*0x414+0x185,(byte)0); // Ignore stale entries after loading a fresh file.
            ram.putShort(p,(short)200).putShort(p+2,(short)180);
            ram.putShort(p+4,(short)40).putShort(p+6,(short)30);
            ram.putShort(p+10,(short)35).put(p+44,(byte)(10+i));
        }
        sample(false);
        ram.putShort(MODE,(short)BATTLE).put(0x7bd71,(byte)0);
        sample(false); // Setup is incomplete. Never reuse the previous fight's readings.
        ram.put(0x7bd71,(byte)0xff).putInt(0x7bd10,0x00030201).putInt(0x7bd24,0x80000000+GROUP);
        ram.put(GROUP,(byte)heroes).put(GROUP+1,(byte)foes);
        for (int i=0;i<3+foes;i++) {
            ram.putInt(ACTORS+4*i,0x80000000+actor(i));
            ram.putShort(hp(i),(short)(i<3?180:400)).putShort(hp(i)+2,(short)(i<3?200:400));
            ram.putShort(hp(i)+4,(short)30).putShort(hp(i)+6,(short)40).putShort(hp(i)+36,(short)60);
        }
        ram.putShort(actor(0)+0x16e,(short)0);
        // Spirit-extended input, Mettle Gem, a learned Hyper Art, an
        // expensive left hand and a monster with an element badge.
        ram.putShort(actor(0)+0x154,(short)159).putShort(actor(0)+0x156,(short)108);
        ram.put(GROUP+6,(byte)0x50).put(GROUP+19,(byte)0).put(GROUP+0x25f,(byte)1);
        ram.putInt(GROUP+0x14,0x1e1e1e2a).put(GROUP+0x19,(byte)1);
        ram.putShort(GROUP+0x6dc,(short)117).put(actor(0)+0x1df,(byte)12);
        ram.putShort(0x84708+0xf8,(short)0x800).put(0x84708+0x185,(byte)1).put(0x84708+0x186,(byte)3);
        if (heroes==3) {
            int noa=0x84708+0x414+0x185, gala=noa+0x414;
            ram.put(noa,(byte)2).put(noa+1,(byte)16).put(noa+2,(byte)1);
            ram.put(gala,(byte)1).put(gala+1,(byte)0);
        }
        ram.putInt(0x1c9348,0x80110000).putInt(0x110000,0x80110050);
        ram.position(0x110050);
        ram.put("^A Gimard\0".getBytes(java.nio.charset.StandardCharsets.US_ASCII));
        ram.position(0);
        sample(false);
        ram.put(GROUP+6,(byte)0x28); // use the command table outside input
        ram.put(0x84708+0x185,(byte)2).put(0x84708+0x187,(byte)14); // Vahn just learned Hyper Elbow.
        ram.putInt(0x1c9360,0x80130000);
        for (int i=12;i<=15;++i) {
            int p=0x131000+i*128;
            ram.putInt(0x130000+4*i,0x80000000+p).put(p+0x74,(byte)30);
        }
        ram.putShort(actor(0)+0x16e,(short)0x20);
        int target=hp(3+foes-1);
        ram.putShort(hp(0),(short)140).putShort(target,(short)300);
        sample(false);
        for (int i=0;i<8;i++) sample(false);
        ram.putShort(hp(0),(short)170).putShort(target,(short)0);
        sample(false);
        if (foes>1) {
            // Swap opponents with the same maximum HP. A slot number cannot identify them.
            ram.putInt(ACTORS+12,0x80000000+actor(2+foes));
            ram.putInt(ACTORS+4*(2+foes),0x80000000+actor(3));
            sample(false);
            ram.putInt(ACTORS+4*(2+foes),0x80000000+actor(2+foes));
        }
        ram.putInt(ACTORS+12,0); // Unavailable monster pointer in the middle of battle.
        sample(false);
        ram.putInt(ACTORS+12,0x80000000+actor(3)).putShort(target,(short)50);
        sample(false);
        sample(true);
        ram.putShort(MODE,(short)FIELD).putShort(0x8480e,(short)170);
        sample(false);
    }

    public static void main(String[] args) {
        BattleFrames stream=new BattleFrames();
        for (int n=1;n<=5;n++) stream.encounter(n==1?1:3,n);
    }
}
