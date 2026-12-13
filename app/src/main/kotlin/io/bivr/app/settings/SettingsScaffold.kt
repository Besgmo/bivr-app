package io.bivr.app.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import io.bivr.app.R
import io.bivr.core.ui.templates.OverlayPanelTemplate

/** Thin feature wrapper over [OverlayPanelTemplate] binding the localized back label. */
@Composable
fun SettingsScaffold(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    OverlayPanelTemplate(
        title = title,
        modifier = modifier,
        onBack = onBack,
        backContentDescription = stringResource(R.string.settings_back_cd),
        scrollState = scrollState,
        content = content,
    )
}
