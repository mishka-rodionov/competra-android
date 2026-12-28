package com.competra.app.service

import android.content.Context
import android.content.Intent
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.SystemClock
import android.view.KeyEvent

/**
 * «Пропустить КП» длинным нажатием кнопки гарнитуры (спека, 3.6). Пока идёт азимутная тренировка,
 * сервис держит активную [MediaSession], и медиакнопки гарнитуры приходят к нему, а не к плееру
 * музыки: короткое нажатие игнорируется, длинное (дольше [LONG_PRESS_MS]) — пропуск КП.
 */
class AzimuthHeadsetButton(context: Context, private val onLongPress: () -> Unit) {

    private var pressedAtMs = 0L
    private var longPressFired = false

    private val session = MediaSession(context, "AzimuthTraining").apply {
        setCallback(object : MediaSession.Callback() {
            override fun onMediaButtonEvent(mediaButtonIntent: Intent): Boolean {
                @Suppress("DEPRECATION")
                val event = mediaButtonIntent.getParcelableExtra<KeyEvent>(Intent.EXTRA_KEY_EVENT) ?: return false
                if (event.keyCode !in HANDLED_KEYS) return false
                handle(event)
                return true
            }
        })
        setPlaybackState(
            PlaybackState.Builder()
                .setActions(PlaybackState.ACTION_PLAY_PAUSE)
                .setState(PlaybackState.STATE_PLAYING, 0L, 1f)
                .build()
        )
    }

    /** Начинает принимать кнопки гарнитуры. */
    fun activate() {
        session.isActive = true
    }

    /** Освобождает сессию. */
    fun release() {
        session.isActive = false
        session.release()
    }

    private fun handle(event: KeyEvent) {
        when (event.action) {
            KeyEvent.ACTION_DOWN -> {
                if (event.repeatCount == 0) {
                    pressedAtMs = SystemClock.uptimeMillis()
                    longPressFired = false
                } else if (!longPressFired && (event.isLongPress || SystemClock.uptimeMillis() - pressedAtMs >= LONG_PRESS_MS)) {
                    longPressFired = true
                    onLongPress()
                }
            }
            KeyEvent.ACTION_UP -> {
                if (!longPressFired && pressedAtMs > 0 && SystemClock.uptimeMillis() - pressedAtMs >= LONG_PRESS_MS) onLongPress()
                pressedAtMs = 0L
                longPressFired = false
            }
        }
    }

    private companion object {
        const val LONG_PRESS_MS = 800L
        val HANDLED_KEYS = setOf(
            KeyEvent.KEYCODE_HEADSETHOOK,
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
            KeyEvent.KEYCODE_MEDIA_PLAY,
            KeyEvent.KEYCODE_MEDIA_PAUSE
        )
    }
}
