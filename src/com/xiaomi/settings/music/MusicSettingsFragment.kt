/*
 * SPDX-FileCopyrightText: The LineageOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package com.xiaomi.settings.music

import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.musicrecognition.MusicRecognitionManager
import android.media.musicrecognition.RecognitionRequest
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.widget.Toast
import androidx.preference.Preference
import androidx.preference.PreferenceFragment
import com.xiaomi.settings.R

/**
 * Live music recognition and Now Playing controls.
 *
 * Now Playing is provided by Device Personalization Services (com.google.android.as), which keeps
 * its own opt-in state and consent screens, so the page opens its configuration and history
 * screens. "Recognize music now" streams a short microphone sample to the system
 * MusicRecognitionManager, which forwards it to the configured SoundSearch service.
 */
class MusicSettingsFragment : PreferenceFragment() {

    private val handler = Handler(Looper.getMainLooper())
    private var listeningDialog: AlertDialog? = null
    private var listeningTimeout: Runnable? = null
    private var recognitionGeneration = 0

    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        addPreferencesFromResource(R.xml.settings_music)

        val context = context ?: return
        findPreference<Preference>(NOW_PLAYING_SETTINGS_KEY)?.apply {
            isVisible = isComponentAvailable(context, DPS_PACKAGE, DPS_SETTINGS_CLASS)
            onPreferenceClickListener = Preference.OnPreferenceClickListener {
                launchComponent(DPS_PACKAGE, DPS_SETTINGS_CLASS)
                true
            }
        }

        findPreference<Preference>(NOW_PLAYING_HISTORY_KEY)?.apply {
            isVisible = isComponentAvailable(context, DPS_PACKAGE, DPS_HISTORY_CLASS)
            onPreferenceClickListener = Preference.OnPreferenceClickListener {
                launchComponent(DPS_PACKAGE, DPS_HISTORY_CLASS)
                true
            }
        }

        findPreference<Preference>(RECOGNIZE_MUSIC_KEY)?.onPreferenceClickListener =
            Preference.OnPreferenceClickListener {
                recognizeMusic()
                true
            }
    }

    override fun onResume() {
        super.onResume()
        updateNowPlayingSummary()
        val intent = activity?.intent
        if (intent?.getBooleanExtra(EXTRA_RECOGNIZE_NOW, false) == true) {
            intent.removeExtra(EXTRA_RECOGNIZE_NOW)
            recognizeMusic()
        }
    }

    override fun onDestroyView() {
        recognitionGeneration++
        completeRecognition()
        super.onDestroyView()
    }

    private fun updateNowPlayingSummary() {
        val context = context ?: return
        val enabled =
            Settings.Secure.getInt(context.contentResolver, SECURE_KEY_NOW_PLAYING_ENABLED, 0) != 0
        findPreference<Preference>(NOW_PLAYING_SETTINGS_KEY)?.summary =
            context.getString(
                if (enabled) R.string.music_now_playing_enabled_summary
                else R.string.music_now_playing_disabled_summary
            )
    }

    private fun isComponentAvailable(context: Context, pkg: String, cls: String): Boolean {
        val intent = Intent().setComponent(ComponentName(pkg, cls))
        return runCatching { context.packageManager.resolveActivity(intent, 0) != null }
            .getOrDefault(false)
    }

    private fun launchComponent(pkg: String, cls: String) {
        val context = context ?: return
        val intent = Intent().setComponent(ComponentName(pkg, cls))
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Activity $pkg/$cls is unavailable", e)
            Toast.makeText(context, R.string.music_recognition_unavailable, Toast.LENGTH_SHORT)
                .show()
        }
    }

    private fun recognizeMusic() {
        val context = context ?: return
        val manager = context.getSystemService(MusicRecognitionManager::class.java)
        if (manager == null) {
            Toast.makeText(context, R.string.music_recognition_unavailable, Toast.LENGTH_SHORT)
                .show()
            return
        }

        val generation = ++recognitionGeneration
        completeRecognition()

        val dialog = AlertDialog.Builder(context)
            .setTitle(R.string.music_recognition_listening_title)
            .setMessage(R.string.music_recognition_listening_summary)
            .setNegativeButton(android.R.string.cancel) { d, _ ->
                recognitionGeneration++
                completeRecognition()
                d.dismiss()
            }
            .create()
        listeningDialog = dialog
        dialog.show()

        val timeout = Runnable {
            if (generation != recognitionGeneration) return@Runnable
            completeRecognition()
            showResultDialog(
                context.getString(R.string.music_recognition_result_title),
                context.getString(R.string.music_recognition_failed_timeout),
            )
        }
        listeningTimeout = timeout
        handler.postDelayed(timeout, RECOGNITION_TIMEOUT_MS)

        val request = RecognitionRequest.Builder()
            .setMaxAudioLengthSeconds(MAX_AUDIO_LENGTH_SECONDS)
            .build()

        try {
            manager.beginStreamingSearch(
                request,
                context.mainExecutor,
                object : MusicRecognitionManager.RecognitionCallback {
                    override fun onRecognitionSucceeded(
                        recognitionRequest: RecognitionRequest,
                        result: MediaMetadata,
                        extras: Bundle?,
                    ) {
                        if (generation != recognitionGeneration) return
                        completeRecognition()
                        val title = result.getString(MediaMetadata.METADATA_KEY_TITLE)
                        val artist = result.getString(MediaMetadata.METADATA_KEY_ARTIST)
                        val album = result.getString(MediaMetadata.METADATA_KEY_ALBUM)
                        val lines = listOfNotNull(
                            title?.takeIf { it.isNotBlank() },
                            artist?.takeIf { it.isNotBlank() },
                            album?.takeIf { it.isNotBlank() },
                        )
                        val message = if (lines.isEmpty()) {
                            context.getString(R.string.music_recognition_no_details)
                        } else {
                            lines.joinToString("\n")
                        }
                        showResultDialog(
                            context.getString(R.string.music_recognition_result_title),
                            message,
                        )
                    }

                    override fun onRecognitionFailed(
                        recognitionRequest: RecognitionRequest,
                        failureCode: Int,
                    ) {
                        if (generation != recognitionGeneration) return
                        completeRecognition()
                        showResultDialog(
                            context.getString(R.string.music_recognition_result_title),
                            failureMessage(context, failureCode),
                        )
                    }

                    override fun onAudioStreamClosed() {
                        // The result or failure callback is authoritative.
                    }
                },
            )
        } catch (e: SecurityException) {
            Log.e(TAG, "Music recognition permission denied", e)
            if (generation != recognitionGeneration) return
            completeRecognition()
            showResultDialog(
                context.getString(R.string.music_recognition_result_title),
                context.getString(R.string.music_recognition_failed_permission),
            )
        } catch (e: RuntimeException) {
            Log.e(TAG, "Failed to start music recognition", e)
            if (generation != recognitionGeneration) return
            completeRecognition()
            showResultDialog(
                context.getString(R.string.music_recognition_result_title),
                context.getString(R.string.music_recognition_failed_unknown),
            )
        }
    }

    private fun completeRecognition() {
        listeningTimeout?.let { handler.removeCallbacks(it) }
        listeningTimeout = null
        listeningDialog?.dismiss()
        listeningDialog = null
    }

    private fun showResultDialog(title: String, message: String) {
        val ctx = context ?: return
        val host = activity ?: return
        if (host.isFinishing) return
        AlertDialog.Builder(ctx)
            .setTitle(title)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun failureMessage(context: Context, failureCode: Int): String =
        when (failureCode) {
            MusicRecognitionManager.RECOGNITION_FAILED_NOT_FOUND ->
                context.getString(R.string.music_recognition_failed_not_found)
            MusicRecognitionManager.RECOGNITION_FAILED_NO_CONNECTIVITY ->
                context.getString(R.string.music_recognition_failed_no_connectivity)
            MusicRecognitionManager.RECOGNITION_FAILED_SERVICE_UNAVAILABLE ->
                context.getString(R.string.music_recognition_failed_service_unavailable)
            MusicRecognitionManager.RECOGNITION_FAILED_SERVICE_KILLED ->
                context.getString(R.string.music_recognition_failed_service_killed)
            MusicRecognitionManager.RECOGNITION_FAILED_TIMEOUT ->
                context.getString(R.string.music_recognition_failed_timeout)
            MusicRecognitionManager.RECOGNITION_FAILED_AUDIO_UNAVAILABLE ->
                context.getString(R.string.music_recognition_failed_audio_unavailable)
            else -> context.getString(R.string.music_recognition_failed_unknown)
        }

    companion object {
        private const val TAG = "XiaomiPartsMusic"
        const val EXTRA_RECOGNIZE_NOW = "recognize_music_now"
        private const val SECURE_KEY_NOW_PLAYING_ENABLED = "now_playing_enabled"
        private const val RECOGNIZE_MUSIC_KEY = "recognize_music"
        private const val NOW_PLAYING_SETTINGS_KEY = "now_playing_settings"
        private const val NOW_PLAYING_HISTORY_KEY = "now_playing_history"
        private const val DPS_PACKAGE = "com.google.android.as"
        private const val DPS_SETTINGS_CLASS =
            "com.google.intelligence.sense.ambientmusic.AmbientMusicSettingsActivity"
        private const val DPS_HISTORY_CLASS =
            "com.google.intelligence.sense.ambientmusic.history.HistoryActivity"
        private const val MAX_AUDIO_LENGTH_SECONDS = 12
        private const val RECOGNITION_TIMEOUT_MS = 30_000L
    }
}
