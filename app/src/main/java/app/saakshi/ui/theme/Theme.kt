package app.saakshi.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val SaakshiDarkScheme = darkColorScheme(
    primary = SaakshiYellow,
    onPrimary = SaakshiBlack,
    secondary = SaakshiRed,
    onSecondary = SaakshiWhite,
    background = SaakshiBlack,
    onBackground = SaakshiWhite,
    surface = SaakshiSurface,
    onSurface = SaakshiWhite,
    surfaceVariant = SaakshiSurfaceElevated,
    onSurfaceVariant = SaakshiMutedText,
    outline = SaakshiBorder,
    error = SaakshiRed,
    onError = SaakshiWhite,
)

@Composable
fun SaakshiTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SaakshiDarkScheme,
        typography = SaakshiTypography,
        content = content,
    )
}
