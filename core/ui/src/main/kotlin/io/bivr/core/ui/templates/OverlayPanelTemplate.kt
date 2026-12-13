package io.bivr.core.ui.templates

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.core.ui.tokens.GeistFontFamily
import io.bivr.core.ui.tokens.feedback.BivrHaptics

private val HeaderTopGap = 8.dp
private val HeaderBarHeight = 56.dp
private val HeaderContentGap = 16.dp
private const val ScrimRampPx = 240f

/**
 * Template: dark overlay page shell with a floating pinned header and a scroll-driven
 * top scrim gradient (0 recompositions during scroll — scrim alpha is read inside [drawBehind]).
 */
@Composable
fun OverlayPanelTemplate(
    title: String = "",
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backIcon: ImageVector = Icons.AutoMirrored.Filled.ArrowBack,
    backContentDescription: String? = null,
    trailingAction: (@Composable () -> Unit)? = null,
    header: (@Composable () -> Unit)? = null,
    scrollState: ScrollState = rememberScrollState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val headerScrim = remember {
        Brush.verticalGradient(
            colors = listOf(
                Color.Black,
                Color.Black.copy(alpha = 0.9f),
                Color.Black.copy(alpha = 0.5f),
                Color.Transparent,
            ),
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Transparent),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(bottom = navBottom + 24.dp),
        ) {
            Spacer(Modifier.height(statusTop + HeaderTopGap + HeaderBarHeight + HeaderContentGap))
            content()
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val a = (scrollState.value / ScrimRampPx).coerceIn(0f, 1f)
                    if (a > 0f) drawRect(brush = headerScrim, alpha = a)
                },
        ) {
            Spacer(Modifier.height(statusTop + HeaderTopGap))
            if (header != null) {
                header()
            } else {
                OverlayPanelTopBar(
                    title = title,
                    onBack = onBack,
                    backIcon = backIcon,
                    backContentDescription = backContentDescription,
                    trailingAction = trailingAction,
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
fun OverlayPanelTopBar(
    title: String,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
    backIcon: ImageVector = Icons.AutoMirrored.Filled.ArrowBack,
    backContentDescription: String? = null,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(HeaderBarHeight)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (onBack != null) {
            val context = LocalContext.current
            Icon(
                imageVector = backIcon,
                contentDescription = backContentDescription,
                tint = Color.White,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.1f))
                    .clickable {
                        BivrHaptics.tick(context)
                        onBack()
                    }
                    .padding(9.dp),
            )
        }
        Text(
            text = title,
            color = Color.White,
            fontFamily = GeistFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 20.sp,
        )
        if (trailingAction != null) {
            Box(modifier = Modifier.align(Alignment.CenterEnd)) {
                trailingAction()
            }
        }
    }
}
