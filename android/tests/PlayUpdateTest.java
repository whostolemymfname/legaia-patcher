package com.mistfall.legaia;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Arrays;

/** No device, network, real signing key or credentials required. */
public final class PlayUpdateTest {
    private static final String VERSION="0.5.0-alpha.8";
    private static final String PACKAGE="com.mistfall.legaia.play";
    private static final String CERT="e773ec545d2192deaab05bc76e20aae4dd59e37cbf0af6ccf716a7d69c4b34b4";
    private static final String HASH="ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad";

    private static void check(boolean condition) {
        if (!condition) throw new AssertionError();
    }

    private static void invalid(String label,int code,String sha) {
        try { new PlayUpdateFile(label,code,sha); }
        catch (IOException expected) { return; }
        throw new AssertionError("Accepted invalid release");
    }

    private static void rejectLength(int length,int max) throws Exception {
        try {
            PlayUpdateFile.copy(new ByteArrayInputStream(new byte[4]),new ByteArrayOutputStream(),length,max,null);
        } catch (IOException expected) { return; }
        throw new AssertionError("Accepted invalid transfer");
    }

    public static void main(String[] args) throws Exception {
        check(new PlayUpdateFile("0.5.0-alpha.8.1",14,HASH).accepts(13,PACKAGE,"0.5.0-alpha.8.1",14,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.8.2",15,HASH).accepts(14,PACKAGE,"0.5.0-alpha.8.2",15,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.9",16,HASH).accepts(15,PACKAGE,"0.5.0-alpha.9",16,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.10",17,HASH).accepts(16,PACKAGE,"0.5.0-alpha.10",17,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.11",18,HASH).accepts(17,PACKAGE,"0.5.0-alpha.11",18,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.12",19,HASH).accepts(18,PACKAGE,"0.5.0-alpha.12",19,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.12.1",20,HASH).accepts(19,PACKAGE,"0.5.0-alpha.12.1",20,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.14",23,HASH).accepts(22,PACKAGE,"0.5.0-alpha.14",23,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.14.1",24,HASH).accepts(23,PACKAGE,"0.5.0-alpha.14.1",24,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.14.2",25,HASH).accepts(24,PACKAGE,"0.5.0-alpha.14.2",25,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.14.3",26,HASH).accepts(25,PACKAGE,"0.5.0-alpha.14.3",26,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.14.4",27,HASH).accepts(26,PACKAGE,"0.5.0-alpha.14.4",27,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.14.5",28,HASH).accepts(27,PACKAGE,"0.5.0-alpha.14.5",28,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.14.6",29,HASH).accepts(28,PACKAGE,"0.5.0-alpha.14.6",29,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.14.7",30,HASH).accepts(29,PACKAGE,"0.5.0-alpha.14.7",30,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.14.8",31,HASH).accepts(30,PACKAGE,"0.5.0-alpha.14.8",31,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.14.9",32,HASH).accepts(31,PACKAGE,"0.5.0-alpha.14.9",32,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.14.10",33,HASH).accepts(32,PACKAGE,"0.5.0-alpha.14.10",33,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.14.11",34,HASH).accepts(33,PACKAGE,"0.5.0-alpha.14.11",34,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.15",35,HASH).accepts(34,PACKAGE,"0.5.0-alpha.15",35,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.13.1",22,HASH).accepts(21,PACKAGE,"0.5.0-alpha.13.1",22,CERT));
        check(new PlayUpdateFile("0.5.0-alpha.13",21,HASH).accepts(20,PACKAGE,"0.5.0-alpha.13",21,CERT));
        PlayUpdateFile update=new PlayUpdateFile(VERSION,13,HASH);
        check(update.accepts(12,PACKAGE,VERSION,13,CERT));
        check(!update.accepts(13,PACKAGE,VERSION,13,CERT));
        check(!update.accepts(14,PACKAGE,VERSION,13,CERT));
        check(!update.accepts(12,"com.mistfall.legaia",VERSION,13,CERT));
        check(!update.accepts(12,PACKAGE,"0.5.0-alpha.9",13,CERT));
        check(!update.accepts(12,PACKAGE,VERSION,14,CERT));
        check(!update.accepts(12,PACKAGE,VERSION,13,HASH));
        invalid("",13,HASH);
        invalid("1.0<unsafe>",13,HASH);
        invalid(VERSION,-1,HASH);
        invalid(VERSION,13,HASH.substring(1));
        invalid(VERSION,13,"g"+HASH.substring(1));
        rejectLength(-1,3);
        rejectLength(4,3);
        rejectLength(0,4);
        rejectLength(5,6);
        rejectLength(3,4);
        byte[] text=new byte[]{97,98,99};
        ByteArrayOutputStream sink=new ByteArrayOutputStream();
        check(HASH.equals(PlayUpdateFile.copy(new ByteArrayInputStream(text),sink,-1,3,null)));
        check(Arrays.equals(text,sink.toByteArray()));
        byte[] data=new byte[100000];
        final int[] last={0};
        String hash=PlayUpdateFile.copy(new ByteArrayInputStream(data),sink,data.length,data.length,
                new PlayUpdateFile.Progress() {
                    @Override public void report(int p) {
                        check(p>last[0] && p<100);
                        last[0]=p;
                    }
                });
        check(last[0]>=97);
        data[50000]++;
        check(!hash.equals(PlayUpdateFile.copy(new ByteArrayInputStream(data),sink,data.length,data.length,null)));
        System.out.println("PASS updates, version checks, package identity, pinned signer, digest, progress and limits");
    }
}
