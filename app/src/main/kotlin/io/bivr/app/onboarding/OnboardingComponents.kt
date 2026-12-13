package io.bivr.app.onboarding

import androidx.annotation.DrawableRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.bivr.app.R
import io.bivr.core.ui.atoms.BivrHeroButton
import io.bivr.core.ui.atoms.noOrphans
import io.bivr.core.ui.tokens.BivrPalette
import io.bivr.core.ui.tokens.GeistFontFamily

@Composable
fun OnboardingTitle(title: String, subtitle: String? = null, description: String? = null, modifier: Modifier = Modifier) {
    Column(horizontalAlignment = Alignment.Start, modifier = modifier.fillMaxWidth().padding(horizontal = 28.dp)) {
        if (subtitle != null) {
            Text(
                text = subtitle,
                color = Color.Black.copy(alpha = 0.6f),
                fontFamily = GeistFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Start
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        Text(
            text = title.noOrphans(),
            color = Color.Black,
            fontFamily = GeistFontFamily,
            fontSize = 32.sp,
            lineHeight = 42.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Start,
        )
        if (description != null) {
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = description,
                color = Color.Black,
                fontFamily = GeistFontFamily,
                fontSize = 18.sp,
                fontWeight = FontWeight.Normal,
                textAlign = TextAlign.Start,
            )
        }
    }
}

@Composable
fun LanguageCard(
    name: String,
    @DrawableRes flagRes: Int?,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White)
            .border(1.dp, Color.Black.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
            .clickable { onClick() }
            .padding(start = 12.dp, end = 16.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Flag (round badge bundled in res/drawable). The grey ring keeps white
        // parts of a flag from disappearing on the white card.
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .border(1.5.dp, BivrPalette.Outline, CircleShape)
        ) {
            if (flagRes != null) {
                Image(
                    painter = painterResource(flagRes),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Spacer(Modifier.width(14.dp))

        Text(
            text = name,
            fontFamily = GeistFontFamily,
            fontSize = 18.sp,
            fontWeight = FontWeight.SemiBold,
            color = Color.Black,
            modifier = Modifier.weight(1f)
        )

        LanguageCheck(selected = isSelected)
    }
}

/**
 * Trailing selection indicator — an empty light-bordered circle that fills with
 * [BivrPalette.CelebrationGreen] and a black check when selected, mirroring the
 * "added" toggle on the home topic cards.
 */
@Composable
private fun LanguageCheck(selected: Boolean, modifier: Modifier = Modifier) {
    val bg by animateColorAsState(
        targetValue = if (selected) BivrPalette.CelebrationGreen else Color.White,
        animationSpec = tween(180),
        label = "lang-check-bg",
    )
    val borderColor = if (selected) Color.Transparent else Color.Black.copy(alpha = 0.14f)
    Box(
        modifier = modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.5.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Canvas(modifier = Modifier.size(14.dp)) {
                val stroke = 1.6.dp.toPx()
                val w = size.width
                val h = size.height
                val p1 = Offset(w * 0.16f, h * 0.54f)
                val p2 = Offset(w * 0.42f, h * 0.76f)
                val p3 = Offset(w * 0.84f, h * 0.26f)
                drawLine(Color.Black, p1, p2, strokeWidth = stroke, cap = StrokeCap.Round)
                drawLine(Color.Black, p2, p3, strokeWidth = stroke, cap = StrokeCap.Round)
            }
        }
    }
}

/**
 * Bottom navigation row in the results-screen style: a round "back" button on
 * the left and the black primary CTA on the right. Used on every onboarding
 * step except the splash (which only has a single full-width primary).
 */
@Composable
fun OnboardingNavBar(
    primaryText: String,
    onPrimaryClick: () -> Unit,
    onBackClick: () -> Unit,
    primaryEnabled: Boolean = true,
    modifier: Modifier = Modifier,
    primaryButtonModifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 24.dp, end = 24.dp, top = 12.dp, bottom = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BivrHeroButton(
            onClick = onBackClick,
            modifier = Modifier.size(56.dp),
            shape = CircleShape,
            color = Color.Black.copy(alpha = 0.05f),
            contentPadding = PaddingValues(0.dp),
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.onboarding_back),
                tint = Color.Black,
            )
        }

        BivrHeroButton(
            onClick = onPrimaryClick,
            modifier = Modifier.weight(1f).then(primaryButtonModifier),
            enabled = primaryEnabled,
            color = BivrPalette.Ink,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 18.dp),
        ) {
            Text(
                text = primaryText,
                color = Color.White,
                fontFamily = GeistFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun OnboardingBottomBar(
    primaryText: String,
    onPrimaryClick: () -> Unit,
    onSecondaryClick: (() -> Unit)?,
    primaryEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        BivrHeroButton(
            onClick = onPrimaryClick,
            enabled = primaryEnabled,
            modifier = Modifier.fillMaxWidth().height(64.dp),
            color = BivrPalette.Ink,
            contentPadding = PaddingValues(0.dp),
        ) {
            Text(
                text = primaryText,
                color = Color.White,
                fontFamily = GeistFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp,
            )
        }
        
        if (onSecondaryClick != null) {
            TextButton(
                onClick = onSecondaryClick,
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text(
                    text = stringResource(R.string.onboarding_back),
                    color = Color.Black.copy(alpha = 0.6f),
                    fontFamily = GeistFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 16.sp,
                )
            }
        } else {
            Spacer(Modifier.height(48.dp))
        }
    }
}
