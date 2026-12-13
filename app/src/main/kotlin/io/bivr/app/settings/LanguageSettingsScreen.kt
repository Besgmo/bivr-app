package io.bivr.app.settings

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.app.R
import io.bivr.core.ui.atoms.BivrGlassDivider
import io.bivr.core.ui.atoms.BivrGlassGroup
import io.bivr.core.ui.atoms.BivrHeroButton
import io.bivr.core.ui.molecules.BivrListRow
import io.bivr.core.ui.tokens.BivrPalette

/**
 * Language picker — a sub-screen of [SettingsScreen] (same in-place pattern as
 * game-session/developer). Two sections:
 *
 *  - **Learning language (L2):** what you study (the sentence + audio). Calls
 *    [SettingsViewModel.setTargetLanguage], which rebuilds the session.
 *  - **Interface & explanations (L1):** the UI language, which also drives the
 *    translation / transcription / explanation language. Calls
 *    [SettingsViewModel.setLanguage], recreating the activity into the new locale.
 *
 * The active option in each section shows a check.
 */
@Composable
fun LanguageSettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel,
) {
    val currentNative = viewModel.currentLanguageTag()
    val currentTarget by viewModel.targetLanguage.collectAsStateWithLifecycle()
    
    var selectedNative by remember { mutableStateOf(currentNative) }
    var selectedTarget by remember { mutableStateOf(currentTarget) }

    // Interface and study language must differ — otherwise the "translation" would
    // just repeat the studied phrase. Disable the conflicting option in each list.
    val systemNative = viewModel.systemNativeResolved()
    val resolvedInterface = if (selectedNative.isEmpty()) systemNative else selectedNative
    
    var showResetConfirm by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val isChanged = selectedTarget != currentTarget || selectedNative != currentNative
    val isAtBottom by remember {
        derivedStateOf {
            scrollState.maxValue == 0 || scrollState.value >= scrollState.maxValue - 50
        }
    }
    val showSticky = isChanged && !isAtBottom

    Box(modifier = Modifier.fillMaxSize()) {
        SettingsScaffold(
            title = stringResource(R.string.settings_language), 
            onBack = onBack,
            scrollState = scrollState,
        ) {
            // ── Learning language (L2) ──────────────────────────────────────────
        SectionHeader(
            title = stringResource(R.string.settings_language_learning),
            subtitle = stringResource(R.string.settings_language_learning_desc),
        )
        BivrGlassGroup(Modifier.padding(horizontal = 16.dp)) {
            viewModel.supportedTargetLanguages.forEachIndexed { index, code ->
                if (index > 0) BivrGlassDivider()
                LanguageOptionRow(
                    title = viewModel.languageDisplayName(code),
                    selected = selectedTarget == code,
                    // Can't learn the language the interface is already in.
                    enabled = code != resolvedInterface,
                    onClick = { selectedTarget = code },
                )
            }
        }

        // ── Interface & explanations (L1) ───────────────────────────────────
        SectionHeader(
            title = stringResource(R.string.settings_language_interface),
            subtitle = stringResource(R.string.settings_language_interface_desc),
        )
        BivrGlassGroup(Modifier.padding(horizontal = 16.dp)) {
            LanguageOptionRow(
                title = stringResource(R.string.settings_language_system),
                selected = selectedNative.isBlank(),
                // System would resolve to the device language — block if that's the
                // language being studied.
                enabled = systemNative != selectedTarget,
                onClick = { selectedNative = "" },
            )
            viewModel.supportedLanguages.forEach { option ->
                BivrGlassDivider()
                LanguageOptionRow(
                    title = option.displayName,
                    selected = selectedNative == option.tag,
                    // Can't read explanations in the language you're studying.
                    enabled = option.tag != selectedTarget,
                    onClick = { selectedNative = option.tag },
                )
            }
        }

        // Save — applies the language choice and (after confirmation) wipes progress.
        Spacer(Modifier.height(40.dp))
        BivrHeroButton(
            onClick = { showResetConfirm = true },
            enabled = isChanged,
            color = Color.White,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        ) {
            Text(
                text = stringResource(R.string.settings_save),
                color = BivrPalette.Ink,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }

    // Sticky button
    AnimatedVisibility(
        visible = showSticky,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        modifier = Modifier.align(Alignment.BottomCenter)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.8f), Color.Black)
                    )
                )
                .padding(top = 24.dp)
        ) {
            val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
            BivrHeroButton(
                onClick = { showResetConfirm = true },
                color = Color.White,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = navBottom + 24.dp),
            ) {
                Text(
                    text = stringResource(R.string.settings_save),
                    color = BivrPalette.Ink,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        }
    }
}

    if (showResetConfirm) {
        ConfirmResetDialog(
            onConfirm = {
                if (selectedTarget != currentTarget) {
                    viewModel.setTargetLanguage(selectedTarget)
                }
                if (selectedNative != currentNative) {
                    viewModel.setLanguage(selectedNative)
                }
                viewModel.resetKeepingTopics()
                showResetConfirm = false
                onBack()
            },
            onDismiss = { showResetConfirm = false },
        )
    }
}

@Composable
private fun SectionHeader(title: String, subtitle: String) {
    Spacer(Modifier.height(24.dp))
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Text(
            text = title,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = subtitle,
            color = Color.White.copy(alpha = 0.5f),
            fontSize = 13.sp,
        )
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
private fun LanguageOptionRow(
    title: String,
    selected: Boolean,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    BivrListRow(
        title = title,
        onClick = onClick,
        enabled = enabled,
        trailing = if (selected && enabled) {
            {
                Icon(
                    Icons.Filled.Check,
                    contentDescription = null,
                    tint = BivrPalette.CelebrationGreen,
                    modifier = Modifier.size(22.dp),
                )
            }
        } else null,
    )
}
