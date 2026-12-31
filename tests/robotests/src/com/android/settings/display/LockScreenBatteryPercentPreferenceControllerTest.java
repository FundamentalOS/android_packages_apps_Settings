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

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;
import android.provider.Settings;

import androidx.preference.ListPreference;
import androidx.test.core.app.ApplicationProvider;

import com.android.settings.R;
import com.android.settings.testutils.shadow.ShadowUtils;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;
import org.robolectric.annotation.Config;

@RunWith(RobolectricTestRunner.class)
@Config(shadows = ShadowUtils.class)
public class LockScreenBatteryPercentPreferenceControllerTest {

    private Context mContext;
    private ListPreference mPreference;
    private LockScreenBatteryPercentPreferenceController mController;

    @Before
    public void setUp() {
        mContext = ApplicationProvider.getApplicationContext();
        mPreference = new ListPreference(mContext);
        mPreference.setEntries(R.array.lock_screen_battery_percent_entries);
        mPreference.setEntryValues(R.array.lock_screen_battery_percent_values);
        mController = new LockScreenBatteryPercentPreferenceController(mContext, "key");
    }

    @After
    public void tearDown() {
        ShadowUtils.reset();
    }

    @Test
    public void updateState_notSet_isNever() {
        mController.updateState(mPreference);

        assertThat(mPreference.getValue()).isEqualTo("0");
    }

    @Test
    public void onPreferenceChange_writesSetting() {
        mController.onPreferenceChange(mPreference, "2");

        assertThat(Settings.System.getInt(
                mContext.getContentResolver(), LOCK_SCREEN_BATTERY_PERCENT, -1)).isEqualTo(2);
        mController.updateState(mPreference);
        assertThat(mPreference.getValue()).isEqualTo("2");
    }
}
