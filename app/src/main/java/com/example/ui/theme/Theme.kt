package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Shapes
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val KaunasLightColorScheme = lightColorScheme(
    primary = PrimaryPurple,
    onPrimary = SurfaceWhite,
    primaryContainer = LavenderCanvas,
    onPrimaryContainer = DeepPurple,
    secondary = WalkPurple,
    onSecondary = SurfaceWhite,
    secondaryContainer = SoftGrey,
    onSecondaryContainer = CharcoalText,
    tertiary = BusBlue,
    onTertiary = SurfaceWhite,
    background = LavenderCanvas,
    onBackground = CharcoalText,
    surface = SurfaceWhite,
    onSurface = CharcoalText,
    surfaceVariant = SoftGrey,
    onSurfaceVariant = MutedSlate,
    outline = InputBorder,
    outlineVariant = HairlineDivider,
    error = AlertCoral,
    onError = SurfaceWhite,
)

val KaunasGoShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun kaunasOutlinedTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = CharcoalText,
    unfocusedTextColor = CharcoalText,
    disabledTextColor = MutedSlate,
    errorTextColor = CharcoalText,
    focusedContainerColor = InputBackground,
    unfocusedContainerColor = InputBackground,
    disabledContainerColor = SoftGrey,
    errorContainerColor = InputBackground,
    cursorColor = PrimaryPurple,
    errorCursorColor = AlertCoral,
    focusedBorderColor = PrimaryPurple,
    unfocusedBorderColor = InputBorder,
    errorBorderColor = AlertCoral,
    focusedLabelColor = PrimaryPurple,
    unfocusedLabelColor = MutedSlate,
    focusedPlaceholderColor = MutedSlate,
    unfocusedPlaceholderColor = MutedSlate,
    focusedLeadingIconColor = PrimaryPurple,
    unfocusedLeadingIconColor = MutedSlate,
    focusedTrailingIconColor = PrimaryPurple,
    unfocusedTrailingIconColor = MutedSlate,
)

/**
 * KaunasGo consistently uses the signature light lavender/white/purple design system
 * regardless of system dark mode so white cards and dark charcoal input text remain
 * crisp and readable at all times.
 */
@Composable
fun KaunasGoTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = KaunasLightColorScheme,
        typography = KaunasGoTypography,
        shapes = KaunasGoShapes,
        content = content,
    )
}
