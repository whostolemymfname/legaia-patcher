package com.mistfall.legaia;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;

/** Generated PS1 input with known material IDs. Never requires a game or an Android device. */
public final class AutoLibraryTest {
    private static final String A="3d1e7070e26f1910fb5c3160d29c6718";
    private static final String B="0743215931cb2dfe5e4206fdea12c0bf";
    private static final String C="5fa992b1882b30449392e9905bca06a0";

    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }

    private static byte[] record(String id) {
        ByteBuffer data=ByteBuffer.allocate(48+2*256*256).order(ByteOrder.LITTLE_ENDIAN);
        data.put(id.getBytes(StandardCharsets.US_ASCII)).putInt(768).putInt(0).putInt(4).putInt(55);
        short[] palette={0,(short)0x8000,31,0x03e0,0x7c00,0x7fff,0x1988,0x3a8b};
        for (int i=0;i<65536;i++) data.putShort(palette[(i+(i>>8))%palette.length]);
        return data.array();
    }

    private static void reject(AutoLibrary cache,byte[] data) throws IOException {
        try { cache.resolve(data); throw new AssertionError("Invalid record accepted"); }
        catch (IOException expected) { check(!cache.limited()); }
    }

    private static void test(File root) throws IOException {
        AutoLibrary cache=new AutoLibrary(root);
        File directory=new File(root,"auto-hd-v1");
        File first=new File(directory,A+".mhd"),second=new File(directory,B+".mhd");
        check(!directory.exists() && cache.count()==0 && cache.bytes()==0);
        reject(cache,null);
        reject(cache,new byte[500]);
        for (int field:new int[]{0,35,39,40}) {
            byte[] data=record(A);
            data[field]=-1;
            reject(cache,data);
        }
        check(!directory.exists());
        int[] original=cache.resolve(record(A));
        check(original.length==1024*1024 && original[0]==0 && original[4]==255);
        check(cache.count()==1 && cache.bytes()==first.length() && !cache.limited() && cache.reused()==0);
        check(cache.bytes()>0 && cache.bytes()<4*1024*1024);
        byte[] same=record(A);
        same[33]=1;
        same[44]=99;
        AutoLibrary reopened=new AutoLibrary(root);
        reopened.refresh();
        check(reopened.count()==1 && reopened.bytes()==first.length());
        check(Arrays.equals(original,reopened.resolve(same)) && reopened.reused()==1);
        byte[] damaged=Files.readAllBytes(first.toPath());
        damaged[damaged.length-8]^=1;
        Files.write(first.toPath(),damaged);
        check(Arrays.equals(original,reopened.resolve(same)) && reopened.reused()==1);
        check(Arrays.equals(original,reopened.resolve(same)) && reopened.reused()==2);
        byte[] changed=record(A);
        changed[48]=31;
        check(reopened.resolve(changed)[0]!=0 && reopened.reused()==2);
        check(Arrays.equals(original,reopened.resolve(record(A))) && reopened.reused()==2);

        // Small test budget admits exactly two entries, even across a restart.
        reopened.resolve(record(B));
        long two=reopened.bytes();
        check(reopened.count()==2 && two==first.length()+second.length());
        AutoLibrary bounded=new AutoLibrary(root,two+1024,0);
        bounded.refresh();
        check(Arrays.equals(original,bounded.resolve(record(A))) && bounded.reused()==1);
        bounded.resolve(record(C));
        check(bounded.count()==2 && bounded.bytes()<=two+1024 && first.exists() && !second.exists());

        AutoLibrary tight=new AutoLibrary(root,two+1024,Long.MAX_VALUE/2);
        tight.refresh();
        check(tight.limited() && Arrays.equals(original,tight.resolve(record(B))));
        check(!second.exists() && tight.count()==2 && tight.limited());
        check(Arrays.equals(original,tight.resolve(record(A))) && tight.reused()==1);
        File partial=new File(directory,"page-1234.part"),foreign=new File(directory,"other.txt");
        File capture=new File(root,"texture-pages.dat"),pack=new File(root,"swanstation");
        check(partial.createNewFile() && foreign.createNewFile() && capture.createNewFile() && pack.mkdir());
        bounded.refresh();
        check(!partial.exists() && bounded.count()==2 && !bounded.limited());
        bounded.clear();
        check(bounded.count()==0 && bounded.bytes()==0 && !first.exists());
        check(foreign.exists() && capture.exists() && pack.isDirectory());

        // A blocked private directory must leave the manual pack and in-memory display intact.
        check(foreign.delete() && directory.delete() && directory.createNewFile());
        AutoLibrary blocked=new AutoLibrary(root);
        check(Arrays.equals(original,blocked.resolve(record(A))) && blocked.limited() && blocked.count()==0);
        check(directory.isFile() && pack.isDirectory() && capture.isFile());
    }

    private static void remove(File file) {
        File[] children=file.listFiles();
        if (children!=null) for (File child:children) remove(child);
        check(file.delete());
    }

    public static void main(String[] args) throws Exception {
        File root=Files.createTempDirectory("automatic-hd").toFile();
        try { test(root); } finally { remove(root); }
        System.out.println("PASS automatic texture cache, lossless reuse, corruption, LRU, low storage and isolation");
    }
}
