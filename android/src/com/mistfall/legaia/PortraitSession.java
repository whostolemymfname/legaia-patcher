package com.mistfall.legaia;

import java.util.Arrays;

/** Runs on the core thread. Capture stills first, then stream the solo idle while
 * independently keeping at most one forward loop. No image bytes are added to the battle report. */
final class PortraitSession {
    // Let the Begin/Run menu open before watching the projected model.
    // Keep these limits in sync with dashboard.js, including the encoded size.
    private static final int STRIDE=2, SETTLE=45, RETURN_SETTLE=15, MAX_ARMS=IdleLoop.CAPTURE;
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

    private final IdleLoop.Decision decision=new IdleLoop.Decision();
    private final boolean stream;
    private final IdleLoop.Pose[] batch=new IdleLoop.Pose[3];
    private final long[] ticks=new long[batch.length];
    private int generation,queued,sourceFrames,sourcePgxp,sourceSubpixel,sourceMissing,sourcePartial;
    private boolean failed;

    PortraitSession(Renderer renderer) { this(renderer,false); }
    PortraitSession(Renderer renderer,boolean stream) {
        this.renderer=renderer;
        this.stream=stream;
    }

    int streamId() { return generation; }
    boolean live() { return stream && armed; }

    // Only real, current samples go to the WebView. Never carry a partial
    // packet into a different camera shot, or queue a backlog for a slow UI.
    String drainLive() {
        // A missed capture would otherwise delay the entire packet. Send
        // the poses already in hand, never the search's synthetic holds.
        if (!live() || queued==0 || (queued<batch.length && gap==0)) return null;
        StringBuilder out=new StringBuilder("{\"id\":").append(generation)
                .append(",\"slot\":").append(solo).append(",\"actor\":").append(owner())
                .append(",\"frames\":[");
        for (int i=0;i<queued;++i) {
            if (i>0) out.append(',');
            out.append('"').append(batch[i].png).append('"');
        }
        out.append("],\"spans\":[");
        for (int i=0;i<queued;++i) {
            if (i>0) out.append(',');
            out.append(batch[i].spanQ8/256.0);
        }
        out.append("],\"ticks\":[");
        for (int i=0;i<queued;++i) {
            if (i>0) out.append(',');
            out.append(ticks[i]);
        }
        discardBatch();
        return out.append("]}").toString();
    }

    private void discardBatch() {
        Arrays.fill(batch,null);
        queued=0;
    }

    void clear() {
        renderer.watch(0);
        Arrays.fill(owners,0);
        Arrays.fill(images,null);
        Arrays.fill(poses,null);
        generation=generation==Integer.MAX_VALUE?1:generation+1;
        discardBatch();
        sourceFrames=sourcePgxp=sourceSubpixel=sourceMissing=sourcePartial=0;
        decision.clear();
        failed=false;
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

    private void stop() {
        renderer.watch(0);
        armed=false;
        readyAt=-1;
        gap=0;
        sourcePartial+=queued;
        discardBatch();
    }

    private void endBurst(boolean keepStreaming,long frame) {
        if (!finished) {
            if (poseCount>=IdleLoop.MIN && unique<3) {
                decision.clear();
                decision.result="static";
            } else {
                loop=IdleLoop.choose(poses,poseCount,decision);
            }
            if (loop!=null) dirty=true;
            // Never splice across prompts. Retries share one lineup budget.
            Arrays.fill(poses,null);
            poseCount=unique=chars=0;
            finished=loop!=null || arms>=MAX_ARMS || keepStreaming;
        }
        if (stream && keepStreaming) arm(frame);
        else stop();
    }

    private void arm(long frame) {
        // The native renderer retains the first complete pose until drained.
        renderer.watch(1<<solo);
        armed=true;
        nextFrame=frame+STRIDE;
        if (!finished) ++arms;
    }

    boolean due(long frame) { return armed && frame>=nextFrame; }
    int owner() { return armed ? owners[solo] : 0; }

    // Called between emulated frames, separately from the UI/report timer.
    // A delayed frame never generates extra requests to "catch up".
    void sample(long frame,long nowMs,boolean eligible) {
        if (!armed) return;
        if (!eligible) { endBurst(false,frame); return; }
        if (!due(frame)) return;
        IdleLoop.Pose pose=renderer.capture(solo);
        boolean missing=pose==null || !valid(pose.png);
        if (!missing) {
            gap=0;
            ++sourceFrames;
            if (pose.pgxp) ++sourcePgxp;
            if (pose.subpixel) ++sourceSubpixel;
            if (stream && queued<batch.length) {
                // Preserve actual sample spacing across missed or delayed captures.
                ticks[queued]=frame;
                batch[queued++]=pose;
            }
        } else {
            ++sourceMissing;
            if (!finished) ++empty;
        }
        if (missing && (finished || poseCount>0) && ++gap>2) {
            endBurst(false,frame);
            return;
        }
        // The search is bounded, but normal-speed live playback continues
        // until we leave the wide shot, even if the search found no loop.
        if (finished) { arm(frame); return; }
        if (missing) pose=poseCount>0?poses[poseCount-1]:null;
        if (pose!=null && chars+pose.png.length()>MAX_CAPTURE_CHARS) {
            endBurst(true,frame);
            if (loop==null && "short".equals(decision.result)) decision.result="budget";
            return;
        }
        if (!missing) {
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
        if (arms>=MAX_ARMS) endBurst(!missing || sourceFrames>0,frame);
        else arm(frame);
    }

    // Keep the original still if a motion capture or PNG encoding fails.
    void cancelMotion() {
        stop();
        Arrays.fill(poses,null);
        poseCount=unique=chars=0;
        if (loop==null) {
            decision.clear();
            decision.result="error";
        }
        failed=finished=true;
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
                ",\"subpixelSteps\":"+(loop==null?0:loop.subpixelSteps)+
                ",\"source\":{\"frames\":"+sourceFrames+",\"pgxp\":"+sourcePgxp+
                ",\"subpixel\":"+sourceSubpixel+",\"missing\":"+sourceMissing+
                ",\"partial\":"+sourcePartial+"},\"selection\":"+decision.json()+"}";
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
        if ((!finished || stream && !failed && sourceFrames>0) && solo>=0) {
            if (!visible || paused || !idle) {
                readyAt=-1;
                if (armed) endBurst(false,frame);
            } else if (!armed) {
                // Returning to the same solo actor needs one confirmation
                // poll. New searches still wait for the full camera settle.
                if (readyAt<0) readyAt=frame+(finished?RETURN_SETTLE:SETTLE);
                if (images[solo]!=null && frame>=readyAt) {
                    if (!finished) {
                        decision.clear();
                        decision.result="collecting";
                    }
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
