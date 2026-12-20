package nl.majikan.nidaconnect.tv

import nl.majikan.nidaconnect.tv.domain.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AppLanguageTest {
    @Test fun `nida's choice wins, auto follows the tv`() {
        assertEquals("tr", AppLanguage.fromNida("tr"))
        assertNull(AppLanguage.fromNida("auto"))
        assertNull(AppLanguage.fromNida(null))
    }

    @Test fun `a language the tv has no texts for falls back to english, like the panel`() {
        assertEquals("en", AppLanguage.fromNida("ur"))
    }

    @Test fun `tags are matched by language`() {
        assertEquals("zh-Hans", AppLanguage.match("zh_CN"))
        assertEquals("de", AppLanguage.match("de-AT"))
        assertNull(AppLanguage.match("ms"))
    }

    @Test fun `standalone auto means the system language, and the choices cycle`() {
        assertNull(AppLanguage.standalone("auto"))
        assertEquals("fr", AppLanguage.standalone("fr"))
        assertEquals("en", AppLanguage.next("auto"))
        assertEquals("auto", AppLanguage.next("zh-Hans"))
    }
}
