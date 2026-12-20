package nl.majikan.nidaconnect.tv

import nl.majikan.nidaconnect.tv.data.MdnsResolver.Companion.TYPE_A
import nl.majikan.nidaconnect.tv.data.MdnsResolver.Companion.TYPE_PTR
import nl.majikan.nidaconnect.tv.data.MdnsResolver.Dns
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MdnsTest {
    private fun bytes(vararg v: Int) = ByteArray(v.size) { v[it].toByte() }

    @Test fun `query asks one question for the name`() {
        val q = Dns.encodeQuery(0x1234, "ha.local", TYPE_A)
        assertEquals(0x12, q[0].toInt()); assertEquals(1, q[5].toInt())
        assertEquals("ha.local" to q.size - 4, Dns.readName(q, 12))
    }

    @Test fun `reads an A answer and a compressed PTR answer`() {
        // Response, no questions, two answers: ha.local A 192.168.0.200, and a PTR whose target points back at "ha.local".
        val header = bytes(0, 0, 0x84, 0, 0, 0, 0, 2, 0, 0, 0, 0)
        val name = bytes(2, 'h'.code, 'a'.code, 5, 'l'.code, 'o'.code, 'c'.code, 'a'.code, 'l'.code, 0)   // at offset 12
        val a = name + bytes(0, TYPE_A, 0x80, 1, 0, 0, 0, 120, 0, 4, 192, 168, 0, 200)
        val ptrOwner = bytes(3, '2'.code, '0'.code, '0'.code, 1, '0'.code, 3, '1'.code, '6'.code, '8'.code,
            3, '1'.code, '9'.code, '2'.code, 7) + "in-addr".toByteArray() + bytes(4) + "arpa".toByteArray() + bytes(0)
        val ptr = ptrOwner + bytes(0, TYPE_PTR, 0, 1, 0, 0, 0, 120, 0, 2, 0xC0, 12)
        val msg = header + a + ptr
        val forward = Dns.answers(msg, "ha.local")
        assertEquals(1, forward.size)
        assertArrayEquals(bytes(192, 168, 0, 200), forward[0].second as ByteArray)
        assertEquals(listOf(TYPE_PTR to "ha.local"), Dns.answers(msg, "200.0.168.192.in-addr.arpa"))
    }

    @Test fun `ignores queries and broken packets`() {
        assertTrue(Dns.answers(Dns.encodeQuery(1, "ha.local", TYPE_A), "ha.local").isEmpty())
        assertTrue(Dns.answers(bytes(0, 0, 0x84, 0, 0, 0, 0, 5, 0, 0, 0, 0, 3), "ha.local").isEmpty())
    }
}
