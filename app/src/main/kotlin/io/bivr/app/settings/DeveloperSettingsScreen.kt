package io.bivr.app.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.bivr.app.R
import io.bivr.app.achievements.badgeResFor
import io.bivr.core.ui.tokens.BivrPalette

/**
 * Developer tools — virtual-day advance, full reset, notification testing and
 * per-achievement unlock toggles. Reached from the main [SettingsScreen] via the
 * "Developer" row; [onBack] returns to that list. Will be stripped from product
 * builds later.
 */
@Composable
fun DeveloperSettingsScreen(
    onBack: () -> Unit,
    viewModel: DeveloperSettingsViewModel = hiltViewModel(),
) {
    val dayOffset by viewModel.dayOffset.collectAsStateWithLifecycle()
    val unlockedAchievements by viewModel.unlockedAchievements.collectAsStateWithLifecycle()
    var notificationDelay by remember { mutableStateOf(0f) }
    var notificationWithAchievement by remember { mutableStateOf(false) }
    var reminderWordsLeft by remember { mutableStateOf(7f) }
    var reminderMonthly by remember { mutableStateOf(false) }
    var showPreview by remember { mutableStateOf(false) }

    if (showPreview) {
        BackHandler { showPreview = false }
        Box(modifier = Modifier.fillMaxSize().background(BivrPalette.CelebrationGreen)) {
            io.bivr.app.minigame.SessionCompleteStub(
                state = io.bivr.app.minigame.MiniGameState.SessionComplete(
                    learnedCards = 7,
                    sessionDurationSeconds = 152,
                    cefrLevel = "A1",
                    streakDays = 3,
                ),
                onPlayTopic = {},
                onDone = { showPreview = false }
            )
        }
        return
    }

    SettingsScaffold(title = stringResource(R.string.settings_dev_title), onBack = onBack) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(24.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_next_day_desc),
                color = Color.Gray,
            )
            Button(
                onClick = { viewModel.advanceDay() },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BivrPalette.DevAccent),
            ) {
                Text(
                    text = stringResource(R.string.settings_next_day_button, dayOffset),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }

            Text(
                text = stringResource(R.string.settings_reset_desc),
                color = Color.Gray,
            )
            Button(
                onClick = { viewModel.resetEverything() },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BivrPalette.DevAccent),
            ) {
                Text(
                    text = stringResource(R.string.settings_reset_button),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }

            Text(
                text = stringResource(R.string.dev_skip_daily),
                color = Color.Gray,
            )
            Button(
                onClick = { viewModel.passDailyChallenge() },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BivrPalette.DevAccent),
            ) {
                Text(
                    text = stringResource(R.string.dev_finish_task),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }

            Text(
                text = stringResource(R.string.dev_reset_onboarding),
                color = Color.Gray,
            )
            Button(
                onClick = { viewModel.setOnboardingCompleted(false) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BivrPalette.DevAccent),
            ) {
                Text(
                    text = stringResource(R.string.dev_show_onboarding),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }

            val useNewHomeDesign by viewModel.useNewHomeDesign.collectAsStateWithLifecycle()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.dev_new_home_design), color = Color.Gray, modifier = Modifier.weight(1f))
                Switch(
                    checked = useNewHomeDesign,
                    onCheckedChange = { viewModel.setUseNewHomeDesign(it) },
                )
            }

            Text(
                text = stringResource(R.string.dev_test_notifications),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.dev_delay_seconds, notificationDelay.toInt()), color = Color.Gray, modifier = Modifier.weight(1f))
                Slider(
                    value = notificationDelay,
                    onValueChange = { notificationDelay = it },
                    valueRange = 0f..10f,
                    steps = 9,
                    modifier = Modifier.weight(2f),
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(stringResource(R.string.dev_with_achievement_icon), color = Color.Gray, modifier = Modifier.weight(1f))
                Switch(
                    checked = notificationWithAchievement,
                    onCheckedChange = { notificationWithAchievement = it },
                )
            }

            Button(
                onClick = { viewModel.testNotification(notificationDelay.toInt(), notificationWithAchievement) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BivrPalette.DevAccent),
            ) {
                Text(
                    text = stringResource(R.string.dev_test_notification),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }

            Button(
                onClick = { viewModel.sendGoalReminderNow(notificationDelay.toInt()) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BivrPalette.DevAccent),
            ) {
                Text(
                    text = stringResource(R.string.dev_send_goal_reminder),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }

            // Configurable preview of the goal reminder — pick "words left" to see
            // exactly how the copy looks for any count.
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.dev_reminder_words_left, reminderWordsLeft.toInt()),
                    color = Color.Gray,
                    modifier = Modifier.weight(1f),
                )
                Slider(
                    value = reminderWordsLeft,
                    onValueChange = { reminderWordsLeft = it },
                    valueRange = 1f..30f,
                    steps = 28,
                    modifier = Modifier.weight(2f),
                )
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.dev_reminder_monthly),
                    color = Color.Gray,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = reminderMonthly,
                    onCheckedChange = { reminderMonthly = it },
                )
            }

            Button(
                onClick = { viewModel.previewGoalReminder(reminderWordsLeft.toInt(), reminderMonthly, notificationDelay.toInt()) },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BivrPalette.DevAccent),
            ) {
                Text(
                    text = stringResource(R.string.dev_preview_goal_reminder),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }

            Text(
                text = stringResource(R.string.dev_achievements_tools),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )

            Button(
                onClick = { viewModel.forceShowReviewPopup() },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BivrPalette.DevAccent),
            ) {
                Text(
                    text = stringResource(R.string.dev_show_review_popup),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }

            Button(
                onClick = { showPreview = true },
                modifier = Modifier.fillMaxWidth().height(56.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BivrPalette.DevAccent),
            ) {
                Text(
                    text = stringResource(R.string.dev_results_screen),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                )
            }

            // Apply any launcher icon directly (bypasses the unlock gate) to test
            // it on the home screen. Switching away from the default icon means an
            // IDE relaunch targets the now-disabled default — launch from the home
            // screen instead, or pick "Default" here to restore it.
            Text(
                text = stringResource(R.string.dev_app_icons_test),
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
            )
            viewModel.allAppIcons.forEach { icon ->
                Button(
                    onClick = { viewModel.applyIcon(icon.id) },
                    modifier = Modifier.fillMaxWidth().height(56.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BivrPalette.DevAccent),
                ) {
                    Text(
                        text = stringResource(icon.displayNameRes),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                viewModel.allAchievements.filter { badgeResFor(it.id) != null }.forEach { ach ->
                    val isUnlocked = ach.id in unlockedAchievements
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewModel.toggleAchievement(ach.id, !isUnlocked) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Checkbox(
                            checked = isUnlocked,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(
                                checkedColor = BivrPalette.DevAccent,
                                uncheckedColor = Color.Gray,
                            ),
                        )
                        Spacer(Modifier.width(16.dp))
                        Column {
                            Text(
                                text = stringResource(ach.titleRes),
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = stringResource(ach.descriptionRes),
                                color = Color.Gray,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }
        }
    }
}
