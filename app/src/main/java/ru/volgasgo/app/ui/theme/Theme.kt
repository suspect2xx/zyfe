package ru.volgasgo.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val ZyfeLime = Color(0xFFA3E635)
val ZyfeLimeDim = Color(0xFF1A240B)
val ZyfeSky = Color(0xFF60A5FA)
val ZyfeAmber = Color(0xFFFBBF24)
val ZyfeCoral = Color(0xFFFB7185)

private val DarkColors = darkColorScheme(
    primary = ZyfeLime,
    onPrimary = Color(0xFF0E1405),
    primaryContainer = ZyfeLimeDim,
    onPrimaryContainer = Color(0xFFD9F99D),
    secondary = Color(0xFF9CA3AF),
    onSecondary = Color(0xFF111317),
    secondaryContainer = Color(0xFF1D2026),
    onSecondaryContainer = Color(0xFFE5E7EB),
    background = Color(0xFF0B0C0E),
    onBackground = Color(0xFFF2F4F7),
    surface = Color(0xFF0B0C0E),
    onSurface = Color(0xFFF2F4F7),
    surfaceVariant = Color(0xFF14161B),
    onSurfaceVariant = Color(0xFF8E95A2),
    surfaceContainerLow = Color(0xFF101216),
    surfaceContainer = Color(0xFF14161B),
    surfaceContainerHigh = Color(0xFF1C1F26),
    outline = Color(0xFF282C35),
    outlineVariant = Color(0xFF1F222A),
    error = ZyfeCoral,
    errorContainer = Color(0xFF2F1218),
    onErrorContainer = Color(0xFFFECDD3),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF4D7C0F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFECFCCB),
    onPrimaryContainer = Color(0xFF1A2E05),
    secondary = Color(0xFF525866),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE9ECEF),
    onSecondaryContainer = Color(0xFF181A1F),
    background = Color(0xFFF5F6F3),
    onBackground = Color(0xFF111311),
    surface = Color(0xFFF5F6F3),
    onSurface = Color(0xFF111311),
    surfaceVariant = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFF646A73),
    surfaceContainerLow = Color(0xFFEEF0EB),
    surfaceContainer = Color(0xFFFFFFFF),
    surfaceContainerHigh = Color(0xFFE4E7DF),
    outline = Color(0xFFD5D9CE),
    outlineVariant = Color(0xFFE5E8DF),
    error = Color(0xFFE11D48),
    errorContainer = Color(0xFFFFE4E6),
    onErrorContainer = Color(0xFF881337),
)

private val ZyfeTypography = Typography(
    displaySmall = TextStyle(
        fontSize = 36.sp,
        fontWeight = FontWeight.Bold,
        letterSpacing = (-1.2).sp,
    ),
    titleLarge = TextStyle(
        fontSize = 20.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.4).sp,
    ),
    titleMedium = TextStyle(
        fontSize = 15.sp,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = (-0.1).sp,
    ),
    bodyMedium = TextStyle(
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontSize = 11.sp,
        fontWeight = FontWeight.Medium,
        letterSpacing = 0.6.sp,
    ),
)

@Composable
fun VolgaSgoTheme(
    themeMode: String = "system",
    content: @Composable () -> Unit,
) {
    val darkTheme = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = ZyfeTypography,
        content = content,
    )
}
