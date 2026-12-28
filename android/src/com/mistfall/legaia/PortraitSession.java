package com.mistfall.legaia;

import java.util.Arrays;

/** Runs on the core thread. Capture stills first, then at most one short
 * Begin/Run loop. No image bytes are added to the battle report. */
final class PortraitSession {
    private static final int MAX_PNG=100000, MAX_LOOP=300000, MAX_ARMS=12, MIN_POSES=3;
    interface Renderer {
        void watch(int slots);
        String capture(int slot);
    }
    private final Renderer renderer;
    private final int[] owners = new int[8];
    private final String[] images = new String[8];
    private int pending, polls;
    private boolean dirty;
    private final String[] poses = new String[6];
    private int solo=-1, arms, poseCount, chars;
    private int empty, repeats, best;
    private boolean armed, finished;

    PortraitSession(Renderer renderer) { this.renderer=renderer; }

    void clear() {
        renderer.watch(0);
        Arrays.fill(owners,0);
        Arrays.fill(images,null);
        Arrays.fill(poses,null);
        solo=-1;
        pending=polls=arms=poseCount=chars=empty=repeats=best=0;
        armed=finished=false;
        dirty=true;
    }

    private static boolean valid(String image) {
        return image!=null && !image.isEmpty() && image.length()<=MAX_PNG;
    }

    private void endBurst() {
        renderer.watch(0);
        armed=false;
        if (poseCount>=MIN_POSES) {
            finished=dirty=true;
        } else {
            // Never splice poses across two prompts. A short prompt may
            // retry later, but all attempts share one budget per lineup.
            Arrays.fill(poses,null);
            poseCount=chars=0;
            finished=arms>=MAX_ARMS;
        }
    }

    private void motion(boolean idle) {
        if (!idle) {
            if (armed) endBurst();
            return;
        }
        if (armed) {
            String image=renderer.capture(solo);
            if (valid(image)) {
                if (chars+image.length()>MAX_LOOP) { endBurst(); return; }
                int i=0;
                while (i<poseCount && !image.equals(poses[i])) ++i;
                if (i==poseCount) {
                    poses[poseCount++]=image;
                    chars+=image.length();
                    best=Math.max(best,poseCount);
                } else ++repeats;
            } else ++empty;
            if (poseCount==poses.length || arms>=MAX_ARMS) { endBurst(); return; }
        }
        // The renderer disarms a slot on success. Arm at Begin/Run
        // and drain only if the next poll is also in the same idle window.
        renderer.watch(1<<solo);
        armed=true;
        ++arms;
    }

    // Only aggregate counts go to an explicitly started report. A transition
    // can interrupt an armed request before the renderer is polled.
    String diagnostics() {
        return "{\"attempts\":"+arms+",\"empty\":"+empty+",\"repeats\":"+repeats+
                ",\"best\":"+best+"}";
    }

    // Each slot holds the owning actor's word index or zero. Read only from a
    // complete snapshot, after the game has relocated the enemy TMD.
    String update(int[] models,boolean visible,boolean paused) {
        return update(models,visible,paused,false);
    }

    String update(int[] models,boolean visible,boolean paused,boolean idle) {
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
                String image=renderer.capture(i);
                if (image==null) continue;
                if (valid(image)) {
                    images[i]=image;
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
        if (!finished && solo>=0 && images[solo]!=null)
            motion(visible && !paused && idle);
        if (!visible || !dirty) return null;
        StringBuilder out=new StringBuilder("{");
        for (int i=0; i<images.length; ++i) {
            if (images[i]==null) continue;
            if (out.length()>1) out.append(',');
            out.append('"').append(i).append("\":");
            if (i==solo && finished && poseCount>=MIN_POSES) {
                out.append('[');
                for (int j=0; j<poseCount; ++j) {
                    if (j>0) out.append(',');
                    out.append('"').append(poses[j]).append('"');
                }
                out.append(']');
            } else out.append('"').append(images[i]).append('"');
        }
        dirty=false;
        return out.append('}').toString();
    }
}
