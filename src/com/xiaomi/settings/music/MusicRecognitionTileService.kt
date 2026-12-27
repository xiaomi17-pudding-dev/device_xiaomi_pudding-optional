/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.music

import android.app.PendingIntent
import android.content.Intent
import android.media.musicrecognition.MusicRecognitionManager
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.xiaomi.settings.R

/**
 * Quick Settings tile that opens the Music recognition page and starts listening immediately.
 */
class MusicRecognitionTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTile()
    }

    override fun onClick() {
        super.onClick()
        val intent =
            Intent(this, MusicSettingsActivity::class.java)
                .putExtra(MusicSettingsFragment.EXTRA_RECOGNIZE_NOW, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val pendingIntent =
                PendingIntent.getActivity(
                    this,
                    0,
                    intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                )
            startActivityAndCollapse(pendingIntent)
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }

    private fun updateTile() {
        val tile = qsTile ?: return
        tile.label = getString(R.string.music_tile_label)
        val available = getSystemService(MusicRecognitionManager::class.java) != null
        tile.state = if (available) Tile.STATE_ACTIVE else Tile.STATE_UNAVAILABLE
        tile.updateTile()
    }
}
