package com.mistfall.legaia;

import android.view.KeyEvent;

/** Compile with the Android platform jar. Only the platform-independent pad logic runs. */
public final class PlayerPadTest {
    private static void check(boolean value) {
        if (!value) throw new AssertionError();
    }

    private static void equal(int expected, int actual) {
        if (expected != actual) throw new AssertionError(expected + " != " + actual);
    }

    private static void checkKeys() {
        int[] keys = {
            KeyEvent.KEYCODE_BUTTON_A, KeyEvent.KEYCODE_BUTTON_X,
            KeyEvent.KEYCODE_BUTTON_SELECT, KeyEvent.KEYCODE_BUTTON_START,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN,
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_BUTTON_Y,
            KeyEvent.KEYCODE_BUTTON_L1, KeyEvent.KEYCODE_BUTTON_R1,
            KeyEvent.KEYCODE_BUTTON_L2, KeyEvent.KEYCODE_BUTTON_R2,
            KeyEvent.KEYCODE_BUTTON_THUMBL, KeyEvent.KEYCODE_BUTTON_THUMBR
        };
        PlayerPad.State s = new PlayerPad.State();
        // Exercise every physical key through an explicit identity mapping.
        check(s.controllerMap("0,1,2,3,4,5,6,7,8,9,10,11,12,13,14,15"));
        s.shortcut(false);
        for (int i = 0; i < keys.length; ++i) {
            check(s.key(keys[i], true));
            check(s.key(keys[i], true));
            equal(1 << i, s.buttons);
            check(s.key(keys[i], false));
            equal(0, s.buttons);
        }
        check(!s.key(KeyEvent.KEYCODE_BACK, true));
        check(!s.key(KeyEvent.KEYCODE_VOLUME_UP, true));
        check(!s.key(KeyEvent.KEYCODE_BUTTON_MODE, true));
        s.key(KeyEvent.KEYCODE_DPAD_UP_LEFT, true);
        equal(16 | 64, s.buttons);
        s.key(KeyEvent.KEYCODE_DPAD_LEFT, true);
        s.key(KeyEvent.KEYCODE_DPAD_UP_LEFT, false);
        equal(64, s.buttons);
        s.key(KeyEvent.KEYCODE_DPAD_RIGHT, true);
        equal(0, s.buttons);
        s.key(KeyEvent.KEYCODE_DPAD_LEFT, false);
        equal(128, s.buttons);
    }

    private static void checkControllerMap() {
        final int l3=KeyEvent.KEYCODE_BUTTON_THUMBL, r3=KeyEvent.KEYCODE_BUTTON_THUMBR;
        final int a=KeyEvent.KEYCODE_BUTTON_A, b=KeyEvent.KEYCODE_BUTTON_B;
        final int trigger=KeyEvent.KEYCODE_BUTTON_L2;
        PlayerPad.State s=new PlayerPad.State();
        check(s.key(l3,true) && s.takeFastPress() && !s.takeFastPress());
        equal(0,s.buttons);
        check(s.key(l3,true) && !s.takeFastPress());
        check(s.key(l3,false) && !s.takeFastPress());
        check(s.key(r3,true) && !s.takeFastPress());
        equal(0,s.buttons);
        s.clear();
        check(s.key(l3,true,true) && !s.takeFastPress());
        equal(0,s.buttons);

        // A/B swap, X unassigned, Up to Square and L2 to fast-forward.
        String map="8,17,2,3,1,5,6,7,0,9,10,11,16,13,14,15";
        s.key(a,true);
        s.key(KeyEvent.KEYCODE_BUTTON_START,true);
        check(s.controllerMap(map));
        equal(8,s.buttons); // Only changed inputs are released.
        s.key(a,true);
        equal(8,s.buttons);
        s.key(a,false);
        s.key(a,true);
        s.key(b,true);
        s.key(KeyEvent.KEYCODE_BUTTON_X,true);
        equal(256|8|1,s.buttons);
        check(s.controllerMap(map));
        equal(256|8|1,s.buttons);
        s.clear();
        s.key(l3,true);
        equal(16384,s.buttons);
        check(!s.takeFastPress());
        s.key(l3,false);
        s.touch(1);
        s.axes(0,-1,0,0,0,0);
        equal(1|2,s.buttons);
        s.axes(0,0,0,-1,0,0);
        equal(1|2,s.buttons);
        s.axes(0,0,0,0,0,0);
        s.key(KeyEvent.KEYCODE_DPAD_UP_LEFT,true);
        equal(1|2|64,s.buttons);
        s.clear();

        s.axes(0,0,0,0,1,0);
        check(s.takeFastPress());
        check(s.key(trigger,true) && !s.takeFastPress());
        s.axes(0,0,0,0,0,0);
        check(!s.takeFastPress());
        check(s.key(trigger,false) && !s.takeFastPress());
        check(s.key(trigger,true) && s.takeFastPress());
        s.axes(0,0,0,0,1,0);
        check(!s.takeFastPress());
        equal(0,s.buttons);
        s.shortcut(false);
        s.key(trigger,false);
        s.axes(0,0,0,0,1,0);
        equal(0,s.buttons); // Wait for both reports to release after rebinding.
        s.axes(0,0,0,0,0,0);
        s.axes(0,0,0,0,1,0);
        equal(4096,s.buttons);
        s.shortcut(true);
        equal(0,s.buttons);
        check(!s.takeFastPress());
        s.clear();

        for (String bad : new String[] {null,"",map+",",map.substring(2),
                map.replace("17","18"),map.replace("17","16"),map.replace("17","-1"),
                map.replace("17","aa"),map.replace("17","")}) check(!s.controllerMap(bad));
        s.key(a,true);
        equal(256,s.buttons);
        check(s.controllerMap("0,1,2,3,4,5,6,7,8,9,10,11,12,13,14,16"));
        equal(0,s.buttons);
        s.key(r3,true);
        check(s.takeFastPress());
        equal(0,s.buttons);
        s.clear();
        check(s.controllerMap("0,0,2,3,4,5,6,7,8,9,10,11,12,13,14,15"));
        s.key(a,true);
        s.key(KeyEvent.KEYCODE_BUTTON_X,true);
        s.key(a,false);
        equal(1,s.buttons);
        s.key(KeyEvent.KEYCODE_BUTTON_X,false);
        equal(0,s.buttons);
    }

    private static void checkMixedInput() {
        PlayerPad.State s = new PlayerPad.State();
        s.axes(-.48f, .1f, 0, 0, .35f, 0);
        equal(0, s.buttons);
        s.axes(-.6f, .8f, 0, 0, .65f, 0);
        equal(64 | 32 | 4096, s.buttons);
        s.axes(-.4f, .44f, 0, 0, .4f, 0);
        equal(64 | 32 | 4096, s.buttons);
        s.axes(-.28f, .2f, 1, -1, 0, 1);
        equal(128 | 16 | 8192, s.buttons);
        s.key(KeyEvent.KEYCODE_BUTTON_R2, true);
        s.key(KeyEvent.KEYCODE_DPAD_UP, true);
        s.touch(1 | 2);
        s.axes(0, 0, 0, 0, 0, 0);
        equal(16 | 8192 | 1 | 2, s.buttons);
        s.touch(0);
        equal(16 | 8192, s.buttons);
        s.clear();
        equal(0, s.buttons);
    }

    private static void checkTouchLayout() {
        PlayerPad.Layout layout = new PlayerPad.Layout();
        int[][] sizes = {{320, 550}, {360, 740}, {720, 360}, {1920, 1080}, {1240, 1080}, {1080, 1920}};
        int[] ordered = {1, 256, 512, 2, 4096, 1024, 2048, 8192, 4, 8};
        for (int[] size : sizes) {
            for (float density : new float[]{1, 2, 3}) {
                layout.resize(size[0], size[1], density);
                float u = layout.unit;
                for (int i = 0; i < ordered.length; ++i) {
                    float x = layout.x[i], y = layout.y[i];
                    check(x >= .47f * u && x <= size[0] - .47f * u);
                    check(y >= .47f * u && y <= size[1] - .47f * u);
                    equal(ordered[i], layout.hit(x, y));
                    equal(ordered[i], layout.hit(x + .26f * u, y + .26f * u));
                }
                float x = layout.left, y = layout.cy;
                equal(0, layout.hit(x, y));
                equal(16, layout.hit(x, y - u));
                equal(32, layout.hit(x, y + u));
                equal(64, layout.hit(x - u, y));
                equal(128, layout.hit(x + u, y));
                equal(16 | 64, layout.hit(x - .7f * u, y - .7f * u));
                equal(32 | 128, layout.hit(x + .7f * u, y + .7f * u));
                equal(0, layout.hit(size[0] / 2f, size[1] * .25f));
            }
        }
    }

    public static void main(String[] args) {
        checkKeys();
        checkControllerMap();
        checkMixedInput();
        checkTouchLayout();
        System.out.println("PASS controller mapping, L3 fast-forward, stick/hat/triggers, touch geometry and input release");
    }
}
