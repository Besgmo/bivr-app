package io.bivr.app.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Warning
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.bivr.app.R
import io.bivr.core.ui.atoms.BivrGlassDivider
import io.bivr.core.ui.atoms.BivrGlassGroup
import io.bivr.core.ui.atoms.BivrSwitch
import io.bivr.core.ui.atoms.IconRowDividerStart
import io.bivr.core.ui.molecules.BivrListRow
import io.bivr.core.ui.tokens.BivrPalette

@Composable
fun NotificationSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel,
) {
    val systemNotifEnabled by viewModel.systemNotificationsEnabled.collectAsStateWithLifecycle()
    val dailyGoalEnabled by viewModel.dailyGoalEnabled.collectAsStateWithLifecycle()
    val stakeDeadlineEnabled by viewModel.stakeDeadlineEnabled.collectAsStateWithLifecycle()
    val stakeMissEnabled by viewModel.stakeMissEnabled.collectAsStateWithLifecycle()

    SettingsScaffold(title = stringResource(R.string.settings_notifications), onBack = onBack) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
            BivrGlassGroup {
                BivrListRow(
                    title = stringResource(R.string.settings_system_notifications),
                    icon = Icons.Filled.Notifications,
                    iconColor = BivrPalette.SettingsOrange,
                    onClick = { viewModel.setSystemNotificationsEnabled(!systemNotifEnabled) },
                    trailing = { BivrSwitch(systemNotifEnabled, viewModel::setSystemNotificationsEnabled) },
                )
                BivrGlassDivider(IconRowDividerStart)
                BivrListRow(
                    title = stringResource(R.string.settings_daily_goal_notifications),
                    icon = Icons.Filled.Flag,
                    iconColor = BivrPalette.SettingsGreen,
                    onClick = { viewModel.setDailyGoalEnabled(!dailyGoalEnabled) },
                    trailing = { BivrSwitch(dailyGoalEnabled, viewModel::setDailyGoalEnabled) },
                )
                BivrGlassDivider(IconRowDividerStart)
                BivrListRow(
                    title = stringResource(R.string.settings_stake_deadline_notifications),
                    icon = Icons.Filled.Timer,
                    iconColor = BivrPalette.Warning,
                    onClick = { viewModel.setStakeDeadlineEnabled(!stakeDeadlineEnabled) },
                    trailing = { BivrSwitch(stakeDeadlineEnabled, viewModel::setStakeDeadlineEnabled) },
                )
                BivrGlassDivider(IconRowDividerStart)
                BivrListRow(
                    title = stringResource(R.string.settings_stake_miss_notifications),
                    icon = Icons.Filled.Warning,
                    iconColor = BivrPalette.Danger,
                    onClick = { viewModel.setStakeMissEnabled(!stakeMissEnabled) },
                    trailing = { BivrSwitch(stakeMissEnabled, viewModel::setStakeMissEnabled) },
                )
            }
        }
    }
}
