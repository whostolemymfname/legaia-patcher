package com.mistfall.legaia;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import static java.nio.charset.StandardCharsets.UTF_8;

/** Desktop stand-in for Retro.java. All requests terminate here, with canned replies. */
final class Retro {
    private static native void login(byte[] user, byte[] secret, boolean token);
    private static native void logout();
    private static native void response(long id, int status, byte[] body);
    private static native void startGame(byte[] path);
    private static native void endGame();
    private static native void tick(boolean idle);
    private static native void setFlag(boolean on);

    private static final String LOGIN = """
        {"Success":true,"User":"Fixture","Token":"ExampleToken","Score":0,"Messages":0}
        """;
    private static final String GAME = """
        {"Success":true,"GameId":11299,"Title":"Offline disc","ConsoleId":12,
         "ImageIconUrl":"https://example.invalid/Images/12.png","RichPresenceGameId":11299,
         "RichPresencePatch":"","Sets":[{"AchievementSetId":1,"GameId":11299,"Type":"core",
         "Title":null,"ImageIconUrl":"https://example.invalid/Images/12.png","Leaderboards":[],
         "Achievements":[{"ID":42,"Title":"Fixture unlock","Description":"Set the test flag",
         "Flags":3,"Points":5,"MemAddr":"0xH012345=1","Author":"Fixture","BadgeName":"00001",
         "Created":1700000000,"Modified":1700000000}]}]}
        """;
    private static final String SESSION = "{\"Success\":true}";
    private static final String AWARD = """
        {"Success":true,"Score":0,"SoftcoreScore":5,"AchievementID":42,"AchievementsRemaining":0}
        """;
    private static final String AUTH = "&u=Fixture&t=ExampleToken";
    private record Request(long id, String form) {
        void reply(int status, String body) { response(id, status, body.getBytes(UTF_8)); }
    }
    private static final ArrayDeque<Request> requests = new ArrayDeque<>();
    private static final List<String> events = new ArrayList<>();

    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    // Match the real native callbacks. Replies happen after JNI returns, like Swan.WORKER.
    private static void send(long id, String url, byte[] post, String clause) {
        check(url.equals("https://retroachievements.org/dorequest.php"), "unexpected endpoint");
        check(clause.startsWith("rcheevos/"), "missing client version");
        requests.add(new Request(id, new String(post, UTF_8)));
    }

    private static void authenticated(byte[] name, byte[] token) {
        check(new String(name, UTF_8).equals("Fixture"), "bad user");
        check(new String(token, UTF_8).equals("ExampleToken"), "bad token");
        events.add("signed in");
    }

    private static void report(String status, int count, int total, byte[] title) {
        events.add(status + " " + count + "/" + total + (title == null ? "" : " " + new String(title, UTF_8)));
    }

    private static Request request(String prefix) {
        check(requests.size() == 1, "expected one request for " + prefix + ", events " + events);
        Request request = requests.remove();
        check(request.form.startsWith(prefix), "unexpected form " + request.form);
        return request;
    }

    private static void expect(String... expected) {
        check(events.equals(List.of(expected)), "expected " + List.of(expected) + ", got " + events);
        check(requests.isEmpty(), "unexpected HTTP request");
        events.clear();
    }

    private static Request signIn(boolean token) {
        login("Fixture".getBytes(UTF_8), (token ? "ExampleToken" : "test&only").getBytes(UTF_8), token);
        return request(token ? "r=login2" + AUTH : "r=login2&u=Fixture&p=test%26only");
    }

    public static void main(String[] args) {
        System.loadLibrary("retrotest");
        byte[] disc = args[0].getBytes(UTF_8);
        String hash = "&m=" + args[1];
        String sets = "r=achievementsets" + AUTH + hash;
        String session = "r=startsession" + AUTH + "&g=11299&h=0" + hash + "&l=";

        signIn(false).reply(401, """
            {"Success":false,"Error":"Invalid login","Status":401,"Code":"invalid_credentials"}
            """);
        expect("invalid 0/0");
        signIn(true).reply(403, """
            {"Success":false,"Error":"Expired token","Status":401,"Code":"expired_token"}
            """);
        expect("invalid 0/0");
        signIn(true).reply(-1, "");
        expect("offline 0/0");
        Request stale = signIn(false);
        logout();
        Request current = signIn(true);
        stale.reply(200, LOGIN);
        stale.reply(200, LOGIN); // Duplicate completions must also be harmless.
        expect();
        current.reply(200, LOGIN);
        expect("signed in");

        startGame((args[0] + ".missing").getBytes(UTF_8));
        expect("unknown 0/0");
        startGame(disc);
        request(sets).reply(200, GAME);
        request(session).reply(200, SESSION);
        expect("active 0/1");
        tick(false);
        setFlag(true);
        tick(true); // Idle ticks cannot evaluate achievements.
        expect();
        tick(false);
        request("r=awardachievement" + AUTH + "&a=42&h=0" + hash + "&v=").reply(200, AWARD);
        expect("active 1/1 Fixture unlock");
        // Quit before the next frame while rcheevos still has a pending mastery event.
        endGame();
        setFlag(false);
        tick(false);
        setFlag(true);
        tick(false);
        expect();
        logout();

        signIn(false).reply(200, LOGIN);
        expect("signed in");
        startGame(disc);
        request(sets).reply(404, """
            {"Success":false,"Error":"Unknown game","Code":"not_found","Status":404}
            """);
        expect("unknown 0/0");
        logout();
        signIn(true).reply(200, LOGIN);
        expect("signed in");
        startGame(disc);
        request(sets).reply(200, GAME.replace("11299", "99999"));
        request(session.replace("g=11299", "g=99999")).reply(200, SESSION);
        expect("unknown 0/0");
        logout();
        signIn(true).reply(200, LOGIN);
        expect("signed in");
        startGame(disc);
        Request lateSets = request(sets);
        endGame();
        lateSets.reply(200, GAME);
        tick(false);
        expect();
        startGame(disc);
        request(sets).reply(200, GAME);
        Request lateSession = request(session);
        logout();
        lateSession.reply(200, SESSION);
        startGame(disc);
        tick(false);
        expect();
        System.out.println("Offline JNI passed. Login, CHD hash, Softcore session, unlock and sign-out.");
    }
}
