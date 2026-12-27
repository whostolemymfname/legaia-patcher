package com.mistfall.legaia;

import android.app.Activity;
import android.os.Bundle;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.WindowManager;
import android.widget.FrameLayout;

/** Private, in-process second window for dual internal displays. */
public final class CompanionActivity extends Activity {
    private PlayerScreen owner;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        FrameLayout host=new FrameLayout(this);
        setContentView(host);
        owner=PlayerScreen.active.get();
        int id=getWindowManager().getDefaultDisplay().getDisplayId();
        if (owner==null || !owner.attach(this,host,id)) { owner=null; finish(); return; }
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        PlayerScreen.immersive(getWindow(),true);
    }
    @Override public void onWindowFocusChanged(boolean hasFocus) {
        super.onWindowFocusChanged(hasFocus);
        if (hasFocus && owner!=null) PlayerScreen.immersive(getWindow(),true);
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e) {
        return (owner!=null && owner.key(e)) || super.dispatchKeyEvent(e);
    }
    @Override public boolean dispatchGenericMotionEvent(MotionEvent e) {
        return (owner!=null && owner.motion(e)) || super.dispatchGenericMotionEvent(e);
    }
    @Override public void onBackPressed() { if (owner!=null) owner.toggle(); else finish(); }
    // The panel has no recents entry. Restore the accessible single-screen menu when covered.
    @Override protected void onStop() {
        if (owner!=null) {
            owner.detached(this);
            owner=null;
            finish();
        }
        super.onStop();
    }
    @Override protected void onDestroy() {
        if (owner!=null) owner.detached(this);
        owner=null;
        super.onDestroy();
    }
}
