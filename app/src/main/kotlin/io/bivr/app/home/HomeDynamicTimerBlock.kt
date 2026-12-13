package io.bivr.app.home

import androidx.compose.animation.*
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.bivr.app.R
import io.bivr.app.stake.StakePhase
import io.bivr.app.stake.StakeViewModel
import io.bivr.app.stake.countdown
import io.bivr.app.stake.gnot
import io.bivr.app.stake.missCost
import io.bivr.app.stake.netBonus
import io.bivr.app.stake.rememberNowSeconds
import io.bivr.app.stake.sprintStrip
import io.bivr.app.stake.windowOpen
import io.bivr.core.ui.tokens.BivrPalette
import kotlinx.coroutines.delay
import java.time.LocalDate

@OptIn(ExperimentalAnimationApi::class)
@Composable
fun HomeDynamicTimerBlock(
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    // Same instance as MainScreen's: the sprint comes from the chain.
    val stakeViewModel: StakeViewModel = hiltViewModel()
    val stake by stakeViewModel.state.collectAsStateWithLifecycle()
    val now by rememberNowSeconds()

    val sprint = (stake.phase as? StakePhase.Active)?.sprint
    val claimable = (stake.phase as? StakePhase.Claimable)?.sprint
    val open = sprint?.windowOpen(now) == true

    val dominant = when {
        claimable != null -> PillState.Claim
        sprint != null && open -> if (stake.collected >= stake.wordsNeeded) PillState.Deadline else PillState.Words
        sprint != null -> PillState.Cooldown
        stake.phase == StakePhase.Loading || stake.phase == StakePhase.Offline -> PillState.Quiet
        else -> PillState.Invite
    }

    val secondaries: List<PillState> = buildList {
        if (sprint != null) {
            if (open && sprint.missAt > 0) {
                if (dominant != PillState.Deadline) add(PillState.Deadline)
                add(PillState.MissCost)
            }
            add(PillState.Progress)
            if (sprint.bonus > 0) add(PillState.Bonus)
        }
    }

    var stateIndex by remember { mutableStateOf(PillState.Quiet) }
    LaunchedEffect(secondaries, dominant) {
        var i = 0
        while (true) {
            stateIndex = dominant           // dominant holds the block most of the time
            delay(TimerDurationMs)
            if (secondaries.isNotEmpty()) {
                stateIndex = secondaries[i % secondaries.size]
                i++
                delay(SecondaryDurationMs)  // brief motivator / info flash
            }
        }
    }

    val waiting = dominant == PillState.Words || dominant == PillState.Deadline || dominant == PillState.Claim
    val breath by rememberInfiniteTransition(label = "pill").animateFloat(
        initialValue = 1f,
        targetValue = 1.05f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "breath",
    )

    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    val scale = if (waiting) breath else 1f
                    scaleX = scale
                    scaleY = scale
                }
                .height(52.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color.White.copy(alpha = 0.5f))
                .clickable { onClick() }
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = stateIndex,
                modifier = Modifier.wrapContentSize(),
                contentAlignment = Alignment.Center,
                transitionSpec = {
                    slideInVertically(
                        initialOffsetY = { height -> -height },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        )
                    ) + fadeIn() togetherWith 
                    slideOutVertically(
                        targetOffsetY = { height -> height },
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessLow
                        )
                    ) + fadeOut() using SizeTransform(clip = false)
                },
                label = "TimerSlideAnimation"
            ) { targetState ->
                Column(
                    modifier = Modifier.wrapContentSize(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    // Pull the label and value closer than default line spacing.
                    verticalArrangement = Arrangement.spacedBy((-3).dp, Alignment.CenterVertically)
                ) {
                    when (targetState) {
                        PillState.Words -> PillText(
                            stringResource(R.string.home_timer_check_in_open),
                            stringResource(
                                R.string.stake_words_progress,
                                minOf(stake.collected, stake.wordsNeeded),
                                stake.wordsNeeded,
                            ),
                        )
                        PillState.Deadline -> PillText(
                            stringResource(R.string.home_timer_check_in_within),
                            countdown((sprint?.missAt?.takeIf { it > 0 } ?: sprint?.endsAt ?: now) - now),
                        )
                        PillState.Cooldown -> PillText(
                            stringResource(R.string.home_timer_cooldown),
                            countdown(minOf(sprint?.opensAt ?: now, sprint?.endsAt ?: now) - now),
                        )
                        PillState.MissCost -> PillText(
                            stringResource(R.string.stake_stat_miss),
                            "−" + (sprint?.let { gnot(missCost(it, stake.pool)) } ?: "0") + " GNOT",
                            color = BivrPalette.DangerDark,
                        )
                        PillState.Progress -> {
                            val strip = sprint?.let { sprintStrip(it, now) }
                            PillText(
                                stringResource(R.string.home_timer_sprint),
                                "${strip?.current ?: 1}/${strip?.total ?: 1}",
                            )
                        }
                        PillState.Bonus -> PillText(
                            stringResource(R.string.stake_stat_bonus),
                            "+${gnot(netBonus(sprint?.bonus ?: 0, stake.pool))} GNOT",
                            color = BivrPalette.Success,
                        )
                        PillState.Claim -> PillText(
                            stringResource(R.string.home_timer_sprint_over),
                            stringResource(R.string.stake_claim, gnot(claimable?.claimable ?: 0)),
                            color = BivrPalette.Success,
                        )
                        PillState.Invite -> PillText(
                            stringResource(R.string.home_timer_stake_title),
                            stringResource(R.string.home_timer_stake_pick),
                        )
                        // A blank line keeps the pill from resizing while loading.
                        PillState.Quiet -> PillText(" ", "...")
                    }
                }
            }
        }
    }
}

/** What the home pill is showing. */
private enum class PillState { Words, Deadline, Cooldown, MissCost, Progress, Bonus, Claim, Invite, Quiet }

@Composable
private fun PillText(label: String, value: String, color: Color = Color.Black) {
    Text(text = label, fontSize = 14.sp, fontWeight = FontWeight.Normal, color = color)
    Text(text = value, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = color)
}

/** The main state holds the pill; the others flash by briefly. */
private const val TimerDurationMs = 8000L
private const val SecondaryDurationMs = 3000L
