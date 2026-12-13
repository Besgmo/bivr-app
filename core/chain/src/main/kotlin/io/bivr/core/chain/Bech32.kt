package io.bivr.core.chain

/** True for a well formed `g1…` account address, checksum included. */
fun isGnoAddress(text: String): Boolean = text.startsWith("g1") && text.length == 40 && Bech32.checks("g", text.drop(2))

/** Bech32 encoding (BIP-173), as used by Gno addresses. */
internal object Bech32 {
    private const val CHARSET = "qpzry9x8gf2tvdw0s3jn54khce6mua7l"
    private val GENERATOR = intArrayOf(0x3b6a57b2, 0x26508e6d, 0x1ea119fa, 0x3d4233dd, 0x2a1462b3)

    fun encode(prefix: String, data: ByteArray): String {
        val words = toFiveBits(data)
        val checksum = checksum(prefix, words)
        return buildString {
            append(prefix).append('1')
            (words + checksum).forEach { append(CHARSET[it]) }
        }
    }

    /** Whether [data], the part after the `1`, carries the right checksum for [prefix]. */
    fun checks(prefix: String, data: String): Boolean {
        val words = data.map { CHARSET.indexOf(it) }
        return words.none { it < 0 } && polymod(expand(prefix) + words) == 1
    }

    private fun expand(prefix: String): List<Int> = prefix.map { it.code shr 5 } + 0 + prefix.map { it.code and 31 }

    private fun toFiveBits(data: ByteArray): List<Int> {
        val out = mutableListOf<Int>()
        var buffer = 0
        var bits = 0
        for (byte in data) {
            buffer = (buffer shl 8) or (byte.toInt() and 0xff)
            bits += 8
            while (bits >= 5) {
                bits -= 5
                out += (buffer shr bits) and 31
            }
        }
        if (bits > 0) out += (buffer shl (5 - bits)) and 31
        return out
    }

    private fun polymod(values: List<Int>): Int {
        var chk = 1
        for (value in values) {
            val top = chk ushr 25
            chk = ((chk and 0x1ffffff) shl 5) xor value
            for (i in 0 until 5) if ((top ushr i) and 1 == 1) chk = chk xor GENERATOR[i]
        }
        return chk
    }

    private fun checksum(prefix: String, words: List<Int>): List<Int> {
        val mod = polymod(expand(prefix) + words + List(6) { 0 }) xor 1
        return List(6) { (mod shr (5 * (5 - it))) and 31 }
    }
}
