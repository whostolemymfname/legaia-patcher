package com.mistfall.legaia;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

/** Runs between frames on the emulation thread. No memory reference escapes a read. */
final class LiveParty {
    private static final String[] HERO = {"Vahn","Noa","Gala"};
    private static final int MODE = 0x7b83c, FIELD = 3, BATTLE = 0x15;
    private static final int RECORD = 0x84708, STRIDE = 0x414, ACTORS = 0x1c9370, MONSTERS = 0x1c9348;
    private final ByteBuffer ram;
    private LiveParty(ByteBuffer ram) { this.ram = ram; }
    private static class BadData extends Exception {}

    static boolean inBattle(ByteBuffer ram) {
        return ram!=null && ram.limit()==2097152 && ram.get(MODE)==BATTLE && ram.get(MODE+1)==0;
    }

    static String read(ByteBuffer memory, boolean paused) { return read(memory,paused,null); }

    static String read(ByteBuffer memory, boolean paused, int[] models) {
        return read(memory,paused,models,null);
    }

    static String read(ByteBuffer memory, boolean paused, int[] models, boolean[] idle) {
        if (idle!=null && idle.length>0) idle[0]=false;
        if (memory == null || memory.capacity() != 2097152 || memory.limit()!=memory.capacity()) return "loading";
        try { return new LiveParty(memory.duplicate()).snapshot(paused,models,idle); }
        catch (BadData ex) { return "loading"; }
    }

    // A full snapshot starts each burst. Between snapshots only recheck that
    // the same living actor still has the wide Begin/Run view. No dashboard
    // serialization, mesh traversal or retained references to emulated RAM.
    static boolean idleActor(ByteBuffer memory,int owner) {
        if (owner<=0 || !inBattle(memory) || memory.capacity()!=2097152 ||
                (memory.get(0x7bd71)&255)!=255) return false;
        try {
            LiveParty live=new LiveParty(memory.duplicate());
            int ctx=heap(live.read(0x7bd24,4),0);
            if (memory.get(ctx+1)!=1 || (memory.get(ctx+6)&255)!=0x1e) return false;
            int enemy=heap(live.read(ACTORS+12,4),0);
            return enemy/4==owner && (memory.get(enemy+0x14c)!=0 || memory.get(enemy+0x14d)!=0)
                    && (memory.get(enemy+0x16e)&4)==0;
        } catch (BadData ex) { return false; }
    }

    // After a fight, battle actors are being released but the field roster
    // receives its rewards in place. This phase alone does not prove a win.
    static String results(ByteBuffer memory) {
        if (!inBattle(memory) || memory.capacity()!=2097152 || (memory.get(0x7bd71)&255)!=254)
            return null;
        try { return new LiveParty(memory.duplicate()).rewards(); }
        catch (BadData ex) { return null; }
    }

    private String rewards() throws BadData {
        byte[] field=read(0x84570,48);
        int present=rosterMask(field), added=0;
        StringBuilder json=new StringBuilder("{\"result\":true,\"frames\":").append(u32(field,0))
                .append(",\"gold\":").append(u32(field,0x2c)).append(",\"party\":[");
        for (int i=0;i<field[0x24];i++) {
            int id=field[0x28+i];
            if (id>=HERO.length || (present&(1<<id))==0) continue;
            int level=ram.get(RECORD+STRIDE*id+0x130)&255;
            if (level<1 || level>99) return null;
            if (added++!=0) json.append(',');
            json.append("{\"hero\":\"").append(HERO[id]).append("\",\"level\":").append(level);
            if (!progress(json,id,level,false)) return null;
            learnedArts(json,id);
            json.append('}');
        }
        return added==0 ? null : json.append("]}").toString();
    }

    // Explicit reports only. Capture the inputs to the reader's decisions, including
    // rejected readings. Never include user-entered names, scene strings or RAM blocks.
    static String evidence(ByteBuffer memory) {
        if (memory == null || memory.capacity() != 2097152 || memory.limit() != memory.capacity())
            return "{\"error\":\"buffer\"}";
        try { return new LiveParty(memory.duplicate()).evidence(); }
        catch (BadData ex) { return "{\"error\":\"bounds\"}"; }
    }

    private byte[] read(int address, int length) throws BadData {
        if (address < 0 || address > ram.limit()-length) throw new BadData();
        byte[] part = new byte[length];
        ram.position(address);
        ram.get(part);
        return part;
    }

    private static int u16(byte[] b, int pos) {
        return (b[pos]&255) | ((b[pos+1]&255)<<8);
    }
    private static long u32(byte[] b, int pos) {
        return u16(b,pos) | ((long)u16(b,pos+2)<<16);
    }
    private static int heap(byte[] b, int pos) throws BadData {
        long p = u32(b,pos);
        if (p < 0x80091800L || p > 0x801c5d2cL || (p & 3) != 0)
            throw new BadData();
        return (int)(p - 0x80000000L);
    }
    private static String health(int hp, int max) throws BadData {
        if (max == 0 || hp > max) throw new BadData();
        return "\"hp\":" + hp + ",\"maxHp\":" + max;
    }

    private boolean storyFlag(int id) throws BadData {
        return (read(0x85758 + (id >> 3), 1)[0] & (0x80 >> (id & 7))) != 0;
    }

    // FUN_80034A6C seeds count 3 and IDs 0,1,2 before the opening scripts
    // establish the real party. All three records already have valid stats.
    // See legend-of-legaia-re docs/formats/new-game-table.md and
    // docs/subsystems/cutscene/opening.md. map01 is also used on later visits.
    private boolean opening() throws BadData {
        byte[] name = read(0x84548, 16);
        int n = 0;
        while (n < name.length && name[n] != 0) ++n;
        String scene = new String(name, 0, n, StandardCharsets.US_ASCII);
        if ("map01".equals(scene)) return !storyFlag(0x225); // Rim Elm arrival
        if ("town01".equals(scene)) return !storyFlag(0x227); // Vahn's house event
        return "opdeene".equals(scene) || "opstati".equals(scene) || "opurud".equals(scene);
    }

    // The count at 0x80084594 bounds the list at 0x80084598. Do not infer
    // membership from level, current HP or equipment.
    private int rosterMask(byte[] field) throws BadData {
        int count = field[0x24] & 255;
        if (count < 1 || count > 4) throw new BadData();
        int mask = 0;
        for (int slot = 0; slot < count; slot++) {
            int id = field[0x28 + slot] & 255;
            if (id > 3 || (mask & (1 << id)) != 0) throw new BadData();
            mask |= 1 << id;
        }
        if (count == 3 && field[0x28] == 0 && field[0x29] == 1 && field[0x2a] == 2
                && opening()) return 1; // Vahn alone during the seeded prologue
        return mask;
    }

    // The live record supplies both cumulative EXP and the next threshold. The
    // retail level curve is used only to locate the start of the progress bar.
    // See COMPANION.md for the US record layout and threshold formula.
    private long threshold(int id,int level) throws BadData {
        if (level==0) return 0;
        long sum=0;
        for (int i=1;i<=level;i++) sum+=i*i/4+1;
        long base=level<17?sum*9999999L/0x140feL:sum*121L;
        if (id==0) return base;
        int divisor=(short)u16(read(0x70a2c+40*level,2),0);
        if (divisor<=0) return -1;
        long adjust=base*20/divisor;
        return id==1?base-adjust:base+adjust;
    }

    private boolean progress(StringBuilder json,int id,int level,boolean field) throws BadData {
        byte[] xp=read(RECORD+STRIDE*id,8);
        long total=u32(xp,0),next=u32(xp,4);
        if (total>9999999L || (level<99 && (next<=total || next>9999999L))) return false;
        json.append(",\"exp\":").append(total);
        if (!field || level==99) return true;
        json.append(",\"nextExp\":").append(next);
        if (threshold(id,level)!=next) return true; // Custom or partially written curve.
        long start=threshold(id,level-1);
        if (start>=0 && start<=total) json.append(",\"levelExp\":").append(start);
        return true;
    }

    // Optional monster record metadata. A bad name never invalidates HP or
    // another slot. Only accept a short, terminated US label inside the block.
    private int monsterLabelAddress(int base) throws BadData {
        long address=u32(read(base,4),0)-0x80000000L;
        return address<base+0x4c || address>=Math.min(base+0x2823c,0x1c5d2c) ? -1 : (int)address;
    }

    private String monsterName(int slot) {
        try {
            int address=monsterLabelAddress(heap(read(MONSTERS+slot*4,4),0));
            return address<0 ? null : label(address,24);
        } catch (BadData bad) { return null; }
    }

    private String nameCheck(int slot) {
        try {
            int address=monsterLabelAddress(heap(read(MONSTERS+slot*4,4),0));
            if (address<0) return "pointer";
            return label(address,24)==null ? "label" : "ok";
        } catch (BadData bad) { return "record"; }
    }

    private String label(int address,int limit) throws BadData {
        byte[] bytes=read(address,limit+1);
        // A leading ^A .. ^H is the monster element glyph in the US font.
        // Do not interpret markup in player names or permit it within a label.
        int start=limit==24 && bytes[0]=='^' && bytes[1]>='A' && bytes[1]<='H' ? 2 : 0;
        boolean letter=false;
        for (int i=start;i<=limit;i++) {
            int c=bytes[i]&255;
            if (c==0 || (i==limit && limit==9))
                return letter?new String(bytes,start,i-start,StandardCharsets.US_ASCII).trim():null;
            if ((c>='A' && c<='Z') || (c>='a' && c<='z')) letter=true;
            else if (limit==24 && c=='$' && i+2<=limit && (bytes[i+1]=='2'||bytes[i+1]=='3') && bytes[i+2]==0)
                return letter?new String(bytes,start,i-start,StandardCharsets.US_ASCII).trim()+" Lv "+(char)bytes[i+1]:null;
            else if ((c<'0' || c>'9') && " .'-!?:()/".indexOf(c)<0) return null;
        }
        return null;
    }

    // ctx +0x13 also holds stale slots during setup, group prompts and cleanup.
    // Accept it only in the documented member menus and action phases.
    private static String phase(byte[] ctx,int seat) {
        if (seat!=(ctx[0x13]&255)) return null;
        int flow=ctx[6]&255,state=ctx[7]&255;
        if (seat<3 && (flow==0x28 || flow==0x3c || flow==0x46 || flow==0x50 ||
            (flow>=0x5a && flow<=0x5e) || (flow>=0x64 && flow<=0x67) || flow==0x78))
            return "command";
        if (flow==0xff && ((state>=0x14 && state<=0x19) || (state>=0x1e && state<=0x20) ||
            (state>=0x28 && state<=0x2e) || (state>=0x32 && state<=0x38) ||
            (state>=0x3c && state<=0x40) || (state>=0x46 && state<=0x48) ||
            (state>=0x64 && state<=0x6b) || (state>=0x6e && state<=0x71))) return "action";
        return null;
    }

    private static void details(StringBuilder json,String name,byte[] stats,byte[] ctx,int seat) {
        if (name!=null) json.append(",\"name\":\"").append(name).append('"');
        if (ctx==null) return;
        // Only named, unambiguous status flags. Rot combines three limb flags.
        int mask=u16(stats,0x16e-0x14c)&0x1c3f;
        if (mask!=0) json.append(",\"status\":").append(mask);
        String turn=phase(ctx,seat);
        if (turn!=null && u16(stats,0)>0 && (mask&4)==0) {
            json.append(",\"turn\":\"").append(turn).append('"');
        }
    }

    private static void numbers(StringBuilder json,byte[] data,int offset,int count) {
        json.append('[');
        for (int i=0;i<count;i++) {
            if (i>0) json.append(',');
            json.append(data[offset+i]&255);
        }
        json.append(']');
    }

    // Field records persist through battles, but the game uses the actor copies for
    // live vitals. Show both even if a single bad slot made snapshot() return loading.
    private String evidence() throws BadData {
        int mode=u16(read(MODE,2),0);
        StringBuilder json=new StringBuilder(1536).append("{\"mode\":").append(mode);
        if (mode!=FIELD && mode!=BATTLE) return json.append(",\"error\":\"mode\"}").toString();
        byte[] field=read(0x84570,48);
        int count=field[0x24]&255;
        json.append(",\"frames\":").append(u32(field,0)).append(",\"gold\":").append(u32(field,0x2c))
            .append(",\"flag225\":").append(storyFlag(0x225)).append(",\"flag227\":").append(storyFlag(0x227))
            .append(",\"opening\":").append(opening()).append(",\"rosterCount\":").append(count)
            .append(",\"rosterIds\":");
        numbers(json,field,0x28,Math.min(count,4));
        json.append(",\"mask\":");
        try { json.append(rosterMask(field)); }
        catch (BadData bad) { json.append("null,\"rosterError\":\"invalid\""); }
        json.append(",\"heroes\":[");
        for (int id=0;id<HERO.length;id++) {
            int base=RECORD+id*STRIDE;
            byte[] xp=read(base,8), s=read(base+0x104,45);
            if (id>0) json.append(',');
            json.append("{\"id\":").append(id).append(",\"level\":").append(s[44]&255)
                .append(",\"hp\":").append(u16(s,2)).append(",\"maxHp\":").append(u16(s,0))
                .append(",\"mp\":").append(u16(s,6)).append(",\"maxMp\":").append(u16(s,4))
                .append(",\"ap\":").append(u16(s,10)).append(",\"exp\":").append(u32(xp,0))
                .append(",\"nextExp\":").append(u32(xp,4)).append('}');
        }
        json.append(']');
        if (mode==BATTLE) battleEvidence(json);
        return json.append('}').toString();
    }

    private void battleEvidence(StringBuilder json) throws BadData {
        byte[] seats=read(0x7bd10,0x62);
        int ready=seats[0x61]&255;
        json.append(",\"ready\":").append(ready);
        if (ready!=255) { json.append(",\"error\":\"setup\""); return; }
        byte[] ctx;
        try { ctx=read(heap(seats,0x14),0x14); }
        catch (BadData bad) { json.append(",\"error\":\"context\""); return; }
        int party=ctx[0]&255, foes=ctx[1]&255;
        json.append(",\"partyCount\":").append(party).append(",\"enemyCount\":").append(foes)
            .append(",\"flow\":").append(ctx[6]&255).append(",\"state\":").append(ctx[7]&255)
            .append(",\"active\":").append(ctx[0x13]&255).append(",\"seats\":");
        numbers(json,seats,0,Math.min(party,3));
        if (party<1 || party>3 || foes<1 || foes>5) {
            json.append(",\"error\":\"counts\"");
            return;
        }
        byte[] pointers=read(ACTORS,32);
        json.append(",\"actors\":[");
        for (int i=0;i<party+foes;i++) {
            int seat=i<party ? i : i-party+3;
            if (i>0) json.append(',');
            json.append("{\"seat\":").append(seat);
            if (seat>=3) json.append(",\"nameCheck\":\"").append(nameCheck(seat-3)).append('"');
            if (seat<3 && (seats[seat]<1 || seats[seat]>4)) json.append(",\"error\":\"seat\"");
            else actorEvidence(json,pointers,seat);
            json.append('}');
        }
        json.append(']');
    }

    private void actorEvidence(StringBuilder json,byte[] pointers,int seat) {
        try {
            int actor=heap(pointers,seat*4);
            byte[] s=read(actor+0x14c,seat<3 ? 38 : 36);
            int hp=u16(s,0), max=u16(s,2);
            json.append(",\"actorId\":").append(actor/4).append(",\"hp\":").append(hp)
                .append(",\"maxHp\":").append(max).append(",\"status\":").append(u16(s,34));
            if (seat<3) json.append(",\"mp\":").append(u16(s,4)).append(",\"maxMp\":").append(u16(s,6))
                .append(",\"ap\":").append(u16(s,36));
            if (max==0 || hp>max) json.append(",\"error\":\"hp\"");
        } catch (BadData bad) { json.append(",\"error\":\"actor\""); }
    }

    // A roster record holds 15 learnable Arts. Noa skips IDs 2 and 3.
    // The spare sixteenth byte is not a retail Super Art history. Unknown or
    // malformed lists must never turn a whole guide into "Unlearned".
    private int learnedArts(StringBuilder json,int id) throws BadData {
        int address=RECORD+STRIDE*id+0x185;
        int count=ram.get(address)&255;
        if (count>15) return 0;
        byte[] ids=read(address+1,count);
        int mask=0;
        for (byte entry:ids) {
            int skill=entry&255;
            if (skill>(id==1?16:14) || (id==1 && (skill==2 || skill==3)) ||
                    (mask&(1<<skill))!=0) return 0;
            mask|=1<<skill;
        }
        json.append(",\"learned\":");
        numbers(json,ids,0,count);
        return mask;
    }

    private int commandCost(int table,int code) throws BadData {
        return ram.get(heap(read(table+4*code,4),0)+0x74)&255;
    }

    // The US action table is indexed by battle seat and action constant.
    // Each entry points directly at a strike run (art record +0x24).
    // Only aggregate multipliers cross the bridge. Bad or absent records
    // fall back independently and must never interrupt the HP snapshot.
    private static final int[] WEIGHT={12,18,20,22,28};
    static byte[] artPower(ByteBuffer memory,int seat,int hero) {
        if (!inBattle(memory) || seat<0 || seat>=3 || hero<0 || hero>=3) return null;
        LiveParty live=new LiveParty(memory.duplicate());
        int count=hero==1?24:hero==0?22:21;
        byte[] slots;
        try {
            int table=heap(live.read(0x1c9360+4*seat,4),0);
            slots=live.read(table+4*0x1b,4*count);
        } catch (BadData bad) { return null; }
        byte[] sums=new byte[count];
        boolean any=false;
        for (int i=0;i<count;i++) {
            if (u32(slots,4*i)==0) continue;
            int address;
            try { address=heap(slots,4*i); }
            catch (BadData bad) { continue; }
            if (memory.get(address+0x74)!=0) continue;
            int sum=0;
            for (int hit=0;hit<4;hit++) {
                int code=memory.get(address+hit)&255;
                if (code==0) break;
                if (code<0x0c || code>0x1f) { sum=0; break; }
                sum+=WEIGHT[(code-0x0c)%5];
            }
            if (sum>0) {
                sums[i]=(byte)sum;
                any=true;
            }
        }
        return any?sums:null;
    }

    private static boolean validCosts(int l,int r,int u,int d,int id) {
        int arm=id==1?r:l;
        return u==30 && d==30 && (id==1?l:r)==30 && (arm==30 || arm==42 || arm==54);
    }

    // AGL is the full bar for this actor, including Spirit. Each direction
    // consumes a separate amount of that bar. It is distinct from Art AP.
    private void attack(StringBuilder json,byte[] stats,byte[] ctx,int context,
                        int actor,int seat,int id,int learned) throws BadData {
        int gauge=u16(stats,8), base=u16(stats,10), status=u16(stats,34);
        if (gauge<1 || gauge>288) return;
        json.append(",\"gauge\":").append(gauge);
        if (base>0 && base<=288) json.append(",\"baseGauge\":").append(base);
        if ((status&0x38)!=0) {
            json.append(",\"blocked\":\"");
            if ((status&8)!=0) json.append('L');
            if ((status&16)!=0) json.append('R');
            if ((status&32)!=0) json.append("UD");
            json.append('"');
        }
        int character=RECORD+STRIDE*id;
        if ((u16(read(character+0xf8,2),0)&0x800)!=0) json.append(",\"halfAP\":true");
        // The special-attack marker follows the combat seat. The learned IDs
        // follow the character, even after a party reorder. Noa's Hurricane
        // Kick spans three animation records, leaving holes at IDs 2 and 3.
        if (ram.get(context+0x25f+seat)!=0) {
            json.append(",\"miracle\":true");
            int hyper=0;
            if ((learned&(1<<(id==1?5:3)))!=0) hyper|=1;
            if ((learned&(1<<(id==1?4:2)))!=0) hyper|=2;
            if ((learned&2)!=0) hyper|=4;
            json.append(",\"hyper\":").append(hyper);
        }
        int l=0,r=0,u=0,d=0;
        boolean entering=(ctx[6]&255)==0x50 && seat==(ctx[0x13]&255);
        if (entering) {
            // The live pennants are in L U D R order. Only trust the current
            // seat in the actual input state, never the previous command.
            byte[] widths=read(context+0x14,4);
            l=widths[0]&255; u=widths[1]&255; d=widths[2]&255; r=widths[3]&255;
        }
        if (!validCosts(l,r,u,d,id)) {
            try {
                int table=heap(read(0x1c9360+4*seat,4),0);
                l=commandCost(table,0x0c); r=commandCost(table,0x0d);
                d=commandCost(table,0x0e); u=commandCost(table,0x0f);
            } catch (BadData bad) { return; }
            if (!validCosts(l,r,u,d,id)) return;
        }
        json.append(",\"costs\":{\"L\":").append(l).append(",\"R\":").append(r)
            .append(",\"U\":").append(u).append(",\"D\":").append(d).append('}');
        byte[] powers=artPower(ram,seat,id);
        if (powers!=null) {
            json.append(",\"artPower\":");
            numbers(json,powers,0,powers.length);
        }
        if (!entering) return;
        int n=ram.get(context+0x19)&255;
        if (n==0 || n>9) return;
        StringBuilder input=new StringBuilder();
        int spent=0;
        for (int i=0; i<n; i++) {
            int code=(ram.get(actor+0x1df+i)&255)-12;
            if (code<0 || code>3) return;
            input.append("LRDU".charAt(code));
            spent+=code==0?l:code==1?r:code==2?d:u;
        }
        int remaining=u16(read(context+0x6dc,2),0);
        if (spent+remaining==gauge)
            json.append(",\"entry\":\"").append(input).append("\",\"remaining\":").append(remaining);
    }

    private String snapshot(boolean paused, int[] models, boolean[] idle) throws BadData {
        int mode = u16(read(MODE,2),0);
        boolean battle = mode == BATTLE;
        if (mode != FIELD && !battle) return "loading";
        byte[] field = read(0x84570,48);
        int present = rosterMask(field);
        int count = field[0x24], used = 0;
        byte[] seats = null, pointers = null, groups = null;
        int monsters = 0, context = 0;
        if (battle) {
            seats = read(0x7bd10, 0x62);
            if ((seats[0x61]&255) != 0xff) return "loading";
            context = heap(seats,0x14);
            groups = read(context,0x14);
            count = groups[0];
            monsters = groups[1];
            if (count < 1 || count > 3 || monsters < 1 || monsters > 5) return "loading";
            pointers = read(ACTORS,32);
        }
        // New Game initializes 0x8008459C to 500 before the opening scripts
        // finish. On the US opening, the in-game menu reads 0 G at this point.
        // Correct only that seeded value, without ever changing RAM or the card.
        long gold = u32(field,0x2c);
        if (!battle && present == 1 && gold == 500 && opening()) gold = 0;
        StringBuilder json = new StringBuilder("{\"battle\":").append(battle)
                .append(",\"paused\":").append(paused)
                .append(",\"frames\":").append(u32(field,0))
                .append(",\"gold\":").append(gold).append(",\"party\":[");
        int added = 0;
        boolean livingHero=false;
        // Battle setup may seed all three default seat IDs (FUN_80055B20).
        // Respect the combatant count and the field roster before following a
        // pointer. Keep the original seat index so reorders still map to the
        // correct gauges. Monster records always start at seat 3.
        for (int seat = 0; seat < count; ++seat) {
            int id = battle ? seats[seat]-1 : field[0x28+seat];
            // One-based battle ID 4 is the AI guest, outside the three Arts lists.
            if (id == 3 || (battle && id == -1)) continue;
            if (id < 0 || id > 2 || (used & (1<<id)) != 0) return "loading";
            if ((present & (1 << id)) == 0) continue;
            used |= 1<<id;
            byte[] record = read(RECORD+STRIDE*id+0x104,45);
            int level = record[44]&255;
            if (level < 1 || level > 99) return "loading";
            byte[] stats = battle ? read(heap(pointers,4*seat)+0x14c,38) : record;
            int hp = u16(stats,battle ? 0 : 2), max = u16(stats,battle ? 2 : 0);
            int mp = u16(stats,battle ? 4 : 6), mpMax = u16(stats,battle ? 6 : 4);
            int ap = u16(stats,battle ? 36 : 10);
            if (added++ != 0) json.append(',');
            json.append("{\"hero\":\"").append(HERO[id]).append("\",\"level\":")
                    .append(level).append(',').append(health(hp,max))
                    .append(",\"mp\":").append(mp).append(",\"maxMp\":").append(mpMax);
            if (ap <= 100) json.append(",\"ap\":").append(ap);
            String name=label(RECORD+STRIDE*id+0x2a7,9);
            if (battle && hp>0 && (u16(stats,34)&4)==0) livingHero=true;
            details(json,HERO[id].equals(name)?null:name,stats,groups,seat);
            int learned=learnedArts(json,id);
            progress(json,id,level,!battle);
            if (battle) attack(json,stats,groups,context,heap(pointers,seat*4),seat,id,learned);
            json.append("}");
        }
        if (added == 0) return "loading";
        json.append("],\"enemies\":[");
        for (int i = 0; i < monsters; ++i) {
            int actor = heap(pointers, (i+3)*4);
            byte[] stats = read(actor+0x14c,36);
            if (i > 0) json.append(',');
            // Word index within emulated RAM distinguishes identical foes across adjacent readings.
            json.append('{').append(health(u16(stats,0),u16(stats,2)))
                    .append(",\"actorId\":").append(actor/4);
            details(json,monsterName(i),stats,groups,i+3);
            int block=-1;
            try { block=heap(read(MONSTERS+4*i,4),0); }
            catch (BadData bad) { /* The actor may already have the relocated mesh. */ }
            int slot=MonsterModel.slot(ram,actor,block);
            if (slot>=0) {
                json.append(",\"modelSlot\":").append(slot);
                if (models!=null && slot<models.length && models[slot]==0) models[slot]=actor/4;
                // The US Begin/Run prompt (flow 0x1e) uses the wide battle camera.
                // Individual commands can point solely at the hero. Don't spend
                // the capture budget there or treat the group prompt as a turn.
                // The active seat at this prompt can be stale.
                if (idle!=null && idle.length>0 && !paused && livingHero && monsters==1
                        && (groups[6]&255)==0x1e
                        && u16(stats,0)>0 && (u16(stats,34)&4)==0) idle[0]=true;
            }
            json.append('}');
        }
        return json.append("]}").toString();
    }
}
