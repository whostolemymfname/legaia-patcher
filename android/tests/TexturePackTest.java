package com.mistfall.legaia;

import java.io.*;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.zip.*;

/** Desktop tests with generated PNGs. Only BitmapFactory and the final encoder are replaced. */
public final class TexturePackTest {
    private static final String A="vram-write-0123456789abcdef0123456789abcdef.png";
    private static final String B="vram-write-11111111111111111111111111111111.png";
    private static final String ROOT="swanstation/textures/";
    private static final String GAME="SCUS-94254";

    private static final class FixtureStream extends ByteArrayInputStream {
        boolean closed;
        FixtureStream(byte[] data) { super(data); }
        @Override public void close() { closed=true; }
    }

    private static final class Encoder implements TexturePacks.Encoder {
        int calls,failAt;
        @Override public void encode(byte[] png,int width,int height,File file) throws IOException {
            check(width==1 && height==1 && Arrays.equals(png,png(1)));
            Files.write(file.toPath(),new byte[]{(byte)++calls});
            if (calls==failAt) throw new IOException("Simulated decode error");
        }
    }

    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }

    private static void chunk(DataOutputStream out,String name,byte[] bytes) throws IOException {
        CRC32 crc=new CRC32();
        crc.update(name.getBytes("US-ASCII"));
        crc.update(bytes);
        out.writeInt(bytes.length);
        out.writeBytes(name);
        out.write(bytes);
        out.writeInt((int)crc.getValue());
    }

    private static byte[] png(int side) throws IOException {
        ByteArrayOutputStream result=new ByteArrayOutputStream(),pixels=new ByteArrayOutputStream();
        try (DeflaterOutputStream zipped=new DeflaterOutputStream(pixels)) {
            zipped.write(new byte[]{0,42,43,44,-1});
        }
        try (DataOutputStream out=new DataOutputStream(result)) {
            out.writeLong(0x89504e470d0a1a0aL);
            chunk(out,"IHDR",new byte[]{0,0,(byte)(side>>8),(byte)side,0,0,0,1,8,6,0,0,0});
            chunk(out,"IDAT",pixels.toByteArray());
            chunk(out,"IEND",new byte[0]);
        }
        return result.toByteArray();
    }

    private static byte[] zip(String... names) throws IOException {
        ByteArrayOutputStream result=new ByteArrayOutputStream();
        try (ZipOutputStream zip=new ZipOutputStream(result)) {
            for (String name:names) {
                zip.putNextEntry(new ZipEntry(name));
                if (!name.endsWith("/")) zip.write(name.endsWith(".txt")?new byte[]{42}:png(1));
                zip.closeEntry();
            }
        }
        return result.toByteArray();
    }

    private static byte[] oversized() throws IOException {
        ByteArrayOutputStream result=new ByteArrayOutputStream();
        try (ZipOutputStream zip=new ZipOutputStream(result)) {
            zip.putNextEntry(new ZipEntry(A));
            byte[] block=new byte[65536];
            for (int i=0;i<=256;i++) zip.write(block);
        }
        return result.toByteArray();
    }

    private static void reject(TexturePacks packs,byte[] data,String name) throws IOException {
        FixtureStream stream=new FixtureStream(data);
        try { packs.install(stream,name); }
        catch (IOException expected) { check(stream.closed && packs.count()==1); return; }
        throw new AssertionError("Invalid pack accepted");
    }

    private static void test(File system) throws IOException {
        Encoder encoder=new Encoder();
        TexturePacks packs=new TexturePacks(system,encoder);
        File root=new File(system,ROOT),active=new File(root,GAME),first=new File(active,A);
        check(packs.count()==0);
        FixtureStream single=new FixtureStream(png(1));
        packs.install(single,A.toUpperCase(java.util.Locale.ROOT));
        check(single.closed && packs.count()==1 && first.length()==1);
        byte[] valid=zip("HD/", "HD/"+ROOT+GAME+"/"+A, "HD/"+GAME+"/scene/"+B, "readme.txt",
                "__MACOSX/"+A, ".hidden/"+A, "SLUS-99999/"+A);
        reject(packs,png(1),null);
        reject(packs,png(1),"../"+A);
        reject(packs,png(4097),A);
        byte[] bad=png(1);
        bad[bad.length-1]^=1;
        reject(packs,bad,A);
        reject(packs,Arrays.copyOf(bad,bad.length-12),A);
        reject(packs,Arrays.copyOf(valid,valid.length-1),null);
        reject(packs,oversized(),null);
        try {
            packs.install(new ByteArrayInputStream(valid) {
                @Override public void close() throws IOException { throw new IOException("Read failed"); }
            });
            throw new AssertionError("Source failure replaced the active pack");
        } catch (IOException expected) { check(packs.count()==1); }
        reject(packs,zip("one/"+A,"two/"+A.toUpperCase(java.util.Locale.ROOT)),null);
        reject(packs,zip("notes.txt","cover.png"),null);
        reject(packs,zip("vram-write-short.png"),null);
        reject(packs,zip(A,"../"+B),null);
        reject(packs,zip("/"+A),null);
        reject(packs,zip("..\\"+A),null);
        check(!new File(root,B).exists());
        encoder.failAt=encoder.calls+2;
        reject(packs,valid,null);
        check(encoder.calls==encoder.failAt && Files.readAllBytes(first.toPath())[0]==1);
        File unknown=new File(active,"keep.txt");
        Files.write(unknown.toPath(),new byte[]{7});
        reject(packs,valid,null);
        check(unknown.length()==1 && Files.readAllBytes(first.toPath())[0]==1);
        Files.delete(unknown.toPath());
        File other=new File(root,"other-game");
        check(other.mkdir());
        check(packs.install(new ByteArrayInputStream(valid)).startsWith("2 "));
        check(packs.count()==2 && active.list().length==2 && other.isDirectory());
        // Recover a process death after moving the old pack aside.
        Files.move(active.toPath(),new File(root,".mistfall-previous-"+GAME).toPath());
        check(new TexturePacks(system,encoder).count()==2 && first.exists());
        new TexturePacks(system,encoder).install(new ByteArrayInputStream(png(1)),B);
        check(packs.count()==1 && !first.exists() && new File(active,B).isFile());
        check(root.list().length==2 && other.isDirectory());
    }

    private static void remove(File file) throws IOException {
        if (file.isDirectory()) for (File child:file.listFiles()) remove(child);
        Files.delete(file.toPath());
    }

    public static void main(String[] args) throws IOException {
        File system=Files.createTempDirectory("mistfall-textures-").toFile();
        try {
            test(system);
            System.out.println("PASS VRAM texture import, validation, isolation, replacement and recovery");
        } finally { remove(system); }
    }
}
