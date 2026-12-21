package com.evglukhov.twobrotherschess.ui.theme

import androidx.compose.material3.Typography as MaterialTypography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.evglukhov.twobrotherschess.R

private val Manrope = FontFamily(
    manropeFont(FontWeight.Normal, 400),
    manropeFont(FontWeight.Medium, 500),
    manropeFont(FontWeight.SemiBold, 600),
    manropeFont(FontWeight.Bold, 700),
    manropeFont(FontWeight.ExtraBold, 800)
)

private val BaseTypography = MaterialTypography()

val Typography = BaseTypography.copy(
    displayLarge = manropeStyle(36, 44, FontWeight.Bold, -0.5f),
    displayMedium = manropeStyle(32, 40, FontWeight.Bold),
    displaySmall = manropeStyle(28, 36, FontWeight.Bold, -0.5f),
    headlineLarge = manropeStyle(28, 36, FontWeight.Bold, -0.5f),
    headlineMedium = manropeStyle(24, 32, FontWeight.SemiBold, -0.25f),
    headlineSmall = manropeStyle(20, 28, FontWeight.SemiBold),
    titleLarge = manropeStyle(20, 28, FontWeight.Bold),
    titleMedium = manropeStyle(16, 24, FontWeight.SemiBold),
    titleSmall = manropeStyle(14, 20, FontWeight.SemiBold),
    bodyLarge = manropeStyle(16, 24, FontWeight.Normal),
    bodyMedium = manropeStyle(14, 20, FontWeight.Normal),
    bodySmall = manropeStyle(12, 16, FontWeight.Normal),
    labelLarge = manropeStyle(14, 20, FontWeight.SemiBold),
    labelMedium = manropeStyle(12, 16, FontWeight.Medium),
    labelSmall = manropeStyle(11, 16, FontWeight.Medium)
)

private fun manropeStyle(
    size: Int,
    lineHeight: Int,
    weight: FontWeight,
    letterSpacing: Float = 0f
) = TextStyle(
    fontFamily = Manrope,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.sp
)

@OptIn(ExperimentalTextApi::class)
private fun manropeFont(weight: FontWeight, axisWeight: Int) = Font(
    resId = R.font.manrope_variable,
    weight = weight,
    variationSettings = FontVariation.Settings(
        FontVariation.weight(axisWeight)
    )
)