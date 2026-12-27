package com.mistfall.legaia;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Base64;
import java.util.zip.InflaterInputStream;

/** Generated indexed-page snapshots. Only Android's final import encoder is replaced. */
public final class TextureGalleryTest {
    private static final String A="0123456789abcdef0123456789abcdef", B="bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb";
    private static final int SIZE=48+256*256*2;

    private static void check(boolean valid) { if (!valid) throw new AssertionError(); }

    private static byte[] snapshots() {
        ByteBuffer data=ByteBuffer.allocate(2*SIZE).order(ByteOrder.LITTLE_ENDIAN);
        data.put(A.getBytes(StandardCharsets.US_ASCII)).putInt(768).putInt(0).putInt(4).putInt(100);
        data.putShort((short)0x8000).putShort((short)31).putShort((short)0x03e0).putShort((short)0x7c00);
        // Red north and west neighbors turn just the NW subpixel red.
        data.putShort(48+2*256,(short)31);
        data.putShort(48+2*257,(short)0x7fff);
        data.putShort(48+2*258,(short)0x03e0);
        data.putShort(48+2*513,(short)0x7c00);
        data.position(SIZE);
        data.put(B.getBytes(StandardCharsets.US_ASCII)).putInt(512).putInt(256).putInt(8).putInt(-1);
        return data.array();
    }

    private static int[] pixels(byte[] png,int side) throws IOException {
        ByteBuffer header=ByteBuffer.wrap(png);
        check(header.getInt(16)==side && header.getInt(20)==side && header.get(25)==6);
        int[] rgba=new int[side*side];
        try (DataInputStream in=new DataInputStream(new InflaterInputStream(
                new ByteArrayInputStream(png,41,header.getInt(33))))) {
            for (int y=0;y<side;y++) {
                check(in.read()==0);
                for (int x=0;x<side;x++) rgba[y*side+x]=in.readInt();
            }
            check(in.read()==-1);
        }
        return rgba;
    }

    private static final class Encoder implements TexturePacks.Encoder {
        boolean fail;
        @Override public void encode(byte[] png,int width,int height,File destination) throws IOException {
            check(width==512 && height==512);
            if (fail) throw new IOException("Simulated failed installation");
            Files.write(destination.toPath(),png);
        }
    }

    private static void test(File root) throws IOException {
        Encoder encoder=new Encoder();
        TexturePacks packs=new TexturePacks(root,encoder);
        TextureGallery gallery=new TextureGallery(root,packs);
        check(gallery.info().equals("[]"));
        gallery.save(snapshots());
        gallery=new TextureGallery(root,packs);
        String metadata=gallery.info();
        check(metadata.equals("[{\"id\":\""+B+"\",\"x\":512,\"y\":256,\"bpp\":8,\"draws\":4294967295},"+
                "{\"id\":\""+A+"\",\"x\":768,\"y\":0,\"bpp\":4,\"draws\":100}]"));
        gallery.save(new byte[0]);
        byte[] invalid=snapshots(), duplicate=snapshots(), badDepth=snapshots();
        invalid[0]='.';
        System.arraycopy(duplicate,0,duplicate,SIZE,32);
        badDepth[40]=16;
        for (byte[] data:new byte[][]{invalid,duplicate,badDepth,new byte[SIZE-1],new byte[49*SIZE]}) {
            try { gallery.save(data); throw new AssertionError(); }
            catch (IOException expected) { check(metadata.equals(gallery.info())); }
        }
        int[] original=pixels(Base64.getDecoder().decode(gallery.preview(A,false)),256);
        check(original[0]==0x000000ff && original[1]==0xff0000ff && original[2]==0x00ff00ff);
        check(original[3]==0x0000ffff && original[4]==0 && original[257]==0xffffffff);
        byte[] enhanced=Base64.getDecoder().decode(gallery.preview(A,true));
        int[] result=pixels(enhanced,512);
        check(result[0]==original[0] && result[1026]==original[1] && result[1027]==original[257]);
        check(result[1538]==original[257] && result[1539]==original[257]);
        try { gallery.preview("../"+A,false); throw new AssertionError(); }
        catch (IOException expected) { check(packs.count()==0); }

        File active=new File(root,"swanstation/textures/SCUS-94254");
        File first=new File(active,"vram-write-"+A+".png");
        gallery.install(A);
        check(packs.count()==1 && Arrays.equals(enhanced,Files.readAllBytes(first.toPath())));
        for (String selection:new String[]{null,"",A+",",A+","+A,"../"+A,A+","+B.replace('b','f')}) {
            try { gallery.install(selection); throw new AssertionError(); }
            catch (IOException expected) { check(packs.count()==1 && first.isFile()); }
        }
        encoder.fail=true;
        try { gallery.install(B); throw new AssertionError(); }
        catch (IOException expected) { check(packs.count()==1 && first.isFile()); }
        encoder.fail=false;
        gallery.install(B+","+A);
        check(packs.count()==2 && Arrays.equals(enhanced,Files.readAllBytes(first.toPath())));
        gallery.save(Arrays.copyOf(snapshots(),SIZE));
        check(!gallery.info().contains(B) && root.list().length==2);

        byte[] full=new byte[48*SIZE];
        StringBuilder ids=new StringBuilder();
        for (int i=0;i<48;i++) {
            String id=String.format(java.util.Locale.ROOT,"%032x",i);
            System.arraycopy(id.getBytes(StandardCharsets.US_ASCII),0,full,i*SIZE,32);
            full[i*SIZE+40]=4;
            full[i*SIZE+44]=(byte)(i+1);
            if (i<16) ids.append(i==0?"":",").append(id);
        }
        gallery.save(full);
        check(gallery.info().split("draws").length==49);
        gallery.install(ids.toString());
        check(packs.count()==16);
        try { gallery.install(ids+","+A); throw new AssertionError(); }
        catch (IOException expected) { check(packs.count()==16); }
    }

    private static void remove(File file) throws IOException {
        if (file.isDirectory()) for (File child:file.listFiles()) remove(child);
        Files.delete(file.toPath());
    }

    public static void main(String[] args) throws IOException {
        File root=Files.createTempDirectory("mistfall-pages-").toFile();
        try {
            test(root);
            System.out.println("PASS indexed gallery, PS1 colors, Scale2x, preview and safe pilot pack installation");
        } finally { remove(root); }
    }
}
