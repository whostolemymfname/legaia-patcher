package com.mistfall.legaia;

import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * RetroArch Network Control Interface client for SCUS-94254.
 * Only local GET_STATUS and read requests. No arbitrary bridge arguments.
 * See COMPANION.md for the source layouts and preview limitations.
 */
final class LiveParty {
    private static final String[] HERO = {"Vahn","Noa","Gala"};
    private static final int MODE = 0x7b83c, FIELD = 3, BATTLE = 0x15;
    private static final int RECORD = 0x84708, STRIDE = 0x414, ACTORS = 0x1c9370;
    private final DatagramSocket socket;
    private final byte[] buffer = new byte[2048];

    private LiveParty(DatagramSocket s) { socket = s; }

    static String poll() {
        try (DatagramSocket s = new DatagramSocket()) {
            s.connect(InetAddress.getByAddress(new byte[]{127,0,0,1}), 55355);
            s.setSoTimeout(450);
            return new LiveParty(s).snapshot();
        } catch (BadData e) {
            return e.getMessage();
        } catch (IOException | RuntimeException e) {
            return "offline";
        }
    }

    private static final class BadData extends IOException {
        BadData(String code) { super(code); }
    }

    private String ask(String command) throws IOException {
        byte[] bytes = (command + "\n").getBytes(StandardCharsets.US_ASCII);
        socket.send(new DatagramPacket(bytes, bytes.length));
        DatagramPacket packet = new DatagramPacket(buffer, buffer.length);
        socket.receive(packet);
        if (packet.getLength() == buffer.length) throw new BadData("protocol");
        return new String(buffer, 0, packet.getLength(), StandardCharsets.US_ASCII).trim();
    }

    private byte[] read(int address, int size) throws IOException {
        if (address < 0 || address + size > 0x200000 || size < 1 || size > 128)
            throw new BadData("loading");
        String hex = Integer.toHexString(address);
        String[] parts = ask("READ_CORE_MEMORY " + hex + " " + size).split("\\s+");
        if (parts.length != size + 2 || !"READ_CORE_MEMORY".equals(parts[0])
                || !hex.equalsIgnoreCase(parts[1]) || "-1".equals(parts[2]))
            throw new BadData("protocol");
        byte[] data = new byte[size];
        for (int i = 0; i < size; ++i) {
            String pair = parts[i+2];
            if (pair.length() != 2) throw new BadData("protocol");
            int hi = Character.digit(pair.charAt(0),16), lo = Character.digit(pair.charAt(1),16);
            if (hi < 0 || lo < 0) throw new BadData("protocol");
            data[i] = (byte)(hi*16+lo);
        }
        return data;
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
            throw new BadData("loading");
        return (int)(p - 0x80000000L);
    }
    private static String health(int hp, int max) throws BadData {
        if (max == 0 || hp > max) throw new BadData("loading");
        return "\"hp\":" + hp + ",\"maxHp\":" + max;
    }

    // Numeric and constant fields only. No network text crosses the WebView bridge.
    private String snapshot() throws IOException {
        String status = ask("GET_STATUS").toLowerCase(Locale.ROOT);
        boolean paused = status.startsWith("get_status paused ");
        if (!paused && !status.startsWith("get_status playing ")) return "noGame";
        int comma = status.indexOf(',');
        if (comma < 0) return "noGame";
        String platform = status.substring(0,comma);
        String title = status.substring(comma+1).replaceAll("[^a-z0-9]","");
        if (!(platform.endsWith(" playstation") || platform.endsWith(" psx")
                || platform.endsWith(" swanstation") || platform.endsWith(" pcsx-rearmed")
                || platform.contains("beetle psx")) || (!title.contains("legaia")
                && !title.contains("scus94254")) || title.contains("japan")
                || title.contains("europe")) return "wrongGame";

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
        // Discard any sample straddling a field transition or battle teardown.
        if (battle && (heap(read(0x7bd24,4),0) != context || read(0x7bd71,1)[0] != -1)) return "loading";
        if (u16(read(MODE,2),0) != mode) return "loading";
        return json.append("]}").toString();
    }
}
