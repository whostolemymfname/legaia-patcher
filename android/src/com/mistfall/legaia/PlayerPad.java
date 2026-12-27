package com.mistfall.legaia;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.View;

/** One digital libretro pad. UI thread writes, emulator thread reads a single snapshot. */
final class PlayerPad {
    private static final int CROSS = 1, SQUARE = 2, SELECT = 4, START = 8;
    private static final int UP = 16, DOWN = 32, LEFT = 64, RIGHT = 128;
    private static final int CIRCLE = 256, TRIANGLE = 512, L1 = 1024, R1 = 2048;
    private static final int L2 = 4096, R2 = 8192, L3 = 16384, R3 = 32768;
    private static final int FAST = 1 << 16;

    private final State state = new State();
    private final Overlay overlay;

    PlayerPad(Context context) { overlay = new Overlay(context); }
    View touchView() { return overlay; }
    int buttons() { return state.buttons; }
    void controllerMap(String csv) { state.controllerMap(csv); }
    void shortcut(boolean enabled) { state.shortcut(enabled); }
    boolean takeFastPress() { return state.takeFastPress(); }

    void clear() {
        state.clear();
        overlay.postInvalidateOnAnimation();
    }

    boolean key(KeyEvent e) {
        if (e.getAction() != KeyEvent.ACTION_DOWN && e.getAction() != KeyEvent.ACTION_UP) return false;
        return state.key(e.getKeyCode(), e.getAction() == KeyEvent.ACTION_DOWN && !e.isCanceled(),
                e.getRepeatCount() != 0);
    }

    boolean motion(MotionEvent e) {
        if (!e.isFromSource(InputDevice.SOURCE_JOYSTICK)
                && !e.isFromSource(InputDevice.SOURCE_GAMEPAD)) return false;
        if (e.getActionMasked() == MotionEvent.ACTION_CANCEL) {
            state.axes(0, 0, 0, 0, 0, 0);
            return true;
        }
        if (e.getActionMasked() != MotionEvent.ACTION_MOVE) return false;
        state.axes(e.getAxisValue(MotionEvent.AXIS_X), e.getAxisValue(MotionEvent.AXIS_Y),
                e.getAxisValue(MotionEvent.AXIS_HAT_X), e.getAxisValue(MotionEvent.AXIS_HAT_Y),
                Math.max(e.getAxisValue(MotionEvent.AXIS_LTRIGGER), e.getAxisValue(MotionEvent.AXIS_BRAKE)),
                Math.max(e.getAxisValue(MotionEvent.AXIS_RTRIGGER), e.getAxisValue(MotionEvent.AXIS_GAS)));
        return true;
    }

    static final class State {
        // Account for duplicate reports (trigger key + trigger axis, D-pad + hat).
        private int keys, stick, hat, fingers, waitForRelease;
        private boolean shortcut=true, fastHeld, fastPress;
        // Physical order: A, X, Select, Start, d-pad U/D/L/R, B, Y, shoulders and stick clicks.
        private int[] targets = {CROSS,SQUARE,SELECT,START,UP,DOWN,LEFT,RIGHT,
                CIRCLE,TRIANGLE,L1,R1,L2,R2,FAST,0};
        volatile int buttons;

        // Validate the full mapping before replacing it. 0–15 are libretro bit
        // numbers, 16 toggles fast-forward and 17 leaves a button unassigned.
        boolean controllerMap(String csv) {
            if (csv==null || csv.length()<31 || csv.length()>47) return false;
            String[] fields=csv.split(",",-1);
            if (fields.length!=16) return false;
            int[] next=new int[16];
            int changed=0;
            boolean hasFast=false;
            for (int i=0; i<16; i++) {
                if (!fields[i].matches("[0-9]|1[0-7]")) return false;
                int id=Integer.parseInt(fields[i]);
                next[i]=id==17 ? 0 : 1<<id;
                if (next[i]==FAST) {
                    if (hasFast) return false;
                    hasFast=true;
                }
                if (targets[i]!=next[i]) changed |= 1<<i;
            }
            targets=next;
            // Release changed controls immediately, then require a fresh press.
            waitForRelease |= changed;
            publish();
            return true;
        }

        void shortcut(boolean enabled) {
            if (shortcut==enabled) return;
            shortcut=enabled;
            for (int i=0; i<16; i++) if (targets[i]==FAST) waitForRelease |= 1<<i;
            publish();
        }

        boolean takeFastPress() {
            boolean pressed=fastPress;
            fastPress=false;
            return pressed;
        }

        boolean key(int code, boolean pressed) { return key(code,pressed,false); }

        boolean key(int code, boolean pressed, boolean repeat) {
            int bit;
            switch (code) {
                case KeyEvent.KEYCODE_BUTTON_A: bit = CROSS; break;
                case KeyEvent.KEYCODE_BUTTON_B: bit = CIRCLE; break;
                case KeyEvent.KEYCODE_BUTTON_X: bit = SQUARE; break;
                case KeyEvent.KEYCODE_BUTTON_Y: bit = TRIANGLE; break;
                case KeyEvent.KEYCODE_BUTTON_SELECT: bit = SELECT; break;
                case KeyEvent.KEYCODE_BUTTON_START: bit = START; break;
                case KeyEvent.KEYCODE_BUTTON_L1: bit = L1; break;
                case KeyEvent.KEYCODE_BUTTON_R1: bit = R1; break;
                case KeyEvent.KEYCODE_BUTTON_L2: bit = L2; break;
                case KeyEvent.KEYCODE_BUTTON_R2: bit = R2; break;
                case KeyEvent.KEYCODE_BUTTON_THUMBL: bit = L3; break;
                case KeyEvent.KEYCODE_BUTTON_THUMBR: bit = R3; break;
                case KeyEvent.KEYCODE_DPAD_UP: bit = UP; break;
                case KeyEvent.KEYCODE_DPAD_DOWN: bit = DOWN; break;
                case KeyEvent.KEYCODE_DPAD_LEFT: bit = LEFT; break;
                case KeyEvent.KEYCODE_DPAD_RIGHT: bit = RIGHT; break;
                // Hold diagonal keys independently of individual direction keys.
                case KeyEvent.KEYCODE_DPAD_UP_LEFT: bit = 1 << 16; break;
                case KeyEvent.KEYCODE_DPAD_UP_RIGHT: bit = 1 << 17; break;
                case KeyEvent.KEYCODE_DPAD_DOWN_LEFT: bit = 1 << 18; break;
                case KeyEvent.KEYCODE_DPAD_DOWN_RIGHT: bit = 1 << 19; break;
                default: return false;
            }
            // A held button can send repeats after focus returns without a fresh press.
            if (pressed && repeat) return true;
            keys = pressed ? keys | bit : keys & ~bit;
            publish();
            return true;
        }

        private int axis(float value, int bit) {
            // Use a softer release threshold to avoid chattering near the dead zone.
            return value >= ((stick & bit) == 0 ? .5f : .35f) ? bit : 0;
        }

        void axes(float x, float y, float hx, float hy, float lt, float rt) {
            stick = axis(-x, LEFT) | axis(x, RIGHT) | axis(-y, UP) | axis(y, DOWN)
                    | axis(lt, L2) | axis(rt, R2);
            hat = (hx < -.5f ? LEFT : hx > .5f ? RIGHT : 0)
                    | (hy < -.5f ? UP : hy > .5f ? DOWN : 0);
            publish();
        }

        void touch(int mask) { fingers = mask; publish(); }
        void clear() {
            keys = stick = hat = fingers = buttons = waitForRelease = 0;
            fastHeld = fastPress = false;
        }

        private void publish() {
            int raw = (keys & 0xffff) | stick | hat;
            if ((keys & (1 << 16)) != 0) raw |= UP | LEFT;
            if ((keys & (1 << 17)) != 0) raw |= UP | RIGHT;
            if ((keys & (1 << 18)) != 0) raw |= DOWN | LEFT;
            if ((keys & (1 << 19)) != 0) raw |= DOWN | RIGHT;
            waitForRelease &= raw;
            raw &= ~waitForRelease;
            // Touch targets already use the symbols shown on the overlay.
            int mask = fingers;
            for (int bits=raw; bits!=0; bits &= bits-1) {
                int index=Integer.numberOfTrailingZeros(bits);
                int target=targets[index];
                mask |= target==FAST && !shortcut ? 1<<index : target;
            }
            // Merge axes and keys first, so a trigger reported both ways toggles once.
            boolean fast=(mask & FAST)!=0;
            if (fast && !fastHeld) fastPress=true;
            fastHeld=fast;
            if ((mask & (UP | DOWN)) == (UP | DOWN)) mask &= ~(UP | DOWN);
            if ((mask & (LEFT | RIGHT)) == (LEFT | RIGHT)) mask &= ~(LEFT | RIGHT);
            buttons = mask & 0xffff;
        }
    }

    /** Coordinates shared by hit testing and drawing. */
    static final class Layout {
        static final int[] BITS = {CROSS, CIRCLE, TRIANGLE, SQUARE, L2, L1, R1, R2, SELECT, START};
        final float[] x = new float[BITS.length], y = new float[BITS.length];
        float left, cy, unit;

        void resize(int width, int height, float density) {
            unit = Math.min(56 * density, Math.min(width / 6.8f, height / 5.5f));
            boolean narrow = width < 10.2f * unit;
            left = 1.72f * unit;
            float right = width - left;
            cy = height - (narrow ? 2.88f : 1.83f) * unit;
            x[0] = x[2] = right;
            x[1] = right + unit;
            x[3] = right - unit;
            y[0] = cy + unit;
            y[2] = cy - unit;
            y[1] = y[3] = cy;
            x[4] = left - .73f * unit;
            x[5] = left + .73f * unit;
            x[6] = right - .73f * unit;
            x[7] = right + .73f * unit;
            y[4] = y[5] = y[6] = y[7] = cy - 2.04f * unit;
            x[8] = width / 2f - .81f * unit;
            x[9] = width / 2f + .81f * unit;
            y[8] = y[9] = height - .77f * unit;
        }

        boolean onPad(float px, float py) {
            float dx = px - left, dy = py - cy;
            return unit > 0 && dx * dx + dy * dy <= 1.55f * 1.55f * unit * unit;
        }

        int hit(float px, float py) {
            if (unit <= 0) return 0;
            if (onPad(px, py)) {
                float dx = px - left, dy = py - cy;
                float ax = Math.abs(dx), ay = Math.abs(dy);
                if (Math.max(ax, ay) < .23f * unit) return 0;
                return (ax > ay * .45f ? (dx < 0 ? LEFT : RIGHT) : 0)
                        | (ay > ax * .45f ? (dy < 0 ? UP : DOWN) : 0);
            }
            for (int i = 0; i < BITS.length; ++i) {
                float dx = px - x[i], dy = py - y[i];
                if (i < 4 ? dx * dx + dy * dy < .64f * .64f * unit * unit
                        : Math.abs(dx) < (i < 8 ? .72f : .8f) * unit && Math.abs(dy) < .48f * unit)
                    return BITS[i];
            }
            return 0;
        }
    }

    private final class Overlay extends View {
        private final Layout layout = new Layout();
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path arrow = new Path();
        private final String[] labels = {"×", "○", "△", "□", "L2", "L1", "R1", "R2", "SELECT", "START"};
        private final int[] colors = {0xffa8d0ff, 0xffffaf99, 0xff83edcc, 0xffffbada};
        private final int[] directions = {UP, RIGHT, DOWN, LEFT};

        Overlay(Context context) {
            super(context);
            paint.setTextAlign(Paint.Align.CENTER);
            setContentDescription("PlayStation touch controls");
        }

        @Override protected void onSizeChanged(int w, int h, int oldW, int oldH) {
            layout.resize(w, h, getResources().getDisplayMetrics().density);
            float u = layout.unit;
            arrow.reset();
            arrow.moveTo(-.22f * u, -.86f * u);
            arrow.lineTo(0, -1.08f * u);
            arrow.lineTo(.22f * u, -.86f * u);
            state.touch(0);
        }

        @Override public boolean onTouchEvent(MotionEvent e) {
            int action = e.getActionMasked();
            if (action == MotionEvent.ACTION_DOWN && !layout.onPad(e.getX(), e.getY())
                    && layout.hit(e.getX(), e.getY()) == 0) return false;
            int mask = 0;
            if (action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL) {
                for (int i = 0; i < e.getPointerCount(); ++i) {
                    if (action == MotionEvent.ACTION_POINTER_UP && i == e.getActionIndex()) continue;
                    mask |= layout.hit(e.getX(i), e.getY(i));
                }
            }
            if (mask != state.fingers) {
                state.touch(mask);
                invalidate();
            }
            return true;
        }

        @Override protected void onVisibilityChanged(View changed, int visibility) {
            super.onVisibilityChanged(changed, visibility);
            if (visibility != VISIBLE) state.touch(0);
        }

        @Override protected void onDetachedFromWindow() {
            state.touch(0);
            super.onDetachedFromWindow();
        }

        @Override protected void onDraw(Canvas canvas) {
            float u = layout.unit;
            if (u <= 0) return;
            canvas.save();
            canvas.translate(layout.left, layout.cy);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0x85071724);
            canvas.drawCircle(0, 0, 1.44f * u, paint);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(.023f * u);
            paint.setColor(0x999accce);
            canvas.drawCircle(0, 0, 1.44f * u, paint);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeWidth(.085f * u);
            for (int dir : directions) {
                paint.setColor((state.fingers & dir) != 0 ? 0xffffd38a : 0xd9d7e9ed);
                canvas.drawPath(arrow, paint);
                canvas.rotate(90);
            }
            canvas.restore();
            for (int i = 0; i < labels.length; ++i) {
                float x = layout.x[i], y = layout.y[i];
                boolean pressed = (state.fingers & Layout.BITS[i]) != 0;
                int color = i < 4 ? colors[i] : 0xffd5e5eb;
                for (int pass = 0; pass < 2; ++pass) {
                    paint.setStyle(pass == 0 ? Paint.Style.FILL : Paint.Style.STROKE);
                    paint.setColor(pass == 0 ? (pressed ? color : 0x99071724) : color);
                    paint.setStrokeWidth(.024f * u);
                    if (i < 4) canvas.drawCircle(x, y, .47f * u, paint);
                    else {
                        float halfWidth = (i < 8 ? .63f : .72f) * u;
                        canvas.drawRoundRect(x - halfWidth, y - .37f * u, x + halfWidth, y + .37f * u,
                                .21f * u, .21f * u, paint);
                    }
                }
                paint.setStyle(Paint.Style.FILL);
                paint.setTextSize((i == 0 ? .71f : i < 4 ? .50f : i < 8 ? .27f : .204f) * u);
                paint.setColor(pressed ? 0xff071724 : color);
                canvas.drawText(labels[i], x, y - (paint.ascent() + paint.descent()) / 2, paint);
            }
        }
    }
}
