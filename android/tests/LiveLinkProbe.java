package com.mistfall.legaia;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/** Synthetic US memory, no retail files or external emulator. */
public final class LiveLinkProbe {
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    private static void scene(ByteBuffer ram, String name) {
        ByteBuffer copy = ram.duplicate();
        copy.position(0x84548);
        copy.put((name+"\0").getBytes(StandardCharsets.US_ASCII));
    }
    private static void party(ByteBuffer ram, String expected) {
        String actual = LiveParty.read(ram, false);
        if (!actual.startsWith("{")) throw new AssertionError(actual);
        StringBuilder names = new StringBuilder();
        for (String member : actual.split("\"hero\":\"")) {
            if (member.startsWith("{")) continue;
            names.append(member,0,member.indexOf('"'));
        }
        if (!expected.equals(names.toString())) throw new AssertionError(actual);
    }
    public static void main(String[] args) {
        ByteBuffer ram = ByteBuffer.allocateDirect(2097152).order(ByteOrder.LITTLE_ENDIAN);
        check(LiveParty.read(ram, false).equals("loading"));
        ram.putShort(0x7b83c,(short)3).putInt(0x8459c,500).put(0x84594,(byte)3);
        ram.putInt(0x84598,0x03020100);
        for (int i=0; i<4; i++) {
            int base = 0x8480c + i*0x414;
            ram.put(base+44,(byte)1).putShort(base,(short)329).putShort(base+2,(short)250);
        }
        for (String opening : new String[]{"opdeene","opstati","opurud","map01","town01"}) {
            scene(ram, opening);
            party(ram,"Vahn");
            check(LiveParty.read(ram,false).contains("\"gold\":0,"));
            check(ram.getInt(0x8459c)==500);
        }
        // The town opening sets flag 0x225 on entry, before the house event.
        ram.put(0x8579c,(byte)4);
        party(ram,"Vahn");
        ram.put(0x84594,(byte)1);
        check(LiveParty.read(ram,false).contains("\"gold\":0,"));
        ram.putInt(0x8459c,501);
        check(LiveParty.read(ram,false).contains("\"gold\":501,"));
        ram.put(0x8579c,(byte)5).putInt(0x8459c,500); // house event completed
        check(LiveParty.read(ram,false).contains("\"gold\":500,"));
        ram.putInt(0x8459c,1223);
        String field = LiveParty.read(ram, false);
        check(field.contains("\"gold\":1223") && field.contains("\"hp\":250"));
        scene(ram,"map01");
        party(ram,"Vahn");
        ram.put(0x84594,(byte)2);
        party(ram,"VahnNoa");
        ram.put(0x84594,(byte)3);
        party(ram,"VahnNoaGala");
        ram.putInt(0x84598,0x03010002);
        party(ram,"GalaVahnNoa");
        ram.put(0x84599,(byte)2);
        check(LiveParty.read(ram,false).equals("loading"));
        // Preserve the pre-filled tail and default seats of the battle setup.
        ram.putInt(0x84598,0x03020100).put(0x84594,(byte)1);
        ram.putShort(0x7b83c,(short)21).putInt(0x7bd10,0x00030201).put(0x7bd71,(byte)0xff);
        ram.putInt(0x7bd24,0x800eb654).put(0xeb654,(byte)1).put(0xeb655,(byte)1);
        ram.putInt(0x1c9370,0x800ec9e8).putInt(0x1c937c,0x800ed264);
        for (int b : new int[]{0xec9e8,0xed264})
            ram.putShort(b+0x14c,(short)113).putShort(b+0x14e,(short)329).putShort(b+0x170,(short)80);
        party(ram,"Vahn");
        ram.put(0xeb654,(byte)3);
        party(ram,"Vahn");
        ram.put(0xeb654,(byte)1);
        String battle = LiveParty.read(ram, true);
        check(battle.contains("\"paused\":true") && battle.contains("\"ap\":80") &&
              battle.contains("\"enemies\":[{\"hp\":113") && !battle.contains("\"hp\":250"));
        ram.put(0x84598,(byte)1).put(0xeb654,(byte)2).putInt(0x7bd10,0x00000402);
        party(ram,"Noa"); // Terra is an AI guest, not a second hero.
        ram.put(0x84594,(byte)2).putInt(0x84598,0x00000200).putInt(0x7bd10,0x00000103);
        ram.putInt(0x1c9374,0x800ece00).putShort(0xecf4c,(short)178).putShort(0xecf4e,(short)200);
        party(ram,"GalaVahn");
        check(LiveParty.read(ram,false).contains("\"hero\":\"Vahn\",\"level\":1,\"hp\":178"));
        ram.putInt(0x1c937c,0x7fffffff);
        check(LiveParty.read(ram, false).equals("loading"));
        check(ram.position() == 0);
        System.out.println("PASS prologue, field party, joins, seat order, guest, battle and invalid pointers");
    }
}
