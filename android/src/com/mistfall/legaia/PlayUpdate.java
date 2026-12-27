package com.mistfall.legaia;

import android.app.Activity;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.pm.PackageManager;
import android.content.pm.Signature;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.webkit.WebView;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.lang.ref.WeakReference;
import java.net.URL;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import javax.net.ssl.HttpsURLConnection;

/** Manual updates only. The page can request actions but cannot provide a URL, package or file. */
public final class PlayUpdate {
    interface Gate { boolean allowed(); }

    private static final String BASE="https://raw.githubusercontent.com/whostolemymfname/legaia-patcher/thor-native/";
    private static final String INSTALL_ID="com.mistfall.legaia.play.UPDATE_SESSION";
    private static final Executor IO=Executors.newSingleThreadExecutor();
    private static WeakReference<PlayUpdate> active=new WeakReference<>(null);
    private final Activity app;
    private final WebView editor;
    private final Gate gate;
    private final File apk;
    private final PackageManager pm;
    private volatile String snapshot;
    private volatile boolean closed;
    private String state;
    private PlayUpdateFile release;
    private boolean requesting;
    private int session=-1;

    PlayUpdate(Activity activity,WebView editor,Gate gate) {
        app=activity;
        this.editor=editor;
        this.gate=gate;
        pm=app.getPackageManager();
        apk=new File(app.getCacheDir(),"Mistfall-update.apk");
        active=new WeakReference<>(this);
        publish("idle",0,"Check GitHub for a newer version of Mistfall Play.");
    }

    String info() { return snapshot; }
    boolean installing() { return "installing".equals(state); }

    private void publish(String next,int percent,String message) {
        if (closed) return;
        state=next;
        snapshot="{\"state\":"+JSONObject.quote(next)+",\"version\":"+
                JSONObject.quote(release==null?"":release.version)+",\"percent\":"+percent+
                ",\"message\":"+JSONObject.quote(message)+"}";
        if (!"idle".equals(next)) editor.evaluateJavascript("window.mistfallUpdate?.()",null);
    }

    void action(String action) {
        if (closed || !gate.allowed() || installing() || "checking".equals(state) || "downloading".equals(state))
            return;
        if ("check".equals(action)) {
            release=null;
            publish("checking",0,"Checking GitHub for updates…");
            run("checking");
        } else if ("download".equals(action) && "available".equals(state)) {
            publish("downloading",0,"Downloading the update…");
            run("downloading");
        } else if ("install".equals(action) && ("ready".equals(state) || "permission".equals(state))) {
            try {
                if (!pm.canRequestPackageInstalls()) {
                    app.startActivity(new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                            Uri.fromParts("package",app.getPackageName(),null)));
                    requesting=true;
                    publish("permission",100,"Allow installs from Mistfall Play in Android settings, then return.");
                } else {
                    publish("installing",100,"Preparing the Android update…");
                    run("installing");
                }
            } catch (RuntimeException e) {
                publish("error",0,"Android blocked installation. Try the browser download.");
            }
        }
    }

    void resume() {
        if (!requesting || closed) return;
        requesting=false;
        try {
            if (gate.allowed() && pm.canRequestPackageInstalls()) action("install");
            else publish("ready",100,"Install permission is off. Try Install again or use the browser.");
        } catch (RuntimeException e) {
            publish("error",0,"Could not check install permission. Try the browser download.");
        }
    }

    void close() {
        closed=true;
        if (active.get()==this) active.clear();
    }

    private void run(final String step) {
        final PlayUpdateFile target=release;
        IO.execute(new Runnable() {
            @Override public void run() {
                if (closed) return;
                try {
                    if ("checking".equals(step)) check();
                    else if ("downloading".equals(step)) download(target);
                    else stage(target);
                } catch (Exception failure) {
                    if (!"checking".equals(step)) apk.delete();
                    app.runOnUiThread(new Runnable() {
                        @Override public void run() {
                            publish("error",0,"checking".equals(step)
                                    ?"Couldn't check GitHub. Check your connection or try the browser."
                                    :"downloading".equals(step)
                                    ?"Download or verification failed. Check again or try the browser."
                                    :"Android couldn't prepare this update. Check free space or try the browser.");
                        }
                    });
                }
            }
        });
    }

    private String fetch(String path,OutputStream out,int limit,PlayUpdateFile.Progress progress) throws IOException {
        HttpsURLConnection connection=(HttpsURLConnection)new URL(BASE+path).openConnection();
        try {
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(15000);
            connection.setInstanceFollowRedirects(false);
            connection.setUseCaches(false);
            connection.setRequestProperty("Accept-Encoding","identity");
            connection.setRequestProperty("User-Agent","Mistfall-Play-Android");
            if (connection.getResponseCode()!=200) throw new IOException("Update unavailable");
            try (InputStream in=connection.getInputStream()) {
                return PlayUpdateFile.copy(in,out,connection.getContentLengthLong(),limit,progress);
            }
        } finally { connection.disconnect(); }
    }

    private long code(PackageInfo info) {
        return Build.VERSION.SDK_INT>=28?info.getLongVersionCode():info.versionCode;
    }

    private long installed() throws PackageManager.NameNotFoundException {
        return code(pm.getPackageInfo(app.getPackageName(),0));
    }

    private void check() throws Exception {
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();
        fetch("version.json?check="+System.currentTimeMillis(),bytes,8192,null);
        JSONObject meta=new JSONObject(bytes.toString("UTF-8"));
        final PlayUpdateFile found=new PlayUpdateFile(meta.getString("version"),
                meta.getInt("versionCode"),meta.getString("sha256"));
        final boolean newer=found.code>installed();
        boolean cached=false;
        if (newer && apk.isFile()) {
            try {
                try (InputStream in=new FileInputStream(apk)) {
                    if (!found.sha.equals(PlayUpdateFile.copy(in,null,apk.length(),PlayUpdateFile.MAX_APK,null)))
                        throw new IOException("Cached update changed");
                }
                verify(found);
                cached=true;
            } catch (Exception e) { apk.delete(); }
        } else apk.delete();
        final boolean ready=cached;
        app.runOnUiThread(new Runnable() {
            @Override public void run() {
                release=found;
                if (!newer) publish("current",0,"Mistfall Play is up to date.");
                else if (ready) publish("ready",100,"Verified v"+found.version+". Ready to install.");
                else publish("available",0,"Mistfall Play v"+found.version+" is available.");
            }
        });
    }

    private void download(final PlayUpdateFile target) throws Exception {
        try (OutputStream file=new FileOutputStream(apk)) {
            String sha=fetch("dist/Mistfall.apk?sha256="+target.sha,file,PlayUpdateFile.MAX_APK,
                    new PlayUpdateFile.Progress() {
                        @Override public void report(final int percent) {
                            app.runOnUiThread(new Runnable() {
                                @Override public void run() { publish("downloading",percent,"Downloading the update…"); }
                            });
                        }
                    });
            if (!target.sha.equals(sha)) throw new IOException("Incorrect download");
        }
        verify(target);
        app.runOnUiThread(new Runnable() {
            @Override public void run() {
                publish("ready",100,"Verified v"+target.version+". Ready to install.");
            }
        });
    }

    // Pin the production signer independently of the release manifest. Android checks
    // the update against the installed app again before accepting the session.
    private void verify(PlayUpdateFile target) throws Exception {
        int flags=Build.VERSION.SDK_INT>=28?PackageManager.GET_SIGNING_CERTIFICATES:PackageManager.GET_SIGNATURES;
        PackageInfo info=pm.getPackageArchiveInfo(apk.getPath(),flags);
        if (info==null) throw new IOException("Invalid APK");
        Signature[] signers=Build.VERSION.SDK_INT>=28?info.signingInfo.getApkContentsSigners():info.signatures;
        if (signers==null || signers.length!=1 || !target.accepts(installed(),info.packageName,
                info.versionName,code(info),PlayUpdateFile.hex(PlayUpdateFile.digest().digest(signers[0].toByteArray()))))
            throw new IOException("Unexpected package, version or signer");
    }

    private void stage(PlayUpdateFile target) throws Exception {
        verify(target);
        PackageInstaller installer=pm.getPackageInstaller();
        PackageInstaller.SessionParams params=new PackageInstaller.SessionParams(
                PackageInstaller.SessionParams.MODE_FULL_INSTALL);
        params.setAppPackageName(PlayUpdateFile.PACKAGE);
        params.setSize(apk.length());
        if (Build.VERSION.SDK_INT>=31)
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED);
        final int id=installer.createSession(params);
        try {
            try (PackageInstaller.Session install=installer.openSession(id);
                    InputStream in=new FileInputStream(apk);
                    OutputStream out=install.openWrite("base.apk",0,apk.length())) {
                if (!target.sha.equals(PlayUpdateFile.copy(in,out,apk.length(),PlayUpdateFile.MAX_APK,null)))
                    throw new IOException("Update changed");
                install.fsync(out);
            }
            app.runOnUiThread(new Runnable() { @Override public void run() { commit(id); } });
        } catch (Exception e) {
            abandon(id);
            throw e;
        }
    }

    private void abandon(int id) {
        try { pm.getPackageInstaller().abandonSession(id); }
        catch (RuntimeException ignored) {}
    }

    private void commit(int id) {
        if (closed || !gate.allowed() || !app.hasWindowFocus()) {
            abandon(id);
            publish("ready",100,"Return to Updates and tap Install when you're ready.");
            return;
        }
        session=id;
        try (PackageInstaller.Session install=pm.getPackageInstaller().openSession(id)) {
            // The system fills in status and the confirmation intent. Only our private,
            // explicitly addressed receiver gets this mutable PendingIntent.
            int flags=PendingIntent.FLAG_CANCEL_CURRENT;
            if (Build.VERSION.SDK_INT>=31) flags|=PendingIntent.FLAG_MUTABLE;
            Intent callback=new Intent(app,Result.class).putExtra(INSTALL_ID,id);
            PendingIntent result=PendingIntent.getBroadcast(app,id,callback,flags);
            install.commit(result.getIntentSender());
        } catch (IOException | RuntimeException e) {
            session=-1;
            abandon(id);
            publish("error",0,"Could not open the Android installer. Try the browser download.");
        }
    }

    public static final class Result extends BroadcastReceiver {
        @Override public void onReceive(Context context,Intent result) {
            PlayUpdate owner=active.get();
            int id=result.getIntExtra(INSTALL_ID,-1);
            if (id<0 || owner==null || id!=owner.session ||
                    result.getIntExtra(PackageInstaller.EXTRA_SESSION_ID,id)!=id) return;
            owner.status(result);
        }
    }

    private void status(Intent result) {
        int status=result.getIntExtra(PackageInstaller.EXTRA_STATUS,PackageInstaller.STATUS_FAILURE);
        if (status==PackageInstaller.STATUS_PENDING_USER_ACTION) {
            Intent prompt=result.getParcelableExtra(Intent.EXTRA_INTENT);
            if (gate.allowed() && app.hasWindowFocus() && prompt!=null) {
                try {
                    app.startActivity(prompt);
                    publish("installing",100,"Confirm the update in Android.");
                    return;
                } catch (RuntimeException ignored) {}
            }
            abandon(session);
            publish("ready",100,"Installer unavailable. Tap Install again or use the browser download.");
        } else if (status==PackageInstaller.STATUS_SUCCESS) {
            apk.delete();
            publish("current",100,"Update installed. Reopen Mistfall Play.");
        } else if (status==PackageInstaller.STATUS_FAILURE_ABORTED) {
            publish("ready",100,"Installation cancelled. The verified update is still available.");
        } else {
            publish("ready",100,"Android declined the update. Check free space or try the browser download.");
        }
        session=-1;
    }
}
