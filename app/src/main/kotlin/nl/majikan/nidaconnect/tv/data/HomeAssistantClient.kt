package nl.majikan.nidaconnect.tv.data

import java.time.LocalDate
import nl.majikan.nidaconnect.tv.domain.HijriDate
import nl.majikan.nidaconnect.tv.domain.RamadanCountdown
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import nl.majikan.nidaconnect.tv.domain.HaCredential
import nl.majikan.nidaconnect.tv.domain.NidaEntities
import nl.majikan.nidaconnect.tv.domain.PreAdhan
import nl.majikan.nidaconnect.tv.domain.PrayerDay
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId

enum class Connection { CONNECTING, CONNECTED, UNREACHABLE, AUTH_FAILED, NIDA_NOT_FOUND }

data class HaSnapshot(
    val connection: Connection = Connection.CONNECTING,
    val today: PrayerDay? = null,
    val preAdhan: PreAdhan? = null,
    /** Nida's `ramadan_countdown_days`: from how many days before Ramadan the countdown shows. */
    val ramadanCountdownDays: Int = RamadanCountdown.DEFAULT_DAYS,
    /** The first of the next Ramadan, from `nida/get_calendar_month`. */
    val ramadanStart: LocalDate? = null,
    /** Nida's settings have arrived; until then the language stays as it was. */
    val settingsLoaded: Boolean = false,
    /** Nida's `language` setting: "auto" (the TV then follows its own language) or a language code. */
    val nidaLanguage: String? = null,
    /** Minutes before imsak that Home Assistant wakes the TVs (0 off); null when that helper is not in HA. */
    val tvWakeMinutes: Int? = null,
)

/** Hands out a valid access token; OAuth access tokens live about 30 minutes and are renewed shortly before. */
class HaAuth(private val credential: HaCredential, private val api: HaTokenApi) {
    private var cached: Pair<String, Instant>? = null

    suspend fun accessToken(forceRefresh: Boolean): String {
        val c = cached
        if (!forceRefresh && c != null && c.second.isAfter(Instant.now().plusSeconds(60))) return c.first
        val grant = api.refresh(credential.server, credential.refreshToken, credential.clientId)
        cached = grant.accessToken to Instant.now().plusSeconds(grant.expiresInSeconds)
        return grant.accessToken
    }
}

/**
 * Talks to Home Assistant's WebSocket API: signs in, finds Nida's sensors through the entity registry
 * (so renamed entities keep working), reads Nida's pre-adhan settings and subscribes to the sensors.
 * Reconnects with a growing pause. The same messages as the Mac app.
 */
class HomeAssistantClient(
    private val credential: HaCredential,
    private val auth: HaAuth,
    private val domain: String,
    private val reconnectSeconds: Long,
    private val maxReconnectSeconds: Long,
    private val scope: CoroutineScope,
    private val http: OkHttpClient,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
    /** The helper with the minutes before imsak that HA wakes the TVs; empty: not used. */
    private val tvWakeEntity: String = "",
) {
    private val _snapshot = MutableStateFlow(HaSnapshot())
    val snapshot: StateFlow<HaSnapshot> = _snapshot

    private var socket: WebSocket? = null
    private var ramadanYear: Int? = null
    private var job: Job? = null
    private var nextId = 1
    private val pending = mutableMapOf<Int, (Boolean, Any?) -> Unit>()
    private var entities = NidaEntities()
    private val states = mutableMapOf<String, String>()
    private var pause = reconnectSeconds
    private var retriedAuth = false

    fun start() {
        if (job != null) return
        job = scope.launch { open() }
    }

    fun stop() {
        job?.cancel(); job = null
        socket?.close(1000, null); socket = null
    }

    private fun wsUrl(): String = credential.server.trimEnd('/')
        .replaceFirst("https://", "wss://").replaceFirst("http://", "ws://") + "/api/websocket"

    private fun open() {
        _snapshot.update { it.copy(connection = Connection.CONNECTING) }
        synchronized(this) { pending.clear(); nextId = 1 }
        socket = http.newWebSocket(Request.Builder().url(wsUrl()).build(), object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                runCatching { handle(webSocket, JSONObject(text)) }
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = lost(webSocket, Connection.UNREACHABLE)
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = lost(webSocket, Connection.UNREACHABLE)
        })
    }

    private fun lost(webSocket: WebSocket, state: Connection) {
        if (webSocket != socket || job == null) return
        socket = null
        if (_snapshot.value.connection == Connection.AUTH_FAILED) return
        _snapshot.update { it.copy(connection = state) }
        val wait = pause
        pause = (pause * 2).coerceAtMost(maxReconnectSeconds)
        scope.launch { delay(wait * 1000); if (job != null && socket == null) open() }
    }

    private fun handle(ws: WebSocket, msg: JSONObject) {
        when (msg.optString("type")) {
            "auth_required" -> scope.launch { authenticate(ws, force = retriedAuth) }
            "auth_ok" -> { pause = reconnectSeconds; retriedAuth = false; discover(ws) }
            // Home Assistant closes the socket after this. Once: reconnect with a fresh token; twice: give up.
            "auth_invalid" -> if (!retriedAuth) retriedAuth = true
                else _snapshot.update { it.copy(connection = Connection.AUTH_FAILED) }
            "result" -> {
                val cb = synchronized(this) { pending.remove(msg.optInt("id")) }
                cb?.invoke(msg.optBoolean("success"), msg.opt("result"))
            }
            "event" -> msg.optJSONObject("event")?.let { applyEntityEvent(it) }
        }
    }

    private suspend fun authenticate(ws: WebSocket, force: Boolean) {
        val token = runCatching { auth.accessToken(force) }.getOrElse { e ->
            // A refused refresh token means signing in again; anything else is retried on reconnect.
            if (e is RejectedException) _snapshot.update { it.copy(connection = Connection.AUTH_FAILED) }
            ws.close(1000, null)
            return
        }
        ws.send(JSONObject().put("type", "auth").put("access_token", token).toString())
    }

    private fun send(ws: WebSocket, payload: JSONObject, callback: (Boolean, Any?) -> Unit) {
        val id = synchronized(this) { nextId++.also { pending[it] = callback } }
        ws.send(payload.put("id", id).toString())
    }

    private fun discover(ws: WebSocket) {
        send(ws, JSONObject().put("type", "config/entity_registry/list")) { ok, result ->
            val found = if (ok && result is JSONArray) NidaEntities.fromRegistry(result.toMaps(), domain) else NidaEntities()
            if (found.isComplete) subscribe(ws, found)
            else send(ws, JSONObject().put("type", "config_entries/get").put("domain", domain)) { ok2, r ->
                val entry = if (ok2 && r is JSONArray) r.optJSONObject(0)?.optString("entry_id")?.takeIf(String::isNotEmpty) else null
                subscribe(ws, NidaEntities.defaults(domain, entry))
            }
        }
    }

    private fun subscribe(ws: WebSocket, found: NidaEntities) {
        entities = found
        states.clear()
        found.entryId?.let { entry ->
            send(ws, JSONObject().put("type", "$domain/get_settings").put("entry_id", entry)) { ok, result ->
                if (ok && result is JSONObject) {
                    val o = result.toMap()
                    _snapshot.update {
                        it.copy(preAdhan = PreAdhan.fromNidaOptions(o), ramadanCountdownDays = RamadanCountdown.limit(o["ramadan_countdown_days"]),
                            nidaLanguage = o["language"] as? String, settingsLoaded = true)
                    }
                }
            }
        }
        val ids = found.all + listOf(tvWakeEntity).filter(String::isNotEmpty)
        send(ws, JSONObject().put("type", "subscribe_entities").put("entity_ids", JSONArray(ids))) { ok, _ ->
            if (!ok) _snapshot.update { it.copy(connection = Connection.NIDA_NOT_FOUND) }
        }
    }

    /** subscribe_entities sends compressed states: "a" (added, full), "c" (changed, diff), "r" (removed). */
    private fun applyEntityEvent(event: JSONObject) {
        event.optJSONObject("a")?.let { a -> a.keys().forEach { id -> a.optJSONObject(id)?.optString("s")?.let { states[id] = it } } }
        event.optJSONObject("c")?.let { c ->
            c.keys().forEach { id -> c.optJSONObject(id)?.optJSONObject("+")?.optString("s")?.takeIf(String::isNotEmpty)?.let { states[id] = it } }
        }
        event.optJSONArray("r")?.let { r -> (0 until r.length()).forEach { states.remove(r.optString(it)) } }
        val day = entities.day(states, zone())
        val wake = states[tvWakeEntity]?.toDoubleOrNull()?.toInt()
        _snapshot.update {
            if (day == null) it.copy(connection = Connection.NIDA_NOT_FOUND)
            else it.copy(connection = Connection.CONNECTED, today = day, tvWakeMinutes = wake)
        }
        day?.hijri?.let(RamadanCountdown::targetYear)?.let(::loadRamadanStart)
    }

    /** Sets the minutes before imsak that Home Assistant wakes the TVs; the subscription brings the new value back. */
    fun setTvWakeMinutes(minutes: Int) {
        val ws = socket ?: return
        if (tvWakeEntity.isEmpty()) return
        send(ws, JSONObject().put("type", "call_service").put("domain", "input_number").put("service", "set_value")
            .put("target", JSONObject().put("entity_id", tvWakeEntity)).put("service_data", JSONObject().put("value", minutes))) { _, _ -> }
    }

    /** Asks Nida once per hijri year for the calendar of that year's Ramadan, as the panel's countdown does. */
    private fun loadRamadanStart(hijriYear: Int) {
        if (ramadanYear == hijriYear) return
        val ws = socket ?: return
        ramadanYear = hijriYear
        send(ws, JSONObject().put("type", "$domain/get_calendar_month").put("hijri_month", HijriDate.RAMADAN).put("hijri_year", hijriYear)) { ok, result ->
            val days = (result as? JSONObject)?.optJSONArray("days")
            val first = days?.toMaps()?.firstOrNull { (it["hijri_day"] as? Number)?.toInt() == 1 }?.get("gregorian") as? String
            val start = first?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            if (!ok || start == null) ramadanYear = null // try again with the next state change
            else _snapshot.update { it.copy(ramadanStart = start) }
        }
    }
}

private fun JSONObject.toMap(): Map<String, Any?> = keys().asSequence().associateWith { k -> opt(k).takeUnless { it == JSONObject.NULL } }

private fun JSONArray.toMaps(): List<Map<String, Any?>> = (0 until length()).mapNotNull { optJSONObject(it)?.toMap() }
