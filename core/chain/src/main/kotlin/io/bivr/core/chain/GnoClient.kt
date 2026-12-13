package io.bivr.core.chain

import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject

/** Why a chain request did not do what was asked. */
sealed class GnoError(message: String, cause: Throwable? = null) : Exception(message, cause) {
    /** The node could not be reached or answered with something unreadable. */
    class Network(cause: Throwable? = null) : GnoError("the network did not answer", cause)

    /** The account has never received coins, or not enough for this call. */
    class NotEnoughCoins : GnoError("not enough GNOT")

    /** The chain or the realm refused the transaction; [reason] is its message. */
    class Rejected(val reason: String) : GnoError(reason)
}

/** A transaction that made it into a block. */
data class GnoReceipt(val hash: String, val height: Long, val gasUsed: Long)

/** Talks JSON-RPC to one Gno node: reads state and sends signed calls. */
class GnoClient(
    private val rpcUrl: String,
    private val chainId: String,
) {
    /** Calls are sent one at a time, so two of them never reuse a sequence. */
    private val sending = Mutex()

    suspend fun balanceUgnot(address: String): Long {
        val text = query("bank/balances/$address", "")
        return Regex("(\\d+)ugnot").find(text)?.groupValues?.get(1)?.toLong() ?: 0L
    }

    /** Evaluates a realm function that returns a string, such as `Pools()`. */
    suspend fun evalString(pkgPath: String, expression: String): String {
        val text = query("vm/qeval", "$pkgPath.$expression").trim()
        if (!text.startsWith("(\"") || !text.endsWith("\" string)")) throw GnoError.Network()
        val quoted = text.substring(1, text.length - " string)".length)
        return Json.parseToJsonElement(quoted).jsonPrimitive.content
    }

    /**
     * Signs [msg], runs it dry on the node to learn its gas, then broadcasts it
     * and waits for its block. The fee is what the chain asks for that much gas,
     * and a call the realm would refuse fails in the dry run, before it costs one.
     */
    suspend fun send(key: GnoKey, msg: GnoMsg): GnoReceipt = sending.withLock {
        val account = account(key.address) ?: throw GnoError.NotEnoughCoins()
        val gasWanted = gasLimit(dryRun(key, msg, account))
        val tx = GnoTx.signed(key, msg, chainId, account.number, account.sequence, gasWanted, feeUgnot(gasWanted))
        val result = rpc("broadcast_tx_commit", buildJsonObject { put("tx", Base64.getEncoder().encodeToString(tx)) })

        for (stage in listOf("check_tx", "deliver_tx")) {
            val response = result[stage]?.jsonObject?.get("ResponseBase")?.jsonObject ?: throw GnoError.Network()
            val error = response["Error"]
            if (error != null && error !is JsonNull) {
                throw failure(kind(error), response["Log"]?.jsonPrimitive?.contentOrNull.orEmpty())
            }
        }
        GnoReceipt(
            hash = result["hash"]?.jsonPrimitive?.contentOrNull.orEmpty(),
            height = result["height"]?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0,
            gasUsed = result["deliver_tx"]?.jsonObject?.get("GasUsed")?.jsonPrimitive?.contentOrNull?.toLongOrNull() ?: 0,
        )
    }

    /** The fee [send] would charge for [msg] as things stand, in ugnot. */
    suspend fun estimateFee(key: GnoKey, msg: GnoMsg): Long = sending.withLock {
        val account = account(key.address) ?: throw GnoError.NotEnoughCoins()
        feeUgnot(gasLimit(dryRun(key, msg, account)))
    }

    /** Executes [msg] without committing it and returns the gas it used. */
    private suspend fun dryRun(key: GnoKey, msg: GnoMsg, account: Account): Long {
        // A dry run is not held to the gas price, so it offers the smallest fee:
        // a wallet with just enough for the real one passes.
        val tx = GnoTx.signed(key, msg, chainId, account.number, account.sequence, MaxGas, 1)
        val encoded = abci(".app/simulate", tx)["Value"]?.jsonPrimitive?.contentOrNull ?: throw GnoError.Network()
        val result = Simulation.parse(Base64.getDecoder().decode(encoded))
        result.errorType?.let { throw failure(it, result.log) }
        return result.gasUsed
    }

    private data class Account(val number: Long, val sequence: Long)

    private suspend fun account(address: String): Account? {
        val text = query("auth/accounts/$address", "").trim()
        if (text.isEmpty() || text == "null") return null
        val base = Json.parseToJsonElement(text).jsonObject["BaseAccount"]?.jsonObject ?: throw GnoError.Network()
        return Account(
            number = base.getValue("account_number").jsonPrimitive.content.toLong(),
            sequence = base.getValue("sequence").jsonPrimitive.content.toLong(),
        )
    }

    private suspend fun query(path: String, data: String): String {
        val response = abci(path, data.toByteArray(Charsets.UTF_8))
        val base = response["ResponseBase"]?.jsonObject ?: throw GnoError.Network()
        val error = base["Error"]
        if (error != null && error !is JsonNull) {
            throw failure(kind(error), base["Log"]?.jsonPrimitive?.contentOrNull.orEmpty())
        }
        val encoded = base["Data"]?.jsonPrimitive?.contentOrNull.orEmpty()
        return String(Base64.getDecoder().decode(encoded), Charsets.UTF_8)
    }

    private suspend fun abci(path: String, data: ByteArray): JsonObject {
        val result = rpc(
            "abci_query",
            buildJsonObject {
                put("path", path)
                put("data", Base64.getEncoder().encodeToString(data))
                put("height", "0")
                put("prove", false)
            },
        )
        return result["response"]?.jsonObject ?: throw GnoError.Network()
    }

    private suspend fun rpc(method: String, params: JsonObject): JsonObject = withContext(Dispatchers.IO) {
        val body = buildJsonObject {
            put("jsonrpc", "2.0")
            put("id", 1)
            put("method", method)
            putJsonObject("params") { params.forEach { (name, value) -> put(name, value) } }
        }.toString()
        try {
            val connection = URL(rpcUrl).openConnection() as HttpURLConnection
            try {
                connection.requestMethod = "POST"
                connection.connectTimeout = 15_000
                connection.readTimeout = 45_000
                connection.doOutput = true
                connection.setRequestProperty("Content-Type", "application/json")
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                val stream = if (connection.responseCode < 400) connection.inputStream else connection.errorStream
                val text = stream?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
                Json.parseToJsonElement(text).jsonObject["result"]?.jsonObject ?: throw GnoError.Network()
            } finally {
                connection.disconnect()
            }
        } catch (e: IOException) {
            throw GnoError.Network(e)
        } catch (e: IllegalArgumentException) {
            throw GnoError.Network(e) // not JSON
        }
    }

    private fun kind(error: JsonElement): String =
        (error as? JsonObject)?.get("@type")?.jsonPrimitive?.contentOrNull.orEmpty()

    private fun failure(kind: String, log: String): GnoError {
        if ("InsufficientCoins" in kind || "InsufficientFunds" in kind || "insufficient" in log.take(600)) {
            return GnoError.NotEnoughCoins()
        }
        val reason = Regex("VM panic: (.+)").find(log)?.groupValues?.get(1)?.trim()
            ?: Regex("Data: (.+)").find(log)?.groupValues?.get(1)?.trim()
            ?: kind.substringAfterLast('.').ifEmpty { "rejected" }
        return GnoError.Rejected(reason.take(200))
    }

    private fun gasLimit(used: Long): Long {
        // A quarter more, plus room for a miss or two that came due meanwhile,
        // rounded up so that the same message costs the same fee twice.
        val wanted = used + used / 4 + 3_000_000
        return ((wanted + 999_999) / 1_000_000 * 1_000_000).coerceAtMost(MaxGas)
    }

    private fun feeUgnot(gas: Long): Long = (gas + GasPerUgnot - 1) / GasPerUgnot

    private companion object {
        /** A realm call plus the most it replays for other sprints takes about
         *  30M; the rest is margin. */
        const val MaxGas = 50_000_000L

        /** The chain asks 1 ugnot per 1000 gas. */
        const val GasPerUgnot = 1000L
    }
}
