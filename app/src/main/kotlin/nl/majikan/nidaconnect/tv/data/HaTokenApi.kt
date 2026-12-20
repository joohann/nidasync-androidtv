package nl.majikan.nidaconnect.tv.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject

/** Raised when Home Assistant refuses a credential (revoked, expired, wrong code). */
class RejectedException(message: String) : Exception(message)

/** Home Assistant's OAuth endpoints (/auth/token, /auth/revoke). Form-encoded, as Home Assistant expects. */
class HaTokenApi(private val http: OkHttpClient) {

    data class Grant(val accessToken: String, val refreshToken: String?, val expiresInSeconds: Long)

    suspend fun exchange(server: String, code: String, clientId: String, verifier: String): Grant =
        grant(server, mapOf("grant_type" to "authorization_code", "code" to code, "client_id" to clientId, "code_verifier" to verifier))

    suspend fun refresh(server: String, refreshToken: String, clientId: String): Grant =
        grant(server, mapOf("grant_type" to "refresh_token", "refresh_token" to refreshToken, "client_id" to clientId))

    /** Best effort: forgetting the server should not fail because Home Assistant is offline. */
    suspend fun revoke(server: String, refreshToken: String) {
        runCatching { post(server, "auth/revoke", mapOf("token" to refreshToken)) }
    }

    suspend fun revokeCredential(credential: nl.majikan.nidaconnect.tv.domain.HaCredential) =
        revoke(credential.server, credential.refreshToken)

    private suspend fun grant(server: String, form: Map<String, String>): Grant {
        val (status, body) = post(server, "auth/token", form)
        if (status in 400..499) throw RejectedException("HTTP $status")
        if (status != 200) throw UnreachableException("HTTP $status")
        val json = runCatching { JSONObject(body) }.getOrNull() ?: throw UnreachableException("no json")
        val access = json.optString("access_token").takeIf { it.isNotEmpty() } ?: throw UnreachableException("no token")
        return Grant(access, json.optString("refresh_token").takeIf { it.isNotEmpty() }, json.optLong("expires_in", 1800))
    }

    private suspend fun post(server: String, path: String, form: Map<String, String>): Pair<Int, String> =
        withContext(Dispatchers.IO) {
            val body = FormBody.Builder().apply { form.entries.sortedBy { it.key }.forEach { (k, v) -> add(k, v) } }.build()
            val request = Request.Builder().url("${server.trimEnd('/')}/$path").post(body).build()
            try {
                http.newCall(request).execute().use { it.code to (it.body?.string() ?: "") }
            } catch (e: Exception) {
                throw UnreachableException("request failed", e)
            }
        }
}
