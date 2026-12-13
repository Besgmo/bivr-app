package io.bivr.core.ui.atoms

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.rememberTooltipState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import io.bivr.core.ui.tokens.Radius
import io.bivr.core.ui.tokens.Spacing
import kotlinx.coroutines.launch

/**
 * Canonical "puzzle plate" visual primitive — a rounded chip with primary-container
 * background and the same typographic baseline as the assembly board.
 *
 * Used everywhere a plate-shaped affordance is needed:
 *  - puzzle slots in the constructor (`PuzzlePlateRow`)
 *  - inline `` `code` `` chunks in tutor markdown (`MarkdownText`)
 *  - formula / key-chunk chips in the tutor brief card (`TutorBriefCard`)
 *
 * Pass [tooltipText] (or [tooltipContent] for a custom composable body) to attach
 * a Material3 tooltip that auto-positions relative to the chip — above by default,
 * below if there is no room on top, with horizontal nudges to keep it on screen.
 * Tap on the chip opens the tooltip; tapping outside dismisses it. Only one tooltip
 * across all plates is open at a time (handled by [TooltipDefaults.GlobalMutatorMutex]).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BivrPlate(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onClick: (() -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
    density: PlateDensity = PlateDensity.Normal,
    container: Color = MaterialTheme.colorScheme.primaryContainer,
    disabledContainer: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
    content: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    tooltipText: String? = null,
    tooltipContent: (@Composable () -> Unit)? = null,
) {
    val hasTooltip = tooltipText != null || tooltipContent != null
    if (!hasTooltip) {
        BivrPlateSurface(text, modifier, enabled, onClick, style, density, container, disabledContainer, content)
        return
    }

    val tooltipState = rememberTooltipState(isPersistent = true)
    val scope = rememberCoroutineScope()

    TooltipBox(
        positionProvider = TooltipDefaults.rememberPlainTooltipPositionProvider(),
        tooltip = {
            PlainTooltip(
                containerColor = MaterialTheme.colorScheme.inverseSurface,
                contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            ) {
                if (tooltipContent != null) tooltipContent()
                else Text(text = tooltipText!!)
            }
        },
        state = tooltipState,
        modifier = modifier,
    ) {
        BivrPlateSurface(
            text = text,
            modifier = Modifier,
            enabled = enabled,
            onClick = {
                onClick?.invoke()
                scope.launch { tooltipState.show() }
            },
            style = style,
            density = density,
            container = container,
            disabledContainer = disabledContainer,
            content = content,
        )
    }
}

@Composable
private fun BivrPlateSurface(
    text: String,
    modifier: Modifier,
    enabled: Boolean,
    onClick: (() -> Unit)?,
    style: TextStyle,
    density: PlateDensity,
    container: Color,
    disabledContainer: Color,
    content: Color,
) {
    val bg = if (enabled) container else disabledContainer
    val clickableMod = if (onClick != null && enabled) Modifier.clickable(onClick = onClick) else Modifier

    Surface(
        modifier = modifier.then(clickableMod),
        shape = RoundedCornerShape(Radius.md),
        color = bg,
        contentColor = content,
        tonalElevation = if (enabled) Spacing.xs else Spacing.xxs,
    ) {
        Text(
            text = text,
            style = style.copy(color = content),
            modifier = Modifier.padding(density.padding),
        )
    }
}

/**
 * Padding presets so the same primitive serves both interactive plates
 * (big touch target) and inline glyphs (compact, fits next to body text).
 */
enum class PlateDensity(val padding: PaddingValues) {
    /** Inline / typography-sized — used inside flowing text. */
    Compact(PaddingValues(horizontal = Spacing.sm, vertical = Spacing.xxs)),
    /** Standard tappable size — used in tutor brief chips. */
    Normal(PaddingValues(horizontal = Spacing.md, vertical = Spacing.xs)),
    /** Spacious — used as puzzle plates on the constructor board. */
    Large(PaddingValues(horizontal = Spacing.lg, vertical = Spacing.md)),
}
