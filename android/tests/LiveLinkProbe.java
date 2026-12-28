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

    private static void learnedChecks(ByteBuffer ram) {
        int vahn=0x84708+0x185, noa=vahn+0x414;
        String fresh=LiveParty.read(ram,false);
        check(fresh.contains("\"learned\":[]"));
        ram.put(vahn,(byte)15);
        for (int i=0;i<15;i++) ram.put(vahn+1+i,(byte)i);
        check(LiveParty.read(ram,false).contains("\"learned\":[0,1,2,3,4,5,6,7,8,9,10,11,12,13,14]"));
        // A damaged list must leave HP and the rest of the snapshot intact.
        String unknown=fresh.replace(",\"learned\":[]","");
        ram.put(vahn,(byte)16);
        check(LiveParty.read(ram,false).equals(unknown));
        ram.put(vahn,(byte)2).put(vahn+2,(byte)0); // duplicate Miracle ID
        check(LiveParty.read(ram,false).equals(unknown));
        ram.put(vahn+2,(byte)15); // outside Vahn's list
        check(LiveParty.read(ram,false).equals(unknown));
        ram.put(vahn,(byte)0).put(0x84598,(byte)1);
        ram.put(noa,(byte)1).put(noa+1,(byte)16);
        String valid=LiveParty.read(ram,false);
        check(valid.contains("\"hero\":\"Noa\"") && valid.contains("\"learned\":[16]"));
        for (int id:new int[]{2,3,17,255}) {
            ram.put(noa+1,(byte)id);
            check(LiveParty.read(ram,false).equals(valid.replace(",\"learned\":[16]","")));
        }
        ram.put(noa,(byte)0).put(0x84598,(byte)0);
    }

    private static void rewardChecks() {
        check(LiveParty.results(null)==null && LiveParty.results(ByteBuffer.allocate(2))==null);
        ByteBuffer ram=ByteBuffer.allocate(2097152).order(ByteOrder.LITTLE_ENDIAN);
        ram.putShort(0x7b83c,(short)21).put(0x84594,(byte)1).putInt(0x84598,0x03020100);
        ram.putInt(0x84570,130000).putInt(0x8459c,539);
        ram.put(0x84838,(byte)1).putInt(0x84708,116).putInt(0x8470c,121);
        // No battle pointer is valid. Read only the persistent roster.
        check(LiveParty.results(ram)==null);
        ram.put(0x7bd71,(byte)255);
        check(LiveParty.results(ram)==null);
        ram.put(0x7bd71,(byte)254);
        check("loading".equals(LiveParty.read(ram,false)));
        check(LiveParty.results(ram).contains("\"level\":1,\"exp\":116"));
        ram.put(0x84838,(byte)2).putInt(0x84708,158).putInt(0x8459c,554);
        check(LiveParty.results(ram)==null); // Incomplete threshold update.
        ram.putInt(0x8470c,365).put(0x84708+0x185,(byte)1).put(0x84708+0x186,(byte)14);
        ByteBuffer readOnly=ram.asReadOnlyBuffer();
        readOnly.position(123);
        check(("{\"result\":true,\"frames\":130000,\"gold\":554,\"party\":["+
               "{\"hero\":\"Vahn\",\"level\":2,\"exp\":158,\"learned\":[14]}]}")
                .equals(LiveParty.results(readOnly)));
        check(readOnly.position()==123);
        ram.put(0x84594,(byte)3).putInt(0x84598,0x00000301);
        ram.put(0x84c4c,(byte)99).putInt(0x84b1c,9999999);
        String result=LiveParty.results(ram);
        check(result.contains("\"hero\":\"Noa\",\"level\":99,\"exp\":9999999"));
        check(result.contains("\"hero\":\"Vahn\"") && !result.contains("Gala"));
        ram.putInt(0x84b1c,10000000);
        check(LiveParty.results(ram)==null);
        ram.putInt(0x84b1c,9999999).put(0x84c4c,(byte)0);
        check(LiveParty.results(ram)==null);
        ram.put(0x84c4c,(byte)99).put(0x84599,(byte)1);
        check(LiveParty.results(ram)==null); // Duplicate roster ID.
        ram.put(0x84599,(byte)3).putShort(0x7b83c,(short)3);
        check(LiveParty.results(ram)==null); // Stale ready byte on the field.
    }

    private static void reportChecks() {
        ByteBuffer ram=ByteBuffer.allocate(2097152).order(ByteOrder.LITTLE_ENDIAN);
        check(LiveParty.evidence(null).contains("\"buffer\""));
        check(LiveParty.evidence(ByteBuffer.allocate(12)).contains("\"buffer\""));
        ram.limit(32);
        check(LiveParty.evidence(ram).contains("\"buffer\""));
        ram.clear();
        check(LiveParty.evidence(ram).equals("{\"mode\":0,\"error\":\"mode\"}"));

        ram.putShort(0x7b83c,(short)3).putInt(0x84570,2700).putInt(0x8459c,500);
        ram.put(0x84594,(byte)3).putInt(0x84598,0x03020100).put(0x8579c,(byte)4);
        ram.putInt(0x84708,68).putInt(0x8470c,121).put(0x84838,(byte)1);
        ram.putShort(0x8480c,(short)329).putShort(0x8480e,(short)250);
        ram.position(0x84708+0x2a7);
        ram.put("Player\0".getBytes(StandardCharsets.US_ASCII));
        scene(ram,"town01");
        String field=LiveParty.evidence(ram);
        check(field.contains("\"frames\":2700,\"gold\":500,\"flag225\":true,\"flag227\":false,\"opening\":true"));
        check(field.contains("\"rosterCount\":3,\"rosterIds\":[0,1,2],\"mask\":1"));
        check(field.contains("\"level\":1,\"hp\":250,\"maxHp\":329") && field.contains("\"exp\":68,\"nextExp\":121"));
        check(!field.contains("Player") && !field.contains("town01") && !field.contains("actors"));
        ram.put(0x84594,(byte)255);
        check(LiveParty.evidence(ram).contains("\"rosterIds\":[0,1,2,3],\"mask\":null,\"rosterError\""));

        int ctx=0xeb654;
        ram.putShort(0x7b83c,(short)21).putInt(0x7bd10,0x00020103);
        check(LiveParty.evidence(ram).contains("\"error\":\"setup\""));
        ram.put(0x7bd71,(byte)255).putInt(0x7bd24,0x800eb655); // unaligned
        check(LiveParty.evidence(ram).contains("\"error\":\"context\""));
        ram.putInt(0x7bd24,0x800eb654).put(ctx,(byte)3).put(ctx+1,(byte)255);
        check(LiveParty.evidence(ram).contains("\"error\":\"counts\""));
        ram.put(ctx+1,(byte)5).put(ctx+6,(byte)255).put(ctx+7,(byte)30).put(ctx+19,(byte)7);
        for (int i=0;i<8;i++) {
            int actor=0xec9e8+i*0x2d4;
            ram.putInt(0x1c9370+4*i,0x80000000+actor);
            ram.putShort(actor+0x14c,(short)(100+i)).putShort(actor+0x14e,(short)400);
            ram.putShort(actor+0x16e,(short)0x8800).putShort(actor+0x170,(short)200);
        }
        ram.putInt(0x1c9374,1).putShort(0xec9e8+0x14e,(short)90);
        ram.putInt(0x1c9348,0x80110000).putInt(0x110000,0x80110103);
        ram.putInt(0x1c934c,0x80120000).putInt(0x120000,0x801ffffd);
        ram.putInt(0x1c9350,0x80130000).putInt(0x130000,0x80130103);
        ram.position(0x110103);
        ram.put("Ash Ram\0".getBytes(StandardCharsets.US_ASCII));
        ByteBuffer input=ram.asReadOnlyBuffer();
        String battle=LiveParty.evidence(input);
        check(input.position()==ram.position() && battle.length()<2048);
        check(battle.contains("\"flow\":255,\"state\":30,\"active\":7,\"seats\":[3,1,2]"));
        check(battle.contains("\"ap\":200,\"error\":\"hp\"") && battle.contains("\"seat\":1,\"error\":\"actor\""));
        check(battle.contains("\"hp\":107,\"maxHp\":400,\"status\":34816"));
        check(!battle.contains("Ash Ram") && !battle.contains("Player"));
        for (String result:new String[]{"ok","pointer","label","record"})
            check(battle.contains("\"nameCheck\":\""+result+"\""));
    }

    public static void main(String[] args) {
        reportChecks();
        rewardChecks();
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
        learnedChecks(ram);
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
        ram.putInt(0x84708,116).putInt(0x8470c,121);
        String battle = LiveParty.read(ram, true);
        check(battle.contains("\"exp\":116") && !battle.contains("nextExp"));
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
        copy.position(0x110103);
        copy.put("^A Gimard\0".getBytes(StandardCharsets.US_ASCII));
        check(LiveParty.read(ram,false).contains("\"name\":\"Gimard\""));
        ram.put(0x110104,(byte)'Z');
        check(!LiveParty.read(ram,false).contains("\"name\""));
        int[] models=new int[8];
        ram.putInt(0xed264+0x230,0x80111000).putInt(0x111000,0x80000002)
           .putInt(0x111004,1).putInt(0x111008,1)
           .putInt(0x11101c,0x80111100).putInt(0x111020,1)
           .putInt(0x111100,0x00100001).put(0x111105,(byte)5)
           .putShort(0x11110a,(short)(487<<6)).putShort(0x11110e,(short)24);
        boolean[] idle={false};
        // The model slot remains valid in close-ups, even when there are no
        // enemy polygons to capture. Only the wide prompt should start a loop.
        for (int flow : new int[]{40,120,80,90,110,254,255}) {
            ram.put(ctx+6,(byte)flow);
            check(LiveParty.read(ram,false,models,idle).contains("\"modelSlot\":3") && !idle[0]);
        }
        ram.put(ctx+6,(byte)30);
        check(!LiveParty.read(ram,false,models,idle).contains("\"turn\"") && idle[0]);
        check(LiveParty.read(ram,false,models,idle).contains("\"modelSlot\":3") && models[3]==0xed264/4 && idle[0]);
        check(LiveParty.idleActor(ram,models[3]));
        check(!LiveParty.idleActor(ram,models[3]+1));
        check(!LiveParty.idleActor(null,models[3]));
        check(!LiveParty.idleActor(ByteBuffer.allocate(48),models[3]));
        ram.put(ctx+6,(byte)80);
        check(!LiveParty.idleActor(ram,models[3]));
        ram.put(ctx+6,(byte)30).put(ctx+1,(byte)2);
        check(!LiveParty.idleActor(ram,models[3]));
        ram.put(ctx+1,(byte)1).put(0x7bd71,(byte)254);
        check(!LiveParty.idleActor(ram,models[3]));
        ram.put(0x7bd71,(byte)255).putInt(0x7bd24,0x80700000);
        check(!LiveParty.idleActor(ram,models[3]));
        ram.putInt(0x7bd24,0x800eb654);
        LiveParty.read(ram,true,models,idle);
        check(!idle[0]);
        ram.putShort(0xed264+0x14c,(short)0);
        check(!LiveParty.idleActor(ram,models[3]));
        LiveParty.read(ram,false,models,idle);
        check(!idle[0]);
        ram.putShort(0xed264+0x14c,(short)113).put(ctx+19,(byte)3).put(ctx+7,(byte)255);
        LiveParty.read(ram,false,models,idle);
        check(idle[0]); // The previous actor is irrelevant at Begin/Run.
        ram.putShort(0xed264+0x16e,(short)4);
        check(!LiveParty.idleActor(ram,models[3]));
        LiveParty.read(ram,false,models,idle);
        check(!idle[0]);
        ram.putShort(0xed264+0x16e,(short)0x8800);
        ram.put(ctx+19,(byte)0).putShort(0xec9e8+0x16e,(short)4);
        LiveParty.read(ram,false,models,idle);
        check(!idle[0]);
        ram.putShort(0xec9e8+0x16e,(short)0x402).put(ctx+1,(byte)2).putInt(0x1c9380,0x800ed264);
        check(LiveParty.read(ram,false,models,idle).contains("modelSlot") && !idle[0]);
        ram.put(ctx+1,(byte)1);
        ram.putInt(0x111004,0);
        check(!LiveParty.read(ram,false,models,idle).contains("modelSlot") && !idle[0]);
        idle[0]=true;
        check("loading".equals(LiveParty.read(null,false,models,idle)) && !idle[0]);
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
        System.out.println("PASS prologue, party, seats, guest, battle, idle capture gate, rewards, invalid pointers and report evidence");
    }
}
