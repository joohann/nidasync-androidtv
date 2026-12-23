package nl.majikan.nidaconnect.tv

import nl.majikan.nidaconnect.tv.domain.CardPermission
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardPermissionTest {
    @Test fun allowedIsAllowedWhateverTheTvHas() {
        assertEquals(CardPermission.GRANTED, CardPermission.of(granted = true, hasScreen = false, sdk = 26))
        assertEquals(CardPermission.GRANTED, CardPermission.of(granted = true, hasScreen = true, sdk = 34))
    }

    @Test fun asksOnlyWhereTheTvHasTheScreen() {
        assertEquals(CardPermission.ASK, CardPermission.of(granted = false, hasScreen = true, sdk = 26))
        assertEquals(CardPermission.ASK, CardPermission.of(granted = false, hasScreen = true, sdk = 34))
    }

    @Test fun withoutTheScreenOldAndroidFallsBackAndNewNeedsAdb() {
        assertEquals(CardPermission.FALLBACK, CardPermission.of(granted = false, hasScreen = false, sdk = 28))
        assertEquals(CardPermission.ADB_ONLY, CardPermission.of(granted = false, hasScreen = false, sdk = 29))
    }

    @Test fun cardsShowWhenAllowedOrFallingBack() {
        assertTrue(CardPermission.GRANTED.showsCards && CardPermission.FALLBACK.showsCards)
        assertFalse(CardPermission.ASK.showsCards || CardPermission.ADB_ONLY.showsCards)
    }
}
