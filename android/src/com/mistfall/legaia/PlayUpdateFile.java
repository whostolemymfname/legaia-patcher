package com.mistfall.legaia;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** Pure Java checks shared by the download and the final installer copy. */
final class PlayUpdateFile {
    static final String PACKAGE="com.mistfall.legaia.play";
    static final String CERT="e773ec545d2192deaab05bc76e20aae4dd59e37cbf0af6ccf716a7d69c4b34b4";
    static final int MAX_APK=64*1024*1024;
    final String version, sha;
    final int code;

    PlayUpdateFile(String version,int code,String sha) throws IOException {
        if (code<1 || version==null || !version.matches("[0-9][a-zA-Z0-9.+-]{0,63}") ||
                sha==null || !sha.matches("[0-9a-f]{64}")) throw new IOException("Invalid update metadata");
        this.version=version;
        this.code=code;
        this.sha=sha;
    }

    boolean accepts(long installed,String name,String label,long apkCode,String signer) {
        return code>installed && apkCode==code && version.equals(label) &&
                PACKAGE.equals(name) && CERT.equals(signer);
    }

    static MessageDigest digest() {
        try { return MessageDigest.getInstance("SHA-256"); }
        catch (NoSuchAlgorithmException e) { throw new AssertionError(e); }
    }

    static String hex(byte[] data) {
        StringBuilder result=new StringBuilder(data.length*2);
        for (byte b:data) result.append(Character.forDigit((b>>4)&15,16)).append(Character.forDigit(b&15,16));
        return result.toString();
    }

    interface Progress { void report(int percent); }

    static String copy(InputStream in,OutputStream out,long length,int limit,Progress listener) throws IOException {
        if (length>limit || length==0) throw new IOException("Unexpected length");
        MessageDigest digest=digest();
        long start=System.nanoTime();
        int bytes=0, progress=0;
        byte[] buffer=new byte[32768];
        for (int n;(n=in.read(buffer))!=-1;) {
            if (n>limit-bytes || System.nanoTime()-start>120000000000L ||
                    Thread.currentThread().isInterrupted()) throw new IOException("Transfer interrupted");
            bytes+=n;
            digest.update(buffer,0,n);
            if (out!=null) out.write(buffer,0,n);
            if (listener!=null && length>0) {
                int percent=(int)Math.min(99,bytes*100L/length);
                if (percent>=progress+2) listener.report(progress=percent);
            }
        }
        if (bytes==0 || (length>0 && bytes!=length)) throw new IOException("Incomplete file");
        return hex(digest.digest());
    }
}
