@file:OptIn(ExperimentalTextApi::class)

package io.bivr.core.ui.tokens

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.bivr.core.ui.R

/**
 * App font: **Geist everywhere** — titles and body alike. Bundled as a single
 * variable font (`res/font/geist.ttf`, wght 100–900, with full Cyrillic), each
 * [FontWeight] mapped to the matching weight axis via [FontVariation].
 */
private fun geist(weight: FontWeight, axis: Int) = Font(
    resId = R.font.geist,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(axis)),
)

val GeistFontFamily: FontFamily = FontFamily(
    geist(FontWeight.Light, 300),
    geist(FontWeight.Normal, 400),
    geist(FontWeight.Medium, 500),
    geist(FontWeight.SemiBold, 600),
    geist(FontWeight.Bold, 700),
    geist(FontWeight.Black, 900),
)

object BivrTypography {

    val h1: TextStyle = TextStyle(
        fontFamily = GeistFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    )

    /** Mid-weight 20sp display — sentence prompts, mini-game heading text. */
    val title: TextStyle = TextStyle(
        fontFamily = GeistFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    )

    /** 14sp regular — header chrome (back label, pill action, page step). */
    val label: TextStyle = TextStyle(
        fontFamily = GeistFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 18.sp,
    )

    val body: TextStyle = TextStyle(
        fontFamily = GeistFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    )

    val bodySemiBold: TextStyle = body.copy(fontWeight = FontWeight.SemiBold)

    val subtitle: TextStyle = TextStyle(
        fontFamily = GeistFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    )

    val caption: TextStyle = TextStyle(
        fontFamily = GeistFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    )
}

/**
 * Material 3 [Typography] with every role on [GeistFontFamily], so all Material
 * components and `MaterialTheme.typography.*` usages share the one app font.
 * Installed by [BivrTheme].
 */
val BivrMaterialTypography: Typography = Typography().run {
    copy(
        displayLarge = displayLarge.copy(fontFamily = GeistFontFamily),
        displayMedium = displayMedium.copy(fontFamily = GeistFontFamily),
        displaySmall = displaySmall.copy(fontFamily = GeistFontFamily),
        headlineLarge = headlineLarge.copy(fontFamily = GeistFontFamily),
        headlineMedium = headlineMedium.copy(fontFamily = GeistFontFamily),
        headlineSmall = headlineSmall.copy(fontFamily = GeistFontFamily),
        titleLarge = titleLarge.copy(fontFamily = GeistFontFamily),
        titleMedium = titleMedium.copy(fontFamily = GeistFontFamily),
        titleSmall = titleSmall.copy(fontFamily = GeistFontFamily),
        bodyLarge = bodyLarge.copy(fontFamily = GeistFontFamily),
        bodyMedium = bodyMedium.copy(fontFamily = GeistFontFamily),
        bodySmall = bodySmall.copy(fontFamily = GeistFontFamily),
        labelLarge = labelLarge.copy(fontFamily = GeistFontFamily),
        labelMedium = labelMedium.copy(fontFamily = GeistFontFamily),
        labelSmall = labelSmall.copy(fontFamily = GeistFontFamily),
    )
}
