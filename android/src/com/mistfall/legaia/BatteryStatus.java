package com.mistfall.legaia;

import android.content.Intent;
import android.os.BatteryManager;

/** Only forward changes to the two values shown in the companion. */
final class BatteryStatus {
    private int percent=-1;
    private boolean charging;

    boolean update(Intent intent) {
        if (intent==null || !intent.getBooleanExtra(BatteryManager.EXTRA_PRESENT,true))
            return update(-1,0,BatteryManager.BATTERY_STATUS_UNKNOWN);
        return update(intent.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),
                intent.getIntExtra(BatteryManager.EXTRA_SCALE,0),
                intent.getIntExtra(BatteryManager.EXTRA_STATUS,BatteryManager.BATTERY_STATUS_UNKNOWN));
    }

    boolean update(int level,int scale,int status) {
        int next=scale>0 && level>=0 && level<=scale ? (int)((level*100L+scale/2)/scale) : -1;
        boolean active=next>=0 && status==BatteryManager.BATTERY_STATUS_CHARGING;
        if (percent==next && charging==active) return false;
        percent=next;
        charging=active;
        return true;
    }

    String script() { return "window.mistfallBattery?.("+percent+","+charging+")"; }
}
