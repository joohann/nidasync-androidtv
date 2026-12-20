package nl.majikan.nidaconnect.tv

import nl.majikan.nidaconnect.tv.domain.CatalogSound
import nl.majikan.nidaconnect.tv.domain.SoundKind
import nl.majikan.nidaconnect.tv.domain.SuhoorSound
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SuhoorSoundTest {
    private fun s(id: String, kind: SoundKind = SoundKind.JINGLE) = CatalogSound(id, id, kind, "https://x/$id.mp3", "0".repeat(64))
    private val library = listOf(s("adhan_day_1", SoundKind.DAY), s("jingle_chime"), s("jingle_nida_nl"), s("jingle_ramadan_jingle"))

    @Test fun ramadanCollectionSahurFirstWithoutTarhimOrEid() {
        val all = library + listOf(s("ramadan_01_tarhim", SoundKind.RAMADAN), s("ramadan_bangun_sahur_relaxing", SoundKind.RAMADAN),
            s("ramadan_happy_opener", SoundKind.RAMADAN), s("ramadan_eid_mubarak", SoundKind.RAMADAN))
        assertEquals(listOf("ramadan_bangun_sahur_relaxing", "ramadan_happy_opener", "jingle_ramadan_jingle", SuhoorSound.NONE), SuhoorSound.choices(all))
    }

    @Test fun tarhimInTheRamadanCollectionIsATarhim() {
        assertEquals(true, s("ramadan_01_tarhim", SoundKind.RAMADAN).isTarhim)
        assertEquals(false, s("ramadan_bangun_sahur_relaxing", SoundKind.RAMADAN).isTarhim)
    }

    @Test fun onlyRamadanJinglesAndNone() =
        assertEquals(listOf("jingle_ramadan_jingle", SuhoorSound.NONE), SuhoorSound.choices(library))

    @Test fun suhoorTypeComesFirst() =
        assertEquals(listOf("suhoor_1", "jingle_ramadan_jingle", SuhoorSound.NONE), SuhoorSound.choices(library + s("suhoor_1", SoundKind.SUHOOR)))

    @Test fun defaultPlaysTheRamadanJingle() = assertEquals("jingle_ramadan_jingle", SuhoorSound.idToPlay(null, library))

    @Test fun anOrdinaryJingleIsNotAChoice() = assertEquals("jingle_ramadan_jingle", SuhoorSound.idToPlay("jingle_chime", library))

    @Test fun noneIsSilent() = assertNull(SuhoorSound.idToPlay(SuhoorSound.NONE, library))

    @Test fun offlineTheChosenOneStays() = assertEquals("jingle_ramadan_jingle", SuhoorSound.idToPlay("jingle_ramadan_jingle", emptyList()))
}
