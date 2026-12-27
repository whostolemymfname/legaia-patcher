package com.mistfall.legaia;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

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

    private boolean storyFlag(int id) throws BadData {
        return (read(0x85758 + (id >> 3), 1)[0] & (0x80 >> (id & 7))) != 0;
    }

    // FUN_80034A6C seeds count 3 and IDs 0,1,2 before the opening scripts
    // establish the real party. All three records already have valid stats.
    // See legend-of-legaia-re docs/formats/new-game-table.md and
    // docs/subsystems/cutscene/opening.md. map01 is also used on later visits.
    private boolean opening() throws BadData {
        byte[] name = read(0x84548, 16);
        int n = 0;
        while (n < name.length && name[n] != 0) ++n;
        String scene = new String(name, 0, n, StandardCharsets.US_ASCII);
        if ("map01".equals(scene)) return !storyFlag(0x225); // Rim Elm arrival
        if ("town01".equals(scene)) return !storyFlag(0x227); // Vahn's house event
        return "opdeene".equals(scene) || "opstati".equals(scene) || "opurud".equals(scene);
    }

    // The count at 0x80084594 bounds the list at 0x80084598. Do not infer
    // membership from level, current HP or equipment.
    private int rosterMask(byte[] field) throws BadData {
        int count = field[0x24] & 255;
        if (count < 1 || count > 4) throw new BadData();
        int mask = 0;
        for (int slot = 0; slot < count; slot++) {
            int id = field[0x28 + slot] & 255;
            if (id > 3 || (mask & (1 << id)) != 0) throw new BadData();
            mask |= 1 << id;
        }
        if (count == 3 && field[0x28] == 0 && field[0x29] == 1 && field[0x2a] == 2
                && opening()) return 1; // Vahn alone during the seeded prologue
        return mask;
    }

    private String snapshot(boolean paused) throws BadData {
        int mode = u16(read(MODE,2),0);
        boolean battle = mode == BATTLE;
        if (mode != FIELD && !battle) return "loading";
        byte[] field = read(0x84570,48);
        int present = rosterMask(field);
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
            if (count < 1 || count > 3 || monsters < 1 || monsters > 5) return "loading";
            pointers = read(ACTORS,32);
        }
        // New Game initializes 0x8008459C to 500 before the opening scripts
        // finish. On the US opening, the in-game menu reads 0 G at this point.
        // Correct only that seeded value, without ever changing RAM or the card.
        long gold = u32(field,0x2c);
        if (!battle && present == 1 && gold == 500 && opening()) gold = 0;
        StringBuilder json = new StringBuilder("{\"battle\":").append(battle)
                .append(",\"paused\":").append(paused)
                .append(",\"frames\":").append(u32(field,0))
                .append(",\"gold\":").append(gold).append(",\"party\":[");
        int added = 0;
        // Battle setup may seed all three default seat IDs (FUN_80055B20).
        // Respect the combatant count and the field roster before following a
        // pointer. Keep the original seat index so reorders still map to the
        // correct gauges. Monster records always start at seat 3.
        for (int seat = 0; seat < count; ++seat) {
            int id = battle ? seats[seat]-1 : field[0x28+seat];
            // One-based battle ID 4 is the AI guest, outside the three Arts lists.
            if (id == 3 || (battle && id == -1)) continue;
            if (id < 0 || id > 2 || (used & (1<<id)) != 0) return "loading";
            if ((present & (1 << id)) == 0) continue;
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
        if (added == 0) return "loading";
        json.append("],\"enemies\":[");
        for (int i = 0; i < monsters; ++i) {
            byte[] stats = read(heap(pointers, (i+3)*4)+0x14c,4);
            if (i > 0) json.append(',');
            json.append('{').append(health(u16(stats,0),u16(stats,2))).append('}');
        }
        return json.append("]}").toString();
    }
}
