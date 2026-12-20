package nl.majikan.nidaconnect.tv.domain

/** How the screensaver looks: the clock with the next prayer and all times, or only the next prayer on black. */
enum class ScreensaverStyle {
    FULL, NEXT_ONLY;

    companion object {
        val ALL = entries.toList()
        fun parse(value: String?): ScreensaverStyle = entries.firstOrNull { it.name == value } ?: FULL
    }
}
