package io.bivr.core.chain

import java.io.ByteArrayOutputStream

/** The one thing a transaction does. */
sealed interface GnoMsg

/** One call of a realm function, `vm.m_call` on the wire. */
data class GnoCall(
    val pkgPath: String,
    val func: String,
    val args: List<String> = emptyList(),
    /** Coins sent with the call, in ugnot. */
    val sendUgnot: Long = 0,
) : GnoMsg

/** Coins from the signer to another account, `bank.MsgSend` on the wire. */
data class GnoTransfer(val to: String, val ugnot: Long) : GnoMsg

/**
 * Builds and signs a Gno transaction holding one message.
 *
 * The signature covers a JSON sign document with sorted keys; the chain receives
 * the transaction in amino (protobuf compatible) binary form. Both are written
 * out here for the two message types the app needs.
 */
internal object GnoTx {

    fun signed(
        key: GnoKey,
        msg: GnoMsg,
        chainId: String,
        accountNumber: Long,
        sequence: Long,
        gasWanted: Long,
        gasFeeUgnot: Long,
    ): ByteArray {
        val signature = key.sign(
            signDoc(key.address, msg, chainId, accountNumber, sequence, gasWanted, gasFeeUgnot)
                .toByteArray(Charsets.UTF_8),
        )

        val fee = Proto()
            .sint64(1, gasWanted)
            .string(2, coins(gasFeeUgnot))

        val publicKey = any("/tm.PubKeySecp256k1", Proto().bytes(1, key.publicKey))

        return Proto()
            .message(1, any(typeUrl(msg), body(key.address, msg)))
            .message(2, fee)
            .message(3, Proto().message(1, publicKey).bytes(2, signature))
            .toByteArray()
    }

    private fun typeUrl(msg: GnoMsg): String = when (msg) {
        is GnoCall -> "/vm.m_call"
        is GnoTransfer -> "/bank.MsgSend"
    }

    private fun body(from: String, msg: GnoMsg): Proto = when (msg) {
        is GnoCall -> Proto()
            .string(1, from)
            .string(2, coins(msg.sendUgnot))
            .string(4, msg.pkgPath)
            .string(5, msg.func)
            .also { proto -> msg.args.forEach { proto.bytes(6, it.toByteArray(Charsets.UTF_8)) } }
        is GnoTransfer -> Proto()
            .string(1, from)
            .string(2, msg.to)
            .string(3, coins(msg.ugnot))
    }

    fun signDoc(
        caller: String,
        msg: GnoMsg,
        chainId: String,
        accountNumber: Long,
        sequence: Long,
        gasWanted: Long,
        gasFeeUgnot: Long,
    ): String {
        val message = when (msg) {
            is GnoCall -> {
                val args =
                    if (msg.args.isEmpty()) ""
                    else "\"args\":[${msg.args.joinToString(",") { quote(it) }}],"
                "{\"@type\":\"/vm.m_call\",$args\"caller\":${quote(caller)}," +
                    "\"func\":${quote(msg.func)},\"max_deposit\":\"\"," +
                    "\"pkg_path\":${quote(msg.pkgPath)},\"send\":${quote(coins(msg.sendUgnot))}}"
            }
            is GnoTransfer ->
                "{\"@type\":\"/bank.MsgSend\",\"amount\":${quote(coins(msg.ugnot))}," +
                    "\"from_address\":${quote(caller)},\"to_address\":${quote(msg.to)}}"
        }
        return "{\"account_number\":\"$accountNumber\",\"chain_id\":${quote(chainId)}," +
            "\"fee\":{\"amount\":[{\"amount\":\"$gasFeeUgnot\",\"denom\":\"ugnot\"}],\"gas\":\"$gasWanted\"}," +
            "\"memo\":\"\",\"msgs\":[$message],\"sequence\":\"$sequence\"}"
    }

    private fun coins(ugnot: Long): String = if (ugnot == 0L) "" else "${ugnot}ugnot"

    /** A JSON string written the way the chain's Go encoder writes it. */
    private fun quote(text: String): String = buildString {
        append('"')
        for (c in text) {
            when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '<', '>', '&', ' ', ' ' -> append("\\u%04x".format(c.code))
                else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
            }
        }
        append('"')
    }

    private fun any(typeUrl: String, value: Proto): Proto =
        Proto().string(1, typeUrl).message(2, value)

    /** Just enough protobuf: strings, bytes, nested messages and sint64. */
    private class Proto {
        private val out = ByteArrayOutputStream()

        fun bytes(field: Int, value: ByteArray): Proto = apply {
            varint((field.toLong() shl 3) or 2)
            varint(value.size.toLong())
            out.write(value)
        }

        /** Empty strings are left out, as amino does. */
        fun string(field: Int, value: String): Proto =
            if (value.isEmpty()) this else bytes(field, value.toByteArray(Charsets.UTF_8))

        fun message(field: Int, value: Proto): Proto = bytes(field, value.toByteArray())

        fun sint64(field: Int, value: Long): Proto = apply {
            if (value != 0L) {
                varint(field.toLong() shl 3)
                varint((value shl 1) xor (value shr 63))
            }
        }

        fun toByteArray(): ByteArray = out.toByteArray()

        private fun varint(value: Long) {
            var rest = value
            while (rest and 0x7fL.inv() != 0L) {
                out.write(((rest and 0x7f) or 0x80).toInt())
                rest = rest ushr 7
            }
            out.write(rest.toInt())
        }
    }
}
