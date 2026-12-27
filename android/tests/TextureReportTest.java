package com.mistfall.legaia;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;

/** Synthetic scene, independent installed pack and private files sharing the same test directory. */
public final class TextureReportTest {
    private static final int RECORD=48+256*256*2;
    private static final String REPORT="{\"scale\":3}";
    private static final String MATCHES="[{\"id\":\""+id(1)+"\",\"matches\":5,\"batches\":3}]";
    private static final String HEADER="id,x,y,bpp,draws,installed\n";

    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    private static String id(int i) { return String.format(Locale.ROOT,"%032x",i); }
    private static String name(int i) { return "vram-write-"+id(i)+".png"; }

    private static byte[] scene(int count) {
        ByteBuffer data=ByteBuffer.allocate(RECORD*count).order(ByteOrder.LITTLE_ENDIAN);
        for (int i=0;i<count;i++) {
            data.position(i*RECORD);
            data.put(id(i).getBytes(StandardCharsets.US_ASCII)).putInt(512).putInt(256)
                    .putInt(i%2==0?4:8).putInt(i==1?-1:i+1);
            data.putShort((short)(i+1)).putShort((short)0x8000);
        }
        return data.array();
    }

    private static byte[] read(ZipFile zip,String path) throws IOException {
        ZipEntry entry=zip.getEntry(path);
        check(entry!=null);
        if (path.endsWith(".png")) {
            check(entry.getMethod()==ZipEntry.STORED);
            check(entry.getCompressedSize()==entry.getSize());
        }
        byte[] bytes=new byte[(int)entry.getSize()];
        try (DataInputStream in=new DataInputStream(zip.getInputStream(entry))) {
            in.readFully(bytes);
            check(in.read()==-1);
        }
        CRC32 crc=new CRC32();
        crc.update(bytes);
        check(crc.getValue()==entry.getCrc());
        return bytes;
    }

    private static String text(ZipFile zip,String path) throws IOException {
        return new String(read(zip,path),StandardCharsets.UTF_8);
    }

    private static void test(File root) throws IOException {
        TexturePacks packs=new TexturePacks(root);
        TextureGallery gallery=new TextureGallery(root,packs);
        File saved=new File(root,"report.zip");
        check(gallery.writeReport(new FileOutputStream(saved),"{}","[]")==0);
        try (ZipFile zip=new ZipFile(saved)) {
            check(zip.size()==5 && text(zip,"README.txt").contains("No saved gallery"));
            check(text(zip,"gallery.csv").equals(HEADER) && text(zip,"installed.csv").equals("id\n"));
        }

        File active=new File(root,"swanstation/textures/SCUS-94254");
        check(active.mkdirs());
        byte[] marker="private-content".getBytes(StandardCharsets.UTF_8);
        Files.write(new File(root,"saves.mcd").toPath(),marker);
        Files.write(new File(active,"other.txt").toPath(),marker);
        check(new File(active,name(0)).mkdir());
        Files.write(new File(active,name(1)).toPath(),marker);
        Files.write(new File(active,name(99)).toPath(),marker);
        gallery.save(scene(48));
        check(gallery.writeReport(new FileOutputStream(saved),REPORT,MATCHES)==48);
        try (ZipFile zip=new ZipFile(saved)) {
            check(zip.size()==5+2*48 && !text(zip,"README.txt").contains("private-content"));
            check(text(zip,"report.json").equals(REPORT) && text(zip,"matches.json").equals(MATCHES));
            check(text(zip,"installed.csv").equals("id\n"+id(1)+"\n"+id(99)+"\n"));
            String rows=text(zip,"gallery.csv");
            check(rows.startsWith(HEADER+id(1)+",512,256,8,4294967295,true\n"));
            check(rows.endsWith(id(0)+",512,256,4,1,false\n") && rows.split("\n").length==49);
            for (int i=0;i<48;i++) for (boolean enhanced:new boolean[]{false,true}) {
                byte[] image=read(zip,(enhanced?"enhanced/":"original/")+name(i));
                ByteBuffer header=ByteBuffer.wrap(image);
                int size=enhanced?512:256;
                check(header.getInt(16)==size && header.getInt(20)==size);
                check(Arrays.equals(image,Base64.getDecoder().decode(gallery.preview(id(i),enhanced))));
            }
        }

        gallery.save(scene(1));
        try {
            gallery.writeReport(new OutputStream() {
                @Override public void write(int b) throws IOException { throw new IOException("Disk full"); }
            },REPORT,MATCHES);
            throw new AssertionError("Write failure reported as success");
        } catch (IOException expected) { check(packs.count()==2 && gallery.info().contains(id(0))); }
        byte[] bad=scene(1);
        bad[0]='/';
        Files.write(new File(root,"texture-pages.dat").toPath(),bad);
        try {
            gallery.writeReport(new ByteArrayOutputStream(),REPORT,MATCHES);
            throw new AssertionError("Invalid page ID accepted");
        } catch (IOException expected) { check(packs.count()==2); }
    }

    private static void remove(File file) throws IOException {
        if (file.isDirectory()) for (File child:file.listFiles()) remove(child);
        Files.delete(file.toPath());
    }

    public static void main(String[] args) throws IOException {
        File root=Files.createTempDirectory("mistfall-report-").toFile();
        try {
            test(root);
            System.out.println("PASS HD report, all 48 paired gallery previews, installed IDs, isolation and errors");
        } finally { remove(root); }
    }
}
