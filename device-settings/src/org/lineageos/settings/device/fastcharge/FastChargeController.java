/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.device.fastcharge;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.util.Log;

import androidx.preference.PreferenceManager;

import org.lineageos.settings.device.Constants;
import org.lineageos.settings.device.utils.FileUtils;

public class FastChargeController {

    private static final String TAG = "FastChargeController";

    private static FastChargeController sInstance;

    private final Context mContext;
    private final Object mLock = new Object();

    public static synchronized FastChargeController getInstance(Context context) {
        if (sInstance == null) {
            sInstance = new FastChargeController(context.getApplicationContext());
        }
        return sInstance;
    }

    private FastChargeController(Context context) {
        mContext = context;
    }

    public boolean isSupported() {
        return FileUtils.isFileWritable(Constants.NODE_FAST_CHARGING);
    }

    public String getChargingSpeedMode() {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(mContext);
        if (prefs.contains(Constants.KEY_CHARGING_SPEED)) {
            return prefs.getString(Constants.KEY_CHARGING_SPEED, Constants.CHARGING_SPEED_DEFAULT);
        }
        if (prefs.getBoolean(Constants.KEY_NIGHT_CHARGING, false)) {
            return Constants.CHARGING_SPEED_NIGHT;
        }
        return Constants.CHARGING_SPEED_DEFAULT;
    }

    public void setChargingSpeedMode(String mode) {
        synchronized (mLock) {
            PreferenceManager.getDefaultSharedPreferences(mContext)
                    .edit()
                    .putString(Constants.KEY_CHARGING_SPEED, mode)
                    .commit();
            apply();
            notifyModeChanged();
        }
    }

    public void restore() {
        synchronized (mLock) {
            apply();
        }
    }

    private void apply() {
        if (!isSupported()) {
            if (Constants.DEBUG) Log.w(TAG, "cool_down not writable, skipping");
            return;
        }

        final String value;
        switch (getChargingSpeedMode()) {
            case Constants.CHARGING_SPEED_FAST:
                value = Constants.COOL_DOWN_UNLIMITED;
                break;
            case Constants.CHARGING_SPEED_NIGHT:
                value = Constants.COOL_DOWN_NIGHT;
                break;
            case Constants.CHARGING_SPEED_DEFAULT:
            default:
                value = Constants.COOL_DOWN_STANDARD;
                break;
        }

        FileUtils.writeLine(Constants.NODE_FAST_CHARGING, value);

        if (Constants.DEBUG) {
            Log.i(TAG, "cool_down=" + value
                    + " readback=" + FileUtils.readLineTrimmed(Constants.NODE_FAST_CHARGING));
        }
    }

    private void notifyModeChanged() {
        Intent intent = new Intent(Constants.ACTION_CHARGING_SPEED_CHANGED);
        intent.setPackage(mContext.getPackageName());
        mContext.sendBroadcast(intent);
    }
}
