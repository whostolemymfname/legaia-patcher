package com.mistfall.legaia;

import android.graphics.Bitmap;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.PixelCopy;
import android.view.Surface;
import android.view.SurfaceView;
import java.io.ByteArrayOutputStream;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

/** Only copy the emulator's own presentation surface. Never capture the window or display. */
final class BattlePictures {
    private static final Executor JPEG=Executors.newSingleThreadExecutor();
    private final BattleRecorder recorder;
    private final int id;
    private final long requested;

    BattlePictures(BattleRecorder recorder,int id,long requested) {
        this.recorder=recorder;
        this.id=id;
        this.requested=requested;
        // If the surface went away, exports must still complete with data alone.
        Swan.WORKER.schedule(new Runnable() {
            @Override public void run() { recorder.picture(id,null,0); }
        },2,TimeUnit.SECONDS);
    }

    private void finish(final byte[] bytes,final long lag) {
        Swan.WORKER.execute(new Runnable() {
            @Override public void run() { recorder.picture(id,bytes,lag); }
        });
    }

    void request(SurfaceView game) {
        try {
            if (game==null || !game.isShown() || game.getWidth()<1 || game.getHeight()<1 ||
                    SystemClock.elapsedRealtime()-requested>600) {
                finish(null,0);
                return;
            }
            Surface src=game.getHolder().getSurface();
            if (!src.isValid()) { finish(null,0); return; }
            float scale=Math.min(1f,960f/Math.max(game.getWidth(),game.getHeight()));
            final Bitmap bitmap=Bitmap.createBitmap(Math.max(1,Math.round(game.getWidth()*scale)),
                    Math.max(1,Math.round(game.getHeight()*scale)),Bitmap.Config.ARGB_8888);
            PixelCopy.request(src,bitmap,new PixelCopy.OnPixelCopyFinishedListener() {
                @Override public void onPixelCopyFinished(int result) {
                    final long lag=SystemClock.elapsedRealtime()-requested;
                    if (result!=PixelCopy.SUCCESS) {
                        bitmap.recycle();
                        finish(null,lag);
                        return;
                    }
                    JPEG.execute(new Runnable() {
                        @Override public void run() {
                            byte[] photo=null;
                            try {
                                ByteArrayOutputStream buffer=new ByteArrayOutputStream();
                                for (int quality:new int[]{88,68}) {
                                    buffer.reset();
                                    if (bitmap.compress(Bitmap.CompressFormat.JPEG,quality,buffer)
                                            && buffer.size()<=256*1024) {
                                        photo=buffer.toByteArray();
                                        break;
                                    }
                                }
                            } catch (RuntimeException | OutOfMemoryError ignored) {
                                // Preserve the numeric reading and count the failed reference.
                            } finally { bitmap.recycle(); }
                            finish(photo,lag);
                        }
                    });
                }
            },new Handler(Looper.getMainLooper()));
        } catch (RuntimeException | OutOfMemoryError failure) {
            finish(null,0);
        }
    }
}
