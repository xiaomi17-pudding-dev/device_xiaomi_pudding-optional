/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.charging

import android.app.Service
import android.content.Intent
import android.database.ContentObserver
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import java.util.concurrent.Executors

/**
 * Applies the persisted night charging preference through the vendor MiCharge service.
 * Binder transactions may block, so they run on a dedicated single-thread executor.
 */
class ChargingSettingsService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private val executor = Executors.newSingleThreadExecutor()
    private var retries = 0

    private val settingsObserver =
        object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                retries = 0
                scheduleApply()
            }
        }

    private val retryRunnable = Runnable { scheduleApply() }

    override fun onCreate() {
        super.onCreate()
        contentResolver.registerContentObserver(
            Settings.Secure.getUriFor(SECURE_KEY_NIGHT_CHARGING),
            false,
            settingsObserver,
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        retries = 0
        scheduleApply()
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(retryRunnable)
        runCatching { contentResolver.unregisterContentObserver(settingsObserver) }
        executor.shutdownNow()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun scheduleApply() {
        executor.execute {
            val enabled =
                Settings.Secure.getInt(contentResolver, SECURE_KEY_NIGHT_CHARGING, 0) != 0
            val applied = MiChargeWrapper.setNightChargingState(enabled)
            if (applied) {
                retries = 0
                if (DEBUG) Log.d(TAG, "Night charging applied: $enabled")
            } else {
                Log.w(TAG, "Failed to apply night charging: $enabled")
                if (retries < MAX_RETRIES) {
                    retries++
                    handler.removeCallbacks(retryRunnable)
                    handler.postDelayed(retryRunnable, RETRY_DELAY_MS)
                }
            }
        }
    }

    companion object {
        private const val TAG = "XiaomiPartsCharging"
        private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)
        const val SECURE_KEY_NIGHT_CHARGING = "charging_night_enabled"
        private const val MAX_RETRIES = 12
        private const val RETRY_DELAY_MS = 5_000L
    }
}
