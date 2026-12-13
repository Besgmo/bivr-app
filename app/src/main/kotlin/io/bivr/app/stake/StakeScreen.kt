package io.bivr.app.stake

import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.app.R
import io.bivr.core.chain.ChainConfig
import io.bivr.core.chain.StakePlan
import io.bivr.core.ui.atoms.BivrHeroButton
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.feedback.BivrHaptics
import kotlinx.coroutines.delay

/** What the learner can do from the stake screen. */
@Immutable
data class StakeActions(
    val createWallet: () -> Unit = {},
    val refresh: () -> Unit = {},
    val stake: () -> Unit = {},
    val learn: () -> Unit = {},
    val checkIn: () -> Unit = {},
    val sendPendingLesson: () -> Unit = {},
    val quit: () -> Unit = {},
    val claim: () -> Unit = {},
    /** Send coins out of the app's wallet; a null amount means all of them. */
    val withdraw: (to: String, ugnot: Long?) -> Unit = { _, _ -> },
    val close: () -> Unit = {},
)

@Composable
fun StakeScreen(state: StakeUiState, actions: StakeActions) {
    var showQuit by remember { mutableStateOf(false) }
    var showSend by remember { mutableStateOf(false) }
    val phase = state.phase
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val now by rememberNowSeconds()

    val demo = state.sprint?.plan == StakePlan.Demo
    LaunchedEffect(demo) {
        while (true) {
            delay(if (demo) 10_000 else 45_000)
            actions.refresh()
        }
    }

    val windowOpen = (phase as? StakePhase.Active)?.sprint?.windowOpen(now) == true
    LaunchedEffect(windowOpen) {
        if (windowOpen) {
            actions.refresh()
            actions.sendPendingLesson()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BivrPalette.Surface)
            .statusBarsPadding(),
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            StakeTopHeader(state, actions, onSend = { showSend = true })

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Spacer(Modifier.height(16.dp))
                AnimatedContent(
                    targetState = phase,
                    contentKey = { it::class },
                    transitionSpec = {
                        (fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 12 }) togetherWith
                            fadeOut(tween(150))
                    },
                    label = "stakePhase",
                ) { shown ->
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        when (shown) {
                            StakePhase.Loading -> StakeLoadingBox()
                            StakePhase.Offline -> StakeOfflineSection(actions.refresh)
                            StakePhase.NoWallet -> StakeIntroSection { CreateWalletAction(actions.createWallet) }
                            StakePhase.NeedsCoins -> StakeIntroSection { GetCoinsAction(state, actions.refresh) }
                            StakePhase.Joinable -> StakeIntroSection { JoinStakeAction(state, actions.stake) }
                            is StakePhase.Active -> StakeActiveSection(state, shown.sprint, now, actions)
                            is StakePhase.Claimable -> StakeClaimableSection(state, shown.sprint, actions.claim)
                        }
                    }
                }
                Spacer(Modifier.height(navBottom + if (phase is StakePhase.Active) 112.dp else 24.dp))
            }
        }

        if (phase is StakePhase.Active) {
            val context = LocalContext.current
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, BivrPalette.Surface, BivrPalette.Surface),
                        ),
                    )
                    .padding(horizontal = 24.dp)
                    .padding(top = 24.dp, bottom = navBottom + 24.dp),
            ) {
                BivrHeroButton(
                    text = stringResource(R.string.stake_give_up, gnot(quitFee(phase.sprint, state.pool))),
                    onClick = {
                        BivrHaptics.error(context)
                        showQuit = true
                    },
                    enabled = state.busy == null,
                    color = StakeRed,
                    textColor = Color.White,
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    if (showSend) {
        WithdrawSheet(state, onSend = actions.withdraw, onDismiss = { showSend = false })
    }

    val active = phase as? StakePhase.Active
    if (showQuit && active != null) {
        QuitSheet(
            sprint = active.sprint,
            fee = quitFee(active.sprint, state.pool),
            busy = state.busy != null,
            onConfirm = {
                showQuit = false
                actions.quit()
            },
            onDismiss = { showQuit = false },
        )
    }
}

@Composable
private fun StakeTopHeader(state: StakeUiState, actions: StakeActions, onSend: () -> Unit) {
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var menu by remember { mutableStateOf(false) }
    val copied = stringResource(R.string.stake_address_copied)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = actions.close) {
            Icon(Icons.Default.Close, stringResource(R.string.report_close_cd), tint = BivrPalette.Ink)
        }
        Text(
            text = stringResource(R.string.stake_title),
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = BivrPalette.Ink,
        )
        Box {
            IconButton(onClick = {
                BivrHaptics.tick(context)
                menu = true
            }) {
                Icon(Icons.Default.MoreVert, stringResource(R.string.stake_more_cd), tint = BivrPalette.Ink)
            }
            DropdownMenu(
                expanded = menu,
                onDismissRequest = { menu = false },
                modifier = Modifier.background(Color.White),
            ) {
                val address = state.address
                if (address != null) {
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(shortAddress(address), color = Color.Gray, fontSize = 12.sp)
                                Text(
                                    text = "${gnot(state.balance)} GNOT",
                                    color = BivrPalette.Ink,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        },
                        onClick = {
                            copyAddress(context, address)
                            Toast.makeText(context, copied, Toast.LENGTH_SHORT).show()
                            menu = false
                        },
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 8.dp))
                    if (state.balance > 0) {
                        DropdownMenuItem(
                            text = { MenuLabel(stringResource(R.string.stake_send_out)) },
                            onClick = {
                                menu = false
                                onSend()
                            },
                        )
                    }
                }
                DropdownMenuItem(
                    text = { MenuLabel(stringResource(R.string.stake_view_chain)) },
                    onClick = {
                        menu = false
                        uriHandler.openUri(ChainConfig.realmUrl(address.takeIf { state.sprint != null }))
                    },
                )
                DropdownMenuItem(
                    text = { MenuLabel(stringResource(R.string.stake_refresh)) },
                    onClick = {
                        menu = false
                        actions.refresh()
                    },
                )
            }
        }
    }
}

@Composable
private fun MenuLabel(text: String) {
    Text(text, color = BivrPalette.Ink, fontWeight = FontWeight.SemiBold)
}

@Composable
private fun StakeLoadingBox() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 160.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator(color = BivrPalette.Ink, strokeWidth = 3.dp)
    }
}
