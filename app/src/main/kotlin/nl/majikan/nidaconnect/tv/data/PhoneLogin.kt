package nl.majikan.nidaconnect.tv.data

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import nl.majikan.nidaconnect.tv.domain.HaCredential
import java.net.Inet4Address
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

/** Raised when the phone's sign-in did not belong to this attempt, or Home Assistant reported an error. */
class LoginFailedException(message: String) : Exception(message)

/**
 * Signs in with Home Assistant's own login page, on the phone. The TV listens on its LAN address for the
 * duration of one sign-in; the QR code holds Home Assistant's authorize URL, whose client id and redirect
 * are this listener, so Home Assistant accepts them without fetching anything. PKCE keeps the code
 * useless to anyone but this TV, and the state ties the callback to this attempt.
 */
class PhoneLogin(
    private val preferredPort: Int,
    private val api: HaTokenApi,
    private val pages: CallbackPages,
    private val timeoutMillis: Long = 5 * 60_000L,
) {
    /** Texts of the page the phone shows after the redirect. */
    interface CallbackPages {
        fun success(): String
        fun failure(): String
    }

    data class Started(val authorizeUrl: String, val result: suspend () -> HaCredential)

    /** Opens the listener and returns the URL for the QR code; [Started.result] waits for the phone. */
    suspend fun start(server: String): Started = withContext(Dispatchers.IO) {
        val address = lanAddress() ?: throw LoginFailedException("no lan address")
        val socket = ServerSocket().apply {
            reuseAddress = true
            runCatching { bind(InetSocketAddress(address, preferredPort)) }.getOrElse { bind(InetSocketAddress(address, 0)) }
        }
        val base = "http://${address.hostAddress}:${socket.localPort}"
        val clientId = "$base/"
        val redirect = "$base/callback"
        val state = randomToken()
        val verifier = randomToken()
        val url = "${server.trimEnd('/')}/auth/authorize?" + listOf(
            "response_type" to "code", "client_id" to clientId, "redirect_uri" to redirect, "state" to state,
            "code_challenge" to challenge(verifier), "code_challenge_method" to "S256",
        ).joinToString("&") { (k, v) -> "$k=${URLEncoder.encode(v, "UTF-8")}" }

        Started(url) {
            try {
                val code = withTimeout(timeoutMillis) { waitForCode(socket, state) }
                val grant = api.exchange(server, code, clientId, verifier)
                HaCredential(server, grant.refreshToken ?: throw RejectedException("no refresh token"), clientId)
            } finally {
                runCatching { socket.close() }
            }
        }
    }

    /** Serves requests until a valid callback arrives; anything else gets a 404 and is ignored. */
    private suspend fun waitForCode(socket: ServerSocket, state: String): String = coroutineScope {
        val done = CompletableDeferred<String>()
        launch(Dispatchers.IO) {
            while (!done.isCompleted) {
                val client = runCatching { socket.accept() }.getOrNull() ?: break
                runCatching { handle(client, state, done) }
                runCatching { client.close() }
            }
        }
        try {
            done.await()
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun handle(client: Socket, state: String, done: CompletableDeferred<String>) {
        client.soTimeout = 10_000
        val line = client.getInputStream().bufferedReader().readLine() ?: return
        val target = line.split(' ').getOrNull(1) ?: return
        val out = client.getOutputStream()
        fun reply(status: String, html: String) {
            val body = html.toByteArray()
            out.write("HTTP/1.1 $status\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${body.size}\r\nConnection: close\r\nCache-Control: no-store\r\n\r\n".toByteArray())
            out.write(body)
            out.flush()
        }
        if (!target.startsWith("/callback?")) return reply("404 Not Found", "")
        val query = parseQuery(target.substringAfter('?'))
        val code = query["code"]
        when {
            query["state"] != state -> reply("400 Bad Request", pages.failure())
            code.isNullOrEmpty() -> {
                reply("200 OK", pages.failure())
                done.completeExceptionally(LoginFailedException(query["error"] ?: "denied"))
            }
            else -> {
                reply("200 OK", pages.success())
                done.complete(code)
            }
        }
    }

    companion object {
        fun parseQuery(q: String): Map<String, String> = q.split('&').mapNotNull {
            val k = it.substringBefore('=', "").takeIf(String::isNotEmpty) ?: return@mapNotNull null
            URLDecoder.decode(k, "UTF-8") to URLDecoder.decode(it.substringAfter('=', ""), "UTF-8")
        }.toMap()

        fun challenge(verifier: String): String =
            base64url(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))

        private fun randomToken(): String = base64url(ByteArray(32).also { SecureRandom().nextBytes(it) })

        private fun base64url(bytes: ByteArray): String = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(bytes)

        /** The TV's private IPv4 address on Wi-Fi or Ethernet, which the phone can reach. */
        fun lanAddress(): Inet4Address? = NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback && !it.isVirtual }
            .flatMap { it.inetAddresses.toList() }
            .filterIsInstance<Inet4Address>()
            .firstOrNull { it.isSiteLocalAddress }
    }
}
