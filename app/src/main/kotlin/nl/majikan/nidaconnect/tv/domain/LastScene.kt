package nl.majikan.nidaconnect.tv.domain

import java.time.LocalTime

/**
 * The scene the dashboard showed last: the hours of the light scene that day and whether it was Ramadan. While the
 * times load again (after a start, or a reconnect) the dashboard keeps to this, so the background does not jump
 * from night to day once they arrive. A day later the hours are off by a minute or two at most. Value object.
 */
data class LastScene(val daylightFrom: LocalTime, val daylightUntil: LocalTime, val ramadan: Boolean) {
    fun isDaylight(time: LocalTime): Boolean = !time.isBefore(daylightFrom) && time.isBefore(daylightUntil)
}
