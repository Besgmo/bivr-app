package io.bivr.app.stake

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.app.R
import io.bivr.core.chain.ChainConfig
import io.bivr.core.chain.SprintInfo
import io.bivr.core.chain.SprintStatus
import io.bivr.core.ui.atoms.BivrHeroButton
import io.bivr.core.ui.atoms.BivrTextLink
import io.bivr.core.ui.atoms.DoneBadge
import io.bivr.core.ui.molecules.BivrStatCard
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.feedback.BivrHaptics
import io.bivr.core.ui.tokens.popIn
import io.bivr.core.ui.tokens.riseIn

@Composable
internal fun StakeActiveSection(
    state: StakeUiState,
    sprint: SprintInfo,
    now: Long,
    actions: StakeActions,
) {
    StakeHeadline(sprint.left, Modifier.riseIn(0))
    Spacer(Modifier.height(24.dp))
    CheckInCard(state, sprint, now, actions, Modifier.riseIn(1))
    Spacer(Modifier.height(24.dp))
    SprintStripRow(sprint.plan, sprintStrip(sprint, now), Modifier.riseIn(2).fillMaxWidth())
    Spacer(Modifier.height(24.dp))

    StakeStatRow(
        stringResource(R.string.stake_stat_bonus) to "+${gnot(netBonus(sprint.bonus, state.pool))}",
        stringResource(R.string.stake_stat_miss) to "−${gnot(missCost(sprint, state.pool))}",
        secondColor = StakeRed,
        modifier = Modifier.riseIn(3),
    )
    Spacer(Modifier.height(12.dp))
    StakeStatRow(
        stringResource(R.string.stake_stat_ends) to countdown(sprint.endsAt - now),
        stringResource(R.string.stake_stat_missed) to sprint.misses.toString(),
        modifier = Modifier.riseIn(4),
    )
    sprint.record?.let { record ->
        Spacer(Modifier.height(12.dp))
        StakeStatRow(
            stringResource(R.string.stake_stat_streak) to record.streak.toString(),
            stringResource(R.string.stake_stat_lessons) to record.checkIns.toString(),
            modifier = Modifier.riseIn(5),
        )
    }
    state.pool?.let { pool ->
        Spacer(Modifier.height(12.dp))
        StakeStatRow(
            stringResource(R.string.stake_stat_learners) to pool.active.toString(),
            stringResource(R.string.stake_stat_pool) to "${gnot(pool.staked)} GNOT",
            modifier = Modifier.riseIn(5),
        )
    }
    OnChainLog(state, sprint)
}

@Composable
private fun StakeHeadline(ugnot: Long, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column {
            Text(
                text = stringResource(R.string.stake_your_stake),
                color = BivrPalette.Ink.copy(alpha = 0.5f),
                fontSize = 16.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${animatedGnot(ugnot)} GNOT",
                color = BivrPalette.Ink,
                fontSize = 32.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        Box(modifier = Modifier.popIn(delayMs = 150).size(112.dp)) {
            Icon3D(Model3D.HeroTrophy, Modifier.fillMaxSize()) {
                Image(
                    painter = painterResource(R.drawable.stake_trophy),
                    contentDescription = null,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Composable
private fun CheckInCard(
    state: StakeUiState,
    sprint: SprintInfo,
    now: Long,
    actions: StakeActions,
    modifier: Modifier = Modifier,
) {
    val open = sprint.windowOpen(now)
    val ready = state.collected >= state.wordsNeeded
    val noWindowLeft = sprint.opensAt >= sprint.endsAt
    val checkedIn = !open && sprint.checkIns > 0

    Column(
        modifier = modifier
            .animateContentSize()
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(Color.White)
            .padding(20.dp),
    ) {
        val title = when {
            noWindowLeft -> stringResource(R.string.stake_last_window)
            open -> stringResource(R.string.stake_window_open)
            else -> stringResource(R.string.stake_next_check_in, countdown(sprint.opensAt - now))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (checkedIn) {
                DoneBadge()
                Spacer(Modifier.width(12.dp))
            }
            Column {
                if (checkedIn && !noWindowLeft) {
                    Text(
                        text = stringResource(R.string.stake_checked_in_title),
                        color = StakeGreen,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Text(text = title, color = BivrPalette.Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (!noWindowLeft) {
            if (open && sprint.missAt > 0) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = stringResource(R.string.stake_miss_in, countdown(sprint.missAt - now)),
                    color = StakeRed,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Spacer(Modifier.height(16.dp))
            val fraction by animateFloatAsState(
                targetValue = (state.collected.toFloat() / state.wordsNeeded).coerceIn(0f, 1f),
                animationSpec = tween(500),
                label = "lesson",
            )
            LinearProgressIndicator(
                progress = { fraction },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50)),
                color = BivrPalette.AchievementGreen,
                trackColor = BivrPalette.Ink.copy(alpha = 0.08f),
                gapSize = 0.dp,
                drawStopIndicator = {},
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(
                    R.string.stake_words_progress,
                    minOf(state.collected, state.wordsNeeded),
                    state.wordsNeeded,
                ),
                color = Color.Gray,
                fontSize = 13.sp,
            )
            Spacer(Modifier.height(16.dp))

            if (open && ready) {
                BivrHeroButton(
                    onClick = actions.checkIn,
                    enabled = state.busy == null,
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (state.busy == StakeAction.CheckingIn) {
                        BusyLabel(stringResource(R.string.stake_checking_in))
                    } else {
                        Text(
                            stringResource(R.string.stake_check_in_now),
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            } else if (!ready) {
                BivrHeroButton(
                    text = stringResource(R.string.stake_learn_now),
                    onClick = actions.learn,
                    contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                StakeBody(stringResource(R.string.stake_next_check_in_hint))
            }
        }
        StakeErrorLine(state.error, Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun OnChainLog(state: StakeUiState, sprint: SprintInfo) {
    if (sprint.log.isEmpty()) return
    val uriHandler = LocalUriHandler.current

    Spacer(Modifier.height(32.dp))
    Text(
        text = stringResource(R.string.stake_recent, sprint.checkIns),
        color = BivrPalette.Ink,
        fontSize = 16.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.fillMaxWidth(),
    )
    sprint.log.takeLast(3).asReversed().forEach { entry ->
        Spacer(Modifier.height(8.dp))
        Text(
            text = entry.words.joinToString(" · "),
            color = BivrPalette.Ink.copy(alpha = 0.7f),
            fontSize = 14.sp,
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(Color.White)
                .padding(horizontal = 16.dp, vertical = 12.dp),
        )
    }
    Spacer(Modifier.height(8.dp))
    BivrTextLink(stringResource(R.string.stake_view_chain), onClick = {
        uriHandler.openUri(ChainConfig.realmUrl(state.address))
    })
}

@Composable
internal fun StakeClaimableSection(
    state: StakeUiState,
    sprint: SprintInfo,
    onClaim: () -> Unit,
) {
    val context = LocalContext.current
    val finished = sprint.status == SprintStatus.Finished

    Spacer(Modifier.height(24.dp))
    StakeTitle(stringResource(if (finished) R.string.stake_finished_title else R.string.stake_out_title))
    Spacer(Modifier.height(8.dp))
    StakeBody(stringResource(if (finished) R.string.stake_finished_body else R.string.stake_out_body))
    Spacer(Modifier.height(16.dp))
    CoinPile(Modifier.fillMaxWidth().height(260.dp))
    Spacer(Modifier.height(12.dp))
    Text(
        text = stringResource(R.string.stake_ready_to_claim),
        color = BivrPalette.Ink.copy(alpha = 0.5f),
        fontSize = 16.sp,
    )
    Text(
        text = "${animatedGnot(sprint.claimable)} GNOT",
        color = BivrPalette.Ink,
        fontSize = 36.sp,
        fontWeight = FontWeight.Bold,
    )
    Spacer(Modifier.height(24.dp))
    StakeStatRow(
        stringResource(R.string.sprint_result_stake_left) to gnot(sprint.left),
        stringResource(R.string.stake_stat_bonus) to "+${gnot((sprint.claimable - sprint.left).coerceAtLeast(0))}",
    )
    Spacer(Modifier.height(32.dp))
    BivrHeroButton(
        onClick = {
            BivrHaptics.success(context)
            onClaim()
        },
        enabled = state.busy == null,
        modifier = Modifier.fillMaxWidth(),
    ) {
        if (state.busy == StakeAction.Claiming) {
            BusyLabel(stringResource(R.string.stake_claiming))
        } else {
            Text(
                stringResource(R.string.stake_claim, gnot(sprint.claimable)),
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold,
            )
        }
    }
    StakeErrorLine(state.error, Modifier.padding(top = 12.dp))
}

@Composable
internal fun StakeStatRow(
    first: Pair<String, String>,
    second: Pair<String, String>,
    secondColor: Color = BivrPalette.Ink,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BivrStatCard(label = first.first, value = first.second, modifier = Modifier.weight(1f))
        BivrStatCard(
            label = second.first,
            value = second.second,
            valueColor = secondColor,
            modifier = Modifier.weight(1f),
        )
    }
}
