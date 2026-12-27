package com.mistfall.legaia;

import java.io.File;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

/** JVM tests using only generated input and an isolated temporary directory. */
public final class StorageTest {
    private interface Operation { void run() throws IOException; }

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    private static void rejects(Operation op) {
        try { op.run(); }
        catch (IOException expected) { return; }
        throw new AssertionError("Expected a storage error");
    }

    private static byte[] card(int mark) {
        byte[] data = new byte[131072];
        data[0] = 'M';
        data[1] = 'C';
        int row = 15 * 128;
        data[row] = 0x51;
        data[row + 5] = 0x20;
        data[row + 8] = data[row + 9] = (byte)0xff;
        byte[] name = "BASCUS-94254PRO-02".getBytes(StandardCharsets.US_ASCII);
        System.arraycopy(name, 0, data, row + 10, name.length);
        data[15 * 8192] = 'S';
        data[15 * 8192 + 1] = 'C';
        data[data.length - 1] = (byte)mark;
        return data;
    }

    private static void contents(File file, byte[] expected) throws IOException {
        if (!Arrays.equals(Files.readAllBytes(file.toPath()), expected))
            throw new AssertionError("Wrong contents of " + file);
    }

    private static void persistence(File folder) throws IOException {
        File file = new File(folder, "Legaia.srm");
        File previous = new File(folder, "Legaia.srm.previous");
        CardStore store = new CardStore(file.getPath());
        check(store.load() == null);
        byte[] first = card(1), second = card(2), third = card(3), external = card(4);
        ByteBuffer ram = ByteBuffer.allocateDirect(first.length + 8);
        ram.position(8);
        ram.duplicate().put(first);
        store.sample(ram, 0, false);
        store.sample(ram, 2000, true);
        check(ram.position() == 8 && !file.exists());
        ram.duplicate().put(second);
        store.sample(ram, 2100, false);
        ram.duplicate().put(third);
        store.sample(ram, 2600, false);
        store.sample(ram, 3599, false);
        check(!file.exists());
        store.sample(ram, 3600, false);
        contents(file, third);
        check(!previous.exists());
        // Transient changes reverting to the saved bytes must not create a backup.
        store.sample(ByteBuffer.wrap(first), 3700, false);
        store.sample(ram, 5200, true);
        check(!previous.exists());
        store.sample(ByteBuffer.wrap(second), 5300, true);
        contents(file, second);
        contents(previous, third);
        CardStore reopened = new CardStore(file.getPath());
        check(Arrays.equals(second, reopened.load()));
        reopened.sample(ByteBuffer.wrap(first), 5500, true);
        contents(file, first);
        contents(previous, second);
        rejects(new Operation() { public void run() throws IOException { reopened.sample(null, 5600, true); } });
        rejects(new Operation() { public void run() throws IOException { reopened.sample(ByteBuffer.allocate(128), 5600, true); } });
        rejects(new Operation() { public void run() throws IOException { reopened.sample(ByteBuffer.allocate(131072), 5600, true); } });
        contents(file, first);
        contents(previous, second);
        Files.write(file.toPath(), external);
        rejects(new Operation() { public void run() throws IOException { reopened.sample(ByteBuffer.wrap(third), 5700, true); } });
        contents(file, external);
        contents(previous, second);
        Files.write(file.toPath(), new byte[17]);
        rejects(new Operation() { public void run() throws IOException { reopened.sample(ByteBuffer.wrap(third), 5800, true); } });
        rejects(new Operation() { public void run() throws IOException { new CardStore(file.getPath()).load(); } });
        contents(file, new byte[17]);
        Files.write(file.toPath(), new byte[131072]);
        rejects(new Operation() { public void run() throws IOException { new CardStore(file.getPath()).load(); } });
        contents(file, new byte[131072]);
        check(folder.list().length == 2);
    }

    private static void validate(File file, byte[] data, int type, boolean valid) throws IOException {
        Files.write(file.toPath(), data);
        if (valid) PlayerFiles.check(file, type);
        else rejects(new Operation() { public void run() throws IOException { PlayerFiles.check(file, type); } });
        contents(file, data);
    }

    private static void headers(File file) throws IOException {
        byte[] image = card(1);
        validate(file, image, PlayerFiles.CARD, true);
        validate(file, Arrays.copyOf(image, 131071), PlayerFiles.CARD, false);
        image[0] = 0;
        validate(file, image, PlayerFiles.CARD, false);
        image[0] = 'M';
        image[15 * 128] = (byte)0xa1;
        validate(file, image, PlayerFiles.CARD, false);
        image[15 * 128] = 0x51;
        image[15 * 128 + 11] = 'I';
        validate(file, image, PlayerFiles.CARD, false);
        byte[] rom = new byte[524288];
        validate(file, rom, PlayerFiles.BIOS, false);
        rom[0] = 1;
        validate(file, rom, PlayerFiles.BIOS, true);
        validate(file, Arrays.copyOf(rom, 524287), PlayerFiles.BIOS, false);

        // A synthetic big-endian v5 CD header suffices for the preflight checks.
        ByteBuffer chd = ByteBuffer.allocate(1024);
        chd.put("MComprHD".getBytes(StandardCharsets.US_ASCII));
        chd.putInt(124).putInt(5);
        chd.putLong(32, 2448L * 450).putLong(48, 128);
        chd.putInt(56, 2448 * 8).putInt(60, 2448);
        validate(file, chd.array(), PlayerFiles.GAME, true);
        validate(file, Arrays.copyOf(chd.array(), 123), PlayerFiles.GAME, false);
        for (int offset : new int[]{0, 8, 12, 32, 48, 56, 60}) {
            ByteBuffer bad = ByteBuffer.wrap(chd.array().clone());
            if (offset == 32 || offset == 48) bad.putLong(offset, 0);
            else bad.putInt(offset, offset == 12 ? 4 : offset == 60 ? 512 : 0);
            validate(file, bad.array(), PlayerFiles.GAME, false);
        }
        chd.putLong(48, chd.capacity());
        validate(file, chd.array(), PlayerFiles.GAME, false);
    }

    private static void scans(File folder) throws IOException {
        File root=new File(folder,"player");
        PlayerFiles files=new PlayerFiles(null,root);
        check(!files.hasScan());
        rejects(new Operation() { public void run() throws IOException { files.readScan(false); } });
        String first="filename,width,height,uploads,hits\nvram-write-c907ecc1d9338446926d9be322c2ce9a.png,8,8,1,0\n";
        files.saveScan(first,false);
        PlayerFiles reopened=new PlayerFiles(null,root);
        check(reopened.hasScan() && first.equals(reopened.readScan(false)));
        rejects(new Operation() { public void run() throws IOException { reopened.saveScan("",false); } });
        check(first.equals(reopened.readScan(false)));
        reopened.saveScan(first.replace(",1,0",",2,1"),false);
        check(files.readScan(false).endsWith(",2,1\n"));
        check(!files.hasCard() && !files.hasBios() && !files.ready());
        check(!files.hasActivity());
        files.saveScan("page report",true);
        check(reopened.hasActivity() && "page report".equals(reopened.readScan(true)));
        check(files.readScan(false).endsWith(",2,1\n"));
        Files.delete(new File(root,"texture-activity.csv").toPath());
        Files.delete(new File(root,"textures.csv").toPath());
        Files.delete(new File(root,"system").toPath());
        Files.delete(new File(root,"saves").toPath());
        Files.delete(root.toPath());
    }

    public static void main(String[] args) throws IOException {
        File folder = Files.createTempDirectory("mistfall-storage-").toFile();
        try {
            scans(folder);
            persistence(folder);
            headers(new File(folder, "candidate"));
            System.out.println("PASS scan and card persistence, backups, external changes and card/BIOS/CD CHD checks");
        } finally {
            for (File f : folder.listFiles()) Files.deleteIfExists(f.toPath());
            Files.delete(folder.toPath());
        }
    }
}
