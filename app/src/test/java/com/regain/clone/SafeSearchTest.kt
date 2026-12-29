package com.regain.clone

import com.regain.clone.data.engine.SafeSearch
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SafeSearchTest {

    private fun bytes(vararg values: Int) = ByteArray(values.size) { values[it].toByte() }

    @Test
    fun `search engines map to their filtered hosts`() {
        val google = "forcesafesearch.google.com"
        assertEquals(google, SafeSearch.safeHostFor("www.google.com"))
        assertEquals(google, SafeSearch.safeHostFor("google.com"))
        assertEquals(google, SafeSearch.safeHostFor("WWW.Google.CO.IN."))
        assertEquals(google, SafeSearch.safeHostFor("www.google.com.au"))
        assertEquals(google, SafeSearch.safeHostFor("www.google.de"))
        assertEquals("strict.bing.com", SafeSearch.safeHostFor("www.bing.com"))
        assertEquals("safe.duckduckgo.com", SafeSearch.safeHostFor("duckduckgo.com"))
    }

    @Test
    fun `other hosts are left alone`() {
        listOf(
            "mail.google.com",
            "google.io",
            "www.google.com.evil.example",
            "notgoogle.com",
            "forcesafesearch.google.com",
            "safe.duckduckgo.com",
            "example.com",
        ).forEach { assertNull(it, SafeSearch.safeHostFor(it)) }
    }

    @Test
    fun `a built query states its type`() {
        val query = SafeSearch.buildQuery(0x1234, "strict.bing.com", SafeSearch.TYPE_AAAA)
        assertEquals(SafeSearch.TYPE_AAAA, SafeSearch.questionType(query))
        assertEquals(12 + 17 + 4, query.size)
    }

    @Test
    fun `addresses are read past an alias record`() {
        val question = SafeSearch.buildQuery(7, "a.io", SafeSearch.TYPE_A)
        val alias = bytes(0xC0, 0x0C, 0, 5, 0, 1, 0, 0, 0, 60, 0, 4, 1, 'b'.code, 0xC0, 0x0E)
        val address = bytes(0xC0, 0x0C, 0, 1, 0, 1, 0, 0, 0, 60, 0, 4, 216, 239, 38, 120)
        val reply = question + alias + address
        reply[7] = 2 // two answers

        val found = SafeSearch.addressesOf(reply, SafeSearch.TYPE_A)

        assertEquals(1, found.size)
        assertArrayEquals(bytes(216, 239, 38, 120), found.first())
    }

    @Test
    fun `reply keeps the asked name and carries the safe address`() {
        // A trailing EDNS record, as real resolvers send, must not survive into the reply.
        val query = SafeSearch.buildQuery(0x0A0B, "www.google.com", SafeSearch.TYPE_A) +
            bytes(0, 0, 41, 16, 0, 0, 0, 0, 0, 0, 0)
        query[11] = 1
        val address = bytes(216, 239, 38, 120)

        val reply = SafeSearch.buildAddressReply(query, listOf(address))

        assertNotNull(reply)
        reply!!
        assertArrayEquals(query.copyOfRange(0, 2), reply.copyOfRange(0, 2))
        assertEquals(0x81, reply[2].toInt() and 0xFF)
        assertEquals(0x80, reply[3].toInt() and 0xFF)
        assertEquals(1, reply[7].toInt()) // one answer
        assertEquals(0, reply[11].toInt()) // no additional records
        assertArrayEquals(address, SafeSearch.addressesOf(reply, SafeSearch.TYPE_A).single())
    }

    @Test
    fun `an empty reply has no answers and no error`() {
        val query = SafeSearch.buildQuery(1, "www.google.com", 65) // HTTPS record
        val reply = SafeSearch.buildAddressReply(query, emptyList())!!
        assertEquals(query.size, reply.size)
        assertEquals(0, reply[7].toInt())
        assertEquals(0, reply[3].toInt() and 0x0F)
    }

    @Test
    fun `malformed messages are refused rather than read past the end`() {
        val short = bytes(1, 2, 3)
        val cutName = SafeSearch.buildQuery(1, "example.com", SafeSearch.TYPE_A).copyOf(15)
        listOf(short, cutName).forEach {
            assertEquals(-1, SafeSearch.questionType(it))
            assertNull(SafeSearch.buildAddressReply(it, emptyList()))
            assertEquals(0, SafeSearch.addressesOf(it, SafeSearch.TYPE_A).size)
        }
    }
}
