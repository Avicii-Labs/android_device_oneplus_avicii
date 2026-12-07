/*
 * SPDX-FileCopyrightText: 2025 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package org.lineageos.settings.device.display;

import android.graphics.drawable.Icon;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.util.Log;

import org.lineageos.settings.device.Constants;
import org.lineageos.settings.device.R;

public class HbmTile extends TileService {
    private static final String TAG = "HbmTile";

    private DisplayModeController mController;

    @Override
    public void onCreate() {
        super.onCreate();
        mController = DisplayModeController.getInstance(this);
    }

    @Override
    public void onStartListening() {
        super.onStartListening();
        updateTile();
    }

    @Override
    public void onClick() {
        boolean currentState = mController.isHbmEnabled();
        boolean dcEnabled = mController.isDcDimmingEnabled();

        if (!currentState && dcEnabled) {
            if (Constants.DEBUG) Log.w(TAG, "Cannot enable HBM: DC Dimming active");
            updateTile();
            return;
        }

        boolean targetState = !currentState;
        updateTileImmediate(targetState, dcEnabled);

        final boolean turningOff = currentState;
        new Thread(() -> {
            boolean success = turningOff
                    ? mController.disableHbm()
                    : mController.enableHbm();
            getMainExecutor().execute(() -> {
                if (!success) {
                    Log.w(TAG, "HBM toggle failed, reverting tile state");
                } else if (Constants.DEBUG) {
                    Log.i(TAG, "HBM toggled to: " + targetState);
                }
                updateTile();
            });
        }, "HbmTile-toggle").start();
    }

    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) return;

        boolean hbmEnabled = mController.isHbmEnabled();
        boolean dcEnabled = mController.isDcDimmingEnabled();

        if (dcEnabled) {
            tile.setState(Tile.STATE_UNAVAILABLE);
            tile.setSubtitle(getString(R.string.hbm_unavailable_dc_active));
        } else {
            tile.setState(hbmEnabled ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
            tile.setSubtitle(hbmEnabled ? getString(R.string.on) : getString(R.string.off));
        }

        tile.setLabel(getString(R.string.hbm_title));
        tile.setContentDescription(getString(R.string.hbm_summary));
        tile.setIcon(Icon.createWithResource(this, R.drawable.ic_hbm));
        tile.updateTile();
    }

    private void updateTileImmediate(boolean targetHbmState, boolean dcEnabled) {
        Tile tile = getQsTile();
        if (tile == null) return;

        if (dcEnabled) {
            tile.setState(Tile.STATE_UNAVAILABLE);
            tile.setSubtitle(getString(R.string.hbm_unavailable_dc_active));
        } else {
            tile.setState(targetHbmState ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
            tile.setSubtitle(targetHbmState ? getString(R.string.on) : getString(R.string.off));
        }

        tile.setLabel(getString(R.string.hbm_title));
        tile.setContentDescription(getString(R.string.hbm_summary));
        tile.setIcon(Icon.createWithResource(this, R.drawable.ic_hbm));
        tile.updateTile();
    }
}
