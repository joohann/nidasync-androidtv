package nl.majikan.nidaconnect.tv.data

import nl.majikan.nidaconnect.tv.domain.Coordinate
import nl.majikan.nidaconnect.tv.domain.HijriDate
import nl.majikan.nidaconnect.tv.domain.Prayer
import nl.majikan.nidaconnect.tv.domain.PrayerDay
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** Prayer times from Aladhan (`/timings/dd-MM-yyyy`), the same request as the Mac and Windows apps. */
class AladhanSource(private val baseUrl: String, private val http: HttpJson) : PrayerTimesSource {

    override suspend fun day(date: LocalDate, place: Coordinate, method: Int): PrayerDay {
        val p = place.rounded
        val url = "${baseUrl.trimEnd('/')}/timings/${date.format(DAY)}" +
            "?latitude=${p.latitude}&longitude=${p.longitude}&method=$method"
        return parse(http.get(url), date)
    }

    override suspend fun ramadanStart(hijriYear: Int): LocalDate {
        val json = http.get("${baseUrl.trimEnd('/')}/hToG/01-${HijriDate.RAMADAN}-$hijriYear")
        val date = json.optJSONObject("data")?.optJSONObject("gregorian")?.optString("date")
            ?: throw UnreachableException("no gregorian date")
        return LocalDate.parse(date, DAY)
    }

    companion object {
        private val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MM-yyyy")

        /** Times come as "HH:mm", sometimes with " (CET)", in the place's own time zone. */
        fun parse(json: JSONObject, date: LocalDate): PrayerDay {
            val data = json.optJSONObject("data") ?: throw UnreachableException("no data")
            val timings = data.optJSONObject("timings") ?: throw UnreachableException("no timings")
            val zone = data.optJSONObject("meta")?.optString("timezone")
                ?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: ZoneId.systemDefault()
            fun at(key: String): ZonedDateTime? {
                val hm = timings.optString(key).substringBefore(' ').split(':').mapNotNull { it.toIntOrNull() }
                if (hm.size != 2) return null
                return ZonedDateTime.of(date, LocalTime.of(hm[0], hm[1]), zone)
            }
            val times = Prayer.entries.mapNotNull { prayer -> at(prayer.aladhanKey)?.let { prayer to it } }.toMap()
            val day = PrayerDay(date, times, at("Imsak"), hijri(data))
            if (!day.isComplete) throw UnreachableException("incomplete day")
            return day
        }

        private fun hijri(data: JSONObject): HijriDate? {
            val h = data.optJSONObject("date")?.optJSONObject("hijri") ?: return null
            val month = h.optJSONObject("month") ?: return null
            val day = h.optString("day").toIntOrNull() ?: return null
            val year = h.optString("year").toIntOrNull() ?: return null
            val number = month.optInt("number", 0).takeIf { it in 1..12 } ?: return null
            val monthDays = month.optInt("days", 0).takeIf { it in 29..30 }
            val holiday = h.optJSONArray("holidays")?.takeIf { it.length() > 0 }?.optString(0)
            return HijriDate(day, number, year, monthDays, holiday)
        }
    }
}
