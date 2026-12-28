package com.mistfall.legaia;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Drive the same reader + recorder pipeline as Swan with synthetic US counters. */
public final class BattleRecorderTest implements BattleRecorder.Host {
    private final ByteBuffer ram=ByteBuffer.allocate(2097152).order(ByteOrder.LITTLE_ENDIAN);
    private final BattleRecorder recorder=new BattleRecorder(this);
    private int requested;
    private long requestedAt;
    private boolean unmounted;
    private String status;
    private static final byte[] JPEG={(byte)255,(byte)216,(byte)255,(byte)217};

    @Override public void reportStatus(String json) { status=json; }
    @Override public void requestPicture(int id,long time) {
        if (unmounted) throw new IllegalStateException("Surface lost");
        requested=id;
        requestedAt=time;
    }

    private static void check(boolean ok,String message) {
        if (!ok) throw new AssertionError(message);
    }

    private int read(long ms,boolean mark) {
        return recorder.record(ram,LiveParty.read(ram,mark),ms,ms*60/1000,mark?0:100,false,mark,mark);
    }

    private byte[] archive() throws Exception {
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        recorder.snapshot().write(out,"test",null);
        return out.toByteArray();
    }

    private static String report(byte[] bytes) throws Exception {
        try (ZipInputStream in=new ZipInputStream(new ByteArrayInputStream(bytes))) {
            for (ZipEntry e;(e=in.getNextEntry())!=null;) {
                if (!"report.json".equals(e.getName())) continue;
                ByteArrayOutputStream json=new ByteArrayOutputStream();
                byte[] buf=new byte[1024];
                for (int n;(n=in.read(buf))!=-1;) json.write(buf,0,n);
                return new String(json.toByteArray(),StandardCharsets.UTF_8);
            }
        }
        throw new AssertionError("Missing report");
    }

    private void run(String[] args) throws Exception {
        ram.putShort(0x7b83c,(short)3).put(0x84594,(byte)1).putInt(0x84598,0x03020100);
        int p=0x8480c;
        ram.putShort(p,(short)200).putShort(p+2,(short)180).putShort(p+4,(short)60)
                .putShort(p+6,(short)48).putShort(p+10,(short)45).put(p+44,(byte)1).putInt(0x8470c,121);
        check(read(100,false)==0 && !recorder.running(),"must opt in");
        recorder.start(false);
        int first=read(200,true);
        recorder.view(first,"{\"gold\":\"0 G\"}");
        recorder.stop();
        check(!recorder.pending() && requested==0 && read(300,false)==0,"data only");
        String json=report(archive());
        check(json.contains("\"hp\":180") && json.contains("\"view\":{\"gold\":\"0 G\"}") &&
                json.contains("\"mark\":true") && json.contains("\"paused\":true"),"paused data and view");

        recorder.clear();
        recorder.start(true);
        read(500,false);
        check(requested==0,"no automatic field photos");
        ram.putShort(0x7b83c,(short)21);
        int loading=read(750,false);
        check(requested==loading,"record battle setup even before decoding");
        recorder.picture(loading,null,0);
        ram.put(0x7bd71,(byte)255).putInt(0x7bd10,0x00030201).putInt(0x7bd24,0x800eb654)
                .put(0xeb654,(byte)1).put(0xeb655,(byte)1);
        ram.putInt(0x1c9370,0x800ec9e8).putInt(0x1c937c,0x800ed264);
        for (int base:new int[]{0xec9e8,0xed264})
            ram.putShort(base+0x14c,(short)113).putShort(base+0x14e,(short)329).putShort(base+0x170,(short)80);
        int fight=read(1000,false);
        check(requested==fight && requestedAt==1000 && status.contains("\"battles\":1"),"first valid turn");
        recorder.picture(fight,JPEG,17);
        read(4750,false);
        check(!recorder.pending(),"automatic image spacing");
        int later=read(5000,false);
        check(requested==later,"automatic battle capture");
        ram.putShort(0xed264+0x14c,(short)12);
        int marked=read(5250,true);
        check(requested==marked && status.contains("\"marks\":1"),"manual capture between automatic shots");
        recorder.picture(marked,JPEG,3);
        recorder.picture(later,JPEG,326);
        ram.putShort(0x7b83c,(short)3);
        int field=read(5500,false);
        check(requested==field,"field return");
        recorder.stop();
        check(recorder.pending(),"export waits for in-flight work");
        recorder.picture(field,JPEG,9);
        recorder.view(first,"{\"stale\":true}");
        byte[] zip=archive();
        json=report(zip);
        check(json.contains("\"shots\":4") && json.contains("\"shotFailures\":1") &&
                json.contains("\"readings\":null") && json.contains("\"hp\":12,") &&
                json.contains("\"lagMs\":3") && !json.contains("stale"),"export contents");
        if (args.length==1) try (FileOutputStream out=new FileOutputStream(args[0])) { out.write(zip); }

        recorder.clear();
        recorder.start(true);
        int old=read(6000,true);
        recorder.clear();
        recorder.start(true);
        recorder.picture(old,JPEG,5);
        unmounted=true;
        read(6500,true);
        check(!recorder.pending() && recorder.snapshot().shots()==0 && recorder.running() &&
                status.contains("\"failures\":1"),"late callbacks and lost surface");
        System.out.println("Battle recorder lifecycle, marks and delayed images passed");
    }

    public static void main(String[] args) throws Exception { new BattleRecorderTest().run(args); }
}
