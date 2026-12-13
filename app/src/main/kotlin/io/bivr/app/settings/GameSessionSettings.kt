package io.bivr.app.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.app.R
import io.bivr.core.model.CefrLevel
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.BivrTypography

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll

@Composable
fun GameSessionSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel
) {
    val dailyWordGoal by viewModel.dailyWordGoal.collectAsStateWithLifecycle()
    val maxCefrLevel by viewModel.maxCefrLevel.collectAsStateWithLifecycle()
    val selectedTopics by viewModel.selectedTopicsFlow.collectAsStateWithLifecycle()
    val availableTopics by viewModel.availableTopics.collectAsStateWithLifecycle()

    SettingsScaffold(title = stringResource(R.string.settings_game_session), onBack = onBack) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            GameSessionSettings(
                dailyWordGoal = dailyWordGoal,
                onDailyWordGoalChange = viewModel::setDailyWordGoal,
                maxCefrLevel = maxCefrLevel,
                onMaxCefrLevelChange = viewModel::setMaxCefrLevel,
                selectedTopics = selectedTopics,
                onToggleTopic = viewModel::toggleTopic,
                availableTopics = availableTopics,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
private fun GameSessionSettings(
    dailyWordGoal: Int,
    onDailyWordGoalChange: (Int) -> Unit,
    maxCefrLevel: String,
    onMaxCefrLevelChange: (String) -> Unit,
    selectedTopics: Set<String>,
    onToggleTopic: (String) -> Unit,
    availableTopics: List<io.bivr.app.home.TopicCard>,
) {
    var showTopicDialog by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Slider for Words
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.game_session_words_title),
                    style = BivrTypography.label.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
                Text(
                    text = dailyWordGoal.toString(),
                    style = BivrTypography.label,
                    color = BivrPalette.DevAccent
                )
            }
            Text(
                text = stringResource(R.string.game_session_words_desc),
                style = BivrTypography.body.copy(fontSize = 13.sp),
                color = Color.White.copy(alpha = 0.6f)
            )
            Slider(
                value = dailyWordGoal.toFloat(),
                onValueChange = { onDailyWordGoalChange(it.toInt()) },
                valueRange = 5f..30f,
                steps = 24,
                colors = SliderDefaults.colors(
                    thumbColor = BivrPalette.DevAccent,
                    activeTrackColor = BivrPalette.DevAccent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                )
            )
        }

        // Slider for CEFR
        val cefrLevels = CefrLevel.entries
        val currentCefrIndex = cefrLevels.indexOfFirst { it.name == maxCefrLevel }.coerceAtLeast(0)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.game_session_difficulty_title),
                    style = BivrTypography.label.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White
                )
                Text(
                    text = maxCefrLevel,
                    style = BivrTypography.label,
                    color = BivrPalette.DevAccent
                )
            }
            Text(
                text = stringResource(R.string.game_session_difficulty_desc),
                style = BivrTypography.body.copy(fontSize = 13.sp),
                color = Color.White.copy(alpha = 0.6f)
            )
            Slider(
                value = currentCefrIndex.toFloat(),
                onValueChange = { onMaxCefrLevelChange(cefrLevels[it.toInt()].name) },
                valueRange = 0f..(cefrLevels.size - 1).toFloat(),
                steps = cefrLevels.size - 2,
                colors = SliderDefaults.colors(
                    thumbColor = BivrPalette.DevAccent,
                    activeTrackColor = BivrPalette.DevAccent,
                    inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                )
            )
        }

        // Topics
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White.copy(alpha = 0.05f))
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.game_session_topics_title),
                style = BivrTypography.label.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White
            )
            Text(
                text = stringResource(R.string.game_session_topics_desc),
                style = BivrTypography.body.copy(fontSize = 13.sp),
                color = Color.White.copy(alpha = 0.6f)
            )
            
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                selectedTopics.forEach { topic ->
                    TopicChip(
                        text = availableTopics.firstOrNull { it.slug == topic }?.title ?: topic,
                        isSelected = true,
                        onRemove = { onToggleTopic(topic) }
                    )
                }
                
                TopicChip(
                    text = stringResource(R.string.game_session_add_topic_short),
                    isSelected = false,
                    onClick = { showTopicDialog = true }
                )
            }
        }
    }

    if (showTopicDialog) {
        ModalBottomSheet(
            onDismissRequest = { showTopicDialog = false },
            containerColor = BivrPalette.Ink,
            contentColor = Color.White,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text = stringResource(R.string.game_session_add_topic),
                    style = BivrTypography.h1.copy(fontSize = 24.sp),
                    color = Color.White
                )
                
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    availableTopics.forEach { topic ->
                        val isSelected = selectedTopics.contains(topic.slug)
                        Surface(
                            shape = CircleShape,
                            color = if (isSelected) BivrPalette.Accent else Color.White.copy(alpha = 0.1f),
                            modifier = Modifier
                                .clickable { onToggleTopic(topic.slug) }
                                .padding(2.dp)
                        ) {
                            Text(
                                text = topic.title,
                                style = BivrTypography.label.copy(
                                    color = if (isSelected) BivrPalette.Ink else Color.White
                                ),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TopicChip(
    text: String,
    isSelected: Boolean,
    onClick: (() -> Unit)? = null,
    onRemove: (() -> Unit)? = null,
) {
    Surface(
        shape = CircleShape,
        color = if (isSelected) BivrPalette.Accent else Color.White.copy(alpha = 0.1f),
        modifier = Modifier.let {
            if (onClick != null) it.clickable(onClick = onClick) else it
        }
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            Text(
                text = text,
                style = BivrTypography.body.copy(
                    fontWeight = FontWeight.SemiBold,
                    color = if (isSelected) BivrPalette.Ink else Color.White
                )
            )
            if (onRemove != null) {
                Spacer(Modifier.width(6.dp))
                Icon(
                    Icons.Default.Close,
                    contentDescription = stringResource(R.string.settings_remove_topic_cd),
                    tint = BivrPalette.Ink,
                    modifier = Modifier
                        .size(16.dp)
                        .clickable(onClick = onRemove)
                )
            }
        }
    }
}
