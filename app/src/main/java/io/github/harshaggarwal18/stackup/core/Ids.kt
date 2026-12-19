package io.github.harshaggarwal18.stackup.core

import java.security.SecureRandom

/** UUID version 7 (RFC 9562): 48-bit Unix milliseconds, then random bits. Sorts roughly by creation time. */
object Ids {
    private val random = SecureRandom()
    private val hex = "0123456789abcdef".toCharArray()

    fun newId(nowMs: Long = System.currentTimeMillis()): String {
        val b = ByteArray(16)
        random.nextBytes(b)
        for (i in 0 until 6) b[i] = (nowMs ushr (8 * (5 - i))).toByte()
        b[6] = ((b[6].toInt() and 0x0F) or 0x70).toByte()
        b[8] = ((b[8].toInt() and 0x3F) or 0x80).toByte()
        val out = StringBuilder(36)
        for (i in 0 until 16) {
            if (i == 4 || i == 6 || i == 8 || i == 10) out.append('-')
            out.append(hex[(b[i].toInt() ushr 4) and 0xF]).append(hex[b[i].toInt() and 0xF])
        }
        return out.toString()
    }
}
