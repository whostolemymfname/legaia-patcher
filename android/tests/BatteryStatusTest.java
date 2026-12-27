package com.mistfall.legaia;

import static android.os.BatteryManager.*;

public final class BatteryStatusTest {
    private static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        BatteryStatus battery=new BatteryStatus();
        check(battery.script().equals("window.mistfallBattery?.(-1,false)"));
        check(battery.update(2,3,BATTERY_STATUS_DISCHARGING));
        check(battery.script().equals("window.mistfallBattery?.(67,false)"));
        check(!battery.update(67,100,BATTERY_STATUS_NOT_CHARGING));
        check(battery.update(67,100,BATTERY_STATUS_CHARGING));
        check(battery.script().equals("window.mistfallBattery?.(67,true)"));
        check(!battery.update(67,100,BATTERY_STATUS_CHARGING));
        check(battery.update(Integer.MAX_VALUE,Integer.MAX_VALUE,BATTERY_STATUS_FULL));
        check(battery.script().equals("window.mistfallBattery?.(100,false)"));
        check(battery.update(0,100,BATTERY_STATUS_UNKNOWN));
        check(battery.script().equals("window.mistfallBattery?.(0,false)"));
        check(battery.update(0,0,BATTERY_STATUS_CHARGING));
        check(!battery.update(-1,100,BATTERY_STATUS_CHARGING));
        check(!battery.update(101,100,BATTERY_STATUS_CHARGING));
        check(battery.update(1,2,BATTERY_STATUS_CHARGING));
        check(battery.update(null));
        check(battery.script().equals("window.mistfallBattery?.(-1,false)"));
        System.out.println("PASS companion battery percentage, charging, duplicate and missing readings");
    }
}
