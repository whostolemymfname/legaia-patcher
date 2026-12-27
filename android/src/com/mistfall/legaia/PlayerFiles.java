package com.mistfall.legaia;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Arrays;

/** Import into private storage once. SwanStation needs seekable local files. */
final class PlayerFiles {
    static final int GAME=1, BIOS=2, CARD=3, EXPORT=4, PACK=5;
    interface Progress { void update(int percent); }
    private final Context app;
    private final File root, game, bios, saves, card, report, activity;
    private final TexturePacks packs;
    final TextureGallery gallery;
    final AutoLibrary automatic;

    PlayerFiles(Context context) {
        this(context.getApplicationContext(),new File(context.getFilesDir(),"player"));
        useMaterials(app);
    }
    private static void useMaterials(final Context application) {
        RimElm.setSource(new RimElm.Source() {
            @Override public InputStream open() throws IOException {
                return application.getAssets().open("rim-elm.luma");
            }
        });
    }
    PlayerFiles(Context context, File directory) {
        app=context;
        root=directory;
        game=new File(root,"Legaia.chd");
        bios=new File(new File(root,"system"),"scph5501.bin");
        saves=new File(root,"saves");
        card=new File(saves,"Legaia.srm");
        bios.getParentFile().mkdirs();
        saves.mkdirs();
        packs=new TexturePacks(new File(systemDir()));
        gallery=new TextureGallery(root,packs);
        automatic=new AutoLibrary(root);
        report=new File(root,"textures.csv");
        activity=new File(root,"texture-activity.csv");
    }
    String gamePath() { return game.getPath(); }
    String systemDir() { return bios.getParent(); }
    String saveDir() { return saves.getPath(); }
    String cardPath() { return card.getPath(); }
    boolean ready() { return game.isFile(); }
    boolean hasCard() { return card.isFile(); }
    boolean hasBios() { return bios.isFile(); }
    String gameName() { return app.getSharedPreferences("player",0).getString("title","Legaia.chd"); }

    int textureCount() { return packs.count(); }
    private static final int REPORT_LIMIT=384*1024;
    private static boolean hasReport(File file) {
        return file.isFile() && file.length()>0 && file.length()<REPORT_LIMIT;
    }
    boolean hasScan() { return hasReport(report); }
    boolean hasActivity() { return hasReport(activity); }
    String readScan(boolean activityOnly) throws IOException {
        File file=activityOnly?activity:report;
        if (!hasReport(file)) throw new IOException("No saved report.");
        return new String(Files.readAllBytes(file.toPath()),java.nio.charset.StandardCharsets.US_ASCII);
    }
    // Never replace a list of real texture IDs with an activity-only report.
    void saveScan(String csv,boolean activityOnly) throws IOException {
        if (csv==null || csv.isEmpty() || csv.length()>=REPORT_LIMIT) throw new IOException("Invalid scan size.");
        File file=activityOnly?activity:report;
        File temp=File.createTempFile("scan-",".part",root);
        try {
            Files.write(temp.toPath(),csv.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
            Files.move(temp.toPath(),file.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        } finally { temp.delete(); }
    }

    static void check(File temp,int type) throws IOException {
        try (DataInputStream in=new DataInputStream(new FileInputStream(temp))) {
            if (type==GAME) {
                byte[] h=new byte[124];
                if (temp.length()<124) throw new IOException("Incomplete CHD.");
                in.readFully(h);
                ByteBuffer b=ByteBuffer.wrap(h);
                if (b.getLong(0)!=0x4d436f6d70724844L || b.getInt(8)!=124 || b.getInt(12)!=5 ||
                        b.getLong(32)<=0 || b.getLong(48)<=0 || b.getLong(48)>=temp.length() ||
                        b.getInt(56)<=0 || b.getInt(60)!=2448)
                    throw new IOException("Choose a version 5 CD CHD of US Legend of Legaia.");
            } else if (type==BIOS) {
                if (temp.length()!=524288) throw new IOException("Choose a 512 KiB US PS1 BIOS dump.");
                // Basic ROM sanity check. Size and extension alone do not identify a BIOS.
                byte[] start=new byte[16];
                in.readFully(start);
                if (Arrays.equals(start,new byte[16])) throw new IOException("Empty BIOS header.");
            } else {
                if (temp.length()!=131072 || in.readUnsignedShort()!=0x4d43)
                    throw new IOException("Choose a raw 128 KiB PS1 memory card.");
                boolean found=false;
                in.readFully(new byte[126]);
                byte[] row=new byte[128];
                for (int i=1;i<=15;i++) {
                    in.readFully(row);
                    if (row[0]==0x51 && new String(row,10,18,"US-ASCII").matches("BASCUS-94254PRO-[0-9]{2}"))
                        found=true;
                }
                if (!found) throw new IOException("No US Legaia save found on this card.");
            }
        }
    }

    String transfer(int kind, Uri uri, Progress progress) throws IOException {
        if (uri==null || !"content".equals(uri.getScheme())) throw new IOException("Choose a local document.");
        if (kind==EXPORT) {
            if (!hasCard() || card.length()!=131072) throw new IOException("Save at a save point first.");
            try (OutputStream out=app.getContentResolver().openOutputStream(uri,"wt")) {
                if (out==null) throw new IOException("Cannot open the destination.");
                Files.copy(card.toPath(),out);
            }
            return "Memory card exported.";
        }
        if (kind!=GAME && kind!=BIOS && kind!=CARD && kind!=PACK) throw new IOException("Unknown import.");
        File dest=kind==GAME?game:kind==BIOS?bios:card;
        if (kind==CARD && hasCard()) throw new IOException("Mistfall already has a card. Your existing saves were kept.");
        long size=-1;
        String name="Legaia.chd";
        try (Cursor c=app.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME,
                OpenableColumns.SIZE},null,null,null)) {
            if (c!=null && c.moveToFirst()) {
                if (!c.isNull(0)) name=c.getString(0);
                if (!c.isNull(1)) size=c.getLong(1);
            }
        } catch (RuntimeException ignored) { /* Not all providers can report size. */ }
        if (kind==PACK) {
            try (InputStream in=app.getContentResolver().openInputStream(uri)) {
                if (in==null) throw new IOException("Cannot open the texture pack.");
                return packs.install(in,name);
            }
        }
        long max=kind==GAME?1200L*1024*1024:kind==BIOS?524288:131072;
        if (size>max) throw new IOException("This file is too large. Check your selection.");
        long available=root.getUsableSpace()-32L*1024*1024;
        if (size>available) throw new IOException("Free up space for an app-local copy and try again.");
        File temp=File.createTempFile("import-",".part",dest.getParentFile());
        try {
            long count=0;
            try (InputStream in=app.getContentResolver().openInputStream(uri);
                    FileOutputStream out=new FileOutputStream(temp)) {
                if (in==null) throw new IOException("Cannot open the selected file.");
                int n,last=-1;
                byte[] buf=new byte[262144];
                while ((n=in.read(buf))!=-1) {
                    count+=n;
                    if (count>max || count>available) throw new IOException("File exceeds available space or expected size.");
                    out.write(buf,0,n);
                    int step=size>0?(int)(count*100/size):0;
                    if (step!=last) { progress.update(Math.min(99,step)); last=step; }
                }
                out.getFD().sync();
            }
            if (size>0 && count!=size) throw new IOException("Incomplete file. Try again.");
            check(temp,kind);
            if (kind==CARD) Files.move(temp.toPath(),dest.toPath());
            else Files.move(temp.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            if (kind==GAME)
                app.getSharedPreferences("player",0).edit().putString("title",name).apply();
            return kind==GAME?"Ready to play.":kind==CARD?"Card copied. Load your save in game.":"BIOS imported.";
        } finally { temp.delete(); }
    }
}
