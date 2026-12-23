package nl.majikan.nidaconnect.tv.domain

/** Where this TV stands with "Display over other apps", which the cards over other apps need. */
enum class CardPermission {
    /** Allowed: the cards show over any app. */
    GRANTED,

    /** Not allowed yet, and the TV has a screen to allow it. */
    ASK,

    /** The TV has no such screen, but its Android lets the app bring a see-through screen forward instead. */
    FALLBACK,

    /** The TV has no such screen and no other way: only adb can allow it. */
    ADB_ONLY;

    /** Whether a card can show without the viewer doing anything first. */
    val showsCards: Boolean get() = this == GRANTED || this == FALLBACK

    /** Whether the TV itself has no way to give the permission. */
    val noScreen: Boolean get() = this == FALLBACK || this == ADB_ONLY

    companion object {
        /** From Android 10 on, an app in the background may no longer bring a screen forward. */
        private const val FIRST_SDK_WITHOUT_BACKGROUND_SCREENS = 29

        fun backgroundScreensAllowed(sdk: Int): Boolean = sdk < FIRST_SDK_WITHOUT_BACKGROUND_SCREENS

        fun of(granted: Boolean, hasScreen: Boolean, sdk: Int): CardPermission = when {
            granted -> GRANTED
            hasScreen -> ASK
            backgroundScreensAllowed(sdk) -> FALLBACK
            else -> ADB_ONLY
        }
    }
}
