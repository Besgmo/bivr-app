package io.bivr.app.stake

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.app.R
import io.bivr.core.chain.ChainConfig
import io.bivr.core.ui.atoms.BivrHeroButton
import io.bivr.core.ui.atoms.BivrTextLink
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.feedback.BivrHaptics

@Composable
internal fun StakeOfflineSection(onRetry: () -> Unit) {
    Spacer(Modifier.height(96.dp))
    StakeTitle(stringResource(R.string.stake_offline_title))
    Spacer(Modifier.height(8.dp))
    StakeBody(stringResource(R.string.stake_offline_body))
    Spacer(Modifier.height(32.dp))
    BivrHeroButton(
        text = stringResource(R.string.stake_try_again),
        onClick = onRetry,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
internal fun StakeIntroSection(action: @Composable () -> Unit) {
    Spacer(Modifier.height(8.dp))
    StakeRules()
    Spacer(Modifier.height(32.dp))
    Text(
        text = stringResource(R.string.stake_how_title),
        fontSize = 20.sp,
        fontWeight = FontWeight.Bold,
        color = BivrPalette.Ink,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(16.dp))
    StakeSteps()
    Spacer(Modifier.height(32.dp))
    action()
}

@Composable
internal fun CreateWalletAction(onCreate: () -> Unit) {
    val context = LocalContext.current
    BivrHeroButton(
        text = networkString(R.string.stake_create_wallet, R.string.stake_create_wallet_mainnet),
        onClick = {
            BivrHaptics.onboardingClick(context)
            onCreate()
        },
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(12.dp))
    StakeBody(networkString(R.string.stake_wallet_note, R.string.stake_wallet_note_mainnet))
}

@Composable
internal fun GetCoinsAction(state: StakeUiState, onRefresh: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    val address = state.address ?: return
    val needed = (state.pool?.minStake ?: ChainConfig.UgnotPerGnot) + reserveUgnot(state.joinedBefore)
    val copied = stringResource(R.string.stake_address_copied)

    fun copy() {
        copyAddress(context, address)
        Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .clickable { copy() }
            .padding(16.dp),
    ) {
        Text(
            text = networkString(R.string.stake_coins_title, R.string.stake_coins_title_mainnet),
            color = BivrPalette.Ink,
            fontSize = 16.sp,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(
                if (ChainConfig.isTestnet) R.string.stake_coins_body else R.string.stake_coins_body_mainnet,
                gnot(needed),
            ),
            color = Color.Gray,
            fontSize = 13.sp,
            lineHeight = 18.sp,
        )
        Spacer(Modifier.height(12.dp))
        Text(text = address, color = BivrPalette.Ink, fontSize = 13.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.stake_balance, gnot(state.balance)),
            color = Color.Gray,
            fontSize = 12.sp,
        )
    }
    Spacer(Modifier.height(16.dp))
    BivrHeroButton(
        text = networkString(R.string.stake_open_faucet, R.string.stake_copy_address),
        onClick = {
            copy()
            // Mainnet has no faucet: the address is all there is to hand over.
            if (ChainConfig.isTestnet) uriHandler.openUri(ChainConfig.FaucetUrl)
        },
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(8.dp))
    BivrTextLink(stringResource(R.string.stake_got_coins), onRefresh)
    StakeErrorLine(state.error)
}

@Composable
internal fun JoinStakeAction(state: StakeUiState, onStake: () -> Unit) {
    val context = LocalContext.current
    BivrHeroButton(
        text = stringResource(R.string.stake_make),
        onClick = {
            BivrHaptics.onboardingClick(context)
            onStake()
        },
        enabled = state.busy == null,
        modifier = Modifier.fillMaxWidth(),
    )
    Spacer(Modifier.height(12.dp))
    StakeBody(stringResource(R.string.stake_balance, gnot(state.balance)))
    RealMoneyNote(Modifier.fillMaxWidth().padding(top = 8.dp))
    StakeErrorLine(state.error)
}

@Composable
internal fun StakeTitle(text: String) {
    Text(
        text = text,
        color = BivrPalette.Ink,
        fontSize = 28.sp,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
    )
}

@Composable
internal fun StakeBody(text: String) {
    Text(
        text = text,
        color = BivrPalette.Ink.copy(alpha = 0.6f),
        fontSize = 14.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}
