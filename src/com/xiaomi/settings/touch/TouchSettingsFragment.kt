/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.touch

import android.os.Bundle
import android.provider.Settings
import androidx.preference.ListPreference
import androidx.preference.Preference
import androidx.preference.PreferenceFragment
import androidx.preference.SwitchPreferenceCompat
import com.xiaomi.settings.R

/**
 * The switches are stored in Settings.Secure (not in the shared preferences), under their
 * preference keys, where the touch services read them.
 */
class TouchSettingsFragment : PreferenceFragment(), Preference.OnPreferenceChangeListener {

    private var edgeLevelPreference: ListPreference? = null

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        addPreferencesFromResource(R.xml.settings_touch)
        for (key in SECURE_KEYS) {
            (findPreference(key) as? SwitchPreferenceCompat)?.apply {
                isPersistent = false
                isChecked = Settings.Secure.getInt(context.contentResolver, key, 0) != 0
                onPreferenceChangeListener = this@TouchSettingsFragment
            }
        }

        edgeLevelPreference =
            findPreference<ListPreference>(EdgeSuppressionService.SECURE_KEY_EDGE_LEVEL)?.apply {
                isPersistent = false
                val stored = Settings.Secure.getString(context.contentResolver, key)
                val value =
                    if (stored != null && findIndexOfValue(stored) >= 0) {
                        stored
                    } else {
                        EdgeSuppressionService.EDGE_LEVEL_DEFAULT
                    }
                setValue(value)
                summary =
                    findIndexOfValue(value).takeIf { it >= 0 }?.let { entries[it] }
                        ?: getString(R.string.touch_edge_suppression_level_default)
                onPreferenceChangeListener = this@TouchSettingsFragment
            }
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any): Boolean {
        val key = preference.key ?: return false
        if (key == EdgeSuppressionService.SECURE_KEY_EDGE_LEVEL) {
            val value = newValue as String
            Settings.Secure.putString(preference.context.contentResolver, key, value)
            val listPreference = preference as? ListPreference
            val index = listPreference?.findIndexOfValue(value) ?: -1
            listPreference?.summary =
                if (index >= 0) listPreference.entries[index]
                else getString(R.string.touch_edge_suppression_level_default)
            return true
        }
        if (SECURE_KEYS.contains(key)) {
            Settings.Secure.putInt(
                preference.context.contentResolver,
                key,
                if (newValue as Boolean) 1 else 0,
            )
            return true
        }
        return false
    }

    companion object {
        private val SECURE_KEYS =
            listOf(
                TouchPollingRateService.SECURE_KEY_POLLING,
                SingleTapService.SECURE_KEY_SINGLE_TAP,
                EdgeSuppressionService.SECURE_KEY_EDGE_SUPPRESSION,
                GloveModeService.SECURE_KEY_GLOVE_MODE,
            )
    }
}
