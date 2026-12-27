package com.mistfall.legaia;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.ColorSpace;
import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.Enumeration;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.IntConsumer;
import java.util.regex.Pattern;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** Imports private, flattened SwanStation VRAM replacements. Only generated PNGs reach the core. */
final class TexturePacks {
    private static final int MIB=1024*1024, SOURCE=256*MIB, MAX_FILE=16*MIB;
    private static final int MAX_ENTRIES=4096, MAX_IMAGES=2048, MAX_SIDE=4096;
    private static final String GAME="SCUS-94254";
    private static final Pattern NAME=Pattern.compile("vram-write-[0-9a-f]{32}\\.png");
    private static final Pattern SERIAL=Pattern.compile("(?i)[a-z]{4}[-_][0-9]{5}");
    private static final String INVALID="Choose a complete ZIP or PNG texture pack for US Legaia.";
    private static final String BAD_PNG="A texture is not a complete PNG. Check the pack and try again.";
    private static final String TOO_LARGE="This pack exceeds the texture limits. Try a smaller pack.";
    private static final String BUSY="Cannot replace this pack safely. Your existing files were kept.";
    private static final Object SWAP=new Object();

    interface Encoder { void encode(byte[] png,int width,int height,File destination) throws IOException; }

    private static final class AndroidEncoder implements Encoder {
        @Override public void encode(byte[] png,int width,int height,File destination) throws IOException {
            BitmapFactory.Options options=new BitmapFactory.Options();
            options.inPreferredConfig=Bitmap.Config.ARGB_8888;
            options.inPreferredColorSpace=ColorSpace.get(ColorSpace.Named.SRGB);
            options.inScaled=false;
            Bitmap bitmap=BitmapFactory.decodeByteArray(png,0,png.length,options);
            if (bitmap==null) throw new IOException(BAD_PNG);
            try (FileOutputStream out=new FileOutputStream(destination)) {
                if (bitmap.getWidth()!=width || bitmap.getHeight()!=height ||
                        !bitmap.compress(Bitmap.CompressFormat.PNG,100,out)) throw new IOException(BAD_PNG);
                out.getFD().sync();
            } finally { bitmap.recycle(); }
        }
    }

    private final File folder,active,previous;
    private final Encoder encoder;

    TexturePacks(File systemDir) { this(systemDir,new AndroidEncoder()); }
    TexturePacks(File systemDir,Encoder encoder) {
        folder=new File(systemDir,"swanstation/textures");
        active=new File(folder,GAME);
        previous=new File(folder,".mistfall-previous-"+GAME);
        this.encoder=encoder;
    }

    private boolean safeFolder() {
        return !Files.isSymbolicLink(folder.getParentFile().getParentFile().toPath())
                && !Files.isSymbolicLink(folder.getParentFile().toPath()) && !Files.isSymbolicLink(folder.toPath())
                && !Files.isSymbolicLink(active.toPath()) && !Files.isSymbolicLink(previous.toPath());
    }

    // Count without opening images. Only the gallery asks for known 4× page headers.
    int count() { return inventory(null,null); }

    Set<String> installedIds() { return installedIds(null); }
    Set<String> installedIds(Set<String> rimElm) {
        Set<String> ids=new TreeSet<>();
        inventory(ids,rimElm);
        return ids;
    }

    private static boolean is4xPage(File page) {
        // Imports are validated before publishing. Read only the PNG signature and IHDR.
        try (DataInputStream in=new DataInputStream(new FileInputStream(page))) {
            if (in.readLong()!=0x89504e470d0a1a0aL || in.readInt()!=13) return false;
            byte[] chunk=new byte[17];
            in.readFully(chunk);
            CRC32 crc=new CRC32();
            crc.update(chunk);
            ByteBuffer header=ByteBuffer.wrap(chunk);
            return (int)crc.getValue()==in.readInt() && header.getInt()==0x49484452 &&
                    header.getInt()==1024 && header.getInt()==1024;
        } catch (IOException | SecurityException e) { return false; }
    }

    private int inventory(Set<String> ids,Set<String> rimElm) {
        synchronized (SWAP) {
            if (!safeFolder()) return 0;
            try { recover(); } catch (IOException e) { return 0; }
            String[] names=active.list();
            int count=0;
            if (names!=null) for (String name:names) if (NAME.matcher(name).matches() &&
                    Files.isRegularFile(new File(active,name).toPath(),java.nio.file.LinkOption.NOFOLLOW_LINKS)) {
                count++;
                if (ids==null && rimElm==null) continue;
                String id=name.substring("vram-write-".length(),name.length()-4);
                if (ids!=null) ids.add(id);
                if (rimElm!=null && RimElmPages.group(id)!=0 && is4xPage(new File(active,name))) rimElm.add(id);
            }
            return count;
        }
    }

    private static void move(File from,File to) throws IOException {
        Files.move(from.toPath(),to.toPath(),StandardCopyOption.ATOMIC_MOVE);
    }

    private static void checkOwned(File directory) throws IOException {
        File[] children=directory.listFiles();
        if (children==null) throw new IOException(BUSY);
        for (File file:children) {
            if (!NAME.matcher(file.getName()).matches() || Files.isSymbolicLink(file.toPath()) || !file.isFile())
                throw new IOException(BUSY);
        }
    }

    private static void discard(File directory) {
        File[] files=directory.listFiles();
        if (files!=null) for (File file:files) if (NAME.matcher(file.getName()).matches()) file.delete();
        directory.delete();
    }

    // Recover if Android killed us between directory renames. Never touch another game's folder.
    private void recover() throws IOException {
        if (!active.exists() && previous.exists()) {
            checkOwned(previous);
            move(previous,active);
        }
    }

    private void publish(File staged) throws IOException {
        synchronized (SWAP) {
            if (!safeFolder()) throw new IOException(BUSY);
            recover();
            if (previous.exists()) {
                checkOwned(previous);
                discard(previous);
                if (previous.exists()) throw new IOException(BUSY);
            }
            if (active.exists()) {
                checkOwned(active);
                move(active,previous);
            }
            try { move(staged,active); }
            catch (IOException failure) { recover(); throw failure; }
            if (previous.exists()) discard(previous);
        }
    }

    String install(InputStream stream) throws IOException { return install(stream,null); }

    /** Call on the file worker. A loose PNG needs its original hash-bearing display name. */
    String install(InputStream stream,String displayName) throws IOException {
        return install(stream,displayName,null);
    }

    String install(InputStream stream,String displayName,IntConsumer decoded) throws IOException {
        File source=null,staged=null;
        try {
            try (InputStream in=stream) {
                if (in==null) throw new IOException("Cannot open the selected texture pack.");
                if (!safeFolder() || !(folder.isDirectory() || folder.mkdirs())) throw new IOException(BUSY);
                source=File.createTempFile("pack-",".tmp",folder);
                try (FileOutputStream out=new FileOutputStream(source)) {
                    byte[] block=new byte[65536];
                    long limit=Math.min(SOURCE,folder.getUsableSpace()-32L*MIB);
                    for (int n;(n=in.read(block))!=-1;) {
                        if (n==0) throw new IOException(INVALID);
                        if ((limit-=n)<0) throw new IOException("Pack exceeds 256 MiB or available space.");
                        out.write(block,0,n);
                    }
                }
            }
            staged=Files.createTempDirectory(folder.toPath(),".mistfall-").toFile();
            Import pack=new Import(staged);
            try (DataInputStream in=new DataInputStream(new BufferedInputStream(new FileInputStream(source)))) {
                in.mark(8);
                int signature=in.readInt();
                in.reset();
                if (signature==0x89504e47) {
                    String name=displayName==null?"":displayName.toLowerCase(Locale.ROOT);
                    if (!NAME.matcher(name).matches())
                        throw new IOException("Keep the original vram-write-<32 hex digits>.png filename.");
                    pack.image(name,in,source.length(),-1);
                } else if (signature==0x504b0304) pack.archive(source,decoded);
                else throw new IOException(INVALID);
            }
            if (pack.images==0) throw new IOException("No vram-write PNGs found for US Legaia.");
            publish(staged);
            return pack.images==1?"1 texture installed.":pack.images+" textures installed.";
        } catch (EOFException | java.util.zip.ZipException | IllegalArgumentException ex) {
            throw new IOException(INVALID,ex);
        } catch (java.nio.file.FileSystemException | FileNotFoundException | SecurityException ex) {
            throw new IOException("Check storage space and file access, then try again.",ex);
        } catch (OutOfMemoryError ex) {
            throw new IOException("Not enough memory. Try a smaller texture pack.",ex);
        } finally {
            if (source!=null) source.delete();
            if (staged!=null) discard(staged);
        }
    }

    private final class Import {
        final File staged;
        int images;
        long pixels,output;
        Import(File staged) { this.staged=staged; }

        void image(String name,DataInputStream in,long size,long crc) throws IOException {
            if (size<45) throw new IOException(BAD_PNG);
            if (size>MAX_FILE || ++images>MAX_IMAGES) throw new IOException(TOO_LARGE);
            File dest=new File(staged,name);
            if (dest.exists()) throw new IOException("Duplicate texture. Keep one PNG for each VRAM hash.");
            byte[] png=new byte[(int)size];
            in.readFully(png);
            if (in.read()!=-1) throw new IOException(INVALID);
            if (crc>=0) {
                CRC32 check=new CRC32();
                check.update(png);
                if (crc!=check.getValue()) throw new IOException(INVALID);
            }
            ByteBuffer header=ByteBuffer.wrap(png);
            if (header.getLong()!=0x89504e470d0a1a0aL || header.getInt()!=13 || header.getInt()!=0x49484452)
                throw new IOException(BAD_PNG);
            int width=header.getInt(),height=header.getInt();
            if (width<=0 || height<=0 || width>MAX_SIDE || height>MAX_SIDE ||
                    (pixels+=(long)width*height)>128L*MIB) throw new IOException(TOO_LARGE);
            if (staged.getUsableSpace()<32L*MIB+5L*width*height)
                throw new IOException("Free up space and try the texture pack again.");
            validateChunks(png);
            encoder.encode(png,width,height,dest);
            if (dest.length()==0) throw new IOException(BAD_PNG);
            if ((output+=dest.length())>512L*MIB) throw new IOException(TOO_LARGE);
        }

        void archive(File source,IntConsumer decoded) throws IOException {
            int count=entryCount(source);
            try (ZipFile zip=new ZipFile(source)) {
                if (zip.size()!=count) throw new IOException(INVALID);
                Enumeration<? extends ZipEntry> entries=zip.entries();
                long total=0;
                while (entries.hasMoreElements()) {
                    ZipEntry entry=entries.nextElement();
                    String name=textureName(entry);
                    long size=entry.getSize();
                    if (size<0 || entry.getCrc()<0 || size>512L*MIB-total) throw new IOException(TOO_LARGE);
                    total+=size;
                    if (name==null) continue;
                    try (DataInputStream in=new DataInputStream(zip.getInputStream(entry))) {
                        image(name,in,size,entry.getCrc());
                    }
                    if (decoded!=null) decoded.accept(images);
                }
            }
        }
    }

    // Check the central directory before ZipFile allocates its index. ZIP64 and split packs are unnecessary.
    private static int entryCount(File source) throws IOException {
        byte[] tail=new byte[(int)Math.min(source.length(),65557)];
        try (RandomAccessFile file=new RandomAccessFile(source,"r")) {
            file.seek(file.length()-tail.length);
            file.readFully(tail);
        }
        ByteBuffer b=ByteBuffer.wrap(tail).order(ByteOrder.LITTLE_ENDIAN);
        for (int i=tail.length-22;i>=0;i--) {
            if (b.getInt(i)!=0x06054b50 || i+22+(b.getShort(i+20)&65535)!=tail.length) continue;
            int count=b.getShort(i+10)&65535;
            long size=b.getInt(i+12)&0xffffffffL;
            if (count>MAX_ENTRIES || size>8*MIB) throw new IOException(TOO_LARGE);
            if (b.getInt(i+4)!=0 || b.getShort(i+8)!=count || b.getInt(i+16)+size!=source.length()-tail.length+i)
                throw new IOException(INVALID);
            return count;
        }
        throw new IOException(INVALID);
    }

    private static String textureName(ZipEntry entry) throws IOException {
        String path=entry.getName();
        if (path.isEmpty() || path.length()>1024 || path.startsWith("/") || path.contains("\\") ||
                path.indexOf(':')>=0 || path.indexOf(0)>=0) throw new IOException(INVALID);
        String[] parts=path.split("/",-1);
        boolean skip=entry.isDirectory();
        for (int i=0;i<parts.length;i++) {
            String part=parts[i];
            if (part.equals("..") || part.equals(".") || (part.isEmpty() && i<parts.length-1))
                throw new IOException(INVALID);
            if (part.startsWith(".") || part.equalsIgnoreCase("__MACOSX") ||
                    (SERIAL.matcher(part).matches() && !part.equalsIgnoreCase(GAME))) skip=true;
        }
        String name=parts[parts.length-1].toLowerCase(Locale.ROOT);
        if (skip || !name.startsWith("vram-write-")) return null;
        if (!NAME.matcher(name).matches()) throw new IOException("Use vram-write PNGs with 32 hex digits.");
        return name;
    }

    // BitmapFactory can return partial pixels for truncated input. Require complete CRC-checked chunks.
    private static void validateChunks(byte[] png) throws IOException {
        ByteBuffer b=ByteBuffer.wrap(png);
        b.position(8);
        CRC32 crc=new CRC32();
        boolean data=false;
        while (b.remaining()>=12) {
            int length=b.getInt(),kind=b.getInt();
            if (length<0 || length>b.remaining()-4 || (kind==0x49484452 && b.position()!=16))
                throw new IOException(BAD_PNG);
            crc.reset();
            crc.update(png,b.position()-4,length+4);
            b.position(b.position()+length);
            if ((int)crc.getValue()!=b.getInt()) throw new IOException(BAD_PNG);
            if (kind==0x49444154 && length>0) data=true;
            if (kind==0x49454e44) {
                if (data && length==0 && !b.hasRemaining()) return;
                throw new IOException(BAD_PNG);
            }
        }
        throw new IOException(BAD_PNG);
    }
}
