package com.basicfit.pplu.platform.timer

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.annotation.VisibleForTesting
import java.util.concurrent.Executors
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

enum class TimerAlertKind {
    PRE_ALERT,
    FINISHED
}

/**
 * Joue les signaux sonores (flux média avec ducking) et les vibrations (priorité alarme)
 * indépendamment des réglages système de sonnerie ou de vibration des notifications.
 */
object TimerAlertPlayer {

    private const val SAMPLE_RATE_HZ = 44_100
    private const val FADE_MS = 8
    private const val PEAK_AMPLITUDE = 0.75
    private const val RELEASE_PADDING_MS = 50L

    private data class ToneSegment(
        val freqHz: Double,
        val durationMs: Int
    )

    @VisibleForTesting
    internal data class DispatchedAlert(
        val kind: TimerAlertKind,
        val soundEnabled: Boolean,
        val vibrationEnabled: Boolean
    )

    @VisibleForTesting
    internal var onAlertDispatchedForTest: ((DispatchedAlert) -> Unit)? = null

    @VisibleForTesting
    internal var skipAudioHardwareForTest: Boolean = false

    private val audioExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "pplu-timer-audio").apply { isDaemon = true }
    }

    fun trigger(
        context: Context,
        kind: TimerAlertKind,
        soundEnabled: Boolean,
        vibrationEnabled: Boolean
    ) {
        if (!soundEnabled && !vibrationEnabled) return

        onAlertDispatchedForTest?.invoke(
            DispatchedAlert(
                kind = kind,
                soundEnabled = soundEnabled,
                vibrationEnabled = vibrationEnabled
            )
        )

        val appContext = context.applicationContext
        if (vibrationEnabled) {
            vibrate(appContext, kind)
        }
        if (soundEnabled && !skipAudioHardwareForTest) {
            playToneAsync(appContext, kind)
        }
    }

    private fun vibrate(context: Context, kind: TimerAlertKind) {
        runCatching {
            val vibrator = resolveVibrator(context) ?: return@runCatching
            if (!vibrator.hasVibrator()) return@runCatching

            val timings = when (kind) {
                TimerAlertKind.PRE_ALERT -> longArrayOf(0L, 90L, 70L, 90L)
                TimerAlertKind.FINISHED -> longArrayOf(0L, 240L, 110L, 260L)
            }
            val amplitudes = intArrayOf(0, 255, 0, 255)
            val effect = if (vibrator.hasAmplitudeControl()) {
                VibrationEffect.createWaveform(timings, amplitudes, -1)
            } else {
                VibrationEffect.createWaveform(timings, -1)
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val attrs = VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM)
                vibrator.vibrate(effect, attrs)
            } else {
                val audioAttrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
                @Suppress("DEPRECATION")
                vibrator.vibrate(effect, audioAttrs)
            }
        }
    }

    private fun resolveVibrator(context: Context): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    private fun playToneAsync(context: Context, kind: TimerAlertKind) {
        audioExecutor.execute {
            playToneBlocking(context, kind)
        }
    }

    private fun playToneBlocking(context: Context, kind: TimerAlertKind) {
        runCatching {
            val pcm = generateTonePcm(kind)
            if (pcm.isEmpty()) return@runCatching

            val audioAttrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()

            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            val focusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(audioAttrs)
                .build()
            audioManager?.requestAudioFocus(focusRequest)

            val format = AudioFormat.Builder()
                .setSampleRate(SAMPLE_RATE_HZ)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()

            val track = AudioTrack.Builder()
                .setAudioAttributes(audioAttrs)
                .setAudioFormat(format)
                .setBufferSizeInBytes(pcm.size * 2)
                .setTransferMode(AudioTrack.MODE_STATIC)
                .build()

            try {
                track.write(pcm, 0, pcm.size)
                track.play()
                val durationMs = (pcm.size * 1000L) / SAMPLE_RATE_HZ
                Thread.sleep(durationMs + RELEASE_PADDING_MS)
            } finally {
                runCatching { track.stop() }
                runCatching { track.release() }
                audioManager?.abandonAudioFocusRequest(focusRequest)
            }
        }
    }

    @VisibleForTesting
    internal fun generateTonePcm(kind: TimerAlertKind): ShortArray {
        val segments = when (kind) {
            TimerAlertKind.PRE_ALERT -> listOf(
                ToneSegment(freqHz = 880.0, durationMs = 75),
                ToneSegment(freqHz = 0.0, durationMs = 55),
                ToneSegment(freqHz = 880.0, durationMs = 75)
            )
            TimerAlertKind.FINISHED -> listOf(
                ToneSegment(freqHz = 880.0, durationMs = 140),
                ToneSegment(freqHz = 0.0, durationMs = 65),
                ToneSegment(freqHz = 1174.66, durationMs = 220)
            )
        }

        val totalSamples = segments.sumOf { (SAMPLE_RATE_HZ * it.durationMs) / 1000 }
        val pcm = ShortArray(totalSamples)
        val fadeSamples = (SAMPLE_RATE_HZ * FADE_MS) / 1000
        var offset = 0

        for (segment in segments) {
            val count = (SAMPLE_RATE_HZ * segment.durationMs) / 1000
            if (segment.freqHz > 0.0 && count > 0) {
                val effectiveFade = min(fadeSamples, count / 2)
                for (i in 0 until count) {
                    val env = when {
                        effectiveFade <= 0 -> 1.0
                        i < effectiveFade -> i.toDouble() / effectiveFade.toDouble()
                        i >= count - effectiveFade -> (count - 1 - i).toDouble() / effectiveFade.toDouble()
                        else -> 1.0
                    }
                    val angle = 2.0 * PI * segment.freqHz * i / SAMPLE_RATE_HZ.toDouble()
                    val sample = (sin(angle) * env * PEAK_AMPLITUDE * Short.MAX_VALUE).roundToInt()
                    pcm[offset + i] = sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
            }
            offset += count
        }
        return pcm
    }
}
