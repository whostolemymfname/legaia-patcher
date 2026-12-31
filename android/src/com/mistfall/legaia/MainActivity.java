package com.mistfall.legaia;

import android.app.Activity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;
import org.json.JSONException;
import org.json.JSONObject;
import java.util.function.BiConsumer;
import java.util.function.IntConsumer;
import java.util.function.Consumer;
import android.content.BroadcastReceiver;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.Uri;
import android.os.Bundle;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Toast;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

/** Local game and companion. Only the bundled editor gets access to the Android bridge. */
public final class MainActivity extends Activity {
    private static final int OPEN = 10, SAVE = 11, HD_REPORT = 12, BATTLE_REPORT = 13;
    private static final int PLAYER = 100;
    private PlayerFiles files;
    private PlayerScreen screen;
    private PlayUpdate updater;
    private boolean importing, reporting;
    private String pendingReport, pendingMatches;
    private BattleLog.Snapshot pendingBattle;
    private static final Executor CARD_WORKER = Executors.newSingleThreadExecutor();
    private WebView editor;
    private ValueCallback<Uri[]> selection;
    private String pending;
    private final BatteryStatus battery=new BatteryStatus();
    private boolean batteryListening, editorReady;
    private final BroadcastReceiver batteryReceiver=new BroadcastReceiver() {
        @Override public void onReceive(Context context,Intent intent) {
            if (batteryListening && Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction())
                    && battery.update(intent)) sendBattery();
        }
    };

    private void sendBattery() {
        if (editorReady && editor!=null) editor.evaluateJavascript(battery.script(),null);
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        editor = new WebView(this);
        // WebView fills the window. Only the selected HTML control should light up.
        editor.setDefaultFocusHighlightEnabled(false);
        editor.setOverScrollMode(View.OVER_SCROLL_NEVER);
        editor.setBackgroundColor(0xff09131d);
        files=new PlayerFiles(this);
        AutoSession.prepare(files.automatic);
        screen=new PlayerScreen(this,editor,files);
        updater=new PlayUpdate(this,editor,new PlayUpdate.Gate() {
            @Override public boolean allowed() { return !importing && !reporting && !screen.running(); }
        });
        Retro.attach(this);
        WebSettings settings = editor.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setBlockNetworkLoads(true);
        editor.setWebViewClient(new WebViewClient() {
            @Override public void onPageFinished(WebView view,String url) {
                // The sticky battery broadcast can arrive before the page installs its callback.
                editorReady=true;
                sendBattery();
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                // Never navigate the privileged page, even when an opener requests a new window.
                return true;
            }
        });
        editor.setWebChromeClient(new WebChromeClient() {
            @Override public boolean onShowFileChooser(WebView view, ValueCallback<Uri[]> callback,
                                                       FileChooserParams params) {
                if (selection != null) {
                    callback.onReceiveValue(null);
                    return true;
                }
                selection = callback;
                try {
                    // Some providers classify .cht as binary and others as text.
                    startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT)
                            .addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"), OPEN);
                } catch (RuntimeException ex) {
                    selection = null;
                    callback.onReceiveValue(null);
                    notice("Android couldn't open the file picker.");
                }
                return true;
            }
        });
        editor.addJavascriptInterface(new Documents(), "MistfallAndroid");
        try (InputStream in = getAssets().open("Mistfall.html")) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            while ((count = in.read(buffer)) != -1) bytes.write(buffer, 0, count);
            editor.loadDataWithBaseURL("https://appassets.androidplatform.net/",
                    bytes.toString("UTF-8"), "text/html", "UTF-8", null);
        } catch (IOException ex) {
            notice("Could not load Mistfall. Reinstall the APK.");
            finish();
        }
    }

    private void notice(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    void achievementsChanged(String title) {
        if (editor==null || isDestroyed()) return;
        if (!title.isEmpty()) notice("Achievement unlocked · "+title);
        editor.evaluateJavascript("window.mistfallAchievements?.()",null);
    }

    // Keep each WebView script small. Submit one preview's parts in order in a single UI task,
    // then discard the temporary list before calling the same handler as the smaller previews.
    static String[] previewScripts(int ticket,String id,String png,boolean rim) {
        final int part=192*1024;
        String callback="window.mistfallPreview("+ticket+",'"+id+"',";
        if (!rim || png.length()<=part) return new String[]{callback+"'"+png+"')"};
        String[] scripts=new String[(png.length()+part-1)/part];
        for (int i=0;i<scripts.length;i++) {
            String data="'"+png.substring(i*part,Math.min(png.length(),(i+1)*part))+"'";
            if (i==0) scripts[i]="void(window.__mistfallParts=["+data+"])";
            else if (i+1<scripts.length) scripts[i]="void window.__mistfallParts.push("+data+")";
            else scripts[i]="(function(parts){delete window.__mistfallParts;parts.push("+data+");"+
                    callback+"parts.join(''))})(window.__mistfallParts)";
        }
        return scripts;
    }

    public final class Documents {
        @JavascriptInterface public String updateInfo() { return updater.info(); }
        @JavascriptInterface public void updateAction(final String action) {
            runOnUiThread(new Runnable() {
                @Override public void run() { updater.action(action); }
            });
        }
        @JavascriptInterface public String achievementInfo() { return Retro.info(); }
        @JavascriptInterface public void achievementAccount(final String action) {
            runOnUiThread(new Runnable() { @Override public void run() {
                if (editor!=null && !screen.running()) Retro.account(MainActivity.this,action);
            }});
        }
        @JavascriptInterface public void videoOptions(final int texture, final int output,
                                                      final boolean fastBoot, final boolean nativeGpu,
                                                      final int scale, final int pgxp, final boolean movies,
                                                      final boolean adaptive, final boolean hd, final boolean preview,
                                                      final boolean automatic) {
            if (output<0 || output>4 || texture<0 || texture>3 || scale<1 || scale>6 || pgxp<0 || pgxp>3) return;
            runOnUiThread(new Runnable() { @Override public void run() {
                if (editor!=null) screen.videoOptions(new VisualOptions(texture,output,fastBoot,
                        nativeGpu,scale,pgxp,movies,adaptive,hd,preview,automatic));
            }});
        }
        @JavascriptInterface public String playerInfo() {
            return "{\"ready\":"+files.ready()+",\"name\":"+JSONObject.quote(files.gameName())+
                    ",\"bios\":"+files.hasBios()+",\"card\":"+files.hasCard()+
                    ",\"textures\":"+files.textureCount()+"}";
        }
        @JavascriptInterface public String automaticInfo() {
            return AutoSession.inventory(files.automatic);
        }
        @JavascriptInterface public void clearAutomatic() {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (editor==null) return;
                    if (importing || reporting || screen.running() || updater.installing()) {
                        editor.evaluateJavascript("window.mistfallCleared(false)",null);
                        return;
                    }
                    importing=true;
                    AutoSession.DISK.execute(new Runnable() {
                        @Override public void run() {
                            boolean ok=true;
                            try { files.automatic.clear(); }
                            catch (IOException | RuntimeException ex) { ok=false; }
                            final boolean cleared=ok;
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    importing=false;
                                    if (editor!=null) editor.evaluateJavascript("window.mistfallCleared("+cleared+")",null);
                                }
                            });
                        }
                    });
                }
            });
        }
        @JavascriptInterface public String galleryInfo() { return files.gallery.info(); }
        @JavascriptInterface public int rimElmCount() { return files.gallery.rimElmCount(); }

        // Compress previews on the file worker, never on the emulator or UI thread.
        @JavascriptInterface public void previewPage(final String id,final boolean enhanced,final int ticket) {
            queuePreview(id,enhanced,false,ticket);
        }
        private volatile int latestRimTicket;
        @JavascriptInterface public void previewRimElm(final String id,final int ticket) {
            latestRimTicket=ticket;
            queuePreview(id,false,true,ticket);
        }
        private void queuePreview(final String id,final boolean enhanced,final boolean rim,final int ticket) {
            if (id==null || !id.matches("[0-9a-f]{32}")) return;
            CARD_WORKER.execute(new Runnable() {
                @Override public void run() {
                    if (rim && ticket!=latestRimTicket) return;
                    String[] scripts;
                    try {
                        String png=rim?files.gallery.previewRimElm(id):files.gallery.preview(id,enhanced);
                        scripts=previewScripts(ticket,id,png,rim);
                    } catch (IOException | RuntimeException | OutOfMemoryError e) { scripts=previewScripts(ticket,id,"",rim); }
                    final String[] result=scripts;
                    runOnUiThread(new Runnable() {
                        @Override public void run() {
                            if (editor==null || (rim && ticket!=latestRimTicket)) return;
                            for (String script:result) editor.evaluateJavascript(script,null);
                        }
                    });
                }
            });
        }
        @JavascriptInterface public void buildPilot(final String ids) {
            buildPack(ids,null);
        }
        @JavascriptInterface public void buildRimElm(final int mask) {
            buildPack(null,mask);
        }
        private void buildPack(final String ids,final Integer mask) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (editor==null || importing || reporting || screen.running()) return;
                    if (updater.installing()) { transferDone("Finish the Android update first."); return; }
                    importing=true;
                    CARD_WORKER.execute(new Runnable() {
                        @Override public void run() {
                            String error=null,success="2× pilot installed. Return to Rim Elm on a GPU preset.";
                            try {
                                if (mask==null) files.gallery.install(ids);
                                else {
                                    int count=files.gallery.installRimElm(mask,new IntConsumer() {
                                        @Override public void accept(int percent) { transferProgress(percent); }
                                    });
                                    success="Rim Elm 4× installed · "+count+(count==1?" page.":" pages.")+
                                            " Return to Rim Elm on a GPU preset.";
                                }
                            } catch (IOException e) {
                                error=e.getMessage();
                                if (error==null || error.isEmpty()) error="Could not build the pack.";
                            } catch (RuntimeException | OutOfMemoryError e) { error="Could not build the pack. Try fewer pages."; }
                            final boolean ok=error==null;
                            final String result=ok?success:error;
                            runOnUiThread(new Runnable() {
                                @Override public void run() {
                                    transferDone(result,ok);
                                }
                            });
                        }
                    });
                }
            });
        }
        @JavascriptInterface public void battleView(final int sampleId,String json) {
            if (sampleId<1 || json==null || json.length()>4096) return;
            try {
                // Parse on the WebView bridge thread. Never concatenate JS text into the ZIP.
                screen.battleView(sampleId,new JSONObject(json).toString());
            } catch (JSONException | RuntimeException ignored) {}
        }
        @JavascriptInterface public void battleAction(final String command) {
            if (command==null || !command.matches("start|photos|mark|stop|clear|export")) return;
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (editor==null) return;
                    if (reporting || importing || pending!=null || updater.installing()) {
                        battleResult("busy");
                        return;
                    }
                    if (!"export".equals(command)) {
                        screen.battleAction(command);
                        return;
                    }
                    reporting=true;
                    screen.exportBattle(new Consumer<BattleLog.Snapshot>() {
                        @Override public void accept(final BattleLog.Snapshot snapshot) {
                            runOnUiThread(new Runnable() {
                                @Override public void run() { chooseBattle(snapshot); }
                            });
                        }
                    });
                }
            });
        }

        @JavascriptInterface public void exportHdReport(final String metadata) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (editor==null || reporting) return;
                    if (metadata==null || metadata.length()>16384 || importing || pending!=null || updater.installing()) {
                        reportDone("failed",0);
                        return;
                    }
                    reporting=true;
                    screen.hdReport(new BiConsumer<String,String>() {
                        @Override public void accept(final String session,final String matches) {
                            runOnUiThread(new Runnable() {
                                @Override public void run() { chooseReport(metadata,session,matches); }
                            });
                        }
                    });
                }
            });
        }
        @JavascriptInterface public boolean scanReady() { return files.hasScan(); }
        @JavascriptInterface public boolean activityReady() { return files.hasActivity(); }
        @JavascriptInterface public void exportScan() { exportReport(false); }
        @JavascriptInterface public void exportActivity() { exportReport(true); }
        private void exportReport(boolean activity) {
            try { save(activity?"Mistfall-activity.csv":"Mistfall-textures.csv",files.readScan(activity)); }
            catch (IOException ex) {
                runOnUiThread(new Runnable() {
                    @Override public void run() { saved("failed"); }
                });
            }
        }
        @JavascriptInterface public void launchGame(final int scale,final String codes,
                                                   final boolean two,final boolean touch,final boolean scanAtBoot,final boolean capture) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (editor==null || importing || reporting || screen.running()) return;
                    if (updater.installing()) { transferDone("Finish the Android update first."); return; }
                    screen.begin(scale,codes,two,touch,scanAtBoot,capture);
                }
            });
        }
        @JavascriptInterface public void playerOptions(final boolean floating, final int boost,
                                                      final boolean shortcut, final int aspect) {
            runOnUiThread(new Runnable() {
                @Override public void run() { if (editor!=null) screen.options(floating,boost,shortcut,aspect); }
            });
        }
        @JavascriptInterface public void portraitMotion(final boolean enabled) {
            runOnUiThread(new Runnable() {
                @Override public void run() { if (editor!=null) screen.portraitMotion(enabled); }
            });
        }
        @JavascriptInterface public void companionDim(final boolean enabled) {
            runOnUiThread(new Runnable() {
                @Override public void run() { if (editor!=null) screen.companionDim(enabled); }
            });
        }
        @JavascriptInterface public void controllerMap(final String csv) {
            if (csv==null || csv.length()>47) return;
            runOnUiThread(new Runnable() {
                @Override public void run() { if (editor!=null) screen.controllerMap(csv); }
            });
        }
        @JavascriptInterface public void playerControl(final String action) {
            runOnUiThread(new Runnable() {
                @Override public void run() { if (editor!=null && !(reporting && "capture".equals(action))) screen.control(action); }
            });
        }
        @JavascriptInterface public void fileForGame(final int kind) {
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (kind<1 || kind>PlayerFiles.PACK || editor==null || importing || reporting || screen.running()) return;
                    if (updater.installing()) { transferDone("Finish the Android update first."); return; }
                    importing=true;
                    Intent request = new Intent(kind==PlayerFiles.EXPORT ?
                            Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT);
                    request.addCategory(Intent.CATEGORY_OPENABLE);
                    if (kind==PlayerFiles.EXPORT)
                        request.setType("application/octet-stream").putExtra(Intent.EXTRA_TITLE,"Mistfall-Legaia.mcd");
                    else request.setType("*/*").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                    try { startActivityForResult(request,PLAYER+kind); }
                    catch (RuntimeException ex) { transferDone("Android could not open the picker."); }
                }
            });
        }

        @JavascriptInterface public void openLink(String link) {
            if (link == null || link.length() > 1024) return;
            final Uri url = Uri.parse(link);
            if (!"https".equals(url.getScheme()) || !("github.com".equals(url.getAuthority())
                    || "www.reddit.com".equals(url.getAuthority())
                    || "https://retroachievements.org/game/11299".equals(link))) return;
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (editor == null) return;
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, url));
                    } catch (RuntimeException ex) {
                        notice("Open this link in a browser on your device.");
                    }
                }
            });
        }

        @JavascriptInterface public void save(final String name, final String text) {
            boolean options = name != null && name.matches("[A-Za-z0-9][A-Za-z0-9 _.,()\\[\\]!-]{0,119}\\.opt");
            if (name == null || (!options && !"Mistfall-textures.csv".equals(name) && !"Mistfall-activity.csv".equals(name) && !name.matches("Mistfall-[A-Za-z0-9.-]{1,96}\\.(cht|txt|json)"))
                    || text == null || text.length() > 10000000) return;
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (editor == null || pending != null) return;
                    pending = text;
                    String mime = name.endsWith(".json") ? "application/json"
                            : name.endsWith(".csv") ? "text/csv"
                            : name.endsWith(".txt") ? "text/plain" : "application/octet-stream";
                    try {
                        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                                .addCategory(Intent.CATEGORY_OPENABLE).setType(mime)
                                .putExtra(Intent.EXTRA_TITLE, name), SAVE);
                    } catch (RuntimeException ex) {
                        saved("failed");
                    }
                }
            });
        }

        @JavascriptInterface public void copy(final String text) {
            if (text == null || text.length() > 200000) return;
            runOnUiThread(new Runnable() {
                @Override public void run() {
                    if (editor == null) return;
                    try {
                        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                        clipboard.setPrimaryClip(ClipData.newPlainText("Mistfall", text));
                        savedCopy(true);
                    } catch (RuntimeException ex) {
                        savedCopy(false);
                    }
                }
            });
        }
    }

    private void battleResult(String result) {
        if (editor!=null) editor.evaluateJavascript("window.mistfallBattleSaved('"+result+"')",null);
    }

    private void battleDone(String result) {
        pendingBattle=null;
        reporting=false;
        battleResult(result);
    }

    private void chooseBattle(BattleLog.Snapshot snapshot) {
        if (editor==null) return;
        if (snapshot==null || snapshot.size()==0) {
            battleDone(snapshot==null?"failed":"empty");
            return;
        }
        pendingBattle=snapshot;
        try {
            startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip")
                    .putExtra(Intent.EXTRA_TITLE,"Mistfall-battle-report.zip"),BATTLE_REPORT);
        } catch (RuntimeException error) { battleDone("failed"); }
    }

    private static final BattleLog.PortraitReader PORTRAIT_READER=new BattleLog.PortraitReader() {
        private BattleLog.Shift pair(JSONObject group) throws JSONException {
            JSONObject a=group.getJSONObject("before"),b=group.getJSONObject("after");
            return new BattleLog.Shift(a.getInt("mean"),b.getInt("mean"),a.getInt("peak"),
                    b.getInt("peak"),a.getInt("join"),b.getInt("join"));
        }

        // Reject invalid optional counters without losing the rest of the summary.
        private int count(JSONObject group,String key) {
            Object value=group.opt(key);
            if (!(value instanceof Integer || value instanceof Long)) return -1;
            long count=((Number)value).longValue();
            return count>=0 && count<=Integer.MAX_VALUE?(int)count:-1;
        }

        @Override public BattleLog.PortraitStats shifts(String view) {
            try {
                JSONObject capture=new JSONObject(view).getJSONObject("capture");
                JSONObject lock=capture.optJSONObject("lock");
                String state=lock==null?null:lock.getString("state");
                boolean locked="locked".equals(state);
                if (state!=null && !locked && !"pending".equals(state) && !"failed".equals(state)) return null;
                int steps=capture.getInt("loopSteps"),pgxp=capture.getInt("pgxpSteps");
                int subpixel=capture.getInt("subpixelSteps");
                if (subpixel<0 || subpixel>pgxp || pgxp>steps || steps>90 ||
                        (locked && (steps<30 || lock.getInt("steps")!=steps))) return null;
                BattleLog.PortraitStats stats=new BattleLog.PortraitStats(state,steps,pgxp,subpixel,
                        locked?pair(lock):null,locked?pair(lock.getJSONObject("edges")):null);
                JSONObject source=capture.optJSONObject("source");
                if (source!=null) {
                    stats.source(count(source,"frames"),count(source,"pgxp"),count(source,"subpixel"));
                    stats.misses(count(source,"missing"),count(source,"partial"));
                }
                JSONObject selection=capture.optJSONObject("selection");
                if (selection!=null) stats.selection(selection.getString("result"),selection.getInt("candidates"),
                        selection.getInt("bytes"),selection.getInt("jump"),selection.getInt("scale"),selection.getInt("still"));
                JSONObject live=capture.optJSONObject("live");
                if (live!=null) {
                    stats.live(count(live,"received"),count(live,"drawn"),count(live,"dropped"));
                    JSONObject t=live.optJSONObject("timing");
                    if (t!=null) {
                        stats.timing(count(t,"intervals"),count(t,"ms"),count(t,"maxGapMs"),
                                count(t,"over50"),count(t,"over100"),count(t,"late"),count(t,"overflow"),
                                count(t,"decode"),count(t,"cleared"),count(t,"timeouts"));
                        stats.starved(count(t,"starved"));
                    }
                    JSONObject m=live.optJSONObject("motion");
                    if (m!=null) stats.motion(count(m,"pairs"),count(m,"mean"),count(m,"peak"),
                            count(m,"last"),count(m,"over6"));
                    JSONObject g=live.optJSONObject("guard");
                    if (g!=null) stats.guard(count(g,"suspects"),count(g,"held"),count(g,"unconfirmed"),
                            count(g,"scaleJumps"),count(g,"reframes"),count(g,"peakScale"),count(g,"peakFrame"));
                }
                return stats;
            } catch (JSONException | RuntimeException ignored) { return null; }
        }
    };

    private void saveBattle(final Uri url) {
        final BattleLog.Snapshot frozen=pendingBattle;
        pendingBattle=null;
        battleResult("writing");
        CARD_WORKER.execute(new Runnable() {
            @Override public void run() {
                String state="saved";
                try (OutputStream stream=getContentResolver().openOutputStream(url,"wt")) {
                    if (stream==null) throw new IOException("No stream");
                    String version=getPackageManager().getPackageInfo(getPackageName(),0).versionName;
                    frozen.write(stream,version,PORTRAIT_READER);
                } catch (android.content.pm.PackageManager.NameNotFoundException | IOException |
                         RuntimeException | OutOfMemoryError error) { state="failed"; }
                final String result=state;
                runOnUiThread(new Runnable() {
                    @Override public void run() { battleDone(result); }
                });
            }
        });
    }

    // Take the snapshot before the picker can pause the game or disconnect its surface.
    // A home export has no session, so old counters cannot be attributed to a new pack.
    private void chooseReport(String metadata,String session,String matches) {
        if (editor==null) return;
        if (session==null || matches==null) { reportDone("failed",0); return; }
        try {
            JSONObject report=new JSONObject(metadata);
            report.put("session","null".equals(session)?JSONObject.NULL:new JSONObject(session));
            pendingReport=report.toString(2);
            pendingMatches=matches;
            startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE).setType("application/zip")
                    .putExtra(Intent.EXTRA_TITLE,"Mistfall-HD-report.zip"),HD_REPORT);
        } catch (JSONException | RuntimeException error) { reportDone("failed",0); }
    }

    private void reportDone(String state,int pairs) {
        pendingReport=pendingMatches=null;
        reporting=false;
        if (editor!=null) editor.evaluateJavascript("window.mistfallReportSaved('"+state+"',"+pairs+")",null);
    }

    private void saveReport(final Uri url) {
        if (editor!=null) editor.evaluateJavascript("window.mistfallWritingReport()",null);
        final String report=pendingReport, matches=pendingMatches;
        pendingReport=pendingMatches=null;
        CARD_WORKER.execute(new Runnable() {
            @Override public void run() {
                int pairs;
                try (OutputStream stream=getContentResolver().openOutputStream(url,"wt")) {
                    if (stream==null) throw new IOException("No output stream");
                    pairs=files.gallery.writeReport(stream,report,matches);
                } catch (IOException | RuntimeException | OutOfMemoryError ex) { pairs=-1; }
                final int result=pairs;
                runOnUiThread(new Runnable() {
                    @Override public void run() { reportDone(result<0?"failed":"saved",Math.max(0,result)); }
                });
            }
        });
    }

    private void savedCopy(boolean ok) {
        editor.evaluateJavascript("window.mistfallCopied(" + ok + ")", null);
    }

    private void saved(String result) {
        pending = null;
        if (editor != null) editor.evaluateJavascript("window.mistfallSaved('" + result + "')", null);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        final Uri url = result == RESULT_OK && data != null ? data.getData() : null;
        boolean valid = url != null && "content".equals(url.getScheme());
        if (request==BATTLE_REPORT) {
            if (pendingBattle==null) notice("Battle export interrupted. Please try again.");
            else if (valid) saveBattle(url);
            else battleDone(result==RESULT_OK?"failed":"cancelled");
            return;
        }
        if (request==HD_REPORT) {
            if (pendingReport==null || pendingMatches==null) {
                notice("Report interrupted. Please export again.");
            } else if (valid) saveReport(url);
            else reportDone(result==RESULT_OK?"failed":"cancelled",0);
            return;
        }
        if (request>PLAYER && request<=PLAYER+PlayerFiles.PACK) {
            if (!valid) { transferDone(""); return; }
            importing=true;
            final int kind=request-PLAYER;
            CARD_WORKER.execute(new Runnable() {
                @Override public void run() {
                    String status;
                    boolean installed=false;
                    try {
                        status=files.transfer(kind,url,new PlayerFiles.Progress() {
                            @Override public void update(int percent) { transferProgress(percent); }
                        });
                        installed=kind==PlayerFiles.PACK;
                    } catch (IOException ex) { status=ex.getMessage(); }
                    catch (RuntimeException ex) { status="Cannot open this document. Choose a local file."; }
                    final String done=status==null?"Transfer interrupted. Please try again.":status;
                    final boolean newPack=installed;
                    runOnUiThread(new Runnable() { @Override public void run() { transferDone(done,newPack); } });
                }
            });
            return;
        }
        if (request == OPEN && selection != null) {
            ValueCallback<Uri[]> callback = selection;
            selection = null;
            callback.onReceiveValue(valid ? new Uri[]{url} : null);
        } else if (request == SAVE) {
            if (pending == null) {
                notice("Save interrupted. Please export again.");
                return;
            }
            if (!valid) {
                saved(result == RESULT_OK ? "failed" : "cancelled");
                return;
            }
            final String text = pending;
            new Thread(new Runnable() {
                @Override public void run() {
                    try (OutputStream stream = getContentResolver().openOutputStream(url, "wt")) {
                        if (stream == null) throw new IOException("No output stream");
                        stream.write(text.getBytes(StandardCharsets.UTF_8));
                    } catch (IOException | RuntimeException ex) {
                        runOnUiThread(new Runnable() {
                            @Override public void run() { saved("failed"); }
                        });
                        return;
                    }
                    runOnUiThread(new Runnable() {
                        @Override public void run() { saved("saved"); }
                    });
                }
            }, "Mistfall export").start();
        }
    }

    private void transferProgress(final int percent) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                if (editor!=null) editor.evaluateJavascript("window.mistfallProgress("+percent+")",null);
            }
        });
    }

    void transferDone(String message) { transferDone(message,false); }
    private void transferDone(String message,boolean newPack) {
        importing=false;
        if (editor!=null) editor.evaluateJavascript("window.mistfallHome("+JSONObject.quote(message)+","+newPack+")",null);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent event) {
        return (screen!=null && screen.key(event)) || super.dispatchKeyEvent(event);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
        return (screen!=null && screen.motion(event)) || super.dispatchGenericMotionEvent(event);
    }
    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && screen!=null && screen.running()) PlayerScreen.immersive(getWindow(),true);
        if (!hasFocus && screen!=null) screen.clearInput();
    }
    @Override protected void onStart() {
        super.onStart();
        screen.foreground(true);
        Intent current=null;
        try {
            // This filter receives only a protected system broadcast.
            current=registerReceiver(batteryReceiver,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            batteryListening=true;
        } catch (SecurityException ignored) { /* Hide the reading if the device restricts it. */ }
        if (battery.update(current)) sendBattery();
    }
    @Override protected void onResume() {
        super.onResume();
        updater.resume();
    }
    @Override protected void onStop() {
        if (batteryListening) {
            batteryListening=false;
            unregisterReceiver(batteryReceiver);
        }
        screen.foreground(false);
        super.onStop();
    }
    @Override public void onBackPressed() {
        if (screen.running()) {
            editor.evaluateJavascript("Boolean(window.mistfallDialog && window.mistfallDialog())",
                    new ValueCallback<String>() {
                        @Override public void onReceiveValue(String result) {
                            if (editor!=null && !"true".equals(result)) screen.toggle();
                        }
                    });
            return;
        }
        if (reporting) { notice("Finishing the report…"); return; }
        if (importing) { notice("Please let the import finish."); return; }

        editor.evaluateJavascript("Boolean(window.mistfallBack && window.mistfallBack())",
                new ValueCallback<String>() {
                    @Override public void onReceiveValue(String consumed) {
                        if (editor != null && !"true".equals(consumed)) finish();
                    }
                });
    }

    @Override protected void onDestroy() {
        updater.close();
        if (selection != null) selection.onReceiveValue(null);
        selection = null;
        pendingBattle=null;
        screen.destroy();
        editor.removeJavascriptInterface("MistfallAndroid");
        editor.destroy();
        editor = null;
        super.onDestroy();
    }
}
