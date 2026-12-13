package io.bivr.app.stake

import io.bivr.core.chain.ChainConfig
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * ugnot as GNOT: two decimals, more only when the amount is too small for two
 * to say anything.
 */
fun gnot(ugnot: Long): String {
    val value = BigDecimal.valueOf(ugnot).divide(BigDecimal.valueOf(ChainConfig.UgnotPerGnot))
    val small = value.signum() != 0 && value.abs() < BigDecimal("0.01")
    val rounded = value.setScale(if (small) 6 else 2, RoundingMode.DOWN)
    return if (small) rounded.stripTrailingZeros().toPlainString() else rounded.toPlainString()
}

/** "g1kkh…j2cx" */
fun shortAddress(address: String): String =
    if (address.length <= 12) address else address.take(6) + "…" + address.takeLast(4)

/** "05:09", "11:20:05" or "29d 4h". */
fun countdown(seconds: Long): String {
    val left = seconds.coerceAtLeast(0)
    val days = left / 86_400
    val hours = left % 86_400 / 3_600
    val minutes = left % 3_600 / 60
    return when {
        days >= 2 -> "${days}d ${hours}h"
        left >= 3_600 -> "%02d:%02d:%02d".format(left / 3_600, minutes, left % 60)
        else -> "%02d:%02d".format(minutes, left % 60)
    }
}
