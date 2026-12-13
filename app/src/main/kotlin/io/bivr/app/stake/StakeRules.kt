package io.bivr.app.stake

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.app.R
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.riseIn

/** The three rules of the stake, as icon rows. */
@Composable
fun StakeRules(modifier: Modifier = Modifier) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(16.dp)) {
        RuleItem(
            order = 0,
            model = Model3D.Hammer,
            pinRes = R.drawable.pin_stake_hammer,
            title = stringResource(R.string.stake_rule_1_title),
            desc = stringResource(R.string.stake_rule_1_desc),
        )
        RuleItem(
            order = 1,
            model = Model3D.Cap,
            pinRes = R.drawable.pin_stake_cap,
            title = stringResource(R.string.stake_rule_2_title),
            desc = stringResource(R.string.stake_rule_2_desc),
        )
        RuleItem(
            order = 2,
            model = Model3D.Trophy,
            pinRes = R.drawable.pin_stake_trophy,
            title = stringResource(R.string.stake_rule_3_title),
            desc = stringResource(R.string.stake_rule_3_desc),
        )
    }
}

/** "How it works": three numbered cards that scroll sideways. */
@Composable
fun StakeSteps(sidePadding: PaddingValues = PaddingValues(0.dp)) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(sidePadding),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        StepCard("1", networkString(R.string.stake_step_1, R.string.stake_step_1_mainnet), Modifier.riseIn(3))
        StepCard("2", stringResource(R.string.stake_step_2), Modifier.riseIn(4))
        StepCard("3", stringResource(R.string.stake_step_3), Modifier.riseIn(5))
    }
}

@Composable
private fun RuleItem(
    order: Int,
    model: Model3D,
    @DrawableRes pinRes: Int,
    title: String,
    desc: String,
) {
    Row(
        modifier = Modifier.riseIn(order).fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(72.dp),
            contentAlignment = Alignment.Center,
        ) {
            Icon3D(model, Modifier.fillMaxSize()) {
                Image(
                    painter = painterResource(pinRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, color = BivrPalette.Ink, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Text(text = desc, color = Color.Gray, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
}

@Composable
private fun StepCard(number: String, text: String, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .width(184.dp)
            .height(148.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.Gray.copy(alpha = 0.1f))
            .padding(16.dp),
    ) {
        Text(text = number, color = BivrPalette.Ink, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Text(text = text, color = BivrPalette.Ink.copy(alpha = 0.8f), fontSize = 14.sp, lineHeight = 20.sp)
    }
}

internal val StakeGold = BivrPalette.Warning
internal val StakeRed = BivrPalette.Danger
internal val StakeGreen = BivrPalette.Success
