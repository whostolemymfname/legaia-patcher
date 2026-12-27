package com.mistfall.legaia;

import java.nio.ByteBuffer;

/** Runs between frames on the emulation thread. No memory reference escapes a read. */
final class LiveParty {
    private static final String[] HERO = {"Vahn","Noa","Gala"};
    private static final int MODE = 0x7b83c, FIELD = 3, BATTLE = 0x15;
    private static final int RECORD = 0x84708, STRIDE = 0x414, ACTORS = 0x1c9370;
    private final ByteBuffer ram;
    private LiveParty(ByteBuffer ram) { this.ram = ram; }
    private static class BadData extends Exception {}

    static String read(ByteBuffer memory, boolean paused) {
        if (memory == null || memory.capacity() != 2097152) return "loading";
        try { return new LiveParty(memory.duplicate()).snapshot(paused); }
        catch (BadData ex) { return "loading"; }
    }

    private byte[] read(int address, int length) throws BadData {
        if (address < 0 || address > ram.limit()-length) throw new BadData();
        byte[] part = new byte[length];
        ram.position(address);
        ram.get(part);
        return part;
    }

    private static int u16(byte[] b, int pos) {
        return (b[pos]&255) | ((b[pos+1]&255)<<8);
    }
    private static long u32(byte[] b, int pos) {
        return u16(b,pos) | ((long)u16(b,pos+2)<<16);
    }
    private static int heap(byte[] b, int pos) throws BadData {
        long p = u32(b,pos);
        if (p < 0x80091800L || p > 0x801c5d2cL || (p & 3) != 0)
            throw new BadData();
        return (int)(p - 0x80000000L);
    }
    private static String health(int hp, int max) throws BadData {
        if (max == 0 || hp > max) throw new BadData();
        return "\"hp\":" + hp + ",\"maxHp\":" + max;
    }

    private String snapshot(boolean paused) throws BadData {
        int mode = u16(read(MODE,2),0);
        boolean battle = mode == BATTLE;
        if (mode != FIELD && !battle) return "loading";
        byte[] field = read(0x84570,48);
        int count = field[0x24], used = 0;
        byte[] seats = null, pointers = null;
        int monsters = 0, context = 0;
        if (battle) {
            seats = read(0x7bd10, 0x62);
            if ((seats[0x61]&255) != 0xff) return "loading";
            context = heap(seats,0x14);
            byte[] groups = read(context,2);
            count = groups[0];
            monsters = groups[1];
            if (monsters < 1 || monsters > 5) return "loading";
            pointers = read(ACTORS,32);
        }
        if (count < 1 || count > 3) return "loading";
        StringBuilder json = new StringBuilder("{\"battle\":").append(battle)
                .append(",\"paused\":").append(paused)
                .append(",\"frames\":").append(u32(field,0))
                .append(",\"gold\":").append(u32(field,0x2c)).append(",\"party\":[");
        int added = 0;
        for (int seat = 0; seat < (battle ? 3 : count); ++seat) {
            int id = battle ? seats[seat]-1 : field[0x28+seat];
            // Battle seat 4 means an AI guest, outside the three Arts lists.
            if (battle && (id == -1 || id == 3)) continue;
            if (id < 0 || id > 2 || (used & (1<<id)) != 0) return "loading";
            used |= 1<<id;
            byte[] record = read(RECORD+STRIDE*id+0x104,45);
            int level = record[44]&255;
            if (level < 1 || level > 99) return "loading";
            byte[] stats = battle ? read(heap(pointers,4*seat)+0x14c,38) : record;
            int hp = u16(stats,battle ? 0 : 2), max = u16(stats,battle ? 2 : 0);
            int mp = u16(stats,battle ? 4 : 6), mpMax = u16(stats,battle ? 6 : 4);
            int ap = u16(stats,battle ? 36 : 10);
            if (added++ != 0) json.append(',');
            json.append("{\"hero\":\"").append(HERO[id]).append("\",\"level\":")
                    .append(level).append(',').append(health(hp,max))
                    .append(",\"mp\":").append(mp).append(",\"maxMp\":").append(mpMax);
            if (ap <= 100) json.append(",\"ap\":").append(ap);
            json.append("}");
        }
        if (added == 0 || added > count) return "loading";
        json.append("],\"enemies\":[");
        for (int i = 0; i < monsters; ++i) {
            byte[] stats = read(heap(pointers, (i+3)*4)+0x14c,4);
            if (i > 0) json.append(',');
            json.append('{').append(health(u16(stats,0),u16(stats,2))).append('}');
        }
        return json.append("]}").toString();
    }
}
