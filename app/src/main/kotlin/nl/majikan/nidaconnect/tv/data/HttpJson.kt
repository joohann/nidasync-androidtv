package nl.majikan.nidaconnect.tv.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Fetches a JSON object over https. One job: GET and parse, nothing else. */
class HttpJson(private val timeoutMillis: Int = 15_000) {
    suspend fun get(url: String): JSONObject = withContext(Dispatchers.IO) {
        val connection = URL(url).openConnection() as HttpURLConnection
        try {
            connection.connectTimeout = timeoutMillis
            connection.readTimeout = timeoutMillis
            connection.setRequestProperty("Accept", "application/json")
            if (connection.responseCode != 200) throw UnreachableException("HTTP ${connection.responseCode}")
            JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
        } catch (e: UnreachableException) {
            throw e
        } catch (e: Exception) {
            throw UnreachableException("request failed", e)
        } finally {
            connection.disconnect()
        }
    }
}
