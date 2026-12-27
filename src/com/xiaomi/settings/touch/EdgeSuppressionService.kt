/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.touch

import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.database.ContentObserver
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.Display

/**
 * Edge rejection (edge suppression) using the stock touch feature mode 15.
 *
 * The kernel expects 12 suppression rectangles, each described by 8 integers:
 * [type, position, topLeftX, topLeftY, bottomRightX, bottomRightY, time, node].
 * The rectangle geometry matches the stock HyperOS suppression presets:
 * - default: absolute size 0, condition size 35 px portrait / 30 px landscape, corners
 *   150x250 px portrait / 170x170 px landscape.
 * - strong: absolute size 1, condition size 60 px, corners 150x300 px portrait / 170x170 px
 *   landscape.
 * - wake: absolute size 0, condition size 30 px, corners 150x300 px portrait / 170x170 px
 *   landscape.
 * Only the two physical corners that are at the bottom of the rotated display are suppressed.
 */
class EdgeSuppressionService : Service() {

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
        contentResolver.registerContentObserver(
            Settings.Secure.getUriFor(SECURE_KEY_EDGE_SUPPRESSION),
            false,
            settingsObserver,
        )
        contentResolver.registerContentObserver(
            Settings.Secure.getUriFor(SECURE_KEY_EDGE_LEVEL),
            false,
            settingsObserver,
        )
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        update()
        return START_STICKY
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        update()
    }

    override fun onDestroy() {
        unregisterReceiver(screenOnReceiver)
        contentResolver.unregisterContentObserver(settingsObserver)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun update() {
        val enabled = Settings.Secure.getInt(contentResolver, SECURE_KEY_EDGE_SUPPRESSION, 0) != 0
        val level =
            Settings.Secure.getString(contentResolver, SECURE_KEY_EDGE_LEVEL)
                ?: EDGE_LEVEL_DEFAULT
        if (DEBUG) Log.d(TAG, "Edge suppression enabled: $enabled, level: $level")
        val values = buildEdgeModeValues(enabled, level)
        TouchFeatureWrapper.setEdgeMode(MODE_TOUCH_EDGE, values)
    }

    private fun buildEdgeModeValues(enabled: Boolean, level: String): IntArray {
        val rects = IntArray(RECT_COUNT * RECT_SIZE)
        if (!enabled) return rects

        val width = screenWidth()
        val height = screenHeight()
        val rotation = displayRotation()
        val isHorizontal =
            rotation == SurfaceRotation.ROTATION_90 || rotation == SurfaceRotation.ROTATION_270

        val strong = level == EDGE_LEVEL_STRONG
        val wake = level == EDGE_LEVEL_WAKE
        val absoluteSize = if (strong) 1 else 0
        val conditionSize =
            when {
                strong -> 60
                wake -> 30
                isHorizontal -> 30
                else -> 35
            }
        val cornerWidth = if (isHorizontal) 170 else 150
        val cornerHeight =
            when {
                isHorizontal -> 170
                strong || wake -> 300
                else -> 250
            }

        var index = 0
        // ABSOLUTE edge bars
        index =
            addEdgeBars(
                rects,
                index,
                TYPE_ABSOLUTE,
                absoluteSize,
                width,
                height,
                isHorizontal,
            )
        // CONDITION edge bars
        index =
            addEdgeBars(
                rects,
                index,
                TYPE_CONDITION,
                conditionSize,
                width,
                height,
                isHorizontal,
            )
        // CORNER areas
        addCornerRects(rects, index, rotation, width, height, cornerWidth, cornerHeight)
        return rects
    }

    private fun addEdgeBars(
        rects: IntArray,
        startIndex: Int,
        type: Int,
        size: Int,
        width: Int,
        height: Int,
        isHorizontal: Boolean,
    ): Int {
        var index = startIndex
        // The stock TopRect/BottomRect constructors only create bars in the horizontal
        // orientation. They still use the full rectangle coordinates when the size is zero.
        if (isHorizontal) {
            index = putRect(rects, index, type, POSITION_TOP, 0, 0, width, size)
            index =
                putRect(rects, index, type, POSITION_BOTTOM, 0, height - size, width, height)
        } else {
            index = putRect(rects, index, type, POSITION_TOP, 0, 0, 0, 0)
            index = putRect(rects, index, type, POSITION_BOTTOM, 0, 0, 0, 0)
        }
        // LeftRect and RightRect always keep their full height, even with a zero width.
        index = putRect(rects, index, type, POSITION_LEFT, 0, 0, size, height)
        index = putRect(rects, index, type, POSITION_RIGHT, width - size, 0, width, height)
        return index
    }

    private fun addCornerRects(
        rects: IntArray,
        startIndex: Int,
        rotation: Int,
        width: Int,
        height: Int,
        cornerWidth: Int,
        cornerHeight: Int,
    ) {
        var index = startIndex
        // Four corner slots: 0 top-left, 1 top-right, 2 bottom-left, 3 bottom-right.
        val corners = Array(CORNER_COUNT) { intArrayOf(0, 0, 0, 0) }
        when (rotation) {
            SurfaceRotation.ROTATION_0 -> {
                corners[2] = intArrayOf(0, height - cornerHeight, cornerWidth, height)
                corners[3] =
                    intArrayOf(width - cornerWidth, height - cornerHeight, width, height)
            }
            SurfaceRotation.ROTATION_90 -> {
                corners[0] = intArrayOf(0, 0, cornerWidth, cornerHeight)
                corners[2] = intArrayOf(0, height - cornerHeight, cornerWidth, height)
            }
            SurfaceRotation.ROTATION_180 -> {
                corners[0] = intArrayOf(0, 0, cornerWidth, cornerHeight)
                corners[1] = intArrayOf(width - cornerWidth, 0, width, cornerHeight)
            }
            SurfaceRotation.ROTATION_270 -> {
                corners[1] = intArrayOf(width - cornerWidth, 0, width, cornerHeight)
                corners[3] =
                    intArrayOf(width - cornerWidth, height - cornerHeight, width, height)
            }
        }
        for (slot in 0 until CORNER_COUNT) {
            val c = corners[slot]
            index = putRect(rects, index, TYPE_CORNER, slot, c[0], c[1], c[2], c[3])
        }
    }

    private fun putRect(
        rects: IntArray,
        index: Int,
        type: Int,
        position: Int,
        topLeftX: Int,
        topLeftY: Int,
        bottomRightX: Int,
        bottomRightY: Int,
    ): Int {
        rects[index] = type
        rects[index + 1] = position
        rects[index + 2] = topLeftX
        rects[index + 3] = topLeftY
        rects[index + 4] = bottomRightX
        rects[index + 5] = bottomRightY
        rects[index + 6] = 0
        rects[index + 7] = 0
        return index + RECT_SIZE
    }

    private fun displayRotation(): Int {
        val displayManager = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY) ?: return 0
        return display.rotation
    }

    private fun displayNaturalSize(): Pair<Int, Int> {
        val displayManager = getSystemService(Context.DISPLAY_SERVICE) as DisplayManager
        val display = displayManager.getDisplay(Display.DEFAULT_DISPLAY) ?: return 1080 to 2400
        var maxWidth = 0
        var maxHeight = 0
        for (mode in display.supportedModes) {
            maxWidth = maxOf(maxWidth, mode.physicalWidth)
            maxHeight = maxOf(maxHeight, mode.physicalHeight)
        }
        if (maxWidth == 0 || maxHeight == 0) {
            maxWidth = display.mode.physicalWidth
            maxHeight = display.mode.physicalHeight
        }
        return minOf(maxWidth, maxHeight) to maxOf(maxWidth, maxHeight)
    }

    private fun screenWidth(): Int = displayNaturalSize().first - 1

    private fun screenHeight(): Int = displayNaturalSize().second - 1

    private object SurfaceRotation {
        const val ROTATION_0 = 0
        const val ROTATION_90 = 1
        const val ROTATION_180 = 2
        const val ROTATION_270 = 3
    }

    companion object {
        private const val TAG = "XiaomiPartsEdgeSuppression"
        private val DEBUG = Log.isLoggable(TAG, Log.DEBUG)
        const val SECURE_KEY_EDGE_SUPPRESSION = "touch_edge_suppression_enabled"
        const val SECURE_KEY_EDGE_LEVEL = "touch_edge_suppression_level"
        const val EDGE_LEVEL_DEFAULT = "default"
        const val EDGE_LEVEL_STRONG = "strong"
        const val EDGE_LEVEL_WAKE = "wake"
        private const val MODE_TOUCH_EDGE = 15
        private const val TYPE_CORNER = 0
        private const val TYPE_CONDITION = 1
        private const val TYPE_ABSOLUTE = 2
        private const val POSITION_TOP = 0
        private const val POSITION_BOTTOM = 1
        private const val POSITION_LEFT = 2
        private const val POSITION_RIGHT = 3
        private const val CORNER_COUNT = 4
        private const val RECT_COUNT = 12
        private const val RECT_SIZE = 8
    }
}
