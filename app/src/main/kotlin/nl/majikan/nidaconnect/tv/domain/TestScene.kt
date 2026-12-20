package nl.majikan.nidaconnect.tv.domain

/**
 * The hidden test menu (7 times OK on the version): the dashboard as in Ramadan by day, on night 27, or on Eid,
 * to try the screens outside their season. OFF is the real date and time.
 */
enum class TestScene {
    OFF, RAMADAN_DAY, RAMADAN_NIGHT, EID;

    companion object {
        val ALL = entries.toList()
        fun parse(value: String?): TestScene = entries.firstOrNull { it.name == value } ?: OFF
        /** Day 26 before its night: after iftar that is night 27, an odd night of the last ten. */
        const val RAMADAN_DAY_NUMBER = 27
        const val RAMADAN_NIGHT_DAY_NUMBER = 26
        const val DAY_HOUR = 14
        const val NIGHT_HOUR = 22
    }
}
