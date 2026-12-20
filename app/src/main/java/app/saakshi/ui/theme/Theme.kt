package app.saakshi.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SaakshiDarkScheme = darkColorScheme(
    primary = SaakshiYellow,
    onPrimary = SaakshiBlack,
    primaryContainer = Color(0xFF403513),
    onPrimaryContainer = SaakshiYellow,
    secondary = SaakshiYellow,
    onSecondary = SaakshiBlack,
    secondaryContainer = SaakshiSurfaceElevated,
    onSecondaryContainer = SaakshiWhite,
    tertiary = SaakshiSuccessGreen,
    onTertiary = SaakshiBlack,
    background = SaakshiBlack,
    onBackground = SaakshiWhite,
    surface = SaakshiSurface,
    onSurface = SaakshiWhite,
    surfaceVariant = SaakshiSurfaceElevated,
    onSurfaceVariant = SaakshiMutedText,
    outline = SaakshiBorder,
    surfaceTint = SaakshiSurface,
    surfaceContainer = SaakshiSurface,
    surfaceContainerHigh = SaakshiSurfaceElevated,
    surfaceContainerHighest = SaakshiSurfaceElevated,
    outlineVariant = SaakshiRule,
    error = Color(0xFFFF8585),
    onError = SaakshiBlack,
)

@Composable
fun SaakshiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SaakshiDarkScheme,
        typography = SaakshiTypography,
        content = content,
    )
}
