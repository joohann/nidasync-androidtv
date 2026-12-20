package nl.majikan.nidaconnect.tv.data

import java.io.ByteArrayOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.SocketTimeoutException
import kotlin.random.Random

/**
 * Looks up ".local" names on the local network with multicast DNS. Android before 12 does not resolve them
 * itself, so `http://ha.local` (or whatever name a Home Assistant host has) would not connect without it.
 * Sends one-shot queries from an ordinary port; responders answer that port directly (RFC 6762, 6.7),
 * so no multicast lock or extra permission is needed.
 */
class MdnsResolver(private val timeoutMillis: Int = 1500) {

    /** The IPv4 address of a ".local" name, or null. */
    fun resolve(name: String): Inet4Address? =
        query(name.trimEnd('.'), TYPE_A).firstNotNullOfOrNull { (type, data) ->
            if (type == TYPE_A && data is ByteArray && data.size == 4) InetAddress.getByAddress(name, data) as Inet4Address else null
        }

    /**
     * The ".local" name of an IPv4 address, only when it resolves back to the same address, so a stale
     * record never sends the app to another machine (as the Mac app does).
     */
    fun reverse(ip: String): String? {
        val parts = ip.split('.')
        if (parts.size != 4 || parts.any { it.toIntOrNull() == null }) return null
        val name = query(parts.reversed().joinToString(".") + ".in-addr.arpa", TYPE_PTR)
            .firstNotNullOfOrNull { (type, data) -> (data as? String)?.takeIf { type == TYPE_PTR } }
            ?.trimEnd('.')?.lowercase() ?: return null
        if (!name.endsWith(".local")) return null
        return name.takeIf { resolve(it)?.hostAddress == ip }
    }

    private fun query(name: String, type: Int): List<Pair<Int, Any>> = runCatching {
        DatagramSocket().use { socket ->
            socket.soTimeout = timeoutMillis
            val id = Random.nextInt(1, 0xFFFF)
            val packet = Dns.encodeQuery(id, name, type)
            socket.send(DatagramPacket(packet, packet.size, InetAddress.getByName(MDNS_GROUP), MDNS_PORT))
            val buffer = ByteArray(9000)
            val deadline = System.currentTimeMillis() + timeoutMillis
            while (System.currentTimeMillis() < deadline) {
                val reply = DatagramPacket(buffer, buffer.size)
                try { socket.receive(reply) } catch (_: SocketTimeoutException) { break }
                val answers = Dns.answers(buffer.copyOf(reply.length), name)
                if (answers.isNotEmpty()) return@use answers
            }
            emptyList()
        }
    }.getOrDefault(emptyList())

    /** DNS message encoding and parsing; pure, so it is unit-tested. */
    object Dns {
        fun encodeQuery(id: Int, name: String, type: Int): ByteArray {
            val out = ByteArrayOutputStream()
            fun u16(v: Int) { out.write(v shr 8 and 0xFF); out.write(v and 0xFF) }
            u16(id); u16(0); u16(1); u16(0); u16(0); u16(0)
            name.split('.').filter { it.isNotEmpty() }.forEach { label ->
                val bytes = label.toByteArray(); out.write(bytes.size); out.write(bytes)
            }
            out.write(0)
            u16(type); u16(CLASS_IN)
            return out.toByteArray()
        }

        /** Answers for [name]: A records as 4 bytes, PTR records as the target name. */
        fun answers(msg: ByteArray, name: String): List<Pair<Int, Any>> {
            if (msg.size < 12 || msg[2].toInt() and 0x80 == 0) return emptyList()   // not a response
            fun u16(at: Int) = (msg[at].toInt() and 0xFF shl 8) or (msg[at + 1].toInt() and 0xFF)
            val questions = u16(4)
            val records = u16(6) + u16(8) + u16(10)
            var pos = 12
            repeat(questions) { pos = readName(msg, pos).second + 4 }
            val result = mutableListOf<Pair<Int, Any>>()
            repeat(records) {
                val (owner, afterName) = readName(msg, pos)
                if (afterName + 10 > msg.size) return result
                val type = u16(afterName)
                val length = u16(afterName + 8)
                val data = afterName + 10
                if (data + length > msg.size) return result
                if (owner.equals(name.trimEnd('.'), ignoreCase = true)) {
                    when (type) {
                        TYPE_A -> if (length == 4) result += type to msg.copyOfRange(data, data + 4)
                        TYPE_PTR -> result += type to readName(msg, data).first
                    }
                }
                pos = data + length
            }
            return result
        }

        /** Reads a possibly compressed name; returns it and the position after it. */
        fun readName(msg: ByteArray, start: Int): Pair<String, Int> {
            val labels = mutableListOf<String>()
            var pos = start
            var end = -1
            var jumps = 0
            while (pos < msg.size) {
                val len = msg[pos].toInt() and 0xFF
                when {
                    len == 0 -> { pos++; break }
                    len and 0xC0 == 0xC0 -> {
                        if (pos + 1 >= msg.size || ++jumps > 20) break
                        if (end < 0) end = pos + 2
                        pos = (len and 0x3F shl 8) or (msg[pos + 1].toInt() and 0xFF)
                    }
                    else -> {
                        if (pos + 1 + len > msg.size) break
                        labels += String(msg, pos + 1, len)
                        pos += 1 + len
                    }
                }
            }
            return labels.joinToString(".") to (if (end >= 0) end else pos)
        }
    }

    companion object {
        const val TYPE_A = 1
        const val TYPE_PTR = 12
        private const val CLASS_IN = 1
        private const val MDNS_GROUP = "224.0.0.251"
        private const val MDNS_PORT = 5353
    }
}
