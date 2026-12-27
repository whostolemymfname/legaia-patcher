package com.mistfall.legaia;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;

/** Keep the last complete on-disk card until the next one has settled and synced. */
final class CardStore {
    private final File target;
    private final byte[] snapshot = new byte[131072];
    private byte[] saved, pending;
    private long changed;

    CardStore(String name) { target = new File(name); }

    byte[] load() throws IOException {
        if (target.exists()) {
            if (target.length() != snapshot.length) throw new IOException("Card has an unexpected size.");
            saved = Files.readAllBytes(target.toPath());
            if (!valid(saved)) throw new IOException("Could not recognize the memory card. Your file was kept.");
        }
        return saved;
    }

    private static boolean valid(byte[] data) {
        return data.length == 131072 && data[0] == 'M' && data[1] == 'C';
    }

    void sample(ByteBuffer ram, long time, boolean flush) throws IOException {
        if (ram == null || ram.remaining() != snapshot.length)
            throw new IOException("SwanStation lost the memory card.");
        ram.duplicate().get(snapshot);
        // Do not commit a blank new card merely because the game was launched.
        if (saved == null) { saved = snapshot.clone(); return; }
        if (Arrays.equals(saved, snapshot)) { pending = null; return; }
        if (!Arrays.equals(pending, snapshot)) { pending = snapshot.clone(); changed = time; }
        if (!flush && time - changed < 1000) return;
        if (!valid(pending)) throw new IOException("Incomplete memory card. Last disk copy kept.");
        if (target.exists()) {
            if (target.length() != saved.length || !Arrays.equals(saved, Files.readAllBytes(target.toPath())))
                throw new IOException("Memory card changed outside this session. Existing file kept.");
            commit(new File(target.getPath()+".previous"),saved);
        }
        commit(target,pending);
        saved = pending;
        pending = null;
    }

    private static void commit(File destination, byte[] data) throws IOException {
        File temp = File.createTempFile("card-", ".tmp",destination.getParentFile());
        try {
            try (FileOutputStream stream = new FileOutputStream(temp)) {
                stream.write(data);
                stream.getFD().sync();
            }
            Files.move(temp.toPath(),destination.toPath(), StandardCopyOption.ATOMIC_MOVE,
                    StandardCopyOption.REPLACE_EXISTING);
        } finally { temp.delete(); }
    }
}
