package nl.majikan.nidaconnect.tv.data

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.launch
import java.net.URI
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import nl.majikan.nidaconnect.tv.domain.DiscoveredServer
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Home Assistant announces itself as `_home-assistant._tcp`, with its own address in the TXT record
 * (`internal_url`, `base_url`), as the Mac app uses. An IP address is replaced by the host's ".local"
 * name when it has one (ha.local, homeassistant.local, …), so the address keeps working when the IP
 * changes. Emits the list found so far.
 */
class ServerDiscovery(context: Context, private val mdns: MdnsResolver) {
    private val nsd = context.getSystemService(Context.NSD_SERVICE) as NsdManager

    fun servers(): Flow<List<DiscoveredServer>> = callbackFlow {
        val found = linkedMapOf<String, DiscoveredServer>()
        // NsdManager resolves one service at a time on older Android.
        val queue = ConcurrentLinkedQueue<NsdServiceInfo>()
        val resolving = AtomicBoolean(false)

        fun next() {
            if (!resolving.compareAndSet(false, true)) return
            val info = queue.poll() ?: run { resolving.set(false); return }
            @Suppress("DEPRECATION")
            nsd.resolveService(info, object : NsdManager.ResolveListener {
                override fun onResolveFailed(s: NsdServiceInfo, error: Int) { resolving.set(false); next() }
                override fun onServiceResolved(s: NsdServiceInfo) {
                    val txt = s.attributes.mapValues { (_, v) -> v?.let { String(it) } ?: "" }
                    val url = listOf("internal_url", "base_url").firstNotNullOfOrNull { txt[it]?.takeIf(String::isNotBlank) }
                        ?: s.host?.hostAddress?.let { "http://$it:${s.port}" }
                    if (url != null) {
                        val name = txt["location_name"]?.takeIf(String::isNotBlank) ?: s.serviceName
                        launch(Dispatchers.IO) {
                            val named = withLocalName(url)
                            synchronized(found) {
                                if (found.values.none { it.url == named }) found[url] = DiscoveredServer(name, named)
                                trySend(found.values.toList())
                            }
                        }
                    }
                    resolving.set(false)
                    next()
                }
            })
        }

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(type: String) {}
            override fun onDiscoveryStopped(type: String) {}
            override fun onStartDiscoveryFailed(type: String, error: Int) {}
            override fun onStopDiscoveryFailed(type: String, error: Int) {}
            override fun onServiceLost(info: NsdServiceInfo) {}
            override fun onServiceFound(info: NsdServiceInfo) { queue.add(info); next() }
        }
        trySend(emptyList())
        nsd.discoverServices(SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        awaitClose { runCatching { nsd.stopServiceDiscovery(listener) } }
    }

    /** `http://192.168.0.200:8123` -> `http://ha.local:8123` when mDNS knows that name for the IP. */
    private fun withLocalName(url: String): String {
        val uri = runCatching { URI(url) }.getOrNull() ?: return url
        val host = uri.host ?: return url
        val name = mdns.reverse(host) ?: return url
        return URI(uri.scheme, null, name, uri.port, uri.path, null, null).toString().trimEnd('/')
    }

    private companion object {
        const val SERVICE_TYPE = "_home-assistant._tcp"
    }
}
