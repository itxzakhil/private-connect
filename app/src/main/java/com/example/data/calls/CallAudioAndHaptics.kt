package com.example.data.calls

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Handles real incoming ringtone + vibration, distinct outgoing "calling" vs "ringing" tones,
 * and AudioManager routing (earpiece vs speakerphone).
 */
class CallAudioAndHaptics(context: Context) {
    private val appContext = context.applicationContext
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val vibrator: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (appContext.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        @Suppress("DEPRECATION")
        appContext.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }

    private var ringtone: Ringtone? = null
    private var toneGenerator: ToneGenerator? = null
    private var toneJob: Job? = null
    private var previousAudioMode: Int = AudioManager.MODE_NORMAL
    private var callAudioActive = false

    fun enterCallAudioMode(speakerOn: Boolean) {
        if (!callAudioActive) {
            previousAudioMode = audioManager.mode
            callAudioActive = true
        }
        runCatching {
            audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
            setSpeakerphone(speakerOn)
        }
    }

    @Suppress("DEPRECATION")
    fun setSpeakerphone(enabled: Boolean) {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (enabled) {
                    val speaker = audioManager.availableCommunicationDevices
                        .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
                    if (speaker != null) {
                        audioManager.setCommunicationDevice(speaker)
                    } else {
                        audioManager.isSpeakerphoneOn = true
                    }
                } else {
                    val earpiece = audioManager.availableCommunicationDevices
                        .firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_EARPIECE }
                    if (earpiece != null) {
                        audioManager.setCommunicationDevice(earpiece)
                    } else {
                        audioManager.clearCommunicationDevice()
                        audioManager.isSpeakerphoneOn = false
                    }
                }
            } else {
                audioManager.isSpeakerphoneOn = enabled
            }
        }
    }

    fun startIncomingRingtone() {
        stopTones()
        runCatching {
            val uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            ringtone = RingtoneManager.getRingtone(appContext, uri)?.apply {
                audioAttributes = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    isLooping = true
                }
                play()
            }
        }
        startVibration()
    }

    private fun startVibration() {
        runCatching {
            val pattern = longArrayOf(0, 600, 500, 600, 800)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(pattern, 0)
            }
        }
    }

    /**
     * Outgoing ringback tone when recipient's internet is ON ("ringing").
     * Classic double-pulse ringback tone every 3.5 seconds.
     */
    fun startOutgoingRingback(scope: CoroutineScope) {
        stopTones()
        toneJob = scope.launch(Dispatchers.Default) {
            val gen = runCatching { ToneGenerator(AudioManager.STREAM_VOICE_CALL, 55) }.getOrNull()
            toneGenerator = gen
            while (isActive) {
                runCatching { gen?.startTone(ToneGenerator.TONE_SUP_RINGTONE, 950) }
                delay(1000)
                runCatching { gen?.stopTone() }
                delay(2400)
            }
        }
    }

    /**
     * Softer low waiting tone when recipient's internet is OFF ("calling").
     * Distinct from "ringing" so the caller immediately feels the difference.
     */
    fun startOutgoingCallingPulse(scope: CoroutineScope) {
        stopTones()
        toneJob = scope.launch(Dispatchers.Default) {
            val gen = runCatching { ToneGenerator(AudioManager.STREAM_VOICE_CALL, 30) }.getOrNull()
            toneGenerator = gen
            while (isActive) {
                runCatching { gen?.startTone(ToneGenerator.TONE_PROP_BEEP, 180) }
                delay(250)
                runCatching { gen?.stopTone() }
                delay(2750)
            }
        }
    }

    fun playEndCallTone() {
        stopTones()
        runCatching {
            val gen = ToneGenerator(AudioManager.STREAM_VOICE_CALL, 45)
            gen.startTone(ToneGenerator.TONE_PROP_BEEP2, 220)
            gen.release()
        }
    }

    fun stopTones() {
        toneJob?.cancel()
        toneJob = null
        runCatching { ringtone?.stop() }
        ringtone = null
        runCatching { vibrator?.cancel() }
        runCatching {
            toneGenerator?.stopTone()
            toneGenerator?.release()
        }
        toneGenerator = null
    }

    fun release() {
        stopTones()
        if (callAudioActive) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    audioManager.clearCommunicationDevice()
                } else {
                    @Suppress("DEPRECATION")
                    audioManager.isSpeakerphoneOn = false
                }
                audioManager.mode = previousAudioMode
            }
            callAudioActive = false
        }
    }
}
