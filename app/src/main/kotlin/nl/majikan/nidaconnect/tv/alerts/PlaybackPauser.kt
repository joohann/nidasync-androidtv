package nl.majikan.nidaconnect.tv.alerts

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.SystemClock
import android.view.KeyEvent

/**
 * Pauses whatever is playing while a card is on screen, by taking audio focus for a while. Players such as
 * SmartTube, YouTube and Netflix pause on that and resume once [release] hands it back.
 * Something that is already paused is left alone: it stays paused until the viewer presses play.
 */
class PlaybackPauser(context: Context) {
    private val audio = context.getSystemService(AudioManager::class.java)
    private val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build(),
        )
        .setOnAudioFocusChangeListener { }
        .build()
    private var holding = false

    /** Pauses playback if something is playing now. Returns whether this paused anything. */
    fun hold(): Boolean {
        if (holding) return true
        // The live recitation pauses by itself (QuietSignals); then there is no other app's video to pause.
        if (!audio.isMusicActive || nl.majikan.nidaconnect.tv.live.QuietSignals.livePlaying) return false
        holding = audio.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return holding
    }

    /** Hands playback back: what was playing before [hold] plays on. */
    fun release() {
        if (!holding) return
        audio.abandonAudioFocusRequest(request)
        holding = false
    }

    /** Like [release], but the player stays paused until the viewer presses play. */
    fun releaseKeepingPaused() {
        if (!holding) return
        val now = SystemClock.uptimeMillis()
        audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PAUSE, 0))
        audio.dispatchMediaKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PAUSE, 0))
        release()
    }
}
