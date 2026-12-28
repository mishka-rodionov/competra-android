package com.competra.app.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.tts.TextToSpeech
import com.competra.domain.diary.azimuth.DeviationSide
import com.competra.domain.models.diary.azimuth.AzimuthCueChannel
import com.competra.ui.AzimuthCuePreview
import java.util.Locale
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin

/** Сигнал азимутной тренировки (спека, раздел 6.3). */
enum class AzimuthCue {
    /** Поправиться влево. */
    CORRECT_LEFT,

    /** Поправиться вправо. */
    CORRECT_RIGHT,

    /** Вернулся в коридор — короткий «нормальный» сигнал. */
    BACK_IN_CORRIDOR,

    /** Спортсмен у старта. */
    AT_START,

    /** КП взят. */
    CONTROL_TAKEN,

    /** Финиш. */
    FINISH,

    /** Нет точного GPS. */
    NO_GPS
}

/**
 * Синтезирует и воспроизводит сигналы азимутной тренировки — рядом со [StartSignalPlayer] и тем же
 * способом (статический [AudioTrack] с заранее сгенерированным фрагментом).
 *
 * - **Звук**: стерео, тон звучит **со стороны, куда надо поправиться** (левое ухо — «левее»). Без
 *   наушников звук идёт в динамик моно, поэтому сторона дублируется высотой тона: «левее» ниже,
 *   «правее» выше. «КП взят» — двойной тон по центру, «нет GPS» — низкий тон.
 * - **Вибрация**: «левее» — короткая + длинная, «правее» — две коротких, «КП взят» — одна длинная.
 * - **Голос** (TTS): «Левее, 25», «КП 3». Если русского голоса нет (например, Huawei без Google),
 *   голос отключается и остаются тоны.
 *
 * Звук — поток навигационных подсказок с временным аудиофокусом «с приглушением»: короткие сигналы
 * звучат поверх музыки. Методы вызываются из одного потока.
 */
class AzimuthCuePlayer(private val context: Context) : AzimuthCuePreview {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    private val handler = Handler(Looper.getMainLooper())
    private val clips = HashMap<AzimuthCue, Clip>()

    private var tts: TextToSpeech? = null
    private var ttsReady: Boolean? = null

    private val focusRequest: AudioFocusRequest =
        AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(ATTRIBUTES)
            .build()
    private val abandonFocus = Runnable { audioManager.abandonAudioFocusRequest(focusRequest) }

    /** Готовит голос заранее: движок TTS поднимается несколько секунд. */
    fun prepareVoice() {
        if (tts != null) return
        tts = TextToSpeech(context.applicationContext) { status ->
            val engine = tts
            ttsReady = if (status == TextToSpeech.SUCCESS && engine != null) {
                val result = engine.setLanguage(Locale.forLanguageTag("ru-RU"))
                engine.setAudioAttributes(ATTRIBUTES)
                result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
            } else {
                false
            }
        }
    }

    /**
     * Подаёт сигнал [cue] каналом [channel].
     *
     * @param deviationMeters Отклонение для голоса («Левее, 25»).
     * @param controlLabel Подпись КП для голоса («КП 3»).
     */
    fun play(
        cue: AzimuthCue,
        channel: AzimuthCueChannel,
        deviationMeters: Double? = null,
        controlLabel: String? = null
    ) {
        when (channel) {
            AzimuthCueChannel.SOUND -> playTone(cue)
            AzimuthCueChannel.VIBRATION -> vibrate(cue)
            AzimuthCueChannel.VOICE -> if (!speak(cue, deviationMeters, controlLabel)) playTone(cue)
        }
    }

    /** Сигнал «на сторону поправки» по стороне, где сейчас спортсмен. */
    fun playCorrection(side: DeviationSide, channel: AzimuthCueChannel, deviationMeters: Double?) {
        val cue = if (side.correction == DeviationSide.LEFT) AzimuthCue.CORRECT_LEFT else AzimuthCue.CORRECT_RIGHT
        play(cue, channel, deviationMeters = deviationMeters)
    }

    override fun preview(channel: AzimuthCueChannel) {
        if (channel == AzimuthCueChannel.VOICE) prepareVoice()
        play(AzimuthCue.CORRECT_LEFT, channel, deviationMeters = 25.0)
        handler.postDelayed({ play(AzimuthCue.CORRECT_RIGHT, channel, deviationMeters = 25.0) }, PREVIEW_GAP_MS)
    }

    override fun isVoiceAvailable(): Boolean? {
        prepareVoice()
        return ttsReady
    }

    override fun areHeadphonesConnected(): Boolean =
        audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in HEADPHONE_TYPES }

    override fun release() {
        handler.removeCallbacksAndMessages(null)
        clips.values.forEach { it.release() }
        clips.clear()
        tts?.shutdown()
        tts = null
        ttsReady = null
        audioManager.abandonAudioFocusRequest(focusRequest)
    }

    private fun playTone(cue: AzimuthCue) {
        val clip = clips.getOrPut(cue) { Clip(render(cue)) }
        requestFocus(clip.durationMs)
        clip.play()
    }

    private fun requestFocus(durationMs: Long) {
        audioManager.requestAudioFocus(focusRequest)
        handler.removeCallbacks(abandonFocus)
        handler.postDelayed(abandonFocus, durationMs + FOCUS_TAIL_MS)
    }

    /** @return false — голос недоступен, сигнал надо подать тоном. */
    private fun speak(cue: AzimuthCue, deviationMeters: Double?, controlLabel: String?): Boolean {
        prepareVoice()
        val engine = tts
        if (ttsReady != true || engine == null) return false
        val meters = deviationMeters?.roundToInt()
        val text = when (cue) {
            AzimuthCue.CORRECT_LEFT -> if (meters != null) "Левее, $meters" else "Левее"
            AzimuthCue.CORRECT_RIGHT -> if (meters != null) "Правее, $meters" else "Правее"
            AzimuthCue.BACK_IN_CORRIDOR -> "В коридоре"
            AzimuthCue.AT_START -> "Старт"
            AzimuthCue.CONTROL_TAKEN -> controlLabel?.let { "КП $it" } ?: "КП"
            AzimuthCue.FINISH -> "Финиш"
            AzimuthCue.NO_GPS -> "Нет точного GPS"
        }
        requestFocus(VOICE_FOCUS_MS)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, cue.name)
        return true
    }

    private fun vibrate(cue: AzimuthCue) {
        val vibrator = vibrator() ?: return
        if (!vibrator.hasVibrator()) return
        val pattern = when (cue) {
            AzimuthCue.CORRECT_LEFT -> longArrayOf(0, SHORT_MS, GAP_MS, LONG_MS)
            AzimuthCue.CORRECT_RIGHT -> longArrayOf(0, SHORT_MS, GAP_MS, SHORT_MS)
            AzimuthCue.CONTROL_TAKEN, AzimuthCue.AT_START -> longArrayOf(0, LONG_MS)
            AzimuthCue.FINISH -> longArrayOf(0, LONG_MS, GAP_MS, LONG_MS)
            AzimuthCue.BACK_IN_CORRIDOR -> longArrayOf(0, TICK_MS)
            AzimuthCue.NO_GPS -> longArrayOf(0, SHORT_MS, GAP_MS, SHORT_MS, GAP_MS, SHORT_MS)
        }
        try {
            vibrator.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } catch (_: Exception) {
            // Вибрация не критична для записи тренировки.
        }
    }

    private fun vibrator(): Vibrator? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }

    /** Стерео-фрагмент со статическим [AudioTrack]. */
    private class Clip(samples: ShortArray) {
        val durationMs: Long = samples.size / 2 * 1000L / SAMPLE_RATE
        private val track: AudioTrack? = try {
            AudioTrack.Builder()
                .setAudioAttributes(ATTRIBUTES)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_STEREO)
                        .build()
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(samples.size * 2)
                .build()
                .also { it.write(samples, 0, samples.size) }
                .takeIf { it.state == AudioTrack.STATE_INITIALIZED }
        } catch (_: Exception) {
            null
        }

        fun play() {
            val track = track ?: return
            try {
                track.stop()
                track.reloadStaticData()
                track.play()
            } catch (_: Exception) {
                // Звук не критичен для записи тренировки.
            }
        }

        fun release() {
            track?.release()
        }
    }

    private companion object {
        const val SAMPLE_RATE = 44_100
        const val PEAK = 0.8
        const val EDGE_S = 0.008

        const val LEFT_HZ = 660.0
        const val RIGHT_HZ = 990.0
        const val CENTER_HZ = 1320.0
        const val LOW_HZ = 330.0

        const val SHORT_MS = 80L
        const val LONG_MS = 400L
        const val GAP_MS = 120L
        const val TICK_MS = 40L

        const val PREVIEW_GAP_MS = 1_200L
        const val FOCUS_TAIL_MS = 150L
        const val VOICE_FOCUS_MS = 1_800L

        val ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        val HEADPHONE_TYPES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLE_HEADSET
        )

        /** Тон в стереобуфере: [startMs], [durationMs], частота, громкость левого/правого канала. */
        data class Tone(val startMs: Int, val durationMs: Int, val freq: Double, val left: Double, val right: Double)

        fun render(cue: AzimuthCue): ShortArray {
            val tones = when (cue) {
                AzimuthCue.CORRECT_LEFT -> listOf(Tone(0, 140, LEFT_HZ, 1.0, 0.0), Tone(200, 140, LEFT_HZ, 1.0, 0.0))
                AzimuthCue.CORRECT_RIGHT -> listOf(Tone(0, 140, RIGHT_HZ, 0.0, 1.0), Tone(200, 140, RIGHT_HZ, 0.0, 1.0))
                AzimuthCue.BACK_IN_CORRIDOR -> listOf(Tone(0, 90, CENTER_HZ, 0.5, 0.5))
                AzimuthCue.AT_START -> listOf(Tone(0, 250, CENTER_HZ, 0.8, 0.8))
                AzimuthCue.CONTROL_TAKEN -> listOf(
                    Tone(0, 160, CENTER_HZ, 0.9, 0.9),
                    Tone(220, 160, CENTER_HZ, 0.9, 0.9)
                )
                AzimuthCue.FINISH -> listOf(
                    Tone(0, 150, 990.0, 0.9, 0.9),
                    Tone(190, 150, 1320.0, 0.9, 0.9),
                    Tone(380, 400, 1760.0, 0.9, 0.9)
                )
                AzimuthCue.NO_GPS -> listOf(Tone(0, 500, LOW_HZ, 0.9, 0.9))
            }
            val totalMs = tones.maxOf { it.startMs + it.durationMs }
            val frames = totalMs * SAMPLE_RATE / 1000
            val buffer = ShortArray(frames * 2)
            for (tone in tones) {
                val start = tone.startMs * SAMPLE_RATE / 1000
                val count = tone.durationMs * SAMPLE_RATE / 1000
                val duration = tone.durationMs / 1000.0
                for (i in 0 until count) {
                    val frame = start + i
                    if (frame >= frames) break
                    val t = i.toDouble() / SAMPLE_RATE
                    val envelope = when {
                        t < EDGE_S -> t / EDGE_S
                        t > duration - EDGE_S -> ((duration - t) / EDGE_S).coerceAtLeast(0.0)
                        else -> 1.0
                    }
                    val sample = PEAK * envelope * sin(2 * PI * tone.freq * t)
                    buffer[frame * 2] = (buffer[frame * 2] + sample * tone.left * Short.MAX_VALUE).coerceIn(-32767.0, 32767.0).toInt().toShort()
                    buffer[frame * 2 + 1] = (buffer[frame * 2 + 1] + sample * tone.right * Short.MAX_VALUE).coerceIn(-32767.0, 32767.0).toInt().toShort()
                }
            }
            return buffer
        }
    }
}
