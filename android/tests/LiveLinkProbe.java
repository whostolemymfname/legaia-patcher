package com.mistfall.legaia;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/** Synthetic memory, no game or external emulator. */
public final class LiveLinkProbe {
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        ByteBuffer ram = ByteBuffer.allocateDirect(2097152).order(ByteOrder.LITTLE_ENDIAN);
        check(LiveParty.read(ram, false).equals("loading"));
        ram.putShort(0x7b83c,(short)3).putInt(0x8459c,1223).put(0x84594,(byte)1);
        ram.put(0x84838,(byte)12).putShort(0x8480c,(short)329).putShort(0x8480e,(short)250);
        String field = LiveParty.read(ram, false);
        check(field.contains("\"gold\":1223") && field.contains("\"hp\":250"));
        ram.putShort(0x7b83c,(short)21).put(0x7bd10,(byte)1).put(0x7bd71,(byte)0xff);
        ram.putInt(0x7bd24,0x800eb654).put(0xeb654,(byte)1).put(0xeb655,(byte)1);
        ram.putInt(0x1c9370,0x800ec9e8).putInt(0x1c937c,0x800ed264);
        for (int b : new int[]{0xec9e8,0xed264})
            ram.putShort(b+0x14c,(short)113).putShort(b+0x14e,(short)329).putShort(b+0x170,(short)80);
        String battle = LiveParty.read(ram, true);
        check(battle.contains("\"paused\":true") && battle.contains("\"ap\":80") &&
              battle.contains("\"enemies\":[{\"hp\":113") && !battle.contains("\"hp\":250"));
        ram.putInt(0x1c937c,0x7fffffff);
        check(LiveParty.read(ram, false).equals("loading"));
        check(ram.position() == 0);
        System.out.println("PASS field, battle, paused, invalid actor and isolated buffer");
    }
}
