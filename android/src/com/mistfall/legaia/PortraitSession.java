package com.mistfall.legaia;

import java.util.Arrays;

/** Runs on the core thread. Capture stills first, then at most one short
 * Begin/Run loop. No image bytes are added to the battle report. */
final class PortraitSession {
    // Let the Begin/Run menu open before watching the projected model.
    // Keep these limits in sync with dashboard.js, including the encoded size.
    private static final int STRIDE=2, SETTLE=45, MAX_ARMS=IdleLoop.CAPTURE;
    // Search a wider burst without increasing the cap on the WebView packet.
    private static final int MAX_PNG=100000, MAX_CAPTURE_CHARS=2*IdleLoop.MAX_CHARS;
    interface Renderer {
        void watch(int slots);
        IdleLoop.Pose capture(int slot);
    }
    private final Renderer renderer;
    private final int[] owners = new int[8];
    private final String[] images = new String[8];
    private int pending, polls;
    private boolean dirty;
    private final IdleLoop.Pose[] poses = new IdleLoop.Pose[IdleLoop.CAPTURE];
    private IdleLoop loop;
    private int solo=-1, arms, poseCount, unique, chars;
    private int empty, repeats, best, gap;
    private long readyAt=-1, nextFrame, startMs, spanMs;
    private boolean armed, finished;

    PortraitSession(Renderer renderer) { this.renderer=renderer; }

    void clear() {
        renderer.watch(0);
        Arrays.fill(owners,0);
        Arrays.fill(images,null);
        Arrays.fill(poses,null);
        solo=-1;
        pending=polls=arms=poseCount=unique=chars=empty=repeats=best=gap=0;
        loop=null;
        readyAt=-1;
        nextFrame=startMs=spanMs=0;
        armed=finished=false;
        dirty=true;
    }

    private static boolean valid(String image) {
        return image!=null && !image.isEmpty() && image.length()<=MAX_PNG;
    }

    private void endBurst() {
        renderer.watch(0);
        armed=false;
        readyAt=-1;
        if (unique>=3) loop=IdleLoop.choose(poses,poseCount);
        if (loop!=null) dirty=true;
        // Never splice poses across prompts. Retries share one lineup budget.
        Arrays.fill(poses,null);
        poseCount=unique=chars=gap=0;
        finished=loop!=null || arms>=MAX_ARMS;
    }

    private void arm(long frame) {
        // The native renderer retains the first complete pose until drained.
        renderer.watch(1<<solo);
        armed=true;
        nextFrame=frame+STRIDE;
        ++arms;
    }

    boolean due(long frame) { return armed && frame>=nextFrame; }
    int owner() { return armed ? owners[solo] : 0; }

    // Called between emulated frames, separately from the UI/report timer.
    // A delayed frame never generates extra requests to "catch up".
    void sample(long frame,long nowMs,boolean eligible) {
        if (!armed) return;
        if (!eligible) { endBurst(); return; }
        if (!due(frame)) return;
        IdleLoop.Pose pose=renderer.capture(solo);
        boolean missing=pose==null || !valid(pose.png);
        if (missing) {
            ++empty;
            // The game need not redraw the actor every two emulated frames.
            // Retain its last pose for short gaps. Never compress lost time.
            if (poseCount>0 && ++gap>2) { endBurst(); return; }
            pose=poseCount>0?poses[poseCount-1]:null;
        }
        if (pose!=null && chars+pose.png.length()>MAX_CAPTURE_CHARS) { endBurst(); return; }
        if (!missing) {
            gap=0;
            int i=0;
            while (i<poseCount && !pose.png.equals(poses[i].png)) ++i;
            if (i==poseCount) {
                if (++unique>=best) {
                    best=unique;
                    spanMs=Math.max(0,nowMs-startMs);
                }
            } else {
                ++repeats;
                // Identical PNGs can have different source scale or precision.
                IdleLoop.Pose earlier=poses[i];
                if (pose.spanQ8==earlier.spanQ8 && pose.pgxp==earlier.pgxp &&
                        pose.subpixel==earlier.subpixel) pose=earlier;
            }
        }
        if (pose!=null) {
            poses[poseCount++]=pose;
            chars+=pose.png.length();
        }
        if (arms>=MAX_ARMS) endBurst();
        else arm(frame);
    }

    // Keep the original still if a motion capture or PNG encoding fails.
    void cancelMotion() {
        renderer.watch(0);
        Arrays.fill(poses,null);
        poseCount=unique=chars=gap=0;
        loop=null;
        readyAt=-1;
        armed=false;
        finished=true;
    }

    // Only aggregate counts go to an explicitly started report. A transition
    // can interrupt an armed request before the renderer is polled.
    String diagnostics() {
        int steps=loop==null?0:loop.steps.length;
        return "{\"attempts\":"+arms+",\"empty\":"+empty+",\"repeats\":"+repeats+
                ",\"best\":"+best+",\"target\":"+MAX_ARMS+",\"stride\":"+STRIDE+
                ",\"spanMs\":"+spanMs+",\"loopSteps\":"+steps+",\"loopMs\":"+((steps*1000+15)/30)+
                ",\"returnTrip\":false,\"holds\":"+(loop==null?0:loop.holds)+
                ",\"pgxpSteps\":"+(loop==null?0:loop.pgxpSteps)+
                ",\"subpixelSteps\":"+(loop==null?0:loop.subpixelSteps)+"}";
    }

    // Each slot holds the owning actor's word index or zero. Read only from a
    // complete snapshot, after the game has relocated the enemy TMD.
    String update(int[] models,boolean visible,boolean paused) {
        return update(models,visible,paused,false,0,0);
    }

    String update(int[] models,boolean visible,boolean paused,boolean idle,long frame,long nowMs) {
        if (!Arrays.equals(models,owners)) {
            clear();
            for (int i=0; i<owners.length; ++i) {
                owners[i]=models[i];
                if (owners[i]>0) pending|=1<<i;
            }
            if (Integer.bitCount(pending)==1) solo=Integer.numberOfTrailingZeros(pending);
            if (pending!=0) renderer.watch(pending);
        } else if (pending!=0) {
            for (int i=0; i<owners.length; ++i) {
                if ((pending & (1<<i))==0) continue;
                IdleLoop.Pose pose=renderer.capture(i);
                if (pose==null) continue;
                if (valid(pose.png)) {
                    images[i]=pose.png;
                    dirty=true;
                }
                pending&=~(1<<i);
                break; // At most one PNG encode per status poll.
            }
            if (!paused && ++polls>=24 && pending!=0) {
                renderer.watch(0);
                pending=0;
            }
        }
        if (!finished && solo>=0) {
            if (!visible || paused || !idle) {
                readyAt=-1;
                if (armed) endBurst();
            } else if (!armed) {
                if (readyAt<0) readyAt=frame+SETTLE;
                if (images[solo]!=null && frame>=readyAt) {
                    startMs=nowMs;
                    arm(frame);
                }
            }
        }
        if (!visible || !dirty) return null;
        StringBuilder out=new StringBuilder("{");
        for (int i=0; i<images.length; ++i) {
            if (images[i]==null) continue;
            if (out.length()>1) out.append(',');
            out.append('"').append(i).append("\":");
            if (i==solo && loop!=null) {
                out.append('[');
                for (int j=0; j<loop.steps.length; ++j) {
                    if (j>0) out.append(',');
                    out.append('"').append(loop.steps[j]).append('"');
                }
                out.append("],\"spans\":").append(Arrays.toString(loop.spans));
            } else out.append('"').append(images[i]).append('"');
        }
        dirty=false;
        return out.append('}').toString();
    }
}
