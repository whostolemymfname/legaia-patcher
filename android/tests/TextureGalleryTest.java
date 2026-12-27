package com.mistfall.legaia;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import java.util.Base64;
import java.util.function.IntConsumer;
import java.util.zip.InflaterInputStream;
import java.util.zip.ZipFile;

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
        int side=512;
        boolean fail;
        @Override public void encode(byte[] png,int width,int height,File destination) throws IOException {
            check(width==side && height==side);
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
        check(metadata.equals("[{\"id\":\""+B+"\",\"x\":512,\"y\":256,\"bpp\":8,\"draws\":4294967295,\"group\":0},"+
                "{\"id\":\""+A+"\",\"x\":768,\"y\":0,\"bpp\":4,\"draws\":100,\"group\":0}]"));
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

    private static void rimElm(File root) throws IOException {
        String ground="3d1e7070e26f1910fb5c3160d29c6718", second="0743215931cb2dfe5e4206fdea12c0bf";
        String building="77e42c3d6a5afb1c69a59229b2e19b31", foliage="1decaf031cb88a9be45bce5de8530a4f";
        String stone="f071fd71d5de3bd6ec37683922e8218c", wrongBpp="5fa992b1882b30449392e9905bca06a0";
        String[] ids={ground,second,building,foliage,stone,A,wrongBpp};
        int[] groups={1,1,2,4,8,0,0};
        ByteBuffer data=ByteBuffer.allocate(ids.length*SIZE).order(ByteOrder.LITTLE_ENDIAN);
        for (int i=0;i<ids.length;i++) {
            data.position(i*SIZE);
            data.put(ids[i].getBytes(StandardCharsets.US_ASCII)).putInt(768).putInt(0)
                    .putInt(ids[i].equals(wrongBpp)?8:4).putInt(100+i);
            data.putShort((short)0x8000).putShort((short)0x7fff).putShort((short)0x0cde);
        }
        Encoder encoder=new Encoder();
        TexturePacks packs=new TexturePacks(root,encoder);
        TextureGallery gallery=new TextureGallery(root,packs);
        gallery.save(data.array());
        String info=gallery.info();
        for (int i=0;i<ids.length;i++) check(info.contains("\"draws\":"+(100+i)+",\"group\":"+groups[i]+"}"));
        gallery.install(ground);
        check(gallery.rimElmCount()==0 && packs.count()==1);
        for (String id:new String[]{A,wrongBpp,B}) {
            try { gallery.previewRimElm(id); throw new AssertionError(); }
            catch (IOException expected) { check(packs.count()==1); }
        }
        for (int bad:new int[]{0,-1,16,17}) {
            try { gallery.installRimElm(bad); throw new AssertionError(); }
            catch (IOException expected) { check(packs.count()==1); }
        }
        byte[] preview=Base64.getDecoder().decode(gallery.previewRimElm(ground));
        check(pixels(preview,1024)[0]!=0);
        encoder.side=1024;
        final int[] last={0};
        check(gallery.installRimElm(1|8,new IntConsumer() {
            @Override public void accept(int percent) {
                check(percent>last[0] && percent<=100);
                last[0]=percent;
            }
        })==3);
        check(last[0]>=99 && gallery.rimElmCount()==3 && packs.count()==3);
        check(packs.installedIds().containsAll(Arrays.asList(ground,second,stone)));
        File active=new File(root,"swanstation/textures/SCUS-94254");
        String name="vram-write-"+ground+".png";
        File image=new File(active,name);
        check(Arrays.equals(preview,Files.readAllBytes(image.toPath())));

        encoder.fail=true;
        try { gallery.installRimElm(2|4); throw new AssertionError(); }
        catch (IOException expected) { check(gallery.rimElmCount()==3 && image.isFile()); }
        encoder.fail=false;
        File report=new File(root,"rim-elm.zip");
        check(gallery.writeReport(new FileOutputStream(report),"{}","[]")==ids.length);
        try (ZipFile zip=new ZipFile(report)) {
            check(zip.size()==5+2*ids.length+3);
            check(zip.getEntry("rim-elm-4x/"+name).getSize()==preview.length);
            check(zip.getEntry("rim-elm-4x/vram-write-"+building+".png")==null);
        }
        Files.write(image.toPath(),Arrays.copyOf(preview,20));
        check(gallery.rimElmCount()==2);
        check(gallery.installRimElm(15)==5 && gallery.rimElmCount()==5);
        gallery.save(snapshots());
        try { gallery.installRimElm(15); throw new AssertionError(); }
        catch (IOException expected) { check(gallery.rimElmCount()==5 && packs.count()==5); }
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
            rimElm(root);
            System.out.println("PASS Rim Elm 4× exact palette groups, previews, progress, pack swap and report");
        } finally { remove(root); }
    }
}
