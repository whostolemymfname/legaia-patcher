package com.mistfall.legaia;

import java.nio.ByteBuffer;
import java.util.HashSet;

/** All calls run on the emulation worker. Only the explicit Start action enables sampling. */
final class BattleRecorder {
    interface Host {
        void reportStatus(String json);
        void requestPicture(int sample, long time);
    }
    private final Host host;
    private final BattleLog log = new BattleLog();
    private final HashSet<Integer> pending = new HashSet<>();
    private long nextStatus, nextPicture;
    private boolean inBattle, decoded;

    BattleRecorder(Host host) { this.host=host; }
    boolean running() { return log.running(); }
    boolean pending() { return !pending.isEmpty(); }
    BattleLog.Snapshot snapshot() { return log.snapshot(); }

    void start(boolean pictures) {
        pending.clear();
        log.start(pictures);
        nextStatus=nextPicture=0;
        inBattle=decoded=false;
        status("started");
    }

    void clear() {
        pending.clear();
        log.clear();
        status("cleared");
    }

    void stop() {
        if (running()) {
            log.stop();
            status("stopped");
        }
    }

    void status(String event) {
        host.reportStatus("{\"event\":\""+event+"\",\"running\":"+running()+
                ",\"pictures\":"+log.pictures()+",\"size\":"+log.size()+
                ",\"battles\":"+log.battles()+",\"shots\":"+log.shots()+
                ",\"failures\":"+log.shotFailures()+",\"dropped\":"+log.dropped()+
                ",\"marks\":"+log.marks()+",\"pending\":"+pending.size()+"}");
    }

    // The UI returns its rendered values by sample ID. A hidden single-screen
    // companion has no displayed numbers and deliberately sends no view.
    void view(int id,String values) { log.view(id,values); }

    void picture(int id,byte[] jpeg,long lag) {
        if (!pending.remove(id)) return; // timed out or superseded by a fresh recording
        log.picture(id,jpeg,lag);
        status(jpeg==null?"missed":"picture");
    }

    int record(ByteBuffer ram, String readings,long now,long frame,int speed,
               boolean fast,boolean paused,boolean mark) {
        if (!running()) return 0;
        int id=log.add(now,frame,speed,fast,paused,readings,LiveParty.evidence(ram),mark);
        // Check the raw mode as well. A failed actor decode is exactly when a
        // reference image helps. Ignore loading flashes between battle phases.
        boolean battle=ram!=null && ram.limit()>0x7b83d &&
                (ram.get(0x7b83c)&255)==0x15 && ram.get(0x7b83d)==0;
        boolean field=readings!=null && readings.startsWith("{\"battle\":false");
        boolean valid=battle && readings!=null && readings.startsWith("{\"battle\":true");
        boolean firstValid=valid && !decoded;
        boolean first=battle && !inBattle, returned=field && inBattle;
        if (battle || field) inBattle=battle;
        if (field || valid) decoded=valid;
        if (log.pictures() && (mark || returned || firstValid || (battle && (first || now>=nextPicture)))) {
            if (battle) nextPicture=now+4000;
            if (pending.size()<2) {
                pending.add(id);
                try { host.requestPicture(id,now); }
                catch (RuntimeException | OutOfMemoryError failure) { picture(id,null,0); }
            } else log.picture(id,null,0);
        }
        if (mark || first || firstValid || returned || now>=nextStatus) {
            nextStatus=now+1000;
            status(mark?"marked":"tick");
        }
        return id;
    }
}
