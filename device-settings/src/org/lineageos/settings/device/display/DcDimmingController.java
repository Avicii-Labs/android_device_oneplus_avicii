/*
 * SPDX-FileCopyrightText: 2025 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.settings.device.display;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.preference.PreferenceManager;

import org.lineageos.settings.device.Constants;
import org.lineageos.settings.device.utils.FileUtils;

public class DcDimmingController {
    private static final String TAG = "DcDimmingController";
    private static DcDimmingController sInstance;
    private final Context mContext;
    private final SharedPreferences mSharedPrefs;

    private DcDimmingController(Context context) {
        mContext = context.getApplicationContext();
        mSharedPrefs = PreferenceManager.getDefaultSharedPreferences(mContext);
    }

    public static synchronized DcDimmingController getInstance(Context context) {
        if (sInstance == null) {
            sInstance = new DcDimmingController(context);
        }
        return sInstance;
    }

    /**
     * sm7250 dimlayer_bl_en returns "%d %d\n" (v1 and v2 flags).
     * Any non-zero integer token means DC Dimming is active.
     */
    private static boolean parseNodeEnabled(String value) {
        if (value == null || value.isEmpty()) {
            return false;
        }
        for (String token : value.trim().split("\\s+")) {
            try {
                if (Integer.parseInt(token) != 0) {
                    return true;
                }
            } catch (NumberFormatException ignored) {
            }
        }
        return false;
    }

    public boolean isDcDimmingEnabled() {
        String value = FileUtils.readLineTrimmed(Constants.NODE_DC_DIMMING);
        if (value != null) {
            return parseNodeEnabled(value);
        }
        return mSharedPrefs.getBoolean(Constants.KEY_DC_DIMMING, false);
    }

    public void restoreDcDimmingSetting() {
        boolean wanted = mSharedPrefs.getBoolean(Constants.KEY_DC_DIMMING, false);
        if (wanted && !isDcDimmingEnabled()) {
            if (FileUtils.isFileWritable(Constants.NODE_DC_DIMMING)) {
                if (setDcDimming(true)) {
                    Log.i(TAG, "Restored DC Dimming setting after boot");
                } else {
                    Log.w(TAG, "Failed to restore DC Dimming setting after boot");
                }
            } else {
                Log.w(TAG, "DC Dimming node is not writable, cannot restore setting");
            }
        }
    }

    public boolean enableDcDimming() {
        if (!FileUtils.isFileWritable(Constants.NODE_DC_DIMMING)) {
            Log.w(TAG, "DC Dimming node is not writable");
            return false;
        }

        // DC Dimming has priority over HBM
        HbmController hbmController = HbmController.getInstance(mContext);
        if (hbmController.isHbmEnabled()) {
            Log.i(TAG, "HBM is active, disabling it (DC Dimming has priority)");
            if (!hbmController.disableHbm()) {
                Log.w(TAG, "Failed to disable HBM before enabling DC Dimming");
                return false;
            }
        }

        PanelModeSettle.awaitIfNeeded("before DC Dimming on");
        if (!setDcDimming(true)) {
            return false;
        }
        PanelModeSettle.mark();
        return true;
    }

    public boolean disableDcDimming() {
        if (!FileUtils.isFileWritable(Constants.NODE_DC_DIMMING)) {
            Log.w(TAG, "DC Dimming node is not writable");
            return false;
        }

        if (!setDcDimming(false)) {
            return false;
        }
        PanelModeSettle.mark();
        return true;
    }

    private boolean setDcDimming(boolean enable) {
        String want = enable ? "1" : "0";
        if (!FileUtils.writeLine(Constants.NODE_DC_DIMMING, want)) {
            Log.w(TAG, "DC Dimming sysfs write failed (enable=" + enable + ")");
            return false;
        }
        String got = FileUtils.readLineTrimmed(Constants.NODE_DC_DIMMING);
        if (got == null || parseNodeEnabled(got) != enable) {
            Log.w(TAG, "DC Dimming node mismatch after write: want=" + enable + " got=" + got);
            return false;
        }
        mSharedPrefs.edit().putBoolean(Constants.KEY_DC_DIMMING, enable).commit();
        Log.i(TAG, "DC Dimming set to: " + enable);
        return true;
    }
}
