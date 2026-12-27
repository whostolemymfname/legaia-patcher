package com.mistfall.legaia;

import java.io.IOException;
import java.util.Objects;

/** JVM regression tests for the managed cheat file. No Android SDK or device required. */
public final class ManagedProfileTest {
    private static final String OFF = "; Mistfall managed SCUS-94254 v1\n";
    private static final String PREFIX = OFF + "[Mistfall\\Active profile]\n"
            + "Type = Gameshark\nActivation = EndFrame\n";
    private static final String RESTORED = PREFIX + "8004F0C0 0000\n8004F0E0 0000\n";
    private static final String EXPLORER = PREFIX + "8004F0C0 3021\n8004F0E0 0000\n3007B5F8 0003\n";

    private static void equal(Object expected, Object actual) {
        if (!Objects.equals(expected, actual))
            throw new AssertionError("Expected " + expected + ", got " + actual);
    }

    private enum Fault { NONE, TRUNCATE, THROW, DENIED }

    private static final class Disk implements ManagedProfile.Storage {
        String file, saved;
        int writes, removals;
        boolean created, rejectRemoval, rejectRemember;
        Fault next = Fault.NONE, rollback = Fault.NONE;

        Disk(String existing, String lastWritten) {
            file = existing;
            saved = lastWritten;
        }

        @Override public String previous() { return saved; }
        @Override public String read() { return file; }

        @Override public void write(String content, boolean create) throws IOException {
            equal(file == null, create);
            created = create;
            writes++;
            Fault fault = next;
            next = rollback;
            file = fault == Fault.NONE ? content : content.substring(0, content.length() / 2);
            if (fault == Fault.THROW) throw new IOException("Simulated partial write");
            if (fault == Fault.DENIED) throw new SecurityException("Access revoked during write");
        }

        @Override public void remember(String content) throws IOException {
            equal(file, content);
            if (rejectRemember) throw new IOException("Settings unavailable");
            saved = content;
        }

        @Override public void discardCreated() throws IOException {
            if (!created) throw new AssertionError("Attempted to delete an existing file");
            removals++;
            if (rejectRemoval) throw new IOException("Could not delete");
            file = null;
        }

        void apply(String text, String result) throws IOException {
            equal(result, ManagedProfile.update(this, text));
        }
    }

    private static void lifecycle() throws IOException {
        equal("SCUS-94254-Mistfall.cht", ManagedProfile.NAME);
        Disk d = new Disk(null, null);
        d.apply(OFF, "cleared");
        equal(null, d.file);
        equal(0, d.writes);
        d.apply(EXPLORER, "applied");
        d.apply(EXPLORER, "applied");
        equal(1, d.writes);
        equal(EXPLORER, d.file);
        d.apply(RESTORED, "applied");
        equal(RESTORED, d.file);
        equal(RESTORED, d.saved);
        d.apply(OFF, "cleared");
        d.apply(OFF, "cleared");
        equal(3, d.writes);
        equal(OFF, d.file);
        equal(OFF, d.saved);
        d.apply(EXPLORER, "applied");
        equal(EXPLORER, d.file);
        equal(0, d.removals);
    }

    private static void ownership() throws IOException {
        String foreign = "[My custom code]\n8004F0C0 0000\n";
        for (String old : new String[]{"", foreign, RESTORED + foreign, EXPLORER}) {
            Disk d = new Disk(old, RESTORED);
            String result = old.equals(EXPLORER) ? "edited" : "occupied";
            d.apply(RESTORED, result);
            d.apply(OFF, result);
            equal(old, d.file);
            equal(RESTORED, d.saved);
            equal(0, d.writes);
            equal(0, d.removals);
        }
        Disk imported = new Disk(RESTORED, null);
        imported.apply(EXPLORER, "edited");
        imported.apply(RESTORED, "applied");
        equal(0, imported.writes);
        equal(RESTORED, imported.saved);

        Disk d = new Disk(RESTORED, RESTORED);
        for (String text : new String[]{null, "", foreign, EXPLORER + foreign, EXPLORER + "\0\n",
                PREFIX + new String(new char[ManagedProfile.LIMIT]).replace('\0', 'a') + "\n"})
            d.apply(text, "invalid");
        equal(0, d.writes);
        equal(RESTORED, d.file);
    }

    private static void recovery() throws IOException {
        for (Fault fault : new Fault[]{Fault.TRUNCATE, Fault.THROW, Fault.DENIED}) {
            Disk fresh = new Disk(null, null);
            fresh.next = fault;
            fresh.apply(EXPLORER, "failed");
            equal(null, fresh.file);
            equal(null, fresh.saved);
            equal(1, fresh.removals);

            for (String next : new String[]{RESTORED, OFF}) {
                Disk d = new Disk(EXPLORER, EXPLORER);
                d.next = fault;
                d.apply(next, "failed");
                equal(2, d.writes);
                equal(0, d.removals);
                equal(EXPLORER, d.file);
                equal(EXPLORER, d.saved);
                d.apply(next, next.equals(OFF) ? "cleared" : "applied");
            }
        }
        Disk prefsFailure = new Disk(RESTORED, RESTORED);
        prefsFailure.rejectRemember = true;
        prefsFailure.apply(EXPLORER, "failed");
        equal(RESTORED, prefsFailure.file);
        for (Fault fault : new Fault[]{Fault.TRUNCATE, Fault.THROW}) {
            Disk d = new Disk(RESTORED, RESTORED);
            d.next = Fault.THROW;
            d.rollback = fault;
            d.apply(EXPLORER, "recovery");
            equal(RESTORED, d.saved);
            equal(0, d.removals);
        }
        Disk orphan = new Disk(null, null);
        orphan.next = Fault.THROW;
        orphan.rejectRemoval = true;
        orphan.apply(EXPLORER, "recovery");
    }

    public static void main(String[] args) throws IOException {
        lifecycle();
        ownership();
        recovery();
        System.out.println("PASS managed profile lifecycle, ownership, failed writes and rollback");
    }
}
