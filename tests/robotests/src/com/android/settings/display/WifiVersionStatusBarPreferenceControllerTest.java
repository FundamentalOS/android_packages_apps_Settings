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

import static android.provider.Settings.System.STATUS_BAR_SHOW_WIFI_VERSION;

import static com.google.common.truth.Truth.assertThat;

import android.content.Context;
import android.provider.Settings;

import androidx.test.core.app.ApplicationProvider;

import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;
import org.robolectric.RobolectricTestRunner;

@RunWith(RobolectricTestRunner.class)
public class WifiVersionStatusBarPreferenceControllerTest {

    private Context mContext;
    private WifiVersionStatusBarPreferenceController mController;

    @Before
    public void setUp() {
        mContext = ApplicationProvider.getApplicationContext();
        mController = new WifiVersionStatusBarPreferenceController(mContext, "key");
    }

    @Test
    public void isChecked_notSet_isFalse() {
        assertThat(mController.isChecked()).isFalse();
    }

    @Test
    public void setChecked_writesSetting() {
        mController.setChecked(true);

        assertThat(get()).isEqualTo(1);
        assertThat(mController.isChecked()).isTrue();

        mController.setChecked(false);

        assertThat(get()).isEqualTo(0);
        assertThat(mController.isChecked()).isFalse();
    }

    private int get() {
        return Settings.System.getInt(
                mContext.getContentResolver(), STATUS_BAR_SHOW_WIFI_VERSION, -1);
    }
}
