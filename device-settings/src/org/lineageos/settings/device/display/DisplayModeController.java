/*
 * SPDX-FileCopyrightText: 2025 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.settings.device.display;

import android.content.ComponentName;
import android.content.Context;
import android.service.quicksettings.TileService;
import android.util.Log;

import org.lineageos.settings.device.Constants;

public class DisplayModeController {
    private static final String TAG = "DisplayModeController";

    private static DisplayModeController sInstance;
    private final Context mContext;
    private final HbmController mHbmController;
    private final DcDimmingController mDcDimmingController;

    public static synchronized DisplayModeController getInstance(Context context) {
        if (sInstance == null) {
            sInstance = new DisplayModeController(context.getApplicationContext());
        }
        return sInstance;
    }

    private DisplayModeController(Context context) {
        mContext = context;
        mHbmController = HbmController.getInstance(context);
        mDcDimmingController = DcDimmingController.getInstance(context);
    }

    public boolean isHbmEnabled() {
        return mHbmController.isHbmEnabled();
    }

    public boolean isDcDimmingEnabled() {
        return mDcDimmingController.isDcDimmingEnabled();
    }

    public boolean canEnableHbm() {
        return !mDcDimmingController.isDcDimmingEnabled();
    }

    public synchronized boolean enableHbm() {
        if (!canEnableHbm()) {
            if (Constants.DEBUG) Log.w(TAG, "Cannot enable HBM: DC Dimming is active");
            return false;
        }
        return mHbmController.enableHbm();
    }

    public synchronized boolean disableHbm() {
        return mHbmController.disableHbm();
    }

    public synchronized boolean enableDcDimming() {
        boolean success = mDcDimmingController.enableDcDimming();
        if (success) {
            requestTileListening(HbmTile.class);
        }
        return success;
    }

    public synchronized boolean disableDcDimming() {
        boolean success = mDcDimmingController.disableDcDimming();
        if (success) {
            requestTileListening(HbmTile.class);
        }
        return success;
    }

    public void requestTileListening(Class<? extends TileService> tileClass) {
        try {
            TileService.requestListeningState(mContext,
                    new ComponentName(mContext, tileClass));
        } catch (Exception e) {
            Log.w(TAG, "requestListeningState failed for " + tileClass.getSimpleName(), e);
        }
    }

    public void broadcastStateChange() {
        requestTileListening(HbmTile.class);
        requestTileListening(DcDimmingTile.class);
    }
}
