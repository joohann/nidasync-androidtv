package nl.majikan.nidaconnect.tv.data

import nl.majikan.nidaconnect.tv.domain.Coordinate
import nl.majikan.nidaconnect.tv.domain.NamedPlace
import java.net.URLEncoder

/**
 * Finds places by name with Open-Meteo's geocoding API, which needs no key, as the Windows app does.
 * Only the typed name and the app's language are sent.
 */
class OpenMeteoPlaceSearch(private val searchUrl: String, private val http: HttpJson) : PlaceSearch {

    override suspend fun search(name: String, language: String): List<NamedPlace> {
        val query = name.trim()
        if (query.length < 2) return emptyList()
        val url = "$searchUrl?name=${enc(query)}&count=$MAX_RESULTS&language=${enc(language)}&format=json"
        val results = http.get(url).optJSONArray("results") ?: return emptyList()
        return (0 until results.length()).mapNotNull { i ->
            val r = results.optJSONObject(i) ?: return@mapNotNull null
            val label = listOf(r.optString("name"), r.optString("admin1"), r.optString("country"))
                .filter { it.isNotBlank() }.distinct().joinToString(", ")
            if (label.isBlank() || !r.has("latitude") || !r.has("longitude")) return@mapNotNull null
            NamedPlace(label, Coordinate(r.getDouble("latitude"), r.getDouble("longitude")))
        }
    }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private companion object {
        const val MAX_RESULTS = 8
    }
}
