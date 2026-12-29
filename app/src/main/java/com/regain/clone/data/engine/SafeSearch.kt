package com.regain.clone.data.engine

import java.util.Locale

/**
 * DNS-level safe search. Search engines publish a second host that serves only filtered results,
 * so answering their usual name with that host's address turns filtering on for every browser and
 * app that uses the phone's DNS.
 */
object SafeSearch {

    const val TYPE_A = 1
    const val TYPE_AAAA = 28

    private const val CLASS_IN = 1
    private const val HEADER_SIZE = 12
    private const val TTL_SECONDS = 60

    // Only the "www." names of Google's country sites: the bare ones just redirect there,
    // and a looser match would also catch unrelated hosts such as google.io.
    private val googleSearch = Regex("""www\.google\.(com|[a-z]{2}|(co|com)\.[a-z]{2})""")

    /** The filtered host that should answer for [domain], or null if it isn't a search engine. */
    fun safeHostFor(domain: String): String? {
        val host = domain.trim().lowercase(Locale.ROOT).removeSuffix(".")
        return when {
            host == "google.com" || googleSearch.matches(host) -> "forcesafesearch.google.com"
            host == "bing.com" || host == "www.bing.com" -> "strict.bing.com"
            host == "duckduckgo.com" || host == "www.duckduckgo.com" -> "safe.duckduckgo.com"
            else -> null
        }
    }

    /** The record type a query asks for, or -1 if the message is malformed. */
    fun questionType(query: ByteArray): Int {
        val end = questionEnd(query)
        return if (end < 0) -1 else readUInt16(query, end - 4)
    }

    /** A plain recursive query for [host]. */
    fun buildQuery(id: Int, host: String, type: Int): ByteArray {
        val labels = host.split('.')
        val out = ByteArray(HEADER_SIZE + labels.sumOf { it.length + 1 } + 1 + 4)
        writeUInt16(out, 0, id)
        out[2] = 0x01 // recursion desired
        writeUInt16(out, 4, 1) // one question
        var at = HEADER_SIZE
        for (label in labels) {
            out[at++] = label.length.toByte()
            for (char in label) out[at++] = char.code.toByte()
        }
        at++ // root label
        writeUInt16(out, at, type)
        writeUInt16(out, at + 2, CLASS_IN)
        return out
    }

    /** Every address of [type] in a reply's answer section. Aliases and malformed records are skipped. */
    fun addressesOf(reply: ByteArray, type: Int): List<ByteArray> {
        var at = questionEnd(reply)
        if (at < 0) return emptyList()
        val wanted = if (type == TYPE_AAAA) 16 else 4
        val found = mutableListOf<ByteArray>()
        repeat(readUInt16(reply, 6)) {
            at = nameEnd(reply, at)
            if (at < 0 || at + 10 > reply.size) return found
            val recordType = readUInt16(reply, at)
            val length = readUInt16(reply, at + 8)
            at += 10
            if (at + length > reply.size) return found
            if (recordType == type && length == wanted) found += reply.copyOfRange(at, at + length)
            at += length
        }
        return found
    }

    /**
     * Answers [query] with [addresses], under the name the caller asked for. An empty list means
     * "that name exists but has no such record", which is what keeps unfiltered answers out.
     */
    fun buildAddressReply(query: ByteArray, addresses: List<ByteArray>): ByteArray? {
        val end = questionEnd(query)
        if (end < 0) return null
        val type = readUInt16(query, end - 4)
        val size = end + addresses.sumOf { 12 + it.size }
        val out = query.copyOf(size)
        out[2] = ((query[2].toInt() and 0x01) or 0x80).toByte() // response, recursion desired kept
        out[3] = 0x80.toByte() // recursion available, no error
        writeUInt16(out, 4, 1)
        writeUInt16(out, 6, addresses.size)
        writeUInt16(out, 8, 0)
        writeUInt16(out, 10, 0)
        var at = end
        for (address in addresses) {
            writeUInt16(out, at, 0xC000 or HEADER_SIZE) // name: pointer back to the question
            writeUInt16(out, at + 2, type)
            writeUInt16(out, at + 4, CLASS_IN)
            writeUInt16(out, at + 6, 0)
            writeUInt16(out, at + 8, TTL_SECONDS)
            writeUInt16(out, at + 10, address.size)
            address.copyInto(out, at + 12)
            at += 12 + address.size
        }
        return out
    }

    /** Index just past the first question, or -1. */
    private fun questionEnd(message: ByteArray): Int {
        if (message.size < HEADER_SIZE) return -1
        val name = nameEnd(message, HEADER_SIZE)
        return if (name < 0 || name + 4 > message.size) -1 else name + 4
    }

    /** Index just past the name starting at [start], or -1. A compression pointer ends a name. */
    private fun nameEnd(message: ByteArray, start: Int): Int {
        var at = start
        while (at < message.size) {
            val length = message[at].toInt() and 0xFF
            when {
                length == 0 -> return at + 1
                length and 0xC0 == 0xC0 -> return if (at + 2 <= message.size) at + 2 else -1
                else -> at += 1 + length
            }
        }
        return -1
    }

    private fun readUInt16(data: ByteArray, at: Int): Int =
        ((data[at].toInt() and 0xFF) shl 8) or (data[at + 1].toInt() and 0xFF)

    private fun writeUInt16(data: ByteArray, at: Int, value: Int) {
        data[at] = (value ushr 8).toByte()
        data[at + 1] = value.toByte()
    }
}
