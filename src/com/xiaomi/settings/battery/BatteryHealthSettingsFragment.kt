/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.battery

import android.os.Bundle
import androidx.preference.Preference
import androidx.preference.PreferenceFragment
import com.xiaomi.settings.R
import java.io.File
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Read-only battery health information from the Xiaomi fuel-gauge sysfs nodes.
 *
 * Stock init restricts these nodes to system; init.batterysecret.rc grants world read access and
 * platform_app has narrow read/search SELinux rules for vendor_sysfs_xm_power.
 */
class BatteryHealthSettingsFragment : PreferenceFragment() {

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        addPreferencesFromResource(R.xml.settings_battery_health)
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val soh = readInt("soh")?.takeIf { it in 1..100 }
        val cycleCount = readInt("cyclecount")?.takeIf { it >= 0 }
        val designCapacityUah = readInt("design_capacity")?.takeIf { it > 0 }

        setSummary(
            KEY_SOH,
            soh?.let { getString(R.string.battery_health_percent, it) }
                ?: getString(R.string.battery_health_unavailable),
        )
        setSummary(
            KEY_CYCLE_COUNT,
            cycleCount?.let { getString(R.string.battery_health_cycles, it) }
                ?: getString(R.string.battery_health_unavailable),
        )
        setSummary(
            KEY_DESIGN_CAPACITY,
            designCapacityUah?.let {
                getString(R.string.battery_health_capacity, it / 1000)
            } ?: getString(R.string.battery_health_unavailable),
        )
        setSummary(KEY_MANUFACTURING_DATE, formatDate(readTrimmed("manufacturing_date")))
        setSummary(KEY_FIRST_USE_DATE, formatDate(readTrimmed("first_usage_date")))
    }

    private fun setSummary(key: String, summary: String) {
        findPreference<Preference>(key)?.summary = summary
    }

    private fun readTrimmed(name: String): String? =
        runCatching { File(FG_MASTER_DIR, name).readText().trim() }
            .getOrNull()
            ?.takeIf { it.isNotEmpty() }

    private fun readInt(name: String): Int? = readTrimmed(name)?.toIntOrNull()

    private fun formatDate(raw: String?): String {
        if (raw == null || !DATE_PATTERN.matches(raw) || raw == "00000000") {
            return getString(R.string.battery_health_unavailable)
        }
        return runCatching {
            val date = SimpleDateFormat("yyyyMMdd", Locale.US)
                .apply { isLenient = false }
                .parse(raw) ?: return@runCatching raw
            DateFormat.getDateInstance(DateFormat.MEDIUM).format(date)
        }.getOrDefault(raw)
    }

    companion object {
        private const val FG_MASTER_DIR = "/sys/class/xm_power/fg_master"
        private const val KEY_SOH = "battery_health_soh"
        private const val KEY_CYCLE_COUNT = "battery_health_cycle_count"
        private const val KEY_DESIGN_CAPACITY = "battery_health_design_capacity"
        private const val KEY_MANUFACTURING_DATE = "battery_health_manufacturing_date"
        private const val KEY_FIRST_USE_DATE = "battery_health_first_use_date"
        private val DATE_PATTERN = Regex("\\d{8}")
    }
}
