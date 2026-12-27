/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.display

import android.database.ContentObserver
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import androidx.preference.Preference
import androidx.preference.PreferenceFragment
import androidx.preference.SeekBarPreference
import androidx.preference.SwitchPreferenceCompat
import com.xiaomi.settings.R

class DisplayExtrasSettingsFragment :
    PreferenceFragment(), Preference.OnPreferenceChangeListener {

    private val observerHandler = Handler(Looper.getMainLooper())
    private val settingsObserver =
        object : ContentObserver(observerHandler) {
            override fun onChange(selfChange: Boolean, uri: Uri?) = refresh()
        }

    private var readingModeSwitch: SwitchPreferenceCompat? = null
    private var readingLevelPref: SeekBarPreference? = null
    private var trueToneSwitch: SwitchPreferenceCompat? = null

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        addPreferencesFromResource(R.xml.settings_display_extras)

        readingModeSwitch =
            findPreference<SwitchPreferenceCompat>(DisplayExtrasService.SECURE_KEY_READING_MODE)
                ?.apply {
                    isPersistent = false
                    onPreferenceChangeListener = this@DisplayExtrasSettingsFragment
                }
        readingLevelPref =
            findPreference<SeekBarPreference>(DisplayExtrasService.SECURE_KEY_READING_LEVEL)
                ?.apply {
                    isPersistent = false
                    min = DisplayExtrasService.MIN_READING_LEVEL
                    max = DisplayExtrasService.MAX_READING_LEVEL
                    updatesContinuously = false
                    showSeekBarValue = true
                    onPreferenceChangeListener = this@DisplayExtrasSettingsFragment
                }
        trueToneSwitch =
            findPreference<SwitchPreferenceCompat>(DisplayExtrasService.SECURE_KEY_TRUE_TONE)?.apply {
                isPersistent = false
                onPreferenceChangeListener = this@DisplayExtrasSettingsFragment
            }
    }

    override fun onResume() {
        super.onResume()
        val cr = context.contentResolver
        for (key in OBSERVED_KEYS) {
            cr.registerContentObserver(
                Settings.Secure.getUriFor(key),
                false,
                settingsObserver,
                UserHandle.USER_ALL,
            )
        }
        refresh()
    }

    override fun onPause() {
        context.contentResolver.unregisterContentObserver(settingsObserver)
        super.onPause()
    }

    private fun refresh() {
        val context = context ?: return
        val cr = context.contentResolver
        val readingEnabled =
            Settings.Secure.getInt(cr, DisplayExtrasService.SECURE_KEY_READING_MODE, 0) != 0
        val readingLevel =
            Settings.Secure.getInt(
                    cr,
                    DisplayExtrasService.SECURE_KEY_READING_LEVEL,
                    DisplayExtrasService.DEFAULT_READING_LEVEL,
                )
                .coerceIn(
                    DisplayExtrasService.MIN_READING_LEVEL,
                    DisplayExtrasService.MAX_READING_LEVEL,
                )
        val trueTone =
            Settings.Secure.getInt(cr, DisplayExtrasService.SECURE_KEY_TRUE_TONE, 0) != 0

        readingModeSwitch?.isChecked = readingEnabled
        readingLevelPref?.apply {
            value = readingLevel
            isEnabled = readingEnabled
        }
        trueToneSwitch?.isChecked = trueTone
    }

    override fun onPreferenceChange(preference: Preference, newValue: Any): Boolean {
        val context = context ?: return false
        val cr = context.contentResolver
        when (preference.key) {
            DisplayExtrasService.SECURE_KEY_READING_MODE -> {
                val enabled = newValue as Boolean
                Settings.Secure.putInt(
                    cr,
                    DisplayExtrasService.SECURE_KEY_READING_MODE,
                    if (enabled) 1 else 0,
                )
                readingLevelPref?.isEnabled = enabled
            }
            DisplayExtrasService.SECURE_KEY_READING_LEVEL -> {
                val level =
                    (newValue as Int).coerceIn(
                        DisplayExtrasService.MIN_READING_LEVEL,
                        DisplayExtrasService.MAX_READING_LEVEL,
                    )
                Settings.Secure.putInt(cr, DisplayExtrasService.SECURE_KEY_READING_LEVEL, level)
            }
            DisplayExtrasService.SECURE_KEY_TRUE_TONE -> {
                Settings.Secure.putInt(
                    cr,
                    DisplayExtrasService.SECURE_KEY_TRUE_TONE,
                    if (newValue as Boolean) 1 else 0,
                )
            }
            else -> return false
        }
        return true
    }

    companion object {
        private val OBSERVED_KEYS =
            listOf(
                DisplayExtrasService.SECURE_KEY_READING_MODE,
                DisplayExtrasService.SECURE_KEY_READING_LEVEL,
                DisplayExtrasService.SECURE_KEY_TRUE_TONE,
            )
    }
}
