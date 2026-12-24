package nl.majikan.nidaconnect.tv

import nl.majikan.nidaconnect.tv.domain.AlertKind
import nl.majikan.nidaconnect.tv.domain.ResumeWait
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResumeWaitTest {
    @Test fun `the video waits while the sound plays`() {
        assertTrue(ResumeWait.goesOn(soundPlaying = true, waitedMillis = 0))
        assertTrue(ResumeWait.goesOn(soundPlaying = true, waitedMillis = 20_000))
    }

    @Test fun `the video plays on when the sound is done or there was none`() {
        assertFalse(ResumeWait.goesOn(soundPlaying = false, waitedMillis = 0))
    }

    @Test fun `a sound that hangs does not keep the video paused`() {
        assertFalse(ResumeWait.goesOn(soundPlaying = true, waitedMillis = ResumeWait.MAX_MILLIS))
    }

    @Test fun `it waits for the jingles, not for the tarhim`() {
        assertTrue(ResumeWait.appliesTo(AlertKind.PRE_ADHAN))
        assertTrue(ResumeWait.appliesTo(AlertKind.SUHOOR))
        assertFalse(ResumeWait.appliesTo(AlertKind.TARHIM))
    }
}
