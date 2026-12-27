package com.mistfall.legaia;

import java.util.Arrays;

/** Lives on the core thread. One brief capture window per stable enemy lineup.
 * Only finished thumbnails cross the UI bridge, never through the report stream. */
final class PortraitSession {
    interface Renderer {
        void watch(int slots);
        String capture(int slot);
    }
    private final Renderer renderer;
    private final int[] owners = new int[8];
    private final String[] images = new String[8];
    private int pending, polls;
    private boolean dirty;

    PortraitSession(Renderer renderer) { this.renderer=renderer; }

    void clear() {
        renderer.watch(0);
        Arrays.fill(owners,0);
        Arrays.fill(images,null);
        pending=polls=0;
        dirty=true;
    }

    // Each slot holds the owning actor's word index or zero. Read only from a
    // complete snapshot, after the game has relocated the enemy TMD.
    String update(int[] models,boolean visible,boolean paused) {
        if (!Arrays.equals(models,owners)) {
            clear();
            for (int i=0; i<owners.length; ++i) {
                owners[i]=models[i];
                if (owners[i]>0) pending|=1<<i;
            }
            if (pending!=0) renderer.watch(pending);
        } else if (pending!=0) {
            for (int i=0; i<owners.length; ++i) {
                if ((pending & (1<<i))==0) continue;
                String image=renderer.capture(i);
                if (image==null) continue;
                images[i]=image;
                pending&=~(1<<i);
                dirty=true;
                break; // At most one PNG encode per status poll.
            }
            if (!paused && ++polls>=24 && pending!=0) {
                renderer.watch(0);
                pending=0;
            }
        }
        if (!visible || !dirty) return null;
        StringBuilder out=new StringBuilder("{");
        for (int i=0; i<images.length; ++i) {
            if (images[i]==null) continue;
            if (out.length()>1) out.append(',');
            out.append('"').append(i).append("\":\"").append(images[i]).append('"');
        }
        dirty=false;
        return out.append('}').toString();
    }
}
