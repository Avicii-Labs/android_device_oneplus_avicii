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

public class DcDimmingTile extends TileService {
    private static final String TAG = "DcDimmingTile";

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
        boolean currentState = mController.isDcDimmingEnabled();
        boolean targetState = !currentState;
        updateTileImmediate(targetState);

        final boolean turningOff = currentState;
        new Thread(() -> {
            boolean success = turningOff
                    ? mController.disableDcDimming()
                    : mController.enableDcDimming();
            getMainExecutor().execute(() -> {
                if (!success) {
                    Log.w(TAG, "DC Dimming toggle failed, reverting tile state");
                } else if (Constants.DEBUG) {
                    Log.i(TAG, "DC Dimming toggled to: " + targetState);
                }
                updateTile();
            });
        }, "DcDimmingTile-toggle").start();
    }

    private void updateTile() {
        Tile tile = getQsTile();
        if (tile == null) return;

        boolean enabled = mController.isDcDimmingEnabled();
        tile.setState(enabled ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setSubtitle(enabled ? getString(R.string.on) : getString(R.string.off));
        tile.setLabel(getString(R.string.dc_dimming_title));
        tile.setContentDescription(getString(R.string.dc_dimming_summary));
        tile.setIcon(Icon.createWithResource(this, R.drawable.ic_dc_dimming));
        tile.updateTile();
    }

    private void updateTileImmediate(boolean targetState) {
        Tile tile = getQsTile();
        if (tile == null) return;

        tile.setState(targetState ? Tile.STATE_ACTIVE : Tile.STATE_INACTIVE);
        tile.setSubtitle(targetState ? getString(R.string.on) : getString(R.string.off));
        tile.setLabel(getString(R.string.dc_dimming_title));
        tile.setContentDescription(getString(R.string.dc_dimming_summary));
        tile.setIcon(Icon.createWithResource(this, R.drawable.ic_dc_dimming));
        tile.updateTile();
    }
}
