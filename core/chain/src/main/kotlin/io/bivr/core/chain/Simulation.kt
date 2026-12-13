package io.bivr.core.chain

/**
 * What a dry run of a transaction returned: the node's `sdk.Result` in amino
 * (protobuf compatible) binary. Only the gas and the failure are read.
 */
internal data class Simulation(
    val gasUsed: Long,
    /** The type of the error, such as `/std.OutOfGasError`; null when it ran. */
    val errorType: String?,
    val log: String,
) {
    companion object {
        fun parse(bytes: ByteArray): Simulation {
            var gasUsed = 0L
            var errorType: String? = null
            var log = ""
            fields(bytes) { field, number, data ->
                if (field == 3) gasUsed = (number ushr 1) xor -(number and 1) // zigzag
                if (field == 1 && data != null) {
                    // ResponseBase: the error is field 1, the log field 4.
                    fields(data) { inner, _, value ->
                        if (inner == 1 && value != null) {
                            errorType = ""
                            fields(value) { any, _, text ->
                                if (any == 1 && text != null) errorType = text.toString(Charsets.UTF_8)
                            }
                        }
                        if (inner == 4 && value != null) log = value.toString(Charsets.UTF_8)
                    }
                }
            }
            return Simulation(gasUsed, errorType, log)
        }

        /** Walks a message: a varint field comes as a number, a length-delimited one as bytes. */
        private fun fields(bytes: ByteArray, each: (field: Int, number: Long, data: ByteArray?) -> Unit) {
            var at = 0
            fun varint(): Long {
                var value = 0L
                var shift = 0
                while (at < bytes.size) {
                    val byte = bytes[at++].toInt()
                    value = value or ((byte and 0x7f).toLong() shl shift)
                    if (byte and 0x80 == 0) break
                    shift += 7
                }
                return value
            }
            while (at < bytes.size) {
                val key = varint().toInt()
                when (key and 7) {
                    0 -> each(key ushr 3, varint(), null)
                    2 -> {
                        val size = varint().toInt().coerceIn(0, bytes.size - at)
                        each(key ushr 3, 0, bytes.copyOfRange(at, at + size))
                        at += size
                    }
                    else -> return // a kind this result never holds
                }
            }
        }
    }
}
