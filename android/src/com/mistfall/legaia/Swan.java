package com.mistfall.legaia;

import android.graphics.Bitmap;
import android.util.Base64;
import java.io.ByteArrayOutputStream;
import java.util.Arrays;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.SystemClock;
import android.view.Surface;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayDeque;
import java.util.function.BiConsumer;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

/** Only the single serial executor calls JNI, including lifecycle and frame boundaries. */
final class Swan implements Runnable {
    private static native int launch(Surface target, String game, String system, String saves,
                                     int scale, String codes, byte[] card, int aspect, int texture,
                                     int output, boolean fastBoot, boolean nativeGpu,
                                     int pgxp, boolean movies, boolean hd);
    private static native boolean display(Surface target);
    private static native int step(int buttons, short[] audio, boolean present);
    private static native ByteBuffer memory(boolean card);
    private static native double rate();
    private static native String videoInfo();
    private static native String pageMatches();
    private static native boolean applyVisuals(int scale,int texture,int output,int pgxp,
                                                boolean movies,boolean hd,boolean preview);
    private static native boolean adaptScale(int current,int next);
    private static native void watchPages(boolean capture,boolean installed);
    private static native byte[] scenePages();
    private static native void portraitWatch(int mask);
    private static native int[] portraitPixels(int slot);
    private final int[] models=new int[8];
    private final boolean[] idle=new boolean[1];
    private boolean followBattle;
    private volatile boolean motion=true;
    void portraitMotion(boolean enabled) { motion=enabled; }
    private final PortraitSession portraits=new PortraitSession(new PortraitSession.Renderer() {
        @Override public void watch(int slots) { portraitWatch(slots); }
        @Override public IdleLoop.Pose capture(int slot) {
            int[] pixels=portraitPixels(slot);
            if (pixels==null || pixels.length!=128*128+2) return null;
            int spanQ8=pixels[128*128],flags=pixels[128*128+1];
            if (spanQ8<6*256 || spanQ8>384*256) return null;
            Bitmap bitmap=Bitmap.createBitmap(pixels,128,128,Bitmap.Config.ARGB_8888);
            try {
                ByteArrayOutputStream output=new ByteArrayOutputStream();
                return bitmap.compress(Bitmap.CompressFormat.PNG,100,output)
                        ? new IdleLoop.Pose(Base64.encodeToString(output.toByteArray(),Base64.NO_WRAP),
                                pixels,spanQ8,(flags&1)!=0,(flags&2)!=0) : null;
            } finally { bitmap.recycle(); }
        }
    },true);
    private static native void autoToggle(boolean on);
    private static native byte[] autoCandidate();
    private static native boolean autoSubmit(String id,int[] rgba);
    private static native int[] autoStats();
    private static native boolean textureSwitch(boolean hd);
    private static final AutoSession.Renderer AUTOMATIC=new AutoSession.Renderer() {
        @Override public void enable(boolean on) { autoToggle(on); }
        @Override public byte[] candidate() { return autoCandidate(); }
        @Override public boolean submit(String id,int[] rgba) { return autoSubmit(id,rgba); }
        @Override public int[] stats() { return autoStats(); }
    };
    private static native void scan(boolean enabled);
    private static native String scanCsv();
    private static native boolean setAspect(int mode);
    private static native void close();
    static final ScheduledExecutorService WORKER = Executors.newSingleThreadScheduledExecutor();

    interface Listener {
        void observe(String values);
        void portrait(String batch);
        void status(String values, int speed, String video, int sampleId, String images);
        void finished(String error);
        void problem(String message);
        void sceneSaved(String error);
    }

    private final PlayerFiles files;
    private final BattleRecorder battle;
    private final PlayerPad pad;
    private final int scale, initialAspect;
    private final VisualOptions initial;
    private final boolean scanAtBoot, capture;
    private boolean recording;
    private String scanResult="";
    private final String codes;
    private final Listener listener;
    private final short[] pcm = new short[32768];
    private final CardStore store;
    private AudioTrack speaker;
    private boolean started, ended, bound, playing, scheduled, saveWarning;
    private volatile boolean closing;
    private long lastStats, lastCheck, speedStart;
    private int frames, speed;
    private long frameNumber, lastVideoSample;
    private final ArrayDeque<String> recentVideo=new ArrayDeque<>(10);
    private String previous = "", lastVideo = "";
    private final Playback clock = new Playback();
    private final FrameTiming timing = new FrameTiming();
    private boolean companionVisible;
    private final AutoSession textures;
    private final AdaptiveScale resolution=new AdaptiveScale();

    Swan(PlayerFiles files, PlayerPad pad, int scale, String codes, Listener listener, int aspect,
         VisualOptions options,boolean scanAtBoot,boolean capture,BattleRecorder battle) {
        this.battle=battle;
        this.capture=capture;
        this.scanAtBoot=scanAtBoot;
        this.files = files;
        textures=new AutoSession(files.automatic,AUTOMATIC,AutoSession.DISK);
        this.pad = pad;
        this.scale = scale;
        initial=options;
        resolution.configure(scale,options.adaptive && !options.preview);
        initialAspect = aspect;
        this.codes = codes;
        this.listener = listener;
        store = new CardStore(files.cardPath());
    }

    private void schedule() {
        if (started && bound && playing && !closing && !ended && !scheduled) {
            scheduled = true;
            WORKER.execute(this);
        }
    }

    void bind(final Surface surface) {
        final CountDownLatch done = new CountDownLatch(1);
        WORKER.execute(new Runnable() {
            @Override public void run() {
                try {
                    if (ended || closing) return;
                    bound = false;
                    if (surface == null) {
                        suspend();
                        if (started && !display(null)) finish("Display disconnected. Reopen the game.");
                    } else if (surface.isValid()) {
                        if (!started) start(surface);
                        else if (!display(surface)) { finish("Could not restore the game display."); return; }
                        bound = started && !ended;
                        schedule();
                    }
                } catch (IOException | RuntimeException ex) {
                    finish(ex instanceof IOException ? ex.getMessage() : "Could not start the game. Check your CHD.");
                } catch (LinkageError ex) {
                    finish("The emulator could not load. Install the ARM64 APK on a compatible device.");
                } finally { done.countDown(); }
            }
        });
        if (surface == null) {
            // SurfaceHolder requires that a renderer stop using the old window before returning.
            try { done.await(1500,TimeUnit.MILLISECONDS); }
            catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
        }
    }

    private void start(Surface surface) throws IOException {
        byte[] card = store.load();
        System.loadLibrary("mistfall");
        boolean ok = false;
        try {
            int result = launch(surface,files.gamePath(),files.systemDir(),files.saveDir(),scale,codes,card,initialAspect,
                                initial.texture,initial.output,initial.fastBoot,initial.nativeGpu,
                                initial.pgxp,initial.movies,initial.hd);
            if (result == 1) throw new IOException("Could not open the GLES display.");
            if (result == 3) throw new IOException("This disc was not identified as SCUS-94254. Check your US Legaia CHD.");
            if (result != 0) throw new IOException("Boot failed. Try 1× compatibility mode and check the CHD and BIOS.");
            store.sample(memory(true),SystemClock.elapsedRealtime(),false);
            ok = true;
            started = true;
            watchPages(capture,files.textureCount()>0);
            // The actual renderer can be software even when a GPU preset was requested.
            if (videoInfo().contains("\"gpu\":1")) textures.configure(initial.automatic);
            if (scanAtBoot) startScan();
            Retro.play(files.gamePath(),!codes.isEmpty());
        } finally {
            if (!ok) close();
        }
        try {
            int stereo = AudioFormat.CHANNEL_OUT_STEREO, format = AudioFormat.ENCODING_PCM_16BIT;
            int bytes = Math.max(12288,AudioTrack.getMinBufferSize(44100,stereo,format)*2);
            speaker = new AudioTrack.Builder().setAudioAttributes(new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_MOVIE).build())
                    .setAudioFormat(new AudioFormat.Builder().setSampleRate(44100).setEncoding(format)
                            .setChannelMask(stereo).build()).setBufferSizeInBytes(bytes)
                    .setTransferMode(AudioTrack.MODE_STREAM).build();
        } catch (RuntimeException ex) { audioLost(); }
    }

    private void audioLost() {
        if (speaker != null) speaker.release();
        speaker = null;
        listener.problem("Audio unavailable. Continuing silently.");
    }

    private void save(long now, boolean flush) {
        try {
            store.sample(memory(true),now,flush);
            if (saveWarning) listener.problem("Memory card is writable again.");
            saveWarning = false;
        } catch (IOException | RuntimeException ex) {
            if (!saveWarning) listener.problem("Memory card write failed. Check free space before quitting.");
            saveWarning = true;
        }
    }

    private String graphicsReport() {
        String video=videoInfo();
        return video.substring(0,video.length()-1)+",\"automatic\":"+textures.report()+"}";
    }

    // Called on WORKER at a frame boundary, including when already paused.
    void sampleBattle(boolean mark) {
        if (!battle.running() || !started || closing || ended) {
            if (mark) battle.status("unavailable");
            return;
        }
        stats(!playing,mark);
    }

    private void stats(boolean pause) { stats(pause,false); }
    private void stats(boolean pause,boolean mark) {
        // Keep a short, frame-based history of renderer counters only. Pausing in Settings
        // or opening the Android picker must not overwrite the last few seconds of play.
        boolean sample=frameNumber-lastVideoSample>=60 || (recentVideo.isEmpty() && frameNumber>0);
        boolean recordingBattle=battle.running();
        // Arm the short capture even when a single-screen player has the
        // companion tucked away. They may first reveal it after pausing.
        ByteBuffer ram=memory(false);
        Arrays.fill(models,0);
        int sampleId=0;
        String current=null;
        boolean inBattle=LiveParty.inBattle(ram);
        if (inBattle) followBattle=true;
        idle[0]=false;
        if (companionVisible || recordingBattle || followBattle) {
            current=LiveParty.read(ram,pause,models,idle);
            if ("loading".equals(current)) Arrays.fill(models,0);
            if (recordingBattle) {
                try {
                    sampleId=battle.record(ram,current,SystemClock.elapsedRealtime(),
                            frameNumber,pause?0:speed,clock.fast(),pause,mark);
                } catch (RuntimeException | OutOfMemoryError error) {
                    // A diagnostic failure must not interrupt play or card saves.
                    battle.stop();
                    battle.status("failed");
                }
            }
        }
        // Keep result counters separate from active combatants. Once battle
        // teardown starts it is unsafe to follow the actor pointers.
        if (inBattle && "loading".equals(current)) {
            String result=LiveParty.results(ram);
            if (result!=null) current=result;
        }
        if (followBattle) {
            // Single-screen play has no visible dashboard. Pass just the
            // observations through the first valid field frame, without
            // drawing cards, encoding extra poses or recording a UI view.
            if (!companionVisible) listener.observe(current);
            if (!inBattle && !"loading".equals(current)) followBattle=false;
        }
        String images;
        try {
            images=portraits.update(models,companionVisible,pause,motion && !clock.fast() && idle[0],
                    frameNumber,SystemClock.elapsedRealtime());
        } catch (RuntimeException | OutOfMemoryError error) {
            portraits.clear();
            images="{}";
        }
        if (!companionVisible && !sample) return;
        String video=graphicsReport();
        if (sample) {
            if (recentVideo.size()==10) recentVideo.removeFirst();
            recentVideo.addLast(videoSample(video));
            lastVideoSample=frameNumber;
        }
        // Hidden single-screen mode skips graphics and UI status updates.
        if (!companionVisible) return;
        if (inBattle)
            video=video.substring(0,video.length()-1)+",\"portraitStream\":"+portraits.streamId()+
                    ",\"portraitLive\":"+portraits.live()+"}";
        if (!scanResult.isEmpty())
            video=video.substring(0,video.length()-1)+",\"scanResult\":\""+scanResult+"\"}";
        if (sampleId>0 && inBattle)
            video=video.substring(0,video.length()-1)+(mark?",\"portraitMark\":true":"")+
                    ",\"portraitCapture\":"+portraits.diagnostics()+"}";
        if (images!=null || sampleId>0 || !current.equals(previous) || !video.equals(lastVideo) || frames == 0 || pause) {
            previous = current;
            lastVideo = video;
            listener.status(current, pause ? 0 : speed, video, sampleId, images);
        }
    }

    @Override public void run() {
        scheduled = false;
        if (!playing || !started || !bound || ended || closing) return;
        try {
            long start = System.nanoTime();
            int samples = step(pad.buttons(),pcm,clock.present());
            if (samples < 0) { finish("The display stopped. Try 1× compatibility mode."); return; }
            Retro.frame();
            if (!clock.fast() && speaker != null && samples > 0) {
                try {
                    if (speaker.getPlayState() != AudioTrack.PLAYSTATE_PLAYING) speaker.play();
                    if (speaker.write(pcm,0,samples) < 0) audioLost();
                } catch (RuntimeException ex) { audioLost(); }
            }
            long now = SystemClock.elapsedRealtime();
            textures.poll(now,clock.fast());
            if (speedStart == 0) speedStart = now;
            ++frames;
            ++frameNumber;
            if (now-speedStart >= 1000) {
                speed = (int)Math.round(frames*100000.0/((now-speedStart)*rate()));
                if (!clock.fast()) {
                    int next=resolution.observe(speed);
                    if (next!=resolution.current()) {
                        if (adaptScale(resolution.current(),next)) {
                            resolution.applied(next);
                            timing.reset();
                            clock.reset();
                        } else resolution.restart();
                    }
                }
                frames = 0;
                speedStart = now;
                lastStats = 0;
            }
            // Live packets are independent of the quarter-second HP timer.
            // Send the saved loop just once with the next status update.
            if (portraits.due(frameNumber)) {
                try {
                    boolean ready=motion && companionVisible && !clock.fast()
                            && LiveParty.idleActor(memory(false),portraits.owner());
                    portraits.sample(frameNumber,now,ready);
                    String batch=portraits.drainLive();
                    if (batch!=null) listener.portrait(batch);
                } catch (RuntimeException | OutOfMemoryError failure) {
                    portraits.cancelMotion();
                }
            }
            if (now-lastStats >= 250) { stats(false); lastStats = now; }
            if (now-lastCheck >= 250) { save(now,false); lastCheck = now; }
            double fps=rate();
            long done=System.nanoTime();
            if (!clock.fast()) timing.record(start,done,clock.interval(fps));
            long wait = clock.delay(start,done,fps);
            if (wait > 0) LockSupport.parkNanos(wait);
            schedule();
        } catch (RuntimeException ex) { finish("Emulation stopped unexpectedly."); }
    }

    private String videoSample(String info) {
        return "{\"frame\":"+frameNumber+",\"video\":"+info+"}";
    }

    // Read both counters at the same frame boundary, including when the menu is paused.
    // Avoid copying per-page data into the normal live status updates.
    void hdReport(final BiConsumer<String,String> callback) {
        WORKER.execute(new Runnable() {
            @Override public void run() {
                if (!started || ended || closing) { callback.accept(null,null); return; }
                String session, matches;
                timing.breakSequence();
                try {
                    session="{\"frame\":"+frameNumber+",\"video\":"+graphicsReport()+
                            ",\"timing\":"+timing.report()+
                            ",\"recent\":["+String.join(",",recentVideo)+"]}";
                    matches=pageMatches();
                } catch (RuntimeException | LinkageError | OutOfMemoryError error) {
                    callback.accept(null,null);
                    return;
                }
                callback.accept(session,matches);
            }
        });
    }

    void speed(final int percent) {
        WORKER.execute(new Runnable() {
            @Override public void run() {
                if (!ended && !closing && clock.change(percent)) {
                    resetTiming();
                    lastStats = 0;
                }
            }
        });
    }

    void graphics(final String request,final VisualOptions v) {
        WORKER.execute(new Runnable() {
            @Override public void run() {
                if (!started || ended || closing) return;
                boolean ok;
                switch (request) {
                    case "aspect0": case "aspect1": case "aspect2":
                        ok=setAspect(request.charAt(6)-'0'); break;
                    case "capture":
                        timing.breakSequence();
                        try {
                            byte[] data=capture?scenePages():null;
                            if (data==null) {
                                listener.sceneSaved("No recent palette pages. Walk outside in Rim Elm and try again.");
                            } else {
                                files.gallery.save(data);
                                listener.sceneSaved("");
                            }
                        } catch (IOException | RuntimeException | OutOfMemoryError problem) {
                            listener.sceneSaved("Could not save this scene. Check free space and try again.");
                        }
                        return;
                    case "textures":
                        // Texture comparisons preserve aspect, screen filters and current adaptive scale.
                        if (textureSwitch(v.hd)) textures.configure(v.automatic);
                        else listener.problem("Choose a GPU preset before launching to change textures.");
                        lastStats=0;
                        return;
                    case "scanOn": startScan(); stats(!playing); return;
                    case "scanOff":
                        // Let single-screen players export without leaving their paused menu.
                        stopScan(); stats(!playing); return;
                    default:
                        ok=applyVisuals(v.scale,v.texture,v.output,v.pgxp,v.movies,v.hd,v.preview);
                        if (ok) {
                            textures.configure(v.automatic);
                            resolution.configure(v.scale,v.adaptive && !v.preview);
                        }
                        clock.reset();
                }
                if (!ok) listener.problem("Choose a GPU preset before launching to change graphics live.");
                else {
                    timing.reset();
                    resolution.restart();
                    speedStart=frames=0;
                }
                lastStats=0;
            }
        });
    }

    private void startScan() {
        scanResult="";
        recording=true;
        scan(true);
    }

    private void stopScan() {
        scan(false);
        recording=false;
        try {
            String csv=scanCsv();
            if (csv==null) { scanResult="empty"; return; }
            boolean activity=!csv.contains("\nvram-write-");
            files.saveScan(csv,activity);
            scanResult=activity?"activity":"saved";
        } catch (IOException | RuntimeException ex) {
            scanResult="error";
            listener.problem("Could not save this scan. Check free space and try again.");
        }
    }

    private void resetTiming() {
        timing.breakSequence();
        resolution.restart();
        if (speaker != null) {
            try { speaker.pause(); speaker.flush(); } catch (RuntimeException ex) { audioLost(); }
        }
        clock.reset();
        speedStart = frames = speed = 0;
    }

    private void suspend() {
        if (!started) return;
        resetTiming();
        save(SystemClock.elapsedRealtime(),true);
        stats(true);
    }

    void play(final boolean on,final boolean visible) {
        WORKER.execute(new Runnable() {
            @Override public void run() {
                if (ended || closing) return;
                boolean revealed=visible && !companionVisible;
                companionVisible=visible;
                if (revealed) {
                    lastStats=0;
                    previous="";
                    if (started && !playing && !on) stats(true);
                }
                if (playing == on) return;
                playing = on;
                if (on) schedule(); else suspend();
            }
        });
    }

    void stop() {
        closing = true;
        WORKER.execute(new Runnable() { @Override public void run() { finish(""); } });
    }

    private void finish(String error) {
        if (ended) return;
        ended = true;
        battle.stop();
        if (started) {
            save(SystemClock.elapsedRealtime(),true);
            if (saveWarning) error = "Could not save the latest card. Check free storage. The previous file was kept.";
            if (speaker != null) speaker.release();
            if (recording) stopScan();
            portraits.clear();
            Retro.stop();
            textures.configure(false);
            close();
            started = false;
        }
        listener.finished(error == null ? "Could not open the game files." : error);
    }
}
