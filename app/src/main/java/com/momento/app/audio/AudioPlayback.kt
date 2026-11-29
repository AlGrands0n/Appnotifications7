package com.momento.app.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.Looper

/**
 * Plays one imported sound at a time on the alarm stream. Volume is the in-app
 * percentage applied on top of the device's alarm volume. Fade-in ramps the
 * volume up over the chosen number of seconds.
 */
class AudioPlayback(private val context: Context) {

    private val handler = Handler(Looper.getMainLooper())
    private var player: MediaPlayer? = null
    private var ramp: Runnable? = null

    val isPlaying: Boolean get() = player?.isPlaying == true

    /** Called on the main thread when a sound plays to its end (not when looping or stopped). */
    var onFinished: (() -> Unit)? = null

    /** Starts [uri]. Returns false when the file cannot be opened, such as after its permission was revoked. */
    fun play(uri: Uri, volumePercent: Int, loop: Boolean, fadeInSeconds: Int): Boolean {
        stop()
        val mediaPlayer = MediaPlayer()
        return try {
            mediaPlayer.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            mediaPlayer.setDataSource(context, uri)
            mediaPlayer.isLooping = loop
            mediaPlayer.setOnCompletionListener { finished ->
                if (player === finished) {
                    player = null
                    finished.release()
                    onFinished?.invoke()
                }
            }
            mediaPlayer.prepare()
            val target = (volumePercent.coerceIn(0, 100)) / 100f
            if (fadeInSeconds > 0) {
                fadeIn(mediaPlayer, target, fadeInSeconds)
            } else {
                mediaPlayer.setVolume(target, target)
            }
            mediaPlayer.start()
            player = mediaPlayer
            true
        } catch (e: Exception) {
            mediaPlayer.release()
            false
        }
    }

    fun stop() {
        ramp?.let { handler.removeCallbacks(it) }
        ramp = null
        player?.let { current ->
            try {
                if (current.isPlaying) current.stop()
            } catch (e: IllegalStateException) {
                // Already stopped or never started; releasing below is enough.
            }
            current.release()
        }
        player = null
    }

    private fun fadeIn(mediaPlayer: MediaPlayer, target: Float, seconds: Int) {
        val steps = seconds * FADE_STEPS_PER_SECOND
        mediaPlayer.setVolume(0f, 0f)
        var step = 0
        val tick = object : Runnable {
            override fun run() {
                step++
                val volume = (target * step / steps).coerceIn(0f, target)
                if (player === mediaPlayer) mediaPlayer.setVolume(volume, volume)
                if (step < steps && player === mediaPlayer) {
                    handler.postDelayed(this, FADE_STEP_MS)
                } else {
                    ramp = null
                }
            }
        }
        ramp = tick
        handler.postDelayed(tick, FADE_STEP_MS)
    }

    companion object {
        private const val FADE_STEPS_PER_SECOND = 10
        private const val FADE_STEP_MS = 100L
    }
}
