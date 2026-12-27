package com.mistfall.legaia;

import android.content.Context;
import java.lang.ref.WeakReference;
import java.util.Arrays;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.ScheduledFuture;
import org.json.JSONObject;
import static java.nio.charset.StandardCharsets.UTF_8;

/** One process-wide Softcore client. JNI, game changes and HTTP completions share the core worker. */
final class Retro {
    private static native void login(byte[] user,byte[] secret,boolean token);
    private static native void logout();
    private static native void response(long request,int code,byte[] body);
    private static native void startGame(byte[] path);
    private static native void endGame();
    private static native void tick(boolean idle);

    private static volatile WeakReference<MainActivity> host = new WeakReference<>(null);
    private static volatile String snapshot = "{}";
    private static Context context;
    private static boolean initialized, signedIn, loading, remembered, patched;
    private static String user="", last="", status="off", game;
    private static int unlocked, total;
    private static ScheduledFuture<?> idle;

    static String info() { return snapshot; }

    static void attach(MainActivity activity) {
        host = new WeakReference<>(activity);
        Swan.WORKER.execute(new Runnable() { @Override public void run() {
            if (initialized) return;
            initialized=true;
            context=activity.getApplicationContext();
            String[] account=RetroAccount.load(context);
            if (account!=null) authenticate(account[0],account[1],true);
            else publish("");
        }});
    }

    static void account(MainActivity activity,String action) {
        if ("login".equals(action)) {
            RetroAccount.login(activity,new RetroAccount.Callback() {
                @Override public void accept(String name,String password) {
                    Swan.WORKER.execute(new Runnable() {
                        @Override public void run() { authenticate(name,password,false); }
                    });
                }
            });
        } else if ("logout".equals(action)) {
            Swan.WORKER.execute(new Runnable() { @Override public void run() {
                if (idle!=null) { idle.cancel(false); idle=null; }
                if (signedIn || loading) logout();
                loading=signedIn=remembered=false;
                user=last="";
                unlocked=total=0;
                status=RetroAccount.clear(context) ? "off" : "clearFailed";
                publish("");
            }});
        } else if ("retry".equals(action)) {
            Swan.WORKER.execute(new Runnable() { @Override public void run() {
                if (loading || signedIn) return;
                String[] account=RetroAccount.load(context);
                if (account!=null) authenticate(account[0],account[1],true);
                else { remembered=false; status="off"; publish(""); }
            }});
        }
    }

    private static void authenticate(String name,String password,boolean token) {
        if (signedIn || loading || name.isEmpty() || password.isEmpty()) return;
        remembered=token;
        loading=true;
        status="signing";
        publish("");
        byte[] secret=password.getBytes(UTF_8);
        try {
            System.loadLibrary("mistfall");
            login(name.getBytes(UTF_8),secret,token);
        } catch (LinkageError ex) { loading=false; status="unavailable"; publish(""); }
        finally { Arrays.fill(secret,(byte)0); }
    }

    // Called from JNI. Never return the login response, session token or request data to the page.
    private static void authenticated(byte[] name,byte[] token) {
        loading=false;
        signedIn=true;
        // Keep pending unlock retries working while paused, without retaining an Activity.
        idle=Swan.WORKER.scheduleWithFixedDelay(new Runnable() {
            @Override public void run() { if (signedIn) tick(true); }
        },1,1,TimeUnit.SECONDS);
        user=new String(name,UTF_8);
        remembered=RetroAccount.save(context,user,new String(token,UTF_8));
        Arrays.fill(token,(byte)0);
        status="ready";
        publish("");
        if (game!=null) Swan.WORKER.execute(new Runnable() { @Override public void run() { identify(); } });
    }

    private static void send(long request,String url,byte[] post,String clause) {
        RetroHttp.request(url,post,"MistfallPlay/0.5.0-alpha.7.1 (Android; SwanStation) "+clause,
            new RetroHttp.Reply() {
                @Override public void accept(int code,byte[] body) {
                    Swan.WORKER.execute(new Runnable() {
                        @Override public void run() {
                            try { response(request,code,body); }
                            finally { if (body!=null) Arrays.fill(body,(byte)0); }
                        }
                    });
                }
            });
    }

    private static void report(String state,int count,int size,byte[] title) {
        if ("invalid".equals(state) || "offline".equals(state)) {
            signedIn=loading=false;
            if ("invalid".equals(state)) {
                remembered=!RetroAccount.clear(context);
            }
        }
        status=state;
        unlocked=count;
        total=size;
        if (title!=null) last=new String(title,UTF_8);
        publish(title==null ? "" : last);
    }

    private static void publish(String toast) {
        snapshot="{\"user\":"+JSONObject.quote(user)+",\"status\":"+JSONObject.quote(status)+
                ",\"last\":"+JSONObject.quote(last)+",\"remembered\":"+remembered+
                ",\"signedIn\":"+signedIn+",\"unlocked\":"+unlocked+",\"total\":"+total+"}";
        final MainActivity activity=host.get();
        if (activity!=null) activity.runOnUiThread(new Runnable() {
            @Override public void run() { activity.achievementsChanged(toast); }
        });
    }

    static void play(String path,boolean hasCodes) {
        patched=hasCodes;
        game=path;
        last="";
        total=unlocked=0;
        identify();
    }

    private static void identify() {
        if (!signedIn || game==null) return;
        status=patched ? "patched" : "identifying";
        publish("");
        if (!patched) startGame(game.getBytes(UTF_8));
    }

    static void frame() {
        if (signedIn && !patched) tick(false);
    }

    static void stop() {
        game=null;
        if (signedIn) {
            endGame();
            status="ready";
            publish("");
        }
    }
}
