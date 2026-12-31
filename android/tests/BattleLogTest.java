package com.mistfall.legaia;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Exercise the recorder and the same streaming ZIP used with Android's file picker. */
public final class BattleLogTest {
    private static final String FIELD="{\"battle\":false,\"party\":[{\"hp\":80,\"maxHp\":90}],\"enemies\":[]}";
    private static final String FIGHT="{\"battle\":true,\"party\":[{\"name\":\"Tester\",\"hp\":35,\"maxHp\":90}],"+
            "\"enemies\":[{\"hp\":15,\"maxHp\":120},{\"hp\":0,\"maxHp\":70}]}";
    private static final String EVIDENCE="{\"mode\":21}", VIEW="{\"delta\":-45}";
    private static final String VERSION="0.5.0-alpha.12.1";
    private static final byte[] JPEG={(byte)255,(byte)216,1,(byte)255,(byte)217};

    private static void check(boolean test) { if (!test) throw new AssertionError(); }
    private static int add(BattleLog log,long ms,String data,boolean mark) {
        return log.add(ms,ms*60/1000,100,false,false,data,EVIDENCE,mark);
    }

    private static Map<String,byte[]> unzip(BattleLog.Snapshot snapshot,String version) throws IOException {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        snapshot.write(out,version,new BattleLog.PortraitReader() {
            @Override public BattleLog.PortraitStats shifts(String view) {
                if (view.contains("\"result\":\"unsafe\"")) {
                    BattleLog.PortraitStats stats=new BattleLog.PortraitStats(null,0,0,0,null,null);
                    stats.source(225,211,154);
                    if (view.contains("\"missing\"")) stats.misses(5,2);
                    stats.selection("unsafe",3721,200,3140,320,61);
                    stats.live(188,179,8);
                    if (view.contains("\"timing\"")) stats.timing(175,5872,117,5,2,4,1,2,1,1);
                    if (view.contains("\"motion\"")) {
                        stats.starved(4);
                        stats.motion(175,241,822,608,3);
                    }
                    if (view.contains("\"guard\"")) stats.guard(7,3,2,4,1,256,126);
                    return stats;
                }
                if (view.contains("\"result\":\"relaxed\"")) {
                    BattleLog.PortraitStats stats=new BattleLog.PortraitStats("pending",52,52,25,null,null);
                    stats.source(165,155,105);
                    stats.selection("relaxed",3721,0,3674,47,0);
                    return stats;
                }
                if (view.contains("\"result\":\"waiting\"")) {
                    BattleLog.PortraitStats stats=new BattleLog.PortraitStats(null,0,0,0,null,null);
                    stats.source(0,0,0);
                    stats.selection("waiting",0,0,0,0,0);
                    return stats;
                }
                if (view.contains("\"state\":\"pending\""))
                    return new BattleLog.PortraitStats("pending",60,0,0,null,null);
                if (view.contains("\"state\":\"failed\""))
                    return new BattleLog.PortraitStats("failed",0,0,0,null,null);
                check(view.contains("\"state\":\"locked\""));
                return new BattleLog.PortraitStats("locked",90,83,73,
                        new BattleLog.Shift(363,6,382,12,382,6),
                        new BattleLog.Shift(425,310,780,920,506,411));
            }
        });
        Map<String,byte[]> files=new HashMap<>();
        try (ZipInputStream zip=new ZipInputStream(new ByteArrayInputStream(out.toByteArray()))) {
            byte[] buf=new byte[8192];
            for (ZipEntry e;(e=zip.getNextEntry())!=null;) {
                ByteArrayOutputStream file=new ByteArrayOutputStream();
                int n;
                while ((n=zip.read(buf))!=-1) file.write(buf,0,n);
                if (e.getName().endsWith(".jpg")) {
                    check(e.getMethod()==ZipEntry.STORED && e.getSize()==file.size());
                    check(e.getCompressedSize()==file.size());
                    CRC32 crc=new CRC32();
                    crc.update(file.toByteArray());
                    check(e.getCrc()==crc.getValue());
                }
                check(files.put(e.getName(),file.toByteArray())==null);
            }
        }
        return files;
    }

    private static String text(Map<String,byte[]> files,String name) {
        return new String(files.get(name),StandardCharsets.UTF_8);
    }

    private static void timeline() throws IOException {
        BattleLog log=new BattleLog();
        check(!log.running() && add(log,100,FIELD,false)==0);
        log.start(true);
        check(log.running() && log.pictures());
        add(log,5000,FIELD,false);
        int id=add(log,5250,FIGHT,true);
        add(log,5500,"loading",false);
        add(log,5750,FIGHT,false);
        check(log.battles()==1);
        add(log,6000,"loading",false);
        add(log,9250,FIGHT,false);
        check(log.battles()==2);
        add(log,9500,FIELD,false);
        int last=log.add(9750,990,0,true,true,FIGHT,EVIDENCE,false);
        check(log.battles()==3 && log.size()==8 && last==8);
        log.stop();
        check(!log.running() && add(log,10000,FIELD,false)==0);
        BattleLog.Snapshot before=log.snapshot();
        byte[] copy=JPEG.clone();
        log.view(id,VIEW);
        log.picture(id,copy,17);
        copy[2]=0;
        log.picture(last,null,0);
        log.picture(last,new byte[256*1024+1],0);
        log.picture(last,new byte[]{1,2,3,4},0);
        check(log.shots()==1 && log.shotFailures()==3);
        BattleLog.Snapshot saved=log.snapshot();
        log.view(id,"{}");
        log.picture(last,JPEG,0);
        log.start(false);
        int next=add(log,20000,FIGHT,false);
        log.view(last,VIEW);
        log.view(next,"{"+String.join("",Collections.nCopies(2100,"é"))+"}");
        log.picture(last,JPEG,0);
        log.picture(next,JPEG,0);
        check(next>last && log.shots()==0 && !log.pictures() && log.shotFailures()==0);
        check(saved.shots()==1 && saved.size()==8 && before.shots()==0);
        check(!text(unzip(before,VERSION),"report.json").contains("\"view\""));
        Map<String,byte[]> files=unzip(saved,VERSION);
        check(files.size()==4 && Arrays.equals(files.get("screens/2.jpg"),JPEG));
        String csv=text(files,"timeline.csv"), json=text(files,"report.json");
        check(csv.contains("2,250,315,battle,1,100,false,false,MARK,HP 35/90,HP 15/120 | 0/70,screens/2.jpg,17"));
        check(!csv.contains("Tester") && csv.split("\r\n").length==9);
        check(json.contains("\"evidence\":"+EVIDENCE+",\"view\":"+VIEW+",\"picture\":\"screens/2.jpg\",\"lagMs\":17"));
        check(json.contains("\"readings\":null") && json.contains("\"readings\":"+FIGHT));
        check(json.contains("\"shots\":1,\"shotFailures\":3") && json.contains("\"battles\":3"));
        check(json.contains("\"fast\":true,\"paused\":true") && json.contains(VERSION));
        check(text(files,"SUMMARY.txt").contains("Manual marks           1"));
        String fresh=text(unzip(log.snapshot(),"unexpected / user string"),"report.json");
        check(!fresh.contains("\"view\"") && !fresh.contains("user string") && fresh.contains("\"ms\":0,"));
        log.clear();
        check(!log.running() && log.size()==0 && log.shots()==0 && log.battles()==0);
        try {
            saved.write(new OutputStream() {
                @Override public void write(int b) throws IOException { throw new IOException("Full"); }
            },VERSION,null);
            throw new AssertionError("Failed export reported success");
        } catch (IOException expected) { check(unzip(saved,VERSION).size()==4); }
    }

    private static void retention() throws IOException {
        BattleLog log=new BattleLog();
        log.start(true);
        int old=add(log,0,FIGHT,true);
        for (int i=1;i<=18;++i) add(log,250L*i,FIGHT,false);
        for (int i=19;i>=1;--i) log.picture(i,JPEG,1);
        Map<String,byte[]> files=unzip(log.snapshot(),VERSION);
        check(log.shots()==16 && files.size()==19 && log.marks()==1);
        check(files.containsKey("screens/1.jpg") && files.containsKey("screens/19.jpg"));
        check(!files.containsKey("screens/4.jpg"));
        for (int i=20;i<=36;++i) log.picture(add(log,250L*i,FIGHT,true),JPEG,2);
        files=unzip(log.snapshot(),VERSION);
        check(log.shots()==16 && files.containsKey("screens/36.jpg") && !files.containsKey("screens/20.jpg"));
        for (int i=37;i<=2436;++i) add(log,250L*i,"loading",false);
        log.view(old,VIEW);
        log.picture(old,JPEG,3);
        check(log.size()==2400 && log.dropped()==36 && log.shots()==0 && log.battles()==0 && log.marks()==0);
        for (int i=2437;i<=4900;++i) add(log,250L*i,FIGHT,false);
        check(log.battles()==1 && log.dropped()==2500);
        String json=text(unzip(log.snapshot(),VERSION),"report.json");
        check(json.contains("\"id\":2501,") && !json.contains("\"id\":2500,"));
        check(!json.contains("screens/") && !json.contains("\"view\""));
        log.start(true);
        int next=add(log,0,FIGHT,false);
        log.picture(old,JPEG,2);
        log.view(old,VIEW);
        check(log.shots()==0 && next>old && log.dropped()==0 && log.size()==1);
    }

    private static void diagnostics() throws IOException {
        BattleLog log=new BattleLog();
        log.start(false);
        String waiting="{\"capture\":{\"selection\":{\"result\":\"waiting\"}}}";
        String unsafe="{\"capture\":{\"selection\":{\"result\":\"unsafe\"}}}";
        String relaxed="{\"capture\":{\"selection\":{\"result\":\"relaxed\"},\"lock\":{\"state\":\"pending\"}}}";
        log.view(add(log,0,FIGHT,false),waiting);
        log.view(add(log,250,FIGHT,false),unsafe);
        log.view(add(log,500,FIGHT,false),unsafe);
        log.view(add(log,750,FIGHT,false),waiting); // A cleared lineup must not hide the rejection.
        add(log,1000,FIELD,false);
        log.view(add(log,1250,FIGHT,false),relaxed);
        add(log,1500,FIELD,false);
        log.view(add(log,1750,FIGHT,false),waiting);
        String summary=text(unzip(log.snapshot(),"0.5.0-alpha.14.7"),"SUMMARY.txt");
        check(summary.contains("Battle 1\n  Idle captures    PGXP enabled on 211/225 frames"));
        check(summary.contains("Subpixel coordinates used on 154/225 frames"));
        check(summary.contains("unsafe (no safe forward loop)") && !summary.contains("Portrait lock failed"));
        check(summary.contains("3721 windows    Rejected for size 200    jump 3140    scale 320    still 61"));
        check(summary.contains("188 received    179 drawn    8 dropped") && summary.split("Live portrait").length==2);
        check(summary.contains("Battle 2    PGXP enabled on 52/52 steps"));
        check(summary.contains("PGXP enabled on 155/165 frames") && summary.contains("relaxed (fallback forward loop selected)"));
        check(summary.contains("Portrait lock pending.") && summary.contains("Battle 3\n  No idle frames captured."));
        check(!summary.contains("0/0 frames"));
        check(!summary.contains("Live pacing") && !summary.contains("Live drops"));
    }

    private static void liveTiming() throws IOException {
        BattleLog log=new BattleLog();
        log.start(false);
        // No saved loop. Multiple bursts have fewer intervals than drawn - 1.
        String timed="{\"capture\":{\"selection\":{\"result\":\"unsafe\"},\"live\":{\"timing\":{}}}}";
        log.view(add(log,0,FIGHT,false),timed);
        log.view(add(log,250,FIGHT,false),"{\"capture\":{\"selection\":{\"result\":\"waiting\"}}}");
        String summary=text(unzip(log.snapshot(),"0.5.0-alpha.14.8"),"SUMMARY.txt");
        check(summary.contains("Live pacing    29.8 draws/s over 5872 ms    Longest gap 117 ms"));
        check(summary.contains("Gaps over 50 ms    5    Over 100 ms    2"));
        check(summary.contains("Live drops    Late 4    Queue full 1    Decode 2    Cleared 1"));
        check(summary.contains("Packet timeouts    1") && summary.contains("Display FPS is unmeasured."));
        check(!summary.contains("Live edge shift    ") && !summary.contains("Missed captures    "));

        BattleLog.PortraitStats first=new BattleLog.PortraitStats(null,0,0,0,null,null);
        first.live(3,1,2);
        first.timing(0,0,0,0,0,0,0,0,2,0);
        StringBuilder report=new StringBuilder();
        first.append(report,1);
        check(report.toString().contains("Live pacing unmeasured.") && report.indexOf("draws/s")==-1);
        check(report.toString().contains("Cleared 2"));

        BattleLog.PortraitStats bad=new BattleLog.PortraitStats(null,0,0,0,null,null);
        bad.live(12,10,2);
        bad.timing(10,330,34,0,0,2,0,0,0,0); // More intervals than possible
        bad.timing(9,330,50,1,0,2,0,0,0,0); // Exactly 50 ms is below the first threshold
        bad.timing(9,330,100,1,1,2,0,0,0,0);
        bad.timing(9,330,115,1,2,2,0,0,0,0);
        bad.timing(9,330,114,1,1,1,0,0,0,0); // Missing drop
        bad.timing(9,330,114,1,1,2,0,0,0,-1);
        bad.timing(9,330,114,1,1,Integer.MAX_VALUE,Integer.MAX_VALUE,4,0,0);
        report.setLength(0);
        bad.append(report,1);
        check(report.indexOf("10 drawn")>=0 && report.indexOf("Live pacing")==-1);
    }

    private static void liveMotion() throws IOException {
        BattleLog log=new BattleLog();
        log.start(false);
        String view="{\"capture\":{\"selection\":{\"result\":\"unsafe\"},\"source\":{\"missing\":5,\"partial\":2},"+
                "\"live\":{\"timing\":{\"starved\":4},\"motion\":{}}}}";
        log.view(add(log,0,FIGHT,true),view);
        String summary=text(unzip(log.snapshot(),"0.5.0-alpha.14.9"),"SUMMARY.txt");
        check(summary.contains("Missed captures    5    Frames discarded from partial batches    2"));
        check(summary.contains("Draws delayed waiting for a pose    4"));
        check(summary.contains("Live edge shift    175 pairs    Mean 2.41 px    Peak 8.22 px    Last 6.08 px    Over 6 px    3"));
        check(!summary.contains("  Saved loop\n") && !summary.contains("Live pose checks"));

        BattleLog.PortraitStats stats=new BattleLog.PortraitStats(null,0,0,0,null,null);
        stats.source(8,8,8);
        stats.misses(1,9);
        stats.misses(-1,0);
        stats.live(8,8,0);
        stats.timing(5,167,34,0,0,0,0,0,0,0);
        stats.starved(-1);
        stats.starved(9);
        stats.motion(6,40,500,0,0); // Cannot bridge bursts.
        stats.motion(5,40,600,0,1); // Exactly 6 px is below the threshold.
        stats.motion(5,40,601,0,0);
        stats.motion(5,40,601,0,6);
        stats.motion(5,40,601,602,1);
        stats.motion(5,40,17962,0,1);
        stats.motion(0,0,1,0,0);
        StringBuilder report=new StringBuilder();
        stats.append(report,1);
        check(report.indexOf("Missed captures")==-1 && report.indexOf("Live edge")==-1 &&
                report.indexOf("delayed")==-1 && report.indexOf("Live pacing")>=0);
        stats.motion(5,120,600,0,0);
        report.setLength(0);
        stats.append(report,1);
        check(report.indexOf("Peak 6.00 px")>=0);
    }

    private static void liveGuard() throws IOException {
        BattleLog log=new BattleLog();
        log.start(false);
        String view="{\"capture\":{\"selection\":{\"result\":\"unsafe\"},"+
                "\"live\":{\"timing\":{},\"motion\":{},\"guard\":{}}}}";
        log.view(add(log,0,FIGHT,true),view);
        String trace="{\"stream\":2,\"tap\":205,\"now\":211,\"rows\":[[179,690,200,33,1392,0,5,2,17]]}";
        log.view(add(log,250,FIGHT,true),view.replace("\"guard\":{}", "\"guard\":{},\"trace\":"+trace));
        Map<String,byte[]> zip=unzip(log.snapshot(),"0.5.0-alpha.14.11");
        check(text(zip,"report.json").contains(trace));
        String summary=text(zip,"SUMMARY.txt");
        check(summary.contains("tools/check-battle.py --frames"));
        check(summary.contains("Live pose checks    Flagged 7    Held 3    Unconfirmed 2    Shown as movement 2"));
        check(summary.contains("Incoming span changes ≥15%    4    Peak 25.6%"));
        check(summary.contains("Frame expansions ≥10%    1    Peak 12.6%"));
        check(summary.contains("188 received    179 drawn    8 dropped"));

        BattleLog.PortraitStats stats=new BattleLog.PortraitStats(null,0,0,0,null,null);
        stats.live(8,8,0);
        stats.timing(5,167,34,0,0,0,0,0,0,0);
        stats.guard(6,0,0,0,0,0,0); // More suspects than live intervals.
        stats.guard(2,2,1,0,0,100,0);
        stats.guard(1,0,0,2,0,151,0);
        stats.guard(1,1,0,0,8,0,100);
        stats.guard(1,0,0,0,0,151,0);
        stats.guard(1,0,0,1,0,149,0);
        stats.guard(1,0,0,0,1,0,99);
        stats.guard(1,0,0,0,0,0,101);
        stats.guard(1,0,0,1,0,63001,0);
        stats.guard(1,0,0,0,1,100,137001);
        stats.guard(1,0,-1,0,0,0,0);
        stats.guard(1,Integer.MAX_VALUE,Integer.MAX_VALUE,0,0,0,0);
        StringBuilder report=new StringBuilder();
        stats.append(report,1);
        check(report.indexOf("Live pose checks")==-1 && report.indexOf("Live pacing")>=0);

        // A rounded 15.0% or 10.0% peak can fall on either side of the raw threshold.
        stats.guard(0,0,0,0,0,150,100);
        stats.guard(1,0,1,1,1,150,100);
        stats.guard(0,0,0,0,1,0,330); // An expansion need not be a suspect.
        report.setLength(0);
        stats.append(report,1);
        check(report.indexOf("≥15%    0    Peak 15.0%")>=0 && report.indexOf("≥15%    1    Peak 15.0%")>=0);
        check(report.indexOf("≥10%    0    Peak 10.0%")>=0 && report.indexOf("≥10%    1    Peak 10.0%")>=0);
        check(report.indexOf("≥10%    1    Peak 33.0%")>=0);
        BattleLog.PortraitStats first=new BattleLog.PortraitStats(null,0,0,0,null,null);
        first.live(1,1,0);
        first.guard(0,0,0,0,0,0,0);
        report.setLength(0);
        first.append(report,1);
        check(report.indexOf("Live pose checks unmeasured")>=0 && report.indexOf("Peak ")==-1);
    }

    public static void main(String[] args) throws IOException {
        timeline();
        retention();
        diagnostics();
        liveTiming();
        liveMotion();
        liveGuard();
        BattleLog log=new BattleLog();
        log.start(false);
        String lock="{\"capture\":{\"lock\":{\"state\":\"locked\"}}}";
        for(int i=0;i<3;i++) log.view(add(log,i*250,FIGHT,false),lock);
        add(log,800,FIELD,false);
        log.view(add(log,1000,FIGHT,false),"{\"capture\":{\"lock\":{\"state\":\"pending\"}}}");
        add(log,1250,FIELD,false);
        log.view(add(log,1500,FIGHT,false),"{\"capture\":{\"lock\":{\"state\":\"failed\"}}}");
        String summary=text(unzip(log.snapshot(),"0.5.0-alpha.14.6"),"SUMMARY.txt");
        check(summary.contains("Battle 1    PGXP enabled on 83/90 steps    Subpixel coordinates used on 73/90 steps"));
        check(summary.contains("Center    Mean 3.63 → 0.06    Peak 3.82 → 0.12    Wrap 3.82 → 0.06"));
        check(summary.contains("Edge      Mean 4.25 → 3.10    Peak 7.80 → 9.20    Wrap 5.06 → 4.11"));
        check(summary.split("Peak ").length==3);
        check(summary.contains("Battle 2    PGXP enabled on 0/60 steps") && summary.contains("Portrait lock pending."));
        check(summary.contains("Battle 3\n  Portrait lock failed.") && !summary.contains("0/0 steps"));
        System.out.println("PASS battle ZIP, live pacing, capture misses, live edge shift, pose checks, drop reasons, portrait diagnostics, timelines, marks, retained views, late pictures, rolling bounds and write failure");
    }
}
