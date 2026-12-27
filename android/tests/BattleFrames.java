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
        sample(false);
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
