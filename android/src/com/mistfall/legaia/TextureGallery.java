package com.mistfall.legaia;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.*;

/** Private snapshots of indexed texture pages, each decoded with the palette used by the game. */
final class TextureGallery {
    // Each native record has a hexadecimal ID, four little-endian integers and 256² PS1 colors.
    private static final int SIDE=256, HEADER=48, PIXELS=SIDE*SIDE, RECORD=HEADER+2*PIXELS;
    private static final int MAX_PAGES=48, MAX_SELECTED=16;
    private static final Pattern ID=Pattern.compile("[0-9a-f]{32}");
    private static final String INVALID="Incomplete texture capture. Scan the area again.";
    private static final String CHOOSE="Choose 1 to 16 different pages from the current gallery.";
    private final File gallery;
    private final TexturePacks packs;

    TextureGallery(File root,TexturePacks packs) {
        gallery=new File(root,"texture-pages.dat");
        this.packs=packs;
    }

    private static final class Page implements Comparable<Page> {
        final String id;
        final int x,y,bpp,offset;
        final long draws;

        Page(byte[] header,int offset) throws IOException {
            this.offset=offset;
            id=new String(header,0,32,StandardCharsets.US_ASCII);
            ByteBuffer fields=ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
            x=fields.getInt(32);
            y=fields.getInt(36);
            bpp=fields.getInt(40);
            draws=fields.getInt(44)&0xffffffffL;
            if (!ID.matcher(id).matches() || x<0 || x>=1024 || y<0 || y>=512 ||
                    (bpp!=4 && bpp!=8)) throw new IOException(INVALID);
        }
        @Override public int compareTo(Page other) { return Long.compare(other.draws,draws); }
    }

    // Read only headers for browsing. Keep the same open file for all pixels in an installation.
    private static Map<String,Page> index(RandomAccessFile file) throws IOException {
        long size=file.length();
        if (size==0 || size>MAX_PAGES*RECORD || size%RECORD!=0) throw new IOException(INVALID);
        Map<String,Page> pages=new LinkedHashMap<>();
        byte[] header=new byte[HEADER];
        for (int i=0;i<size;i+=RECORD) {
            file.seek(i);
            file.readFully(header);
            Page page=new Page(header,i+HEADER);
            if (pages.put(page.id,page)!=null) throw new IOException(INVALID);
        }
        return pages;
    }

    void save(byte[] data) throws IOException {
        if (data==null || data.length==0) return;
        if (data.length>MAX_PAGES*RECORD || data.length%RECORD!=0) throw new IOException(INVALID);
        File staged=File.createTempFile("pages-",".part",gallery.getParentFile());
        try {
            try (RandomAccessFile file=new RandomAccessFile(staged,"rw")) {
                file.write(data);
                index(file);
                file.getFD().sync();
            }
            Files.move(staged.toPath(),gallery.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        } finally { staged.delete(); }
    }

    private RandomAccessFile open() throws IOException {
        if (!Files.isRegularFile(gallery.toPath(),java.nio.file.LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Scan a scene to capture texture pages first.");
        return new RandomAccessFile(gallery,"r");
    }

    String info() {
        try (RandomAccessFile file=open()) {
            List<Page> pages=new ArrayList<>(index(file).values());
            Collections.sort(pages);
            StringBuilder result=new StringBuilder("[");
            for (Page p:pages) {
                if (result.length()>1) result.append(',');
                result.append("{\"id\":\"").append(p.id).append("\",\"x\":").append(p.x)
                        .append(",\"y\":").append(p.y).append(",\"bpp\":").append(p.bpp)
                        .append(",\"draws\":").append(p.draws).append('}');
            }
            return result.append(']').toString();
        } catch (IOException | SecurityException e) { return "[]"; }
    }

    String preview(String id,boolean enhanced) throws IOException {
        try (RandomAccessFile file=open()) {
            return Base64.getEncoder().encodeToString(image(file,index(file).get(id),enhanced));
        }
    }

    void install(String ids) throws IOException {
        if (ids==null || ids.length()>MAX_SELECTED*33-1) throw new IOException(CHOOSE);
        String[] selected=ids.split(",",-1);
        if (selected.length>MAX_SELECTED) throw new IOException(CHOOSE);
        File archive=File.createTempFile("pilot-",".zip",gallery.getParentFile());
        try {
            try (RandomAccessFile file=open();
                 ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(archive)))) {
                Map<String,Page> pages=index(file);
                List<Page> chosen=new ArrayList<>();
                for (String id:selected) {
                    Page page=pages.remove(id);
                    if (page==null) throw new IOException(CHOOSE);
                    chosen.add(page);
                }
                zip.setLevel(Deflater.NO_COMPRESSION);
                for (Page page:chosen) {
                    zip.putNextEntry(new ZipEntry("vram-write-"+page.id+".png"));
                    zip.write(image(file,page,true));
                    zip.closeEntry();
                }
            }
            // Reuse the normal decoder, limits and atomic pack swap. A failed build keeps the old pack.
            packs.install(new FileInputStream(archive));
        } finally { archive.delete(); }
    }

    private static int channel(int value) {
        int c=value&31;
        return (c<<3)|(c>>2);
    }

    private static byte[] image(RandomAccessFile file,Page page,boolean enhanced) throws IOException {
        if (page==null) throw new IOException(CHOOSE);
        file.seek(page.offset);
        byte[] data=new byte[2*PIXELS];
        file.readFully(data);
        int[] colors=new int[PIXELS];
        for (int i=0;i<PIXELS;i++) {
            int word=(data[2*i]&255)|((data[2*i+1]&255)<<8);
            // Only zero is transparent. 0x8000 is visible black.
            if (word!=0) colors[i]=(channel(word)<<24)|(channel(word>>5)<<16)|(channel(word>>10)<<8)|255;
        }
        return enhanced?png(scale2x(colors),SIDE*2):png(colors,SIDE);
    }

    // Scale2x follows diagonal edges using the four adjacent colors. Clamp the outermost samples.
    private static int[] scale2x(int[] src) {
        int stride=SIDE*2;
        int[] out=new int[4*PIXELS];
        for (int y=0;y<SIDE;y++) for (int x=0;x<SIDE;x++) {
            int i=y*SIDE+x, j=2*y*stride+2*x, center=src[i];
            int up=y==0?center:src[i-SIDE], down=y==SIDE-1?center:src[i+SIDE];
            int left=x==0?center:src[i-1], right=x==SIDE-1?center:src[i+1];
            boolean edge=up!=down && left!=right;
            out[j]=edge && up==left?up:center;
            out[j+1]=edge && up==right?up:center;
            out[j+stride]=edge && down==left?down:center;
            out[j+stride+1]=edge && down==right?down:center;
        }
        return out;
    }

    private static void chunk(DataOutputStream out,String name,byte[] bytes) throws IOException {
        byte[] type=name.getBytes(StandardCharsets.US_ASCII);
        CRC32 crc=new CRC32();
        crc.update(type);
        crc.update(bytes);
        out.writeInt(bytes.length);
        out.write(type);
        out.write(bytes);
        out.writeInt((int)crc.getValue());
    }

    // Encode the same RGBA pixels for the preview and the pack. Each scanline uses PNG filter 0.
    private static byte[] png(int[] colors,int size) throws IOException {
        ByteArrayOutputStream pixels=new ByteArrayOutputStream(),image=new ByteArrayOutputStream();
        try (DeflaterOutputStream compressed=new DeflaterOutputStream(pixels)) {
            ByteBuffer row=ByteBuffer.allocate(1+4*size);
            for (int y=0;y<size;y++) {
                row.position(1);
                row.asIntBuffer().put(colors,y*size,size);
                compressed.write(row.array());
            }
        }
        try (DataOutputStream out=new DataOutputStream(image)) {
            out.writeLong(0x89504e470d0a1a0aL);
            chunk(out,"IHDR",ByteBuffer.allocate(13).putInt(size).putInt(size).put((byte)8).put((byte)6).array());
            chunk(out,"IDAT",pixels.toByteArray());
            chunk(out,"IEND",new byte[0]);
        }
        return image.toByteArray();
    }
}
