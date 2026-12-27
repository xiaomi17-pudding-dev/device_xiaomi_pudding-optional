/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.charging

import android.os.Bundle
import com.android.settingslib.collapsingtoolbar.CollapsingToolbarBaseActivity
import com.android.settingslib.collapsingtoolbar.R

class ChargingSettingsActivity : CollapsingToolbarBaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (fragmentManager.findFragmentById(R.id.content_frame) == null) {
            fragmentManager
                .beginTransaction()
                .add(R.id.content_frame, ChargingSettingsFragment(), TAG)
                .commit()
        }
    }

    companion object {
        private const val TAG = "charging"
    }
}
