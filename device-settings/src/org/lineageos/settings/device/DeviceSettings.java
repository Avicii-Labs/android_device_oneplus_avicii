/*
 * Copyright (C) 2018-2024 crDroid Android Project
 * Copyright (C) 2025 AlphaDroid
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

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.res.Resources;
import android.os.Bundle;
import android.os.UserHandle;
import android.text.TextUtils;
import android.util.Log;
import android.widget.CheckBox;
import android.widget.LinearLayout;
import android.widget.ListView;

import androidx.appcompat.app.AlertDialog;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceGroup;
import androidx.preference.PreferenceManager;
import androidx.preference.SwitchPreferenceCompat;

import com.android.settingslib.widget.SettingsBasePreferenceFragment;

import java.util.Arrays;
import java.util.HashSet;

import org.lineageos.settings.device.display.DcDimmingController;
import org.lineageos.settings.device.display.DisplayModeController;
import org.lineageos.settings.device.display.HbmController;
import org.lineageos.settings.device.display.SunlightBoostController;
import org.lineageos.settings.device.fastcharge.FastChargeController;
import org.lineageos.settings.device.utils.AppPreferencesHelper;
import org.lineageos.settings.device.utils.FileUtils;
import org.lineageos.settings.device.utils.PackageListAdapter.PackageItem;

public class DeviceSettings extends SettingsBasePreferenceFragment
        implements Preference.OnPreferenceChangeListener {
    private static final String TAG = DeviceSettings.class.getSimpleName();

    private static final String KEY_SHOW_HBM_WARNING = "hbm_warning";

    private static final String[] SLIDER_APP_KEYS = {
        Constants.KEY_NOTIF_SLIDER_APP_TOP,
        Constants.KEY_NOTIF_SLIDER_APP_MIDDLE,
        Constants.KEY_NOTIF_SLIDER_APP_BOTTOM
    };

    private SwitchPreferenceCompat mDcDimmingSwitch;
    private SwitchPreferenceCompat mHbmSwitch;
    private SwitchPreferenceCompat mSunlightBoostSwitch;
    private ListPreference mChargingSpeedPref;

    private HbmController mHbmController;
    private DcDimmingController mDcDimmingController;
    private DisplayModeController mDisplayModeController;
    private FastChargeController mFastChargeController;

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        addPreferencesFromResource(R.xml.main);

        mHbmController = HbmController.getInstance(getContext());
        mDcDimmingController = DcDimmingController.getInstance(getContext());
        mDisplayModeController = DisplayModeController.getInstance(getContext());
        mFastChargeController = FastChargeController.getInstance(getContext());

        mDcDimmingSwitch = (SwitchPreferenceCompat) findPreference(Constants.KEY_DC_DIMMING);
        if (mDcDimmingSwitch != null) {
            if (FileUtils.isFileWritable(Constants.NODE_DC_DIMMING)) {
                mDcDimmingSwitch.setEnabled(true);
                mDcDimmingSwitch.setChecked(mDcDimmingController.isDcDimmingEnabled());
                mDcDimmingSwitch.setOnPreferenceChangeListener(this);
            } else {
                removePref(mDcDimmingSwitch);
                mDcDimmingSwitch = null;
            }
        }

        mHbmSwitch = (SwitchPreferenceCompat) findPreference(Constants.KEY_HBM);
        if (mHbmSwitch != null) {
            if (FileUtils.isFileWritable(Constants.NODE_HBM)) {
                mHbmSwitch.setEnabled(true);
                mHbmSwitch.setChecked(mHbmController.isHbmEnabled());
                mHbmSwitch.setOnPreferenceChangeListener(this);
            } else {
                removePref(mHbmSwitch);
                mHbmSwitch = null;
            }
        }

        mSunlightBoostSwitch = (SwitchPreferenceCompat) findPreference(Constants.KEY_SUNLIGHT_BOOST);
        if (mSunlightBoostSwitch != null) {
            if (FileUtils.isFileWritable(Constants.NODE_HBM)) {
                mSunlightBoostSwitch.setOnPreferenceChangeListener(this);
            } else {
                removePref(mSunlightBoostSwitch);
                mSunlightBoostSwitch = null;
            }
        }

        mChargingSpeedPref = (ListPreference) findPreference(Constants.KEY_CHARGING_SPEED);
        if (mChargingSpeedPref != null) {
            if (mFastChargeController.isSupported()) {
                mChargingSpeedPref.setValue(mFastChargeController.getChargingSpeedMode());
                mChargingSpeedPref.setSummary(mChargingSpeedPref.getEntry());
                mChargingSpeedPref.setOnPreferenceChangeListener(this);
            } else {
                mChargingSpeedPref.setEnabled(false);
            }
        }

        syncDisplayModeState();
        initNotificationSliderPreference();
    }

    @Override
    public void onResume() {
        super.onResume();
        syncDisplayModeState();
        if (mChargingSpeedPref != null && mFastChargeController.isSupported()) {
            mChargingSpeedPref.setValue(mFastChargeController.getChargingSpeedMode());
            mChargingSpeedPref.setSummary(mChargingSpeedPref.getEntry());
        }
    }

    private void syncDisplayModeState() {
        if (mDcDimmingSwitch == null || mHbmSwitch == null) {
            return;
        }

        boolean dcEnabled = mDcDimmingController.isDcDimmingEnabled();
        boolean hbmEnabled = mHbmController.isHbmEnabled();

        if (dcEnabled && hbmEnabled) {
            Log.i(TAG, "DC Dimming is enabled, disabling HBM (DC Dimming has priority)");
            mHbmSwitch.setChecked(false);
            mHbmController.disableHbm();
            mDisplayModeController.broadcastStateChange();
            hbmEnabled = false;
        }

        mDcDimmingSwitch.setChecked(dcEnabled);
        mHbmSwitch.setChecked(hbmEnabled);

        mHbmSwitch.setEnabled(!dcEnabled && FileUtils.isFileWritable(Constants.NODE_HBM));
        mDcDimmingSwitch.setEnabled(FileUtils.isFileWritable(Constants.NODE_DC_DIMMING));
    }

    private void initNotificationSliderPreference() {
        ListPreference usagePref = (ListPreference) findPreference(
                Constants.KEY_NOTIF_SLIDER_USAGE);
        if (usagePref == null) {
            return;
        }

        registerPreferenceListener(Constants.KEY_NOTIF_SLIDER_USAGE);
        registerPreferenceListener(Constants.KEY_NOTIF_SLIDER_ACTION_TOP);
        registerPreferenceListener(Constants.KEY_NOTIF_SLIDER_ACTION_MIDDLE);
        registerPreferenceListener(Constants.KEY_NOTIF_SLIDER_ACTION_BOTTOM);

        for (String key : SLIDER_APP_KEYS) {
            Preference pref = findPreference(key);
            if (pref != null) {
                pref.setOnPreferenceClickListener(p -> {
                    showSliderAppSelectionDialog(key);
                    return true;
                });
                updateSliderAppSummary(key);
            }
        }

        String currentUsage = usagePref.getValue();
        if (currentUsage == null) {
            currentUsage = getResources().getString(R.string.config_defaultNotificationSliderUsage);
            usagePref.setValue(currentUsage);
        }
        handleSliderUsageChange(currentUsage);
    }

    private void registerPreferenceListener(String key) {
        Preference p = findPreference(key);
        if (p != null) {
            p.setOnPreferenceChangeListener(this);
        }
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        SharedPreferences sharedPrefs = PreferenceManager.getDefaultSharedPreferences(getContext());

        if (preference == mDcDimmingSwitch) {
            boolean enabled = (Boolean) newValue;
            if (enabled) {
                if (!mDisplayModeController.enableDcDimming()) {
                    return false;
                }
                if (mHbmSwitch != null) {
                    mHbmSwitch.setChecked(false);
                    mHbmSwitch.setEnabled(false);
                }
            } else {
                if (!mDisplayModeController.disableDcDimming()) {
                    return false;
                }
                if (mHbmSwitch != null) {
                    mHbmSwitch.setEnabled(FileUtils.isFileWritable(Constants.NODE_HBM));
                }
            }
            return true;
        } else if (preference == mChargingSpeedPref) {
            String mode = (String) newValue;
            mFastChargeController.setChargingSpeedMode(mode);
            int index = mChargingSpeedPref.findIndexOfValue(mode);
            if (index >= 0) {
                mChargingSpeedPref.setSummary(mChargingSpeedPref.getEntries()[index]);
            }
            return true;
        } else if (preference == mSunlightBoostSwitch) {
            boolean enabled = (Boolean) newValue;
            sharedPrefs.edit().putBoolean(Constants.KEY_SUNLIGHT_BOOST, enabled).commit();
            SunlightBoostController.getInstance(getContext()).updateState();
            return true;
        } else if (preference == mHbmSwitch) {
            boolean enabled = (Boolean) newValue;

            if (enabled && mDcDimmingController.isDcDimmingEnabled()) {
                mHbmSwitch.setChecked(false);
                return false;
            }

            if (enabled && sharedPrefs.getBoolean(KEY_SHOW_HBM_WARNING, true)) {
                showHbmWarningDialog();
                return false;
            } else {
                if (enabled) {
                    if (!mDisplayModeController.enableHbm()) {
                        mHbmSwitch.setChecked(false);
                        return false;
                    }
                } else {
                    if (!mDisplayModeController.disableHbm()) {
                        mHbmSwitch.setChecked(true);
                        return false;
                    }
                }
            }
            return true;
        }

        String key = preference.getKey();
        switch (key) {
            case Constants.KEY_NOTIF_SLIDER_USAGE:
                return handleSliderUsageChange((String) newValue) &&
                        handleSliderUsageDefaultsChange((String) newValue) &&
                        notifySliderUsageChange((String) newValue);
            case Constants.KEY_NOTIF_SLIDER_ACTION_TOP:
                return notifySliderActionChange(0, (String) newValue);
            case Constants.KEY_NOTIF_SLIDER_ACTION_MIDDLE:
                return notifySliderActionChange(1, (String) newValue);
            case Constants.KEY_NOTIF_SLIDER_ACTION_BOTTOM:
                return notifySliderActionChange(2, (String) newValue);
            default:
                break;
        }

        String node = Constants.sBooleanNodePreferenceMap.get(key);
        if (!TextUtils.isEmpty(node) && FileUtils.isFileWritable(node)) {
            Boolean value = (Boolean) newValue;
            FileUtils.writeLine(node, value ? "1" : "0");
            return true;
        }
        node = Constants.sStringNodePreferenceMap.get(key);
        if (!TextUtils.isEmpty(node) && FileUtils.isFileWritable(node)) {
            FileUtils.writeLine(node, (String) newValue);
            return true;
        }

        return false;
    }

    private void showHbmWarningDialog() {
        LinearLayout container = new LinearLayout(getActivity());
        container.setOrientation(LinearLayout.VERTICAL);

        CheckBox dontShowAgain = new CheckBox(getActivity());
        dontShowAgain.setText(R.string.hbm_warning_dont_show_again);

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        params.setMargins(48, 12, 0, 12);
        dontShowAgain.setLayoutParams(params);

        container.addView(dontShowAgain);

        new AlertDialog.Builder(getActivity())
                .setTitle(R.string.hbm_warning_title)
                .setIcon(android.R.drawable.ic_dialog_alert)
                .setMessage(R.string.hbm_warning_summary)
                .setView(container)
                .setPositiveButton(R.string.hbm_btn_enable, (dialog, which) -> {
                    if (dontShowAgain.isChecked()) {
                        SharedPreferences sharedPrefs =
                                PreferenceManager.getDefaultSharedPreferences(getContext());
                        sharedPrefs.edit().putBoolean(KEY_SHOW_HBM_WARNING, false).apply();
                    }
                    if (mDisplayModeController.enableHbm()) {
                        if (mHbmSwitch != null) mHbmSwitch.setChecked(true);
                    } else {
                        if (mHbmSwitch != null) mHbmSwitch.setChecked(false);
                    }
                })
                .setNegativeButton(android.R.string.cancel, (dialog, which) -> {
                    if (mHbmSwitch != null) mHbmSwitch.setChecked(false);
                })
                .setCancelable(false)
                .show();
    }

    @Override
    public void addPreferencesFromResource(int preferencesResId) {
        super.addPreferencesFromResource(preferencesResId);
        for (String pref : Constants.sBooleanNodePreferenceMap.keySet()) {
            SwitchPreferenceCompat b = (SwitchPreferenceCompat) findPreference(pref);
            if (b == null) continue;
            String node = Constants.sBooleanNodePreferenceMap.get(pref);
            if (FileUtils.isFileReadable(node) && FileUtils.isFileWritable(node)) {
                String curNodeValue = FileUtils.readLineTrimmed(node);
                b.setChecked("1".equals(curNodeValue));
                b.setOnPreferenceChangeListener(this);
            } else {
                removePref(b);
            }
        }
        for (String pref : Constants.sStringNodePreferenceMap.keySet()) {
            ListPreference l = (ListPreference) findPreference(pref);
            if (l == null) continue;
            String node = Constants.sStringNodePreferenceMap.get(pref);
            if (FileUtils.isFileReadable(node) && FileUtils.isFileWritable(node)) {
                l.setValue(FileUtils.readLineTrimmed(node));
                l.setOnPreferenceChangeListener(this);
            } else {
                removePref(l);
            }
        }
    }

    private void removePref(Preference pref) {
        PreferenceGroup parent = pref.getParent();
        if (parent == null) {
            return;
        }
        parent.removePreference(pref);
        if (parent.getPreferenceCount() == 0) {
            removePref(parent);
        }
    }

    private boolean handleSliderUsageChange(String newValue) {
        if (newValue == null) return false;
        updateSliderRowVisibility(newValue);
        switch (newValue) {
            case Constants.NOTIF_SLIDER_FOR_NOTIFICATION:
                return updateSliderActions(
                        R.array.notification_slider_mode_entries,
                        R.array.notification_slider_mode_entry_values);
            case Constants.NOTIF_SLIDER_FOR_FLASHLIGHT:
                return updateSliderActions(
                        R.array.notification_slider_flashlight_entries,
                        R.array.notification_slider_flashlight_entry_values);
            case Constants.NOTIF_SLIDER_FOR_BRIGHTNESS:
                return updateSliderActions(
                        R.array.notification_slider_brightness_entries,
                        R.array.notification_slider_brightness_entry_values);
            case Constants.NOTIF_SLIDER_FOR_ROTATION:
                return updateSliderActions(
                        R.array.notification_slider_rotation_entries,
                        R.array.notification_slider_rotation_entry_values);
            case Constants.NOTIF_SLIDER_FOR_RINGER:
                return updateSliderActions(
                        R.array.notification_slider_ringer_entries,
                        R.array.notification_slider_ringer_entry_values);
            case Constants.NOTIF_SLIDER_FOR_NOTIFICATION_RINGER:
                return updateSliderActions(
                        R.array.notification_ringer_slider_mode_entries,
                        R.array.notification_ringer_slider_mode_entry_values);
            case Constants.NOTIF_SLIDER_FOR_APPLAUNCH:
                return updateSliderActions(
                        R.array.notification_slider_applaunch_entries,
                        R.array.notification_slider_applaunch_entry_values);
            default:
                return false;
        }
    }

    private void updateSliderRowVisibility(String usage) {
        boolean appMode = Constants.NOTIF_SLIDER_FOR_APPLAUNCH.equals(usage);

        setPrefVisible(Constants.KEY_NOTIF_SLIDER_ACTION_TOP, !appMode);
        setPrefVisible(Constants.KEY_NOTIF_SLIDER_ACTION_MIDDLE, !appMode);
        setPrefVisible(Constants.KEY_NOTIF_SLIDER_ACTION_BOTTOM, !appMode);

        for (String key : SLIDER_APP_KEYS) {
            setPrefVisible(key, appMode);
        }
    }

    private void setPrefVisible(String key, boolean visible) {
        Preference pref = findPreference(key);
        if (pref != null) {
            pref.setVisible(visible);
        }
    }

    private void updateSliderAppSummary(String key) {
        Preference pref = findPreference(key);
        if (pref == null) {
            return;
        }
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getContext());
        String pkg = prefs.getString(key, "");
        if (TextUtils.isEmpty(pkg)) {
            pref.setSummary(R.string.notification_slider_app_none);
            return;
        }
        PackageManager pm = getContext().getPackageManager();
        try {
            pref.setSummary(pm.getApplicationInfo(pkg, 0).loadLabel(pm));
        } catch (PackageManager.NameNotFoundException e) {
            pref.setSummary(R.string.notification_slider_app_none);
        }
    }

    private void showSliderAppSelectionDialog(String key) {
        if (getActivity() == null || getActivity().isFinishing()) {
            return;
        }

        final ListView list = new ListView(getActivity());
        HashSet<String> excludedPackages = new HashSet<>();
        excludedPackages.add(getContext().getPackageName());
        AppPreferencesHelper.setupPackageListAdapter(list, excludedPackages, getContext());

        final Dialog dialog = new AlertDialog.Builder(getActivity())
                .setTitle(R.string.notification_slider_app_dialog_title)
                .setView(list)
                .setNeutralButton(R.string.notification_slider_app_clear,
                        (d, which) -> setSliderApp(key, ""))
                .setNegativeButton(android.R.string.cancel, null)
                .create();

        list.setOnItemClickListener((parent, view, position, id) -> {
            PackageItem info = (PackageItem) parent.getItemAtPosition(position);
            setSliderApp(key, info.packageName);
            dialog.dismiss();
        });

        dialog.show();
    }

    private void setSliderApp(String key, String packageName) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(getContext());
        prefs.edit().putString(key, packageName).commit();
        updateSliderAppSummary(key);

        ListPreference usagePref = (ListPreference) findPreference(
                Constants.KEY_NOTIF_SLIDER_USAGE);
        if (usagePref != null && usagePref.getValue() != null) {
            sendUpdateBroadcast(getActivity().getApplicationContext(),
                    Integer.parseInt(usagePref.getValue()), getCurrentSliderActions());
        }
    }

    private boolean handleSliderUsageDefaultsChange(String newValue) {
        int defaultsResId = getDefaultResIdForUsage(newValue);
        if (defaultsResId == 0) {
            return false;
        }
        return updateSliderActionDefaults(defaultsResId);
    }

    private boolean updateSliderActions(int entriesResId, int entryValuesResId) {
        String[] entries = getResources().getStringArray(entriesResId);
        String[] entryValues = getResources().getStringArray(entryValuesResId);
        return updateSliderPreference(Constants.KEY_NOTIF_SLIDER_ACTION_TOP,
                entries, entryValues) &&
            updateSliderPreference(Constants.KEY_NOTIF_SLIDER_ACTION_MIDDLE,
                    entries, entryValues) &&
            updateSliderPreference(Constants.KEY_NOTIF_SLIDER_ACTION_BOTTOM,
                    entries, entryValues);
    }

    private boolean updateSliderActionDefaults(int defaultsResId) {
        String[] defaults = getResources().getStringArray(defaultsResId);
        if (defaults.length != 3) {
            return false;
        }

        return updateSliderPreferenceValue(Constants.KEY_NOTIF_SLIDER_ACTION_TOP,
                defaults[0]) &&
            updateSliderPreferenceValue(Constants.KEY_NOTIF_SLIDER_ACTION_MIDDLE,
                    defaults[1]) &&
            updateSliderPreferenceValue(Constants.KEY_NOTIF_SLIDER_ACTION_BOTTOM,
                    defaults[2]);
    }

    private boolean updateSliderPreference(CharSequence key,
            String[] entries, String[] entryValues) {
        ListPreference pref = (ListPreference) findPreference(key);
        if (pref == null) {
            return false;
        }
        pref.setEntries(entries);
        pref.setEntryValues(entryValues);
        return true;
    }

    private boolean updateSliderPreferenceValue(CharSequence key,
            String value) {
        ListPreference pref = (ListPreference) findPreference(key);
        if (pref == null) {
            return false;
        }
        pref.setValue(value);
        return true;
    }

    private int[] getCurrentSliderActions() {
        int[] actions = new int[3];
        ListPreference p;

        p = (ListPreference) findPreference(
                Constants.KEY_NOTIF_SLIDER_ACTION_TOP);
        actions[0] = p != null && p.getValue() != null ? Integer.parseInt(p.getValue()) : 0;

        p = (ListPreference) findPreference(
                Constants.KEY_NOTIF_SLIDER_ACTION_MIDDLE);
        actions[1] = p != null && p.getValue() != null ? Integer.parseInt(p.getValue()) : 0;

        p = (ListPreference) findPreference(
                Constants.KEY_NOTIF_SLIDER_ACTION_BOTTOM);
        actions[2] = p != null && p.getValue() != null ? Integer.parseInt(p.getValue()) : 0;

        return actions;
    }

    private boolean notifySliderUsageChange(String usage) {
        sendUpdateBroadcast(getActivity().getApplicationContext(), Integer.parseInt(usage),
                getCurrentSliderActions());
        return true;
    }

    private boolean notifySliderActionChange(int index, String value) {
        ListPreference p = (ListPreference) findPreference(
                Constants.KEY_NOTIF_SLIDER_USAGE);
        if (p == null || p.getValue() == null) return false;
        int usage = Integer.parseInt(p.getValue());

        int[] actions = getCurrentSliderActions();
        actions[index] = Integer.parseInt(value);

        sendUpdateBroadcast(getActivity().getApplicationContext(), usage, actions);
        return true;
    }

    public static void sendUpdateBroadcast(Context context,
            int usage, int[] actions) {
        Intent intent = new Intent(Constants.ACTION_UPDATE_SLIDER_SETTINGS);
        intent.putExtra(Constants.EXTRA_SLIDER_USAGE, usage);
        intent.putExtra(Constants.EXTRA_SLIDER_ACTIONS, actions);
        intent.putExtra(Constants.EXTRA_SLIDER_APPS, getSliderApps(context));
        intent.setFlags(Intent.FLAG_RECEIVER_REGISTERED_ONLY);
        context.sendBroadcastAsUser(intent, UserHandle.CURRENT);
        if (Constants.DEBUG) {
            Log.i(TAG, "update slider usage " + usage + " with actions: " +
                    Arrays.toString(actions));
        }
    }

    private static String[] getSliderApps(Context context) {
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);
        return new String[] {
            prefs.getString(Constants.KEY_NOTIF_SLIDER_APP_TOP, ""),
            prefs.getString(Constants.KEY_NOTIF_SLIDER_APP_MIDDLE, ""),
            prefs.getString(Constants.KEY_NOTIF_SLIDER_APP_BOTTOM, "")
        };
    }

    public static void restoreSliderStates(Context context) {
        Resources res = context.getResources();
        SharedPreferences prefs = PreferenceManager.getDefaultSharedPreferences(context);

        String usage = prefs.getString(Constants.KEY_NOTIF_SLIDER_USAGE,
                res.getString(R.string.config_defaultNotificationSliderUsage));

        int defaultsResId = getDefaultResIdForUsage(usage);
        if (defaultsResId == 0) {
            return;
        }

        String[] defaults = res.getStringArray(defaultsResId);
        if (defaults.length != 3) {
            return;
        }

        String actionTop = prefs.getString(
                Constants.KEY_NOTIF_SLIDER_ACTION_TOP, defaults[0]);

        String actionMiddle = prefs.getString(
                Constants.KEY_NOTIF_SLIDER_ACTION_MIDDLE, defaults[1]);

        String actionBottom = prefs.getString(
                Constants.KEY_NOTIF_SLIDER_ACTION_BOTTOM, defaults[2]);

        prefs.edit()
            .putString(Constants.KEY_NOTIF_SLIDER_USAGE, usage)
            .putString(Constants.KEY_NOTIF_SLIDER_ACTION_TOP, actionTop)
            .putString(Constants.KEY_NOTIF_SLIDER_ACTION_MIDDLE, actionMiddle)
            .putString(Constants.KEY_NOTIF_SLIDER_ACTION_BOTTOM, actionBottom)
            .commit();

        sendUpdateBroadcast(context, Integer.parseInt(usage), new int[] {
            Integer.parseInt(actionTop),
            Integer.parseInt(actionMiddle),
            Integer.parseInt(actionBottom)
        });
    }

    private static int getDefaultResIdForUsage(String usage) {
        if (usage == null) return 0;
        switch (usage) {
            case Constants.NOTIF_SLIDER_FOR_NOTIFICATION:
                return R.array.config_defaultSliderActionsForNotification;
            case Constants.NOTIF_SLIDER_FOR_FLASHLIGHT:
                return R.array.config_defaultSliderActionsForFlashlight;
            case Constants.NOTIF_SLIDER_FOR_BRIGHTNESS:
                return R.array.config_defaultSliderActionsForBrightness;
            case Constants.NOTIF_SLIDER_FOR_ROTATION:
                return R.array.config_defaultSliderActionsForRotation;
            case Constants.NOTIF_SLIDER_FOR_RINGER:
                return R.array.config_defaultSliderActionsForRinger;
            case Constants.NOTIF_SLIDER_FOR_NOTIFICATION_RINGER:
                return R.array.config_defaultSliderActionsForNotificationRinger;
            case Constants.NOTIF_SLIDER_FOR_APPLAUNCH:
                return R.array.config_defaultSliderActionsForApplaunch;
            default:
                return 0;
        }
    }
}
