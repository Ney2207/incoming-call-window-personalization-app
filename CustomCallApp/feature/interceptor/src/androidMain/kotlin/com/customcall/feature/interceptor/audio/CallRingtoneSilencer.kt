package com.customcall.feature.interceptor.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Silences system/VoIP ringtone and notification streams while a custom call theme with
 * enabled video audio (`isMuted == false`) is ringing, and restores original volumes on exit.
 */
class CallRingtoneSilencer(
    context: Context,
) {
    private val audioManager: AudioManager? =
        context.applicationContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    private val isSilenced = AtomicBoolean(false)
    private var previousRingVolume: Int = -1
    private var previousNotificationVolume: Int = -1
    private var focusRequest: AudioFocusRequest? = null

    fun silenceSystemRingtone() {
        val am = audioManager ?: return
        if (!isSilenced.compareAndSet(false, true)) return

        try {
            previousRingVolume = am.getStreamVolume(AudioManager.STREAM_RING)
            previousNotificationVolume = am.getStreamVolume(AudioManager.STREAM_NOTIFICATION)

            am.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_MUTE, 0)
            am.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, AudioManager.ADJUST_MUTE, 0)
            requestMediaFocus(am)
        } catch (_: SecurityException) {
            // Device DND policy restricted stream muting
        } catch (_: Exception) {
            // Best-effort ringtone suppression
        }
    }

    fun restoreSystemRingtone() {
        val am = audioManager ?: return
        if (!isSilenced.compareAndSet(true, false)) return

        try {
            am.adjustStreamVolume(AudioManager.STREAM_RING, AudioManager.ADJUST_UNMUTE, 0)
            am.adjustStreamVolume(AudioManager.STREAM_NOTIFICATION, AudioManager.ADJUST_UNMUTE, 0)
            if (previousRingVolume > 0 && am.getStreamVolume(AudioManager.STREAM_RING) == 0) {
                am.setStreamVolume(AudioManager.STREAM_RING, previousRingVolume, 0)
            }
            if (previousNotificationVolume > 0 &&
                am.getStreamVolume(AudioManager.STREAM_NOTIFICATION) == 0
            ) {
                am.setStreamVolume(AudioManager.STREAM_NOTIFICATION, previousNotificationVolume, 0)
            }
            abandonMediaFocus(am)
        } catch (_: SecurityException) {
            // Ignored
        } catch (_: Exception) {
            // Ignored
        }
    }

    @Suppress("DEPRECATION")
    private fun requestMediaFocus(am: AudioManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                        .build(),
                )
                .build()
            focusRequest = req
            am.requestAudioFocus(req)
        } else {
            am.requestAudioFocus(
                null,
                AudioManager.STREAM_MUSIC,
                AudioManager.AUDIOFOCUS_GAIN_TRANSIENT,
            )
        }
    }

    @Suppress("DEPRECATION")
    private fun abandonMediaFocus(am: AudioManager) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            focusRequest?.let { am.abandonAudioFocusRequest(it) }
            focusRequest = null
        } else {
            am.abandonAudioFocus(null)
        }
    }
}