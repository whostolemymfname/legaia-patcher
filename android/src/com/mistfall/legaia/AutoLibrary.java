package com.mistfall.legaia;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.regex.Pattern;
import java.util.zip.*;

/** Private automatic replacements. Only the serial texture worker touches files or the LRU.
 * The companion can read the four counters even while a page is being generated. */
final class AutoLibrary {
    private static final int SIDE=1024, HEADER=48, SOURCE=256*256;
    private static final int MAGIC=0x4d484401, MAX_PAGES=4096;
    private static final long MIB=1024*1024, MAX_FILE=5*MIB;
    private static final Pattern ID=Pattern.compile("[0-9a-f]{32}");
    private static final Pattern PAGE=Pattern.compile("[0-9a-f]{32}\\.mhd");
    private static final Pattern TEMP=Pattern.compile("page-[0-9]+\\.part");
    private final File folder;
    private final long budget,reserve;
    private final LinkedHashMap<String,Long> sizes=new LinkedHashMap<>(32,0.75f,true);
    private boolean scanned,usable;
    private volatile int count,reused;
    private volatile long bytes;
    private volatile boolean limited;

    AutoLibrary(File root) { this(root,512*MIB,128*MIB); }
    AutoLibrary(File root,long budget,long reserve) {
        if (budget<0 || reserve<0 || reserve>Long.MAX_VALUE-MAX_FILE) throw new IllegalArgumentException();
        // Bump the directory version if the enhancement recipe or file format changes.
        folder=new File(root,"auto-hd-v1");
        this.budget=budget;
        this.reserve=reserve;
    }
    int count() { return count; }
    long bytes() { return bytes; }
    int reused() { return reused; }
    boolean limited() { return limited; }

    private void checkFolder() throws IOException {
        if (!Files.isDirectory(folder.getParentFile().toPath(),LinkOption.NOFOLLOW_LINKS) ||
                !Files.isDirectory(folder.toPath(),LinkOption.NOFOLLOW_LINKS))
            throw new IOException("Automatic texture storage unavailable.");
    }

    private File page(String id) { return new File(folder,id+".mhd"); }

    private void remove(String id) throws IOException {
        Files.deleteIfExists(page(id).toPath());
        Long size=sizes.remove(id);
        if (size!=null) bytes-=size;
        count=sizes.size();
    }

    private void trim(long incoming) throws IOException {
        while (bytes+incoming>budget || sizes.size()+(incoming>0?1:0)>MAX_PAGES)
            remove(sizes.keySet().iterator().next());
    }

    // One directory pass at startup. Verify the compressed data lazily on first use.
    void refresh() throws IOException { inventory(false); }
    void clear() throws IOException { inventory(true); }

    private static final class OnDisk implements Comparable<OnDisk> {
        final String id;
        final long touched,size;

        OnDisk(String name,BasicFileAttributes attrs) {
            id=name.substring(0,32);
            touched=attrs.lastModifiedTime().toMillis();
            size=attrs.size();
        }

        @Override public int compareTo(OnDisk other) { return Long.compare(touched,other.touched); }
    }

    private void inventory(boolean clear) throws IOException {
        scanned=true;
        usable=false;
        sizes.clear();
        bytes=0;
        count=0;
        try {
            if (Files.isSymbolicLink(folder.getParentFile().toPath()))
                throw new IOException("Invalid texture storage location.");
            if (!folder.exists()) Files.createDirectory(folder.toPath());
            checkFolder();
            File[] files=folder.listFiles();
            if (files==null) throw new IOException("Cannot list automatic textures.");
            List<OnDisk> pages=new ArrayList<>();
            for (File file:files) {
                String name=file.getName();
                boolean temp=TEMP.matcher(name).matches();
                if (!temp && !PAGE.matcher(name).matches()) continue;
                BasicFileAttributes attrs=Files.readAttributes(file.toPath(),BasicFileAttributes.class,LinkOption.NOFOLLOW_LINKS);
                if (!attrs.isRegularFile()) continue;
                if (temp || clear || attrs.size()<64 || attrs.size()>MAX_FILE) Files.delete(file.toPath());
                else pages.add(new OnDisk(name,attrs));
            }
            Collections.sort(pages);
            for (OnDisk item:pages) {
                sizes.put(item.id,item.size);
                bytes+=item.size;
            }
            count=sizes.size();
            trim(0);
            usable=true;
            limited=folder.getUsableSpace()<reserve+MAX_FILE;
        } catch (SecurityException ex) {
            throw new IOException("Cannot access automatic textures.",ex);
        } finally { if (!usable) limited=true; }
    }

    private static int channel(int value) {
        int five=value&31;
        return (five<<3)|(five>>2);
    }

    int[] resolve(byte[] record) throws IOException {
        if (record==null || record.length!=HEADER+SOURCE*2) throw new IOException("Incomplete automatic page.");
        String id=new String(record,0,32,StandardCharsets.US_ASCII);
        ByteBuffer src=ByteBuffer.wrap(record).order(ByteOrder.LITTLE_ENDIAN);
        int x=src.getInt(32),y=src.getInt(36),bits=src.getInt(40);
        if (!ID.matcher(id).matches() || x<0 || x>=1024 || y<0 || y>=512 || (bits!=4 && bits!=8))
            throw new IOException("Invalid automatic page.");
        // A page can move or have a different draw count on the next visit.
        CRC32 crc=new CRC32();
        crc.update(record,HEADER,2*SOURCE);
        int fingerprint=(int)crc.getValue();
        try {
            if (!scanned) refresh();
            if (usable && sizes.containsKey(id)) {
                checkFolder();
                File file=page(id);
                try {
                    int[] pixels=read(file,id,bits,fingerprint,sizes.get(id));
                    file.setLastModified(System.currentTimeMillis());
                    reused++;
                    return pixels;
                } catch (IOException damaged) { remove(id); }
            }
        } catch (IOException | SecurityException unavailable) { limited=true; }

        int[] pixels=new int[SOURCE];
        for (int i=0;i<SOURCE;i++) {
            int w=src.getShort(HEADER+2*i)&65535;
            if (w!=0) pixels[i]=(channel(w)<<24)|(channel(w>>5)<<16)|(channel(w>>10)<<8)|255;
        }
        int[] image=AutoEnhance.render(id,bits,pixels);
        if (image==null) return null;
        if (image.length!=SIDE*SIDE) throw new IOException("Invalid 4× output size.");
        // Low storage must not prevent a valid page from rendering in the current session.
        if (usable) {
            try { limited=!save(id,bits,fingerprint,image); }
            catch (IOException | SecurityException unavailable) { limited=true; }
        }
        return image;
    }

    private static final class FastGzip extends GZIPOutputStream {
        FastGzip(OutputStream out) throws IOException {
            super(out,65536);
            def.setLevel(Deflater.BEST_SPEED);
        }
    }

    // Reversible left predictor with two color differences. This keeps the cost of
    // generating detailed pages low and lets the stream work with one scanline at a time.
    private boolean save(String id,int bits,int fingerprint,int[] image) throws IOException {
        checkFolder();
        if (folder.getUsableSpace()<reserve+MAX_FILE || sizes.containsKey(id)) return false;
        File temp=File.createTempFile("page-",".part",folder);
        try {
            try (FileOutputStream raw=new FileOutputStream(temp);
                 FastGzip zip=new FastGzip(raw);
                 DataOutputStream out=new DataOutputStream(zip)) {
                out.writeInt(MAGIC);
                out.writeUTF(id);
                out.writeByte(bits);
                out.writeInt(fingerprint);
                byte[] row=new byte[SIDE*4];
                for (int y=0;y<SIDE;y++) {
                    int r=0,g=0,b=0,a=0;
                    for (int x=0;x<SIDE;x++) {
                        int c=image[y*SIDE+x],green=(c>>>16)&255;
                        int red=(c>>>24)-green,blue=((c>>>8)&255)-green;
                        row[x*4]=(byte)(red-r);
                        row[x*4+1]=(byte)(green-g);
                        row[x*4+2]=(byte)(blue-b);
                        row[x*4+3]=(byte)(c-a);
                        r=red;g=green;b=blue;a=c;
                    }
                    out.write(row);
                }
                zip.finish();
                raw.getFD().sync();
            }
            long size=temp.length();
            if (size>budget || size>MAX_FILE) return false;
            trim(size);
            Files.move(temp.toPath(),page(id).toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            sizes.put(id,size);
            bytes+=size;
            count=sizes.size();
            return true;
        } finally { temp.delete(); }
    }

    private static int[] read(File file,String id,int bits,int fingerprint,long size) throws IOException {
        if (!Files.isRegularFile(file.toPath(),LinkOption.NOFOLLOW_LINKS) || file.length()!=size)
            throw new IOException("Missing automatic page.");
        try (FileInputStream raw=new FileInputStream(file);
             DataInputStream in=new DataInputStream(new GZIPInputStream(raw,65536))) {
            if (in.readInt()!=MAGIC || !id.equals(in.readUTF()) || in.readUnsignedByte()!=bits ||
                    in.readInt()!=fingerprint) throw new IOException("Mismatched automatic page.");
            int[] image=new int[SIDE*SIDE];
            byte[] row=new byte[SIDE*4];
            for (int y=0;y<SIDE;y++) {
                in.readFully(row);
                int r=0,g=0,b=0,a=0;
                for (int x=0;x<SIDE;x++) {
                    r+=row[x*4];g+=row[x*4+1];b+=row[x*4+2];a+=row[x*4+3];
                    image[y*SIDE+x]=((r+g)<<24)|((g&255)<<16)|(((b+g)&255)<<8)|(a&255);
                }
            }
            // Reading through EOF also checks the GZIP trailer CRC and uncompressed length.
            if (in.read()!=-1) throw new IOException("Unexpected automatic page data.");
            return image;
        }
    }
}
