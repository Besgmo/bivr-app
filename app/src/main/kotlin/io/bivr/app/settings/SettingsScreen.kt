package io.bivr.app.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.bivr.app.BuildConfig
import io.bivr.app.R
import io.bivr.core.ui.atoms.BivrGlassDivider
import io.bivr.core.ui.atoms.BivrGlassGroup
import io.bivr.core.ui.atoms.IconRowDividerStart
import io.bivr.core.ui.molecules.BivrListRow
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.SmoothCornerShape

/**
 * Main settings page — the right page of the home pager (swipe right to open).
 * Three numbers over grouped rows, built from the components in this package; the
 * "Developer" row opens [DeveloperSettingsScreen] in place (back returns here).
 */
@Composable
fun SettingsScreen(
    onClose: () -> Unit = {},
    isOpen: Boolean = true,
    onSubScreenChange: (Boolean) -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    var showDeveloper by remember { mutableStateOf(false) }
    var showGameSession by remember { mutableStateOf(false) }
    var showLanguage by remember { mutableStateOf(false) }

    var showNotifications by remember { mutableStateOf(false) }

    // Tell the host a sub-screen is open so it can disable the panel swipe — then
    // back returns to this settings menu, not all the way to the home screen.
    LaunchedEffect(showDeveloper, showGameSession, showLanguage, showNotifications) {
        onSubScreenChange(showDeveloper || showGameSession || showLanguage || showNotifications)
    }

    if (showDeveloper) {
        BackHandler { showDeveloper = false }
        DeveloperSettingsScreen(onBack = { showDeveloper = false })
        return
    }

    if (showGameSession) {
        BackHandler { showGameSession = false }
        GameSessionSettingsScreen(onBack = { showGameSession = false }, viewModel = viewModel)
        return
    }

    if (showLanguage) {
        BackHandler { showLanguage = false }
        LanguageSettingsScreen(onBack = { showLanguage = false }, viewModel = viewModel)
        return
    }

    if (showNotifications) {
        BackHandler { showNotifications = false }
        NotificationSettingsScreen(onBack = { showNotifications = false }, viewModel = viewModel)
        return
    }

    val learned by viewModel.learned.collectAsStateWithLifecycle()
    val awards by viewModel.unlockedAchievements.collectAsStateWithLifecycle()
    val target by viewModel.targetLanguage.collectAsStateWithLifecycle()
    // The panel stays composed while it is off screen, so count again on opening.
    LaunchedEffect(isOpen) {
        if (isOpen) viewModel.refreshLearned()
    }

    SettingsScaffold(title = stringResource(R.string.settings_title), onBack = onClose) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ProgressNumbers(words = learned.first, days = learned.second, awards = awards.size)
            BivrGlassGroup {
                BivrListRow(
                    title = stringResource(R.string.settings_notifications),
                    icon = Icons.Filled.Notifications,
                    iconColor = BivrPalette.SettingsOrange,
                    onClick = { showNotifications = true },
                    trailing = { Chevron() },
                )
                BivrGlassDivider(IconRowDividerStart)
                BivrListRow(
                    title = stringResource(R.string.settings_game_session),
                    icon = Icons.Filled.SportsEsports,
                    iconColor = BivrPalette.SettingsPurple,
                    onClick = { showGameSession = true },
                    trailing = { Chevron() },
                )
                BivrGlassDivider(IconRowDividerStart)
                BivrListRow(
                    title = stringResource(R.string.settings_language),
                    subtitle = viewModel.languageDisplayName(target),
                    icon = Icons.Filled.Translate,
                    iconColor = BivrPalette.SettingsBlue,
                    onClick = { showLanguage = true },
                    trailing = { Chevron() },
                )
            }
            if (BuildConfig.DEBUG) {
                BivrGlassGroup {
                    BivrListRow(
                        title = stringResource(R.string.settings_developer),
                        icon = Icons.Filled.Build,
                        iconColor = BivrPalette.SettingsSlate,
                        onClick = { showDeveloper = true },
                        trailing = { Chevron() },
                    )
                }
            }
        }
    }
}

@Composable
private fun Chevron() {
    Icon(
        Icons.AutoMirrored.Filled.KeyboardArrowRight,
        contentDescription = null,
        tint = Color.White.copy(alpha = 0.4f),
        modifier = Modifier.size(24.dp),
    )
}

/** Words, days with lessons and achievements. */
@Composable
private fun ProgressNumbers(words: Int, days: Int, awards: Int) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Number(words, stringResource(R.string.session_stat_words), Modifier.weight(1f))
        Number(days, stringResource(R.string.session_stat_days), Modifier.weight(1f))
        Number(awards, stringResource(R.string.achievements_title), Modifier.weight(1f))
    }
}

@Composable
private fun Number(value: Int, label: String, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(SmoothCornerShape(20.dp, smoothing = 1f))
            .background(Color.White.copy(alpha = 0.08f))
            .padding(vertical = 14.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text = value.toString(), color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(text = label, color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, maxLines = 1)
    }
}
