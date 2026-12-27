/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.charging

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.util.Log
import android.widget.Toast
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

        findPreference<Preference>(KEY_SYSTEM_CONTROL)?.onPreferenceClickListener =
            Preference.OnPreferenceClickListener {
                openSystemChargingControl()
                true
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

    private fun openSystemChargingControl() {
        val context = context ?: return
        val intent = Intent(ACTION_POWER_USAGE_SUMMARY)
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "System charging control is unavailable", e)
            Toast.makeText(
                    context,
                    R.string.charging_system_control_unavailable,
                    Toast.LENGTH_SHORT,
                )
                .show()
        }
    }

    companion object {
        private const val TAG = "XiaomiPartsCharging"
        private const val KEY_SYSTEM_CONTROL = "charging_system_control"
        private const val ACTION_POWER_USAGE_SUMMARY = "android.intent.action.POWER_USAGE_SUMMARY"
    }
}
