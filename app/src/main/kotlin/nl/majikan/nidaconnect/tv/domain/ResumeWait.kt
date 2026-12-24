package nl.majikan.nidaconnect.tv.domain

/**
 * After the small card is gone the video waits for the card's sound, so the two are not heard together.
 * Never longer than [MAX_MILLIS], so a sound that hangs cannot keep the video paused.
 */
object ResumeWait {
    const val CHECK_MILLIS = 250L
    const val MAX_MILLIS = 60_000L

    /** The tarhim lasts minutes: the video does not wait for that one. */
    fun appliesTo(kind: AlertKind): Boolean = kind != AlertKind.TARHIM

    fun goesOn(soundPlaying: Boolean, waitedMillis: Long): Boolean = soundPlaying && waitedMillis < MAX_MILLIS
}
