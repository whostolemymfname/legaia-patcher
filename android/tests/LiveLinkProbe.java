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
        // The cumulative amount, threshold and level start are independent.
        ram.putInt(0x84708,68).putInt(0x8470c,121);
        check(LiveParty.read(ram,false).contains("\"exp\":68,\"nextExp\":121,\"levelExp\":0"));
        ram.putInt(0x84708,244).putInt(0x8470c,365).put(0x84838,(byte)2);
        check(LiveParty.read(ram,false).contains("\"exp\":244,\"nextExp\":365,\"levelExp\":121"));
        ram.putInt(0x8470c,400);
        check(!LiveParty.read(ram,false).contains("\"levelExp\""));
        ram.putInt(0x8470c,244);
        check(!LiveParty.read(ram,false).contains("\"nextExp\""));
        ram.putInt(0x8470c,0).put(0x84838,(byte)99);
        check(LiveParty.read(ram,false).contains("\"exp\":244}"));
        ram.put(0x84838,(byte)1).putInt(0x84708,0);
        scene(ram,"map01");
        party(ram,"Vahn");
        ram.put(0x84594,(byte)2);
        party(ram,"VahnNoa");
        ram.put(0x84594,(byte)3);
        party(ram,"VahnNoaGala");
        ram.putShort(0x70a2c+40,(short)125).putShort(0x70a2c+80,(short)251);
        ram.putInt(0x84b1c,242).putInt(0x84b20,336).put(0x84c4c,(byte)2);
        ram.putInt(0x84f30,282).putInt(0x84f34,394).put(0x85060,(byte)2);
        String curve=LiveParty.read(ram,false);
        check(curve.contains("\"exp\":242,\"nextExp\":336,\"levelExp\":102"));
        check(curve.contains("\"exp\":282,\"nextExp\":394,\"levelExp\":140"));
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
        int ctx=0xeb654;
        ram.putInt(0x1c9348,0x80110000).putInt(0x110000,0x80110103);
        ByteBuffer copy=ram.duplicate();
        copy.position(0x110103);
        copy.put("Ash Ram\0".getBytes(StandardCharsets.US_ASCII));
        ram.put(ctx+6,(byte)0x50).put(ctx+19,(byte)0).putShort(0xec9e8+0x16e,(short)0x402);
        ram.putShort(0xed264+0x16e,(short)0x8800);
        String selecting=LiveParty.read(ram,false);
        check(selecting.contains("\"status\":1026,\"turn\":\"command\""));
        check(selecting.contains("\"name\":\"Ash Ram\",\"status\":2048"));
        ram.put(ctx+19,(byte)3);
        check(!LiveParty.read(ram,false).contains("\"turn\"")); // Enemy never receives commands
        ram.put(ctx+6,(byte)0xff).put(ctx+7,(byte)0x1e);
        check(LiveParty.read(ram,false).contains("\"status\":2048,\"turn\":\"action\""));
        ram.put(ctx+7,(byte)0x50);
        check(!LiveParty.read(ram,false).contains("\"turn\""));
        ram.put(ctx+7,(byte)0x28).putShort(0xed264+0x16e,(short)4);
        check(!LiveParty.read(ram,false).contains("\"turn\""));
        ram.put(ctx+6,(byte)0x1e).putShort(0xed264+0x16e,(short)0);
        check(!LiveParty.read(ram,false).contains("\"turn\""));
        ram.put(0x110104,(byte)'"');
        check(!LiveParty.read(ram,false).contains("\"name\""));
        ram.putInt(0x110000,0x801ffffd);
        check(!LiveParty.read(ram,false).contains("\"name\""));
        ram.putInt(0x1c9348,1);
        party(ram,"Vahn");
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
