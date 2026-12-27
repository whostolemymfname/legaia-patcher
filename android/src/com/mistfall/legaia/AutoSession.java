package com.mistfall.legaia;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.ThreadFactory;

/** One page in flight. The background worker never calls the emulator, touches the
 * activity or holds a native pointer. Only the frame thread consumes finished work. */
final class AutoSession {
    static final Executor DISK=Executors.newSingleThreadExecutor(new ThreadFactory() {
        @Override public Thread newThread(Runnable runnable) {
            Thread worker=new Thread(runnable,"Mistfall texture library");
            worker.setPriority(Thread.MIN_PRIORITY);
            return worker;
        }
    });
    interface Renderer {
        void enable(boolean on);
        byte[] candidate();
        boolean submit(String id,int[] pixels);
        int[] stats();
    }
    private final AutoLibrary library;
    private final Renderer renderer;
    private final Executor worker;
    private boolean enabled,initialized;
    private Job pending;
    private long nextCheck;
    private int generated,reused,skipped,errors;

    static void prepare(final AutoLibrary library) {
        DISK.execute(new Runnable() {
            @Override public void run() {
                try { library.refresh(); }
                catch (IOException | RuntimeException ignored) { /* limited() signals RAM-only mode. */ }
            }
        });
    }

    static String inventory(AutoLibrary library) {
        return "{\"saved\":"+library.count()+",\"bytes\":"+library.bytes()+
                ",\"limited\":"+library.limited()+"}";
    }

    private static final class Job implements Runnable {
        final AutoLibrary library;
        final byte[] raw;
        final String id;
        volatile boolean cancelled,ready;
        boolean hit,failed;
        int[] pixels;

        Job(AutoLibrary library,byte[] raw) {
            this.library=library;
            this.raw=raw;
            id=new String(raw,0,32,StandardCharsets.US_ASCII);
        }

        @Override public void run() {
            try {
                if (cancelled) return;
                int before=library.reused();
                pixels=library.resolve(raw);
                hit=library.reused()!=before;
            } catch (IOException | RuntimeException | OutOfMemoryError ex) {
                failed=true;
            } finally {
                ready=true;
            }
        }
    }

    AutoSession(AutoLibrary library,Renderer renderer,Executor worker) {
        this.library=library;
        this.renderer=renderer;
        this.worker=worker;
    }

    void configure(boolean on) {
        if (initialized && enabled==on) return;
        if (pending!=null) pending.cancelled=true;
        pending=null;
        nextCheck=0;
        initialized=true;
        enabled=on;
        renderer.enable(on);
    }

    // Called after the frame, including when the single-screen companion is hidden.
    void poll(long now,boolean fast) {
        if (!enabled) return;
        if (pending!=null) {
            if (!pending.ready) return;
            Job job=pending;
            pending=null;
            try {
                boolean accepted=renderer.submit(job.id,job.pixels);
                if (job.failed) ++errors;
                else if (job.pixels==null) ++skipped;
                else if (accepted) {
                    if (job.hit) ++reused;
                    else ++generated;
                } else ++errors;
            } catch (RuntimeException | OutOfMemoryError e) {
                ++errors;
                configure(false);
            }
            return; // Never copy out the next source page on the same frame.
        }
        if (now<nextCheck) return;
        nextCheck=now+(fast?450:125);
        try {
            byte[] record=renderer.candidate();
            if (record==null) return;
            pending=new Job(library,record);
            worker.execute(pending);
        } catch (RuntimeException | OutOfMemoryError e) {
            ++errors;
            configure(false);
        }
    }

    String report() {
        int[] counts=renderer.stats();
        if (counts==null || counts.length!=5) counts=new int[5];
        return "{\"enabled\":"+enabled+",\"busy\":"+(pending!=null)+",\"discovered\":"+counts[0]+
                ",\"active\":"+(enabled?counts[1]:0)+",\"batches\":"+(counts[2]&0xffffffffL)+
                ",\"resident\":"+counts[3]+",\"packActive\":"+counts[4]+
                ",\"generated\":"+generated+",\"reused\":"+reused+",\"skipped\":"+skipped+
                ",\"errors\":"+errors+",\"library\":"+inventory(library)+"}";
    }
}
