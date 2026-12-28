/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.charging

import android.os.Bundle
import android.provider.Settings
import androidx.preference.Preference
import androidx.preference.PreferenceFragment
import androidx.preference.SwitchPreferenceCompat
import com.xiaomi.settings.R

class ChargingSettingsFragment : PreferenceFragment(), Preference.OnPreferenceChangeListener {

    private var nightChargingSwitch: SwitchPreferenceCompat? = null

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        addPreferencesFromResource(R.xml.settings_charging)

        val context = context ?: return
        val available = MiChargeWrapper.isAvailable()

        nightChargingSwitch =
            findPreference<SwitchPreferenceCompat>(ChargingSettingsService.SECURE_KEY_NIGHT_CHARGING)
                ?.apply {
                    isPersistent = false
                    isEnabled = available
                    isChecked =
                        available &&
                            Settings.Secure.getInt(
                                context.contentResolver,
                                ChargingSettingsService.SECURE_KEY_NIGHT_CHARGING,
                                0,
                            ) != 0
                    if (!available) summary = getString(R.string.charging_night_unavailable)
                    onPreferenceChangeListener = this@ChargingSettingsFragment
                }
    }

    override fun onResume() {
        super.onResume()
        val context = context ?: return
        val available = MiChargeWrapper.isAvailable()
        nightChargingSwitch?.apply {
            isEnabled = available
            isChecked =
                available &&
                    Settings.Secure.getInt(
                        context.contentResolver,
                        ChargingSettingsService.SECURE_KEY_NIGHT_CHARGING,
                        0,
                    ) != 0
            summary =
                if (available) getString(R.string.charging_night_summary)
                else getString(R.string.charging_night_unavailable)
        }
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any): Boolean {
        if (preference.key != ChargingSettingsService.SECURE_KEY_NIGHT_CHARGING) return false
        if (!MiChargeWrapper.isAvailable()) return false
        Settings.Secure.putInt(
            preference.context.contentResolver,
            ChargingSettingsService.SECURE_KEY_NIGHT_CHARGING,
            if (newValue as Boolean) 1 else 0,
        )
        return true
    }
}
