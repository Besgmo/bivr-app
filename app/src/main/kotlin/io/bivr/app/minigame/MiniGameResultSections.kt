package io.bivr.app.minigame

import android.content.Intent
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.app.R
import io.bivr.app.home.TopicCardScheme
import io.bivr.app.home.TopicPlayCard
import io.bivr.core.ui.atoms.BivrHeroButton
import io.bivr.core.ui.molecules.LaurelStat
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.BivrTypography
import io.bivr.core.ui.tokens.SmoothCornerShape
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun CenteredLoading() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator(color = Color.White)
    }
}

@Composable
internal fun CenteredEmpty() {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp),
        ) {
            Text(
                text = stringResource(R.string.game_empty_title),
                style = BivrTypography.title,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.game_empty_body),
                style = BivrTypography.body,
                color = Color.White.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Cold-start fetch failed — explain + offer a manual retry instead of an endless spinner.
 */
@Composable
internal fun CenteredLoadFailed(onRetry: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp),
        ) {
            Text(
                text = stringResource(R.string.game_load_failed_title),
                style = BivrTypography.title,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.game_load_failed_body),
                style = BivrTypography.body,
                color = Color.White.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            BivrHeroButton(text = stringResource(R.string.game_retry), onClick = onRetry)
        }
    }
}

/**
 * End-of-session screen. Shows session stats (duration, words learned, level, streak),
 * and offers "play another theme" cards.
 */
@Composable
fun SessionCompleteStub(
    state: MiniGameState.SessionComplete,
    onPlayTopic: (String) -> Unit,
    onDone: () -> Unit,
) {
    val view = LocalView.current
    val leftAlpha = remember { Animatable(0f) }
    val rightAlpha = remember { Animatable(0f) }
    val rightCount = remember { Animatable(0f) }
    val centerAlpha = remember { Animatable(0f) }
    val centerCount = remember { Animatable(0f) }

    val topicAlphas = remember(state.suggestedTopics.size) {
        state.suggestedTopics.map { Animatable(0f) }
    }

    val context = LocalContext.current
    val shareTextTemplate = stringResource(R.string.share_session_text)
    val appLink = stringResource(R.string.app_link)
    val shareText = remember(state, shareTextTemplate, appLink) {
        val minutes = maxOf(1, state.sessionDurationSeconds / 60)
        String.format(shareTextTemplate, state.learnedCards, minutes, state.streakDays, appLink)
    }

    LaunchedEffect(Unit) {
        delay(300)

        launch {
            topicAlphas.forEach { anim ->
                launch { anim.animateTo(1f, tween(400)) }
                delay(150)
            }
        }

        leftAlpha.animateTo(1f, tween(400))

        launch { rightAlpha.animateTo(1f, tween(400)) }
        var lastRight = 0
        rightCount.animateTo(state.streakDays.toFloat(), tween(600, easing = FastOutSlowInEasing)) {
            val intVal = value.toInt()
            if (intVal > lastRight) {
                lastRight = intVal
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        }
        delay(200)

        launch { centerAlpha.animateTo(1f, tween(400)) }
        var lastCenter = 0
        centerCount.animateTo(state.learnedCards.toFloat(), tween(800, easing = FastOutSlowInEasing)) {
            val intVal = value.toInt()
            if (intVal > lastCenter) {
                lastCenter = intVal
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(
                    SmoothCornerShape(
                        topLeft = 32.dp,
                        topRight = 32.dp,
                        bottomRight = 0.dp,
                        bottomLeft = 0.dp,
                    ),
                )
                .background(BivrPalette.Surface)
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = stringResource(R.string.session_extra_title),
                style = BivrTypography.title,
                color = Color.Black,
                textAlign = TextAlign.Center,
            )

            if (state.suggestedTopics.isNotEmpty()) {
                Spacer(Modifier.height(28.dp))
                state.suggestedTopics.withIndex().chunked(2).forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        row.forEach { (index, topic) ->
                            TopicPlayCard(
                                title = topic.title,
                                imageUrl = topic.imageUrl,
                                minutes = topic.minutes,
                                scheme = TopicCardScheme.entries[index % TopicCardScheme.entries.size],
                                onPlay = { onPlayTopic(topic.slug) },
                                modifier = Modifier
                                    .weight(1f)
                                    .graphicsLayer {
                                        val anim = topicAlphas.getOrNull(index)?.value ?: 1f
                                        alpha = anim
                                        translationY = (1f - anim) * 50f
                                    },
                            )
                        }
                        if (row.size == 1) Spacer(Modifier.weight(1f))
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }

            Spacer(Modifier.weight(1f))
            Spacer(Modifier.height(24.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(Color.White)
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Top,
                ) {
                    LaurelStat(
                        value = state.cefrLevel,
                        label = stringResource(R.string.session_stat_level),
                        branchRes = R.drawable.ic_palm_branch,
                        highlight = false,
                        modifier = Modifier.weight(1f).graphicsLayer {
                            alpha = leftAlpha.value
                            translationY = (1f - leftAlpha.value) * 50f
                        },
                    )
                    LaurelStat(
                        value = "+${centerCount.value.toInt()}",
                        label = stringResource(R.string.session_stat_words),
                        branchRes = R.drawable.ic_palm_branch,
                        highlight = true,
                        modifier = Modifier.weight(1f).graphicsLayer {
                            alpha = centerAlpha.value
                            translationY = (1f - centerAlpha.value) * 50f
                        },
                    )
                    LaurelStat(
                        value = "${rightCount.value.toInt()}",
                        label = stringResource(R.string.session_stat_days),
                        branchRes = R.drawable.ic_palm_branch,
                        highlight = false,
                        modifier = Modifier.weight(1f).graphicsLayer {
                            alpha = rightAlpha.value
                            translationY = (1f - rightAlpha.value) * 50f
                        },
                    )
                }

                Spacer(Modifier.height(32.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BivrHeroButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            context.startActivity(Intent.createChooser(intent, null))
                        },
                        modifier = Modifier.size(56.dp),
                        shape = CircleShape,
                        color = Color.Black.copy(alpha = 0.05f),
                        contentPadding = PaddingValues(0.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = stringResource(R.string.session_share_cd),
                            tint = Color.Black,
                        )
                    }

                    BivrHeroButton(
                        onClick = onDone,
                        modifier = Modifier.weight(1f),
                        color = BivrPalette.Ink,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 16.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.session_continue),
                            color = Color.White,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}
