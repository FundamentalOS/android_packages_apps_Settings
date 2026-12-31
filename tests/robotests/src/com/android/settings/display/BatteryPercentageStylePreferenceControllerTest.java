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

import static com.android.settings.core.BasePreferenceController.CONDITIONALLY_UNAVAILABLE;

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
public class BatteryPercentageStylePreferenceControllerTest {

    private Context mContext;
    private ListPreference mPreference;
    private BatteryPercentageStylePreferenceController mController;

    @Before
    public void setUp() {
        mContext = ApplicationProvider.getApplicationContext();
        mPreference = new ListPreference(mContext);
        mPreference.setEntries(R.array.battery_percentage_style_entries);
        mPreference.setEntryValues(R.array.battery_percentage_style_values);
        mController = new BatteryPercentageStylePreferenceController(mContext, "key");
    }

    @After
    public void tearDown() {
        ShadowUtils.reset();
    }

    @Test
    public void onPreferenceChange_after() {
        mController.onPreferenceChange(mPreference, "after");

        assertThat(get(SHOW_BATTERY_PERCENT)).isEqualTo(1);
        assertThat(get(STATUS_BAR_BATTERY_PERCENT_STYLE)).isEqualTo(0);
        assertUpdatedValue("after");
    }

    @Test
    public void onPreferenceChange_inside() {
        mController.onPreferenceChange(mPreference, "inside");

        assertThat(get(SHOW_BATTERY_PERCENT)).isEqualTo(1);
        assertThat(get(STATUS_BAR_BATTERY_PERCENT_STYLE)).isEqualTo(1);
        assertUpdatedValue("inside");
    }

    @Test
    public void onPreferenceChange_off_keepsStyle() {
        mController.onPreferenceChange(mPreference, "inside");
        mController.onPreferenceChange(mPreference, "off");

        assertThat(get(SHOW_BATTERY_PERCENT)).isEqualTo(0);
        assertThat(get(STATUS_BAR_BATTERY_PERCENT_STYLE)).isEqualTo(1);
        assertUpdatedValue("off");
    }

    @Test
    public void updateState_noStyle_after() {
        Settings.System.putInt(mContext.getContentResolver(), SHOW_BATTERY_PERCENT, 1);

        assertUpdatedValue("after");
    }

    @Test
    public void getAvailabilityStatus_noBattery_conditionallyUnavailable() {
        ShadowUtils.setIsBatteryPresent(false);

        assertThat(mController.getAvailabilityStatus()).isEqualTo(CONDITIONALLY_UNAVAILABLE);
    }

    private void assertUpdatedValue(String value) {
        mController.updateState(mPreference);
        assertThat(mPreference.getValue()).isEqualTo(value);
        assertThat(mPreference.getEntry()).isNotNull();
    }

    private int get(String name) {
        return Settings.System.getInt(mContext.getContentResolver(), name, -1);
    }
}
