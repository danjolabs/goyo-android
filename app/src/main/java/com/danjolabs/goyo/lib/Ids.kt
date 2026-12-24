package com.danjolabs.goyo.lib

import java.security.SecureRandom
import java.time.Clock
import java.time.Instant

/**
 * Every entity's id: a UUIDv7 string made on the device (RFC 9562). The first 48 bits are the Unix time in
 * milliseconds, so ids made later sort later; the rest is random, so two devices never make the same id. A server
 * can take them as they are, which makes items created offline keep their id after sync.
 */
typealias Id = String

object Ids {
    private val random = SecureRandom()

    /** A new UUIDv7 at [clock]'s current time. */
    fun new(clock: Clock = Clock.systemUTC()): Id {
        val millis = clock.millis()
        val bytes = ByteArray(16).also(random::nextBytes)
        for (i in 0 until 6) bytes[i] = (millis ushr (8 * (5 - i))).toByte()
        bytes[6] = ((bytes[6].toInt() and 0x0F) or 0x70).toByte() // version 7
        bytes[8] = ((bytes[8].toInt() and 0x3F) or 0x80).toByte() // variant 10
        return format(bytes)
    }

    /**
     * A fixed id for sample data and tests: [n] in the last 12 hex digits of a version-7 UUID with a zero
     * timestamp ("00000000-0000-7000-8000-000000000065" for 101). Valid UUIDs, readable in a debugger, and the
     * same on every run so screenshot tests and tests that open sample 101 can name it.
     */
    fun sample(n: Long): Id = "00000000-0000-7000-8000-%012x".format(n)

    /**
     * The first default area's id, the same on every device, so two devices that each start empty make the same
     * area instead of two. With an account, the server makes it per user (derived from the user's id) and the
     * local one is mapped onto it at sign-in.
     */
    const val DEFAULT_AREA: Id = "00000000-0000-7000-8000-000000000001"

    /** Whether [s] is a UUID string (any version), lower case, in the 8-4-4-4-12 form. */
    fun isValid(s: String): Boolean = UUID_PATTERN.matches(s)

    /** When a UUIDv7 was made; null for a [sample]'s zero time and for anything else. */
    internal fun madeAt(id: Id): Instant? {
        if (!isValid(id) || id[14] != '7') return null
        val millis = (id.substring(0, 8) + id.substring(9, 13)).toLong(16)
        return Instant.ofEpochMilli(millis).takeIf { millis > 0 }
    }

    private val UUID_PATTERN = Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")

    private fun format(b: ByteArray): String {
        val hex = b.joinToString("") { "%02x".format(it) }
        return "${hex.substring(
            0,
            8,
        )}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-${hex.substring(16, 20)}-${hex.substring(20)}"
    }
}

/** Shorthand for [Ids.sample] in sample data and tests. */
fun sampleId(n: Long): Id = Ids.sample(n)
fun sampleId(n: Int): Id = Ids.sample(n.toLong())
