package com.mistfall.legaia;

import android.app.ActivityOptions;
import android.app.Presentation;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.hardware.display.DisplayManager;
import android.os.Build;
import android.view.Display;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.WebView;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.Toast;
import org.json.JSONObject;
import java.lang.ref.WeakReference;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.concurrent.TimeUnit;

/** The main display always owns the game. Only the companion changes windows. */
final class PlayerScreen implements SurfaceHolder.Callback, Swan.Listener, BattleRecorder.Host {
    static WeakReference<PlayerScreen> active = new WeakReference<>(null);
    private static final int FULL = View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
            | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
            | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION;
    private final MainActivity main;
    private final WebView editor;
    private final FrameLayout root, game;
    private final SurfaceView panel;
    private final Button menu;
    private final PlayerPad pad;
    private final PlayerFiles files;
    private final CompanionDim dimmer;
    private boolean autoDim;
    private boolean portraitMotion=true;
    private Swan core;
    private final BattleRecorder battle = new BattleRecorder(this);
    private volatile int session;
    private Presentation presentation;
    private CompanionActivity secondary;
    private int target = -1;
    private boolean foreground, menuUp, paused, dead, closing;
    private float startX, startY;

    PlayerScreen(MainActivity owner, WebView view, PlayerFiles storage) {
        main = owner;
        editor = view;
        files = storage;
        root = new FrameLayout(owner);
        dimmer=new CompanionDim() {
            @Override void schedule(long delayMs) { root.postDelayed(this,delayMs); }
            @Override void cancel() { root.removeCallbacks(this); }
            @Override void shade(boolean dim) {
                // Only darken the private companion host. Never touch Android brightness.
                if (editor.getParent() instanceof FrameLayout && editor.getParent()!=root)
                    ((FrameLayout)editor.getParent()).setForeground(dim ? new ColorDrawable(0xb0000000) : null);
            }
        };
        editor.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v,MotionEvent event) {
                int action=event.getActionMasked();
                if (action==MotionEvent.ACTION_DOWN) dimmer.touch(true);
                else if (action==MotionEvent.ACTION_UP || action==MotionEvent.ACTION_CANCEL) dimmer.touch(false);
                return false; // The first touch also operates the control.
            }
        });
        game = new FrameLayout(owner);
        game.setBackgroundColor(Color.BLACK);
        pad = new PlayerPad(owner);
        panel = new SurfaceView(owner);
        panel.getHolder().addCallback(this);
        panel.setOnTouchListener(new View.OnTouchListener() {
            @Override public boolean onTouch(View v,MotionEvent event) {
                if (event.getActionMasked()==MotionEvent.ACTION_DOWN) {
                    startX=event.getX();
                    startY=event.getY();
                } else if (event.getActionMasked()==MotionEvent.ACTION_UP) {
                    float dx=event.getX()-startX, dy=event.getY()-startY;
                    if (Math.abs(dx)>dp(60) && Math.abs(dx)>Math.abs(dy)*2) toggle();
                }
                return true;
            }
        });
        game.addView(panel);
        game.addView(pad.touchView());
        menu = new Button(owner);
        menu.setVisibility(View.GONE);
        menu.setText("Menu");
        menu.setAllCaps(false);
        menu.setTextSize(13);
        menu.setTextColor(0xfff6d996);
        menu.setBackgroundColor(0x89091520);
        menu.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) { toggle(); }
        });
        game.addView(menu,new FrameLayout.LayoutParams(dp(70),dp(44),Gravity.END|Gravity.TOP));
        game.setVisibility(View.GONE);
        root.addView(game);
        root.addView(editor);
        owner.setContentView(root);
    }

    private int dp(int size) {
        return Math.round(size*main.getResources().getDisplayMetrics().density);
    }
    boolean running() { return core != null; }
    void hdReport(BiConsumer<String,String> callback) {
        if (dead || (core!=null && closing)) callback.accept(null,null);
        else if (core==null) callback.accept("null","[]");
        else core.hdReport(callback);
    }
    @Override public void reportStatus(final String json) {
        main.runOnUiThread(new Runnable() {
            @Override public void run() { call("mistfallBattle("+json+")"); }
        });
    }

    @Override public void requestPicture(int id,long time) {
        final int activeSession=session;
        final BattlePictures picture=new BattlePictures(battle,id,time);
        main.runOnUiThread(new Runnable() {
            @Override public void run() {
                picture.request(!dead && !closing && foreground && running() && session==activeSession ? panel : null);
            }
        });
    }

    void battleView(final int id,final String json) {
        Swan.WORKER.execute(new Runnable() {
            @Override public void run() { battle.view(id,json); }
        });
    }

    void battleAction(final String command) {
        if (dead) return;
        final Swan current=core;
        final boolean quitting=closing && current!=null;
        Swan.WORKER.execute(new Runnable() {
            @Override public void run() {
                if ("clear".equals(command)) { battle.clear(); return; }
                if ("stop".equals(command)) { battle.stop(); return; }
                if (quitting) { battle.status("unavailable"); return; }
                if ("start".equals(command) || "photos".equals(command)) {
                    if (!battle.running()) {
                        battle.start("photos".equals(command));
                        if (current!=null) current.sampleBattle(false);
                    }
                } else if ("mark".equals(command) && current!=null) current.sampleBattle(true);
                else battle.status("unavailable");
            }
        });
    }

    // Freezing the recording also makes a cancelled save immediately retryable.
    // Give WebView acknowledgements and in-flight PixelCopy requests a bounded wait.
    void exportBattle(final Consumer<BattleLog.Snapshot> ready) {
        Swan.WORKER.execute(new Runnable() {
            @Override public void run() {
                battle.stop();
                Swan.WORKER.schedule(new Runnable() {
                    @Override public void run() {
                        if (battle.pending()) {
                            Swan.WORKER.schedule(this,80,TimeUnit.MILLISECONDS);
                            return;
                        }
                        BattleLog.Snapshot snapshot;
                        try { snapshot=battle.snapshot(); }
                        catch (RuntimeException | OutOfMemoryError failed) { snapshot=null; }
                        ready.accept(snapshot);
                    }
                },200,TimeUnit.MILLISECONDS);
            }
        });
    }

    private boolean dual() { return presentation != null || secondary != null; }
    private void call(String expression) {
        if (!dead) editor.evaluateJavascript("window."+expression,null);
    }
    private void move(FrameLayout host) {
        if (editor.getParent()==host) return;
        dimmer.active(false);
        if (editor.getParent()!=null) ((ViewGroup)editor.getParent()).removeView(editor);
        host.addView(editor,new FrameLayout.LayoutParams(-1,-1));
    }
    private void sync() {
        if (dead || core==null) return;
        boolean pause = paused || menuUp || !foreground || closing;
        if (pause) pad.clear();
        core.play(!pause,dual() || menuUp);
        dimmer.active(autoDim && dual() && !pause);
        pad.touchView().setVisibility(!pause && padOn ? View.VISIBLE : View.GONE);
        editor.setVisibility(dual() || menuUp ? View.VISIBLE : View.INVISIBLE);
        if (menuUp) editor.bringToFront();
        menu.setText(dual() ? (paused ? "Play" : "Pause") : "Menu");
        call("mistfallMode("+dual()+","+pause+","+padOn+")");
        if (foreground && !closing) immersive(main.getWindow(),true);
    }
    private boolean padOn, boosted;
    private int boost=200, aspect;
    private VisualOptions visuals=new VisualOptions(0,0,true,false,3,0,true,false,false,false,false);

    void videoOptions(VisualOptions value) { visuals=value; }

    void portraitMotion(boolean enabled) {
        portraitMotion=enabled;
        if (core!=null) core.portraitMotion(enabled);
    }

    void companionDim(boolean enabled) {
        autoDim=enabled;
        dimmer.active(autoDim && dual() && acceptingInput());
    }

    void controllerMap(String csv) { pad.controllerMap(csv); }

    void options(boolean floating, int rate, boolean shortcut, int nextAspect) {
        menu.setVisibility(floating ? View.VISIBLE : View.GONE);
        pad.shortcut(shortcut);
        if (nextAspect>=0 && nextAspect<=2) aspect=nextAspect;
        if (Playback.validBoost(rate)) boost=rate;
        if (boosted && running()) core.speed(boost);
    }

    private void fastForward(boolean on) {
        boosted=on;
        core.speed(on ? boost : 100);
        call("mistfallFast("+on+")");
    }
    // The two displays can gain focus independently. Lay out to the edges so
    // hiding a bar leaves no reserved strip. An edge swipe still reveals it.
    static void immersive(Window window, boolean playing) {
        if (Build.VERSION.SDK_INT < 30) {
            window.getDecorView().setSystemUiVisibility(playing ? FULL : View.SYSTEM_UI_FLAG_VISIBLE);
            return;
        }
        window.setDecorFitsSystemWindows(!playing);
        WindowInsetsController bars=window.getInsetsController();
        if (bars==null) return; // Retried on focus after the window attaches.
        if (playing) {
            bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            bars.hide(WindowInsets.Type.systemBars());
        } else {
            bars.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_DEFAULT);
            bars.show(WindowInsets.Type.systemBars());
        }
    }

    void begin(int scale,String codes,boolean two,boolean touch,boolean scanAtBoot,boolean capture) {
        if (running() || dead) return;
        if (!files.ready()) { main.transferDone("Choose your CHD first."); return; }
        if (scale<1 || scale>6 || codes==null || codes.length()>90000 ||
                !validCodes(codes)) {
            main.transferDone("Recheck the selected patches or scale."); return;
        }
        paused = menuUp = closing = boosted = false;
        padOn=touch;
        ++session;
        core=new Swan(files,pad,scale,codes,this,aspect,visuals,scanAtBoot,capture,battle);
        core.portraitMotion(portraitMotion);
        main.getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        game.setVisibility(View.VISIBLE);
        if (panel.getHolder().getSurface().isValid()) core.bind(panel.getHolder().getSurface());
        if (two) trySecondScreen();
        sync();
    }

    private static boolean validCodes(String text) {
        if (text.isEmpty()) return true;
        boolean test=false;
        for (String op:text.split("\\+",-1)) {
            if (!op.matches("(?:[89D3AE]0)[0-9A-F]{6} (?:[0-9A-F]{4}|[0-9A-F]{8})")) return false;
            char c=op.charAt(0);
            int width=(c=='3'||c=='E')?1:(c=='9'||c=='A')?4:2;
            int addr=Integer.parseInt(op.substring(2,8),16);
            if (addr>0x200000-width || addr%width!=0 || op.length()!=(width==4?17:13)) return false;
            boolean condition=c=='D'||c=='E'||c=='A';
            if (test && condition) return false;
            test=condition;
        }
        return !test;
    }

    private void trySecondScreen() {
        DisplayManager dm=(DisplayManager)main.getSystemService(Context.DISPLAY_SERVICE);
        Display home=main.getWindowManager().getDefaultDisplay();
        for (Display display:dm.getDisplays()) {
            int id=display.getDisplayId();
            if (id==home.getDisplayId() || id==Display.DEFAULT_DISPLAY || !display.isValid()
                    || display.getState()==Display.STATE_OFF || (display.getFlags()&Display.FLAG_PRIVATE)!=0)
                continue;
            if ((display.getFlags()&Display.FLAG_PRESENTATION)!=0) {
                try { if (present(display)) return; }
                catch (RuntimeException unavailable) { move(root); }
            }
            // Some Android builds expose the lower panel as a second internal display only.
            target=id;
            active=new WeakReference<>(this);
            try {
                ActivityOptions options=ActivityOptions.makeBasic().setLaunchDisplayId(id);
                main.startActivity(new Intent(main,CompanionActivity.class)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_MULTIPLE_TASK
                                | Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS),options.toBundle());
                return;
            } catch (RuntimeException ex) { target=-1; active.clear(); }
        }
    }
    private boolean present(Display display) {
        final Presentation other=new Presentation(main,display) {
            @Override public void onWindowFocusChanged(boolean hasFocus) {
                super.onWindowFocusChanged(hasFocus);
                if (hasFocus && running()) immersive(getWindow(),true);
                if (!hasFocus) clearInput();
            }
            @Override public boolean dispatchKeyEvent(KeyEvent event) {
                if (event.getKeyCode()==KeyEvent.KEYCODE_BACK) {
                    if (event.getAction()==KeyEvent.ACTION_UP) toggle();
                    return true;
                }
                return key(event) || super.dispatchKeyEvent(event);
            }
            @Override public boolean dispatchGenericMotionEvent(MotionEvent event) {
                return motion(event) || super.dispatchGenericMotionEvent(event);
            }
        };
        try {
            FrameLayout holder=new FrameLayout(other.getContext());
            other.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            other.setContentView(holder);
            other.setOnDismissListener(new DialogInterface.OnDismissListener() {
                @Override public void onDismiss(DialogInterface dialog) {
                    if (presentation==other) {
                        presentation=null;
                        if (!dead) { move(root); if (running()) { menuUp=true; sync(); } }
                    }
                }
            });
            other.show();
            immersive(other.getWindow(),true);
            move(holder);
            presentation=other;
            return true;
        } catch (RuntimeException ex) { other.dismiss(); move(root); return false; }
    }
    boolean attach(CompanionActivity other,FrameLayout host,int display) {
        if (dead || !running() || display!=target || dual() || closing) return false;
        secondary=other;
        menuUp=false;
        move(host);
        sync();
        return true;
    }
    void detached(CompanionActivity other) {
        if (secondary!=other || dead) return;
        secondary=null;
        move(root);
        menuUp=true;
        sync();
    }
    private void fold() {
        target=-1;
        if (active.get()==this) active.clear();
        if (!dead) move(root);
        if (presentation!=null) {
            Presentation old=presentation;
            presentation=null;
            old.dismiss();
        }
        if (secondary!=null) {
            CompanionActivity old=secondary;
            secondary=null;
            old.finish();
        }
    }
    void foreground(boolean visible) {
        if (!visible && running() && boosted) fastForward(false);
        foreground=visible;
        sync();
    }
    void toggle() {
        if (!running() || closing) return;
        if (dual()) paused=!paused;
        else { menuUp=!menuUp; paused=false; }
        sync();
    }
    void control(String what) {
        if (!running() || closing) return;
        if ("stop".equals(what)) { closing=true; sync(); core.stop(); return; }
        if ("forward".equals(what)) {
            fastForward(!boosted);
            if (menuUp || paused) toggle();
            return;
        }
        if (what!=null && what.matches("speed[1-9][0-9]{2,3}")) {
            int value=Integer.parseInt(what.substring(5));
            if (value!=100 && !Playback.validBoost(value)) return;
            if (value!=100) boost=value;
            fastForward(value!=100);
            if (menuUp || paused) toggle();
            return;
        }
        if ("capture".equals(what)) { core.graphics(what,visuals); return; }
        if ("touch".equals(what)) padOn=!padOn;
        else if ("single".equals(what)) { fold(); paused=false; menuUp=false; }
        else if ("toggle".equals(what)) { toggle(); return; }
        else if (what!=null && what.matches("aspect[0-2]|scale[1-6]|smooth|nearest|xbr|jinc|crisp|autoFilter|edge|smart|effects|textures|scanOn|scanOff")) {
            if (what.startsWith("aspect")) aspect=what.charAt(6)-'0';
            core.graphics(what,visuals);
            if (!"scanOff".equals(what) && (menuUp || paused)) toggle();
            return;
        } else return;
        sync();
    }
    void clearInput() { if (running()) pad.clear(); }
    private boolean acceptingInput() {
        return running() && !dead && !closing && foreground && !menuUp && !paused;
    }
    private boolean handled(boolean accepted) {
        if (accepted && pad.takeFastPress()) fastForward(!boosted);
        return accepted;
    }
    boolean key(KeyEvent event) { return acceptingInput() && handled(pad.key(event)); }
    boolean motion(MotionEvent event) {
        return acceptingInput() && handled(pad.motion(event));
    }
    @Override public void surfaceCreated(SurfaceHolder h) {
        if (running()) core.bind(h.getSurface());
    }
    @Override public void surfaceChanged(SurfaceHolder h,int format,int w,int height) {}
    @Override public void surfaceDestroyed(SurfaceHolder h) {
        if (running()) core.bind(null);
    }

    @Override public void observe(final String value) {
        final int source=session;
        main.runOnUiThread(new Runnable() {
            @Override public void run() {
                if (running() && !closing && session==source)
                    call("mistfallObserve("+JSONObject.quote(value)+")");
            }
        });
    }
    // Bound both the main-thread queue and outstanding WebView evaluations.
    // A busy dashboard may miss a batch, but must never stall emulation.
    private final AtomicInteger pendingPortraits=new AtomicInteger();
    @Override public void portrait(final String batch) {
        if (pendingPortraits.get()>=2) return;
        pendingPortraits.incrementAndGet();
        final int source=session;
        main.runOnUiThread(new Runnable() {
            @Override public void run() {
                if (session==source && acceptingInput() && dual() && portraitMotion) {
                    try {
                        editor.evaluateJavascript("window.mistfallPortrait("+batch+")",
                                new android.webkit.ValueCallback<String>() {
                            @Override public void onReceiveValue(String unused) {
                                pendingPortraits.decrementAndGet();
                            }
                        });
                        return;
                    } catch (RuntimeException ignored) { /* WebView detached during shutdown. */ }
                }
                pendingPortraits.decrementAndGet();
            }
        });
    }

    @Override public void status(final String value,final int speed,final String video,final int sampleId,final String images) {
        final int source=session;
        main.runOnUiThread(new Runnable() {
            @Override public void run() {
                if (running() && !closing && session==source)
                    call("mistfallStats("+JSONObject.quote(value)+","+speed+","+video+","+sampleId+","+images+")");
            }
        });
    }
    @Override public void sceneSaved(final String error) {
        main.runOnUiThread(new Runnable() {
            @Override public void run() {
                if (running() && !closing) call("mistfallScene("+JSONObject.quote(error)+")");
            }
        });
    }

    @Override public void problem(final String message) {
        main.runOnUiThread(new Runnable() {
            @Override public void run() {
                if (!dead) Toast.makeText(main,message,Toast.LENGTH_LONG).show();
            }
        });
    }
    @Override public void finished(final String error) {
        main.runOnUiThread(new Runnable() {
            @Override public void run() {
                if (dead) return;
                boosted=false;
                core=null;
                pad.clear();
                fold();
                main.getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
                immersive(main.getWindow(),false);
                editor.setVisibility(View.VISIBLE);
                game.setVisibility(View.GONE);
                main.transferDone(error);
            }
        });
    }
    void destroy() {
        dead=true;
        dimmer.active(false);
        if (core!=null) core.stop();
        Swan.WORKER.execute(new Runnable() {
            @Override public void run() { battle.clear(); }
        });
        fold();
        if (editor.getParent()!=null) ((ViewGroup)editor.getParent()).removeView(editor);
    }
}
