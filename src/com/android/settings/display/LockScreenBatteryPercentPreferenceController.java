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

import static android.provider.Settings.System.LOCK_SCREEN_BATTERY_PERCENT;

import android.app.admin.DevicePolicyManager;
import android.content.Context;
import android.provider.Settings;

import androidx.preference.ListPreference;
import androidx.preference.Preference;

import com.android.internal.R;
import com.android.settings.RestrictedListPreference;
import com.android.settings.Utils;
import com.android.settings.core.BasePreferenceController;

/** When the lock screen shows the battery percentage: never, while charging, or always. */
public class LockScreenBatteryPercentPreferenceController extends BasePreferenceController
        implements Preference.OnPreferenceChangeListener {

    private static final int NEVER = 0;

    public LockScreenBatteryPercentPreferenceController(Context context, String preferenceKey) {
        super(context, preferenceKey);
    }

    @Override
    public int getAvailabilityStatus() {
        if (!Utils.isBatteryPresent(mContext)) {
            return CONDITIONALLY_UNAVAILABLE;
        }
        return mContext.getResources().getBoolean(
                R.bool.config_battery_percentage_setting_available)
                ? AVAILABLE
                : UNSUPPORTED_ON_DEVICE;
    }

    @Override
    public void updateState(Preference preference) {
        super.updateState(preference);
        ((ListPreference) preference).setValue(Integer.toString(Settings.System.getInt(
                mContext.getContentResolver(), LOCK_SCREEN_BATTERY_PERCENT, NEVER)));
        if (preference instanceof RestrictedListPreference restricted) {
            restricted.setDisabledByAdmin(
                    Utils.checkIfLockTaskFeatureDisabled(
                            mContext,
                            DevicePolicyManager.LOCK_TASK_FEATURE_SYSTEM_INFO,
                            mContext.getUserId()));
        }
    }

    @Override
    public boolean onPreferenceChange(Preference preference, Object newValue) {
        return Settings.System.putInt(
                mContext.getContentResolver(),
                LOCK_SCREEN_BATTERY_PERCENT,
                Integer.parseInt((String) newValue));
    }
}
