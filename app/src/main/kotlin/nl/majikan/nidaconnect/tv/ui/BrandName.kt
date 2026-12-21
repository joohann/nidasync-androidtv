package nl.majikan.nidaconnect.tv.ui

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.unit.em
import nl.majikan.nidaconnect.tv.BuildConfig

/**
 * The product name as it is written: the end of it raised and smaller (nidā with "sync" in superscript). Both parts
 * come from config.json, so a rename stays a change in one file. Text without the name is left as it is.
 */
class BrandName(private val name: String, private val raised: String) {
    private val base: String? = if (raised.isNotEmpty() && name.endsWith(raised) && name.length > raised.length) name.dropLast(raised.length) else null

    /** [text] with every occurrence of the name written with its raised end. */
    fun annotate(text: String): AnnotatedString = buildAnnotatedString {
        if (base == null) { append(text); return@buildAnnotatedString }
        var from = 0
        while (true) {
            val at = text.indexOf(name, from)
            if (at < 0) { append(text.substring(from)); break }
            append(text.substring(from, at))
            append(base)
            pushStyle(RAISED)
            append(raised)
            pop()
            from = at + name.length
        }
    }

    /** HTML that is already escaped, with the name written as base<sup>raised</sup>. */
    fun html(escaped: String): String =
        if (base == null) escaped else escaped.replace(name, "$base<sup>$raised</sup>")

    companion object {
        private val RAISED = SpanStyle(fontSize = 0.62.em, baselineShift = BaselineShift(0.62f))
        val app = BrandName(BuildConfig.DISPLAY_NAME, BuildConfig.DISPLAY_NAME_SUPERSCRIPT)
    }
}

/** [text] with the product name written with its raised end. */
fun branded(text: String): AnnotatedString = BrandName.app.annotate(text)
