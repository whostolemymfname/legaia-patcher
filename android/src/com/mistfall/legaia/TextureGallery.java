package com.mistfall.legaia;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.*;
import java.util.function.IntConsumer;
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
    private static final String NO_MATCH="No matching pages. Save a scene in Rim Elm and try again.";
    private final File gallery;
    private final TexturePacks packs;

    TextureGallery(File root,TexturePacks packs) {
        gallery=new File(root,"texture-pages.dat");
        this.packs=packs;
    }

    private static final class Page implements Comparable<Page> {
        final String id;
        final int x,y,bpp,offset,group;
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
            group=bpp==4?RimElmPages.group(id):0;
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
                        .append(",\"draws\":").append(p.draws).append(",\"group\":").append(p.group).append('}');
            }
            return result.append(']').toString();
        } catch (IOException | SecurityException e) { return "[]"; }
    }

    String preview(String id,boolean enhanced) throws IOException {
        return preview(id,enhanced?2:1);
    }

    String previewRimElm(String id) throws IOException { return preview(id,4); }

    private String preview(String id,int scale) throws IOException {
        try (RandomAccessFile file=open()) {
            return Base64.getEncoder().encodeToString(image(file,index(file).get(id),scale));
        }
    }

    int rimElmCount() {
        Set<String> rimElm=new HashSet<>();
        packs.installedIds(rimElm);
        return rimElm.size();
    }

    private static void entry(ZipOutputStream zip,String name,byte[] bytes) throws IOException {
        ZipEntry entry=new ZipEntry(name);
        // PNG already uses deflate. Changing compression levels after the CSVs
        // can corrupt the first PNG on Android. Store its bytes directly.
        if (name.endsWith(".png")) {
            CRC32 crc=new CRC32();
            crc.update(bytes);
            entry.setMethod(ZipEntry.STORED);
            entry.setSize(bytes.length);
            entry.setCompressedSize(bytes.length);
            entry.setCrc(crc.getValue());
        }
        zip.putNextEntry(entry);
        zip.write(bytes);
        zip.closeEntry();
    }

    // Snapshot one saved scene, even if a newer capture replaces it during the export.
    // Derive previews from the gallery, never from imported pixels.
    int writeReport(OutputStream out,String reportJson,String matchesJson) throws IOException {
        if (out==null || reportJson==null || matchesJson==null) throw new IOException("Missing report data.");
        Set<String> rimElm=new HashSet<>();
        Set<String> installed=packs.installedIds(rimElm);
        try (RandomAccessFile file=Files.notExists(gallery.toPath(),java.nio.file.LinkOption.NOFOLLOW_LINKS)?null:open();
             ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(out))) {
            List<Page> pages=file==null?new ArrayList<>():new ArrayList<>(index(file).values());
            Collections.sort(pages);
            StringBuilder inventory=new StringBuilder("id\n");
            for (String id:installed) inventory.append(id).append('\n');
            StringBuilder rows=new StringBuilder("id,x,y,bpp,draws,installed\n");
            for (Page p:pages) rows.append(p.id).append(',').append(p.x).append(',').append(p.y)
                    .append(',').append(p.bpp).append(',').append(p.draws).append(',')
                    .append(installed.contains(p.id)).append('\n');

            String notes="Mistfall HD report for SCUS-94254\n\n"+
                    pages.size()+" preview pairs from the last saved scene. "+installed.size()+" installed IDs.\n"+
                    "Match each filename in original/ (256 x 256) with enhanced/ (512 x 512 Scale2x).\n"+
                    "rim-elm-4x/ adds 1024 x 1024 previews for saved Rim Elm pages with matching 4x replacements.\n"+
                    "Mistfall generates all previews from saved pixels. Imported images and screen captures are excluded.\n"+
                    (pages.isEmpty()?"No saved gallery. Save a scene and export again to include previews.\n":"")+
                    "\ngallery.csv lists page IDs, VRAM coordinates, bit depth, capture draws and installation by ID.\n"+
                    "installed.csv lists all installed IDs, even those outside this scene. Installation alone does not prove use.\n"+
                    "report.json includes the version, game serial, requested settings, gallery IDs, categories and selections.\n"+
                    "During play, session.video gives the actual output and cumulative counters. At home, session is null.\n"+
                    "session.video.smart and sharpen describe the last presented frame. Compare them with requested.output.\n"+
                    "session.timing covers up to 300 normal-speed frame intervals since changing graphics. Times are microseconds.\n"+
                    "Work includes emulation, audio and display waits before pacing sleep. Slow intervals exceed 1.5 times the target.\n"+
                    "session.recent contains up to ten earlier renderer readings, spaced at least 60 game frames apart.\n"+
                    "session.video.automatic tracks automatic 4x activity and storage. Automatic library images stay on the device.\n"+
                    "matches.json lists installed pack totals by indexed page ID. Capture draws are separate from these totals.\n"+
                    "Matches count PS1 draw commands that found a decoded replacement. Batches count OpenGL draws using it.\n"+
                    "Commands can be combined or split. Visible changes still need a visual check.\n";
            entry(zip,"README.txt",notes.getBytes(StandardCharsets.UTF_8));
            entry(zip,"report.json",reportJson.getBytes(StandardCharsets.UTF_8));
            entry(zip,"matches.json",matchesJson.getBytes(StandardCharsets.UTF_8));
            entry(zip,"gallery.csv",rows.toString().getBytes(StandardCharsets.UTF_8));
            entry(zip,"installed.csv",inventory.toString().getBytes(StandardCharsets.UTF_8));
            for (Page p:pages) {
                String name="vram-write-"+p.id+".png";
                entry(zip,"original/"+name,image(file,p,1));
                entry(zip,"enhanced/"+name,image(file,p,2));
                if (p.group!=0 && rimElm.contains(p.id)) entry(zip,"rim-elm-4x/"+name,image(file,p,4));
            }
            return pages.size();
        }
    }

    void install(String ids) throws IOException {
        if (ids==null || ids.length()>MAX_SELECTED*33-1) throw new IOException(CHOOSE);
        String[] selected=ids.split(",",-1);
        if (selected.length>MAX_SELECTED) throw new IOException(CHOOSE);
        build(selected,0,null);
    }

    int installRimElm(int mask) throws IOException { return installRimElm(mask,null); }
    int installRimElm(int mask,IntConsumer progress) throws IOException {
        if (mask==0 || (mask&~RimElmPages.ALL)!=0) throw new IOException("Select Rim Elm materials first.");
        return build(null,mask,progress);
    }

    // The automatic pack can only include known hashes. Keep the manual 2x selection limit independent.
    private int build(String[] selected,int mask,IntConsumer progress) throws IOException {
        File archive=File.createTempFile("gallery-",".zip",gallery.getParentFile());
        try {
            List<Page> chosen=new ArrayList<>();
            try (RandomAccessFile file=open();
                 ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(new FileOutputStream(archive)))) {
                Map<String,Page> pages=index(file);
                if (mask!=0) {
                    for (Page page:pages.values()) if ((page.group&mask)!=0) chosen.add(page);
                    if (chosen.isEmpty()) throw new IOException(NO_MATCH);
                } else for (String id:selected) {
                    Page page=pages.remove(id);
                    if (page==null) throw new IOException(CHOOSE);
                    chosen.add(page);
                }
                for (int i=0;i<chosen.size();i++) {
                    Page page=chosen.get(i);
                    entry(zip,"vram-write-"+page.id+".png",image(file,page,mask!=0?4:2));
                    if (progress!=null) progress.accept(75*(i+1)/chosen.size());
                }
            }
            // Reuse the normal decoder, limits and atomic pack swap. A failed build keeps the old pack.
            packs.install(new FileInputStream(archive),null,progress==null?null:new IntConsumer() {
                @Override public void accept(int n) { progress.accept(75+24*n/chosen.size()); }
            });
            return chosen.size();
        } finally { archive.delete(); }
    }

    private static int channel(int value) {
        int c=value&31;
        return (c<<3)|(c>>2);
    }

    private static byte[] image(RandomAccessFile file,Page page,int scale) throws IOException {
        if (page==null) throw new IOException(CHOOSE);
        if (scale==4 && page.group==0) throw new IOException(NO_MATCH);
        file.seek(page.offset);
        byte[] data=new byte[2*PIXELS];
        file.readFully(data);
        int[] colors=new int[PIXELS];
        for (int i=0;i<PIXELS;i++) {
            int word=(data[2*i]&255)|((data[2*i+1]&255)<<8);
            // Only zero is transparent. 0x8000 is visible black.
            if (word!=0) colors[i]=(channel(word)<<24)|(channel(word>>5)<<16)|(channel(word>>10)<<8)|255;
        }
        if (scale==4) return png(RimElm.enhance(colors,page.group),SIDE*4);
        return scale==2?png(scale2x(colors),SIDE*2):png(colors,SIDE);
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
        Deflater deflater=new Deflater(size==SIDE*4?Deflater.BEST_SPEED:Deflater.DEFAULT_COMPRESSION);
        try (DeflaterOutputStream compressed=new DeflaterOutputStream(pixels,deflater,16384)) {
            ByteBuffer row=ByteBuffer.allocate(1+4*size);
            for (int y=0;y<size;y++) {
                row.position(1);
                row.asIntBuffer().put(colors,y*size,size);
                compressed.write(row.array());
            }
        } finally { deflater.end(); }
        try (DataOutputStream out=new DataOutputStream(image)) {
            out.writeLong(0x89504e470d0a1a0aL);
            chunk(out,"IHDR",ByteBuffer.allocate(13).putInt(size).putInt(size).put((byte)8).put((byte)6).array());
            chunk(out,"IDAT",pixels.toByteArray());
            chunk(out,"IEND",new byte[0]);
        }
        return image.toByteArray();
    }
}
