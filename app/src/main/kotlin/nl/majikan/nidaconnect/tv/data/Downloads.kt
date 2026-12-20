package nl.majikan.nidaconnect.tv.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/** Plain https downloads for the libraries: text, and files that are checked against a SHA-256 when one is known. */
class Downloads(private val timeoutMillis: Int = 20_000) {

    suspend fun text(url: String): String = withContext(Dispatchers.IO) {
        open(url).use { it.bufferedReader().readText() }
    }

    /** Downloads [url] into [target]; with [sha256], a file that does not match is thrown away. Returns the file or null. */
    suspend fun file(url: String, target: File, sha256: String?): File? = withContext(Dispatchers.IO) {
        target.parentFile?.mkdirs()
        val part = File(target.parentFile, target.name + ".part")
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            open(url).use { input ->
                part.outputStream().use { out ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        digest.update(buffer, 0, n)
                        out.write(buffer, 0, n)
                    }
                }
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            if (sha256 != null && hash != sha256) return@withContext null
            if (!part.renameTo(target)) return@withContext null
            target
        } catch (e: Exception) {
            null
        } finally {
            part.delete()
        }
    }

    private fun open(url: String): java.io.InputStream {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = timeoutMillis
        connection.readTimeout = timeoutMillis
        if (connection.responseCode != 200) { connection.disconnect(); throw UnreachableException("HTTP ${connection.responseCode}") }
        return object : java.io.FilterInputStream(connection.inputStream) {
            override fun close() { super.close(); connection.disconnect() }
        }
    }
}
