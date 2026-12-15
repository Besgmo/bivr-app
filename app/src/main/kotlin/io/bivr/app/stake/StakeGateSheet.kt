package io.bivr.app.stake

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.app.R
import io.bivr.core.chain.ChainConfig
import io.bivr.core.chain.StakePlan
import io.bivr.core.ui.atoms.BivrHeroButton
import io.bivr.core.ui.molecules.BivrSegmentedControl
import io.bivr.core.ui.molecules.FactRow
import io.bivr.core.ui.molecules.RulerSlider
import io.bivr.core.ui.organisms.BivrModalDialog
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.BivrTypography
import io.bivr.core.ui.tokens.feedback.BivrHaptics

/**
 * The bottom sheet that offers a stake: first the rules, then the plan and the
 * amount. It appears before a game while the learner has no sprint running, and
 * [onSkip] (the X, the scrim or "just practice") always lets them play.
 */
@Composable
fun StakeGateSheet(
    state: StakeUiState,
    showRulesFirst: Boolean,
    onPlan: (StakePlan) -> Unit,
    onStake: (Long) -> Unit,
    onSetUpWallet: () -> Unit,
    onSkip: () -> Unit,
) {
    var rules by rememberSaveable { mutableStateOf(showRulesFirst) }

    BivrModalDialog(
        onDismiss = onSkip,
        surfaceColor = BivrPalette.Surface,
        // A transaction waiting for its block cannot be swiped away.
        dismissEnabled = state.busy == null,
    ) {
        AnimatedContent(targetState = rules, label = "gateStep") { showingRules ->
            if (showingRules) {
                RulesStep(onContinue = { rules = false }, onSkip = onSkip)
            } else {
                AmountStep(state, onPlan, onStake, onSetUpWallet, onSkip)
            }
        }
    }
}

@Composable
private fun SheetHeader(title: String, enabled: Boolean, onClose: () -> Unit) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = BivrTypography.title,
            color = BivrPalette.Ink,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.weight(1f),
        )
        IconButton(
            onClick = {
                BivrHaptics.rejection(context)
                onClose()
            },
            enabled = enabled,
        ) {
            Icon(Icons.Default.Close, stringResource(R.string.report_close_cd), tint = Color.Gray)
        }
    }
}

@Composable
private fun RulesStep(onContinue: () -> Unit, onSkip: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(top = 12.dp, bottom = 40.dp),
    ) {
        SheetHeader(stringResource(R.string.stake_gate_intro_title), enabled = true, onClose = onSkip)
        Spacer(Modifier.height(16.dp))
        StakeRules(Modifier.padding(horizontal = 24.dp))
        Spacer(Modifier.height(32.dp))
        Text(
            text = stringResource(R.string.stake_how_title),
            style = BivrTypography.title,
            color = BivrPalette.Ink,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Spacer(Modifier.height(16.dp))
        StakeSteps(PaddingValues(horizontal = 24.dp))
        Spacer(Modifier.height(32.dp))
        BivrHeroButton(
            text = stringResource(R.string.stake_continue),
            onClick = onContinue,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        )
    }
}

@Composable
private fun AmountStep(
    state: StakeUiState,
    onPlan: (StakePlan) -> Unit,
    onStake: (Long) -> Unit,
    onSetUpWallet: () -> Unit,
    onSkip: () -> Unit,
) {
    val context = LocalContext.current
    val busy = state.busy != null
    val ready = state.phase == StakePhase.Joinable
    val demo = state.plan == StakePlan.Demo
    val pool = state.pool

    // Stakes are picked in tenths of a GNOT, within the pool's limits and what
    // the wallet can spare.
    val tenth = ChainConfig.UgnotPerGnot / 10
    val lowest = ((pool?.minStake ?: tenth) / tenth).toInt()
    val highest = ((pool?.maxStake ?: (MaxPickedTenths * tenth)) / tenth).toInt()
    val most = ((state.balance - reserveUgnot(state.joinedBefore)) / tenth).toInt().coerceIn(lowest, highest)
    var picked by rememberSaveable { mutableStateOf(DefaultTenths) }
    val amount = picked.coerceIn(lowest, if (ready) most else highest)
    val stake = amount * tenth

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(top = 12.dp, bottom = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        SheetHeader(stringResource(R.string.stake_gate_title), enabled = !busy, onClose = onSkip)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(16.dp))
            val plans = StakePlan.entries
            BivrSegmentedControl(
                items = listOf(
                    stringResource(R.string.stake_plan_month),
                    stringResource(R.string.stake_plan_demo),
                ),
                selectedIndex = plans.indexOf(state.plan),
                onItemSelected = { index ->
                    if (!busy && plans[index] != state.plan) {
                        BivrHaptics.tick(context)
                        onPlan(plans[index])
                    }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(24.dp))

            FactRow(
                stringResource(R.string.stake_gate_term),
                stringResource(if (demo) R.string.stake_term_demo else R.string.stake_term_month),
            )
            FactRow(
                stringResource(R.string.stake_gate_window),
                stringResource(if (demo) R.string.stake_window_demo else R.string.stake_window_month),
            )
            val penalty = stake * (pool?.penaltyBps ?: 500) / 10_000
            FactRow(
                stringResource(R.string.stake_gate_miss),
                "−${gnot(penalty)} GNOT",
            )
            if (demo && !ChainConfig.isTestnet && (pool == null || pool.active == 0)) {
                // Nobody is in the 10-minute pool until a learner stakes. The team's two demo accounts
                // join within seconds of that stake (see DemoBots), so the row shows the pool as it is
                // then: the learner plus the two accounts, with their real stakes.
                FactRow(
                    stringResource(R.string.stake_gate_pool),
                    stringResource(R.string.stake_pool_value, 1 + DemoAccounts, gnot(stake + DemoAccounts * DemoAccountStake)),
                )
            } else if (pool != null) {
                FactRow(
                    stringResource(R.string.stake_gate_pool),
                    stringResource(R.string.stake_pool_value, pool.active, gnot(pool.staked)),
                )
            }

            Spacer(Modifier.height(48.dp))
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = tenths(amount),
                    color = BivrPalette.Ink,
                    fontSize = 64.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    text = "GNOT",
                    color = BivrPalette.Ink.copy(alpha = 0.5f),
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 10.dp),
                )
            }

            val ceiling = if (ready) most else highest
            if (!busy && ceiling > lowest) {
                Spacer(Modifier.height(32.dp))
                RulerSlider(
                    value = amount,
                    onValueChange = { picked = it },
                    min = lowest,
                    max = ceiling,
                    step = 1,
                    labelEvery = 5,
                    labelFrom = 0,
                    label = ::tenths,
                )
            }

            Spacer(Modifier.height(32.dp))
            BivrHeroButton(
                onClick = {
                    BivrHaptics.onboardingTransition(context)
                    if (ready) onStake(stake) else onSetUpWallet()
                },
                modifier = Modifier.fillMaxWidth(),
                enabled = !busy && state.phase != StakePhase.Loading,
            ) {
                if (state.busy == StakeAction.Joining) {
                    BusyLabel(stringResource(R.string.stake_joining))
                } else {
                    Text(
                        text = if (ready) {
                            stringResource(R.string.stake_gate_cta, tenths(amount))
                        } else {
                            networkString(R.string.stake_gate_setup, R.string.stake_gate_setup_mainnet)
                        },
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
            RealMoneyNote(Modifier.padding(top = 12.dp))
            StakeErrorLine(state.error, Modifier.padding(top = 12.dp))

            if (!busy) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.stake_gate_skip),
                    color = Color.Gray,
                    fontSize = 14.sp,
                    modifier = Modifier
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                        ) {
                            BivrHaptics.rejection(context)
                            onSkip()
                        }
                        .padding(8.dp),
                )
            }
        }
    }
}

private const val DefaultTenths = 10
private const val MaxPickedTenths = 50

/** 5 -> "0.5", 10 -> "1", 23 -> "2.3". */
private fun tenths(value: Int): String = if (value % 10 == 0) "${value / 10}" else "${value / 10}.${value % 10}"
