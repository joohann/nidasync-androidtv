package nl.majikan.nidaconnect.tv.wake

import android.os.Build

/**
 * Which hint the self-test gives: where this TV's maker keeps the setting that lets apps turn it on from standby.
 * Only menu paths found in the makers' own manuals or confirmed on a TV are named; the rest get the general hint.
 */
object TvBrand {
    fun hintKey(manufacturer: String = Build.MANUFACTURER, brand: String = Build.BRAND): String {
        val m = (manufacturer + " " + brand).lowercase()
        return "tv.wake.hint." + when {
            "sony" in m -> "sony"
            "tcl" in m -> "tcl"
            "philips" in m || "tpv" in m -> "philips"
            "toshiba" in m || "sharp" in m || "thomson" in m -> "other"
            else -> "generic"
        }
    }
}
