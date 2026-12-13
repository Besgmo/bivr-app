package io.bivr.app.stake

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.app.R
import io.bivr.core.ui.atoms.BivrHeroButton
import io.bivr.core.ui.molecules.BivrStatCard
import io.bivr.core.ui.molecules.BivrStatCardStyle
import io.bivr.core.ui.molecules.LaurelStat
import io.bivr.core.ui.organisms.ConfettiOverlay
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.BivrTypography
import io.bivr.core.ui.tokens.feedback.BivrHaptics
import io.bivr.core.ui.tokens.riseIn

/**
 * Shown once when a sprint is survived: what the money did, what was learned,
 * and the claim button while the payout still waits on the chain.
 */
@Composable
fun SprintResultScreen(
    result: SprintResult,
    claiming: Boolean,
    error: StakeError?,
    onClaim: () -> Unit,
    onDone: () -> Unit,
) {
    val sprint = result.sprint
    val waiting = sprint.waitsForClaim
    val context = LocalContext.current
    LaunchedEffect(Unit) { BivrHaptics.success(context) }

    Box(Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
            // Swallows taps meant for the screen underneath.
                .clickable(interactionSource = null, indication = null) {}
                .systemBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.sprint_result_title),
                style = BivrTypography.body,
                color = Color.Gray,
                fontSize = 14.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.sprint_result_survived),
                style = BivrTypography.title,
                color = BivrPalette.Ink,
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            )

            CoinPile(Modifier.weight(1f).fillMaxWidth().padding(vertical = 8.dp))

            Row(
                modifier = Modifier.riseIn(2).fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                BivrStatCard(
                    label = stringResource(R.string.sprint_result_stake_left),
                    value = countingGnot(sprint.left, delayMs = 250),
                    style = BivrStatCardStyle.Filled,
                    unit = "GNOT",
                    modifier = Modifier.weight(1f),
                )
                BivrStatCard(
                    label = stringResource(R.string.sprint_result_received),
                    value = countingGnot(if (waiting) sprint.claimable else sprint.payout, delayMs = 400),
                    style = BivrStatCardStyle.Filled,
                    unit = "GNOT",
                    highlight = !waiting,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .riseIn(4)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(BivrPalette.Surface)
                    .padding(horizontal = 8.dp, vertical = 16.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.Top,
            ) {
                LaurelStat(
                    value = sprint.checkIns.toString(),
                    label = stringResource(R.string.sprint_result_check_ins),
                    branchRes = R.drawable.ic_palm_branch,
                    modifier = Modifier.weight(1f),
                )
                LaurelStat(
                    value = result.wordsLearned.toString(),
                    label = stringResource(R.string.sprint_result_words),
                    branchRes = R.drawable.ic_palm_branch,
                    highlight = true,
                    modifier = Modifier.weight(1f),
                )
                LaurelStat(
                    value = sprint.misses.toString(),
                    label = stringResource(R.string.sprint_result_missed),
                    branchRes = R.drawable.ic_palm_branch,
                    modifier = Modifier.weight(1f),
                )
            }

            StakeErrorLine(error, Modifier.padding(top = 12.dp))
            Spacer(Modifier.height(20.dp))

            if (waiting) {
                BivrHeroButton(onClick = onClaim, enabled = !claiming, modifier = Modifier.fillMaxWidth()) {
                    if (claiming) {
                        BusyLabel(stringResource(R.string.stake_claiming))
                    } else {
                        Text(
                            text = stringResource(R.string.stake_claim, gnot(sprint.claimable)),
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(50))
                        .clickable(enabled = !claiming, onClick = onDone)
                        .padding(vertical = 16.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.sprint_result_next),
                        color = BivrPalette.Ink.copy(alpha = 0.5f),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            } else {
                BivrHeroButton(
                    text = stringResource(R.string.sprint_result_next),
                    onClick = onDone,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        ConfettiOverlay(trigger = 1, modifier = Modifier.fillMaxSize())
    }
}
