/*
 * SPDX-FileCopyrightText: 2025 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package org.lineageos.settings.device;

import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.IBinder;
import android.text.TextUtils;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.preference.PreferenceManager;

import java.util.Map;

import org.lineageos.settings.device.bypasschrg.BypassChargingController;
import org.lineageos.settings.device.bypasschrg.BypassChargingManager;
import org.lineageos.settings.device.display.DcDimmingController;
import org.lineageos.settings.device.display.DisplayModeController;
import org.lineageos.settings.device.display.HbmController;
import org.lineageos.settings.device.display.SunlightBoostController;
import org.lineageos.settings.device.fastcharge.FastChargeController;
import org.lineageos.settings.device.gamebar.GameBar;
import org.lineageos.settings.device.gamebar.GameBarMonitorService;
import org.lineageos.settings.device.utils.FileUtils;

public class DeviceSettingsService extends Service {
    private static final String TAG = "DeviceSettingsService";

    private BroadcastReceiver mReceiver;

    @Override
    public void onCreate() {
        super.onCreate();
        if (Constants.DEBUG) Log.i(TAG, "Service created");

        initializeSubsystems();
        registerReceivers();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (Constants.DEBUG) Log.i(TAG, "Service started");
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        if (Constants.DEBUG) Log.i(TAG, "Service destroyed");
        unregisterReceivers();
        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void initializeSubsystems() {
        initializeBypassCharging();
        initializeFastCharging();
        initializeDcDimming();
        initializeSunlightBoost();
        initializeTouchNodes();
        initializeGameBar();
    }

    private void initializeSunlightBoost() {
        try {
            SunlightBoostController.getInstance(this).init();
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize SunlightBoost", e);
        }
    }

    private void initializeBypassCharging() {
        try {
            BypassChargingController controller = BypassChargingController.getInstance(this);
            controller.reconcileHardwareState();
            BypassChargingManager.notifyStateChanged(this, controller.getState());
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize BypassCharging", e);
        }
    }

    private void initializeFastCharging() {
        try {
            FastChargeController.getInstance(this).restore();
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize FastCharging", e);
        }
    }

    private void initializeDcDimming() {
        try {
            DcDimmingController.getInstance(this).restoreDcDimmingSetting();
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize DC Dimming", e);
        }
    }

    private void initializeTouchNodes() {
        try {
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
            for (Map.Entry<String, String> entry : Constants.sBooleanNodePreferenceMap.entrySet()) {
                String key = entry.getKey();
                String node = entry.getValue();
                if (prefs.contains(key) && FileUtils.isFileWritable(node)) {
                    boolean enabled = prefs.getBoolean(key, false);
                    FileUtils.writeLine(node, enabled ? "1" : "0");
                }
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to restore touchpanel nodes", e);
        }
    }

    private void initializeGameBar() {
        try {
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
            boolean masterEnabled = prefs.getBoolean("game_bar_enable", false);
            boolean hasAutoApps = !TextUtils.isEmpty(
                    prefs.getString(Constants.KEY_GAMEBAR_AUTO_APPS, ""));

            if (masterEnabled) {
                GameBar.getInstance(this).applyPreferences();
                GameBar.getInstance(this).show();
            }

            if (masterEnabled || hasAutoApps) {
                GameBarMonitorService.notifyStateChanged(this);
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to initialize GameBar", e);
        }
    }

    private void registerReceivers() {
        if (mReceiver != null) return;

        mReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null || intent.getAction() == null) return;

                switch (intent.getAction()) {
                    case Intent.ACTION_SCREEN_OFF:
                        handleScreenOff();
                        break;
                    case Intent.ACTION_SCREEN_ON:
                        handleScreenOn();
                        break;
                    case Intent.ACTION_POWER_CONNECTED:
                        handlePowerConnected();
                        break;
                    case Intent.ACTION_POWER_DISCONNECTED:
                        handlePowerDisconnected();
                        break;
                }
            }
        };

        IntentFilter filter = new IntentFilter();
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        filter.addAction(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_POWER_CONNECTED);
        filter.addAction(Intent.ACTION_POWER_DISCONNECTED);

        try {
            registerReceiver(mReceiver, filter);
        } catch (Exception e) {
            Log.e(TAG, "Failed to register receivers", e);
            mReceiver = null;
        }
    }

    private void unregisterReceivers() {
        if (mReceiver != null) {
            try {
                unregisterReceiver(mReceiver);
            } catch (Exception ignored) {}
            mReceiver = null;
        }
    }

    private void handleScreenOff() {
        try {
            GameBar.getInstance(this).hide();
            Intent svc = new Intent(this, GameBarMonitorService.class);
            stopService(svc);
        } catch (Exception e) {
            Log.e(TAG, "Failed to stop GameBar on screen off", e);
        }
    }

    private void handleScreenOn() {
        try {
            HbmController.getInstance(this).syncState();
            DisplayModeController.getInstance(this).broadcastStateChange();
        } catch (Exception e) {
            Log.e(TAG, "Failed to sync HBM state on screen on", e);
        }

        try {
            SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(this);
            boolean masterEnabled = prefs.getBoolean("game_bar_enable", false);
            boolean hasAutoApps = !TextUtils.isEmpty(
                    prefs.getString(Constants.KEY_GAMEBAR_AUTO_APPS, ""));

            if (masterEnabled || hasAutoApps) {
                GameBarMonitorService.notifyStateChanged(this);
            }
        } catch (Exception e) {
            Log.e(TAG, "Failed to restart GameBar on screen on", e);
        }
    }

    private void handlePowerConnected() {
        try {
            BypassChargingController.getInstance(this).handlePowerConnected();
        } catch (Exception e) {
            Log.e(TAG, "Failed to handle power connected", e);
        }

        try {
            FastChargeController.getInstance(this).restore();
        } catch (Exception e) {
            Log.e(TAG, "Failed to restore charging speed on connect", e);
        }
    }

    private void handlePowerDisconnected() {
        try {
            BypassChargingController.getInstance(this).handlePowerDisconnected();
        } catch (Exception e) {
            Log.e(TAG, "Failed to handle power disconnected", e);
        }

        try {
            FastChargeController.getInstance(this).restore();
        } catch (Exception e) {
            Log.e(TAG, "Failed to restore charging speed on disconnect", e);
        }
    }
}
