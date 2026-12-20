package nl.majikan.nidaconnect.tv.data

import okhttp3.Dns
import okhttp3.OkHttpClient
import java.net.InetAddress
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

/** Resolves ".local" names with multicast DNS and everything else as usual. */
class LocalDns(private val mdns: MdnsResolver) : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        if (hostname.endsWith(".local", ignoreCase = true)) {
            mdns.resolve(hostname)?.let { return listOf(it) }
            throw UnknownHostException("$hostname not found on the local network")
        }
        return Dns.SYSTEM.lookup(hostname)
    }

    companion object {
        /** One client for everything that talks to Home Assistant, so ".local" works everywhere. */
        fun client(mdns: MdnsResolver): OkHttpClient = OkHttpClient.Builder()
            .dns(LocalDns(mdns))
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .pingInterval(30, TimeUnit.SECONDS)
            .build()
    }
}
