package nl.majikan.nidaconnect.tv.domain

/**
 * The sound of the suhoor reminder, a Ramadan choice of the TV like the tarhim: only Ramadan sounds. The choices: the
 * library's suhoor sounds (type "suhoor", and from the Ramadan collection the ones named for sahur or suhoor, such as
 * "Bangun Sahur"), then the rest of the Ramadan collection and the Ramadan jingles, and no sound. Tarhims and Eid
 * songs are left out. Without a choice the first one plays. Pure logic.
 */
object SuhoorSound {
    /** No sound, only the card. */
    const val NONE = "none"

    fun choices(sounds: List<CatalogSound>): List<String> {
        fun forSuhoor(id: String) = "sahur" in id || "suhoor" in id || "sahoor" in id
        val collection = sounds.filter { it.kind == SoundKind.RAMADAN && !it.isTarhim && "eid" !in it.id }.map { it.id }
        val suhoor = sounds.filter { it.kind == SoundKind.SUHOOR }.map { it.id } + collection.filter(::forSuhoor)
        val ramadan = collection.filterNot(::forSuhoor) +
            sounds.filter { it.kind == SoundKind.JINGLE && ("ramadan" in it.id || forSuhoor(it.id)) }.map { it.id }
        return suhoor + ramadan + NONE
    }

    /** The choice in effect: the chosen one while the library has it, else the first. Without a catalog (offline) the
     *  chosen one stays, so a sound already on the TV still plays. */
    fun current(chosen: String?, sounds: List<CatalogSound>): String {
        if (sounds.isEmpty()) return chosen ?: NONE
        val all = choices(sounds)
        return chosen?.takeIf { it in all } ?: all.first()
    }

    /** The library sound that plays, or null for none. */
    fun idToPlay(chosen: String?, sounds: List<CatalogSound>): String? = current(chosen, sounds).takeIf { it != NONE }
}
