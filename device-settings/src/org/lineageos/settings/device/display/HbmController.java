/*
 * SPDX-FileCopyrightText: 2025 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.settings.device.display;

import android.content.Context;
import android.content.SharedPreferences;
import android.os.UserHandle;
import android.provider.Settings;
import android.util.Log;

import androidx.preference.PreferenceManager;

import org.lineageos.settings.device.Constants;
import org.lineageos.settings.device.utils.FileUtils;

public class HbmController {
    private static final String TAG = "HbmController";
    private static HbmController sInstance;
    private final Context mContext;
    private final SharedPreferences mSharedPrefs;

    private static final String KEY_BACKUP_AUTO_BRIGHTNESS = "hbm_backup_auto_brightness";

    private HbmController(Context context) {
        mContext = context.getApplicationContext();
        mSharedPrefs = PreferenceManager.getDefaultSharedPreferences(mContext);
    }

    public static synchronized HbmController getInstance(Context context) {
        if (sInstance == null) {
            sInstance = new HbmController(context);
        }
        return sInstance;
    }

    public boolean isHbmEnabled() {
        String value = FileUtils.readLineTrimmed(Constants.NODE_HBM);
        if (value != null) {
            try {
                return Integer.parseInt(value) > 0;
            } catch (NumberFormatException ignored) {
                return "1".equals(value);
            }
        }
        return mSharedPrefs.getBoolean(Constants.KEY_HBM, false);
    }

    /**
     * Reconcile persisted state with the kernel node after screen off/on.
     */
    public boolean syncState() {
        boolean nodeState = isHbmEnabled();
        boolean prefState = mSharedPrefs.getBoolean(Constants.KEY_HBM, false);
        if (prefState != nodeState) {
            if (prefState && !nodeState) {
                restoreAutoBrightnessIfBackedUp();
            }
            mSharedPrefs.edit().putBoolean(Constants.KEY_HBM, nodeState).commit();
            Log.i(TAG, "HBM state synced to node: " + nodeState);
        }
        return nodeState;
    }

    public boolean enableHbm() {
        if (!FileUtils.isFileWritable(Constants.NODE_HBM)) {
            Log.w(TAG, "HBM node is not writable");
            return false;
        }

        if (DcDimmingController.getInstance(mContext).isDcDimmingEnabled()) {
            Log.w(TAG, "Cannot enable HBM while DC Dimming is active");
            return false;
        }

        PanelModeSettle.awaitIfNeeded("before HBM on");
        if (!enableHbmInternal()) {
            return false;
        }
        PanelModeSettle.mark();
        return true;
    }

    public boolean disableHbm() {
        if (!FileUtils.isFileWritable(Constants.NODE_HBM)) {
            Log.w(TAG, "HBM node is not writable");
            return false;
        }

        if (!disableHbmInternal()) {
            return false;
        }
        PanelModeSettle.mark();
        return true;
    }

    private boolean enableHbmInternal() {
        boolean autoBrightnessEnabled = isAutoBrightnessEnabled();
        mSharedPrefs.edit()
                .putBoolean(KEY_BACKUP_AUTO_BRIGHTNESS, autoBrightnessEnabled)
                .apply();

        if (autoBrightnessEnabled) {
            setAutoBrightness(false);
            Log.i(TAG, "Auto-brightness disabled for HBM");
        }

        if (!writeHbmNode(true)) {
            restoreAutoBrightnessIfBackedUp();
            return false;
        }
        mSharedPrefs.edit().putBoolean(Constants.KEY_HBM, true).commit();
        Log.i(TAG, "HBM sysfs node enabled");
        return true;
    }

    private boolean disableHbmInternal() {
        if (!writeHbmNode(false)) {
            return false;
        }

        restoreAutoBrightnessIfBackedUp();

        mSharedPrefs.edit()
                .putBoolean(Constants.KEY_HBM, false)
                .commit();
        Log.i(TAG, "HBM sysfs node disabled");
        return true;
    }

    private void restoreAutoBrightnessIfBackedUp() {
        boolean wasAutoBrightnessEnabled = mSharedPrefs.getBoolean(KEY_BACKUP_AUTO_BRIGHTNESS, false);
        if (wasAutoBrightnessEnabled) {
            setAutoBrightness(true);
            Log.i(TAG, "Auto-brightness restored");
        }
        mSharedPrefs.edit().remove(KEY_BACKUP_AUTO_BRIGHTNESS).apply();
    }

    private boolean writeHbmNode(boolean enable) {
        String want = enable ? "1" : "0";
        if (!FileUtils.writeLine(Constants.NODE_HBM, want)) {
            Log.w(TAG, "HBM sysfs write failed (enable=" + enable + ")");
            return false;
        }
        String got = FileUtils.readLineTrimmed(Constants.NODE_HBM);
        if (got == null || !want.equals(got)) {
            Log.w(TAG, "HBM node mismatch after write: want=" + want + " got=" + got);
            return false;
        }
        return true;
    }

    private boolean isAutoBrightnessEnabled() {
        try {
            int mode = Settings.System.getIntForUser(
                    mContext.getContentResolver(),
                    Settings.System.SCREEN_BRIGHTNESS_MODE,
                    Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
                    UserHandle.USER_CURRENT);
            return mode == Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC;
        } catch (Exception e) {
            Log.e(TAG, "Failed to get auto-brightness state", e);
            return false;
        }
    }

    private void setAutoBrightness(boolean enabled) {
        Settings.System.putIntForUser(
                mContext.getContentResolver(),
                Settings.System.SCREEN_BRIGHTNESS_MODE,
                enabled ? Settings.System.SCREEN_BRIGHTNESS_MODE_AUTOMATIC
                        : Settings.System.SCREEN_BRIGHTNESS_MODE_MANUAL,
                UserHandle.USER_CURRENT);
    }
}
