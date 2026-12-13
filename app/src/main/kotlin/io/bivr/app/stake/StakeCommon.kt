package io.bivr.app.stake

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.app.R
import io.bivr.core.chain.ChainConfig
import io.bivr.core.ui.tokens.BivrPalette
import kotlinx.coroutines.delay

/** Seconds since the epoch, ticking while composed. */
@Composable
fun rememberNowSeconds(): State<Long> = produceState(System.currentTimeMillis() / 1000) {
    while (true) {
        delay(1000 - System.currentTimeMillis() % 1000)
        value = System.currentTimeMillis() / 1000
    }
}

/** An amount that rolls to its new value instead of jumping. */
@Composable
fun animatedGnot(ugnot: Long): String {
    val value by animateFloatAsState(ugnot.toFloat(), tween(durationMillis = 700), label = "gnot")
    // Float loses ugnot precision, so rest on the exact number.
    return gnot(if (kotlin.math.abs(value - ugnot) < 1_000f) ugnot else value.toLong())
}

/** The words for the network the app is built for: free test coins, or real ones. */
@Composable
fun networkString(@StringRes testnet: Int, @StringRes mainnet: Int): String =
    stringResource(if (ChainConfig.isTestnet) testnet else mainnet)

/** On mainnet the stake is real money and the contract is not audited. */
@Composable
fun RealMoneyNote(modifier: Modifier = Modifier) {
    if (ChainConfig.isTestnet) return
    Text(
        text = stringResource(R.string.stake_risk_note),
        color = BivrPalette.Ink.copy(alpha = 0.5f),
        fontSize = 12.sp,
        textAlign = TextAlign.Center,
        modifier = modifier,
    )
}

@Composable
fun stakeErrorText(error: StakeError): String = when (error) {
    StakeError.Network -> stringResource(R.string.stake_error_network)
    StakeError.NotEnoughCoins -> networkString(R.string.stake_error_coins, R.string.stake_error_coins_mainnet)
    is StakeError.Refused -> stringResource(R.string.stake_error_refused, error.reason)
}

@Composable
fun StakeErrorLine(error: StakeError?, modifier: Modifier = Modifier) {
    if (error != null) {
        Text(
            text = stakeErrorText(error),
            color = StakeRed,
            fontSize = 13.sp,
            textAlign = TextAlign.Center,
            modifier = modifier,
        )
    }
}

/** A button's content while its transaction waits for a block. */
@Composable
fun BusyLabel(text: String, color: Color = Color.White) {
    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = color)
    androidx.compose.foundation.layout.Spacer(Modifier.size(12.dp))
    Text(text = text, color = color, fontSize = 15.sp, fontWeight = FontWeight.Bold)
}

fun copyAddress(context: Context, address: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("gno address", address))
}
