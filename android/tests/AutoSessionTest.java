package com.mistfall.legaia;

import java.io.File;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayDeque;
import java.util.concurrent.Executor;

/** Exercise job cancellation, frame pacing, fallback and reuse without Android or a real game. */
public final class AutoSessionTest {
    private static final String ID="3d1e7070e26f1910fb5c3160d29c6718";

    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }

    private static final class Engine implements AutoSession.Renderer, Executor {
        boolean active,primed;
        int submit,requests,skipped;
        byte[] record;
        final ArrayDeque<Runnable> jobs=new ArrayDeque<>();
        @Override public void execute(Runnable task) { jobs.add(task); }
        @Override public void enable(boolean on) { active=on;primed=true; }
        @Override public byte[] candidate() {
            check(active);
            requests++;
            return record;
        }
        @Override public boolean submit(String id,int[] pixels) {
            check(active && id.length()==32);
            if (pixels==null) skipped++;
            else check(pixels.length==1048576 && id.equals(ID));
            submit++;
            return true;
        }
        @Override public int[] stats() { return new int[]{9,2,-1,4,3}; }
    }

    private static byte[] page(String id,int color) {
        ByteBuffer record=ByteBuffer.allocate(131120).order(ByteOrder.LITTLE_ENDIAN);
        record.put(id.getBytes(StandardCharsets.US_ASCII));
        record.putInt(512).putInt(0).putInt(4).putInt(999);
        while (record.hasRemaining()) record.putShort((short)color);
        return record.array();
    }

    public static void main(String[] args) throws Exception {
        File root=Files.createTempDirectory("auto-session").toFile();
        AutoLibrary library=new AutoLibrary(root);
        try {
            Engine engine=new Engine();
            engine.record=page(ID,0x36db);
            AutoSession session=new AutoSession(library,engine,engine);
            session.configure(false);
            session.poll(0,false);
            check(engine.primed && !engine.active && engine.requests==0);
            session.configure(true);
            session.poll(5,false);
            session.poll(99,false);
            session.poll(200,false);
            check(engine.requests==1 && engine.jobs.size()==1 && engine.submit==0);
            engine.jobs.remove().run();
            session.poll(220,false);
            check(engine.submit==1 && library.count()==1);
            String status=session.report();
            check(status.contains("\"generated\":1") && status.contains("\"packActive\":3")
                    && status.contains("\"discovered\":9") && status.contains("\"batches\":4294967295"));
            session.poll(221,true);
            session.configure(false);
            engine.jobs.remove().run();
            session.poll(1000,false);
            check(engine.submit==1 && library.reused()==0 && session.report().contains("\"active\":0"));
            session.configure(true);
            session.poll(1234,true);
            engine.jobs.remove().run();
            session.poll(1240,true);
            check(engine.submit==2 && session.report().contains("\"reused\":1"));
            session.poll(1300,true);
            check(engine.jobs.isEmpty());
            engine.record=page("00000000000000000000000000000000",0);
            session.poll(1800,false);
            engine.jobs.remove().run();
            session.poll(1820,false);
            check(engine.skipped==1 && session.report().contains("\"skipped\":1"));
            engine.record=page(ID,0x36db);
            session.poll(2000,false);
            engine.jobs.remove().run();
            session.configure(false);
            session.configure(true);
            session.poll(2020,false);
            check(engine.submit==3); // Results from a previous mode cannot enter the new one.
            session.configure(false);
            engine.jobs.remove().run();
            System.out.println("PASS automatic job pacing, stale results, session stats, fallback and library hits");
        } finally {
            library.clear();
            new File(root,"auto-hd-v1").delete();
            root.delete();
        }
    }
}
