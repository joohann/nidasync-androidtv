package nl.majikan.nidaconnect.tv.alerts

import android.media.AudioAttributes
import android.media.MediaPlayer
import java.io.File

/** Plays one Nida sound at a time, at the chosen volume (a share of the TV's own volume). */
class SoundPlayer {
    private var player: MediaPlayer? = null

    val isPlaying: Boolean get() = runCatching { player?.isPlaying == true }.getOrDefault(false)

    /** Plays [file]; a sound that is still playing stops first. [onDone] runs when it ends. */
    fun play(file: File, volumePercent: Int, onDone: () -> Unit = {}) {
        stop()
        val p = MediaPlayer()
        player = p
        // The live recitation goes quiet while a Nida sound plays.
        nl.majikan.nidaconnect.tv.live.QuietSignals.set(nl.majikan.nidaconnect.tv.live.Quiet.SOUND, true)
        runCatching {
            p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
            p.setDataSource(file.absolutePath)
            val v = volumePercent.coerceIn(0, 100) / 100f
            p.setVolume(v, v)
            p.setOnCompletionListener { stop(); onDone() }
            p.prepare()
            p.start()
        }.onFailure { stop(); onDone() }
    }

    fun stop() {
        player?.let { runCatching { it.stop() }; it.release() }
        player = null
        nl.majikan.nidaconnect.tv.live.QuietSignals.set(nl.majikan.nidaconnect.tv.live.Quiet.SOUND, false)
    }
}
