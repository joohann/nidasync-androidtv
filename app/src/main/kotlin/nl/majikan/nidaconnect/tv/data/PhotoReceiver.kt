package nl.majikan.nidaconnect.tv.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.InputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Receives one photo at a time from a phone on the home network, while the "own photo" screen is open. The TV
 * serves a small page at a secret address (in the QR code); the page sends the chosen file back to the same address.
 * Nothing goes through the internet. Anything without the secret, too large or malformed gets an error and is dropped.
 */
class PhotoReceiver(private val preferredPort: Int, private val maxBytes: Int = 15 * 1024 * 1024) {

    /** An open receiver: the address for the QR code; [close] stops it. */
    class Session internal constructor(val url: String, private val socket: ServerSocket, private val job: Job) {
        fun close() {
            runCatching { socket.close() }
            job.cancel()
        }
    }

    /**
     * Opens the receiver on the TV's LAN address. [page] is the phone's page (already filled in), [onPhoto] gets the
     * bytes of each photo and returns whether it could be used.
     */
    suspend fun open(scope: CoroutineScope, page: () -> String, onPhoto: suspend (ByteArray) -> Boolean): Session = withContext(Dispatchers.IO) {
        val address = PhoneLogin.lanAddress() ?: throw UnreachableException("no lan address")
        val socket = ServerSocket().apply {
            reuseAddress = true
            runCatching { bind(InetSocketAddress(address, preferredPort)) }.getOrElse { bind(InetSocketAddress(address, 0)) }
        }
        val secret = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(24).also { SecureRandom().nextBytes(it) })
        val path = "/p/$secret"
        val job = scope.launch(Dispatchers.IO) {
            while (!socket.isClosed) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                runCatching { handle(client, path, page, onPhoto) }
                runCatching { client.close() }
            }
        }
        Session("http://${address.hostAddress}:${socket.localPort}$path", socket, job)
    }

    private suspend fun handle(client: Socket, path: String, page: () -> String, onPhoto: suspend (ByteArray) -> Boolean) {
        client.soTimeout = 20_000
        val input = client.getInputStream()
        val head = readHead(input) ?: return
        val lines = head.split("\r\n")
        val (method, target) = lines.first().split(' ').let { (it.getOrNull(0) ?: "") to (it.getOrNull(1) ?: "") }
        val headers = lines.drop(1).mapNotNull { l -> l.indexOf(':').takeIf { it > 0 }?.let { l.substring(0, it).trim().lowercase() to l.substring(it + 1).trim() } }.toMap()
        val out = client.getOutputStream()
        fun reply(status: String, type: String, body: String) {
            val bytes = body.toByteArray()
            out.write(("HTTP/1.1 $status\r\nContent-Type: $type\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n" +
                "Cache-Control: no-store\r\nX-Content-Type-Options: nosniff\r\nReferrer-Policy: no-referrer\r\n" +
                "Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; img-src blob:; connect-src 'self'\r\n\r\n").toByteArray())
            out.write(bytes)
            out.flush()
        }
        if (!MessageDigest.isEqual(target.toByteArray(), path.toByteArray())) return reply("404 Not Found", "text/plain", "")
        when (method) {
            "GET" -> reply("200 OK", "text/html; charset=utf-8", page())
            "POST" -> {
                val length = headers["content-length"]?.toIntOrNull() ?: return reply("411 Length Required", "application/json", """{"ok":false}""")
                if (length <= 0 || length > maxBytes) return reply("413 Content Too Large", "application/json", """{"ok":false,"reason":"size"}""")
                val body = ByteArray(length)
                var read = 0
                while (read < length) {
                    val n = input.read(body, read, length - read)
                    if (n < 0) return
                    read += n
                }
                val ok = onPhoto(body)
                reply(if (ok) "200 OK" else "415 Unsupported Media Type", "application/json", """{"ok":$ok}""")
            }
            else -> reply("405 Method Not Allowed", "text/plain", "")
        }
    }

    /** Reads up to the blank line after the headers, at most 8 KB. */
    private fun readHead(input: InputStream): String? {
        val buffer = java.io.ByteArrayOutputStream()
        var last4 = 0
        while (buffer.size() < 8192) {
            val b = input.read()
            if (b < 0) return null
            buffer.write(b)
            last4 = (last4 shl 8) or b
            if (last4 == 0x0D0A0D0A) return buffer.toString(Charsets.ISO_8859_1.name()).trimEnd()
        }
        return null
    }
}
