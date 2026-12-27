/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.display

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.ContentObserver
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log

/**
 * Applies line-independent display extras through the vendor IDisplayFeature service:
 * - Reading mode (eye care): mode 3, value 0 when off or the 50..255 intensity when on.
 * - True Tone: mode 32, value 0/1.
 * The stock display feature service passes cookie 255 for both.
 */
class DisplayExtrasService : Service() {

    private val handler = Handler(Looper.getMainLooper())

    private val screenOnReceiver =
        object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) = update()
        }

    private val settingsObserver =
        object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) = update()
        }

    override fun onCreate() {
        super.onCreate()
        registerReceiver(screenOnReceiver, IntentFilter(Intent.ACTION_SCREEN_ON))
        for (key in OBSERVED_KEYS) {
            contentResolver.registerContentObserver(
                Settings.Secure.getUriFor(key),
                false,
                settingsObserver,
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        update()
        return START_STICKY
    }

    override fun onDestroy() {
        unregisterReceiver(screenOnReceiver)
        contentResolver.unregisterContentObserver(settingsObserver)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun update() {
        val readingEnabled =
            Settings.Secure.getInt(contentResolver, SECURE_KEY_READING_MODE, 0) != 0
        val readingLevel =
            Settings.Secure.getInt(
                    contentResolver,
                    SECURE_KEY_READING_LEVEL,
                    DEFAULT_READING_LEVEL,
                )
                .coerceIn(MIN_READING_LEVEL, MAX_READING_LEVEL)
        val trueToneEnabled =
            Settings.Secure.getInt(contentResolver, SECURE_KEY_TRUE_TONE, 0) != 0

        if (DEBUG) {
            Log.d(
                TAG,
                "Apply display extras: reading=$readingEnabled level=$readingLevel trueTone=$trueToneEnabled",
            )
        }
        DisplayFeatureWrapper.setFeature(
            MODE_EYE_CARE,
            if (readingEnabled) readingLevel else 0,
            COOKIE,
        )
        DisplayFeatureWrapper.setFeature(MODE_TRUE_TONE, if (trueToneEnabled) 1 else 0, COOKIE)
    }

    companion object {
        private const val TAG = "XiaomiPartsDisplayExtras"
        private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)

        const val SECURE_KEY_READING_MODE = "display_reading_mode_enabled"
        const val SECURE_KEY_READING_LEVEL = "display_reading_mode_level"
        const val SECURE_KEY_TRUE_TONE = "display_true_tone_enabled"

        const val DEFAULT_READING_LEVEL = 155
        const val MIN_READING_LEVEL = 50
        const val MAX_READING_LEVEL = 255

        private val OBSERVED_KEYS =
            listOf(SECURE_KEY_READING_MODE, SECURE_KEY_READING_LEVEL, SECURE_KEY_TRUE_TONE)

        private const val MODE_EYE_CARE = 3
        private const val MODE_TRUE_TONE = 32
        private const val COOKIE = 255
    }
}
