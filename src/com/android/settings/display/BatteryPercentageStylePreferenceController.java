/*
 * Copyright (C) 2026 FundamentalOS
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

package com.android.settings.display;

import static android.provider.Settings.System.SHOW_BATTERY_PERCENT;
import static android.provider.Settings.System.STATUS_BAR_BATTERY_PERCENT_STYLE;

import android.app.admin.DevicePolicyManager;
import android.app.settings.SettingsEnums;
import android.content.ContentResolver;
import android.content.Context;
import android.provider.Settings;

import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.internal.R;
import com.android.settings.RestrictedListPreference;
import com.android.settings.Utils;
import com.android.settings.core.BasePreferenceController;
import com.android.settings.core.PreferenceControllerMixin;
import com.android.settings.overlay.FeatureFactory;

/**
 * Whether the status bar shows the battery percentage, and where. It is one list, but two settings:
 * SHOW_BATTERY_PERCENT stays the switch, so everything else that reads or writes it still works.
 */
public class BatteryPercentageStylePreferenceController extends BasePreferenceController implements
        PreferenceControllerMixin, Preference.OnPreferenceChangeListener {

    static final String VALUE_OFF = "off";
    static final String VALUE_INSIDE = "inside";
    static final String VALUE_AFTER = "after";

    private static final int STYLE_AFTER = 0;
    private static final int STYLE_INSIDE = 1;

    public BatteryPercentageStylePreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        if (!Utils.isBatteryPresent(mContext)) {
            onPreferenceChange(null /* preference */, VALUE_OFF);
        }
    }

    @Override
    public int getAvailabilityStatus() {
        if (!Utils.isBatteryPresent(mContext)) {
            return CONDITIONALLY_UNAVAILABLE;
        }
        return mContext.getResources().getBoolean(
                R.bool.config_battery_percentage_setting_available) ? AVAILABLE
                : UNSUPPORTED_ON_DEVICE;
    }

    @Override
    public void updateState(Preference preference) {
        ((ListPreference) preference).setValue(getValue());

        if (android.app.Flags.statusBarSettings()
                && preference instanceof RestrictedListPreference restrictedPreference) {
            restrictedPreference.setDisabledByAdmin(Utils.checkIfLockTaskFeatureDisabled(
                    mContext,
                    DevicePolicyManager.LOCK_TASK_FEATURE_SYSTEM_INFO,
                    mContext.getUserId()));
        }
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        final ContentResolver resolver = mContext.getContentResolver();
        final boolean show = !VALUE_OFF.equals(newValue);
        if (show) {
            // First, so that the percentage does not appear in the old place for a moment
            Settings.System.putInt(resolver, STATUS_BAR_BATTERY_PERCENT_STYLE,
                    VALUE_INSIDE.equals(newValue) ? STYLE_INSIDE : STYLE_AFTER);
        }
        Settings.System.putInt(resolver, SHOW_BATTERY_PERCENT, show ? 1 : 0);
        FeatureFactory.getFeatureFactory().getMetricsFeatureProvider()
                .action(mContext, SettingsEnums.OPEN_BATTERY_PERCENTAGE, show);
        return true;
    }

    private String getValue() {
        final ContentResolver resolver = mContext.getContentResolver();
        final boolean showByDefault = mContext.getResources().getBoolean(
                R.bool.config_defaultBatteryPercentageSetting);
        if (Settings.System.getInt(resolver, SHOW_BATTERY_PERCENT, showByDefault ? 1 : 0) == 0) {
            return VALUE_OFF;
        }
        return Settings.System.getInt(resolver, STATUS_BAR_BATTERY_PERCENT_STYLE, STYLE_AFTER)
                == STYLE_INSIDE ? VALUE_INSIDE : VALUE_AFTER;
    }
}
