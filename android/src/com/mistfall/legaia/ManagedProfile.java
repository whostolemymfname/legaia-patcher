package com.mistfall.legaia;

import java.io.IOException;

/** A single, serial-prefixed sidecar. Never merge into the player's own cheat list. */
final class ManagedProfile {
    static final String NAME = "SCUS-94254-Mistfall.cht";
    static final String EMPTY = "; Mistfall managed SCUS-94254 v1\n";
    static final String HEADER = EMPTY + "[Mistfall\\Active profile]\n";
    static final int LIMIT = 128 * 1024;

    interface Storage {
        String read() throws IOException;  // null if absent
        void write(String content, boolean create) throws IOException;
        void discardCreated() throws IOException;
        String previous();
        void remember(String content) throws IOException;
    }

    private static boolean valid(String text) {
        if (EMPTY.equals(text)) return true;
        return text != null && text.length() <= LIMIT && text.startsWith(HEADER)
                && text.indexOf('[', HEADER.length()) == -1 && text.endsWith("\n")
                && text.indexOf('\0') == -1;
    }

    static String update(Storage disk, String text) throws IOException {
        if (!valid(text)) return "invalid";
        String old = disk.read();
        if (old != null) {
            if (!valid(old)) return "occupied";
            if (!old.equals(disk.previous()) && !old.equals(text)) return "edited";
        }
        boolean clear = EMPTY.equals(text);
        if (old == null && clear) return "cleared";
        if (text.equals(old)) {
            disk.remember(text);
            return clear ? "cleared" : "applied";
        }
        try {
            disk.write(text, old == null);
            if (!text.equals(disk.read())) throw new IOException("Write did not match");
            disk.remember(text);
            return clear ? "cleared" : "applied";
        } catch (IOException | RuntimeException ex) {
            // A document provider can fail or return a truncated stream after opening for write.
            try {
                if (old == null) {
                    disk.discardCreated();
                } else {
                    disk.write(old, false);
                    if (!old.equals(disk.read())) return "recovery";
                }
                return "failed";
            } catch (IOException | RuntimeException rollbackFailure) {
                return "recovery";
            }
        }
    }
}
