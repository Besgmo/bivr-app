package io.bivr.core.chain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** The two pools the realm runs. */
enum class StakePlan(val id: String) {
    Month("month"),

    /** A whole sprint in ten minutes. */
    Demo("demo");

    companion object {
        fun of(id: String): StakePlan = entries.firstOrNull { it.id == id } ?: Month
    }
}

enum class SprintStatus { Active, Finished, Eliminated, Quit }

/** A pool's rules and totals. Amounts are ugnot, times are seconds. */
data class PoolInfo(
    val plan: StakePlan,
    val lengthSec: Long,
    val cooldownSec: Long,
    val windowSec: Long,
    val minStake: Long,
    val maxStake: Long,
    val penaltyBps: Int,
    val floorBps: Int,
    val quitFeeBps: Int,
    val bonusFeeBps: Int,
    val staked: Long,
    val lost: Long,
    val active: Int,
    val finished: Int,
)

data class CheckInEntry(val at: Long, val words: List<String>)

/** What stays of a learner in a pool after their sprints. */
data class LearnerRecord(
    val sprints: Int,
    val finished: Int,
    val checkIns: Int,
    val words: Int,
    /** Lessons since the last missed window, quit or long break. */
    val streak: Int,
    val best: Int,
)

/** One learner's latest sprint as the chain sees it now. */
data class SprintInfo(
    val plan: StakePlan,
    val status: SprintStatus,
    val claimed: Boolean,
    val stake: Long,
    val left: Long,
    val bonus: Long,
    val claimable: Long,
    val payout: Long,
    val startedAt: Long,
    val endsAt: Long,
    /** When the next check-in is accepted; 0 means now. */
    val opensAt: Long,
    /** When the running window counts as missed; 0 when none is left to miss. */
    val missAt: Long,
    val checkIns: Int,
    val misses: Int,
    /** The latest check-ins with their words; older ones are only in the chain's history. */
    val log: List<CheckInEntry>,
    /** Days (minutes in the demo) of this sprint with a check-in, counting from 1. */
    val done: Set<Int> = emptySet(),
    val record: LearnerRecord? = null,
) {
    /** True while there is money here the learner has not taken back. */
    val waitsForClaim: Boolean
        get() = !claimed && (status == SprintStatus.Finished || status == SprintStatus.Eliminated)
}

/** The Bivr realm: typed reads and the calls a learner can sign. */
class BivrRealm(
    private val client: GnoClient,
    val pkgPath: String,
) {
    suspend fun pools(): List<PoolInfo> =
        Json.parseToJsonElement(client.evalString(pkgPath, "Pools()")).jsonArray.map { pool(it.jsonObject) }

    suspend fun sprint(address: String): SprintInfo? {
        require(address.all { it.isLetterOrDigit() }) { "not an address" }
        val json = Json.parseToJsonElement(client.evalString(pkgPath, "Sprint(\"$address\")"))
        return if (json is JsonNull) null else sprint(json.jsonObject)
    }

    suspend fun balanceUgnot(address: String): Long = client.balanceUgnot(address)

    suspend fun join(key: GnoKey, plan: StakePlan, stakeUgnot: Long): GnoReceipt =
        client.send(key, GnoCall(pkgPath, "Join", listOf(plan.id), sendUgnot = stakeUgnot))

    suspend fun checkIn(key: GnoKey, words: List<String>): GnoReceipt =
        client.send(key, GnoCall(pkgPath, "CheckIn", listOf(words.joinToString(","))))

    suspend fun quit(key: GnoKey): GnoReceipt = client.send(key, GnoCall(pkgPath, "Quit"))

    suspend fun claim(key: GnoKey): GnoReceipt = client.send(key, GnoCall(pkgPath, "Claim"))

    /** Sends coins out of this wallet to [to], such as the learner's main account. */
    suspend fun transfer(key: GnoKey, to: String, ugnot: Long): GnoReceipt = client.send(key, transferOf(to, ugnot))

    /** What [transfer] would cost in fees, in ugnot. */
    suspend fun transferFee(key: GnoKey, to: String, ugnot: Long): Long = client.estimateFee(key, transferOf(to, ugnot))

    private fun transferOf(to: String, ugnot: Long): GnoTransfer {
        require(isGnoAddress(to)) { "not an address" }
        require(ugnot > 0) { "nothing to send" }
        return GnoTransfer(to, ugnot)
    }

    /** Replays what is due in a pool; needed only when it fell far behind. */
    suspend fun sync(key: GnoKey, plan: StakePlan): GnoReceipt =
        client.send(key, GnoCall(pkgPath, "Sync", listOf(plan.id)))

    private fun pool(json: JsonObject) = PoolInfo(
        plan = StakePlan.of(json.text("id")),
        lengthSec = json.number("length"),
        cooldownSec = json.number("cooldown"),
        windowSec = json.number("window"),
        minStake = json.number("minStake"),
        maxStake = json.number("maxStake"),
        penaltyBps = json.number("penaltyBps").toInt(),
        floorBps = json.number("floorBps").toInt(),
        quitFeeBps = json.number("quitFeeBps").toInt(),
        bonusFeeBps = json.number("bonusFeeBps").toInt(),
        staked = json.number("staked"),
        lost = json.number("lost"),
        active = json.number("active").toInt(),
        finished = json.number("finished").toInt(),
    )

    private fun sprint(json: JsonObject) = SprintInfo(
        plan = StakePlan.of(json.text("plan")),
        status = SprintStatus.valueOf(json.text("status")),
        claimed = json.text("claimed").toBoolean(),
        stake = json.number("stake"),
        left = json.number("left"),
        bonus = json.number("bonus"),
        claimable = json.number("claimable"),
        payout = json.number("payout"),
        startedAt = json.number("startedAt"),
        endsAt = json.number("endsAt"),
        opensAt = json.number("opensAt"),
        missAt = json.number("missAt"),
        checkIns = json.number("checkIns").toInt(),
        misses = json.number("misses").toInt(),
        log = (json["log"] as? JsonArray).orEmpty().map { item ->
            val entry = item.jsonObject
            CheckInEntry(entry.number("at"), entry.text("words").split(", "))
        },
        done = (json["done"] as? JsonArray).orEmpty().map { it.jsonPrimitive.content.toInt() }.toSet(),
        record = (json["record"] as? JsonObject)?.let(::record),
    )

    private fun record(json: JsonObject) = LearnerRecord(
        sprints = json.number("sprints").toInt(),
        finished = json.number("finished").toInt(),
        checkIns = json.number("checkIns").toInt(),
        words = json.number("words").toInt(),
        streak = json.number("streak").toInt(),
        best = json.number("best").toInt(),
    )

    private fun JsonObject.text(name: String): String = getValue(name).jsonPrimitive.content

    private fun JsonObject.number(name: String): Long = text(name).toLong()
}

/**
 * Makes a learned word acceptable to the realm: letters, digits, spaces,
 * hyphens and apostrophes, at most 32 characters. Returns null when nothing
 * usable is left.
 */
fun toCheckInWord(word: String): String? =
    word.replace('’', '\'')
        .map { if (it.isLetterOrDigit() || it == '-' || it == '\'') it else ' ' }
        .joinToString("")
        .split(' ')
        .filter { it.isNotEmpty() }
        .joinToString(" ")
        .take(32)
        .trim()
        .takeIf { text -> text.any { it.isLetterOrDigit() } }

/** Words in one check-in, as the realm allows. */
const val MaxCheckInWords = 12
