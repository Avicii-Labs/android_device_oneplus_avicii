/*
 * Copyright (C) 2018-2024 crDroid Android Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package org.lineageos.settings.device;

import java.util.HashMap;
import java.util.Map;

public class Constants {

    /* Debug flag */
    public static final boolean DEBUG = false;

    /* Alert Slider */
    public static final String NODE_SLIDER_STATE = "/proc/tristatekey/tri_state";

    public static final String KEY_NOTIF_SLIDER_USAGE = "slider_usage";
    public static final String KEY_NOTIF_SLIDER_ACTION_TOP = "action_top_position";
    public static final String KEY_NOTIF_SLIDER_ACTION_MIDDLE = "action_middle_position";
    public static final String KEY_NOTIF_SLIDER_ACTION_BOTTOM = "action_bottom_position";

    /* Per-position apps for the app-launch slider usage */
    public static final String KEY_NOTIF_SLIDER_APP_TOP = "slider_app_top_position";
    public static final String KEY_NOTIF_SLIDER_APP_MIDDLE = "slider_app_middle_position";
    public static final String KEY_NOTIF_SLIDER_APP_BOTTOM = "slider_app_bottom_position";

    public static final String EXTRA_SLIDER_USAGE = "usage";
    public static final String EXTRA_SLIDER_ACTIONS = "actions";
    public static final String EXTRA_SLIDER_APPS = "slider_apps";

    public static final String NOTIF_SLIDER_FOR_NOTIFICATION = "1";
    public static final String NOTIF_SLIDER_FOR_FLASHLIGHT = "2";
    public static final String NOTIF_SLIDER_FOR_BRIGHTNESS = "3";
    public static final String NOTIF_SLIDER_FOR_ROTATION = "4";
    public static final String NOTIF_SLIDER_FOR_RINGER = "5";
    public static final String NOTIF_SLIDER_FOR_NOTIFICATION_RINGER = "6";
    public static final String NOTIF_SLIDER_FOR_APPLAUNCH = "7";

    public static final String ACTION_UPDATE_SLIDER_POSITION =
            "org.lineageos.settings.device.UPDATE_SLIDER_POSITION";
    public static final String ACTION_UPDATE_SLIDER_SETTINGS =
            "org.lineageos.settings.device.UPDATE_SLIDER_SETTINGS";
    public static final String EXTRA_SLIDER_POSITION = "position";
    public static final String EXTRA_SLIDER_POSITION_VALUE = "position_value";
    public static final String EXTRA_SLIDER_PACKAGE = "package";

    public static final int MODE_TOTAL_SILENCE = 600;
    public static final int MODE_ALARMS_ONLY = 601;
    public static final int MODE_PRIORITY_ONLY = 602;
    public static final int MODE_NONE = 603;
    public static final int MODE_VIBRATE = 604;
    public static final int MODE_RING = 605;
    public static final int MODE_SILENT = 620;
    public static final int MODE_FLASHLIGHT_ON = 621;
    public static final int MODE_FLASHLIGHT_OFF = 622;
    public static final int MODE_FLASHLIGHT_BLINK = 623;
    public static final int MODE_BRIGHTNESS_BRIGHT = 630;
    public static final int MODE_BRIGHTNESS_DARK = 631;
    public static final int MODE_BRIGHTNESS_AUTO = 632;
    public static final int MODE_ROTATION_AUTO = 640;
    public static final int MODE_ROTATION_0 = 641;
    public static final int MODE_ROTATION_90 = 642;
    public static final int MODE_ROTATION_270 = 643;
    public static final int MODE_APP_LAUNCH = 650;

    // Holds <preference_key> -> <proc/sysfs node> mapping
    public static final Map<String, String> sBooleanNodePreferenceMap = new HashMap<>();
    public static final Map<String, String> sStringNodePreferenceMap = new HashMap<>();

    /* Touchscreen / Gaming */
    public static final String NODE_GAME_TOUCH = "/proc/touchpanel/game_switch_enable";
    public static final String KEY_GAME_TOUCH = "game_touch_mode";
    public static final String NODE_TOUCH_EDGE_LIMIT = "/proc/touchpanel/oplus_tp_limit_enable";
    public static final String KEY_TOUCH_EDGE_LIMIT = "touch_edge_limit";

    static {
        sBooleanNodePreferenceMap.put(KEY_GAME_TOUCH, NODE_GAME_TOUCH);
        sBooleanNodePreferenceMap.put(KEY_TOUCH_EDGE_LIMIT, NODE_TOUCH_EDGE_LIMIT);
    }

    /* GameBar */
    public static final String KEY_GAMEBAR_AUTO_APPS = "game_bar_auto_apps";

    /* DC Dimming (sm7250 dimlayer_bl_en) */
    public static final String NODE_DC_DIMMING = "/sys/kernel/oplus_display/dimlayer_bl_en";
    public static final String KEY_DC_DIMMING = "dc_dimming";

    /* HBM (sm7250 hbm) */
    public static final String NODE_HBM = "/sys/kernel/oplus_display/hbm";
    public static final String KEY_HBM = "hbm";
    public static final String KEY_SUNLIGHT_BOOST = "sunlight_boost";

    /* Bypass Charging */
    public static final String NODE_BYPASS_CHARGING = "/sys/class/oplus_chg/battery/mmi_charging_enable";
    public static final String KEY_BYPASS_CHARGING = "bypass_charging";
    public static final String KEY_BYPASS_CHARGING_TARGET = "bypass_charging_target";
    public static final String KEY_BYPASS_CHARGING_APPS = "bypass_charging_apps";

    public static final int BYPASS_OFF = 0;
    public static final int BYPASS_WAITING = 1;
    public static final int BYPASS_ON = 2;

    public static final int BYPASS_TARGET_DEFAULT = 80;
    public static final int BYPASS_TARGET_MIN = 1;
    public static final int BYPASS_TARGET_MAX = 99;

    /* Charging speed (cool_down on sm7250 vbatt_num=1 Warp Charge 30T) */
    public static final String NODE_FAST_CHARGING = "/sys/class/oplus_chg/battery/cool_down";
    public static final String KEY_CHARGING_SPEED = "charging_speed";
    public static final String KEY_FAST_CHARGING = "fast_charging";
    public static final String KEY_NIGHT_CHARGING = "night_charging";

    public static final String CHARGING_SPEED_DEFAULT = "default";
    public static final String CHARGING_SPEED_FAST = "fast";
    public static final String CHARGING_SPEED_NIGHT = "night";

    public static final String ACTION_CHARGING_SPEED_CHANGED =
            "org.lineageos.settings.device.action.CHARGING_SPEED_CHANGED";

    /** cool_down steps on sm7250 (vbatt_num=1):
     *  0: Unlimited (Warp Charge 30W)
     *  4: Balanced (~18W: 1500-2000mA normal / 2500mA VOOC)
     *  1: Night mode (~10W: 1200mA normal / 1500mA VOOC) */
    public static final String COOL_DOWN_UNLIMITED = "0";
    public static final String COOL_DOWN_STANDARD = "4";
    public static final String COOL_DOWN_NIGHT = "1";
}
